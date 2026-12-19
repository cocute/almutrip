package es.almudevar.ntrip

import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.Socket

/**
 * Conexión al caster: descarga correcciones, las pasa a [sink] y envía la GGA periódicamente.
 * Se reconecta sola si [Config.autoReconnect] está activo.
 */
class NtripClient(
    private val cfg: Config,
    private val sink: (ByteArray, Int) -> Unit,
    private val ggaProvider: () -> String?,
) {
    @Volatile private var stopped = false
    @Volatile private var socket: Socket? = null
    private var thread: Thread? = null
    private val parser = Rtcm3Parser { type, payload -> AppState.onRtcm(type, payload) }

    fun start() {
        thread = Thread({ loop() }, "ntrip-caster").also { it.start() }
    }

    fun stop() {
        stopped = true
        try { socket?.close() } catch (_: Exception) {}
        thread?.interrupt()
    }

    private fun loop() {
        var delay = 2_000L
        while (!stopped) {
            try {
                session()
            } catch (e: Exception) {
                if (!stopped) {
                    val msg = when (e) {
                        is java.net.SocketTimeoutException -> tr(R.string.err_timeout)
                        is java.net.UnknownHostException -> tr(R.string.err_unknown_host, cfg.host)
                        is java.net.ConnectException -> tr(R.string.err_connect, "${cfg.host}:${cfg.port}")
                        else -> e.message ?: e.javaClass.simpleName
                    }
                    AppState.log("Caster: $msg")
                    AppState.casterStatus = tr(R.string.error_fmt, msg); AppState.casterError = true
                }
            }
            if (stopped || !cfg.autoReconnect) break
            // si la sesión duró más de 1 min, reiniciamos la espera
            if (AppState.lastDataTime > 0 && System.currentTimeMillis() - AppState.lastDataTime < 5_000) delay = 2_000L
            AppState.reconnects.incrementAndGet()
            AppState.casterStatus = tr(R.string.st_reconnecting, (delay / 1000).toInt())
            try { Thread.sleep(delay) } catch (_: InterruptedException) { break }
            delay = minOf(delay * 2, 30_000L)
        }
        AppState.connectedSince = 0
        if (stopped || !cfg.autoReconnect) AppState.casterStatus = tr(R.string.disconnected)
    }

    private fun session() {
        AppState.casterStatus = tr(R.string.st_connecting_to, "${cfg.host}:${cfg.port}")
        val s = NtripIo.connect(cfg.host, cfg.port)
        socket = s
        var ggaThread: Thread? = null
        try {
            val out = s.getOutputStream()
            val ins = s.getInputStream().buffered(8192)
            val body: InputStream
            if (cfg.protocol == Protocol.TCP) {
                // Servidor TCP directo: solo dirección y puerto, los datos llegan sin cabecera
                body = ins
                AppState.log(tr(R.string.log_tcp_direct, "${cfg.host}:${cfg.port}"))
            } else {
                val path = "/" + cfg.mount.trim().removePrefix("/")
                out.write(NtripIo.request(path, cfg.host, cfg.port, cfg.user, cfg.pass, cfg.protocol == Protocol.NTRIP2))
                out.flush()

                val head = NtripIo.readHead(ins)
                when {
                    head.isSourcetable -> throw IOException(tr(R.string.err_mount_missing, cfg.mount))
                    head.code == 401 -> throw IOException(tr(R.string.err_auth))
                    head.code == 403 -> throw IOException(tr(R.string.err_forbidden))
                    head.code == 404 -> throw IOException(tr(R.string.err_not_found))
                    head.code != 200 -> throw IOException(tr(R.string.err_response, head.statusLine))
                }
                body = if (head.chunked) ChunkedInputStream(ins) else ins
                AppState.log(tr(R.string.log_connected_to, "${cfg.host}:${cfg.port}/${cfg.mount} (${head.statusLine})"))
            }

            s.soTimeout = 30_000 // si en 30 s no llega nada, reconectamos
            AppState.connectedSince = System.currentTimeMillis()
            AppState.casterError = false
            AppState.casterStatus = tr(R.string.st_connected, if (cfg.protocol == Protocol.TCP) "TCP ${cfg.host}:${cfg.port}" else cfg.mount)

            if (cfg.ggaSource != GgaSource.NONE) {
                ggaThread = Thread({ ggaLoop(out) }, "ntrip-gga").also { it.start() }
            }

            val buf = ByteArray(4096)
            while (!stopped) {
                val n = body.read(buf)
                if (n < 0) throw IOException(tr(R.string.err_closed))
                if (n > 0) {
                    AppState.onData(n)
                    parser.feed(buf, n)
                    AppState.sampleBytes(buf, n)
                    sink(buf, n)
                }
            }
        } finally {
            ggaThread?.interrupt()
            try { s.close() } catch (_: Exception) {}
            socket = null
            AppState.connectedSince = 0
        }
    }

    private fun ggaLoop(out: OutputStream) {
        var warned = false
        try {
            while (!stopped && !Thread.currentThread().isInterrupted) {
                val g = ggaProvider()
                if (g == null) {
                    if (!warned) { AppState.log(tr(R.string.log_waiting_gga)); warned = true }
                    Thread.sleep(1_000)
                    continue
                }
                synchronized(out) {
                    out.write(g.toByteArray(Charsets.US_ASCII))
                    out.flush()
                }
                AppState.ggaSent.incrementAndGet()
                AppState.lastGgaSentTime = System.currentTimeMillis()
                Thread.sleep(maxOf(1, cfg.ggaInterval) * 1_000L)
            }
        } catch (_: InterruptedException) {
        } catch (e: IOException) {
            if (!stopped) AppState.log(tr(R.string.log_gga_error, e.message ?: ""))
        }
    }
}
