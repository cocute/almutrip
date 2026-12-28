package es.almudevar.ntrip

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.wifi.WifiManager
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat

class NtripService : Service() {

    companion object {
        private const val ACTION_STOP = "es.almudevar.ntrip.STOP"
        private const val CHANNEL = "ntrip"
        private const val NOTIF_ID = 1

        fun start(ctx: Context) {
            ContextCompat.startForegroundService(ctx, Intent(ctx, NtripService::class.java))
        }

        fun stop(ctx: Context) {
            ctx.startService(Intent(ctx, NtripService::class.java).setAction(ACTION_STOP))
        }
    }

    private lateinit var cfg: Config
    private var client: NtripClient? = null
    @Volatile private var link: DeviceLink? = null
    @Volatile private var share: TcpServerLink? = null
    private var deviceThread: Thread? = null
    private var shareThread: Thread? = null
    @Volatile private var stopping = false
    private var wakeLock: PowerManager.WakeLock? = null
    private var wifiLock: WifiManager.WifiLock? = null
    private val handler = Handler(Looper.getMainLooper())
    private var lastBytes = 0L
    private var tickCount = 0
    private var lastNotifText = ""
    private var lastRoverSeen = 0L

    private val nmea = Nmea.LineAssembler { onNmeaLine(it) }

    private val locationListener = object : LocationListener {
        override fun onLocationChanged(location: Location) { AppState.phoneLocation = location }
        @Deprecated("Deprecated in Java")
        override fun onStatusChanged(provider: String?, status: Int, extras: android.os.Bundle?) {}
        override fun onProviderEnabled(provider: String) {}
        override fun onProviderDisabled(provider: String) {}
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            Prefs.setWantRunning(this, false)
            shutdown()
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }
        if (AppState.running) return START_STICKY

        cfg = Prefs.load(this)
        // intent == null: Android ha vuelto a arrancar el servicio tras cerrarlo
        if (intent == null && (!Prefs.wantRunning(this) || !cfg.autoRestart)) {
            stopSelf()
            return START_NOT_STICKY
        }
        createChannel()
        var types = ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE
        if (hasLocationPermission()) types = types or ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
        try {
            ServiceCompat.startForeground(this, NOTIF_ID, buildNotification(tr(R.string.st_starting)), types)
        } catch (e: Exception) {
            // Por si el sistema rechaza el tipo "location": arrancamos solo como dispositivo conectado
            try {
                ServiceCompat.startForeground(this, NOTIF_ID, buildNotification(tr(R.string.st_starting)),
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE)
            } catch (e2: Exception) {
                AppState.log(tr(R.string.log_bg_denied))
                stopSelf()
                return START_NOT_STICKY
            }
        }
        Prefs.setWantRunning(this, true)
        if (intent == null) AppState.log(tr(R.string.log_restarted))

        AppState.resetSession()
        lastRoverSeen = System.currentTimeMillis()
        AppState.running = true
        stopping = false
        AppState.log(tr(R.string.log_start, "${cfg.host}:${cfg.port}/${cfg.mount}"))

        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "NTRIPTractor::run").apply {
            setReferenceCounted(false); acquire()
        }
        // Wifi a pleno rendimiento solo si de verdad estamos conectados por wifi (con 4G/5G no hace falta)
        try {
            val cm = getSystemService(android.net.ConnectivityManager::class.java)
            val onWifi = cm.getNetworkCapabilities(cm.activeNetwork)
                ?.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI) == true
            if (onWifi) {
                val wm = applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
                @Suppress("DEPRECATION")
                wifiLock = wm.createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, "NTRIPTractor::wifi").apply {
                    setReferenceCounted(false); acquire()
                }
            }
        } catch (_: Exception) {}

        if (cfg.ggaSource == GgaSource.PHONE) startPhoneGps()
        startDevice()
        if (cfg.nmeaShare && cfg.output != Output.TCP) startShare()

        client = NtripClient(cfg, sink = { b, n -> link?.write(b, n) }, ggaProvider = { currentGga() }).also { it.start() }

        handler.post(tick)
        return START_STICKY
    }

    /** Al quitar la app de recientes el servicio sigue funcionando. */
    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        if (AppState.running) AppState.log(tr(R.string.log_task_removed))
    }

    override fun onDestroy() {
        shutdown()
        super.onDestroy()
    }

    private fun shutdown() {
        if (!AppState.running) return
        stopping = true
        AppState.running = false
        AppState.autoStopAt = 0
        handler.removeCallbacks(tick)
        client?.stop(); client = null
        link?.close(); link = null
        deviceThread?.interrupt(); deviceThread = null
        share?.close(); share = null
        shareThread?.interrupt(); shareThread = null
        try { (getSystemService(Context.LOCATION_SERVICE) as LocationManager).removeUpdates(locationListener) } catch (_: Exception) {}
        try { wakeLock?.release() } catch (_: Exception) {}
        wakeLock = null
        try { wifiLock?.release() } catch (_: Exception) {}
        wifiLock = null
        AppState.casterStatus = tr(R.string.disconnected)
        AppState.deviceStatus = "—"
        AppState.rateBps = 0
        AppState.log(tr(R.string.log_stopped))
    }

    // ------------------------------------------------------------------ receptor
    private fun makeLink(): DeviceLink? {
        val onData: (ByteArray, Int) -> Unit = { b, n -> nmea.feed(b, n) }
        return when (cfg.output) {
            Output.USB -> UsbLink(this, cfg.baud, onData)
            Output.BLUETOOTH -> BtLink(this, cfg.btAddress, cfg.btName, onData)
            Output.TCP -> TcpServerLink(cfg.tcpPort, onData, tr(R.string.out_tcp))
            else -> null
        }
    }

    private fun startDevice() {
        if (cfg.output == Output.NONE) {
            AppState.deviceStatus = tr(R.string.dev_none)
            return
        }
        deviceThread = Thread({
            var lastErr = ""
            while (!stopping) {
                val l = makeLink() ?: break
                link = l
                try {
                    AppState.deviceOk = false
                    AppState.deviceStatus = tr(R.string.dev_opening, l.label)
                    l.open()
                    AppState.deviceStatus = tr(R.string.dev_connected, l.label); AppState.deviceOk = true
                    AppState.log(tr(R.string.log_rx_connected, l.label))
                    lastErr = ""
                    l.readLoop()
                } catch (e: Exception) {
                    if (!stopping) {
                        val msg = e.message ?: e.javaClass.simpleName
                        AppState.deviceOk = false
                        AppState.deviceStatus = tr(R.string.dev_error, msg)
                        if (msg != lastErr) AppState.log(tr(R.string.dev_error, msg))
                        lastErr = msg
                    }
                }
                l.close()
                if (stopping) break
                try { Thread.sleep(3_000) } catch (_: InterruptedException) { break }
            }
        }, "ntrip-device").also { it.start() }
    }

    private fun startShare() {
        val s = TcpServerLink(cfg.nmeaSharePort, { _, _ -> }, "NMEA")
        share = s
        shareThread = Thread({
            try { s.open(); AppState.log(tr(R.string.log_sharing, cfg.nmeaSharePort)); s.readLoop() }
            catch (e: Exception) { if (!stopping) AppState.log("NMEA TCP: ${e.message}") }
        }, "nmea-share").also { it.start() }
    }

    private fun onNmeaLine(line: String) {
        if (!Nmea.checksumOk(line)) return
        share?.let { val b = (line + "\r\n").toByteArray(Charsets.US_ASCII); it.write(b, b.size) }
        if (line.length > 6 && line.substring(3, 6) == "GGA") {
            val g = Nmea.parseGga(line) ?: return
            AppState.fix = g
            AppState.fixTime = System.currentTimeMillis()
            if (g.quality > 0) AppState.receiverGga = line + "\r\n"
        }
    }

    // ------------------------------------------------------------------ GGA
    private fun currentGga(): String? = when (cfg.ggaSource) {
        GgaSource.RECEIVER -> {
            val fresh = System.currentTimeMillis() - AppState.fixTime < 10_000
            if (fresh) AppState.receiverGga else null
        }
        GgaSource.PHONE -> AppState.phoneLocation?.let {
            Nmea.buildGga(it.latitude, it.longitude, it.altitude, 1, 10, 1.0)
        }
        GgaSource.MANUAL -> Nmea.buildGga(cfg.manualLat, cfg.manualLon, 0.0)
        else -> null
    }

    private fun hasLocationPermission() =
        ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    private fun startPhoneGps() {
        if (!hasLocationPermission()) {
            AppState.log(tr(R.string.log_no_loc_perm))
            return
        }
        val lm = getSystemService(Context.LOCATION_SERVICE) as LocationManager
        try {
            // Solo hace falta una posición por cada GGA enviada: el GPS del móvil es lo que más batería gasta
            val everyMs = maxOf(5, cfg.ggaInterval) * 1000L
            lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, everyMs, 0f, locationListener, Looper.getMainLooper())
            AppState.phoneLocation = lm.getLastKnownLocation(LocationManager.GPS_PROVIDER)
        } catch (e: Exception) {
            AppState.log(tr(R.string.log_phone_gps, e.message ?: ""))
        }
    }

    // ------------------------------------------------------------------ notificación / reloj
    private val tick = object : Runnable {
        override fun run() {
            if (!AppState.running) return   // desconectado: el reloj se para y no vuelve a programarse
            val b = AppState.bytesIn.get()
            AppState.pushRate(b - lastBytes)
            lastBytes = b
            if (tickCount++ % 10 == 0) updateNotification()
            checkAutoStop()
            if (AppState.running) handler.postDelayed(this, 1000)
        }
    }

    /** ¿Hay algún receptor (rover) conectado ahora mismo? */
    private fun roverConnected(): Boolean {
        val l = link ?: return false
        return if (l is TcpServerLink) l.clientCount > 0 else AppState.deviceOk
    }

    /** Auto-apagado: si pasa el tiempo configurado sin receptor, desconecta y cierra la app. */
    private fun checkAutoStop() {
        if (!AppState.running) return
        val now = System.currentTimeMillis()
        val limitMin = Prefs.autoStop(this)   // se lee siempre: vale aunque se cambie estando conectado
        if (roverConnected()) { lastRoverSeen = now; AppState.autoStopAt = 0; return }
        if (limitMin <= 0) { AppState.autoStopAt = 0; return }
        AppState.autoStopAt = lastRoverSeen + limitMin * 60_000L
        if (now < AppState.autoStopAt) return
        AppState.autoStopAt = 0
        val t = if (limitMin >= 60) "${limitMin / 60} h" else "$limitMin min"
        AppState.log(tr(R.string.log_autostop, t))
        Prefs.setWantRunning(this, false)
        shutdown()
        AppState.closeListener?.invoke()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun updateNotification() {
        val f = AppState.fix
        val fresh = System.currentTimeMillis() - AppState.fixTime < 5_000
        val fixTxt = if (f != null && fresh) Nmea.qualityName(f.quality) else tr(R.string.notif_no_nmea)
        // Solo se redibuja la notificación cuando cambia algo (fijo/flotante, conexión…)
        val text = "$fixTxt · ${AppState.casterStatus}"
        if (text == lastNotifText) return
        lastNotifText = text
        try {
            getSystemService(NotificationManager::class.java).notify(NOTIF_ID, buildNotification(text))
        } catch (_: Exception) {}
    }

    private fun createChannel() {
        val nm = getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL) == null) {
            nm.createNotificationChannel(NotificationChannel(CHANNEL, tr(R.string.channel_name), NotificationManager.IMPORTANCE_LOW))
        }
    }

    private fun buildNotification(text: String) = NotificationCompat.Builder(this, CHANNEL)
        .setSmallIcon(R.drawable.ic_stat)
        .setContentTitle("NTRIP Tractor")
        .setContentText(text)
        .setOngoing(true)
        .setOnlyAlertOnce(true)
        .setCategory(NotificationCompat.CATEGORY_SERVICE)
        .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
        .setColor(0xFF2E7D32.toInt())
        .setContentIntent(
            PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        )
        .addAction(
            0, tr(R.string.stop),
            PendingIntent.getService(
                this, 1, Intent(this, NtripService::class.java).setAction(ACTION_STOP), PendingIntent.FLAG_IMMUTABLE
            )
        )
        .build()
}
