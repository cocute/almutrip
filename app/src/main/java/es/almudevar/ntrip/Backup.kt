package es.almudevar.ntrip

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Copia de seguridad de servidores y ajustes en un archivo JSON. */
object Backup {

    fun fileName(): String =
        "NTRIP-Tractor-copia-" + SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) + ".json"

    fun toJson(ctx: Context): String {
        val c = Prefs.load(ctx)
        val servers = JSONArray()
        ServerStore.load(ctx).forEach { servers.put(it.toJson()) }
        val actual = ServerProfile(c.profileName, c.host, c.port, c.user, c.pass, c.mount, c.protocol, c.rtcmFormat)
        val ajustes = JSONObject()
            .put("ggaSource", c.ggaSource).put("ggaInterval", c.ggaInterval)
            .put("manualLat", c.manualLat).put("manualLon", c.manualLon)
            .put("output", c.output).put("baud", c.baud)
            .put("btAddress", c.btAddress).put("btName", c.btName)
            .put("tcpPort", c.tcpPort)
            .put("nmeaShare", c.nmeaShare).put("nmeaSharePort", c.nmeaSharePort)
            .put("autoReconnect", c.autoReconnect).put("keepScreenOn", c.keepScreenOn)
            .put("autoRestart", c.autoRestart)
            .put("autoStopMin", c.autoStopMin)
        return JSONObject()
            .put("app", "NTRIP Tractor")
            .put("formato", 1)
            .put("fecha", SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date()))
            .put("servidores", servers)
            .put("conexionActual", actual.toJson())
            .put("ajustes", ajustes)
            .toString(2)
    }

    /** Devuelve el número de servidores importados. */
    fun fromJson(ctx: Context, text: String): Int {
        val o = try { JSONObject(text) } catch (e: Exception) {
            throw IllegalArgumentException(tr(R.string.err_not_backup))
        }
        val arr = o.optJSONArray("servidores")
            ?: throw IllegalArgumentException(tr(R.string.err_not_backup))
        var n = 0
        for (i in 0 until arr.length()) {
            val p = ServerProfile.fromJson(arr.getJSONObject(i))
            if (p.name.isNotBlank() && p.host.isNotBlank()) { ServerStore.upsert(ctx, p); n++ }
        }
        var c = Prefs.load(ctx)
        o.optJSONObject("ajustes")?.let { a ->
            c = c.copy(
                ggaSource = a.optInt("ggaSource", c.ggaSource),
                ggaInterval = a.optInt("ggaInterval", c.ggaInterval),
                manualLat = a.optDouble("manualLat", c.manualLat),
                manualLon = a.optDouble("manualLon", c.manualLon),
                output = a.optInt("output", c.output),
                baud = a.optInt("baud", c.baud),
                btAddress = a.optString("btAddress", c.btAddress),
                btName = a.optString("btName", c.btName),
                tcpPort = a.optInt("tcpPort", c.tcpPort),
                nmeaShare = a.optBoolean("nmeaShare", c.nmeaShare),
                nmeaSharePort = a.optInt("nmeaSharePort", c.nmeaSharePort),
                autoReconnect = a.optBoolean("autoReconnect", c.autoReconnect),
                keepScreenOn = a.optBoolean("keepScreenOn", c.keepScreenOn),
                autoRestart = a.optBoolean("autoRestart", c.autoRestart),
                autoStopMin = a.optInt("autoStopMin", c.autoStopMin),
            )
        }
        o.optJSONObject("conexionActual")?.let { j ->
            val p = ServerProfile.fromJson(j)
            if (p.host.isNotBlank()) {
                c = c.copy(host = p.host, port = p.port, user = p.user, pass = p.pass, mount = p.mount,
                    protocol = p.protocol, rtcmFormat = p.rtcmFormat, profileName = p.name)
            }
        }
        Prefs.save(ctx, c)
        return n
    }
}
