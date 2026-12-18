package es.almudevar.ntrip

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Color
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.view.View
import android.view.WindowManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.textfield.MaterialAutoCompleteTextView
import java.util.Locale

/** Desplegable Material con índice seleccionado. */
class Dropdown(private val view: MaterialAutoCompleteTextView) {
    private var items: List<String> = emptyList()
    var onChange: ((Int) -> Unit)? = null
    var index: Int = 0
        set(v) {
            field = if (items.isEmpty()) 0 else v.coerceIn(0, items.size - 1)
            view.setText(items.getOrNull(field) ?: "", false)
        }

    init {
        view.setOnItemClickListener { _, _, pos, _ ->
            index = pos
            onChange?.invoke(pos)
        }
    }

    fun setItems(list: List<String>) {
        items = list
        view.setSimpleItems(list.toTypedArray())
        index = index
    }
}

class MainActivity : AppCompatActivity() {

    // ---- Estado
    private lateinit var txtSubtitle: TextView
    private lateinit var dotState: View
    private lateinit var txtState: TextView
    private lateinit var heroCard: MaterialCardView
    private lateinit var txtFix: TextView
    private lateinit var txtFixDetail: TextView
    private lateinit var btnStart: MaterialButton
    private lateinit var tileSats: TextView
    private lateinit var tileHdop: TextView
    private lateinit var tileAge: TextView
    private lateinit var tileBase: TextView
    private lateinit var tileBaseLabel: TextView
    private lateinit var dotCaster: View
    private lateinit var dotDevice: View
    private lateinit var dotGga: View
    private lateinit var txtCaster: TextView
    private lateinit var txtDevice: TextView
    private lateinit var txtGga: TextView
    private lateinit var txtRate: TextView
    private lateinit var txtBytes: TextView
    private lateinit var txtUptime: TextView
    private lateinit var txtExtra: TextView
    private lateinit var spark: SparklineView
    private lateinit var txtFormat: TextView
    private lateinit var txtRtcm: TextView
    private lateinit var txtLog: TextView

    // ---- Servidor
    private lateinit var txtProfile: TextView
    private lateinit var txtProfileSummary: TextView
    private lateinit var ddProtocol: Dropdown
    private lateinit var ddFormat: Dropdown
    private lateinit var edHost: EditText
    private lateinit var edPort: EditText
    private lateinit var edUser: EditText
    private lateinit var edPass: EditText
    private lateinit var edMount: EditText

    // ---- Receptor
    private lateinit var ddOutput: Dropdown
    private lateinit var ddBaud: Dropdown
    private lateinit var ddBt: Dropdown
    private lateinit var ddGga: Dropdown
    private lateinit var edTcpPort: EditText
    private lateinit var edGgaInterval: EditText
    private lateinit var edLat: EditText
    private lateinit var edLon: EditText
    private lateinit var chkReconnect: MaterialSwitch
    private lateinit var chkAutoStart: MaterialSwitch
    private lateinit var chkScreen: MaterialSwitch
    private lateinit var chkShare: MaterialSwitch
    private lateinit var edSharePort: EditText
    private lateinit var txtBattery: TextView

    private val pages = mutableMapOf<Int, View>()
    private val bauds = listOf(4800, 9600, 19200, 38400, 57600, 115200, 230400, 460800, 921600)
    private var btDevices: List<Pair<String, String>> = emptyList()
    private var savedBtAddress = ""
    private var savedBtName = ""
    private var currentProfile = ""
    private var lastLog = ""

    private val handler = Handler(Looper.getMainLooper())
    private val uiTick = object : Runnable {
        override fun run() { refreshStatus(); handler.postDelayed(this, 500) }
    }

    // ================================================================== ciclo de vida
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        bindViews()
        setupDropdowns()
        loadConfig(Prefs.load(this))
        setupNavigation()

        btnStart.setOnClickListener { toggle() }
        findViewById<View>(R.id.btnMounts).setOnClickListener { showMountpoints() }
        findViewById<View>(R.id.btnServers).setOnClickListener { showServerManager() }
        findViewById<View>(R.id.btnSaveServer).setOnClickListener { askSaveServer(currentProfile) }
        findViewById<View>(R.id.btnNewServer).setOnClickListener { newServer() }
        findViewById<View>(R.id.btnBtRefresh).setOnClickListener { refreshBt(true) }
        findViewById<View>(R.id.btnUsbPerm).setOnClickListener {
            val r = UsbLink.requestPermission(this)
            toast(r?.let { "Receptor USB: $it" } ?: "No se detecta ningún adaptador USB serie")
        }
        findViewById<View>(R.id.btnHere).setOnClickListener { useCurrentPosition() }
        findViewById<View>(R.id.btnBattery).setOnClickListener { askIgnoreBattery() }
        findViewById<View>(R.id.btnAppSettings).setOnClickListener {
            startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
        }
        findViewById<View>(R.id.btnCopyLog).setOnClickListener {
            getSystemService(ClipboardManager::class.java)
                .setPrimaryClip(ClipData.newPlainText("AlmuNTRIP", AppState.logText()))
            toast("Registro copiado")
        }
        findViewById<View>(R.id.btnClearLog).setOnClickListener { AppState.clearLog(); lastLog = "x" }
        chkShare.setOnCheckedChangeListener { _, _ -> updateVisibility() }
        chkScreen.setOnCheckedChangeListener { _, on -> applyScreen(on) }

        askBasicPermissions()

        // Si Android cerró la app estando conectada, volvemos a conectar
        val cfg = Prefs.load(this)
        if (!AppState.running && Prefs.wantRunning(this) && cfg.autoRestart) {
            AppState.log("Reanudando la conexión anterior")
            NtripService.start(this)
        }
    }

    override fun onResume() {
        super.onResume()
        handler.post(uiTick)
        refreshBatteryText()
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(uiTick)
        if (!AppState.running) readConfig()?.let { Prefs.save(this, it) }
    }

    // ================================================================== vistas
    private fun bindViews() {
        txtSubtitle = findViewById(R.id.txtSubtitle)
        dotState = findViewById(R.id.dotState)
        txtState = findViewById(R.id.txtState)
        heroCard = findViewById(R.id.heroCard)
        txtFix = findViewById(R.id.txtFix)
        txtFixDetail = findViewById(R.id.txtFixDetail)
        btnStart = findViewById(R.id.btnStart)
        tileSats = findViewById(R.id.tileSats)
        tileHdop = findViewById(R.id.tileHdop)
        tileAge = findViewById(R.id.tileAge)
        tileBase = findViewById(R.id.tileBase)
        tileBaseLabel = findViewById(R.id.tileBaseLabel)
        dotCaster = findViewById(R.id.dotCaster)
        dotDevice = findViewById(R.id.dotDevice)
        dotGga = findViewById(R.id.dotGga)
        txtCaster = findViewById(R.id.txtCaster)
        txtDevice = findViewById(R.id.txtDevice)
        txtGga = findViewById(R.id.txtGga)
        txtRate = findViewById(R.id.txtRate)
        txtBytes = findViewById(R.id.txtBytes)
        txtUptime = findViewById(R.id.txtUptime)
        txtExtra = findViewById(R.id.txtExtra)
        spark = findViewById(R.id.spark)
        txtFormat = findViewById(R.id.txtFormat)
        txtRtcm = findViewById(R.id.txtRtcm)
        txtLog = findViewById(R.id.txtLog)

        txtProfile = findViewById(R.id.txtProfile)
        txtProfileSummary = findViewById(R.id.txtProfileSummary)
        ddProtocol = Dropdown(findViewById(R.id.ddProtocol))
        ddFormat = Dropdown(findViewById(R.id.ddFormat))
        edHost = findViewById(R.id.edHost)
        edPort = findViewById(R.id.edPort)
        edUser = findViewById(R.id.edUser)
        edPass = findViewById(R.id.edPass)
        edMount = findViewById(R.id.edMount)

        ddOutput = Dropdown(findViewById(R.id.ddOutput))
        ddBaud = Dropdown(findViewById(R.id.ddBaud))
        ddBt = Dropdown(findViewById(R.id.ddBt))
        ddGga = Dropdown(findViewById(R.id.ddGga))
        edTcpPort = findViewById(R.id.edTcpPort)
        edGgaInterval = findViewById(R.id.edGgaInterval)
        edLat = findViewById(R.id.edLat)
        edLon = findViewById(R.id.edLon)
        chkReconnect = findViewById(R.id.chkReconnect)
        chkAutoStart = findViewById(R.id.chkAutoStart)
        chkScreen = findViewById(R.id.chkScreen)
        chkShare = findViewById(R.id.chkShare)
        edSharePort = findViewById(R.id.edSharePort)
        txtBattery = findViewById(R.id.txtBattery)

        pages[R.id.nav_status] = findViewById(R.id.pageStatus)
        pages[R.id.nav_server] = findViewById(R.id.pageServer)
        pages[R.id.nav_receiver] = findViewById(R.id.pageReceiver)
        pages[R.id.nav_log] = findViewById(R.id.pageLog)
    }

    private fun setupNavigation() {
        val nav = findViewById<BottomNavigationView>(R.id.bottomNav)
        nav.setOnItemSelectedListener { item ->
            for ((id, v) in pages) v.visibility = if (id == item.itemId) View.VISIBLE else View.GONE
            if (item.itemId != R.id.nav_status && item.itemId != R.id.nav_log) currentFocus?.clearFocus()
            true
        }
        nav.selectedItemId = R.id.nav_status
    }

    private fun setupDropdowns() {
        ddProtocol.setItems(listOf("NTRIP 1.0 (la más compatible)", "NTRIP 2.0", "TCP directo (dirección y puerto)"))
        ddFormat.setItems(RtcmFormat.names)
        ddGga.setItems(listOf("Del receptor (NMEA)", "GPS del móvil", "Posición fija manual", "No enviar"))
        ddOutput.setItems(listOf("USB (cable OTG)", "Bluetooth (SPP)", "Servidor TCP local", "Ninguno (solo monitorizar)"))
        ddBaud.setItems(bauds.map { "$it baudios" })
        ddBt.setItems(listOf("(pulsa Buscar)"))
        ddProtocol.onChange = { updateVisibility() }
        ddGga.onChange = { pos -> updateVisibility(); if (pos == GgaSource.PHONE) askLocation() }
        ddOutput.onChange = { pos -> updateVisibility(); if (pos == Output.BLUETOOTH) refreshBt(false) }
    }

    private fun updateVisibility() {
        val gga = ddGga.index
        val out = ddOutput.index
        show(R.id.rowNtrip, ddProtocol.index != Protocol.TCP)
        show(R.id.rowManual, gga == GgaSource.MANUAL)
        show(R.id.rowGgaInterval, gga != GgaSource.NONE)
        show(R.id.rowUsb, out == Output.USB)
        show(R.id.rowBt, out == Output.BLUETOOTH)
        show(R.id.rowTcp, out == Output.TCP)
        chkShare.visibility = if (out == Output.TCP) View.GONE else View.VISIBLE
        show(R.id.rowShare, chkShare.isChecked && out != Output.TCP)
        updateProfileSummary()
    }

    private fun show(id: Int, visible: Boolean) {
        findViewById<View>(id).visibility = if (visible) View.VISIBLE else View.GONE
    }

    private fun applyScreen(on: Boolean) {
        if (on) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    // ================================================================== configuración
    private fun loadConfig(c: Config) {
        edHost.setText(c.host)
        edPort.setText(c.port.toString())
        edUser.setText(c.user)
        edPass.setText(c.pass)
        edMount.setText(c.mount)
        ddProtocol.index = c.protocol
        ddFormat.index = c.rtcmFormat
        ddGga.index = c.ggaSource
        edGgaInterval.setText(c.ggaInterval.toString())
        edLat.setText(c.manualLat.toString())
        edLon.setText(c.manualLon.toString())
        ddOutput.index = c.output
        ddBaud.index = bauds.indexOf(c.baud).let { if (it < 0) bauds.indexOf(115200) else it }
        savedBtAddress = c.btAddress
        savedBtName = c.btName
        if (c.btAddress.isNotEmpty()) {
            btDevices = listOf(c.btName.ifEmpty { c.btAddress } to c.btAddress)
            ddBt.setItems(btDevices.map { "${it.first}  (${it.second})" })
            ddBt.index = 0
        }
        edTcpPort.setText(c.tcpPort.toString())
        chkReconnect.isChecked = c.autoReconnect
        chkAutoStart.isChecked = c.autoRestart
        chkScreen.isChecked = c.keepScreenOn
        chkShare.isChecked = c.nmeaShare
        edSharePort.setText(c.nmeaSharePort.toString())
        setProfileName(c.profileName)
        applyScreen(c.keepScreenOn)
        updateVisibility()
    }

    private fun readConfig(validate: Boolean = false): Config? {
        val bt = btDevices.getOrNull(ddBt.index)
        val c = Config(
            host = edHost.text.toString().trim().removePrefix("http://").removePrefix("https://").trimEnd('/'),
            port = edPort.text.toString().toIntOrNull() ?: 2101,
            user = edUser.text.toString().trim(),
            pass = edPass.text.toString(),
            mount = edMount.text.toString().trim().removePrefix("/"),
            protocol = ddProtocol.index,
            rtcmFormat = ddFormat.index,
            profileName = currentProfile,
            ggaSource = ddGga.index,
            ggaInterval = (edGgaInterval.text.toString().toIntOrNull() ?: 10).coerceIn(1, 600),
            manualLat = edLat.text.toString().replace(',', '.').toDoubleOrNull() ?: 0.0,
            manualLon = edLon.text.toString().replace(',', '.').toDoubleOrNull() ?: 0.0,
            output = ddOutput.index,
            baud = bauds.getOrElse(ddBaud.index) { 115200 },
            btAddress = bt?.second ?: savedBtAddress,
            btName = bt?.first ?: savedBtName,
            tcpPort = edTcpPort.text.toString().toIntOrNull() ?: 2102,
            nmeaShare = chkShare.isChecked,
            nmeaSharePort = edSharePort.text.toString().toIntOrNull() ?: 9999,
            autoReconnect = chkReconnect.isChecked,
            keepScreenOn = chkScreen.isChecked,
            autoRestart = chkAutoStart.isChecked,
        )
        if (validate) {
            val err = when {
                c.host.isEmpty() -> "Falta la dirección del servidor"
                c.protocol != Protocol.TCP && c.mount.isEmpty() -> "Falta el punto de montaje (pulsa «Buscar»)"
                c.output == Output.BLUETOOTH && c.btAddress.isEmpty() -> "Elige el dispositivo Bluetooth"
                c.ggaSource == GgaSource.MANUAL && c.manualLat == 0.0 && c.manualLon == 0.0 -> "Pon la latitud y longitud"
                else -> null
            }
            if (err != null) {
                toast(err)
                val page = if (err.contains("servidor") || err.contains("montaje")) R.id.nav_server else R.id.nav_receiver
                findViewById<BottomNavigationView>(R.id.bottomNav).selectedItemId = page
                return null
            }
        }
        return c
    }

    private fun toggle() {
        if (AppState.running) {
            NtripService.stop(this)
            return
        }
        val c = readConfig(validate = true) ?: return
        Prefs.save(this, c)
        if (c.output == Output.BLUETOOTH && !hasPerm(btPerm())) { askBt(); return }
        if (c.ggaSource == GgaSource.PHONE && !hasPerm(Manifest.permission.ACCESS_FINE_LOCATION)) { askLocation(); return }
        if (c.output == Output.USB) UsbLink.requestPermission(this)
        Prefs.setWantRunning(this, true)
        NtripService.start(this)
        if (!isIgnoringBattery() && !Prefs.batteryAsked(this)) {
            Prefs.setBatteryAsked(this)
            MaterialAlertDialogBuilder(this)
                .setTitle("Que no se corte en segundo plano")
                .setMessage("Para que Android no cierre la conexión con la pantalla apagada o usando otras apps, permite que AlmuNTRIP funcione sin restricciones de batería.")
                .setPositiveButton("Permitir") { _, _ -> askIgnoreBattery() }
                .setNegativeButton("Ahora no", null)
                .show()
        }
    }

    // ================================================================== batería / segundo plano
    private fun isIgnoringBattery(): Boolean =
        getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(packageName)

    @SuppressLint("BatteryLife")
    private fun askIgnoreBattery() {
        if (isIgnoringBattery()) {
            toast("Ya está sin restricciones de batería")
            return
        }
        try {
            startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName")))
        } catch (_: Exception) {
            startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        }
    }

    private fun refreshBatteryText() {
        val ok = isIgnoringBattery()
        txtBattery.text = if (ok)
            "✓ Sin restricciones de batería. La conexión sigue activa con la pantalla apagada y aunque cierres la app de recientes; solo se detiene con Desconectar."
        else
            "⚠ Android puede cortar la conexión en segundo plano. Pulsa el botón y elige «Permitir» o «Sin restricciones»."
        txtBattery.setTextColor(if (ok) Color.parseColor("#9BF8AA") else Color.parseColor("#FFB74D"))
        findViewById<View>(R.id.btnBattery).visibility = if (ok) View.GONE else View.VISIBLE
    }

    // ================================================================== puntos de montaje
    private fun showMountpoints() {
        val c = readConfig() ?: return
        if (c.host.isEmpty()) { toast("Escribe primero la dirección del servidor"); return }
        if (c.protocol == Protocol.TCP) { toast("Un servidor TCP directo no tiene lista de puntos de montaje"); return }
        toast("Descargando lista de ${c.host}…")
        Thread {
            try {
                val list = Sourcetable.fetch(c.host, c.port, c.user, c.pass, c.protocol == Protocol.NTRIP2)
                val here = currentPosition()
                val sorted = if (here != null) list.sortedBy {
                    if (it.lat == 0.0 && it.lon == 0.0) Double.MAX_VALUE else Rtcm3.distanceKm(here.first, here.second, it.lat, it.lon)
                } else list.sortedBy { it.name }
                runOnUiThread { mountDialog(sorted, here) }
            } catch (e: Exception) {
                runOnUiThread { toast("Error: ${e.message ?: e.javaClass.simpleName}") }
            }
        }.start()
    }

    private fun mountDialog(list: List<MountPoint>, here: Pair<Double, Double>?) {
        if (list.isEmpty()) { toast("El servidor no devolvió ningún punto de montaje"); return }
        val labels = list.map { m ->
            val dist = if (here != null && (m.lat != 0.0 || m.lon != 0.0))
                String.format(Locale.US, "  ·  %.1f km", Rtcm3.distanceKm(here.first, here.second, m.lat, m.lon)) else ""
            val extra = listOf(m.identifier, m.format, m.nav).filter { it.isNotEmpty() }.joinToString(" · ")
            "${m.name}$dist\n$extra"
        }.toTypedArray()
        MaterialAlertDialogBuilder(this)
            .setTitle("Puntos de montaje (${list.size})")
            .setItems(labels) { _, i ->
                edMount.setText(list[i].name)
                val f = RtcmFormat.fromText(list[i].format)
                if (f != RtcmFormat.AUTO) ddFormat.index = f
                if (list[i].needsGga && ddGga.index == GgaSource.NONE) {
                    ddGga.index = GgaSource.RECEIVER
                    updateVisibility()
                    toast("Este punto (red/VRS) necesita que se envíe la posición GGA")
                }
                updateProfileSummary()
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    // ================================================================== posición
    @SuppressLint("MissingPermission")
    private fun lastKnown(): Pair<Double, Double>? {
        if (!hasPerm(Manifest.permission.ACCESS_FINE_LOCATION) && !hasPerm(Manifest.permission.ACCESS_COARSE_LOCATION)) return null
        val lm = getSystemService(LocationManager::class.java)
        for (p in listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)) {
            try { lm.getLastKnownLocation(p)?.let { return it.latitude to it.longitude } } catch (_: Exception) {}
        }
        return null
    }

    private fun currentPosition(): Pair<Double, Double>? {
        val f = AppState.fix
        if (f != null && f.quality > 0) return f.lat to f.lon
        AppState.phoneLocation?.let { return it.latitude to it.longitude }
        lastKnown()?.let { return it }
        val lat = edLat.text.toString().toDoubleOrNull()
        val lon = edLon.text.toString().toDoubleOrNull()
        return if (lat != null && lon != null && (lat != 0.0 || lon != 0.0)) lat to lon else null
    }

    private fun useCurrentPosition() {
        if (!hasPerm(Manifest.permission.ACCESS_FINE_LOCATION)) askLocation()
        val f = AppState.fix
        val p: Pair<Double, Double>? = if (f != null && f.quality > 0) f.lat to f.lon else {
            AppState.phoneLocation?.let { it.latitude to it.longitude } ?: lastKnown()
        }
        if (p == null) { toast("Aún no hay posición disponible"); return }
        edLat.setText(String.format(Locale.US, "%.8f", p.first))
        edLon.setText(String.format(Locale.US, "%.8f", p.second))
    }

    // ================================================================== Bluetooth
    @SuppressLint("MissingPermission")
    private fun refreshBt(userAsked: Boolean) {
        if (!hasPerm(btPerm())) { askBt(); return }
        val bta = getSystemService(BluetoothManager::class.java)?.adapter
        if (bta == null) { toast("Este móvil no tiene Bluetooth"); return }
        if (!bta.isEnabled) { if (userAsked) toast("Enciende el Bluetooth"); return }
        val current = btDevices.getOrNull(ddBt.index)?.second ?: savedBtAddress
        btDevices = bta.bondedDevices.map { (it.name ?: it.address) to it.address }.sortedBy { it.first }
        if (btDevices.isEmpty()) {
            if (userAsked) toast("No hay dispositivos emparejados. Empareja el receptor en Ajustes > Bluetooth")
            ddBt.setItems(listOf("(ninguno emparejado)"))
            return
        }
        ddBt.setItems(btDevices.map { "${it.first}  (${it.second})" })
        val idx = btDevices.indexOfFirst { it.second == current }
        ddBt.index = if (idx >= 0) idx else 0
        if (userAsked) toast("${btDevices.size} dispositivo(s) emparejado(s)")
    }

    // ================================================================== gestor de servidores
    private fun setProfileName(name: String) {
        currentProfile = name
        txtProfile.text = if (name.isEmpty()) "Servidor sin guardar" else name
        updateProfileSummary()
    }

    private fun updateProfileSummary() {
        if (!::txtProfileSummary.isInitialized) return
        val c = readConfig() ?: return
        val p = ServerProfile(currentProfile, c.host, c.port, c.user, c.pass, c.mount, c.protocol, c.rtcmFormat)
        val sum = if (c.host.isEmpty()) "Rellena los datos de conexión" else p.summary()
        txtProfileSummary.text = sum
        txtSubtitle.text = if (currentProfile.isNotEmpty()) currentProfile else if (c.host.isNotEmpty()) sum else "Cliente de correcciones RTK"
    }

    private fun currentAsProfile(name: String): ServerProfile? {
        val c = readConfig() ?: return null
        return ServerProfile(name, c.host, c.port, c.user, c.pass, c.mount, c.protocol, c.rtcmFormat)
    }

    private fun applyProfile(p: ServerProfile) {
        edHost.setText(p.host)
        edPort.setText(p.port.toString())
        edUser.setText(p.user)
        edPass.setText(p.pass)
        edMount.setText(p.mount)
        ddProtocol.index = p.protocol
        ddFormat.index = p.rtcmFormat
        setProfileName(p.name)
        readConfig()?.let { Prefs.save(this, it) }
        updateVisibility()
        if (AppState.running) toast("Cargado «${p.name}». Desconecta y vuelve a conectar para usarlo")
        else toast("Servidor «${p.name}» seleccionado")
    }

    private fun showServerManager() {
        val list = ServerStore.load(this)
        if (list.isEmpty()) {
            MaterialAlertDialogBuilder(this)
                .setTitle("Mis servidores")
                .setMessage("Todavía no hay servidores guardados.\n\nRellena los datos y pulsa «Guardar» para añadirlo a la lista.")
                .setPositiveButton("Guardar el actual") { _, _ -> askSaveServer("") }
                .setNegativeButton("Cerrar", null)
                .show()
            return
        }
        val labels = list.map { (if (it.name == currentProfile) "▶  " else "") + it.name + "\n" + it.summary() }.toTypedArray()
        MaterialAlertDialogBuilder(this)
            .setTitle("Mis servidores (${list.size})")
            .setItems(labels) { _, i -> serverOptions(list[i]) }
            .setPositiveButton("Guardar el actual") { _, _ -> askSaveServer("") }
            .setNegativeButton("Cerrar", null)
            .show()
    }

    private fun serverOptions(p: ServerProfile) {
        MaterialAlertDialogBuilder(this)
            .setTitle(p.name)
            .setItems(arrayOf("Usar este servidor", "Sobrescribir con los datos actuales", "Cambiar nombre", "Duplicar", "Borrar")) { _, which ->
                when (which) {
                    0 -> applyProfile(p)
                    1 -> currentAsProfile(p.name)?.let { ServerStore.upsert(this, it); setProfileName(p.name); toast("«${p.name}» actualizado") }
                    2 -> askName("Nuevo nombre", p.name) { n ->
                        ServerStore.delete(this, p.name)
                        ServerStore.upsert(this, p.copy(name = n))
                        if (currentProfile == p.name) setProfileName(n)
                    }
                    3 -> askName("Nombre de la copia", p.name + " (copia)") { n -> ServerStore.upsert(this, p.copy(name = n)) }
                    4 -> MaterialAlertDialogBuilder(this)
                        .setMessage("¿Borrar «${p.name}» de la lista?")
                        .setPositiveButton("Borrar") { _, _ ->
                            ServerStore.delete(this, p.name)
                            if (currentProfile == p.name) setProfileName("")
                        }
                        .setNegativeButton("Cancelar", null)
                        .show()
                }
            }
            .setNegativeButton("Volver") { _, _ -> showServerManager() }
            .show()
    }

    private fun askSaveServer(suggested: String) {
        val c = readConfig() ?: return
        if (c.host.isEmpty()) { toast("Escribe primero la dirección del servidor"); return }
        val def = suggested.ifEmpty { if (c.protocol == Protocol.TCP || c.mount.isEmpty()) c.host else c.mount }
        askName("Nombre del servidor", def) { n ->
            val exists = ServerStore.load(this).any { it.name.equals(n, ignoreCase = true) && it.name != currentProfile }
            val save = {
                currentAsProfile(n)?.let { ServerStore.upsert(this, it) }
                setProfileName(n)
                readConfig()?.let { Prefs.save(this, it) }
                toast("Guardado «$n»")
            }
            if (exists) {
                MaterialAlertDialogBuilder(this)
                    .setMessage("Ya hay un servidor llamado «$n». ¿Sustituirlo?")
                    .setPositiveButton("Sustituir") { _, _ -> save() }
                    .setNegativeButton("Cancelar", null)
                    .show()
            } else save()
        }
    }

    private fun askName(title: String, initial: String, onOk: (String) -> Unit) {
        val ed = EditText(this)
        ed.setSingleLine(true)
        ed.setText(initial)
        ed.setSelectAllOnFocus(true)
        val box = FrameLayout(this)
        val pad = (20 * resources.displayMetrics.density).toInt()
        box.setPadding(pad, pad / 2, pad, 0)
        box.addView(ed)
        MaterialAlertDialogBuilder(this)
            .setTitle(title)
            .setView(box)
            .setPositiveButton("Aceptar") { _, _ ->
                val n = ed.text.toString().trim()
                if (n.isEmpty()) toast("El nombre no puede estar vacío") else onOk(n)
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun newServer() {
        edHost.setText(""); edPort.setText("2101"); edUser.setText(""); edPass.setText(""); edMount.setText("")
        ddProtocol.index = Protocol.NTRIP1
        ddFormat.index = RtcmFormat.AUTO
        setProfileName("")
        updateVisibility()
        edHost.requestFocus()
    }

    // ================================================================== estado en pantalla
    private fun tint(v: View, color: Int) { v.backgroundTintList = ColorStateList.valueOf(color) }

    private val green = Color.parseColor("#4CD07A")
    private val amber = Color.parseColor("#FFB74D")
    private val red = Color.parseColor("#EF5350")
    private val grey = Color.parseColor("#6B756C")

    private fun refreshStatus() {
        val now = System.currentTimeMillis()
        val running = AppState.running
        val connected = AppState.connectedSince > 0

        // Botón y chip superior
        if (running) {
            btnStart.text = "Desconectar"
            btnStart.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#3A2424"))
            btnStart.setTextColor(Color.parseColor("#FFB4AB"))
            btnStart.iconTint = ColorStateList.valueOf(Color.parseColor("#FFB4AB"))
        } else {
            btnStart.text = "Conectar"
            btnStart.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#7EDB8F"))
            btnStart.setTextColor(Color.parseColor("#00391A"))
            btnStart.iconTint = ColorStateList.valueOf(Color.parseColor("#00391A"))
        }
        val (stateTxt, stateCol) = when {
            !running -> "Parado" to grey
            connected && now - AppState.lastDataTime < 10_000 -> "Recibiendo" to green
            connected -> "Sin datos" to amber
            AppState.casterStatus.startsWith("Error") -> "Error" to red
            else -> "Conectando" to amber
        }
        txtState.text = stateTxt
        tint(dotState, stateCol)

        // Tarjeta principal
        val f = AppState.fix
        val fresh = f != null && now - AppState.fixTime < 5_000
        if (f != null && fresh) {
            txtFix.text = Nmea.qualityName(f.quality)
            heroCard.setCardBackgroundColor(Color.parseColor(when (f.quality) {
                4 -> "#1E7B3C"; 5 -> "#B85C00"; 2 -> "#8D7A00"; 1 -> "#A3302C"; else -> "#2B332D"
            }))
            txtFixDetail.text = String.format(Locale.US, "%.7f, %.7f · %.2f m", f.lat, f.lon, f.alt)
            tileSats.text = f.sats.toString()
            tileHdop.text = String.format(Locale.US, "%.1f", f.hdop)
            tileAge.text = f.age?.let { String.format(Locale.US, "%.1f s", it) } ?: "—"
        } else {
            heroCard.setCardBackgroundColor(Color.parseColor("#2B332D"))
            tileSats.text = "—"; tileHdop.text = "—"; tileAge.text = "—"
            if (!running) {
                txtFix.text = "PARADO"; txtFixDetail.text = "Pulsa Conectar para empezar"
            } else if (ddOutput.index == Output.NONE) {
                txtFix.text = "MONITOR"; txtFixDetail.text = "Recibiendo correcciones sin receptor"
            } else {
                txtFix.text = "SIN NMEA"
                val ph = AppState.phoneLocation
                txtFixDetail.text = if (ph != null)
                    String.format(Locale.US, "El receptor no envía posición · GPS móvil ±%.0f m", ph.accuracy)
                else "Esperando la posición del receptor"
            }
        }

        // Base
        val base = AppState.basePos
        val pos = if (f != null && fresh && f.quality > 0) f.lat to f.lon
                  else AppState.phoneLocation?.let { it.latitude to it.longitude }
        tileBaseLabel.text = if (AppState.baseId >= 0) "Base ${AppState.baseId}" else "Distancia a base"
        tileBase.text = when {
            base != null && pos != null -> String.format(Locale.US, "%.1f km", Rtcm3.distanceKm(pos.first, pos.second, base[0], base[1]))
            base != null -> "—"
            else -> "—"
        }

        // Conexión
        txtCaster.text = AppState.casterStatus
        tint(dotCaster, when {
            !running -> grey
            connected -> green
            AppState.casterStatus.startsWith("Error") -> red
            else -> amber
        })
        txtDevice.text = AppState.deviceStatus
        tint(dotDevice, when {
            !running || ddOutput.index == Output.NONE -> grey
            AppState.deviceStatus.startsWith("Conectado") -> if (fresh) green else amber
            else -> red
        })
        val ggaSrc = ddGga.index
        txtGga.text = when {
            ggaSrc == GgaSource.NONE -> "No se envía"
            !running -> listOf("Del receptor", "GPS del móvil", "Posición manual", "")[ggaSrc]
            AppState.lastGgaSentTime > 0 -> "${AppState.ggaSent.get()} enviadas · última hace ${(now - AppState.lastGgaSentTime) / 1000} s"
            else -> "Esperando posición…"
        }
        tint(dotGga, when {
            !running || ggaSrc == GgaSource.NONE -> grey
            AppState.lastGgaSentTime > 0 && now - AppState.lastGgaSentTime < 1000L * (readIntervalSec() + 5) -> green
            else -> amber
        })
        txtRate.text = fmtRate(AppState.rateBps)
        txtBytes.text = fmtBytes(AppState.bytesIn.get())
        txtUptime.text = if (connected) fmtDur(now - AppState.connectedSince) else "—"
        val extra = ArrayList<String>()
        if (running) {
            extra.add("Reconexiones: ${AppState.reconnects.get()}")
            if (AppState.lastDataTime > 0) {
                val ago = (now - AppState.lastDataTime) / 1000
                if (ago >= 3) extra.add("último dato hace $ago s")
            }
            if (AppState.badFrames > 0) extra.add("tramas erróneas: ${AppState.badFrames}")
        }
        txtExtra.text = extra.joinToString("  ·  ")
        spark.update()

        // Formato RTCM
        val det = AppState.detectedFormat()
        val want = ddFormat.index
        txtFormat.text = when {
            !running -> "Formato esperado: ${RtcmFormat.names[want]}"
            det == null -> "Detectando formato…"
            want != RtcmFormat.AUTO && want != det && !(want >= RtcmFormat.V30 && det >= RtcmFormat.V30 && det > want) ->
                "⚠ Llega ${RtcmFormat.names[det]}, esperabas ${RtcmFormat.names[want]}"
            else -> "✓ ${RtcmFormat.names[det]}"
        }
        txtFormat.setTextColor(when {
            txtFormat.text.startsWith("⚠") -> amber
            txtFormat.text.startsWith("✓") -> Color.parseColor("#9BF8AA")
            else -> Color.WHITE
        })

        val r = AppState.rtcm.entries.sortedBy { it.key }
        txtRtcm.text = if (r.isEmpty()) "Sin datos todavía" else r.joinToString("\n") { (type, st) ->
            val ago = (now - st.last) / 1000
            String.format(Locale.US, "%-5d %-20s %6d  %3ds", type, Rtcm3.name(type), st.count, ago)
        }

        val log = AppState.logText()
        if (log != lastLog) { txtLog.text = log.ifEmpty { "(vacío)" }; lastLog = log }
    }

    private fun readIntervalSec() = (edGgaInterval.text.toString().toIntOrNull() ?: 10).coerceIn(1, 600)

    private fun fmtRate(b: Long) = if (b >= 1024) String.format(Locale.US, "%.1f KB/s", b / 1024.0) else "$b B/s"

    private fun fmtBytes(b: Long) = when {
        b >= 1_048_576 -> String.format(Locale.US, "%.2f MB", b / 1_048_576.0)
        b >= 1024 -> String.format(Locale.US, "%.1f KB", b / 1024.0)
        else -> "$b B"
    }

    private fun fmtDur(ms: Long): String {
        val s = ms / 1000
        return String.format(Locale.US, "%02d:%02d:%02d", s / 3600, (s / 60) % 60, s % 60)
    }

    // ================================================================== permisos
    private fun btPerm() = if (Build.VERSION.SDK_INT >= 31) Manifest.permission.BLUETOOTH_CONNECT else Manifest.permission.BLUETOOTH

    private fun hasPerm(p: String) = checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED

    private fun askBasicPermissions() {
        val list = ArrayList<String>()
        if (Build.VERSION.SDK_INT >= 33 && !hasPerm(Manifest.permission.POST_NOTIFICATIONS)) list.add(Manifest.permission.POST_NOTIFICATIONS)
        if (!hasPerm(Manifest.permission.ACCESS_FINE_LOCATION)) {
            list.add(Manifest.permission.ACCESS_FINE_LOCATION); list.add(Manifest.permission.ACCESS_COARSE_LOCATION)
        }
        if (list.isNotEmpty()) requestPermissions(list.toTypedArray(), 1)
    }

    private fun askLocation() {
        if (!hasPerm(Manifest.permission.ACCESS_FINE_LOCATION))
            requestPermissions(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION), 2)
    }

    private fun askBt() {
        if (Build.VERSION.SDK_INT >= 31) requestPermissions(arrayOf(Manifest.permission.BLUETOOTH_CONNECT), 3)
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 3 && hasPerm(btPerm())) refreshBt(true)
    }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_LONG).show()
}
