package com.example.quickscanpdf.ui.library

import android.net.Uri
import com.example.quickscanpdf.data.PdfDocument
import com.example.quickscanpdf.data.PdfRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class PdfLibraryViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun loadsDocumentsSortedAndFiltersBySearchQuery() = runTest {
        val doc1 = sampleDoc("Factura_Agua", 2_000L)
        val doc2 = sampleDoc("Contrato_Piso", 1_000L)
        val repo = FakePdfRepository(mutableListOf(doc1, doc2))

        val viewModel = PdfLibraryViewModel(repository = repo, isApi29OrHigher = { true })
        advanceUntilIdle()

        assertEquals(2, viewModel.uiState.value.filteredDocuments.size)

        viewModel.onSearchQueryChange("contrato")
        assertEquals(listOf(doc2), viewModel.uiState.value.filteredDocuments)

        viewModel.onSearchQueryChange("")
        assertEquals(listOf(doc1, doc2), viewModel.uiState.value.filteredDocuments)
    }

    @Test
    fun renameAndDeleteUpdateListAndEmitSnackbar() = runTest {
        val doc = sampleDoc("Escaneo_20261204_1700", 1_000L)
        val repo = FakePdfRepository(mutableListOf(doc))
        val viewModel = PdfLibraryViewModel(repository = repo, isApi29OrHigher = { true })
        advanceUntilIdle()

        viewModel.onRequestRename(doc)
        viewModel.onConfirmRename("Factura_Final")
        advanceUntilIdle()

        assertEquals(1, viewModel.uiState.value.documents.size)
        assertEquals("Factura_Final", viewModel.uiState.value.documents.first().displayName)
        val renameEvent = viewModel.events.first()
        assertTrue(renameEvent is PdfLibraryEvent.ShowSnackbar)

        val renamed = viewModel.uiState.value.documents.first()
        viewModel.onRequestDelete(renamed)
        viewModel.onConfirmDelete()
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.documents.isEmpty())
        val deleteEvent = viewModel.events.first()
        assertTrue(deleteEvent is PdfLibraryEvent.ShowSnackbar)
    }

    @Test
    fun saveToDownloadsBelowApi29RequestsLegacyExport() = runTest {
        val doc = sampleDoc("Nota", 1_000L)
        val repo = FakePdfRepository(mutableListOf(doc))
        val viewModel = PdfLibraryViewModel(repository = repo, isApi29OrHigher = { false })
        advanceUntilIdle()

        viewModel.onSaveToDownloads(doc)
        val event = viewModel.events.first()
        assertEquals(PdfLibraryEvent.RequestLegacyExport(doc), event)
    }

    private fun sampleDoc(baseName: String, modifiedMillis: Long) = PdfDocument(
        file = File("/tmp/$baseName.pdf"),
        name = "$baseName.pdf",
        displayName = baseName,
        sizeBytes = 12_000L,
        lastModifiedMillis = modifiedMillis,
        pageCount = 2,
    )

    private class FakePdfRepository(
        private val items: MutableList<PdfDocument>,
    ) : PdfRepository {
        override suspend fun getScannedPdfs(): List<PdfDocument> =
            items.sortedByDescending { it.lastModifiedMillis }

        override suspend fun saveScannedPdf(sourceUri: Uri, desiredName: String): Result<PdfDocument> {
            val doc = PdfDocument(
                file = File("/tmp/$desiredName.pdf"),
                name = "$desiredName.pdf",
                displayName = desiredName,
                sizeBytes = 8_000L,
                lastModifiedMillis = System.currentTimeMillis(),
                pageCount = 1,
            )
            items.add(0, doc)
            return Result.success(doc)
        }

        override suspend fun renamePdf(document: PdfDocument, newName: String): Result<PdfDocument> {
            val idx = items.indexOfFirst { it.file.absolutePath == document.file.absolutePath }
            if (idx == -1) return Result.failure(IllegalStateException("Not found"))
            val updated = document.copy(
                file = File("/tmp/$newName.pdf"),
                name = "$newName.pdf",
                displayName = newName,
            )
            items[idx] = updated
            return Result.success(updated)
        }

        override suspend fun deletePdf(document: PdfDocument): Result<Unit> {
            items.removeAll { it.file.absolutePath == document.file.absolutePath }
            return Result.success(Unit)
        }

        override suspend fun exportToDownloads(document: PdfDocument): Result<String> =
            Result.success(document.name)

        override suspend fun exportToUri(document: PdfDocument, destinationUri: Uri): Result<Unit> =
            Result.success(Unit)

        override fun getShareableUri(document: PdfDocument): Uri =
            throw UnsupportedOperationException("Not needed in JVM unit test")
    }
}
