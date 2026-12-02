package com.example.detectorulcreeps

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

@Composable
fun ResultScreen(
    result: FusionResult,
    snapshot: Bitmap?,
    onSave: suspend (name: String, note: String) -> Unit,
    onRestart: () -> Unit,
    onHistory: () -> Unit,
    demo: Boolean = false,
) {
    var name by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    var saved by rememberSaveable { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var vibrated by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(result.level) {
        if (!vibrated) {
            vibrated = true
            if (AppSettings(context).vibrationEnabled) vibrateForRisk(context, result.level)
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(stringResource(R.string.result_title), style = MaterialTheme.typography.titleLarge)
        if (demo) {
            Text(
                stringResource(R.string.result_demo_banner),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
        RiskPanel(result.level, result.inconclusive)
        coverageNote(result)?.let { note ->
            val warning = MaterialTheme.riskColors.medium
            Column(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(warning.container).padding(12.dp),
            ) {
                Text("⚠ " + stringResource(R.string.result_incomplete_title), style = MaterialTheme.typography.titleSmall, color = warning.onContainer)
                Text(
                    stringResource(R.string.result_incomplete_body, note),
                    style = MaterialTheme.typography.bodySmall,
                    color = warning.onContainer,
                )
            }
        }

        ScoreRow(stringResource(R.string.score_magnetic), result.magneticScore)
        ScoreRow(stringResource(R.string.score_optic), result.opticScore)
        ScoreRow(stringResource(R.string.score_combined), result.combinedScore)

        SuspectZones(result, snapshot)
        Text(
            stringResource(R.string.result_disclaimer),
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(top = 16.dp),
        )

        Text(stringResource(R.string.result_save_title), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 24.dp))
        if (saved) {
            Text(stringResource(R.string.result_saved), modifier = Modifier.padding(top = 8.dp))
        } else {
            val saveFailedText = stringResource(R.string.result_save_failed)
            OutlinedTextField(
                value = name,
                onValueChange = { name = it; error = null },
                label = { Text(stringResource(R.string.result_name_label)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            )
            OutlinedTextField(
                value = note,
                onValueChange = { note = it; error = null },
                label = { Text(stringResource(R.string.result_note_label)) },
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            )
            error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 4.dp)) }
            Button(
                onClick = {
                    error = validateReport(name, note)?.let { context.reportErrorText(it) }
                    if (error == null) {
                        saving = true
                        scope.launch {
                            runCatching { onSave(name, note) }
                                .onSuccess { saved = true }
                                .onFailure { error = saveFailedText }
                            saving = false
                        }
                    }
                },
                enabled = !saving && !result.noPhysicalScan,
                modifier = Modifier.padding(top = 8.dp),
            ) { Text(stringResource(R.string.result_save_title)) }
            if (result.noPhysicalScan) {
                Text(
                    stringResource(R.string.result_cannot_save),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }

        Row(modifier = Modifier.padding(top = 24.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = onRestart) { Text(stringResource(R.string.result_scan_again)) }
            Button(onClick = onHistory) { Text(stringResource(R.string.result_history)) }
        }
    }
}

/** Nota despre scanările care lipsesc, în limba aplicației, sau null dacă ambele s-au făcut. */
@Composable
fun coverageNote(result: FusionResult): String? = when (result.missingScans) {
    emptyList<ScanKind>() -> null
    listOf(ScanKind.OPTIC) -> stringResource(R.string.coverage_missing_optic)
    listOf(ScanKind.MAGNETIC) -> stringResource(R.string.coverage_missing_magnetic)
    else -> stringResource(R.string.coverage_missing_both)
}

@Composable
fun RiskLevel.label(): String = stringResource(
    when (this) {
        RiskLevel.LOW -> R.string.risk_low
        RiskLevel.MEDIUM -> R.string.risk_medium
        RiskLevel.HIGH -> R.string.risk_high
    }
)

/** Culoarea de accent a nivelului (pentru puncte, bare, chenare), din tema curentă. */
@Composable
fun RiskLevel.color(): Color = MaterialTheme.riskColors.of(this).accent

/** Semnul scurt care însoțește culoarea, ca nivelul să se vadă și fără a deosebi culorile. */
private fun RiskLevel.glyph(): String = when (this) {
    RiskLevel.LOW -> "✓"
    RiskLevel.MEDIUM -> "!"
    RiskLevel.HIGH -> "⚠"
}

@Composable
private fun RiskLevel.explanation(): String = stringResource(
    when (this) {
        RiskLevel.LOW -> R.string.risk_low_expl
        RiskLevel.MEDIUM -> R.string.risk_medium_expl
        RiskLevel.HIGH -> R.string.risk_high_expl
    }
)

/** Panoul colorat cu nivelul de risc. */
@Composable
fun RiskPanel(level: RiskLevel, inconclusive: Boolean = false) {
    val colors = if (inconclusive) MaterialTheme.riskColors.neutral else MaterialTheme.riskColors.of(level)
    Column(
        modifier = Modifier
            .padding(vertical = 16.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.container)
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier.size(56.dp).clip(CircleShape).background(colors.accent),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                if (inconclusive) "?" else level.glyph(),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = colors.onAccent,
            )
        }
        Text(
            if (inconclusive) stringResource(R.string.risk_inconclusive) else level.label(),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = colors.onContainer,
            modifier = Modifier.padding(top = 12.dp),
        )
        Text(
            if (inconclusive) stringResource(R.string.risk_inconclusive_expl) else level.explanation(),
            color = colors.onContainer,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

@Composable
fun SuspectZones(result: FusionResult, snapshot: Bitmap?) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.zones_title), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 16.dp))
        when {
            !result.magneticFlag && !result.opticFlag && !result.networkFlag -> Text(stringResource(R.string.zones_none))
            else -> {
                if (result.networkFlag) Text(stringResource(R.string.zones_network))
                if (result.magneticFlag) Text(stringResource(R.string.zones_magnetic))
                if (result.opticFlag) Text(stringResource(R.string.zones_optic))
            }
        }
        if (result.networkDevices.isNotBlank()) {
            Text(stringResource(R.string.zones_network_devices), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 8.dp))
            result.networkDevices.lines().forEach { Text("  $it", style = MaterialTheme.typography.bodySmall) }
        }
        Text(
            stringResource(if (result.networkComplete) R.string.zones_triage_complete else R.string.zones_triage_incomplete),
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(top = 8.dp),
        )
        result.angleCheck?.let {
            Text(stringResource(R.string.zones_angle, it.label()), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 8.dp))
        }
        val zones = zonesFromText(result.checkedZones)
        Text(
            if (zones.isEmpty()) stringResource(R.string.zones_checked_none)
            else stringResource(
                R.string.zones_checked, zones.size, PRIORITY_ZONES.size,
                zones.map { zoneLabel(it) }.joinToString(),
            ),
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(top = 8.dp),
        )
        val unchecked = PRIORITY_ZONES.filter { it !in zones }
        if (unchecked.isNotEmpty()) {
            Text(
                stringResource(R.string.zones_unchecked, unchecked.map { zoneLabel(it) }.joinToString()),
                style = MaterialTheme.typography.bodySmall,
            )
        }
        if (snapshot != null) {
            Text(
                stringResource(R.string.zones_snapshot_caption),
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 8.dp),
            )
            Image(
                bitmap = snapshot.asImageBitmap(),
                contentDescription = stringResource(R.string.zones_snapshot_desc),
                modifier = Modifier
                    .padding(top = 8.dp)
                    .fillMaxWidth()
                    .aspectRatio(snapshot.width.toFloat() / snapshot.height)
                    .clip(RoundedCornerShape(8.dp)),
            )
        }
    }
}

@Composable
fun ScoreRow(label: String, value: Float) {
    Column(modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
        Text("%s: %.2f".format(label, value))
        LinearProgressIndicator(progress = { value }, modifier = Modifier.fillMaxWidth())
    }
}
