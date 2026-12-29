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
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.TextView
import android.widget.Toast
import android.graphics.Typeface
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.ScrollView
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.core.content.FileProvider
import java.io.File
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.textfield.MaterialAutoCompleteTextView
import java.util.Locale
import kotlin.math.abs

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

    fun refresh() { index = index }

    fun setItems(list: List<String>) {
        items = list
        view.setSimpleItems(list.toTypedArray())
        index = index
    }
}

const val PRIVACY_URL = "https://cocute.github.io/almutrip/privacidad.html"
const val DONATE_URL = "https://www.paypal.com/donate/?business=javiergraciabone%40hotmail.com&no_recurring=0&item_name=NTRIP+Tractor&currency_code=EUR"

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
    private lateinit var ddLang: Dropdown
    private lateinit var ddAutoStop: Dropdown
    private val autoStopMins = listOf(0, 5, 15, 30, 60, 120, 240, 480)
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
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        setContentView(R.layout.activity_main)
        // Barras del sistema y teclado: con el teclado abierto se oculta la barra de pestañas
        // y el contenido se ajusta justo encima del teclado (sin huecos ni saltos).
        val navBar = findViewById<BottomNavigationView>(R.id.bottomNav)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.root)) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            val imeVisible = insets.isVisible(WindowInsetsCompat.Type.ime())
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
            v.setPadding(bars.left, bars.top, bars.right, if (imeVisible) ime.bottom else 0)
            navBar.visibility = if (imeVisible) View.GONE else View.VISIBLE
            insets
        }
        bindViews()
        applyWideLayout()
        setupDropdowns()
        loadConfig(Prefs.load(this))
        setupNavigation()

        btnStart.setOnClickListener { toggle() }
        findViewById<View>(R.id.btnMounts).setOnClickListener { showMountpoints() }
        findViewById<View>(R.id.btnServers).setOnClickListener { showServerManager() }
        findViewById<View>(R.id.btnSaveServer).setOnClickListener { askSaveServer(currentProfile) }
        findViewById<View>(R.id.btnNewServer).setOnClickListener { newServer() }
        findViewById<View>(R.id.btnBackup).setOnClickListener { showBackupMenu() }
        findViewById<View>(R.id.btnBtRefresh).setOnClickListener { refreshBt(true) }
        findViewById<View>(R.id.btnUsbPerm).setOnClickListener {
            val r = UsbLink.requestPermission(this)
            toast(r?.let { getString(R.string.usb_detected, it) } ?: getString(R.string.usb_none))
        }
        findViewById<View>(R.id.btnHere).setOnClickListener { useCurrentPosition() }
        findViewById<View>(R.id.btnBattery).setOnClickListener { askIgnoreBattery() }
        findViewById<View>(R.id.btnAppSettings).setOnClickListener {
            startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
        }
        findViewById<View>(R.id.btnCopyLog).setOnClickListener {
            getSystemService(ClipboardManager::class.java)
                .setPrimaryClip(ClipData.newPlainText("NTRIP Tractor", AppState.logText()))
            toast(getString(R.string.log_copied))
        }
        findViewById<View>(R.id.btnClearLog).setOnClickListener { AppState.clearLog(); lastLog = "x" }
        chkShare.setOnCheckedChangeListener { _, _ -> updateVisibility() }
        chkScreen.setOnCheckedChangeListener { _, on -> applyScreen(on) }

        findViewById<View>(R.id.titleBox).setOnClickListener { showAbout() }
        heroCard.setOnLongClickListener { copyPosition() }

        closeListener = { finishAndRemoveTask() }
        AppState.closeListener = closeListener

        if (intent?.getBooleanExtra("selftest_autostop", false) == true) {
            // Prueba en emulador: servidor inexistente, sin receptor y auto-apagado en N minutos
            Prefs.save(this, Config(host = "127.0.0.1", port = 9, mount = "TEST", output = Output.NONE,
                ggaSource = GgaSource.NONE, autoStopMin = intent.getIntExtra("min", 5)))
            loadConfig(Prefs.load(this))
            NtripService.start(this)
        }
        if (handleDemo(intent)) return
        handleOpenFile(intent)
        askBasicPermissions()

        // Si Android cerró la app estando conectada, volvemos a conectar
        val cfg = Prefs.load(this)
        if (!AppState.running && Prefs.wantRunning(this) && cfg.autoRestart) {
            AppState.log(getString(R.string.log_resuming))
            NtripService.start(this)
        }
    }

    private var closeListener: (() -> Unit)? = null

    override fun onDestroy() {
        if (AppState.closeListener === closeListener) AppState.closeListener = null
        super.onDestroy()
    }

    /** Al cambiar de idioma Android restaura el texto viejo de los desplegables: se vuelve a poner traducido. */
    override fun onRestoreInstanceState(savedInstanceState: Bundle) {
        super.onRestoreInstanceState(savedInstanceState)
        for (d in listOf(ddProtocol, ddFormat, ddOutput, ddBaud, ddBt, ddGga, ddLang, ddAutoStop)) d.refresh()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleDemo(intent)
        handleOpenFile(intent)
    }

    // ================================================================== modo demostración (capturas)
    private var demoRunning = false
    private val demoTick = object : Runnable {
        override fun run() { Demo.tick(); handler.postDelayed(this, 1000) }
    }

    /** am start ... --ez demo true --es tab status|server|servers|receiver|log */
    private fun handleDemo(i: Intent?): Boolean {
        if (i?.getBooleanExtra("demo", false) != true) return false
        if (!demoRunning) {
            demoRunning = true
            Demo.start(this)
            loadConfig(Demo.config)
            handler.post(demoTick)
        }
        val nav = findViewById<BottomNavigationView>(R.id.bottomNav)
        openDialog?.dismiss()
        when (i.getStringExtra("tab")) {
            "server" -> nav.selectedItemId = R.id.nav_server
            "servers" -> { nav.selectedItemId = R.id.nav_server; handler.postDelayed({ showServerManager() }, 300) }
            "receiver" -> nav.selectedItemId = R.id.nav_receiver
            "log" -> nav.selectedItemId = R.id.nav_log
            "about" -> { nav.selectedItemId = R.id.nav_status; handler.postDelayed({ showAbout() }, 500) }
            "keyboard" -> {
                nav.selectedItemId = R.id.nav_server
                handler.postDelayed({
                    edHost.requestFocus()
                    getSystemService(android.view.inputmethod.InputMethodManager::class.java)
                        .showSoftInput(edHost, android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT)
                }, 800)
            }
            else -> nav.selectedItemId = R.id.nav_status
        }
        return true
    }

    private var openDialog: AlertDialog? = null

    // ================================================================== copia de seguridad
    private val exportLauncher = registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) try {
            contentResolver.openOutputStream(uri)?.use { it.write(Backup.toJson(this).toByteArray()) }
            toast(getString(R.string.backup_saved))
        } catch (e: Exception) { toast(getString(R.string.backup_save_error, e.message ?: "")) }
    }

    private val importLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) importFrom(uri)
    }

    private fun saveCurrentSettings() {
        if (!demoRunning) readConfig()?.let { Prefs.save(this, it) }
    }

    private fun showBackupMenu() {
        saveCurrentSettings()
        val n = ServerStore.load(this).size
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.backup_title)
            .setMessage(getString(R.string.backup_msg, n))
            .setPositiveButton(R.string.backup_save_file) { _, _ -> exportLauncher.launch(Backup.fileName()) }
            .setNeutralButton(R.string.backup_load) { _, _ ->
                importLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream", "*/*"))
            }
            .setNegativeButton(R.string.backup_send) { _, _ -> shareBackup() }
            .show()
    }

    private fun shareBackup() {
        try {
            val dir = File(cacheDir, "copias").apply { mkdirs() }
            val f = File(dir, Backup.fileName())
            f.writeText(Backup.toJson(this))
            val uri = FileProvider.getUriForFile(this, "$packageName.files", f)
            val send = Intent(Intent.ACTION_SEND)
                .setType("application/json")
                .putExtra(Intent.EXTRA_STREAM, uri)
                .putExtra(Intent.EXTRA_SUBJECT, getString(R.string.backup_subject))
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            startActivity(Intent.createChooser(send, getString(R.string.backup_subject)))
        } catch (e: Exception) { toast(getString(R.string.backup_share_error, e.message ?: "")) }
    }

    private fun importFrom(uri: Uri) {
        try {
            val text = contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
                ?: throw IllegalArgumentException(getString(R.string.backup_read_error))
            if (AppState.running) { toast(getString(R.string.backup_disconnect_first)); return }
            val n = Backup.fromJson(this, text)
            loadConfig(Prefs.load(this))
            MaterialAlertDialogBuilder(this)
                .setTitle(R.string.backup_loaded_title)
                .setMessage(getString(R.string.backup_loaded_msg, n))
                .setPositiveButton("Aceptar", null)
                .show()
        } catch (e: Exception) {
            toast(e.message ?: getString(R.string.backup_load_error))
        }
    }

    /** Al abrir un .json de copia desde WhatsApp, Drive, correo… */
    private fun handleOpenFile(i: Intent?) {
        if (i?.action != Intent.ACTION_VIEW) return
        val uri = i.data ?: return
        i.action = null
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.backup_open_title)
            .setMessage(R.string.backup_open_msg)
            .setPositiveButton(R.string.btn_load) { _, _ -> importFrom(uri) }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    // ================================================================== acerca de
    private fun appVersion(): String = try {
        packageManager.getPackageInfo(packageName, 0).versionName ?: ""
    } catch (_: Exception) { "" }

    private fun showAbout() {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(8), dp(24), dp(4))
        }
        box.addView(TextView(this).apply {
            text = getString(R.string.about_msg, appVersion())
            setTextColor(Color.parseColor("#E0E4DE")); textSize = 15f
            setLineSpacing(0f, 1.15f)
        })
        if (BuildConfig.DONATIONS) {
            box.addView(View(this).apply {
                setBackgroundColor(Color.parseColor("#3A433B"))
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1))
                    .apply { topMargin = dp(18); bottomMargin = dp(14) }
            })
            box.addView(TextView(this).apply {
                text = getString(R.string.donate_text)
                setTextColor(Color.parseColor("#B4BDB3")); textSize = 13.5f
            })
            box.addView(MaterialButton(this).apply {
                text = getString(R.string.donate_paypal)
                isAllCaps = false
                textSize = 16f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.parseColor("#003087"))
                backgroundTintList = ColorStateList.valueOf(Color.parseColor("#FFC439"))
                cornerRadius = dp(26)
                setIconResource(R.drawable.ic_paypal)
                iconTint = null
                iconSize = dp(24)
                iconGravity = MaterialButton.ICON_GRAVITY_TEXT_START
                iconPadding = dp(10)
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(54))
                    .apply { topMargin = dp(10) }
                setOnClickListener {
                    try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(DONATE_URL))) } catch (_: Exception) {}
                }
            })
        }
        MaterialAlertDialogBuilder(this)
            .setIcon(R.mipmap.ic_launcher)
            .setTitle("NTRIP Tractor")
            .setView(ScrollView(this).apply { addView(box) })
            .setPositiveButton(R.string.close, null)
            .setNeutralButton(R.string.privacy) { _, _ ->
                try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(PRIVACY_URL))) } catch (_: Exception) {}
            }
            .show()
    }

    override fun onResume() {
        super.onResume()
        handler.post(uiTick)
        refreshBatteryText()
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(uiTick)
        if (!AppState.running && !demoRunning) readConfig()?.let { Prefs.save(this, it) }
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
        ddLang = Dropdown(findViewById(R.id.ddLang))
        ddAutoStop = Dropdown(findViewById(R.id.ddAutoStop))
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

    /**
     * Pantallas anchas (móviles plegables abiertos, tablets, apaisado):
     * reparte el contenido de cada pestaña en dos columnas.
     */
    private fun applyWideLayout() {
        val wDp = resources.configuration.screenWidthDp
        if (wDp < 600) return
        fun split(id: Int, leftCount: Int) {
            val content = findViewById<LinearLayout>(id)
            val kids = (0 until content.childCount).map { content.getChildAt(it) }
            content.removeAllViews()
            content.orientation = LinearLayout.HORIZONTAL
            val gap = dp(10)
            val left = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = gap }
            }
            val right = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { marginStart = gap }
            }
            kids.forEachIndexed { i, v -> (if (i < leftCount) left else right).addView(v) }
            content.addView(left); content.addView(right)
        }
        split(R.id.contentStatus, 4)    // estado + botón + fichas | conexión + RTCM
        split(R.id.contentServer, 1)    // mis servidores | datos de conexión
        split(R.id.contentReceiver, 2)  // receptor + GGA | opciones + batería
        // Primera ficha de cada columna sin hueco extra arriba
        for (id in listOf(R.id.contentServer, R.id.contentReceiver)) {
            val c = findViewById<LinearLayout>(id)
            for (k in 0 until c.childCount) {
                val col = c.getChildAt(k) as LinearLayout
                (col.getChildAt(0)?.layoutParams as? LinearLayout.LayoutParams)?.topMargin = dp(4)
            }
        }
        val pad = if (wDp >= 840) dp(32) else dp(20)
        for (id in listOf(R.id.contentStatus, R.id.contentServer, R.id.contentReceiver)) {
            val c = findViewById<LinearLayout>(id)
            c.setPadding(pad, c.paddingTop, pad, c.paddingBottom)
        }
        // La conexión arriba del todo en la columna derecha
        val st = findViewById<LinearLayout>(R.id.contentStatus)
        val rightCol = st.getChildAt(1) as LinearLayout
        (rightCol.getChildAt(0)?.layoutParams as? LinearLayout.LayoutParams)?.topMargin = dp(4)
    }

    /** Dejar pulsada la tarjeta de posición: copia "latitud, longitud, altura". */
    private fun copyPosition(): Boolean {
        val f = AppState.fix ?: return false
        if (System.currentTimeMillis() - AppState.fixTime >= 5_000) return false   // no copiar una posición vieja
        val txt = String.format(Locale.US, "%.7f, %.7f, %.2f", f.lat, f.lon, f.alt)
        getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("NTRIP Tractor", txt))
        toast(getString(R.string.position_copied, txt))
        return true
    }

    // ---- Deslizar a izquierda/derecha para cambiar de pestaña
    private val tabOrder = listOf(R.id.nav_status, R.id.nav_server, R.id.nav_receiver, R.id.nav_log)

    private val swipeDetector by lazy {
        GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onFling(e1: MotionEvent?, e2: MotionEvent, velocityX: Float, velocityY: Float): Boolean {
                val start = e1 ?: return false
                val dx = e2.rawX - start.rawX
                val dy = e2.rawY - start.rawY
                // Tiene que ser claramente horizontal para no confundirlo con subir y bajar la página
                if (abs(dx) < dp(64) || abs(dx) < abs(dy) * 2) return false
                val rtl = resources.configuration.layoutDirection == View.LAYOUT_DIRECTION_RTL
                return moveTab(if ((dx < 0) != rtl) 1 else -1)
            }
        })
    }

    private fun moveTab(step: Int): Boolean {
        val nav = findViewById<BottomNavigationView>(R.id.bottomNav)
        if (nav.visibility != View.VISIBLE) return false   // teclado abierto
        val next = tabOrder.getOrNull(tabOrder.indexOf(nav.selectedItemId) + step) ?: return false
        nav.selectedItemId = next
        return true
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (swipeDetector.onTouchEvent(ev)) {
            // Era un deslizamiento: se anula el toque para que no pulse el botón que haya debajo
            val cancel = MotionEvent.obtain(ev).apply { action = MotionEvent.ACTION_CANCEL }
            super.dispatchTouchEvent(cancel)
            cancel.recycle()
            return true
        }
        return super.dispatchTouchEvent(ev)
    }

    private fun setupNavigation() {
        val nav = findViewById<BottomNavigationView>(R.id.bottomNav)
        nav.setOnItemSelectedListener { item ->
            val from = tabOrder.indexOf(nav.selectedItemId)
            val to = tabOrder.indexOf(item.itemId)
            for ((id, v) in pages) {
                v.animate().cancel(); v.translationX = 0f; v.alpha = 1f
                v.visibility = if (id == item.itemId) View.VISIBLE else View.GONE
            }
            if (from != to) pages[item.itemId]?.let { v ->
                val rtl = resources.configuration.layoutDirection == View.LAYOUT_DIRECTION_RTL
                v.translationX = dp(48).toFloat() * (if ((to > from) != rtl) 1 else -1)
                v.alpha = 0f
                v.animate().translationX(0f).alpha(1f).setDuration(180).start()
            }
            if (item.itemId != R.id.nav_status && item.itemId != R.id.nav_log) currentFocus?.clearFocus()
            true
        }
        nav.selectedItemId = R.id.nav_status
    }

    private fun setupDropdowns() {
        ddProtocol.setItems(listOf(getString(R.string.proto_ntrip1), "NTRIP 2.0", getString(R.string.proto_tcp)))
        ddFormat.setItems(RtcmFormat.names())
        ddGga.setItems(listOf(getString(R.string.gga_receiver), getString(R.string.gga_phone), getString(R.string.gga_manual), getString(R.string.gga_none)))
        ddOutput.setItems(listOf(getString(R.string.out_usb), "Bluetooth (SPP)", getString(R.string.out_tcp), getString(R.string.out_none)))
        ddBaud.setItems(bauds.map { getString(R.string.baud_fmt, it) })
        ddBt.setItems(listOf(getString(R.string.bt_press_search)))
        ddAutoStop.setItems(autoStopMins.map { m ->
            when { m == 0 -> getString(R.string.autostop_never); m < 60 -> "$m min"; else -> "${m / 60} h" }
        })
        ddAutoStop.onChange = { pos -> Prefs.setAutoStop(this, autoStopMins.getOrElse(pos) { 0 }) }
        // Idioma de la app
        val langTags = listOf("", "es", "en", "fr", "pt", "it", "de", "hi", "zh", "ar", "ru", "ja")
        ddLang.setItems(listOf(getString(R.string.lang_auto), "Español", "English", "Français", "Português", "Italiano",
            "Deutsch", "हिन्दी", "中文", "العربية", "Русский", "日本語"))
        val cur = AppCompatDelegate.getApplicationLocales()[0]?.language ?: ""
        ddLang.index = langTags.indexOf(cur).coerceAtLeast(0)
        ddLang.onChange = { pos ->
            saveCurrentSettings()
            AppCompatDelegate.setApplicationLocales(
                if (pos == 0) LocaleListCompat.getEmptyLocaleList() else LocaleListCompat.forLanguageTags(langTags[pos])
            )
        }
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
        ddAutoStop.index = autoStopMins.indexOf(c.autoStopMin).coerceAtLeast(0)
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
            autoStopMin = autoStopMins.getOrElse(ddAutoStop.index) { 0 },
        )
        if (validate) {
            val err: Pair<Int, Int>? = when {
                c.host.isEmpty() -> R.string.err_no_host to R.id.nav_server
                c.protocol != Protocol.TCP && c.mount.isEmpty() -> R.string.err_no_mount to R.id.nav_server
                c.output == Output.BLUETOOTH && c.btAddress.isEmpty() -> R.string.err_no_bt to R.id.nav_receiver
                c.ggaSource == GgaSource.MANUAL && c.manualLat == 0.0 && c.manualLon == 0.0 -> R.string.err_no_latlon to R.id.nav_receiver
                else -> null
            }
            if (err != null) {
                toast(getString(err.first))
                val page = err.second
                findViewById<BottomNavigationView>(R.id.bottomNav).selectedItemId = page
                return null
            }
        }
        return c
    }

    private fun toggle() {
        if (demoRunning) { toast(getString(R.string.demo_mode)); return }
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
                .setTitle(R.string.battery_dialog_title)
                .setMessage(R.string.battery_dialog_msg)
                .setPositiveButton(R.string.allow) { _, _ -> askIgnoreBattery() }
                .setNegativeButton(R.string.not_now, null)
                .show()
        }
    }

    // ================================================================== batería / segundo plano
    private fun isIgnoringBattery(): Boolean =
        getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(packageName)

    private fun askIgnoreBattery() {
        if (isIgnoringBattery()) {
            toast(getString(R.string.battery_already))
            return
        }
        toast(getString(R.string.battery_hint))
        try {
            startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        } catch (_: Exception) {
            startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
        }
    }

    private fun refreshBatteryText() {
        val ok = isIgnoringBattery()
        txtBattery.text = if (ok)
            getString(R.string.battery_ok)
        else
            getString(R.string.battery_warn)
        txtBattery.setTextColor(if (ok) Color.parseColor("#9BF8AA") else Color.parseColor("#FFB74D"))
        findViewById<View>(R.id.btnBattery).visibility = if (ok) View.GONE else View.VISIBLE
    }

    // ================================================================== puntos de montaje
    private fun showMountpoints() {
        val c = readConfig() ?: return
        if (c.host.isEmpty()) { toast(getString(R.string.err_write_host_first)); return }
        if (c.protocol == Protocol.TCP) { toast(getString(R.string.tcp_no_list)); return }
        toast(getString(R.string.downloading_list, c.host))
        Thread {
            try {
                val list = Sourcetable.fetch(c.host, c.port, c.user, c.pass, c.protocol == Protocol.NTRIP2)
                val here = currentPosition()
                val sorted = if (here != null) list.sortedBy {
                    if (it.lat == 0.0 && it.lon == 0.0) Double.MAX_VALUE else Rtcm3.distanceKm(here.first, here.second, it.lat, it.lon)
                } else list.sortedBy { it.name }
                runOnUiThread { mountDialog(sorted, here) }
            } catch (e: Exception) {
                runOnUiThread { toast(getString(R.string.error_fmt, e.message ?: e.javaClass.simpleName)) }
            }
        }.start()
    }

    private fun mountDialog(list: List<MountPoint>, here: Pair<Double, Double>?) {
        if (list.isEmpty()) { toast(getString(R.string.no_mounts)); return }
        val labels = list.map { m ->
            val dist = if (here != null && (m.lat != 0.0 || m.lon != 0.0))
                String.format(Locale.US, "  ·  %.1f km", Rtcm3.distanceKm(here.first, here.second, m.lat, m.lon)) else ""
            val extra = listOf(m.identifier, m.format, m.nav).filter { it.isNotEmpty() }.joinToString(" · ")
            "${m.name}$dist\n$extra"
        }.toTypedArray()
        MaterialAlertDialogBuilder(this)
            .setTitle(getString(R.string.mounts_title, list.size))
            .setItems(labels) { _, i ->
                edMount.setText(list[i].name)
                val f = RtcmFormat.fromText(list[i].format)
                if (f != RtcmFormat.AUTO) ddFormat.index = f
                if (list[i].needsGga && ddGga.index == GgaSource.NONE) {
                    ddGga.index = GgaSource.RECEIVER
                    updateVisibility()
                    toast(getString(R.string.mount_needs_gga))
                }
                updateProfileSummary()
            }
            .setNegativeButton(R.string.cancel, null)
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
        if (p == null) { toast(getString(R.string.no_position)); return }
        edLat.setText(String.format(Locale.US, "%.8f", p.first))
        edLon.setText(String.format(Locale.US, "%.8f", p.second))
    }

    // ================================================================== Bluetooth
    @SuppressLint("MissingPermission")
    private fun refreshBt(userAsked: Boolean) {
        if (!hasPerm(btPerm())) { askBt(); return }
        val bta = getSystemService(BluetoothManager::class.java)?.adapter
        if (bta == null) { toast(getString(R.string.no_bt)); return }
        if (!bta.isEnabled) { if (userAsked) toast(getString(R.string.bt_off)); return }
        val current = btDevices.getOrNull(ddBt.index)?.second ?: savedBtAddress
        btDevices = bta.bondedDevices.map { (it.name ?: it.address) to it.address }.sortedBy { it.first }
        if (btDevices.isEmpty()) {
            if (userAsked) toast(getString(R.string.bt_none_paired_toast))
            ddBt.setItems(listOf(getString(R.string.bt_none_paired)))
            return
        }
        ddBt.setItems(btDevices.map { "${it.first}  (${it.second})" })
        val idx = btDevices.indexOfFirst { it.second == current }
        ddBt.index = if (idx >= 0) idx else 0
        if (userAsked) toast(getString(R.string.bt_found, btDevices.size))
    }

    // ================================================================== gestor de servidores
    private fun setProfileName(name: String) {
        currentProfile = name
        txtProfile.text = if (name.isEmpty()) getString(R.string.server_unsaved) else name
        updateProfileSummary()
    }

    private fun updateProfileSummary() {
        if (!::txtProfileSummary.isInitialized) return
        val c = readConfig() ?: return
        val p = ServerProfile(currentProfile, c.host, c.port, c.user, c.pass, c.mount, c.protocol, c.rtcmFormat)
        val sum = if (c.host.isEmpty()) getString(R.string.fill_conn_data) else p.summary()
        txtProfileSummary.text = sum
        txtSubtitle.text = if (currentProfile.isNotEmpty()) currentProfile else if (c.host.isNotEmpty()) sum else getString(R.string.subtitle_default)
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
        if (AppState.running) toast(getString(R.string.profile_loaded_reconnect, p.name))
        else toast(getString(R.string.profile_selected, p.name))
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun showServerManager() {
        val list = if (demoRunning) Demo.servers else ServerStore.load(this)
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(4), dp(16), dp(8))
        }
        var dialog: AlertDialog? = null

        if (list.isEmpty()) {
            box.addView(TextView(this).apply {
                text = getString(R.string.servers_empty)
                setTextColor(Color.parseColor("#B4BDB3")); textSize = 15f
                setPadding(dp(8), dp(12), dp(8), dp(12))
            })
        }

        for (p in list) {
            val active = p.name == currentProfile
            val card = MaterialCardView(this).apply {
                radius = dp(18).toFloat()
                setCardBackgroundColor(Color.parseColor(if (active) "#1C3F27" else "#242B26"))
                strokeWidth = if (active) dp(2) else dp(1)
                strokeColor = Color.parseColor(if (active) "#7EDB8F" else "#3A433B")
                cardElevation = 0f
                isClickable = true; isFocusable = true
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
                    .apply { topMargin = dp(10) }
            }
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(14), dp(14), dp(6), dp(14))
            }
            // Insignia con el tipo
            val badge = TextView(this).apply {
                text = when (p.protocol) { Protocol.NTRIP2 -> "N2"; Protocol.TCP -> "TCP"; else -> "N1" }
                gravity = Gravity.CENTER
                setTextColor(Color.parseColor(if (active) "#00391A" else "#D2E8D1"))
                textSize = 13f; typeface = Typeface.DEFAULT_BOLD
                setBackgroundResource(R.drawable.dot)
                backgroundTintList = ColorStateList.valueOf(Color.parseColor(if (active) "#7EDB8F" else "#2E4A35"))
                layoutParams = LinearLayout.LayoutParams(dp(46), dp(46)).apply { marginEnd = dp(14) }
            }
            val col = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            col.addView(TextView(this).apply {
                text = p.name
                setTextColor(Color.WHITE); textSize = 17f; typeface = Typeface.DEFAULT_BOLD
            })
            col.addView(TextView(this).apply {
                text = if (p.protocol == Protocol.TCP || p.mount.isEmpty()) "${p.host}:${p.port}" else "${p.host}:${p.port}  ·  ${p.mount}"
                setTextColor(Color.parseColor("#C8D2C7")); textSize = 13.5f
                setPadding(0, dp(2), 0, 0)
            })
            val tags = ArrayList<String>()
            tags.add(when (p.protocol) { Protocol.NTRIP2 -> "NTRIP 2.0"; Protocol.TCP -> getString(R.string.tag_tcp_direct); else -> "NTRIP 1.0" })
            if (p.rtcmFormat != RtcmFormat.AUTO) tags.add(RtcmFormat.names()[p.rtcmFormat])
            if (p.user.isNotEmpty()) tags.add(getString(R.string.tag_user, p.user))
            col.addView(TextView(this).apply {
                text = tags.joinToString("  ·  ")
                setTextColor(Color.parseColor("#8C968B")); textSize = 12.5f
                setPadding(0, dp(2), 0, 0)
            })
            if (active) col.addView(TextView(this).apply {
                text = getString(R.string.in_use)
                setTextColor(Color.parseColor("#7EDB8F")); textSize = 11f; typeface = Typeface.DEFAULT_BOLD
                letterSpacing = 0.1f
                setPadding(0, dp(4), 0, 0)
            })
            val more = TextView(this).apply {
                text = "⋮"
                setTextColor(Color.parseColor("#C8D2C7")); textSize = 24f
                gravity = Gravity.CENTER
                setBackgroundResource(android.R.drawable.list_selector_background)
                layoutParams = LinearLayout.LayoutParams(dp(44), dp(52))
                setOnClickListener { dialog?.dismiss(); serverOptions(p) }
            }
            row.addView(badge); row.addView(col); row.addView(more)
            card.addView(row)
            card.setOnClickListener { dialog?.dismiss(); applyProfile(p) }
            box.addView(card)
        }

        if (list.isNotEmpty()) box.addView(TextView(this).apply {
            text = getString(R.string.servers_hint)
            setTextColor(Color.parseColor("#8C968B")); textSize = 12f
            gravity = Gravity.CENTER
            setPadding(0, dp(14), 0, 0)
        })

        val scroll = ScrollView(this).apply { addView(box) }
        dialog = MaterialAlertDialogBuilder(this)
            .setTitle(if (list.isEmpty()) getString(R.string.card_my_servers) else getString(R.string.my_servers_n, list.size))
            .setView(scroll)
            .setPositiveButton(R.string.save_current) { _, _ -> askSaveServer("") }
            .setNegativeButton(R.string.close, null)
            .show()
        openDialog = dialog
    }

    private fun serverOptions(p: ServerProfile) {
        MaterialAlertDialogBuilder(this)
            .setTitle(p.name)
            .setItems(arrayOf(getString(R.string.srv_use), getString(R.string.srv_overwrite), getString(R.string.srv_rename), getString(R.string.srv_duplicate), getString(R.string.srv_delete))) { _, which ->
                when (which) {
                    0 -> applyProfile(p)
                    1 -> currentAsProfile(p.name)?.let { ServerStore.upsert(this, it); setProfileName(p.name); toast(getString(R.string.srv_updated, p.name)) }
                    2 -> askName(getString(R.string.new_name), p.name) { n ->
                        ServerStore.delete(this, p.name)
                        ServerStore.upsert(this, p.copy(name = n))
                        if (currentProfile == p.name) setProfileName(n)
                    }
                    3 -> askName(getString(R.string.copy_name), getString(R.string.copy_suffix, p.name)) { n -> ServerStore.upsert(this, p.copy(name = n)) }
                    4 -> MaterialAlertDialogBuilder(this)
                        .setMessage(getString(R.string.delete_confirm, p.name))
                        .setPositiveButton(R.string.srv_delete) { _, _ ->
                            ServerStore.delete(this, p.name)
                            if (currentProfile == p.name) setProfileName("")
                        }
                        .setNegativeButton(R.string.cancel, null)
                        .show()
                }
            }
            .setNegativeButton(R.string.back) { _, _ -> showServerManager() }
            .show()
    }

    private fun askSaveServer(suggested: String) {
        val c = readConfig() ?: return
        if (c.host.isEmpty()) { toast(getString(R.string.err_write_host_first)); return }
        val def = suggested.ifEmpty { if (c.protocol == Protocol.TCP || c.mount.isEmpty()) c.host else c.mount }
        askName(getString(R.string.server_name), def) { n ->
            val exists = ServerStore.load(this).any { it.name.equals(n, ignoreCase = true) && it.name != currentProfile }
            val save = {
                currentAsProfile(n)?.let { ServerStore.upsert(this, it) }
                setProfileName(n)
                readConfig()?.let { Prefs.save(this, it) }
                toast(getString(R.string.saved_name, n))
            }
            if (exists) {
                MaterialAlertDialogBuilder(this)
                    .setMessage(getString(R.string.replace_confirm, n))
                    .setPositiveButton(R.string.replace) { _, _ -> save() }
                    .setNegativeButton(R.string.cancel, null)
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
            .setPositiveButton(R.string.ok) { _, _ ->
                val n = ed.text.toString().trim()
                if (n.isEmpty()) toast(getString(R.string.name_empty)) else onOk(n)
            }
            .setNegativeButton(R.string.cancel, null)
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
            btnStart.text = getString(R.string.btn_disconnect)
            btnStart.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#3A2424"))
            btnStart.setTextColor(Color.parseColor("#FFB4AB"))
            btnStart.iconTint = ColorStateList.valueOf(Color.parseColor("#FFB4AB"))
        } else {
            btnStart.text = getString(R.string.btn_connect)
            btnStart.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#7EDB8F"))
            btnStart.setTextColor(Color.parseColor("#00391A"))
            btnStart.iconTint = ColorStateList.valueOf(Color.parseColor("#00391A"))
        }
        val (stateTxt, stateCol) = when {
            !running -> getString(R.string.st_stopped) to grey
            connected && now - AppState.lastDataTime < 10_000 -> getString(R.string.st_receiving) to green
            connected -> getString(R.string.st_no_data) to amber
            AppState.casterError -> getString(R.string.st_error) to red
            else -> getString(R.string.st_connecting) to amber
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
            tileHdop.text = String.format(Locale.US, "%.2f", f.hdop)
            tileAge.text = f.age?.let { String.format(Locale.US, "%.1f s", it) } ?: "—"
        } else {
            heroCard.setCardBackgroundColor(Color.parseColor("#2B332D"))
            tileSats.text = "—"; tileHdop.text = "—"; tileAge.text = "—"
            if (!running) {
                txtFix.text = getString(R.string.fix_stopped); txtFixDetail.text = getString(R.string.fix_press_connect)
            } else if (ddOutput.index == Output.NONE) {
                txtFix.text = getString(R.string.fix_monitor); txtFixDetail.text = getString(R.string.fix_monitor_detail)
            } else {
                txtFix.text = getString(R.string.fix_no_nmea)
                val ph = AppState.phoneLocation
                txtFixDetail.text = if (ph != null)
                    getString(R.string.fix_no_nmea_phone, String.format(Locale.US, "%.0f", ph.accuracy))
                else getString(R.string.fix_waiting)
            }
        }

        // Base
        val base = AppState.basePos
        val pos = if (f != null && fresh && f.quality > 0) f.lat to f.lon
                  else AppState.phoneLocation?.let { it.latitude to it.longitude }
        tileBaseLabel.text = if (AppState.baseId >= 0) getString(R.string.base_n, AppState.baseId) else getString(R.string.tile_base)
        tileBase.text = when {
            base != null && pos != null -> String.format(Locale.US, "%.1f km", Rtcm3.distanceKm(pos.first, pos.second, base[0], base[1]))
            base != null -> "—"
            else -> "—"
        }

        // Conexión
        txtCaster.text = AppState.casterStatus.ifEmpty { getString(R.string.disconnected) }
        tint(dotCaster, when {
            !running -> grey
            connected -> green
            AppState.casterError -> red
            else -> amber
        })
        txtDevice.text = AppState.deviceStatus
        tint(dotDevice, when {
            !running || ddOutput.index == Output.NONE -> grey
            AppState.deviceOk -> if (fresh) green else amber
            else -> red
        })
        val ggaSrc = ddGga.index
        txtGga.text = when {
            ggaSrc == GgaSource.NONE -> getString(R.string.gga_not_sent)
            !running -> listOf(getString(R.string.gga_short_receiver), getString(R.string.gga_phone), getString(R.string.gga_short_manual), "")[ggaSrc]
            AppState.lastGgaSentTime > 0 -> getString(R.string.gga_sent_fmt, AppState.ggaSent.get(), ((now - AppState.lastGgaSentTime) / 1000).toInt())
            else -> getString(R.string.waiting_position)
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
            extra.add(getString(R.string.reconnects_fmt, AppState.reconnects.get()))
            if (AppState.lastDataTime > 0) {
                val ago = (now - AppState.lastDataTime) / 1000
                if (ago >= 3) extra.add(getString(R.string.last_data_fmt, ago.toInt()))
            }
            if (AppState.badFrames > 0) extra.add(getString(R.string.bad_frames_fmt, AppState.badFrames))
            if (AppState.autoStopAt > 0) {
                val left = ((AppState.autoStopAt - now) / 1000).coerceAtLeast(0)
                val txt = if (left >= 3600) String.format(Locale.US, "%d h %02d min", left / 3600, (left / 60) % 60)
                          else String.format(Locale.US, "%d:%02d", left / 60, left % 60)
                extra.add(getString(R.string.autostop_in, txt))
            }
        }
        txtExtra.text = extra.joinToString("  ·  ")
        spark.update()

        // Formato RTCM
        val det = AppState.detectedFormat()
        val want = ddFormat.index
        val names = RtcmFormat.names()
        txtFormat.text = when {
            !running -> getString(R.string.fmt_expected, names[want])
            det == null -> getString(R.string.fmt_detecting)
            want != RtcmFormat.AUTO && want != det && !(want >= RtcmFormat.V30 && det >= RtcmFormat.V30 && det > want) ->
                getString(R.string.fmt_mismatch, names[det], names[want])
            else -> "✓ " + names[det]
        }
        txtFormat.setTextColor(when {
            txtFormat.text.startsWith("⚠") -> amber
            txtFormat.text.startsWith("✓") -> Color.parseColor("#9BF8AA")
            else -> Color.WHITE
        })

        val r = AppState.rtcm.entries.sortedBy { it.key }
        txtRtcm.text = if (r.isEmpty()) getString(R.string.no_data_yet) else r.joinToString("\n") { (type, st) ->
            val ago = (now - st.last) / 1000
            String.format(Locale.US, "%-5d %-20s %6d  %3ds", type, Rtcm3.name(type), st.count, ago)
        }

        val log = AppState.logText()
        if (log != lastLog) { txtLog.text = log.ifEmpty { getString(R.string.log_empty) }; lastLog = log }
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
