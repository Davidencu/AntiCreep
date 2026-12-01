package com.example.detectorulcreeps

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import java.util.concurrent.Executors

/** Cât stă blițul aprins, apoi stins, în modul cu diferența dintre cadre. */
private const val PHASE_MS = 500L
/** Cadrele de imediat după comutarea blițului sunt ignorate (blițul și expunerea se stabilizează). */
private const val SETTLE_MS = 250L
/** Un cadru cu blițul stins mai vechi de atât nu se mai compară (telefonul s-a mișcat între timp). */
private const val MAX_OFF_AGE_MS = 1500L

/** Starea blițului, citită de analizorul de cadre pe alt fir. */
private class TorchPhase {
    @Volatile var on: Boolean = true
    @Volatile var changedAt: Long = 0L
}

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

    Column(modifier = Modifier.fillMaxSize().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Scanare optică", style = MaterialTheme.typography.titleLarge)
        if (!hasPermission) {
            Text(
                "Aplicația are nevoie de permisiunea pentru cameră.",
                modifier = Modifier.padding(top = 24.dp),
            )
            Button(onClick = { launcher.launch(Manifest.permission.CAMERA) }, modifier = Modifier.padding(top = 16.dp)) {
                Text("Acordă permisiunea")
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
                                color = Color.Red,
                                topLeft = Offset((if (infrared) 1f - blob.centerX else blob.centerX) * size.width - w / 2, blob.centerY * size.height - h / 2),
                                size = Size(w, h),
                                style = Stroke(width = 3.dp.toPx()),
                            )
                        }
                    }
                }
            }
            // Textele și controalele se derulează într-o zonă cu înălțime limitată, ca butoanele de jos să rămână vizibile.
            Column(
                modifier = Modifier.heightIn(max = 230.dp).verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
            Text(
                if (state.blobCount > 0) "Punct luminos detectat" else "Niciun punct luminos",
                style = MaterialTheme.typography.titleMedium,
            )
            if (tooFast) {
                Text(
                    "Mișcați telefonul mai lent: cadrele mișcate sunt ignorate.",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.titleSmall,
                )
            }
            if (infrared && state.tooBright) {
                Text(
                    "Prea multă lumină pentru testul în infraroșu: stingeți lumina complet.",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.titleSmall,
                )
            }
            Text("scor optic %.2f (maxim %.2f), puncte: %d".format(state.filteredScore, state.peakScore, state.blobCount))
            if (!enoughFrames && state.frames < MIN_OPTIC_FRAMES) {
                Text(
                    "Scanare prea scurtă: ${state.frames} din $MIN_OPTIC_FRAMES cadre analizate. Fără ea, rezultatul va fi neconcludent.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            LinearProgressIndicator(progress = { state.filteredScore }, modifier = Modifier.padding(top = 8.dp))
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
                ) { Text("Verifică unghiul") }
                Text(
                    when {
                        !motionReader.hasGyroscope -> "Telefonul nu are giroscop."
                        angleRunning -> "Înclinați lent telefonul cu 20–25°, cu punctul în imagine."
                        angleVerdict != null -> angleVerdict!!.label()
                        else -> "Cu un punct în chenar, verificați dacă dispare la înclinare."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f),
                )
            }
            if (angleRunning) {
                LinearProgressIndicator(progress = { angleProgress }, modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
            }
            Text(
                "Zone verificate: ${checkedZones.size} din ${PRIORITY_ZONES.size}",
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                items(PRIORITY_ZONES) { zone ->
                    FilterChip(
                        selected = zone in checkedZones,
                        onClick = { checkedZones = if (zone in checkedZones) checkedZones - zone else checkedZones + zone },
                        label = { Text(zone) },
                    )
                }
            }
            Text(
                when (mode) {
                    ScanMode.DIFFERENCE ->
                        "Blițul clipește: se compară cadrele cu blițul stins și aprins. Țineți telefonul la 30–50 cm " +
                            "și mișcați-l foarte lent."
                    ScanMode.SINGLE ->
                        "Țineți telefonul la 30–50 cm și mișcați-l lent spre obiectele suspecte, cu blițul aprins."
                    ScanMode.INFRARED ->
                        "Stingeți lumina complet. Camera frontală caută puncte albe sau violet, ca LED-urile infraroșii ale camerelor " +
                            "de noapte. Merge doar dacă telefonul nu are filtru IR la camera frontală: încercați întâi cu o telecomandă " +
                            "de televizor îndreptată spre cameră, ar trebui să vedeți o lumină violet-albă."
                },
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
            Button(onClick = { mode = mode.next(hasFrontCamera) }) { Text(mode.label) }
            if (mode == ScanMode.SINGLE) {
                Button(onClick = { torchOn = !torchOn }) { Text(if (torchOn) "Bliț: ON" else "Bliț: OFF") }
            }
            Button(onClick = {
                session++
                snapshot = null
                snapshotScore = 0f
                peakBest = 0f
                enoughFrames = false
                angleVerdict = null
            }) { Text("Resetează") }
            Button(onClick = onBack) { Text("Înapoi") }
        }
        Button(onClick = { onResult(maxOf(peakBest, state.peakScore), snapshot, checkedZones, angleVerdict, enoughFrames || state.frames >= MIN_OPTIC_FRAMES) }, modifier = Modifier.padding(top = 8.dp)) {
            Text("Continuă: confirmare magnetică")
        }
    }
}

@Composable
private fun CameraPreview(
    torchOn: Boolean,
    mode: ScanMode,
    tooFast: Boolean,
    session: Int,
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
        val detector = RetroreflectionDetector()
        val diffDetector = FrameDifferenceDetector()
        val irDetector = InfraredDetector()
        val tracker = BlobTracker()
        var lastOff: LumaFrame? = null
        var lastOffAt = 0L
        val processor = OpticProcessor()
        var bestPeak = 0f
        val providerFuture = ProcessCameraProvider.getInstance(context)
        providerFuture.addListener({
            val provider = providerFuture.get()
            val preview = Preview.Builder().build().also { it.surfaceProvider = previewView.surfaceProvider }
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
                // Doar punctele care rămân în același loc de la un cadru la altul se afișează și contează.
                val stable = confirmedDetection(raw, tracker.update(raw.blobs))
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
        }
    }

    LaunchedEffect(camera, torchOn, mode) {
        val control = camera?.cameraControl ?: return@LaunchedEffect
        if (differenceMode) {
            var on = true
            while (true) {
                control.enableTorch(on)
                phase.on = on
                phase.changedAt = SystemClock.elapsedRealtime()
                delay(PHASE_MS)
                on = !on
            }
        } else {
            // În infraroșu (camera frontală) nu există bliț, iar lumina aprinsă ar strica testul.
            control.enableTorch(torchOn && !infrared)
            phase.on = torchOn
            phase.changedAt = SystemClock.elapsedRealtime()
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
