package es.almudevar.ntrip

import android.util.Base64
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.InetSocketAddress
import java.net.Socket

class HttpHead(val statusLine: String, val headers: Map<String, String>) {
    val isIcy get() = statusLine.startsWith("ICY 200")
    val code: Int get() = if (isIcy) 200 else statusLine.split(' ').getOrNull(1)?.toIntOrNull() ?: 0
    val chunked get() = headers["transfer-encoding"]?.contains("chunked", ignoreCase = true) == true
    val isSourcetable get() = statusLine.startsWith("SOURCETABLE") ||
            headers["content-type"]?.contains("sourcetable", ignoreCase = true) == true
}

object NtripIo {
    const val AGENT = "NTRIP NTRIPTractor/1.4"

    fun connect(host: String, port: Int): Socket {
        val s = Socket()
        s.tcpNoDelay = true
        s.keepAlive = true
        s.connect(InetSocketAddress(host, port), 10_000)
        s.soTimeout = 15_000
        return s
    }

    fun request(path: String, host: String, port: Int, user: String, pass: String, v2: Boolean): ByteArray {
        val sb = StringBuilder()
        sb.append("GET ").append(path).append(if (v2) " HTTP/1.1\r\n" else " HTTP/1.0\r\n")
        sb.append("Host: ").append(host).append(':').append(port).append("\r\n")
        if (v2) sb.append("Ntrip-Version: Ntrip/2.0\r\n")
        sb.append("User-Agent: ").append(AGENT).append("\r\n")
        if (user.isNotEmpty()) {
            val token = Base64.encodeToString("$user:$pass".toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
            sb.append("Authorization: Basic ").append(token).append("\r\n")
        }
        sb.append("Accept: */*\r\n")
        sb.append("Connection: close\r\n\r\n")
        return sb.toString().toByteArray(Charsets.ISO_8859_1)
    }

    /** Lee una línea terminada en LF (quita CR). null si fin de flujo. */
    fun readLine(ins: InputStream): String? {
        val bo = ByteArrayOutputStream(80)
        while (true) {
            val c = ins.read()
            if (c < 0) return if (bo.size() == 0) null else bo.toString("ISO-8859-1")
            if (c == '\n'.code) break
            if (c != '\r'.code) bo.write(c)
            if (bo.size() > 4096) break
        }
        return bo.toString("ISO-8859-1")
    }

    fun readHead(ins: InputStream): HttpHead {
        val status = readLine(ins) ?: throw IOException("El caster cerró la conexión sin responder")
        val headers = HashMap<String, String>()
        // NTRIP 1 ("ICY 200 OK"): los datos empiezan justo después.
        if (status.startsWith("ICY")) return HttpHead(status.trim(), headers)
        if (status.startsWith("SOURCETABLE")) return HttpHead(status.trim(), headers)
        while (true) {
            val l = readLine(ins) ?: break
            if (l.isEmpty()) break
            val i = l.indexOf(':')
            if (i > 0) headers[l.substring(0, i).trim().lowercase()] = l.substring(i + 1).trim()
        }
        return HttpHead(status.trim(), headers)
    }
}

/** Decodifica "Transfer-Encoding: chunked" (NTRIP 2). */
class ChunkedInputStream(private val ins: InputStream) : InputStream() {
    private var remaining = 0
    private var eof = false

    override fun read(): Int {
        val b = ByteArray(1)
        val n = read(b, 0, 1)
        return if (n <= 0) -1 else b[0].toInt() and 0xFF
    }

    override fun read(b: ByteArray, off: Int, len: Int): Int {
        if (eof) return -1
        if (remaining == 0) {
            var line = NtripIo.readLine(ins) ?: run { eof = true; return -1 }
            while (line.isBlank()) line = NtripIo.readLine(ins) ?: run { eof = true; return -1 }
            val size = line.substringBefore(';').trim().toIntOrNull(16) ?: run { eof = true; return -1 }
            if (size == 0) { eof = true; return -1 }
            remaining = size
        }
        val n = ins.read(b, off, minOf(len, remaining))
        if (n < 0) { eof = true; return -1 }
        remaining -= n
        return n
    }
}

data class MountPoint(
    val name: String,
    val identifier: String,
    val format: String,
    val details: String,
    val nav: String,
    val country: String,
    val lat: Double,
    val lon: Double,
    val needsGga: Boolean,
)

object Sourcetable {
    fun fetch(host: String, port: Int, user: String, pass: String, v2: Boolean): List<MountPoint> {
        return NtripIo.connect(host, port).use { s ->
            s.getOutputStream().apply { write(NtripIo.request("/", host, port, user, pass, v2)); flush() }
            val ins = s.getInputStream().buffered()
            val head = NtripIo.readHead(ins)
            if (head.code == 401) throw IOException("Usuario o contraseña incorrectos (401)")
            if (!head.isSourcetable && head.code != 200) throw IOException("Respuesta: ${head.statusLine}")
            val body: InputStream = if (head.chunked) ChunkedInputStream(ins) else ins
            val list = ArrayList<MountPoint>()
            while (true) {
                val l = NtripIo.readLine(body) ?: break
                if (l.startsWith("ENDSOURCETABLE")) break
                if (!l.startsWith("STR;")) continue
                val f = l.split(';')
                fun g(i: Int) = f.getOrNull(i)?.trim() ?: ""
                list.add(
                    MountPoint(
                        name = g(1), identifier = g(2), format = g(3), details = g(4),
                        nav = g(6), country = g(8),
                        lat = g(9).toDoubleOrNull() ?: 0.0,
                        lon = g(10).toDoubleOrNull() ?: 0.0,
                        needsGga = g(11) == "1",
                    )
                )
            }
            list
        }
    }
}
