package io.github.themasihzn.kolauncher

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.widget.*
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

/**
 * KoLauncher: KOReader-style black/white home screen.
 * - Home = search + list; nav = Home + Back only.
 * - Pinned row (from launcher.csv, editable without rebuilding): Reader (KOReader), screenCam, Claude, ...
 * - Every row is an intent: label,package,action,data,class  (empty fields = default launch intent)
 * - Menu button: set default launcher, edit pins, send to device, device server, reload, settings.
 */
class MainActivity : Activity() {

    data class Entry(val label: String, val pkg: String, val action: String = "", val data: String = "", val cls: String = "")

    private lateinit var list: LinearLayout
    private lateinit var search: EditText
    private var apps: List<Entry> = emptyList()

    private val csv by lazy { File(getExternalFilesDir(null), "launcher.csv") }
    private val prefs by lazy { getSharedPreferences("kolauncher", MODE_PRIVATE) }

    /** Laptop's eventsServer.py base URL, e.g. http://192.168.1.20:8000 ("" = not set, use share sheet). */
    private var server: String
        get() = prefs.getString("server", "") ?: ""
        set(v) { prefs.edit().putString("server", v.trim().trimEnd('/')).apply() }

    private val defaultCsv = """
        label,package,action,data,class
        Reader,org.koreader.launcher,,,
        screenCam,io.github.themasihzn.screencam,,,
        Claude,com.anthropic.claude,,,
        Gemini,com.google.android.apps.bard,,,
        Send to device,,android.intent.action.SEND,,
        Drive Desktop,,android.intent.action.VIEW,https://drive.google.com/drive/folders/1HkfOJma30UYjjUH16JxbNMg3NyEcipWj,
    """.trimIndent()

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        if (!csv.exists()) { csv.parentFile?.mkdirs(); csv.writeText(defaultCsv + "\n") }

        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(Color.WHITE) }

        val bar = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(16, 16, 16, 8) }
        search = EditText(this).apply {
            hint = "search"; setTextColor(Color.BLACK); setHintTextColor(Color.GRAY); textSize = 20f
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f); isSingleLine = true
            addTextChangedListener(object : TextWatcher {
                override fun afterTextChanged(s: Editable?) = render()
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            })
        }
        val menu = Button(this).apply { text = "☰"; textSize = 22f; setTextColor(Color.BLACK); setBackgroundColor(Color.WHITE); setOnClickListener { showMenu() } }
        bar.addView(search); bar.addView(menu)

        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val scroll = ScrollView(this).apply { addView(list); layoutParams = LinearLayout.LayoutParams(-1, 0, 1f) }

        root.addView(bar); root.addView(scroll)
        setContentView(root)
    }

    override fun onResume() { super.onResume(); loadApps(); render() }

    // Home pressed while already home: clear search, stay put (windows untouched).
    override fun onNewIntent(intent: Intent?) { super.onNewIntent(intent); search.setText("") }

    @Deprecated("Back on home does nothing") override fun onBackPressed() { search.setText("") }

    private fun pins(): List<Entry> = csv.readLines().drop(1).filter { it.isNotBlank() }.map {
        val f = it.split(",").map(String::trim) + List(5) { "" }
        Entry(f[0], f[1], f[2], f[3], f[4])
    }

    private fun loadApps() {
        val q = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        apps = packageManager.queryIntentActivities(q, 0)
            .filter { it.activityInfo.packageName != packageName }
            .map { Entry(it.loadLabel(packageManager).toString(), it.activityInfo.packageName, cls = it.activityInfo.name) }
            .sortedBy { it.label.lowercase() }
    }

    private fun render() {
        list.removeAllViews()
        val q = search.text.toString().lowercase()
        val p = pins().filter { q.isEmpty() || it.label.lowercase().contains(q) }
        if (p.isNotEmpty()) { header("pinned"); p.forEach { row(it, true) } }
        header("apps")
        apps.filter { q.isEmpty() || it.label.lowercase().contains(q) }.forEach { row(it, false) }
    }

    private fun header(t: String) = list.addView(TextView(this).apply {
        text = t; textSize = 13f; setTextColor(Color.GRAY); setPadding(24, 20, 24, 4)
    })

    private fun row(e: Entry, pinned: Boolean) {
        val installed = e.pkg.isEmpty() || isInstalled(e.pkg)
        list.addView(TextView(this).apply {
            text = if (installed) e.label else "${e.label}  (not installed)"
            textSize = 22f; setTextColor(if (installed) Color.BLACK else Color.GRAY)
            if (pinned) setTypeface(null, Typeface.BOLD)
            setPadding(24, 18, 24, 18); gravity = Gravity.START
            setOnClickListener { launch(e) }
            setOnLongClickListener { longPress(e, pinned); true }
        })
    }

    private fun isInstalled(p: String) = try { packageManager.getPackageInfo(p, 0); true } catch (_: PackageManager.NameNotFoundException) { false }

    private fun launch(e: Entry) {
        val i: Intent? = when {
            e.action == Intent.ACTION_SEND -> return sendToDevice(e.data)
            e.action.isNotEmpty() -> Intent(e.action).apply {
                if (e.data.isNotEmpty()) data = Uri.parse(e.data)
                if (e.pkg.isNotEmpty()) setPackage(e.pkg)
                if (e.cls.isNotEmpty()) setClassName(e.pkg, e.cls)
            }
            e.cls.isNotEmpty() -> Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setClassName(e.pkg, e.cls)
            else -> packageManager.getLaunchIntentForPackage(e.pkg)
        }
        if (i == null) { openStore(e.pkg); return }
        try { startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        catch (x: Exception) { toast("cannot open ${e.label}: ${x.message}") }
    }

    /**
     * "Link to device": send straight to the laptop's eventsServer.py over the LAN (POST <server>/add)
     * when ☰ > Device server is set; otherwise (or if that fails) share through any installed bridge
     * (KDE/Zorin Connect, Quick Share, Telegram...).
     */
    private fun sendToDevice(preset: String) {
        val input = EditText(this).apply { setText(preset); hint = "text or link to send" }
        val target = server
        val b = AlertDialog.Builder(this).setTitle(if (target.isEmpty()) "Send to device" else "Send to $target").setView(input)
            .setNegativeButton("cancel", null)
        if (target.isEmpty()) b.setPositiveButton("send") { _, _ -> shareSheet(input.text.toString()) }
        else b.setPositiveButton("send") { _, _ -> postToServer(target, input.text.toString()) }
            .setNeutralButton("share…") { _, _ -> shareSheet(input.text.toString()) }
        b.show()
    }

    private fun shareSheet(text: String) {
        val s = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
        startActivity(Intent.createChooser(s, "Send to device"))
    }

    /** POST {"text", "from", "device"} as JSON to <server>/add; falls back to the share sheet on any error. */
    private fun postToServer(base: String, text: String) = thread {
        val body = JSONObject().put("text", text).put("from", "KoLauncher").put("device", Build.MODEL).toString()
        val error = try {
            val c = URL("$base/add").openConnection() as HttpURLConnection
            c.requestMethod = "POST"; c.doOutput = true; c.connectTimeout = 3000; c.readTimeout = 5000
            c.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            c.outputStream.use { it.write(body.toByteArray()) }
            val code = c.responseCode
            c.disconnect()
            if (code in 200..299) null else "HTTP $code"
        } catch (x: Exception) { x.message ?: x.javaClass.simpleName }
        runOnUiThread {
            if (error == null) toast("sent to $base")
            else { toast("laptop unreachable ($error), opening share sheet"); shareSheet(text) }
        }
    }

    private fun editServer() {
        val box = EditText(this).apply { setText(server); hint = "http://192.168.x.x:8000  (empty = share sheet)"; isSingleLine = true }
        AlertDialog.Builder(this).setTitle("Device server (eventsServer.py)").setView(box)
            .setPositiveButton("save") { _, _ -> server = box.text.toString(); toast(if (server.isEmpty()) "using share sheet" else "sending to $server/add") }
            .setNegativeButton("cancel", null).show()
    }

    private fun longPress(e: Entry, pinned: Boolean) {
        val items = mutableListOf("app info")
        items += if (pinned) "unpin" else "pin"
        AlertDialog.Builder(this).setTitle(e.label).setItems(items.toTypedArray()) { _, w ->
            when (items[w]) {
                "app info" -> if (e.pkg.isNotEmpty()) startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${e.pkg}")))
                "pin" -> { csv.appendText("${e.label},${e.pkg},,,${e.cls}\n"); render() }
                "unpin" -> { csv.writeText(csv.readLines().filterNot { it.startsWith("${e.label},${e.pkg},") }.joinToString("\n") + "\n"); render() }
            }
        }.show()
    }

    private fun showMenu() {
        val items = arrayOf("Set as default launcher", "Edit pins (launcher.csv)", "Send to device", "Device server", "Reload", "Android settings")
        AlertDialog.Builder(this).setItems(items) { _, w ->
            when (w) {
                0 -> startActivity(Intent(Settings.ACTION_HOME_SETTINGS))
                1 -> editPins()
                2 -> sendToDevice("")
                3 -> editServer()
                4 -> { loadApps(); render() }
                5 -> startActivity(Intent(Settings.ACTION_SETTINGS))
            }
        }.show()
    }

    private fun editPins() {
        val box = EditText(this).apply { setText(csv.readText()); textSize = 14f; typeface = Typeface.MONOSPACE }
        AlertDialog.Builder(this).setTitle("label,package,action,data,class").setView(box)
            .setPositiveButton("save") { _, _ -> csv.writeText(box.text.toString().trimEnd() + "\n"); render() }
            .setNegativeButton("cancel", null).show()
    }

    private fun openStore(p: String) {
        toast("$p not installed")
        if (p == "io.github.themasihzn.screencam")
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/TheMasihZn/screenCam/releases/latest")))
        else if (p.isNotEmpty())
            try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$p"))) } catch (_: Exception) {}
    }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()
}
