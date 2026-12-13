package io.github.themasihzn.kolauncher.queue

import java.io.File
import java.io.InputStream
import java.security.MessageDigest

/**
 * Queue folder = files that every device should have, fetched once from the internet and then
 * copied device-to-device. Pure Kotlin/JVM (no Android imports) so it is unit-tested on the JVM.
 *
 * Folder layout:
 *   <dir>/<file>        the queued files (anything not starting with ".")
 *   <dir>/.index.tsv    cache: name, size, mtime, sha256, source url (so big files are hashed once)
 *   <dir>/.wants.tsv    files this device asked for "from a nearby device" (url or file name)
 *   <dir>/.*            partial downloads / transfers (ignored until finished)
 */
data class QFile(val name: String, val size: Long, val sha: String, val url: String = "")

class QueueStore(val dir: File) {
    private val index = File(dir, ".index.tsv")
    private val wantsFile = File(dir, ".wants.tsv")

    private data class Row(val name: String, val size: Long, val mtime: Long, val sha: String, val url: String)

    init { dir.mkdirs() }

    private fun readIndex(): Map<String, Row> =
        if (!index.exists()) emptyMap()
        else index.readLines().mapNotNull { l ->
            val f = l.split("\t")
            if (f.size < 4) null else Row(f[0], f[1].toLongOrNull() ?: -1, f[2].toLongOrNull() ?: -1, f[3], f.getOrElse(4) { "" })
        }.associateBy { it.name }

    private fun writeIndex(rows: Collection<Row>) {
        val tmp = File(dir, ".index.tsv.tmp")
        tmp.writeText(rows.joinToString("") { "${it.name}\t${it.size}\t${it.mtime}\t${it.sha}\t${it.url}\n" })
        tmp.renameTo(index)
    }

    /** Every finished file in the queue. Hashes only files that are new or changed since last call. */
    @Synchronized fun files(): List<QFile> {
        val old = readIndex()
        val rows = (dir.listFiles() ?: emptyArray())
            .filter { it.isFile && !it.name.startsWith(".") }
            .sortedBy { it.name }
            .map { f ->
                val r = old[f.name]
                if (r != null && r.size == f.length() && r.mtime == f.lastModified()) r
                else Row(f.name, f.length(), f.lastModified(), sha256(f), r?.url ?: "")
            }
        if (rows.size != old.size || rows.any { old[it.name] != it }) writeIndex(rows)
        return rows.map { QFile(it.name, it.size, it.sha, it.url) }
    }

    /** Short fingerprint of the whole queue: equal digests = nothing to sync. */
    fun digest(): String = digestOf(files())

    @Synchronized fun setUrl(name: String, url: String) {
        files()
        val rows = readIndex().toMutableMap()
        rows[name]?.let { rows[name] = it.copy(url = url) }
        writeIndex(rows.values.sortedBy { it.name })
    }

    // ---- wants: "I need this file, get it from a nearby device" ----

    @Synchronized fun wants(): List<String> =
        if (wantsFile.exists()) wantsFile.readLines().map(String::trim).filter(String::isNotEmpty) else emptyList()

    @Synchronized fun addWant(key: String) {
        val k = key.trim()
        if (k.isEmpty() || k in wants()) return
        wantsFile.appendText(k + "\n")
    }

    @Synchronized fun removeWant(key: String) {
        val left = wants().filter { it != key }
        if (left.isEmpty()) wantsFile.delete() else wantsFile.writeText(left.joinToString("") { "$it\n" })
    }

    /** Wants that are not in the queue yet. */
    fun openWants(): List<String> { val f = files(); return wants().filter { w -> f.none { matches(it, w) } } }

    /** Remote files this device should pull. receiveAll = subscribed to the whole queue. */
    fun missingFrom(remote: List<QFile>, receiveAll: Boolean): List<QFile> {
        val have = files().map { it.sha }.toSet()
        val w = wants()
        return remote.filter { it.sha !in have && (receiveAll || w.any { k -> matches(it, k) }) }.distinctBy { it.sha }
    }

    /**
     * Stream one incoming file into the queue. The bytes go to a hidden .part file, and the file
     * only appears in the queue when size and sha256 match what the sender announced.
     */
    fun receive(meta: QFile, input: InputStream): Boolean {
        val part = File(dir, ".rx-${meta.sha.take(16)}.part")
        val md = MessageDigest.getInstance("SHA-256")
        var total = 0L
        part.outputStream().use { out ->
            val buf = ByteArray(64 * 1024)
            while (total < meta.size) {
                val n = input.read(buf, 0, minOf(buf.size.toLong(), meta.size - total).toInt())
                if (n < 0) break
                out.write(buf, 0, n); md.update(buf, 0, n); total += n
            }
        }
        if (total != meta.size || hex(md.digest()) != meta.sha) { part.delete(); return false }
        synchronized(this) {
            val target = freeName(safeName(meta.name))
            if (!part.renameTo(target)) { part.delete(); return false }
            if (meta.url.isNotEmpty()) setUrl(target.name, meta.url)
            wants().filter { matches(meta, it) }.forEach(::removeWant)
        }
        return true
    }

    /** A finished internet download (hidden temp file inside the queue folder) becomes a queue file. */
    @Synchronized fun adopt(src: File, name: String, url: String): File? {
        val target = freeName(safeName(name))
        if (!src.renameTo(target)) return null
        setUrl(target.name, url)
        val q = files().firstOrNull { it.name == target.name } ?: return target
        wants().filter { matches(q, it) }.forEach(::removeWant)
        return target
    }

    fun fileFor(q: QFile): File? = files().firstOrNull { it.sha == q.sha }?.let { File(dir, it.name) }

    private fun freeName(name: String): File {
        var f = File(dir, name)
        var i = 2
        val dot = name.lastIndexOf('.').takeIf { it > 0 } ?: name.length
        while (f.exists()) { f = File(dir, name.substring(0, dot) + " ($i)" + name.substring(dot)); i++ }
        return f
    }

    companion object {
        fun matches(f: QFile, want: String): Boolean =
            want == f.url && f.url.isNotEmpty() || want == f.name || nameFromUrl(want) == f.name

        /** "https://x/y/Big%20Book.epub?dl=1" -> "Big Book.epub" */
        fun nameFromUrl(url: String): String {
            val path = url.substringBefore('?').substringBefore('#').trimEnd('/').substringAfterLast('/')
            val decoded = try { java.net.URLDecoder.decode(path.replace("+", "%2B"), "UTF-8") } catch (_: Exception) { path }
            return safeName(decoded.ifEmpty { "download" })
        }

        /** No paths, no hidden names, nothing a peer could use to write outside the queue folder. */
        fun safeName(name: String): String {
            val base = name.replace('\\', '/').substringAfterLast('/')
                .filter { it >= ' ' && it !in "<>:\"|?*\t" }.trim().trimStart('.')
            return base.ifEmpty { "file" }.take(200)
        }

        fun digestOf(files: List<QFile>): String {
            val md = MessageDigest.getInstance("SHA-256")
            files.map { it.sha }.sorted().forEach { md.update(it.toByteArray()) }
            return hex(md.digest()).take(16)
        }

        fun sha256(f: File): String {
            val md = MessageDigest.getInstance("SHA-256")
            f.inputStream().use { s ->
                val buf = ByteArray(256 * 1024)
                while (true) { val n = s.read(buf); if (n < 0) break; md.update(buf, 0, n) }
            }
            return hex(md.digest())
        }

        fun hex(b: ByteArray) = b.joinToString("") { "%02x".format(it) }
    }
}
