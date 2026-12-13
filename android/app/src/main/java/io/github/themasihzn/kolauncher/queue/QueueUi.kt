package io.github.themasihzn.kolauncher.queue

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.widget.EditText
import android.widget.Toast
import java.io.File
import kotlin.concurrent.thread

/** ☰ > Queue: plain dialogs (no animation, black on white, same as the rest of the launcher). */
object QueueUi {

    fun show(a: Activity) {
        val store = QueueStore(QueueSyncService.queueDir(a))
        thread {                                      // hashing new big files can take a moment
            val files = store.files(); val waiting = store.openWants()
            a.runOnUiThread { menu(a, store, files, waiting) }
        }
    }

    private fun menu(a: Activity, store: QueueStore, files: List<QFile>, waiting: List<String>) {
        val on = QueueSyncService.isOn(a)
        val all = QueueSyncService.receiveAll(a)
        val items = mutableListOf(
            "Status: " + if (on) QueueSyncService.status(a) else "sync off",
            "Sync with nearby devices: " + if (on) "ON" else "OFF",
            "Take from others: " + if (all) "whole queue" else "only files I ask for",
            "Get a file…",
            "Sync now",
            "Files (${files.size})")
        if (waiting.isNotEmpty()) items += "Waiting for a nearby device (${waiting.size})"
        AlertDialog.Builder(a)
            .setTitle("Queue · ${files.size} files · ${mb(files.sumOf { it.size })}")
            .setItems(items.toTypedArray()) { _, w ->
                when (w) {
                    0 -> show(a)
                    1 -> { setOn(a, !on); show(a) }
                    2 -> { QueueSyncService.prefs(a).edit().putBoolean("all", !all).apply(); QueueSyncService.refresh(a); show(a) }
                    3 -> getFile(a, store, "")
                    4 -> { if (!on) setOn(a, true) else QueueSyncService.refresh(a); toast(a, "looking for nearby devices") }
                    5 -> listFiles(a, files)
                    6 -> listWaiting(a, store, waiting)
                }
            }.show()
    }

    /** One file, two sources: the internet, or a nearby device that already has it in its queue. */
    fun getFile(a: Activity, store: QueueStore, preset: String) {
        val input = EditText(a).apply { setText(preset); hint = "link (or file name for nearby)"; isSingleLine = true }
        val near = QueueSyncService.nearbyCount(a)
        AlertDialog.Builder(a).setTitle("Get a file into the queue").setView(input)
            .setPositiveButton("internet") { _, _ ->
                val url = input.text.toString().trim()
                if (url.startsWith("http://") || url.startsWith("https://")) download(a, store, url)
                else toast(a, "internet needs an http(s) link")
            }
            .setNeutralButton(if (near > 0) "nearby device ($near seen)" else "nearby device") { _, _ ->
                val key = input.text.toString().trim()
                if (key.isEmpty()) return@setNeutralButton
                thread {
                    val have = store.files().any { QueueStore.matches(it, key) }
                    a.runOnUiThread {
                        if (have) toast(a, "already in the queue")
                        else {
                            store.addWant(key)
                            if (!QueueSyncService.isOn(a)) setOn(a, true) else QueueSyncService.refresh(a)
                            toast(a, "will copy it when a device that has it is near")
                        }
                    }
                }
            }
            .setNegativeButton("cancel", null).show()
    }

    private fun download(a: Activity, store: QueueStore, url: String) {
        thread {
            val have = store.files().any { QueueStore.matches(it, url) }
            a.runOnUiThread {
                if (have) { toast(a, "already in the queue, no download needed"); return@runOnUiThread }
                val name = QueueStore.nameFromUrl(url)
                val dm = a.getSystemService(DownloadManager::class.java)
                val id = dm.enqueue(DownloadManager.Request(Uri.parse(url))
                    .setTitle(name).setDescription("into the queue")
                    .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE)
                    .setDestinationInExternalFilesDir(a, null, "queue/.dl-$name"))
                QueueSyncService.prefs(a).edit().putString("dl-$id", "$name\t$url").apply()
                toast(a, "downloading $name")
            }
        }
    }

    private fun listFiles(a: Activity, files: List<QFile>) {
        val rows = files.map { "${it.name}  ·  ${mb(it.size)}" + if (it.url.isNotEmpty()) "  ·  web" else "" }
        AlertDialog.Builder(a).setTitle(QueueSyncService.queueDir(a).absolutePath)
            .setItems(if (rows.isEmpty()) arrayOf("(empty)") else rows.toTypedArray(), null)
            .setPositiveButton("back") { _, _ -> show(a) }.show()
    }

    private fun listWaiting(a: Activity, store: QueueStore, waiting: List<String>) {
        AlertDialog.Builder(a).setTitle("Tap to stop waiting / download instead")
            .setItems(waiting.toTypedArray()) { _, w ->
                val key = waiting[w]
                AlertDialog.Builder(a).setTitle(key)
                    .setPositiveButton("download from internet") { _, _ -> download(a, store, key) }
                    .setNeutralButton("stop waiting") { _, _ -> store.removeWant(key); QueueSyncService.refresh(a) }
                    .setNegativeButton("keep waiting", null).show()
            }.show()
    }

    fun setOn(a: Activity, on: Boolean) {
        QueueSyncService.prefs(a).edit().putBoolean("on", on).apply()
        if (!on) { a.stopService(Intent(a, QueueSyncService::class.java)); return }
        val need = if (Build.VERSION.SDK_INT >= 33)
            listOf(Manifest.permission.NEARBY_WIFI_DEVICES, Manifest.permission.POST_NOTIFICATIONS)
        else listOf(Manifest.permission.ACCESS_FINE_LOCATION)
        val missing = need.filter { a.checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
        if (missing.isNotEmpty()) a.requestPermissions(missing.toTypedArray(), 47)
        QueueSyncService.refresh(a)                    // re-run from MainActivity.onResume once granted
    }

    private fun mb(b: Long) = if (b < 1_000_000) "${b / 1000} KB" else "%.1f MB".format(b / 1e6)
    private fun toast(c: Context, s: String) = Toast.makeText(c, s, Toast.LENGTH_SHORT).show()
}

/** DownloadManager finished: move the hidden .dl-<name> into the queue and tell nearby devices. */
class QueueDownloadReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        val id = i.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1)
        val p = QueueSyncService.prefs(c)
        val saved = p.getString("dl-$id", null) ?: return
        p.edit().remove("dl-$id").apply()
        val (name, url) = saved.split("\t", limit = 2).let { it[0] to it.getOrElse(1) { "" } }
        val dm = c.getSystemService(DownloadManager::class.java)
        var ok = false
        dm.query(DownloadManager.Query().setFilterById(id))?.use { cur ->
            if (cur.moveToFirst()) ok = cur.getInt(cur.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS)) == DownloadManager.STATUS_SUCCESSFUL
        }
        val tmp = File(QueueSyncService.queueDir(c), ".dl-$name")
        if (!ok) { tmp.delete(); return }
        val pending = goAsync()
        thread {
            try { QueueStore(QueueSyncService.queueDir(c)).adopt(tmp, name, url); QueueSyncService.refresh(c) }
            finally { pending.finish() }
        }
    }
}
