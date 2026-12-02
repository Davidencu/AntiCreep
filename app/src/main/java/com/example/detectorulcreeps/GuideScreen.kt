package com.example.detectorulcreeps

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

/** O secțiune din ghid: un identificator stabil, titlul și paragrafele, ca resurse de text. */
data class GuideSection(val id: String, @StringRes val titleRes: Int, val paragraphRes: List<Int>)

val guideSections = listOf(
    GuideSection(
        "use", R.string.guide_use_title,
        listOf(
            R.string.guide_use_1, R.string.guide_use_2, R.string.guide_use_3,
            R.string.guide_use_4, R.string.guide_use_5, R.string.guide_use_6,
        ),
    ),
    GuideSection("triage", R.string.guide_triage_title, listOf(R.string.guide_triage_1, R.string.guide_triage_2)),
    GuideSection("optic", R.string.guide_optic_title, listOf(R.string.guide_optic_1, R.string.guide_optic_2)),
    GuideSection("magnetic", R.string.guide_magnetic_title, listOf(R.string.guide_magnetic_1)),
    GuideSection(
        "limits", R.string.guide_limits_title,
        listOf(R.string.guide_limits_1, R.string.guide_limits_2, R.string.guide_limits_3, R.string.guide_limits_4),
    ),
    GuideSection("found", R.string.guide_found_title, listOf(R.string.guide_found_1)),
    GuideSection("about", R.string.guide_about_title, listOf(R.string.guide_about_1, R.string.guide_about_2)),
)

@Composable
fun GuideScreen(onBack: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(stringResource(R.string.start_guide), style = MaterialTheme.typography.titleLarge)
        guideSections.forEach { section ->
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (section.id == "limits") {
                        MaterialTheme.colorScheme.errorContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    }
                ),
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(stringResource(section.titleRes), style = MaterialTheme.typography.titleMedium)
                    section.paragraphRes.forEach { Text(stringResource(it), modifier = Modifier.padding(top = 6.dp)) }
                }
            }
        }
        Button(onClick = onBack, modifier = Modifier.padding(top = 24.dp)) { Text(stringResource(R.string.common_back)) }
    }
}
