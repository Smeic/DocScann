package com.example.quickscanpdf.data

import java.io.File

/**
 * Representa un documento PDF almacenado localmente en `filesDir/scanned_pdfs`.
 */
data class PdfDocument(
    val file: File,
    val name: String,
    val displayName: String,
    val sizeBytes: Long,
    val lastModifiedMillis: Long,
    val pageCount: Int?,
)
