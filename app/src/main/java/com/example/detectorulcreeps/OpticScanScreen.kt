package com.example.detectorulcreeps

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.CaptureResult
import android.hardware.camera2.TotalCaptureResult
import android.os.SystemClock
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.camera2.interop.Camera2CameraControl
import androidx.camera.camera2.interop.Camera2Interop
import androidx.camera.camera2.interop.CaptureRequestOptions
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.CameraState
import androidx.camera.core.TorchState
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.flow.first
import java.util.concurrent.Executors

/** Cât stă blițul aprins, apoi stins, în modul cu diferența dintre cadre. */
private const val PHASE_MS = 500L
/** Cadrele de imediat după comutarea blițului sunt ignorate (blițul și expunerea se stabilizează). */
private const val SETTLE_MS = 250L
/** Un cadru cu blițul stins mai vechi de atât nu se mai compară (telefonul s-a mișcat între timp). */
private const val MAX_OFF_AGE_MS = 1500L

/** Cel mai devreme după aprinderea blițului la care se acceptă expunerea automată ca stabilizată. */
private const val AE_MIN_WAIT_MS = 500L
/** Cel mai târziu: dacă expunerea nu se stabilizează (sau telefonul nu raportează starea), se blochează oricum. */
private const val AE_MAX_WAIT_MS = 2500L
/** Cât se așteaptă ca blocarea expunerii să ajungă în cadre. */
private const val AE_LOCK_SETTLE_MS = 300L
private const val TAG = "OpticScan"

/** Starea blițului, citită de analizorul de cadre pe alt fir. */
private class TorchPhase {
    @Volatile var on: Boolean = true
    @Volatile var changedAt: Long = 0L
    /** În modul diferență: expunerea e blocată, deci cadrele stins / aprins se pot compara. */
    @Volatile var ready: Boolean = false
    /** Din ultimul rezultat de captură: starea expunerii automate, timpul de expunere (ns) și ISO. */
    @Volatile var aeState: Int? = null
    @Volatile var exposureNs: Long? = null
    @Volatile var iso: Int? = null
}

/** Expunerea automată s-a adaptat la lumina blițului (FLASH_REQUIRED înseamnă tot o expunere stabilă, doar întunecată). */
private fun aeConverged(state: Int?): Boolean =
    state == CaptureResult.CONTROL_AE_STATE_CONVERGED || state == CaptureResult.CONTROL_AE_STATE_FLASH_REQUIRED

/** Blochează expunerea și balansul de alb la valorile curente, ca blițul să nu mai schimbe expunerea. */
@androidx.annotation.OptIn(ExperimentalCamera2Interop::class)
private fun exposureLock(): CaptureRequestOptions =
    CaptureRequestOptions.Builder()
        .setCaptureRequestOption(CaptureRequest.CONTROL_AE_LOCK, true)
        .setCaptureRequestOption(CaptureRequest.CONTROL_AWB_LOCK, true)
        .build()

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OpticScanScreen(
    onResult: (peakScore: Float, snapshot: Bitmap?, zones: Set<String>, angle: AngleVerdict?, scanned: Boolean) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        hasPermission = it
    }
    LaunchedEffect(Unit) {
        if (!hasPermission) launcher.launch(Manifest.permission.CAMERA)
    }

    var torchOn by remember { mutableStateOf(true) }
    // Modul implicit: blițul clipește și se compară cadrele cu blițul stins și aprins. Al treilea mod: infraroșu, cu camera frontală.
    var mode by remember { mutableStateOf(ScanMode.DIFFERENCE) }
    val differenceMode = mode == ScanMode.DIFFERENCE
    val infrared = mode == ScanMode.INFRARED
    val hasFrontCamera = remember { context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_FRONT) }
    // Giroscopul (sau accelerometrul): în modul diferență, cadrele mișcate nu se suprapun și dau puncte false.
    val motionReader = remember { MotionReader(context) }
    val tooFast by motionReader.tooFast().collectAsStateWithLifecycle(initialValue = false)
    var session by remember { mutableIntStateOf(0) }
    var state by remember { mutableStateOf(OpticState(0f, 0f, 0f, 0)) }
    // Cadrul cu scorul optic maxim, cu chenarele desenate; apare în ecranul Rezultat.
    var snapshot by remember { mutableStateOf<Bitmap?>(null) }
    // Cel mai bun scor din toate modurile, scorul imaginii păstrate și dacă s-au analizat destule cadre în vreun mod.
    var peakBest by remember { mutableStateOf(0f) }
    var snapshotScore by remember { mutableStateOf(0f) }
    var enoughFrames by remember { mutableStateOf(false) }
    // Zonele prioritare bifate de utilizator și verificarea unghiului pentru punctul suspect.
    var checkedZones by remember { mutableStateOf(setOf<String>()) }
    var angleRunning by remember { mutableStateOf(false) }
    var angleProgress by remember { mutableStateOf(0f) }
    var angleVerdict by remember { mutableStateOf<AngleVerdict?>(null) }
    // Rețeaua neuronală (dacă există un model antrenat) și colectarea de date pentru antrenare (din Setări).
    val classifier = remember { LensClassifier.load(context) }
    DisposableEffect(classifier) { onDispose { classifier?.close() } }
    val collector = remember { if (AppSettings(context).collectDataset) DatasetCollector(context) else null }
    val latestPatches = remember { AtomicReference<List<IntArray>>(emptyList()) }
    var saveMessage by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val savedText = stringResource(R.string.optic_saved)
    val nothingText = stringResource(R.string.optic_nothing_to_save)
    fun saveCrops(label: String) {
        val patches = latestPatches.get()
        val target = collector ?: return
        if (patches.isEmpty()) {
            saveMessage = nothingText
            return
        }
        scope.launch {
            val (saved, lens, other) = withContext(Dispatchers.IO) {
                Triple(target.save(label, patches), target.count(DatasetCollector.LENS), target.count(DatasetCollector.OTHER))
            }
            saveMessage = String.format(savedText, saved, lens, other)
        }
    }

    LaunchedEffect(angleRunning) {
        if (!angleRunning) return@LaunchedEffect
        val check = AngleCheck(startScore = state.score)
        val start = SystemClock.elapsedRealtime()
        // Unghiul vine din giroscop; cât timp telefonul se mișcă prea repede, scorul nu este de încredere.
        motionReader.rotationDegrees().first { degrees ->
            if (!tooFast) check.sample(degrees, state.score, SystemClock.elapsedRealtime() - start)
            angleProgress = check.progress
            check.verdict != null
        }
        angleVerdict = check.verdict
        angleRunning = false
    }

    // Starea afișată utilizatorului. Doar aspectul: scorurile și pragul sunt aceleași ca înainte.
    val risk = MaterialTheme.riskColors
    val appSettings = remember { AppSettings(context) }
    val threshold = remember { appSettings.threshold }
    val scanParams = remember { if (appSettings.experimentalEnabled) appSettings.scanParams() else ScanParams() }
    // În modul diferență, cât timp telefonul se mișcă prea repede cadrele sunt ignorate, deci analiza stă pe loc.
    val paused = (tooFast && differenceMode) || (infrared && state.tooBright)
    val confirmed = !paused && state.blobCount > 0 && state.filteredScore >= threshold
    val candidate = !paused && state.blobCount > 0 && !confirmed
    val band = when {
        paused -> BandContent(
            risk.neutral, "…", stringResource(R.string.band_paused_title),
            stringResource(R.string.band_paused_hint), progress = 0f,
        )
        confirmed -> BandContent(
            risk.high, "⚠", stringResource(R.string.band_confirmed_title),
            stringResource(R.string.band_confirmed_hint),
            progress = state.filteredScore, marker = threshold,
        )
        candidate -> BandContent(
            risk.medium, "!", stringResource(R.string.band_candidate_title),
            stringResource(R.string.band_candidate_hint),
            progress = state.filteredScore, marker = threshold,
        )
        state.frames < MIN_OPTIC_FRAMES -> BandContent(
            risk.neutral, "…", stringResource(R.string.band_analyzing_title),
            stringResource(R.string.band_analyzing_hint, state.frames, MIN_OPTIC_FRAMES),
            progress = state.frames.toFloat() / MIN_OPTIC_FRAMES,
        )
        else -> BandContent(
            risk.low, "✓", stringResource(R.string.band_clear_title),
            stringResource(R.string.band_clear_hint),
            progress = state.filteredScore, marker = threshold,
        )
    }
    val boxColor = if (confirmed) risk.high.accent else risk.medium.accent
    // Chenarul unui punct confirmat pulsează ușor; valoarea se citește doar la desenare, deci nu reface ecranul.
    val pulse by rememberInfiniteTransition(label = "pulse").animateFloat(
        initialValue = 0.55f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(650), RepeatMode.Reverse),
        label = "pulseAlpha",
    )
    val imageWarning = when {
        tooFast -> stringResource(R.string.optic_warn_too_fast)
        infrared && state.tooBright -> stringResource(R.string.optic_warn_too_bright)
        else -> null
    }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(stringResource(R.string.optic_title), style = MaterialTheme.typography.titleLarge)
        if (!hasPermission) {
            Text(
                stringResource(R.string.optic_need_permission),
                modifier = Modifier.padding(top = 24.dp),
            )
            Button(onClick = { launcher.launch(Manifest.permission.CAMERA) }, modifier = Modifier.padding(top = 16.dp)) {
                Text(stringResource(R.string.optic_grant))
            }
        } else {
            Box(
                modifier = Modifier.weight(1f).fillMaxWidth().padding(vertical = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(modifier = Modifier.aspectRatio(state.frameAspect).fillMaxSize()) {
                    CameraPreview(
                        torchOn = torchOn,
                        mode = mode,
                        tooFast = tooFast,
                        session = session,
                        classifier = classifier,
                        latestPatches = if (collector != null) latestPatches else null,
                        scanParams = scanParams,
                        onState = { newState ->
                            state = newState
                            if (newState.peakScore > peakBest) peakBest = newState.peakScore
                            if (newState.frames >= MIN_OPTIC_FRAMES) enoughFrames = true
                        },
                        onSnapshot = { bitmap, score ->
                            if (score >= snapshotScore) {
                                snapshot = bitmap
                                snapshotScore = score
                            }
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val minSide = 24.dp.toPx()
                        for (blob in state.blobs) {
                            val w = maxOf(blob.width * size.width, minSide)
                            val h = maxOf(blob.height * size.height, minSide)
                            drawRect(
                                color = boxColor.copy(alpha = if (confirmed) pulse else 1f),
                                topLeft = Offset((if (infrared) 1f - blob.centerX else blob.centerX) * size.width - w / 2, blob.centerY * size.height - h / 2),
                                size = Size(w, h),
                                style = Stroke(width = (if (confirmed) 4 else 3).dp.toPx()),
                            )
                        }
                    }
                    // Avertismentele stau pe imagine, unde se uită utilizatorul, nu în zona de text de jos.
                    if (imageWarning != null) {
                        Text(
                            "⚠ $imageWarning",
                            color = risk.medium.onContainer,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(8.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(risk.medium.container.copy(alpha = 0.95f))
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                        )
                    }
                }
            }
            // Starea scanării dintr-o privire: culoare, un titlu scurt și ce are de făcut utilizatorul. Atingerea arată scorurile.
            ScanStatusBand(
                content = band,
                details = stringResource(
                    R.string.band_details, state.filteredScore, state.peakScore, threshold, state.blobCount, state.frames,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
            if (classifier != null) {
                Text(
                    stringResource(R.string.optic_nn_active),
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            // Controalele se derulează într-o zonă cu înălțime limitată, ca butoanele de jos să rămână vizibile.
            Column(
                modifier = Modifier.heightIn(max = 190.dp).verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
            if (collector != null) {
                // Colectarea de date: decupajele candidaților din imagine se salvează ca „lentilă” sau „altceva”.
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(onClick = { saveCrops(DatasetCollector.LENS) }, modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.optic_save_lens))
                    }
                    Button(onClick = { saveCrops(DatasetCollector.OTHER) }, modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.optic_save_other))
                    }
                }
                saveMessage?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = {
                        angleVerdict = null
                        angleProgress = 0f
                        angleRunning = true
                    },
                    enabled = motionReader.hasGyroscope && state.blobCount > 0 && !angleRunning,
                ) { Text(stringResource(R.string.optic_check_angle)) }
                Text(
                    when {
                        !motionReader.hasGyroscope -> stringResource(R.string.optic_no_gyro)
                        angleRunning -> stringResource(R.string.optic_angle_running)
                        angleVerdict != null -> angleVerdict!!.label()
                        else -> stringResource(R.string.optic_angle_idle)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f),
                )
            }
            if (angleRunning) {
                LinearProgressIndicator(progress = { angleProgress }, modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
            }
            Text(
                stringResource(R.string.optic_zones_count, checkedZones.size, PRIORITY_ZONES.size),
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                items(PRIORITY_ZONES) { zone ->
                    FilterChip(
                        selected = zone in checkedZones,
                        onClick = { checkedZones = if (zone in checkedZones) checkedZones - zone else checkedZones + zone },
                        label = { Text(zoneLabel(zone)) },
                    )
                }
            }
            Text(
                stringResource(
                    when (mode) {
                        ScanMode.DIFFERENCE -> R.string.optic_help_difference
                        ScanMode.SINGLE -> R.string.optic_help_single
                        ScanMode.INFRARED -> R.string.optic_help_infrared
                    }
                ),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 8.dp),
            )
            }
        }
        FlowRow(
            modifier = Modifier.padding(top = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Button(onClick = { mode = mode.next(hasFrontCamera) }) { Text(stringResource(mode.labelRes)) }
            if (mode == ScanMode.SINGLE) {
                Button(onClick = { torchOn = !torchOn }) {
                    Text(stringResource(if (torchOn) R.string.optic_flash_on else R.string.optic_flash_off))
                }
            }
            Button(onClick = {
                session++
                snapshot = null
                snapshotScore = 0f
                peakBest = 0f
                enoughFrames = false
                angleVerdict = null
            }) { Text(stringResource(R.string.optic_reset)) }
            Button(onClick = onBack) { Text(stringResource(R.string.common_back)) }
        }
        Button(onClick = { onResult(maxOf(peakBest, state.peakScore), snapshot, checkedZones, angleVerdict, enoughFrames || state.frames >= MIN_OPTIC_FRAMES) }, modifier = Modifier.padding(top = 8.dp)) {
            Text(stringResource(R.string.optic_continue))
        }
    }
}

/** Ce arată banda de stare: culorile, semnul, titlul, sfatul și bara (cu marcajul pragului, dacă are). */
private class BandContent(
    val colors: StatusColors,
    val glyph: String,
    val title: String,
    val hint: String,
    val progress: Float,
    val marker: Float? = null,
)

@Composable
private fun ScanStatusBand(content: BandContent, details: String, modifier: Modifier = Modifier) {
    var showDetails by remember { mutableStateOf(false) }
    val progress by animateFloatAsState(content.progress.coerceIn(0f, 1f), label = "statusProgress")
    val colors = content.colors
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(colors.container)
            .clickable { showDetails = !showDetails }
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier.size(36.dp).clip(CircleShape).background(colors.accent),
                contentAlignment = Alignment.Center,
            ) {
                Text(content.glyph, color = colors.onAccent, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            }
            Column(modifier = Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(content.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = colors.onContainer)
                Text(content.hint, style = MaterialTheme.typography.bodySmall, color = colors.onContainer)
            }
            Text(if (showDetails) "▴" else "▾", style = MaterialTheme.typography.titleMedium, color = colors.onContainer)
        }
        Box(
            modifier = Modifier
                .padding(top = 8.dp)
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(colors.onContainer.copy(alpha = 0.15f)),
        ) {
            Box(modifier = Modifier.fillMaxHeight().fillMaxWidth(progress).background(colors.accent))
            content.marker?.let { marker ->
                Canvas(modifier = Modifier.matchParentSize()) {
                    val x = size.width * marker.coerceIn(0f, 1f)
                    drawLine(colors.onContainer, Offset(x, 0f), Offset(x, size.height), strokeWidth = 2.dp.toPx())
                }
            }
        }
        if (showDetails) {
            Text(details, style = MaterialTheme.typography.labelMedium, color = colors.onContainer, modifier = Modifier.padding(top = 6.dp))
        }
    }
}

@androidx.annotation.OptIn(ExperimentalCamera2Interop::class)
@Composable
private fun CameraPreview(
    torchOn: Boolean,
    mode: ScanMode,
    tooFast: Boolean,
    session: Int,
    classifier: LensClassifier?,
    latestPatches: AtomicReference<List<IntArray>>?,
    scanParams: ScanParams,
    onState: (OpticState) -> Unit,
    onSnapshot: (Bitmap, Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val previewView = remember {
        PreviewView(context).apply {
            // TextureView: permite desenarea chenarelor deasupra imaginii.
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FIT_CENTER
        }
    }
    var camera by remember { mutableStateOf<Camera?>(null) }
    val currentOnState by rememberUpdatedState(onState)
    val currentOnSnapshot by rememberUpdatedState(onSnapshot)
    val phase = remember { TorchPhase() }
    val currentTooFast by rememberUpdatedState(tooFast)
    val differenceMode = mode == ScanMode.DIFFERENCE
    val infrared = mode == ScanMode.INFRARED

    DisposableEffect(lifecycleOwner, session, mode) {
        val executor = Executors.newSingleThreadExecutor()
        val detector = RetroreflectionDetector(
            threshold = scanParams.threshold,
            step = scanParams.step,
            minCells = scanParams.minCells,
            maxAreaFraction = scanParams.maxAreaFraction,
            maxAspect = scanParams.maxAspect,
            minFill = scanParams.minFill,
        )
        val diffDetector = FrameDifferenceDetector(
            diffThreshold = scanParams.diffThreshold,
            minOnBrightness = scanParams.minOnBrightness,
            maxOffBrightness = scanParams.maxOffBrightness,
            minContrast = scanParams.minContrast,
            step = scanParams.step,
            minCells = scanParams.minCells,
            maxAreaFraction = scanParams.maxAreaFraction,
            maxAspect = scanParams.maxAspect,
            minFill = scanParams.minFill,
        )
        val irDetector = InfraredDetector()
        val tracker = BlobTracker()
        var lastOff: LumaFrame? = null
        var lastOffAt = 0L
        val processor = OpticProcessor()
        var bestPeak = 0f
        val providerFuture = ProcessCameraProvider.getInstance(context)
        providerFuture.addListener({
            val provider = providerFuture.get()
            val previewBuilder = Preview.Builder()
            // Rezultatele de captură spun când s-a adaptat expunerea automată și ce expunere are fiecare cadru.
            Camera2Interop.Extender(previewBuilder).setSessionCaptureCallback(object : CameraCaptureSession.CaptureCallback() {
                override fun onCaptureCompleted(session: CameraCaptureSession, request: CaptureRequest, result: TotalCaptureResult) {
                    phase.aeState = result.get(CaptureResult.CONTROL_AE_STATE)
                    phase.exposureNs = result.get(CaptureResult.SENSOR_EXPOSURE_TIME)
                    phase.iso = result.get(CaptureResult.SENSOR_SENSITIVITY)
                }
            })
            val preview = previewBuilder.build().also { it.surfaceProvider = previewView.surfaceProvider }
            val analysis = ImageAnalysis.Builder()
                .setResolutionSelector(
                    ResolutionSelector.Builder()
                        .setResolutionStrategy(
                            ResolutionStrategy(android.util.Size(640, 480), ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER)
                        )
                        .build()
                )
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build()
            analysis.setAnalyzer(executor) { image ->
                val rotation = image.imageInfo.rotationDegrees
                val upright = rotation % 180 == 0
                val aspect = if (upright) image.width.toFloat() / image.height else image.height.toFloat() / image.width
                val frame = image.toLumaFrame()
                val chroma = if (infrared) image.toChromaPlanes() else null
                image.close()
                var tooBright = false
                val raw = if (infrared) {
                    // Camera frontală, fără bliț: puncte foarte luminoase, albe sau violet, într-o încăpere întunecată.
                    val ir = irDetector.detect(frame, chroma)
                    tooBright = ir.tooBright
                    ir.detection
                } else if (differenceMode) {
                    val now = SystemClock.elapsedRealtime()
                    if (!phase.ready) {
                        // Expunerea încă se adaptează la bliț: cadrele stins / aprins nu sunt comparabile.
                        lastOff = null
                        return@setAnalyzer
                    }
                    if (now - phase.changedAt < SETTLE_MS) return@setAnalyzer
                    if (currentTooFast) {
                        // Cadrul stins vechi nu se mai potrivește cu imaginea de acum.
                        lastOff = null
                        return@setAnalyzer
                    }
                    if (!phase.on) {
                        lastOff = frame
                        lastOffAt = now
                        return@setAnalyzer
                    }
                    val off = lastOff
                    if (off == null || now - lastOffAt > MAX_OFF_AGE_MS) return@setAnalyzer
                    diffDetector.detect(off, frame) ?: return@setAnalyzer
                } else {
                    // Un singur cadru nu poate deosebi un bec după cadrul stins, dar contrastul local și unirea chenarelor se aplică.
                    val kept = detector.detect(frame).blobs.filter { isIsolated(frame, it) }
                    detectionOf(kept, display = mergeBlobs(kept))
                }
                // Pentru colectarea de date: decupajele tuturor candidaților din cadrul curent.
                latestPatches?.set(raw.blobs.map { cropPatch(frame, it) })
                // Doar punctele care rămân în același loc de la un cadru la altul se afișează și contează.
                val persistent = tracker.update(raw.blobs)
                // Rețeaua neuronală, dacă există: respinge candidații pe care îi crede „altceva” și se mediază cu scorul clasic.
                val judged = if (classifier != null) {
                    combineWithModel(persistent, persistent.map { classifier.probability(cropPatch(frame, it)) })
                } else {
                    persistent
                }
                val stable = confirmedDetection(raw, judged)
                val detection = stable.copy(blobs = stable.blobs.map { it.rotated(rotation) })
                val state = processor.process(detection, aspect, tooBright)
                // Imaginea se reface doar când scorul maxim crește, nu la fiecare cadru.
                if (detection.blobs.isNotEmpty() && state.peakScore > bestPeak) {
                    bestPeak = state.peakScore
                    currentOnSnapshot(createSnapshot(frame, rotation, detection.blobs), state.peakScore)
                }
                currentOnState(state)
            }
            provider.unbindAll()
            camera = provider.bindToLifecycle(
                lifecycleOwner,
                if (infrared) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA,
                preview, analysis,
            )
        }, ContextCompat.getMainExecutor(context))
        onDispose {
            runCatching { providerFuture.get().unbindAll() }
            executor.shutdown()
            // La o nouă legare (Resetare, alt mod) blocarea expunerii se reface de la zero.
            camera = null
        }
    }

    LaunchedEffect(camera, torchOn, mode) {
        val cam = camera ?: return@LaunchedEffect
        val control = cam.cameraControl
        if (differenceMode) {
            // Fără blocare, expunerea automată se readaptează la fiecare comutare a blițului. Pe întuneric durează mai mult
            // decât o fază, deci cadrele aprinse ies albe, iar cele stinse zgomotoase, și diferența dintre ele nu mai spune nimic.
            val camera2 = Camera2CameraControl.from(control)
            try {
                while (true) {
                    phase.ready = false
                    camera2.clearCaptureRequestOptions()
                    // 1. Blițul se aprinde doar cu camera deschisă.
                    while (cam.cameraInfo.cameraState.value?.type != CameraState.Type.OPEN) delay(50)
                    // 2. Blițul aprins, iar expunerea automată se adaptează la el o singură dată.
                    control.enableTorch(true)
                    phase.on = true
                    val start = SystemClock.elapsedRealtime()
                    phase.changedAt = start
                    phase.aeState = null
                    delay(AE_MIN_WAIT_MS)
                    while (!aeConverged(phase.aeState) && SystemClock.elapsedRealtime() - start < AE_MAX_WAIT_MS) delay(50)
                    // 3. Expunerea se blochează: de acum blițul schimbă doar lumina din încăpere, nu și expunerea.
                    camera2.setCaptureRequestOptions(exposureLock())
                    delay(AE_LOCK_SETTLE_MS)
                    Log.d(TAG, "Expunere blocată după ${SystemClock.elapsedRealtime() - start} ms: " +
                        "${phase.exposureNs} ns, ISO ${phase.iso}, AE ${phase.aeState}")
                    phase.ready = true
                    // 4. Blițul clipește cât timp camera e deschisă; dacă se închide (aplicația în fundal), se reia de la 1.
                    var on = false
                    while (cam.cameraInfo.cameraState.value?.type == CameraState.Type.OPEN) {
                        control.enableTorch(on)
                        phase.on = on
                        phase.changedAt = SystemClock.elapsedRealtime()
                        delay(PHASE_MS)
                        // Verificare pe telefon (Logcat, eticheta OpticScan): expunerea și ISO trebuie să rămână la fel în ambele faze.
                        Log.d(TAG, "Bliț ${if (on) "aprins" else "stins"}: ${phase.exposureNs} ns, ISO ${phase.iso}, AE ${phase.aeState}")
                        on = !on
                    }
                }
            } finally {
                phase.ready = false
                camera2.clearCaptureRequestOptions()
            }
        } else {
            // Blițul se pornește doar după ce camera este deschisă; altfel comanda e ignorată silențios.
            while (cam.cameraInfo.cameraState.value?.type != CameraState.Type.OPEN) delay(50)
            val camera2 = Camera2CameraControl.from(control)
            // La fiecare comutare se pornește de la expunere automată deblocată.
            camera2.clearCaptureRequestOptions()
            val wantTorch = torchOn && !infrared
            // O singură comandă nu este suficientă: sesiunea poate fi pregătită cu puțin întârziere
            // față de starea OPEN, iar comanda este ignorată silențios. Se reîncearcă până când
            // torchState confirmă (de obicei 1-2 încercări), apoi se oprește, ca AE să aibă liniște să convergă.
            val torchDeadline = SystemClock.elapsedRealtime() + 1500L
            while (SystemClock.elapsedRealtime() < torchDeadline) {
                control.enableTorch(wantTorch)
                delay(100L)
                val confirmed = cam.cameraInfo.torchState.value
                val reached = if (wantTorch) confirmed == TorchState.ON else confirmed != TorchState.ON
                if (reached) break
            }
            phase.on = torchOn
            phase.changedAt = SystemClock.elapsedRealtime()
            if (wantTorch) {
                // Fără blocare, într-o încăpere întunecată AE măsoară fundalul întunecat și tot deschide
                // expunerea și ISO, iar zona luminată de torță iese albă. Ca în modul diferență, se așteaptă
                // ca AE să se adapteze o dată la lumina torței, apoi se blochează expunerea la acea valoare.
                val start = SystemClock.elapsedRealtime()
                phase.aeState = null
                delay(AE_MIN_WAIT_MS)
                while (!aeConverged(phase.aeState) && SystemClock.elapsedRealtime() - start < AE_MAX_WAIT_MS) delay(50)
                camera2.setCaptureRequestOptions(exposureLock())
                delay(AE_LOCK_SETTLE_MS)
                Log.d(TAG, "Single: expunere blocată după ${SystemClock.elapsedRealtime() - start} ms: " +
                    "${phase.exposureNs} ns, ISO ${phase.iso}, AE ${phase.aeState}")
            }
        }
    }

    AndroidView(factory = { previewView }, modifier = modifier)
}

private fun ImageProxy.toLumaFrame(): LumaFrame {
    val plane = planes[0]
    val buffer = plane.buffer
    val bytes = ByteArray(buffer.remaining())
    buffer.get(bytes)
    return LumaFrame(width, height, plane.rowStride, bytes)
}

/** Planurile U și V ale cadrului YUV_420_888, copiate; null dacă formatul nu le dă sau cele două planuri au pași diferiți. */
private fun ImageProxy.toChromaPlanes(): ChromaPlanes? {
    if (planes.size < 3) return null
    val u = planes[1]
    val v = planes[2]
    if (u.rowStride != v.rowStride || u.pixelStride != v.pixelStride) return null
    fun copy(buffer: java.nio.ByteBuffer): ByteArray = ByteArray(buffer.remaining()).also { buffer.get(it) }
    return ChromaPlanes(copy(u.buffer), copy(v.buffer), width, height, u.rowStride, u.pixelStride)
}
