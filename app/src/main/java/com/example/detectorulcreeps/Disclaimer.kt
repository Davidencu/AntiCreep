package com.example.detectorulcreeps

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable

const val DISCLAIMER_TITLE = "Atenție: nu este o garanție"

/** Mesajul de la pornirea aplicației: detecția nu este sigură 100%. */
const val DISCLAIMER_TEXT =
    "Această aplicație nu garantează 100% că găsește o cameră ascunsă. " +
        "Un rezultat „risc scăzut” nu înseamnă că nu există o cameră, iar o alarmă nu înseamnă că există una.\n\n" +
        "Este doar o verificare preliminară. Dacă bănuiți o cameră, verificați și cu ochiul liber, " +
        "nu atingeți dispozitivul, fotografiați-l și anunțați gazda, platforma sau autoritățile."

/** Fereastra afișată la pornirea aplicației; se închide doar cu butonul „Am înțeles”. */
@Composable
fun DisclaimerDialog(onAccept: () -> Unit) {
    AlertDialog(
        onDismissRequest = {},
        title = { Text(DISCLAIMER_TITLE) },
        text = { Text(DISCLAIMER_TEXT) },
        confirmButton = { TextButton(onClick = onAccept) { Text("Am înțeles") } },
    )
}
