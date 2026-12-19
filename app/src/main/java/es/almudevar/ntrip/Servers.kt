package es.almudevar.ntrip

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Un servidor guardado en el gestor. */
data class ServerProfile(
    val name: String,
    val host: String,
    val port: Int,
    val user: String,
    val pass: String,
    val mount: String,
    val protocol: Int,
    val rtcmFormat: Int,
) {
    fun summary(): String {
        val type = when (protocol) {
            Protocol.NTRIP2 -> "NTRIP 2.0"
            Protocol.TCP -> tr(R.string.tag_tcp_direct)
            else -> "NTRIP 1.0"
        }
        val mp = if (protocol == Protocol.TCP || mount.isEmpty()) "" else "/$mount"
        val fmt = if (rtcmFormat == RtcmFormat.AUTO) "" else " · " + RtcmFormat.names()[rtcmFormat]
        return "$type · $host:$port$mp$fmt"
    }

    fun toJson(): JSONObject = JSONObject()
        .put("name", name).put("host", host).put("port", port)
        .put("user", user).put("pass", pass).put("mount", mount)
        .put("protocol", protocol).put("rtcmFormat", rtcmFormat)

    companion object {
        fun fromJson(o: JSONObject) = ServerProfile(
            name = o.optString("name"),
            host = o.optString("host"),
            port = o.optInt("port", 2101),
            user = o.optString("user"),
            pass = o.optString("pass"),
            mount = o.optString("mount"),
            protocol = o.optInt("protocol", Protocol.NTRIP1),
            rtcmFormat = o.optInt("rtcmFormat", RtcmFormat.AUTO),
        )
    }
}

/** Lista de servidores guardada en el móvil. */
object ServerStore {
    private const val PREFS = "servers"
    private const val KEY = "list"

    fun load(ctx: Context): MutableList<ServerProfile> {
        val raw = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "[]") ?: "[]"
        val out = ArrayList<ServerProfile>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) out.add(ServerProfile.fromJson(arr.getJSONObject(i)))
        } catch (_: Exception) {}
        return out
    }

    fun save(ctx: Context, list: List<ServerProfile>) {
        val arr = JSONArray()
        list.forEach { arr.put(it.toJson()) }
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, arr.toString()).apply()
    }

    /** Guarda o sustituye (por nombre). */
    fun upsert(ctx: Context, p: ServerProfile) {
        val list = load(ctx)
        val i = list.indexOfFirst { it.name.equals(p.name, ignoreCase = true) }
        if (i >= 0) list[i] = p else list.add(p)
        save(ctx, list.sortedBy { it.name.lowercase() })
    }

    fun delete(ctx: Context, name: String) {
        save(ctx, load(ctx).filterNot { it.name == name })
    }
}
