package com.example.quickscanpdf.ui.library

import android.content.Context
import android.net.Uri
import android.os.Build
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.quickscanpdf.data.LocalPdfRepository
import com.example.quickscanpdf.data.PdfDocument
import com.example.quickscanpdf.data.PdfFormatters
import com.example.quickscanpdf.data.PdfRepository
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class PdfLibraryViewModel(
    private val repository: PdfRepository,
    private val isApi29OrHigher: () -> Boolean = { Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q },
    private val nowMillis: () -> Long = { System.currentTimeMillis() },
) : ViewModel() {

    private val _uiState = MutableStateFlow(PdfLibraryUiState())
    val uiState: StateFlow<PdfLibraryUiState> = _uiState.asStateFlow()

    private val _events = Channel<PdfLibraryEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    private var pendingLegacyExportDoc: PdfDocument? = null

    init {
        refreshDocuments()
    }

    fun refreshDocuments() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = it.documents.isEmpty()) }
            runCatching { repository.getScannedPdfs() }
                .onSuccess { docs ->
                    _uiState.update { state ->
                        state.copy(
                            documents = docs,
                            filteredDocuments = filterDocuments(docs, state.searchQuery),
                            isLoading = false,
                        )
                    }
                }
                .onFailure { error ->
                    _uiState.update { it.copy(isLoading = false) }
                    sendEvent(
                        PdfLibraryEvent.ShowSnackbar(
                            error.message ?: "No se pudieron cargar los documentos.",
                        ),
                    )
                }
        }
    }

    fun onSearchQueryChange(query: String) {
        _uiState.update { state ->
            state.copy(
                searchQuery = query,
                filteredDocuments = filterDocuments(state.documents, query),
            )
        }
    }

    fun onScanCompleted(pdfUri: Uri, pageCount: Int) {
        val suggestedName = PdfFormatters.defaultScanName(nowMillis())
        _uiState.update {
            it.copy(
                pendingScan = PendingScan(
                    pdfUri = pdfUri,
                    pageCount = pageCount.coerceAtLeast(1),
                    suggestedName = suggestedName,
                ),
            )
        }
    }

    fun onDismissSaveScanDialog() {
        _uiState.update { it.copy(pendingScan = null) }
    }

    fun onConfirmSaveScan(desiredName: String) {
        val scan = _uiState.value.pendingScan ?: return
        _uiState.update { it.copy(pendingScan = null, isProcessing = true) }

        viewModelScope.launch {
            repository.saveScannedPdf(scan.pdfUri, desiredName)
                .onSuccess { savedDoc ->
                    val updatedList = runCatching { repository.getScannedPdfs() }.getOrElse {
                        listOf(savedDoc) + _uiState.value.documents
                    }
                    _uiState.update { state ->
                        state.copy(
                            documents = updatedList,
                            filteredDocuments = filterDocuments(updatedList, state.searchQuery),
                            isProcessing = false,
                        )
                    }
                    sendEvent(PdfLibraryEvent.ShowSnackbar("Guardado como «${savedDoc.name}»"))
                }
                .onFailure { error ->
                    _uiState.update { it.copy(isProcessing = false) }
                    sendEvent(
                        PdfLibraryEvent.ShowSnackbar(
                            error.message ?: "Error al guardar el documento PDF.",
                        ),
                    )
                }
        }
    }

    fun onOpenDocument(document: PdfDocument) {
        runCatching { repository.getShareableUri(document) }
            .onSuccess { uri -> sendEvent(PdfLibraryEvent.OpenPdf(uri, document)) }
            .onFailure {
                sendEvent(PdfLibraryEvent.ShowSnackbar("No se pudo abrir «${document.displayName}»."))
            }
    }

    fun onShareDocument(document: PdfDocument) {
        runCatching { repository.getShareableUri(document) }
            .onSuccess { uri -> sendEvent(PdfLibraryEvent.SharePdf(uri, document)) }
            .onFailure {
                sendEvent(PdfLibraryEvent.ShowSnackbar("No se pudo compartir «${document.displayName}»."))
            }
    }

    fun onRequestRename(document: PdfDocument) {
        _uiState.update { it.copy(documentToRename = document) }
    }

    fun onDismissRenameDialog() {
        _uiState.update { it.copy(documentToRename = null) }
    }

    fun onConfirmRename(newName: String) {
        val target = _uiState.value.documentToRename ?: return
        _uiState.update { it.copy(documentToRename = null, isProcessing = true) }

        viewModelScope.launch {
            repository.renamePdf(target, newName)
                .onSuccess { renamedDoc ->
                    val updatedList = runCatching { repository.getScannedPdfs() }.getOrElse {
                        _uiState.value.documents.map {
                            if (it.file.absolutePath == target.file.absolutePath) renamedDoc else it
                        }
                    }
                    _uiState.update { state ->
                        state.copy(
                            documents = updatedList,
                            filteredDocuments = filterDocuments(updatedList, state.searchQuery),
                            isProcessing = false,
                        )
                    }
                    sendEvent(PdfLibraryEvent.ShowSnackbar("Renombrado a «${renamedDoc.name}»"))
                }
                .onFailure { error ->
                    _uiState.update { it.copy(isProcessing = false) }
                    sendEvent(
                        PdfLibraryEvent.ShowSnackbar(
                            error.message ?: "No se pudo renombrar el documento.",
                        ),
                    )
                }
        }
    }

    fun onSaveToDownloads(document: PdfDocument) {
        if (!isApi29OrHigher()) {
            pendingLegacyExportDoc = document
            sendEvent(PdfLibraryEvent.RequestLegacyExport(document))
            return
        }

        _uiState.update { it.copy(isProcessing = true) }
        viewModelScope.launch {
            repository.exportToDownloads(document)
                .onSuccess { savedName ->
                    _uiState.update { it.copy(isProcessing = false) }
                    sendEvent(PdfLibraryEvent.ShowSnackbar("Guardado en Descargas: $savedName"))
                }
                .onFailure { error ->
                    _uiState.update { it.copy(isProcessing = false) }
                    sendEvent(
                        PdfLibraryEvent.ShowSnackbar(
                            error.message ?: "No se pudo guardar en Descargas.",
                        ),
                    )
                }
        }
    }

    fun onLegacyExportUriSelected(destinationUri: Uri?) {
        val document = pendingLegacyExportDoc
        pendingLegacyExportDoc = null
        if (document == null || destinationUri == null) return

        _uiState.update { it.copy(isProcessing = true) }
        viewModelScope.launch {
            repository.exportToUri(document, destinationUri)
                .onSuccess {
                    _uiState.update { it.copy(isProcessing = false) }
                    sendEvent(PdfLibraryEvent.ShowSnackbar("Copia guardada: ${document.name}"))
                }
                .onFailure { error ->
                    _uiState.update { it.copy(isProcessing = false) }
                    sendEvent(
                        PdfLibraryEvent.ShowSnackbar(
                            error.message ?: "No se pudo guardar la copia del documento.",
                        ),
                    )
                }
        }
    }

    fun onRequestDelete(document: PdfDocument) {
        _uiState.update { it.copy(documentToDelete = document) }
    }

    fun onDismissDeleteDialog() {
        _uiState.update { it.copy(documentToDelete = null) }
    }

    fun onConfirmDelete() {
        val target = _uiState.value.documentToDelete ?: return
        _uiState.update { it.copy(documentToDelete = null, isProcessing = true) }

        viewModelScope.launch {
            repository.deletePdf(target)
                .onSuccess {
                    val updatedList = runCatching { repository.getScannedPdfs() }.getOrElse {
                        _uiState.value.documents.filterNot {
                            it.file.absolutePath == target.file.absolutePath
                        }
                    }
                    _uiState.update { state ->
                        state.copy(
                            documents = updatedList,
                            filteredDocuments = filterDocuments(updatedList, state.searchQuery),
                            isProcessing = false,
                        )
                    }
                    sendEvent(PdfLibraryEvent.ShowSnackbar("«${target.displayName}» eliminado"))
                }
                .onFailure { error ->
                    _uiState.update { it.copy(isProcessing = false) }
                    sendEvent(
                        PdfLibraryEvent.ShowSnackbar(
                            error.message ?: "No se pudo eliminar el documento.",
                        ),
                    )
                }
        }
    }

    fun onExternalError(message: String) {
        sendEvent(PdfLibraryEvent.ShowSnackbar(message))
    }

    private fun filterDocuments(documents: List<PdfDocument>, query: String): List<PdfDocument> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return documents
        return documents.filter { doc ->
            doc.displayName.contains(trimmed, ignoreCase = true) ||
                doc.name.contains(trimmed, ignoreCase = true)
        }
    }

    private fun sendEvent(event: PdfLibraryEvent) {
        viewModelScope.launch {
            _events.send(event)
        }
    }

    companion object {
        fun provideFactory(context: Context): ViewModelProvider.Factory {
            val appContext = context.applicationContext
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return PdfLibraryViewModel(LocalPdfRepository(appContext)) as T
                }
            }
        }
    }
}
