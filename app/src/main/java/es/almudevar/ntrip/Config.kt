package es.almudevar.ntrip

import android.content.Context

/** Origen de la posición GGA que se envía al caster. */
object GgaSource { const val RECEIVER = 0; const val PHONE = 1; const val MANUAL = 2; const val NONE = 3 }

/** Cómo se entregan las correcciones al receptor. */
/** Tipo de servidor de correcciones. */
object Protocol { const val NTRIP1 = 0; const val NTRIP2 = 1; const val TCP = 2 }

/** Formato RTCM esperado (solo informativo: los datos se pasan tal cual al receptor). */
object RtcmFormat {
    const val AUTO = 0; const val V2 = 1; const val V30 = 2; const val V31 = 3; const val V32 = 4
    fun names() = listOf(tr(R.string.fmt_auto), "RTCM 2.x", "RTCM 3.0", "RTCM 3.1", "RTCM 3.2 / 3.3 (MSM)")

    /** Intenta deducir el formato del texto de la tabla del caster ("RTCM 3.1", "RTCM3.2"…). */
    fun fromText(t: String): Int {
        val u = t.uppercase().replace(" ", "").replace("_", "")
        return when {
            u.contains("RTCM2") || u.contains("RTCMV2") -> V2
            u.contains("RTCM3.0") || u == "RTCM3" -> V30
            u.contains("RTCM3.1") -> V31
            u.contains("RTCM3.2") || u.contains("RTCM3.3") || u.contains("MSM") -> V32
            else -> AUTO
        }
    }
}

object Output { const val USB = 0; const val BLUETOOTH = 1; const val TCP = 2; const val NONE = 3 }

data class Config(
    val host: String = "",
    val port: Int = 2101,
    val user: String = "",
    val pass: String = "",
    val mount: String = "",
    val protocol: Int = Protocol.NTRIP1,
    val rtcmFormat: Int = RtcmFormat.AUTO,
    val profileName: String = "",
    val ggaSource: Int = GgaSource.RECEIVER,
    val ggaInterval: Int = 10,
    val manualLat: Double = 42.0436,
    val manualLon: Double = -0.5786,
    val output: Int = Output.USB,
    val baud: Int = 115200,
    val btAddress: String = "",
    val btName: String = "",
    val tcpPort: Int = 2102,
    val nmeaShare: Boolean = false,
    val nmeaSharePort: Int = 9999,
    val autoReconnect: Boolean = true,
    val keepScreenOn: Boolean = true,
    val autoRestart: Boolean = true,
    /** Minutos sin receptor conectado antes de desconectar y cerrar (0 = nunca). */
    val autoStopMin: Int = 0,
)

object Prefs {
    private const val NAME = "config"

    fun load(ctx: Context): Config {
        val p = ctx.getSharedPreferences(NAME, Context.MODE_PRIVATE)
        val d = Config()
        return Config(
            host = p.getString("host", d.host) ?: "",
            port = p.getInt("port", d.port),
            user = p.getString("user", d.user) ?: "",
            pass = p.getString("pass", d.pass) ?: "",
            mount = p.getString("mount", d.mount) ?: "",
            protocol = p.getInt("protocol", if (p.getBoolean("v2", false)) Protocol.NTRIP2 else Protocol.NTRIP1),
            rtcmFormat = p.getInt("rtcmFormat", d.rtcmFormat),
            profileName = p.getString("profileName", "") ?: "",
            ggaSource = p.getInt("ggaSource", d.ggaSource),
            ggaInterval = p.getInt("ggaInterval", d.ggaInterval),
            manualLat = p.getString("lat", d.manualLat.toString())?.toDoubleOrNull() ?: d.manualLat,
            manualLon = p.getString("lon", d.manualLon.toString())?.toDoubleOrNull() ?: d.manualLon,
            output = p.getInt("output", d.output),
            baud = p.getInt("baud", d.baud),
            btAddress = p.getString("btAddress", d.btAddress) ?: "",
            btName = p.getString("btName", d.btName) ?: "",
            tcpPort = p.getInt("tcpPort", d.tcpPort),
            nmeaShare = p.getBoolean("nmeaShare", d.nmeaShare),
            nmeaSharePort = p.getInt("nmeaSharePort", d.nmeaSharePort),
            autoReconnect = p.getBoolean("autoReconnect", d.autoReconnect),
            keepScreenOn = p.getBoolean("keepScreenOn", d.keepScreenOn),
            autoRestart = p.getBoolean("autoRestart", d.autoRestart),
            autoStopMin = p.getInt("autoStopMin", d.autoStopMin),
        )
    }

    fun save(ctx: Context, c: Config) {
        ctx.getSharedPreferences(NAME, Context.MODE_PRIVATE).edit()
            .putString("host", c.host)
            .putInt("port", c.port)
            .putString("user", c.user)
            .putString("pass", c.pass)
            .putString("mount", c.mount)
            .putInt("protocol", c.protocol)
            .putInt("rtcmFormat", c.rtcmFormat)
            .putString("profileName", c.profileName)
            .putInt("ggaSource", c.ggaSource)
            .putInt("ggaInterval", c.ggaInterval)
            .putString("lat", c.manualLat.toString())
            .putString("lon", c.manualLon.toString())
            .putInt("output", c.output)
            .putInt("baud", c.baud)
            .putString("btAddress", c.btAddress)
            .putString("btName", c.btName)
            .putInt("tcpPort", c.tcpPort)
            .putBoolean("nmeaShare", c.nmeaShare)
            .putInt("nmeaSharePort", c.nmeaSharePort)
            .putBoolean("autoReconnect", c.autoReconnect)
            .putBoolean("keepScreenOn", c.keepScreenOn)
            .putBoolean("autoRestart", c.autoRestart)
            .putInt("autoStopMin", c.autoStopMin)
            .apply()
    }

    /** true mientras el usuario quiere estar conectado (para volver a arrancar si Android mata la app). */
    fun setWantRunning(ctx: Context, on: Boolean) =
        ctx.getSharedPreferences(NAME, Context.MODE_PRIVATE).edit().putBoolean("wantRunning", on).apply()

    /** El auto-apagado se puede cambiar con la app conectada: se guarda y se aplica al momento. */
    fun setAutoStop(ctx: Context, min: Int) =
        ctx.getSharedPreferences(NAME, Context.MODE_PRIVATE).edit().putInt("autoStopMin", min).apply()

    fun autoStop(ctx: Context) =
        ctx.getSharedPreferences(NAME, Context.MODE_PRIVATE).getInt("autoStopMin", 0)

    fun batteryAsked(ctx: Context) =
        ctx.getSharedPreferences(NAME, Context.MODE_PRIVATE).getBoolean("batteryAsked", false)

    fun setBatteryAsked(ctx: Context) =
        ctx.getSharedPreferences(NAME, Context.MODE_PRIVATE).edit().putBoolean("batteryAsked", true).apply()

    fun wantRunning(ctx: Context) =
        ctx.getSharedPreferences(NAME, Context.MODE_PRIVATE).getBoolean("wantRunning", false)
}
