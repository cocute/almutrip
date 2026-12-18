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
                        is java.net.SocketTimeoutException -> "Sin datos del caster (tiempo agotado)"
                        is java.net.UnknownHostException -> "No se encuentra el servidor ${cfg.host} (¿hay internet?)"
                        is java.net.ConnectException -> "No se pudo conectar a ${cfg.host}:${cfg.port}"
                        else -> e.message ?: e.javaClass.simpleName
                    }
                    AppState.log("Caster: $msg")
                    AppState.casterStatus = "Error: $msg"
                }
            }
            if (stopped || !cfg.autoReconnect) break
            // si la sesión duró más de 1 min, reiniciamos la espera
            if (AppState.lastDataTime > 0 && System.currentTimeMillis() - AppState.lastDataTime < 5_000) delay = 2_000L
            AppState.reconnects.incrementAndGet()
            AppState.casterStatus = "Reconectando en ${delay / 1000} s…"
            try { Thread.sleep(delay) } catch (_: InterruptedException) { break }
            delay = minOf(delay * 2, 30_000L)
        }
        AppState.connectedSince = 0
        if (stopped || !cfg.autoReconnect) AppState.casterStatus = "Desconectado"
    }

    private fun session() {
        AppState.casterStatus = "Conectando a ${cfg.host}:${cfg.port}…"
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
                AppState.log("Conectado por TCP directo a ${cfg.host}:${cfg.port}")
            } else {
                val path = "/" + cfg.mount.trim().removePrefix("/")
                out.write(NtripIo.request(path, cfg.host, cfg.port, cfg.user, cfg.pass, cfg.protocol == Protocol.NTRIP2))
                out.flush()

                val head = NtripIo.readHead(ins)
                when {
                    head.isSourcetable -> throw IOException("El punto de montaje '${cfg.mount}' no existe")
                    head.code == 401 -> throw IOException("Usuario o contraseña incorrectos (401)")
                    head.code == 403 -> throw IOException("Acceso denegado (403)")
                    head.code == 404 -> throw IOException("Punto de montaje no encontrado (404)")
                    head.code != 200 -> throw IOException("Respuesta del caster: ${head.statusLine}")
                }
                body = if (head.chunked) ChunkedInputStream(ins) else ins
                AppState.log("Conectado a ${cfg.host}:${cfg.port}/${cfg.mount} (${head.statusLine})")
            }

            s.soTimeout = 30_000 // si en 30 s no llega nada, reconectamos
            AppState.connectedSince = System.currentTimeMillis()
            AppState.casterStatus = if (cfg.protocol == Protocol.TCP) "Conectado · TCP ${cfg.host}:${cfg.port}" else "Conectado · ${cfg.mount}"

            if (cfg.ggaSource != GgaSource.NONE) {
                ggaThread = Thread({ ggaLoop(out) }, "ntrip-gga").also { it.start() }
            }

            val buf = ByteArray(4096)
            while (!stopped) {
                val n = body.read(buf)
                if (n < 0) throw IOException("El caster cerró la conexión")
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
                    if (!warned) { AppState.log("Esperando posición para enviar GGA…"); warned = true }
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
            if (!stopped) AppState.log("Error enviando GGA: ${e.message}")
        }
    }
}
