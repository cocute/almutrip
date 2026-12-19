package es.almudevar.ntrip

import android.content.Context
import kotlin.math.sin
import kotlin.random.Random

/**
 * Modo demostración: rellena la pantalla con datos simulados para sacar capturas
 * (Google Play) sin receptor ni caster. Solo se activa con:
 *   adb shell am start -n es.almudevar.ntrip/.MainActivity --ez demo true
 */
object Demo {
    val config = Config(
        host = "caster.ejemplo.com", port = 2101, user = "javier", pass = "demodemo",
        mount = "ALMU00", protocol = Protocol.NTRIP1, rtcmFormat = RtcmFormat.V32,
        profileName = "Base Almudévar",
        ggaSource = GgaSource.RECEIVER, ggaInterval = 10,
        output = Output.USB, baud = 115200,
        nmeaShare = true, nmeaSharePort = 9999,
        autoReconnect = true, keepScreenOn = true, autoRestart = true,
    )

    val servers get() = listOf(
        ServerProfile("Base Almudévar", "caster.ejemplo.com", 2101, "javier", "x", "ALMU00", Protocol.NTRIP1, RtcmFormat.V32),
        ServerProfile(tr(R.string.demo_network), "red.ejemplo.es", 2102, "javier", "x", "VRS_RTCM31", Protocol.NTRIP2, RtcmFormat.V31),
        ServerProfile(tr(R.string.demo_own), "192.168.1.50", 5000, "", "", "", Protocol.TCP, RtcmFormat.AUTO),
    )

    private var t = 0
    private val types = mapOf(1005 to 0.1, 1033 to 0.1, 1074 to 1.0, 1084 to 1.0, 1094 to 1.0, 1124 to 1.0, 1230 to 0.2)

    fun start(ctx: Context) {
        AppState.resetSession()
        AppState.running = true
        val now = System.currentTimeMillis()
        AppState.connectedSince = now - (47 * 60 + 12) * 1000L
        AppState.casterStatus = tr(R.string.st_connected, "ALMU00")
        AppState.deviceStatus = tr(R.string.dev_connected, "u-blox GNSS receiver @ 115200"); AppState.deviceOk = true
        AppState.basePos = doubleArrayOf(42.0811, -0.5318, 418.0)
        AppState.baseId = 2741
        AppState.bytesIn.set(3_120_000)
        AppState.ggaSent.set(283)
        for ((ty, f) in types) AppState.rtcm[ty] = RtcmStat((2832 * f).toInt(), now)
        for (i in 0 until AppState.rateHistory.size) AppState.pushRate(rate(i))
        AppState.clearLog()
        listOf(
            tr(R.string.log_start, "caster.ejemplo.com:2101/ALMU00"),
            tr(R.string.log_rx_connected, "u-blox GNSS receiver @ 115200"),
            tr(R.string.log_connected_to, "caster.ejemplo.com:2101/ALMU00 (ICY 200 OK)"),
            tr(R.string.log_base, 2741, "42.081100, -0.531800"),
            tr(R.string.log_sharing, 9999),
            tr(R.string.log_client, "NMEA", "127.0.0.1"),
        ).forEach { AppState.log(it) }
        tick()
    }

    private fun rate(i: Int) = (1080 + 140 * sin(i / 7.0) + Random.nextInt(-60, 60)).toLong()

    fun tick() {
        t++
        val now = System.currentTimeMillis()
        val r = rate(t)
        AppState.bytesIn.addAndGet(r)
        AppState.lastDataTime = now
        AppState.pushRate(r)
        for ((ty, f) in types) {
            if (f >= 1.0 || t % 10 == 0) {
                val st = AppState.rtcm.getOrPut(ty) { RtcmStat() }
                st.count++; st.last = now
            }
        }
        if (t % 10 == 1) { AppState.ggaSent.incrementAndGet(); AppState.lastGgaSentTime = now }
        AppState.fix = GgaInfo(
            lat = 42.0436127 + Random.nextDouble(-2e-8, 2e-8),
            lon = -0.5786342 + Random.nextDouble(-2e-8, 2e-8),
            alt = 412.36, quality = 4, sats = 24, hdop = 0.6, age = 1.0,
        )
        AppState.fixTime = now
    }
}
