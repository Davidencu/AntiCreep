package com.example.detectorulcreeps

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

private val tips = listOf(
    R.string.prep_tip_1,
    R.string.prep_tip_2,
    R.string.prep_tip_3,
    R.string.prep_tip_4,
    R.string.prep_tip_5,
)

/** Perechi (numele permisiunii, motivul), ca resurse de text. */
private val permissions = listOf(
    R.string.prep_perm_network_name to R.string.prep_perm_network_reason,
    R.string.prep_perm_camera_name to R.string.prep_perm_camera_reason,
)

@Composable
fun PreparationScreen(onContinue: () -> Unit, onBack: () -> Unit) {
    var understood by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    val lightReader = remember { LightSensorReader(context) }
    val lux by lightReader.readings().collectAsStateWithLifecycle(initialValue = null)

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(stringResource(R.string.prep_title), style = MaterialTheme.typography.titleLarge)
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
            modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(stringResource(R.string.prep_warning_title), style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(R.string.prep_warning_text),
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }

        LightCard(available = lightReader.isAvailable, lux = lux)

        Text(
            stringResource(R.string.prep_tips_title),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.fillMaxWidth().padding(top = 24.dp),
        )
        tips.forEachIndexed { i, tip ->
            Text("${i + 1}. ${stringResource(tip)}", modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
        }

        Text(
            stringResource(R.string.prep_steps_title),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.fillMaxWidth().padding(top = 24.dp),
        )
        Text(
            stringResource(R.string.prep_steps_text),
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        )

        Text(
            stringResource(R.string.prep_permissions_title),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.fillMaxWidth().padding(top = 24.dp),
        )
        permissions.forEach { (name, reason) ->
            Text("• ${stringResource(name)}: ${stringResource(reason)}", modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
        }

        Row(modifier = Modifier.fillMaxWidth().padding(top = 24.dp), verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = understood, onCheckedChange = { understood = it })
            Text(stringResource(R.string.prep_understood))
        }
        Row(modifier = Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = onBack) { Text(stringResource(R.string.common_back)) }
            Button(onClick = onContinue, enabled = understood) { Text(stringResource(R.string.prep_start)) }
        }
    }
}

@Composable
private fun LightCard(available: Boolean, lux: Float?) {
    val message = stringResource(
        when {
            !available -> R.string.prep_light_none
            lux == null -> R.string.prep_light_measuring
            else -> when (lightLevel(lux)) {
                LightLevel.DARK -> R.string.prep_light_dark
                LightLevel.DIM -> R.string.prep_light_dim
                LightLevel.BRIGHT -> R.string.prep_light_bright
            }
        }
    )
    Card(modifier = Modifier.fillMaxWidth().padding(top = 16.dp)) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(stringResource(R.string.prep_light_title), style = MaterialTheme.typography.titleMedium)
            if (available && lux != null) {
                Text("${lux.toInt()} lx", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(top = 4.dp))
            }
            Text(message, modifier = Modifier.padding(top = 4.dp))
        }
    }
}
