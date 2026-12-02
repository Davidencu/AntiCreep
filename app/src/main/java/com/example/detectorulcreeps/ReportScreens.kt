package com.example.detectorulcreeps

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

/** Data și ora în formatul limbii aplicației (nu al telefonului, dacă utilizatorul a ales altă limbă). */
@Composable
private fun formatDate(millis: Long): String {
    val locale = LocalConfiguration.current.locales[0]
    return DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, locale).format(Date(millis))
}

/** Read: lista rapoartelor salvate. */
@Composable
fun HistoryScreen(database: ReportDatabase, onOpen: (Long) -> Unit, onBack: () -> Unit) {
    var reports by remember { mutableStateOf<List<Report>?>(null) }
    LaunchedEffect(Unit) { reports = database.getAll() }

    Column(modifier = Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(stringResource(R.string.start_history), style = MaterialTheme.typography.titleLarge)
        val list = reports
        Box(modifier = Modifier.weight(1f).fillMaxWidth().padding(vertical = 16.dp)) {
            when {
                list == null -> Text(stringResource(R.string.common_loading), modifier = Modifier.align(Alignment.Center))
                list.isEmpty() -> Text(
                    stringResource(R.string.hist_empty),
                    modifier = Modifier.align(Alignment.Center),
                )
                else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(list, key = { it.id }) { report -> ReportRow(report, onClick = { onOpen(report.id) }) }
                }
            }
        }
        Button(onClick = onBack) { Text(stringResource(R.string.common_back)) }
    }
}

@Composable
private fun ReportRow(report: Report, onClick: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(modifier = Modifier.size(16.dp).clip(CircleShape).background(report.result.level.color()))
            Column(modifier = Modifier.padding(start = 12.dp)) {
                Text(report.name, style = MaterialTheme.typography.titleMedium)
                val tags = listOfNotNull(
                    if (report.demo) "DEMO" else null,
                    if (report.result.incomplete) stringResource(R.string.tag_incomplete) else null,
                )
                Text(
                    "%s · %s%s".format(
                        formatDate(report.createdAt), report.result.level.label(),
                        if (tags.isEmpty()) "" else " · " + tags.joinToString(" · "),
                    ),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

/** Read, Update și Delete pentru un raport. */
@Composable
fun ReportDetailScreen(database: ReportDatabase, reportId: Long, onBack: () -> Unit) {
    var report by remember { mutableStateOf<Report?>(null) }
    var loaded by remember { mutableStateOf(false) }
    var name by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(reportId) {
        val r = database.get(reportId)
        // Câmpurile se completează doar prima dată, ca să nu se piardă modificările după o rotire a ecranului.
        if (r != null && name.isEmpty() && note.isEmpty()) {
            name = r.name
            note = r.note
        }
        report = r
        loaded = true
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(stringResource(R.string.detail_title), style = MaterialTheme.typography.titleLarge)
        val current = report
        when {
            !loaded -> Text(stringResource(R.string.common_loading), modifier = Modifier.padding(top = 24.dp))
            current == null -> Text(stringResource(R.string.detail_missing), modifier = Modifier.padding(top = 24.dp))
            else -> {
                Text(formatDate(current.createdAt), style = MaterialTheme.typography.bodyMedium)
                if (current.demo) {
                    Text(
                        stringResource(R.string.detail_demo),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                RiskPanel(current.result.level, current.result.inconclusive)
                coverageNote(current.result)?.let {
                    Text(stringResource(R.string.detail_incomplete, it), style = MaterialTheme.typography.bodySmall)
                }
                ScoreRow(stringResource(R.string.score_magnetic), current.result.magneticScore)
                ScoreRow(stringResource(R.string.score_optic), current.result.opticScore)
                ScoreRow(stringResource(R.string.score_combined), current.result.combinedScore)
                val snapshot = remember(current.id) { current.snapshot?.toBitmap() }
                SuspectZones(current.result, snapshot)

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; message = null },
                    label = { Text(stringResource(R.string.field_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(top = 24.dp),
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it; message = null },
                    label = { Text(stringResource(R.string.field_note)) },
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                )
                message?.let { Text(it, modifier = Modifier.padding(top = 4.dp)) }

                val context = LocalContext.current
                val savedText = stringResource(R.string.detail_saved)
                val notSavedText = stringResource(R.string.detail_not_saved)
                Row(modifier = Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(onClick = {
                        val error = validateReport(name, note)
                        if (error != null) {
                            message = context.reportErrorText(error)
                        } else scope.launch {
                            message = if (database.update(current.id, name, note)) {
                                report = current.copy(name = name.trim(), note = note.trim())
                                savedText
                            } else {
                                notSavedText
                            }
                        }
                    }) { Text(stringResource(R.string.detail_save)) }
                    Button(
                        onClick = { confirmDelete = true },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    ) { Text(stringResource(R.string.common_delete)) }
                }
            }
        }
        Button(onClick = onBack, modifier = Modifier.padding(top = 16.dp)) { Text(stringResource(R.string.detail_back)) }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.detail_delete_title)) },
            text = { Text(stringResource(R.string.detail_delete_text, name)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    scope.launch {
                        database.delete(reportId)
                        onBack()
                    }
                }) { Text(stringResource(R.string.common_delete)) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.common_cancel)) } },
        )
    }
}
