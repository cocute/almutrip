package es.almudevar.ntrip

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** Separa el flujo en tramas RTCM 3 y comprueba el CRC‑24Q. */
class Rtcm3Parser(private val onMessage: (type: Int, payload: ByteArray) -> Unit) {
    private val buf = ByteArray(1100)
    private var pos = 0
    private var need = 0

    fun feed(data: ByteArray, len: Int) {
        for (i in 0 until len) push(data[i])
    }

    private fun push(b: Byte) {
        val v = b.toInt() and 0xFF
        if (pos == 0) {
            if (v != 0xD3) return
            buf[0] = b; pos = 1; return
        }
        buf[pos++] = b
        if (pos == 3) {
            if ((buf[1].toInt() and 0xFC) != 0) { pos = 0; return } // 6 bits reservados deben ser 0
            val l = ((buf[1].toInt() and 0x03) shl 8) or (buf[2].toInt() and 0xFF)
            need = l + 6
            return
        }
        if (pos > 3 && pos == need) {
            val crc = Rtcm3.crc24q(buf, 0, need - 3)
            val got = ((buf[need - 3].toInt() and 0xFF) shl 16) or
                    ((buf[need - 2].toInt() and 0xFF) shl 8) or
                    (buf[need - 1].toInt() and 0xFF)
            if (crc == got) {
                val len = need - 6
                if (len >= 2) {
                    val type = ((buf[3].toInt() and 0xFF) shl 4) or ((buf[4].toInt() and 0xFF) shr 4)
                    onMessage(type, buf.copyOfRange(3, 3 + len))
                }
            } else {
                AppState.badFrames++
            }
            pos = 0
        }
    }
}

object Rtcm3 {
    private val table = IntArray(256).also { t ->
        for (i in 0..255) {
            var c = i shl 16
            repeat(8) {
                c = c shl 1
                if (c and 0x1000000 != 0) c = c xor 0x1864CFB
            }
            t[i] = c and 0xFFFFFF
        }
    }

    fun crc24q(d: ByteArray, off: Int, len: Int): Int {
        var crc = 0
        for (i in off until off + len) {
            crc = ((crc shl 8) and 0xFFFFFF) xor table[((crc shr 16) xor (d[i].toInt() and 0xFF)) and 0xFF]
        }
        return crc
    }

    private fun bits(d: ByteArray, pos: Int, len: Int): Long {
        var r = 0L
        for (i in pos until pos + len) {
            r = (r shl 1) or ((d[i / 8].toInt() shr (7 - i % 8)) and 1).toLong()
        }
        return r
    }

    private fun sbits(d: ByteArray, pos: Int, len: Int): Long {
        val u = bits(d, pos, len)
        return if (u and (1L shl (len - 1)) != 0L) u - (1L shl len) else u
    }

    /** Devuelve (id estación, [lat, lon, h]) de un 1005/1006. */
    fun decodeStation(p: ByteArray): Pair<Int, DoubleArray>? {
        if (p.size < 19) return null
        val id = bits(p, 12, 12).toInt()
        val x = sbits(p, 34, 38) * 0.0001
        val y = sbits(p, 74, 38) * 0.0001
        val z = sbits(p, 114, 38) * 0.0001
        if (x == 0.0 && y == 0.0 && z == 0.0) return null
        return id to ecefToLlh(x, y, z)
    }

    fun ecefToLlh(x: Double, y: Double, z: Double): DoubleArray {
        val a = 6378137.0
        val f = 1 / 298.257223563
        val e2 = f * (2 - f)
        val p = sqrt(x * x + y * y)
        var lat = atan2(z, p * (1 - e2))
        var h = 0.0
        repeat(6) {
            val s = sin(lat)
            val n = a / sqrt(1 - e2 * s * s)
            h = p / cos(lat) - n
            lat = atan2(z, p * (1 - e2 * n / (n + h)))
        }
        return doubleArrayOf(Math.toDegrees(lat), Math.toDegrees(atan2(y, x)), h)
    }

    fun distanceKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6371.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
                cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2) * sin(dLon / 2)
        return 2 * r * atan2(sqrt(a), sqrt(1 - a))
    }

    fun name(type: Int): String = when (type) {
        1001, 1002, 1003, 1004 -> tr(R.string.rt_gps_legacy)
        1005 -> tr(R.string.rt_base)
        1006 -> tr(R.string.rt_base_ant)
        1007, 1008 -> tr(R.string.rt_antenna)
        1009, 1010, 1011, 1012 -> tr(R.string.rt_glo_legacy)
        1013 -> tr(R.string.rt_sysparams)
        1019 -> tr(R.string.rt_eph_gps)
        1020 -> tr(R.string.rt_eph_glo)
        1033 -> tr(R.string.rt_rx_ant)
        1042 -> tr(R.string.rt_eph_bds)
        1045, 1046 -> tr(R.string.rt_eph_gal)
        in 1071..1077 -> "GPS MSM${type - 1070}"
        in 1081..1087 -> "GLONASS MSM${type - 1080}"
        in 1091..1097 -> "Galileo MSM${type - 1090}"
        in 1101..1107 -> "SBAS MSM${type - 1100}"
        in 1111..1117 -> "QZSS MSM${type - 1110}"
        in 1121..1127 -> "BeiDou MSM${type - 1120}"
        1230 -> tr(R.string.rt_glo_bias)
        in 4000..4095 -> tr(R.string.rt_proprietary)
        else -> ""
    }
}
