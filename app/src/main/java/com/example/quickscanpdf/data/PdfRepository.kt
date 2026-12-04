package com.example.quickscanpdf.data

import android.content.ContentValues
import android.content.Context
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import androidx.core.content.FileProvider
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

interface PdfRepository {
    suspend fun getScannedPdfs(): List<PdfDocument>
    suspend fun saveScannedPdf(sourceUri: Uri, desiredName: String): Result<PdfDocument>
    suspend fun renamePdf(document: PdfDocument, newName: String): Result<PdfDocument>
    suspend fun deletePdf(document: PdfDocument): Result<Unit>
    suspend fun exportToDownloads(document: PdfDocument): Result<String>
    suspend fun exportToUri(document: PdfDocument, destinationUri: Uri): Result<Unit>
    fun getShareableUri(document: PdfDocument): Uri
}

class LocalPdfRepository(
    private val context: Context,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : PdfRepository {

    private val scannedPdfsDir: File
        get() = File(context.filesDir, SCANNED_PDFS_DIR).apply {
            if (!exists()) {
                mkdirs()
            }
        }

    override suspend fun getScannedPdfs(): List<PdfDocument> = withContext(ioDispatcher) {
        val files = scannedPdfsDir
            .listFiles { file -> file.isFile && file.extension.equals("pdf", ignoreCase = true) }
            .orEmpty()

        files
            .sortedByDescending { it.lastModified() }
            .map { file -> file.toPdfDocument() }
    }

    override suspend fun saveScannedPdf(
        sourceUri: Uri,
        desiredName: String,
    ): Result<PdfDocument> = withContext(ioDispatcher) {
        runCatching {
            val baseName = PdfFormatters.sanitizeBaseName(desiredName)
            require(baseName.isNotEmpty()) { "El nombre del documento no es válido." }

            val targetFile = resolveUniqueFile(baseName)
            val inputStream = context.contentResolver.openInputStream(sourceUri)
                ?: throw IOException("No se pudo leer el PDF generado por el escáner.")

            try {
                inputStream.use { input ->
                    targetFile.outputStream().use { output ->
                        input.copyTo(output)
                        output.flush()
                    }
                }
            } catch (e: Exception) {
                if (targetFile.exists()) {
                    targetFile.delete()
                }
                throw e
            }

            targetFile.toPdfDocument()
        }
    }

    override suspend fun renamePdf(
        document: PdfDocument,
        newName: String,
    ): Result<PdfDocument> = withContext(ioDispatcher) {
        runCatching {
            val sanitizedBase = PdfFormatters.sanitizeBaseName(newName)
            require(sanitizedBase.isNotEmpty()) { "El nombre del documento no es válido." }

            val targetFileName = "$sanitizedBase.pdf"
            val targetFile = File(scannedPdfsDir, targetFileName)

            if (document.file.absolutePath == targetFile.absolutePath) {
                return@runCatching document
            }

            val existingDuplicate = scannedPdfsDir.listFiles().orEmpty().any { existing ->
                existing.absolutePath != document.file.absolutePath &&
                    existing.name.equals(targetFileName, ignoreCase = true)
            }
            if (existingDuplicate || targetFile.exists()) {
                throw IllegalStateException("Ya existe un documento llamado «$sanitizedBase».")
            }

            val renamed = document.file.renameTo(targetFile)
            if (!renamed) {
                throw IOException("No se pudo renombrar el archivo.")
            }

            targetFile.toPdfDocument()
        }
    }

    override suspend fun deletePdf(document: PdfDocument): Result<Unit> = withContext(ioDispatcher) {
        runCatching {
            if (document.file.exists() && !document.file.delete()) {
                throw IOException("No se pudo eliminar el archivo.")
            }
        }
    }

    override suspend fun exportToDownloads(document: PdfDocument): Result<String> = withContext(ioDispatcher) {
        runCatching {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                throw UnsupportedOperationException("Usa el selector del sistema en versiones anteriores a Android 10.")
            }

            val resolver = context.contentResolver
            val contentValues = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, document.name)
                put(MediaStore.Downloads.MIME_TYPE, PDF_MIME_TYPE)
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                put(MediaStore.Downloads.IS_PENDING, 1)
            }

            val collection = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            val insertedUri = resolver.insert(collection, contentValues)
                ?: throw IOException("No se pudo crear el archivo en Descargas.")

            try {
                resolver.openOutputStream(insertedUri)?.use { output ->
                    document.file.inputStream().use { input ->
                        input.copyTo(output)
                        output.flush()
                    }
                } ?: throw IOException("No se pudo escribir en Descargas.")

                val completedValues = ContentValues().apply {
                    put(MediaStore.Downloads.IS_PENDING, 0)
                }
                resolver.update(insertedUri, completedValues, null, null)
                document.name
            } catch (e: Exception) {
                resolver.delete(insertedUri, null, null)
                throw e
            }
        }
    }

    override suspend fun exportToUri(
        document: PdfDocument,
        destinationUri: Uri,
    ): Result<Unit> = withContext(ioDispatcher) {
        runCatching {
            context.contentResolver.openOutputStream(destinationUri)?.use { output ->
                document.file.inputStream().use { input ->
                    input.copyTo(output)
                    output.flush()
                }
            } ?: throw IOException("No se pudo abrir la ubicación seleccionada.")
            Unit
        }
    }

    override fun getShareableUri(document: PdfDocument): Uri {
        val authority = "${context.packageName}.fileprovider"
        return FileProvider.getUriForFile(context, authority, document.file)
    }

    private fun resolveUniqueFile(baseName: String): File {
        var candidate = File(scannedPdfsDir, "$baseName.pdf")
        var suffix = 1
        while (candidate.exists()) {
            candidate = File(scannedPdfsDir, "${baseName}_$suffix.pdf")
            suffix++
        }
        return candidate
    }

    private fun File.toPdfDocument(): PdfDocument {
        return PdfDocument(
            file = this,
            name = name,
            displayName = nameWithoutExtension,
            sizeBytes = length(),
            lastModifiedMillis = lastModified(),
            pageCount = readPageCount(this),
        )
    }

    private fun readPageCount(file: File): Int? {
        return runCatching {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
                PdfRenderer(descriptor).use { renderer ->
                    renderer.pageCount
                }
            }
        }.getOrNull()
    }

    companion object {
        const val SCANNED_PDFS_DIR = "scanned_pdfs"
        const val PDF_MIME_TYPE = "application/pdf"
    }
}
