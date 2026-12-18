package es.almudevar.ntrip

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.content.Intent
import android.hardware.usb.UsbManager
import com.hoho.android.usbserial.driver.UsbSerialPort
import com.hoho.android.usbserial.driver.UsbSerialProber
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.UUID
import java.util.concurrent.CopyOnWriteArrayList

/** Enlace con el receptor: recibe correcciones (write) y devuelve lo que manda el receptor (onData). */
abstract class DeviceLink(protected val onData: (ByteArray, Int) -> Unit) {
    @Volatile protected var closed = false
    @Volatile var isOpen = false
        protected set

    abstract val label: String
    abstract fun open()
    /** Bloquea leyendo hasta error o cierre. */
    abstract fun readLoop()
    abstract fun write(b: ByteArray, len: Int)
    open fun close() { closed = true; isOpen = false }
}

// ---------------------------------------------------------------- USB serie
class UsbLink(private val ctx: Context, private val baud: Int, onData: (ByteArray, Int) -> Unit) : DeviceLink(onData) {
    private val usb = ctx.getSystemService(Context.USB_SERVICE) as UsbManager
    @Volatile private var port: UsbSerialPort? = null
    private var deviceName = "USB"
    override val label get() = "$deviceName @ $baud"

    override fun open() {
        val drv = UsbSerialProber.getDefaultProber().findAllDrivers(usb).firstOrNull()
            ?: throw IOException("No hay receptor USB conectado (¿cable OTG?)")
        deviceName = drv.device.productName ?: drv.javaClass.simpleName.removeSuffix("Driver")
        if (!usb.hasPermission(drv.device)) {
            requestPermission(ctx)
            throw IOException("Falta permiso USB: acepta el aviso en pantalla")
        }
        val conn = usb.openDevice(drv.device) ?: throw IOException("No se pudo abrir el dispositivo USB")
        val p = drv.ports[0]
        p.open(conn)
        p.setParameters(baud, 8, UsbSerialPort.STOPBITS_1, UsbSerialPort.PARITY_NONE)
        try { p.setDTR(true); p.setRTS(true) } catch (_: Exception) {}
        port = p
        isOpen = true
    }

    override fun readLoop() {
        val buf = ByteArray(4096)
        while (!closed) {
            val p = port ?: break
            val n = p.read(buf, 500)
            if (n > 0) onData(buf, n)
        }
    }

    override fun write(b: ByteArray, len: Int) {
        val p = port ?: return
        if (!isOpen) return
        try { p.write(b.copyOf(len), 1000) } catch (e: IOException) {
            AppState.log("USB: error al escribir (${e.message})")
        }
    }

    override fun close() {
        super.close()
        try { port?.close() } catch (_: Exception) {}
        port = null
    }

    companion object {
        const val ACTION_USB_PERMISSION = "es.almudevar.ntrip.USB_PERMISSION"
        private var lastRequest = 0L

        /** Pide permiso para el primer adaptador serie encontrado. Devuelve su nombre o null. */
        fun requestPermission(ctx: Context): String? {
            val usb = ctx.getSystemService(Context.USB_SERVICE) as UsbManager
            val drv = UsbSerialProber.getDefaultProber().findAllDrivers(usb).firstOrNull() ?: return null
            val name = drv.device.productName ?: drv.javaClass.simpleName
            if (usb.hasPermission(drv.device)) return "$name (con permiso)"
            val now = System.currentTimeMillis()
            if (now - lastRequest < 15_000) return name
            lastRequest = now
            val intent = Intent(ACTION_USB_PERMISSION).setPackage(ctx.packageName)
            val pi = PendingIntent.getBroadcast(ctx, 0, intent, PendingIntent.FLAG_MUTABLE)
            usb.requestPermission(drv.device, pi)
            return name
        }
    }
}

// ---------------------------------------------------------------- Bluetooth SPP
@SuppressLint("MissingPermission")
class BtLink(private val ctx: Context, private val address: String, private val btName: String, onData: (ByteArray, Int) -> Unit) : DeviceLink(onData) {
    @Volatile private var socket: BluetoothSocket? = null
    @Volatile private var out: OutputStream? = null
    private var ins: InputStream? = null
    override val label get() = "Bluetooth ${btName.ifEmpty { address }}"

    override fun open() {
        if (address.isEmpty()) throw IOException("Elige un dispositivo Bluetooth")
        val adapter = ctx.getSystemService(BluetoothManager::class.java)?.adapter
            ?: throw IOException("Este móvil no tiene Bluetooth")
        if (!adapter.isEnabled) throw IOException("El Bluetooth está apagado")
        val dev = adapter.getRemoteDevice(address)
        try { adapter.cancelDiscovery() } catch (_: Exception) {}
        var s: BluetoothSocket = dev.createRfcommSocketToServiceRecord(SPP)
        try {
            s.connect()
        } catch (e: IOException) {
            try { s.close() } catch (_: Exception) {}
            // Plan B habitual para módulos HC‑05 y similares: canal 1 directo
            s = dev.javaClass.getMethod("createRfcommSocket", Int::class.javaPrimitiveType).invoke(dev, 1) as BluetoothSocket
            s.connect()
        }
        socket = s
        ins = s.inputStream
        out = s.outputStream
        isOpen = true
    }

    override fun readLoop() {
        val buf = ByteArray(4096)
        val i = ins ?: return
        while (!closed) {
            val n = i.read(buf)
            if (n < 0) throw IOException("Bluetooth desconectado")
            if (n > 0) onData(buf, n)
        }
    }

    override fun write(b: ByteArray, len: Int) {
        val o = out ?: return
        try { o.write(b, 0, len); o.flush() } catch (e: IOException) {
            AppState.log("Bluetooth: error al escribir (${e.message})")
            try { socket?.close() } catch (_: Exception) {}
        }
    }

    override fun close() {
        super.close()
        try { socket?.close() } catch (_: Exception) {}
        socket = null; out = null; ins = null
    }

    companion object {
        val SPP: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
    }
}

// ---------------------------------------------------------------- Servidor TCP local
/**
 * Servidor TCP en el móvil. Lo que se escribe se manda a todos los clientes conectados;
 * lo que mandan los clientes llega por onData (p. ej. NMEA de un receptor puenteado).
 */
class TcpServerLink(private val port: Int, onData: (ByteArray, Int) -> Unit, private val what: String = "TCP") : DeviceLink(onData) {
    @Volatile private var server: ServerSocket? = null
    private val clients = CopyOnWriteArrayList<Socket>()
    override val label get() = "$what :$port (${clients.size} cliente/s)"
    val clientCount get() = clients.size

    override fun open() {
        val ss = ServerSocket()
        ss.reuseAddress = true
        ss.bind(InetSocketAddress(port))
        server = ss
        isOpen = true
    }

    override fun readLoop() {
        val ss = server ?: return
        while (!closed) {
            val c = ss.accept()
            c.tcpNoDelay = true
            clients.add(c)
            AppState.log("$what: cliente conectado ${c.inetAddress.hostAddress}")
            Thread({
                val buf = ByteArray(2048)
                try {
                    val i = c.getInputStream()
                    while (!closed) {
                        val n = i.read(buf)
                        if (n < 0) break
                        if (n > 0) onData(buf, n)
                    }
                } catch (_: Exception) {
                } finally {
                    clients.remove(c)
                    try { c.close() } catch (_: Exception) {}
                }
            }, "tcp-client").start()
        }
    }

    override fun write(b: ByteArray, len: Int) {
        for (c in clients) {
            try { c.getOutputStream().write(b, 0, len) } catch (_: Exception) {
                clients.remove(c)
                try { c.close() } catch (_: Exception) {}
            }
        }
    }

    override fun close() {
        super.close()
        try { server?.close() } catch (_: Exception) {}
        for (c in clients) try { c.close() } catch (_: Exception) {}
        clients.clear()
    }
}
