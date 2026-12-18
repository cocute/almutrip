package es.almudevar.ntrip

import android.content.Context

/** Origen de la posición GGA que se envía al caster. */
object GgaSource { const val RECEIVER = 0; const val PHONE = 1; const val MANUAL = 2; const val NONE = 3 }

/** Cómo se entregan las correcciones al receptor. */
object Output { const val USB = 0; const val BLUETOOTH = 1; const val TCP = 2; const val NONE = 3 }

data class Config(
    val host: String = "",
    val port: Int = 2101,
    val user: String = "",
    val pass: String = "",
    val mount: String = "",
    val ntripV2: Boolean = false,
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
            ntripV2 = p.getBoolean("v2", d.ntripV2),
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
        )
    }

    fun save(ctx: Context, c: Config) {
        ctx.getSharedPreferences(NAME, Context.MODE_PRIVATE).edit()
            .putString("host", c.host)
            .putInt("port", c.port)
            .putString("user", c.user)
            .putString("pass", c.pass)
            .putString("mount", c.mount)
            .putBoolean("v2", c.ntripV2)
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
            .apply()
    }
}
