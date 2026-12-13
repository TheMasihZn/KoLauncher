package io.github.themasihzn.kolauncher.queue

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import kotlin.concurrent.thread

class QueueSyncTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun store(name: String) = QueueStore(tmp.newFolder(name))
    private fun QueueStore.put(name: String, text: String) = File(dir, name).writeText(text)

    /** Runs a real TCP session on loopback, like the Wi-Fi Direct one. */
    private fun sync(a: QueueStore, b: QueueStore, aAll: Boolean = true, bAll: Boolean = true): Pair<QueueSync.Result, QueueSync.Result> {
        val server = ServerSocket(0, 1, InetAddress.getLoopbackAddress())
        var rb: QueueSync.Result? = null
        var err: Throwable? = null
        val t = thread {
            try { server.accept().use { s -> rb = QueueSync.run(b, s.getInputStream(), s.getOutputStream(), opener = false, receiveAll = bAll) } }
            catch (x: Throwable) { err = x }
        }
        val ra = Socket(InetAddress.getLoopbackAddress(), server.localPort).use { s ->
            QueueSync.run(a, s.getInputStream(), s.getOutputStream(), opener = true, receiveAll = aAll)
        }
        t.join(10_000); server.close()
        err?.let { throw it }
        return ra to rb!!
    }

    @Test fun bothSidesEndWithTheUnion() {
        val a = store("a"); val b = store("b")
        a.put("big.epub", "A".repeat(300_000)); a.put("shared.txt", "same")
        b.put("other.pdf", "B".repeat(150_000)); b.put("shared.txt", "same")
        val (ra, rb) = sync(a, b)
        assertEquals(listOf("big.epub"), ra.sent); assertEquals(listOf("other.pdf"), ra.received)
        assertEquals(listOf("other.pdf"), rb.sent); assertEquals(listOf("big.epub"), rb.received)
        assertEquals(a.digest(), b.digest())
        assertEquals("A".repeat(300_000), File(b.dir, "big.epub").readText())
    }

    @Test fun inSyncMeansNothingMoves() {
        val a = store("a"); val b = store("b")
        a.put("x", "1"); b.put("x", "1")
        val (ra, rb) = sync(a, b)
        assertTrue(ra.sent.isEmpty() && ra.received.isEmpty() && rb.sent.isEmpty() && rb.received.isEmpty())
    }

    @Test fun requestedOnlyPullsJustTheWants() {
        val a = store("a"); val b = store("b")
        b.put("wanted.epub", "w"); b.put("not-wanted.epub", "n")
        b.setUrl("wanted.epub", "https://example.org/books/wanted.epub?dl=1")
        a.addWant("https://example.org/books/wanted.epub?dl=1")
        val (ra, _) = sync(a, b, aAll = false)
        assertEquals(listOf("wanted.epub"), ra.received)
        assertFalse(File(a.dir, "not-wanted.epub").exists())
        assertTrue("want is cleared once the file arrives", a.wants().isEmpty())
        assertEquals("url travels with the file", "https://example.org/books/wanted.epub?dl=1", a.files().single().url)
    }

    @Test fun wantMatchesByFileNameToo() {
        val a = store("a"); val b = store("b")
        b.put("Big Book.epub", "x")
        a.addWant("https://mirror.example/Big%20Book.epub")
        val (ra, _) = sync(a, b, aAll = false)
        assertEquals(listOf("Big Book.epub"), ra.received)
    }

    @Test fun sameNameDifferentContentKeepsBoth() {
        val a = store("a"); val b = store("b")
        a.put("notes.txt", "mine"); b.put("notes.txt", "theirs")
        sync(a, b)
        assertEquals(setOf("notes.txt", "notes (2).txt"), a.files().map { it.name }.toSet())
        assertEquals(a.digest(), b.digest())
    }

    @Test fun peerCannotEscapeTheQueueFolder() {
        assertEquals("passwd", QueueStore.safeName("../../etc/passwd"))
        assertEquals("evil", QueueStore.safeName("..\\..\\.evil"))
        assertEquals("file", QueueStore.safeName(".."))
    }

    @Test fun corruptTransferIsDropped() {
        val a = store("a")
        val ok = a.receive(QFile("x.bin", 3, "00".repeat(32)), "abc".byteInputStream())
        assertFalse(ok)
        assertTrue(a.files().isEmpty())
        assertTrue((a.dir.listFiles() ?: emptyArray()).none { it.name.endsWith(".part") })
    }

    @Test fun hashIsCachedUntilTheFileChanges() {
        val a = store("a"); a.put("f", "one")
        val d1 = a.digest()
        assertEquals(d1, a.digest())
        File(a.dir, "f").apply { writeText("two"); setLastModified(lastModified() + 2000) }
        assertTrue(d1 != a.digest())
    }
}
