package io.github.themasihzn.kolauncher.queue

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.net.wifi.p2p.WifiP2pConfig
import android.net.wifi.p2p.WifiP2pInfo
import android.net.wifi.p2p.WifiP2pManager
import android.net.wifi.p2p.nsd.WifiP2pDnsSdServiceInfo
import android.net.wifi.p2p.nsd.WifiP2pDnsSdServiceRequest
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import java.io.File
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

/**
 * Keeps the queue folder in sync with nearby KoLauncher devices over Wi-Fi Direct.
 *
 * Every device advertises a tiny Wi-Fi Direct DNS-SD record (no connection needed to see it):
 *   id = random device id, d = queue digest, a = 1 if it takes the whole queue, w = 1 if it waits for requested files.
 * When a nearby device has a different digest and one side needs something, ONE side connects
 * (the one that needs it; if both do, the smaller id), they run QueueSync over a socket on the
 * Wi-Fi Direct link, and the link is removed right after. A peer pair is not retried until one
 * of the digests or the wants change, so two synced phones never reconnect for nothing.
 */
class QueueSyncService : Service() {

    companion object {
        const val ACTION_REFRESH = "io.github.themasihzn.kolauncher.queue.REFRESH"
        const val ACTION_STOP = "io.github.themasihzn.kolauncher.queue.STOP"
        const val SERVICE_TYPE = "_koqueue._tcp"
        const val PORT = 47231
        private const val CHANNEL = "queue"
        private const val NOTE_ID = 47
        private const val DISCOVER_EVERY_MS = 90_000L
        private const val PEER_FRESH_MS = 5 * 60_000L

        fun queueDir(c: Context) = File(c.getExternalFilesDir(null), "queue")
        fun prefs(c: Context) = c.getSharedPreferences("queue", Context.MODE_PRIVATE)
        fun isOn(c: Context) = prefs(c).getBoolean("on", false)
        fun receiveAll(c: Context) = prefs(c).getBoolean("all", true)
        fun status(c: Context) = prefs(c).getString("status", "off") ?: "off"
        fun nearbyCount(c: Context): Int {
            val p = prefs(c)
            return if (System.currentTimeMillis() - p.getLong("peersAt", 0) < PEER_FRESH_MS) p.getInt("peers", 0) else 0
        }

        fun refresh(c: Context) {
            if (!isOn(c)) return
            val i = Intent(c, QueueSyncService::class.java).setAction(ACTION_REFRESH)
            try { c.startForegroundService(i) } catch (_: Exception) { /* not allowed from background right now */ }
        }
    }

    private data class Peer(val id: String, val digest: String, val all: Boolean, val wants: Boolean, val address: String, val seen: Long)

    private lateinit var worker: HandlerThread
    private lateinit var h: Handler
    private lateinit var p2p: WifiP2pManager
    private lateinit var ch: WifiP2pManager.Channel
    private lateinit var store: QueueStore
    private val peers = HashMap<String, Peer>()          // by device address
    private val done = HashSet<String>()                 // peer/digest pairs already synced
    private val busy = AtomicBoolean(false)
    private var initiatedAt = 0L
    private var advertised = ""
    private val myId by lazy {
        prefs(this).getString("id", null) ?: java.util.UUID.randomUUID().toString().take(8).also { prefs(this).edit().putString("id", it).apply() }
    }

    private val linkReceiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            if (i.action == WifiP2pManager.WIFI_P2P_CONNECTION_CHANGED_ACTION)
                p2p.requestConnectionInfo(ch) { info -> onLink(info) }
        }
    }

    private val discoverLoop = object : Runnable {
        override fun run() { discover(); h.postDelayed(this, DISCOVER_EVERY_MS) }
    }

    override fun onBind(i: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        worker = HandlerThread("queue-sync").apply { start() }
        h = Handler(worker.looper)
        store = QueueStore(queueDir(this))
        p2p = getSystemService(Context.WIFI_P2P_SERVICE) as WifiP2pManager
        ch = p2p.initialize(this, worker.looper, null)
        p2p.setDnsSdResponseListeners(ch, { _, _, _ -> }) { domain, txt, dev ->
            if (domain.contains(SERVICE_TYPE) && txt["id"] != null && txt["id"] != myId) {
                peers[dev.deviceAddress] = Peer(txt["id"]!!, txt["d"] ?: "", txt["a"] == "1", txt["w"] == "1", dev.deviceAddress, System.currentTimeMillis())
                val fresh = peers.values.count { System.currentTimeMillis() - it.seen < PEER_FRESH_MS }
                prefs(this).edit().putInt("peers", fresh).putLong("peersAt", System.currentTimeMillis()).apply()
                h.post { maybeConnect(peers[dev.deviceAddress]!!) }
            }
        }
        val f = IntentFilter(WifiP2pManager.WIFI_P2P_CONNECTION_CHANGED_ACTION)
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(linkReceiver, f, null, h, Context.RECEIVER_NOT_EXPORTED)
        else registerReceiver(linkReceiver, f, null, h)
    }

    override fun onStartCommand(i: Intent?, flags: Int, startId: Int): Int {
        // startForeground first, always: a startForegroundService() that never reaches it crashes the app.
        val n = note(status(this))
        if (Build.VERSION.SDK_INT >= 29) startForeground(NOTE_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE)
        else startForeground(NOTE_ID, n)
        if (i?.action == ACTION_STOP || !isOn(this)) { stopForeground(STOP_FOREGROUND_REMOVE); stopSelf(); return START_NOT_STICKY }
        h.removeCallbacks(discoverLoop)
        h.post { advertise(); discoverLoop.run() }
        return START_STICKY
    }

    override fun onDestroy() {
        try { unregisterReceiver(linkReceiver) } catch (_: Exception) {}
        h.removeCallbacksAndMessages(null)
        p2p.clearLocalServices(ch, null); p2p.clearServiceRequests(ch, null)
        if (Build.VERSION.SDK_INT >= 27) ch.close()
        worker.quitSafely()
        setStatus("off")
        super.onDestroy()
    }

    // ---------- advertise + discover (no connection, cheap) ----------

    private fun txt(): Map<String, String> = mapOf(
        "id" to myId, "d" to store.digest(),
        "a" to if (receiveAll(this)) "1" else "0",
        "w" to if (store.openWants().isNotEmpty()) "1" else "0")

    @SuppressLint("MissingPermission")
    private fun advertise() {
        val t = txt()
        val key = t.toString()
        if (key == advertised) return
        advertised = key
        val info = WifiP2pDnsSdServiceInfo.newInstance("koqueue-$myId", SERVICE_TYPE, t)
        p2p.clearLocalServices(ch, object : WifiP2pManager.ActionListener {
            override fun onSuccess() { p2p.addLocalService(ch, info, null) }
            override fun onFailure(r: Int) { p2p.addLocalService(ch, info, null) }
        })
    }

    @SuppressLint("MissingPermission")
    private fun discover() {
        if (busy.get()) return
        advertise()
        p2p.clearServiceRequests(ch, object : WifiP2pManager.ActionListener {
            override fun onSuccess() = go()
            override fun onFailure(r: Int) = go()
            fun go() {
                p2p.addServiceRequest(ch, WifiP2pDnsSdServiceRequest.newInstance(), null)
                p2p.discoverServices(ch, object : WifiP2pManager.ActionListener {
                    override fun onSuccess() { if (!busy.get()) setStatus(idleText()) }
                    override fun onFailure(r: Int) { setStatus(if (r == WifiP2pManager.P2P_UNSUPPORTED) "Wi-Fi Direct not supported" else "Wi-Fi Direct busy or off ($r)") }
                })
            }
        })
    }

    // ---------- decide + connect ----------

    @SuppressLint("MissingPermission")
    private fun maybeConnect(p: Peer) {
        if (busy.get()) return
        val mine = store.digest()
        if (p.digest == mine) return
        val myWants = store.openWants()
        val iNeed = myWants.isNotEmpty() || receiveAll(this)
        val theyNeed = p.wants || p.all
        if (!iNeed) return                                // they will come to us if they need something
        if (theyNeed && myId > p.id) return               // both need: the smaller id connects
        val pair = "${p.id}|${p.digest}|$mine|${myWants.hashCode()}"
        if (pair in done) return
        done += pair
        busy.set(true); initiatedAt = System.currentTimeMillis()
        setStatus("connecting to a nearby device")
        val cfg = WifiP2pConfig().apply { deviceAddress = p.address; groupOwnerIntent = 0 }
        p2p.connect(ch, cfg, object : WifiP2pManager.ActionListener {
            override fun onSuccess() { h.postDelayed({ if (busy.get() && System.currentTimeMillis() - initiatedAt >= 60_000) giveUp() }, 60_000) }
            override fun onFailure(r: Int) { busy.set(false); setStatus("could not connect ($r)") }
        })
    }

    private fun giveUp() { p2p.cancelConnect(ch, null); p2p.removeGroup(ch, null); busy.set(false); setStatus("nearby device did not answer") }

    // ---------- link is up: run one session, then drop the link ----------

    private val sessionRunning = AtomicBoolean(false)

    private fun onLink(info: WifiP2pInfo) {
        if (!info.groupFormed || info.groupOwnerAddress == null) return
        val ours = System.currentTimeMillis() - initiatedAt < 90_000 ||
            peers.values.any { System.currentTimeMillis() - it.seen < PEER_FRESH_MS }
        if (!ours) return                                  // some other Wi-Fi Direct use (printer, cast...): leave it alone
        if (!sessionRunning.compareAndSet(false, true)) return
        busy.set(true)
        val all = receiveAll(this)
        thread(name = "queue-session") {
            var text: String
            try {
                val r = if (info.isGroupOwner) {
                    ServerSocket().use { ss ->
                        ss.reuseAddress = true
                        ss.bind(InetSocketAddress(info.groupOwnerAddress, PORT))
                        ss.soTimeout = 30_000
                        ss.accept().use { s -> session(s, opener = false, all = all) }
                    }
                } else {
                    var s: Socket? = null
                    for (attempt in 1..15) {
                        try { s = Socket().apply { connect(InetSocketAddress(info.groupOwnerAddress, PORT), 3_000) }; break }
                        catch (_: Exception) { Thread.sleep(1_000) }
                    }
                    (s ?: throw java.io.IOException("nearby device is not listening")).use { session(it, opener = true, all = all) }
                }
                text = "synced: got ${r.received.size}, sent ${r.sent.size}" + if (r.failed.isNotEmpty()) ", ${r.failed.size} broken" else ""
            } catch (x: Exception) {
                text = "sync stopped: ${x.message}"
            }
            h.post {
                p2p.removeGroup(ch, null)                  // close the Wi-Fi Direct link right away
                sessionRunning.set(false); busy.set(false)
                prefs(this).edit().putLong("lastSync", System.currentTimeMillis()).apply()
                setStatus(text)
                advertised = ""; advertise()               // new digest for everyone else nearby
            }
        }
    }

    private fun session(s: Socket, opener: Boolean, all: Boolean): QueueSync.Result {
        s.soTimeout = 60_000; s.tcpNoDelay = true
        return QueueSync.run(store, s.getInputStream(), s.getOutputStream(), opener, all) { setStatus(it) }
    }

    // ---------- status ----------

    private fun idleText(): String {
        val n = peers.values.count { System.currentTimeMillis() - it.seen < PEER_FRESH_MS }
        return if (n == 0) "looking for nearby devices" else "$n nearby device(s)"
    }

    private fun setStatus(s: String) {
        prefs(this).edit().putString("status", s).apply()
        if (s != "off") getSystemService(NotificationManager::class.java).notify(NOTE_ID, note(s))
    }

    private fun note(text: String): Notification {
        val nm = getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL) == null)
            nm.createNotificationChannel(NotificationChannel(CHANNEL, "Queue sync", NotificationManager.IMPORTANCE_MIN))
        val open = android.app.PendingIntent.getActivity(this, 0,
            Intent(this, io.github.themasihzn.kolauncher.MainActivity::class.java), android.app.PendingIntent.FLAG_IMMUTABLE)
        return Notification.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle("Queue sync").setContentText(text)
            .setContentIntent(open).setOngoing(true).build()
    }
}
