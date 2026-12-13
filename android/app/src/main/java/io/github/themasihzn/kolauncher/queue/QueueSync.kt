package io.github.themasihzn.kolauncher.queue

import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

/**
 * One sync session between two devices over any byte stream (Wi-Fi Direct socket in the app,
 * a loopback socket in tests). Strictly turn-based, so neither side ever blocks on a full
 * TCP buffer while the other one is also writing:
 *
 *   1. A -> B : magic, A's manifest
 *   2. B -> A : magic, B's manifest, shas B wants from A
 *   3. A -> B : shas A wants from B, then the files B asked for
 *   4. B -> A : the files A asked for
 *
 * A = the side that opened the socket (Wi-Fi Direct client), B = the side that accepted it.
 * Every received file is checked against its sha256 before it shows up in the queue.
 */
object QueueSync {
    const val MAGIC = "KOQUEUE1"

    data class Result(val sent: List<String>, val received: List<String>, val failed: List<String>)

    fun interface Progress { fun on(text: String) }

    fun run(store: QueueStore, input: InputStream, output: OutputStream, opener: Boolean,
            receiveAll: Boolean, progress: Progress = Progress { }): Result {
        val i = DataInputStream(input.buffered(64 * 1024))
        val o = DataOutputStream(output.buffered(64 * 1024))
        val mine = store.files()
        val sent = mutableListOf<String>(); val got = mutableListOf<String>(); val bad = mutableListOf<String>()

        if (opener) {
            o.writeUTF(MAGIC); writeManifest(o, mine); o.flush()
            expectMagic(i); val theirs = readManifest(i); val theyWant = readShas(i)
            val iWant = store.missingFrom(theirs, receiveAll)
            writeShas(o, iWant.map { it.sha })
            sendFiles(store, o, mine, theyWant, sent, progress)
            receiveFiles(store, i, got, bad, progress)
        } else {
            expectMagic(i); val theirs = readManifest(i)
            val iWant = store.missingFrom(theirs, receiveAll)
            o.writeUTF(MAGIC); writeManifest(o, mine); writeShas(o, iWant.map { it.sha }); o.flush()
            val theyWant = readShas(i)
            receiveFiles(store, i, got, bad, progress)
            sendFiles(store, o, mine, theyWant, sent, progress)
        }
        return Result(sent, got, bad)
    }

    private fun expectMagic(i: DataInputStream) {
        val m = i.readUTF()
        if (m != MAGIC) throw IOException("not a KoLauncher queue peer ($m)")
    }

    private fun writeEntry(o: DataOutputStream, f: QFile) {
        o.writeUTF(f.name); o.writeLong(f.size); o.writeUTF(f.sha); o.writeUTF(f.url)
    }

    private fun readEntry(i: DataInputStream) = QFile(i.readUTF(), i.readLong(), i.readUTF(), i.readUTF())

    private fun writeManifest(o: DataOutputStream, files: List<QFile>) {
        o.writeInt(files.size); files.forEach { writeEntry(o, it) }
    }

    private fun readManifest(i: DataInputStream): List<QFile> {
        val n = i.readInt()
        if (n < 0 || n > 1_000_000) throw IOException("bad manifest size $n")
        return List(n) { readEntry(i) }
    }

    private fun writeShas(o: DataOutputStream, shas: List<String>) {
        o.writeInt(shas.size); shas.forEach(o::writeUTF); o.flush()
    }

    private fun readShas(i: DataInputStream): List<String> {
        val n = i.readInt()
        if (n < 0 || n > 1_000_000) throw IOException("bad want list size $n")
        return List(n) { i.readUTF() }
    }

    private fun sendFiles(store: QueueStore, o: DataOutputStream, mine: List<QFile>, shas: List<String>,
                          sent: MutableList<String>, progress: Progress) {
        val bySha = mine.associateBy { it.sha }
        for (sha in shas) {
            val q = bySha[sha] ?: continue  // asked for something we never offered: skip it
            val f = store.fileFor(q) ?: continue
            progress.on("sending ${q.name}")
            o.writeBoolean(true); writeEntry(o, q)
            f.inputStream().use { s ->
                val buf = ByteArray(64 * 1024); var left = q.size
                while (left > 0) {
                    val n = s.read(buf, 0, minOf(buf.size.toLong(), left).toInt())
                    if (n < 0) throw IOException("${q.name} shrank while sending")
                    o.write(buf, 0, n); left -= n
                }
            }
            sent += q.name
        }
        o.writeBoolean(false); o.flush()
    }

    private fun receiveFiles(store: QueueStore, i: DataInputStream, got: MutableList<String>,
                             bad: MutableList<String>, progress: Progress) {
        while (i.readBoolean()) {
            val q = readEntry(i)
            if (q.size < 0) throw IOException("bad size for ${q.name}")
            progress.on("receiving ${q.name}")
            val body = Limited(i, q.size)
            if (store.receive(q, body)) got += q.name else bad += q.name
            body.skipRest()
        }
    }

    /** Exposes exactly n bytes of the shared stream to QueueStore.receive. */
    private class Limited(private val inner: InputStream, private var left: Long) : InputStream() {
        override fun read(): Int = if (left <= 0) -1 else inner.read().also { if (it >= 0) left-- }
        override fun read(b: ByteArray, off: Int, len: Int): Int {
            if (left <= 0) return -1
            val n = inner.read(b, off, minOf(len.toLong(), left).toInt())
            if (n > 0) left -= n
            return n
        }
        fun skipRest() {
            val buf = ByteArray(64 * 1024)
            while (left > 0) { if (read(buf, 0, buf.size) < 0) throw IOException("peer closed mid-file") }
        }
    }
}
