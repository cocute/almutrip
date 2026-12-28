package es.almudevar.ntrip

import android.location.Location
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

class RtcmStat(@Volatile var count: Int = 0, @Volatile var last: Long = 0L)

/** Estado compartido entre el servicio y la pantalla. */
object AppState {
    @Volatile var running = false
    /** La pantalla abierta se registra aquí para que el auto-apagado pueda cerrarla. */
    @Volatile var closeListener: (() -> Unit)? = null
    /** Momento en que se cerrará por falta de receptor (0 = no hay cuenta atrás). */
    @Volatile var autoStopAt = 0L
    @Volatile var casterStatus = ""
    @Volatile var casterError = false
    @Volatile var deviceOk = false
    @Volatile var deviceStatus = "—"

    val bytesIn = AtomicLong()
    @Volatile var rateBps = 0L
    /** Historial de velocidad (B/s), un valor por segundo. */
    val rateHistory = LongArray(120)
    @Volatile var rateHead = 0

    fun pushRate(v: Long) {
        rateBps = v
        rateHistory[rateHead] = v
        rateHead = (rateHead + 1) % rateHistory.size
    }
    @Volatile var connectedSince = 0L
    @Volatile var lastDataTime = 0L
    val reconnects = AtomicInteger()
    val ggaSent = AtomicInteger()
    @Volatile var lastGgaSentTime = 0L

    val rtcm = ConcurrentHashMap<Int, RtcmStat>()
    @Volatile var badFrames = 0

    /** Última GGA del receptor (posición + calidad). */
    @Volatile var fix: GgaInfo? = null
    @Volatile var fixTime = 0L
    /** Última frase GGA válida del receptor, lista para mandar al caster. */
    @Volatile var receiverGga: String? = null

    @Volatile var phoneLocation: Location? = null

    /** Estación base (de los mensajes 1005/1006): lat, lon, altura. */
    @Volatile var basePos: DoubleArray? = null
    @Volatile var baseId = -1

    // Para detectar RTCM 2 (bytes "6 de 8": 0x40..0x7F)
    private val sampled = AtomicLong()
    private val sixOfEight = AtomicLong()

    fun sampleBytes(b: ByteArray, n: Int) {
        if (sampled.get() > 20_000) return
        var c = 0
        for (i in 0 until n) { val v = b[i].toInt() and 0xFF; if (v in 0x40..0x7F) c++ }
        sampled.addAndGet(n.toLong()); sixOfEight.addAndGet(c.toLong())
    }

    /** Formato RTCM que realmente está llegando, o null si aún no se sabe. */
    fun detectedFormat(): Int? {
        val types = rtcm.keys.filter { it < 4000 }
        if (types.isNotEmpty()) {
            return when {
                types.any { it in 1071..1137 } -> RtcmFormat.V32
                types.any { it in 1014..1039 } -> RtcmFormat.V31
                else -> RtcmFormat.V30
            }
        }
        val n = sampled.get()
        if (n > 2_000 && rtcm.isEmpty() && sixOfEight.get() > n * 0.9) return RtcmFormat.V2
        return null
    }

    private val logLines = ArrayDeque<String>()
    private val timeFmt = SimpleDateFormat("HH:mm:ss", Locale.US)

    fun log(msg: String) {
        synchronized(logLines) {
            logLines.addFirst("${timeFmt.format(Date())}  $msg")
            while (logLines.size > 80) logLines.removeLast()
        }
    }

    fun logText(): String = synchronized(logLines) { logLines.joinToString("\n") }

    fun clearLog() = synchronized(logLines) { logLines.clear() }

    fun onData(n: Int) {
        bytesIn.addAndGet(n.toLong())
        lastDataTime = System.currentTimeMillis()
    }

    fun onRtcm(type: Int, payload: ByteArray) {
        val st = rtcm.getOrPut(type) { RtcmStat() }
        st.count++
        st.last = System.currentTimeMillis()
        if (type == 1005 || type == 1006) {
            Rtcm3.decodeStation(payload)?.let { (id, llh) ->
                if (baseId != id) log(tr(R.string.log_base, id, "%.6f, %.6f".format(Locale.US, llh[0], llh[1])))
                baseId = id
                basePos = llh
            }
        }
    }

    fun resetSession() {
        bytesIn.set(0); rateBps = 0; rateHistory.fill(0); connectedSince = 0; lastDataTime = 0
        reconnects.set(0); ggaSent.set(0); lastGgaSentTime = 0
        rtcm.clear(); badFrames = 0
        sampled.set(0); sixOfEight.set(0)
        basePos = null; baseId = -1
        fix = null; fixTime = 0; receiverGga = null
        deviceStatus = "—"
        casterError = false; deviceOk = false
    }
}
