package es.almudevar.ntrip

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlertDialog
import android.bluetooth.BluetoothManager
import android.content.pm.PackageManager
import android.graphics.Color
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.WindowManager
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import java.util.Locale

class MainActivity : Activity() {

    private lateinit var txtFix: TextView
    private lateinit var txtFixDetail: TextView
    private lateinit var txtBase: TextView
    private lateinit var fixCard: LinearLayout
    private lateinit var btnStart: Button
    private lateinit var txtCaster: TextView
    private lateinit var txtDevice: TextView
    private lateinit var txtRtcm: TextView
    private lateinit var txtLog: TextView

    private lateinit var edHost: EditText
    private lateinit var edPort: EditText
    private lateinit var edUser: EditText
    private lateinit var edPass: EditText
    private lateinit var edMount: EditText
    private lateinit var spVersion: Spinner
    private lateinit var spFormat: Spinner
    private lateinit var txtProfile: TextView
    private lateinit var txtFormat: TextView
    private var currentProfile = ""
    private lateinit var spGga: Spinner
    private lateinit var edGgaInterval: EditText
    private lateinit var edLat: EditText
    private lateinit var edLon: EditText
    private lateinit var spOutput: Spinner
    private lateinit var spBaud: Spinner
    private lateinit var spBt: Spinner
    private lateinit var edTcpPort: EditText
    private lateinit var chkReconnect: CheckBox
    private lateinit var chkScreen: CheckBox
    private lateinit var chkShare: CheckBox
    private lateinit var edSharePort: EditText

    private val bauds = listOf(4800, 9600, 19200, 38400, 57600, 115200, 230400, 460800, 921600)
    private var btDevices: List<Pair<String, String>> = emptyList() // (nombre, MAC)
    private var savedBtAddress = ""
    private var savedBtName = ""

    private val handler = Handler(Looper.getMainLooper())
    private val uiTick = object : Runnable {
        override fun run() { refreshStatus(); handler.postDelayed(this, 500) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        bindViews()
        setupSpinners()
        loadConfig(Prefs.load(this))

        btnStart.setOnClickListener { toggle() }
        findViewById<Button>(R.id.btnMounts).setOnClickListener { showMountpoints() }
        findViewById<Button>(R.id.btnBtRefresh).setOnClickListener { refreshBt(true) }
        findViewById<Button>(R.id.btnUsbPerm).setOnClickListener {
            val r = UsbLink.requestPermission(this)
            toast(r?.let { "Receptor USB: $it" } ?: "No se detecta ningún adaptador USB serie")
        }
        findViewById<Button>(R.id.btnServers).setOnClickListener { showServerManager() }
        findViewById<Button>(R.id.btnSaveServer).setOnClickListener { askSaveServer(currentProfile) }
        findViewById<Button>(R.id.btnNewServer).setOnClickListener { newServer() }
        findViewById<Button>(R.id.btnHere).setOnClickListener { useCurrentPosition() }
        chkShare.setOnCheckedChangeListener { _, _ -> updateVisibility() }
        chkScreen.setOnCheckedChangeListener { _, on -> applyScreen(on) }

        askBasicPermissions()
    }

    override fun onResume() {
        super.onResume()
        handler.post(uiTick)
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(uiTick)
        if (!AppState.running) readConfig()?.let { Prefs.save(this, it) }
    }

    // ------------------------------------------------------------------ vistas
    private fun bindViews() {
        txtFix = findViewById(R.id.txtFix)
        txtFixDetail = findViewById(R.id.txtFixDetail)
        txtBase = findViewById(R.id.txtBase)
        fixCard = findViewById(R.id.fixCard)
        btnStart = findViewById(R.id.btnStart)
        txtCaster = findViewById(R.id.txtCaster)
        txtDevice = findViewById(R.id.txtDevice)
        txtRtcm = findViewById(R.id.txtRtcm)
        txtLog = findViewById(R.id.txtLog)
        edHost = findViewById(R.id.edHost)
        edPort = findViewById(R.id.edPort)
        edUser = findViewById(R.id.edUser)
        edPass = findViewById(R.id.edPass)
        edMount = findViewById(R.id.edMount)
        spVersion = findViewById(R.id.spVersion)
        spFormat = findViewById(R.id.spFormat)
        txtProfile = findViewById(R.id.txtProfile)
        txtFormat = findViewById(R.id.txtFormat)
        spGga = findViewById(R.id.spGga)
        edGgaInterval = findViewById(R.id.edGgaInterval)
        edLat = findViewById(R.id.edLat)
        edLon = findViewById(R.id.edLon)
        spOutput = findViewById(R.id.spOutput)
        spBaud = findViewById(R.id.spBaud)
        spBt = findViewById(R.id.spBt)
        edTcpPort = findViewById(R.id.edTcpPort)
        chkReconnect = findViewById(R.id.chkReconnect)
        chkScreen = findViewById(R.id.chkScreen)
        chkShare = findViewById(R.id.chkShare)
        edSharePort = findViewById(R.id.edSharePort)
    }

    private fun adapter(items: List<String>) =
        ArrayAdapter(this, android.R.layout.simple_spinner_item, items).also {
            it.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        }

    private fun setupSpinners() {
        spVersion.adapter = adapter(listOf("NTRIP 1.0 (la más compatible)", "NTRIP 2.0", "TCP directo (solo dirección y puerto)"))
        spFormat.adapter = adapter(RtcmFormat.names)
        spGga.adapter = adapter(listOf("Del receptor (NMEA)", "GPS del móvil", "Posición fija manual", "No enviar"))
        spOutput.adapter = adapter(listOf("USB (cable OTG)", "Bluetooth (SPP)", "Servidor TCP local", "Ninguno (solo monitorizar)"))
        spBaud.adapter = adapter(bauds.map { it.toString() })
        val listener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(p: AdapterView<*>?, v: View?, pos: Int, id: Long) {
                updateVisibility()
                if (p === spGga && pos == GgaSource.PHONE) askLocation()
                if (p === spOutput && pos == Output.BLUETOOTH) refreshBt(false)
            }
            override fun onNothingSelected(p: AdapterView<*>?) {}
        }
        spGga.onItemSelectedListener = listener
        spOutput.onItemSelectedListener = listener
        spVersion.onItemSelectedListener = listener
    }

    private fun updateVisibility() {
        val gga = spGga.selectedItemPosition
        val out = spOutput.selectedItemPosition
        show(R.id.rowNtrip, spVersion.selectedItemPosition != Protocol.TCP)
        show(R.id.rowManual, gga == GgaSource.MANUAL)
        show(R.id.rowGgaInterval, gga != GgaSource.NONE)
        show(R.id.rowUsb, out == Output.USB)
        show(R.id.rowBt, out == Output.BLUETOOTH)
        show(R.id.rowTcp, out == Output.TCP)
        chkShare.visibility = if (out == Output.TCP) View.GONE else View.VISIBLE
        show(R.id.rowShare, chkShare.isChecked && out != Output.TCP)
    }

    private fun show(id: Int, visible: Boolean) {
        findViewById<View>(id).visibility = if (visible) View.VISIBLE else View.GONE
    }

    private fun applyScreen(on: Boolean) {
        if (on) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    // ------------------------------------------------------------------ configuración
    private fun loadConfig(c: Config) {
        edHost.setText(c.host)
        edPort.setText(c.port.toString())
        edUser.setText(c.user)
        edPass.setText(c.pass)
        edMount.setText(c.mount)
        spVersion.setSelection(c.protocol.coerceIn(0, 2))
        spFormat.setSelection(c.rtcmFormat.coerceIn(0, RtcmFormat.names.size - 1))
        setProfileName(c.profileName)
        spGga.setSelection(c.ggaSource.coerceIn(0, 3))
        edGgaInterval.setText(c.ggaInterval.toString())
        edLat.setText(c.manualLat.toString())
        edLon.setText(c.manualLon.toString())
        spOutput.setSelection(c.output.coerceIn(0, 3))
        spBaud.setSelection(bauds.indexOf(c.baud).let { if (it < 0) bauds.indexOf(115200) else it })
        savedBtAddress = c.btAddress
        savedBtName = c.btName
        if (c.btAddress.isNotEmpty()) {
            btDevices = listOf((c.btName.ifEmpty { c.btAddress }) to c.btAddress)
            spBt.adapter = adapter(btDevices.map { "${it.first}  (${it.second})" })
        }
        edTcpPort.setText(c.tcpPort.toString())
        chkReconnect.isChecked = c.autoReconnect
        chkScreen.isChecked = c.keepScreenOn
        chkShare.isChecked = c.nmeaShare
        edSharePort.setText(c.nmeaSharePort.toString())
        applyScreen(c.keepScreenOn)
        updateVisibility()
    }

    /** Lee la pantalla; devuelve null (y avisa) si algo no es válido. */
    private fun readConfig(validate: Boolean = false): Config? {
        val bt = btDevices.getOrNull(spBt.selectedItemPosition)
        val c = Config(
            host = edHost.text.toString().trim().removePrefix("http://").removePrefix("https://").trimEnd('/'),
            port = edPort.text.toString().toIntOrNull() ?: 2101,
            user = edUser.text.toString().trim(),
            pass = edPass.text.toString(),
            mount = edMount.text.toString().trim().removePrefix("/"),
            protocol = spVersion.selectedItemPosition,
            rtcmFormat = spFormat.selectedItemPosition,
            profileName = currentProfile,
            ggaSource = spGga.selectedItemPosition,
            ggaInterval = (edGgaInterval.text.toString().toIntOrNull() ?: 10).coerceIn(1, 600),
            manualLat = edLat.text.toString().replace(',', '.').toDoubleOrNull() ?: 0.0,
            manualLon = edLon.text.toString().replace(',', '.').toDoubleOrNull() ?: 0.0,
            output = spOutput.selectedItemPosition,
            baud = bauds.getOrElse(spBaud.selectedItemPosition) { 115200 },
            btAddress = bt?.second ?: savedBtAddress,
            btName = bt?.first ?: savedBtName,
            tcpPort = edTcpPort.text.toString().toIntOrNull() ?: 2102,
            nmeaShare = chkShare.isChecked,
            nmeaSharePort = edSharePort.text.toString().toIntOrNull() ?: 9999,
            autoReconnect = chkReconnect.isChecked,
            keepScreenOn = chkScreen.isChecked,
        )
        if (validate) {
            when {
                c.host.isEmpty() -> { toast("Falta el servidor del caster"); return null }
                c.protocol != Protocol.TCP && c.mount.isEmpty() -> { toast("Falta el punto de montaje (pulsa «Lista»)"); return null }
                c.output == Output.BLUETOOTH && c.btAddress.isEmpty() -> { toast("Elige el dispositivo Bluetooth"); return null }
                c.ggaSource == GgaSource.MANUAL && c.manualLat == 0.0 && c.manualLon == 0.0 -> { toast("Pon la latitud y longitud"); return null }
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
        if (c.output == Output.BLUETOOTH && !hasPerm(BT_PERM)) { askBt(); return }
        if (c.ggaSource == GgaSource.PHONE && !hasPerm(Manifest.permission.ACCESS_FINE_LOCATION)) { askLocation(); return }
        if (c.output == Output.USB) UsbLink.requestPermission(this)
        NtripService.start(this)
    }

    // ------------------------------------------------------------------ tabla de puntos de montaje
    private fun showMountpoints() {
        val c = readConfig() ?: return
        if (c.host.isEmpty()) { toast("Escribe primero el servidor"); return }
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
        if (list.isEmpty()) { toast("El caster no devolvió ningún punto de montaje"); return }
        val labels = list.map { m ->
            val dist = if (here != null && (m.lat != 0.0 || m.lon != 0.0))
                String.format(Locale.US, " · %.1f km", Rtcm3.distanceKm(here.first, here.second, m.lat, m.lon)) else ""
            val extra = listOf(m.identifier, m.format, m.nav).filter { it.isNotEmpty() }.joinToString(" · ")
            "${m.name}$dist\n$extra"
        }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("Puntos de montaje (${list.size})")
            .setItems(labels) { _, i ->
                edMount.setText(list[i].name)
                val f = RtcmFormat.fromText(list[i].format)
                if (f != RtcmFormat.AUTO) spFormat.setSelection(f)
                if (list[i].needsGga && spGga.selectedItemPosition == GgaSource.NONE) {
                    spGga.setSelection(GgaSource.RECEIVER)
                    toast("Este punto (red/VRS) necesita que se envíe la posición GGA")
                }
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    // ------------------------------------------------------------------ posición
    @SuppressLint("MissingPermission")
    private fun currentPosition(): Pair<Double, Double>? {
        val f = AppState.fix
        if (f != null && f.quality > 0) return f.lat to f.lon
        AppState.phoneLocation?.let { return it.latitude to it.longitude }
        if (hasPerm(Manifest.permission.ACCESS_FINE_LOCATION) || hasPerm(Manifest.permission.ACCESS_COARSE_LOCATION)) {
            val lm = getSystemService(LocationManager::class.java)
            for (p in listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)) {
                try { lm.getLastKnownLocation(p)?.let { return it.latitude to it.longitude } } catch (_: Exception) {}
            }
        }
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

    @SuppressLint("MissingPermission")
    private fun lastKnown(): Pair<Double, Double>? {
        if (!hasPerm(Manifest.permission.ACCESS_FINE_LOCATION)) return null
        val lm = getSystemService(LocationManager::class.java)
        for (p in listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)) {
            try { lm.getLastKnownLocation(p)?.let { return it.latitude to it.longitude } } catch (_: Exception) {}
        }
        return null
    }

    // ------------------------------------------------------------------ Bluetooth
    @SuppressLint("MissingPermission")
    private fun refreshBt(userAsked: Boolean) {
        if (!hasPerm(BT_PERM)) { askBt(); return }
        val bta = getSystemService(BluetoothManager::class.java)?.adapter
        if (bta == null) { toast("Este móvil no tiene Bluetooth"); return }
        if (!bta.isEnabled) { if (userAsked) toast("Enciende el Bluetooth"); return }
        val current = btDevices.getOrNull(spBt.selectedItemPosition)?.second ?: savedBtAddress
        btDevices = bta.bondedDevices.map { (it.name ?: it.address) to it.address }.sortedBy { it.first }
        if (btDevices.isEmpty()) {
            if (userAsked) toast("No hay dispositivos emparejados. Empareja el receptor en Ajustes > Bluetooth")
            spBt.adapter = adapter(listOf("(ninguno)"))
            return
        }
        spBt.adapter = adapter(btDevices.map { "${it.first}  (${it.second})" })
        val idx = btDevices.indexOfFirst { it.second == current }
        if (idx >= 0) spBt.setSelection(idx)
    }

    // ------------------------------------------------------------------ gestor de servidores
    private fun setProfileName(name: String) {
        currentProfile = name
        txtProfile.text = if (name.isEmpty()) "(servidor sin guardar)" else "▶ $name"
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
        spVersion.setSelection(p.protocol.coerceIn(0, 2))
        spFormat.setSelection(p.rtcmFormat.coerceIn(0, RtcmFormat.names.size - 1))
        setProfileName(p.name)
        readConfig()?.let { Prefs.save(this, it) }
        updateVisibility()
        if (AppState.running) toast("Cargado «${p.name}». Desconecta y vuelve a conectar para usarlo")
    }

    private fun showServerManager() {
        val list = ServerStore.load(this)
        if (list.isEmpty()) {
            AlertDialog.Builder(this)
                .setTitle("Mis servidores")
                .setMessage("Todavía no hay servidores guardados.\n\nRellena los datos y pulsa «Guardar» para añadirlo a la lista.")
                .setPositiveButton("Guardar el actual") { _, _ -> askSaveServer("") }
                .setNegativeButton("Cerrar", null)
                .show()
            return
        }
        val labels = list.map { (if (it.name == currentProfile) "▶ " else "") + it.name + "\n" + it.summary() }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("Mis servidores (${list.size})")
            .setItems(labels) { _, i -> serverOptions(list[i]) }
            .setPositiveButton("Guardar el actual") { _, _ -> askSaveServer("") }
            .setNegativeButton("Cerrar", null)
            .show()
    }

    private fun serverOptions(p: ServerProfile) {
        AlertDialog.Builder(this)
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
                    4 -> AlertDialog.Builder(this)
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
            if (exists) AlertDialog.Builder(this)
                .setMessage("Ya hay un servidor llamado «$n». ¿Sustituirlo?")
                .setPositiveButton("Sustituir") { _, _ -> save() }
                .setNegativeButton("Cancelar", null)
                .show()
            else save()
        }
    }

    private fun askName(title: String, initial: String, onOk: (String) -> Unit) {
        val ed = EditText(this)
        ed.setSingleLine(true)
        ed.setText(initial)
        ed.setSelectAllOnFocus(true)
        AlertDialog.Builder(this)
            .setTitle(title)
            .setView(ed)
            .setPositiveButton("Aceptar") { _, _ ->
                val n = ed.text.toString().trim()
                if (n.isEmpty()) toast("El nombre no puede estar vacío") else onOk(n)
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun newServer() {
        edHost.setText(""); edPort.setText("2101"); edUser.setText(""); edPass.setText(""); edMount.setText("")
        spVersion.setSelection(Protocol.NTRIP1)
        spFormat.setSelection(RtcmFormat.AUTO)
        setProfileName("")
        updateVisibility()
        edHost.requestFocus()
    }

    // ------------------------------------------------------------------ estado en pantalla
    private fun refreshStatus() {
        val now = System.currentTimeMillis()
        btnStart.text = if (AppState.running) "DESCONECTAR" else "CONECTAR"
        btnStart.setBackgroundColor(if (AppState.running) Color.parseColor("#B71C1C") else Color.parseColor("#2E7D32"))
        btnStart.setTextColor(Color.WHITE)

        // Calidad de la posición
        val f = AppState.fix
        val fresh = f != null && now - AppState.fixTime < 5_000
        if (f != null && fresh) {
            txtFix.text = Nmea.qualityName(f.quality)
            fixCard.setBackgroundColor(Color.parseColor(when (f.quality) {
                4 -> "#2E7D32"; 5 -> "#E65100"; 2 -> "#F9A825"; 1 -> "#C62828"; else -> "#424242"
            }))
            val age = f.age?.let { String.format(Locale.US, " · Edad corr. %.1f s", it) } ?: ""
            txtFixDetail.text = String.format(Locale.US, "Satélites %d · HDOP %.1f%s", f.sats, f.hdop, age)
        } else {
            fixCard.setBackgroundColor(Color.parseColor("#424242"))
            if (!AppState.running) {
                txtFix.text = "PARADO"; txtFixDetail.text = "Pulsa CONECTAR"
            } else {
                txtFix.text = "SIN NMEA"
                val ph = AppState.phoneLocation
                txtFixDetail.text = if (ph != null)
                    String.format(Locale.US, "El receptor no envía datos · GPS móvil ±%.0f m", ph.accuracy)
                else "El receptor no envía datos de posición"
            }
        }

        // Distancia a la base
        val base = AppState.basePos
        val pos = if (f != null && fresh && f.quality > 0) f.lat to f.lon
                  else AppState.phoneLocation?.let { it.latitude to it.longitude }
        txtBase.text = when {
            base != null && pos != null -> String.format(Locale.US, "Base %d a %.1f km", AppState.baseId,
                Rtcm3.distanceKm(pos.first, pos.second, base[0], base[1]))
            base != null -> "Base ${AppState.baseId}"
            else -> ""
        }

        // Caster
        val sb = StringBuilder()
        sb.append("Caster: ").append(AppState.casterStatus)
        if (AppState.running) {
            sb.append("\nRecibido ").append(fmtBytes(AppState.bytesIn.get()))
                .append(" · ").append(AppState.rateBps).append(" B/s")
            if (AppState.connectedSince > 0) sb.append(" · ").append(fmtDur(now - AppState.connectedSince))
            if (AppState.lastDataTime > 0) {
                val ago = (now - AppState.lastDataTime) / 1000
                if (ago >= 3) sb.append(" · último dato hace ").append(ago).append(" s")
            }
            sb.append("\nGGA enviadas ").append(AppState.ggaSent.get())
            if (AppState.lastGgaSentTime > 0) sb.append(" (hace ").append((now - AppState.lastGgaSentTime) / 1000).append(" s)")
            sb.append(" · Reconexiones ").append(AppState.reconnects.get())
            if (AppState.badFrames > 0) sb.append(" · Tramas erróneas ").append(AppState.badFrames)
        }
        txtCaster.text = sb
        txtDevice.text = "Receptor: ${AppState.deviceStatus}"

        // Formato RTCM detectado
        val det = AppState.detectedFormat()
        val want = spFormat.selectedItemPosition
        txtFormat.text = when {
            !AppState.running -> "Formato esperado: ${RtcmFormat.names[want]}"
            det == null -> "Formato detectado: esperando datos…"
            want != RtcmFormat.AUTO && want != det && !(want >= RtcmFormat.V30 && det >= RtcmFormat.V30 && det > want) ->
                "⚠ Llega ${RtcmFormat.names[det]} pero esperabas ${RtcmFormat.names[want]}"
            else -> "Formato detectado: ${RtcmFormat.names[det]}"
        }
        txtFormat.setTextColor(if (txtFormat.text.startsWith("⚠")) Color.parseColor("#FFB74D") else Color.parseColor("#E0E0E0"))

        // RTCM
        val r = AppState.rtcm.entries.sortedBy { it.key }
        txtRtcm.text = if (r.isEmpty()) "—" else r.joinToString("\n") { (type, st) ->
            val ago = (now - st.last) / 1000
            String.format(Locale.US, "%-5d %-22s ×%-6d hace %ds", type, Rtcm3.name(type), st.count, ago)
        }

        txtLog.text = AppState.logText()
    }

    private fun fmtBytes(b: Long) = when {
        b >= 1_048_576 -> String.format(Locale.US, "%.2f MB", b / 1_048_576.0)
        b >= 1024 -> String.format(Locale.US, "%.1f KB", b / 1024.0)
        else -> "$b B"
    }

    private fun fmtDur(ms: Long): String {
        val s = ms / 1000
        return String.format(Locale.US, "%02d:%02d:%02d", s / 3600, (s / 60) % 60, s % 60)
    }

    // ------------------------------------------------------------------ permisos
    private val BT_PERM get() = if (Build.VERSION.SDK_INT >= 31) Manifest.permission.BLUETOOTH_CONNECT else Manifest.permission.BLUETOOTH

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
        if (requestCode == 3 && hasPerm(BT_PERM)) refreshBt(true)
    }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_LONG).show()
}
