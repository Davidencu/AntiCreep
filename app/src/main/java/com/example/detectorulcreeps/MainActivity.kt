package com.example.detectorulcreeps

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    /** Textele aplicației folosesc limba aleasă în Setări, nu neapărat cea a telefonului. */
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(newBase.withAppLocale(AppSettings(newBase).language))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            // Alegerea utilizatorului (automat, luminos sau întunecat) se schimbă imediat, fără repornire.
            val appSettings = remember { AppSettings(this@MainActivity) }
            var themeMode by remember { mutableStateOf(appSettings.themeMode) }
            val darkTheme = themeMode.isDark()
            // Iconițele barelor de sistem urmează tema aleasă, nu doar setarea telefonului.
            DisposableEffect(darkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT) { darkTheme },
                    navigationBarStyle = SystemBarStyle.auto(
                        AndroidColor.argb(0xE6, 0xFF, 0xFF, 0xFF),
                        AndroidColor.argb(0x80, 0x1B, 0x1B, 0x1B),
                    ) { darkTheme },
                )
                onDispose {}
            }
            AntiCreepTheme(darkTheme = darkTheme) {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    // De la Android 15 aplicația se desenează sub barele sistemului; padding-ul ține butoanele deasupra lor.
                    Box(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
                        DetectorApp(
                            themeMode = themeMode,
                            onThemeModeChange = {
                                themeMode = it
                                appSettings.themeMode = it
                            },
                            language = appSettings.language,
                            onLanguageChange = {
                                appSettings.language = it
                                // Activitatea se reface, iar attachBaseContext aplică noua limbă. Ecranul curent (Setări) se păstrează.
                                recreate()
                            },
                        )
                    }
                }
            }
        }
    }
}

private enum class Screen { Start, Preparation, NetworkTriage, OpticScan, MagneticScan, Result, History, ReportDetail, Settings, Guide, WifiScan, BleScan }

@Composable
private fun DetectorApp(
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    language: AppLanguage,
    onLanguageChange: (AppLanguage) -> Unit,
) {
    var screen by rememberSaveable { mutableStateOf(Screen.Start) }
    var opticPeak by rememberSaveable { mutableFloatStateOf(0f) }
    var networkResult by remember { mutableStateOf<NetworkTriageResult?>(null) }
    var checkedZones by remember { mutableStateOf(setOf<String>()) }
    var angleVerdict by remember { mutableStateOf<AngleVerdict?>(null) }
    var opticScanned by remember { mutableStateOf(true) }
    var isDemo by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<FusionResult?>(null) }
    var snapshot by remember { mutableStateOf<Bitmap?>(null) }
    var selectedReportId by rememberSaveable { mutableLongStateOf(0L) }
    val context = LocalContext.current
    val settings = remember { AppSettings(context) }
    val database = remember { ReportDatabase(context) }
    DisposableEffect(database) { onDispose { database.close() } }
    val portsWord = stringResource(R.string.device_word_ports)
    val webWord = stringResource(R.string.device_word_web)
    // Avertizarea de la pornire; rememberSaveable o ține închisă după o rotire a ecranului.
    var showDisclaimer by rememberSaveable { mutableStateOf(true) }
    if (showDisclaimer) DisclaimerDialog(onAccept = { showDisclaimer = false })
    when (screen) {
        Screen.Start -> StartScreen(
            onStart = {
                isDemo = false
                screen = Screen.Preparation
            },
            onHistory = { screen = Screen.History },
            onSettings = { screen = Screen.Settings },
            onGuide = { screen = Screen.Guide },
            onWifiScan = { screen = Screen.WifiScan },
            onBleScan = { screen = Screen.BleScan },
            onDemo = {
                // Mod de demonstrație: simulează un rezultat RIDICAT (apăsare lungă pe titlu).
                result = FusionModule(threshold = settings.threshold).fuse(0.9f, 0.9f)
                snapshot = demoSnapshot()
                isDemo = true
                screen = Screen.Result
            },
        )
        Screen.Preparation -> PreparationScreen(
            onContinue = { screen = Screen.NetworkTriage },
            onBack = { screen = Screen.Start },
        )
        Screen.NetworkTriage -> NetworkTriageScreen(
            onResult = { triage ->
                networkResult = triage
                screen = Screen.OpticScan
            },
            onBack = { screen = Screen.Preparation },
        )
        Screen.OpticScan -> OpticScanScreen(
            onResult = { peak, opticSnapshot, zones, angle, scanned ->
                opticPeak = peak
                opticScanned = scanned
                snapshot = opticSnapshot
                checkedZones = zones
                angleVerdict = angle
                screen = Screen.MagneticScan
            },
            onBack = { screen = Screen.NetworkTriage },
        )
        Screen.MagneticScan -> MagneticScanScreen(
            onNext = { magneticPeak, magneticScanned ->
                result = FusionModule(threshold = settings.threshold).fuse(magneticPeak, opticPeak, networkResult)
                    .copy(
                        // Textul dispozitivelor se salvează în limba folosită acum, cu cuvintele ei pentru „porturi” și „web”.
                        networkDevices = networkResult?.suspectsSummary(portsWord, webWord).orEmpty(),
                        checkedZones = zonesToText(checkedZones), angleCheck = angleVerdict,
                        opticScanned = opticScanned, magneticScanned = magneticScanned,
                    )
                screen = Screen.Result
            },
            onBack = { screen = Screen.OpticScan },
        )
        Screen.Result -> result?.let { current ->
            val currentSnapshot = snapshot
            ResultScreen(
                result = current,
                snapshot = currentSnapshot,
                onSave = { name, note ->
                    val jpeg = currentSnapshot?.let { withContext(Dispatchers.Default) { it.toJpeg() } }
                    database.create(
                        Report(
                            name = name,
                            note = note,
                            createdAt = System.currentTimeMillis(),
                            result = current,
                            snapshot = jpeg,
                            demo = isDemo,
                        )
                    )
                },
                onRestart = { screen = Screen.Start },
                onHistory = { screen = Screen.History },
                demo = isDemo,
            )
        } ?: LaunchedEffect(Unit) { screen = Screen.Start } // rezultatul se pierde la recrearea activității
        Screen.History -> HistoryScreen(
            database = database,
            onOpen = { id ->
                selectedReportId = id
                screen = Screen.ReportDetail
            },
            onBack = { screen = Screen.Start },
        )
        Screen.Guide -> GuideScreen(onBack = { screen = Screen.Start })
        Screen.WifiScan -> WifiScanScreen(onBack = { screen = Screen.Start })
        Screen.BleScan -> BleScanScreen(onBack = { screen = Screen.Start })
        Screen.Settings -> SettingsScreen(
            database = database,
            themeMode = themeMode,
            onThemeModeChange = onThemeModeChange,
            language = language,
            onLanguageChange = onLanguageChange,
            onBack = { screen = Screen.Start },
        )
        Screen.ReportDetail -> ReportDetailScreen(
            database = database,
            reportId = selectedReportId,
            onBack = { screen = Screen.History },
        )
    }
}

@Composable
private fun StartScreen(
    onStart: () -> Unit,
    onHistory: () -> Unit,
    onSettings: () -> Unit,
    onGuide: () -> Unit,
    onWifiScan: () -> Unit,
    onBleScan: () -> Unit,
    onDemo: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            stringResource(R.string.app_name),
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.pointerInput(Unit) { detectTapGestures(onLongPress = { onDemo() }) },
        )
        Text(
            stringResource(R.string.start_tagline),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(top = 8.dp, bottom = 32.dp),
        )
        Button(onClick = onStart) { Text(stringResource(R.string.start_begin)) }
        Button(onClick = onWifiScan, modifier = Modifier.padding(top = 12.dp)) { Text(stringResource(R.string.start_wifi)) }
        Button(onClick = onBleScan, modifier = Modifier.padding(top = 12.dp)) { Text(stringResource(R.string.start_ble)) }
        Button(onClick = onHistory, modifier = Modifier.padding(top = 12.dp)) { Text(stringResource(R.string.start_history)) }
        Button(onClick = onSettings, modifier = Modifier.padding(top = 12.dp)) { Text(stringResource(R.string.start_settings)) }
        Button(onClick = onGuide, modifier = Modifier.padding(top = 12.dp)) { Text(stringResource(R.string.start_guide)) }
    }
}

@Composable
private fun MagneticScanScreen(onNext: (peak: Float, scanned: Boolean) -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val reader = remember { MagnetometerReader(context) }
    var session by remember { mutableIntStateOf(0) }
    // O sesiune nouă (după „Recalibrează”) pornește un procesor curat.
    val states = remember(session) {
        val processor = MagnetometerProcessor()
        reader.readings().map { processor.process(it) }
    }
    val state by states.collectAsStateWithLifecycle(initialValue = null)

    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(stringResource(R.string.mag_title), style = MaterialTheme.typography.titleLarge)
        val current = state
        when {
            !reader.isAvailable -> Text(
                stringResource(R.string.mag_no_sensor),
                modifier = Modifier.padding(top = 24.dp),
            )
            current == null -> Text(
                stringResource(R.string.mag_waiting),
                modifier = Modifier.padding(top = 24.dp),
            )
            current is MagneticState.Calibrating -> {
                Text(
                    stringResource(R.string.mag_calibrating),
                    modifier = Modifier.padding(top = 24.dp, bottom = 16.dp),
                )
                LinearProgressIndicator(progress = { current.progress })
            }
            current is MagneticState.Scanning -> {
                Text(
                    stringResource(if (current.anomaly) R.string.mag_anomaly else R.string.mag_no_anomaly),
                    style = MaterialTheme.typography.headlineMedium,
                    color = if (current.anomaly) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(top = 24.dp),
                )
                Text(stringResource(R.string.mag_field, current.filtered, current.baseline))
                Text(stringResource(R.string.mag_deviation, current.deviation, current.threshold))
                Text(
                    stringResource(R.string.mag_score, current.score, current.peakScore),
                    modifier = Modifier.padding(top = 8.dp),
                )
                LinearProgressIndicator(
                    progress = { current.score },
                    modifier = Modifier.padding(top = 8.dp),
                )
                Text(
                    stringResource(R.string.mag_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(top = 16.dp),
                )
            }
        }
        Row(modifier = Modifier.padding(top = 32.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = { session++ }) { Text(stringResource(R.string.mag_recalibrate)) }
            Button(onClick = onBack) { Text(stringResource(R.string.common_back)) }
        }
        Button(
            onClick = {
                val scanning = state as? MagneticState.Scanning
                onNext(scanning?.peakScore ?: 0f, scanning != null)
            },
            modifier = Modifier.padding(top = 12.dp),
        ) { Text(stringResource(R.string.mag_see_result)) }
    }
}

/** Imagine simulată (fundal gri cu un chenar roșu) pentru modul de demonstrație. */
private fun demoSnapshot(): Bitmap {
    val bitmap = Bitmap.createBitmap(640, 480, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.drawColor(AndroidColor.rgb(70, 70, 75))
    val paint = Paint().apply {
        style = Paint.Style.STROKE
        strokeWidth = 6f
        color = AndroidColor.RED
    }
    canvas.drawRect(380f, 150f, 470f, 240f, paint)
    paint.style = Paint.Style.FILL
    paint.color = AndroidColor.WHITE
    canvas.drawCircle(425f, 195f, 8f, paint)
    return bitmap
}
