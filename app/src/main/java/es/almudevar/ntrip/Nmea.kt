package es.almudevar.ntrip

import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.floor

data class GgaInfo(
    val lat: Double,
    val lon: Double,
    val alt: Double,
    val quality: Int,
    val sats: Int,
    val hdop: Double,
    val age: Double?,
)

object Nmea {

    fun checksumOk(line: String): Boolean {
        if (!line.startsWith("$")) return false
        val star = line.lastIndexOf('*')
        if (star < 0 || star + 3 > line.length) return false
        var cs = 0
        for (i in 1 until star) cs = cs xor line[i].code
        val given = line.substring(star + 1, star + 3).toIntOrNull(16) ?: return false
        return cs == given
    }

    fun parseGga(line: String): GgaInfo? {
        val f = line.substringBefore('*').split(',')
        if (f.size < 10 || !f[0].endsWith("GGA")) return null
        val quality = f[6].toIntOrNull() ?: 0
        val lat = parseCoord(f[2], 2) ?: return GgaInfo(0.0, 0.0, 0.0, 0, f[7].toIntOrNull() ?: 0, 99.0, null)
        val lon = parseCoord(f[4], 3) ?: return null
        return GgaInfo(
            lat = if (f[3] == "S") -lat else lat,
            lon = if (f[5] == "W") -lon else lon,
            alt = f[9].toDoubleOrNull() ?: 0.0,
            quality = quality,
            sats = f[7].toIntOrNull() ?: 0,
            hdop = f[8].toDoubleOrNull() ?: 99.0,
            age = if (f.size > 13) f[13].toDoubleOrNull() else null,
        )
    }

    private fun parseCoord(s: String, degDigits: Int): Double? {
        if (s.length < degDigits + 2) return null
        val deg = s.substring(0, degDigits).toDoubleOrNull() ?: return null
        val min = s.substring(degDigits).toDoubleOrNull() ?: return null
        return deg + min / 60.0
    }

    /** Construye una frase $GPGGA con CRLF. */
    fun buildGga(lat: Double, lon: Double, alt: Double, quality: Int = 1, sats: Int = 12, hdop: Double = 1.0): String {
        val c = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        val time = String.format(
            Locale.US, "%02d%02d%02d.%02d",
            c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE), c.get(Calendar.SECOND), c.get(Calendar.MILLISECOND) / 10
        )
        val la = abs(lat); val ld = floor(la).toInt()
        val lo = abs(lon); val od = floor(lo).toInt()
        val latStr = String.format(Locale.US, "%02d%010.7f", ld, (la - ld) * 60.0)
        val lonStr = String.format(Locale.US, "%03d%010.7f", od, (lo - od) * 60.0)
        val body = String.format(
            Locale.US, "GPGGA,%s,%s,%s,%s,%s,%d,%02d,%.1f,%.3f,M,0.000,M,,",
            time, latStr, if (lat >= 0) "N" else "S", lonStr, if (lon >= 0) "E" else "W",
            quality, sats, hdop, alt
        )
        var cs = 0
        for (ch in body) cs = cs xor ch.code
        return "$" + body + "*" + String.format(Locale.US, "%02X", cs) + "\r\n"
    }

    fun qualityName(q: Int): String = when (q) {
        0 -> tr(R.string.q0)
        1 -> tr(R.string.q1)
        2 -> tr(R.string.q2)
        3 -> tr(R.string.q3)
        4 -> tr(R.string.q4)
        5 -> tr(R.string.q5)
        6 -> tr(R.string.q6)
        7 -> tr(R.string.q7)
        8 -> tr(R.string.q8)
        else -> tr(R.string.q_other, q)
    }

    /** Junta los bytes del receptor en líneas NMEA, ignorando binario (RTCM, UBX…). */
    class LineAssembler(private val onLine: (String) -> Unit) {
        private val sb = StringBuilder(128)

        @Synchronized
        fun feed(data: ByteArray, len: Int) {
            for (i in 0 until len) {
                val v = data[i].toInt() and 0xFF
                when {
                    v == '$'.code -> { sb.setLength(0); sb.append('$') }
                    v == '\n'.code || v == '\r'.code -> {
                        if (sb.length > 6) onLine(sb.toString())
                        sb.setLength(0)
                    }
                    v in 32..126 -> {
                        if (sb.isNotEmpty()) {
                            sb.append(v.toChar())
                            if (sb.length > 120) sb.setLength(0)
                        }
                    }
                    else -> sb.setLength(0)
                }
            }
        }
    }
}
