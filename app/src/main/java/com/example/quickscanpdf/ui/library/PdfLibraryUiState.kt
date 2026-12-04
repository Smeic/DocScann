package com.example.quickscanpdf.ui.library

import android.net.Uri
import com.example.quickscanpdf.data.PdfDocument

data class PendingScan(
    val pdfUri: Uri,
    val pageCount: Int,
    val suggestedName: String,
)

data class PdfLibraryUiState(
    val documents: List<PdfDocument> = emptyList(),
    val filteredDocuments: List<PdfDocument> = emptyList(),
    val searchQuery: String = "",
    val isLoading: Boolean = true,
    val isProcessing: Boolean = false,
    val pendingScan: PendingScan? = null,
    val documentToRename: PdfDocument? = null,
    val documentToDelete: PdfDocument? = null,
)

sealed interface PdfLibraryEvent {
    data class ShowSnackbar(val message: String) : PdfLibraryEvent
    data class OpenPdf(val uri: Uri, val document: PdfDocument) : PdfLibraryEvent
    data class SharePdf(val uri: Uri, val document: PdfDocument) : PdfLibraryEvent
    data class RequestLegacyExport(val document: PdfDocument) : PdfLibraryEvent
}
