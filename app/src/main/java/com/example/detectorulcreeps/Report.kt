package com.example.detectorulcreeps

import android.content.Context

/** Un raport salvat: rezultatul unei scanări, cu numele și nota date de utilizator. */
data class Report(
    val id: Long = 0,
    val name: String,
    val note: String,
    val createdAt: Long,
    val result: FusionResult,
    /** Imaginea zonei suspecte (JPEG, cu chenarele desenate), sau null dacă nu s-a găsit niciun punct. */
    val snapshot: ByteArray? = null,
    /** Raportul a fost creat din modul demonstrație, deci rezultatul este simulat. */
    val demo: Boolean = false,
)

const val MAX_NAME_LENGTH = 60
const val MAX_NOTE_LENGTH = 500

/** Ce nu este în regulă la numele sau nota unui raport; textul mesajului vine din resurse (vezi [reportErrorText]). */
enum class ReportError { NAME_EMPTY, NAME_TOO_LONG, NOTE_TOO_LONG }

/** Verifică numele și nota unui raport; întoarce eroarea sau null dacă sunt corecte. */
fun validateReport(name: String, note: String): ReportError? = when {
    name.isBlank() -> ReportError.NAME_EMPTY
    name.trim().length > MAX_NAME_LENGTH -> ReportError.NAME_TOO_LONG
    note.trim().length > MAX_NOTE_LENGTH -> ReportError.NOTE_TOO_LONG
    else -> null
}

/** Mesajul erorii, în limba aplicației. */
fun Context.reportErrorText(error: ReportError): String = when (error) {
    ReportError.NAME_EMPTY -> getString(R.string.report_err_name_empty)
    ReportError.NAME_TOO_LONG -> getString(R.string.report_err_name_long, MAX_NAME_LENGTH)
    ReportError.NOTE_TOO_LONG -> getString(R.string.report_err_note_long, MAX_NOTE_LENGTH)
}
