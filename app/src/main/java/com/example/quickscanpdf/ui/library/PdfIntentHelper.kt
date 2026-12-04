package com.example.quickscanpdf.ui.library

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import com.example.quickscanpdf.R

object PdfIntentHelper {
    private const val PDF_MIME_TYPE = "application/pdf"

    /**
     * Abre el PDF con el visor instalado en el dispositivo usando FileProvider.
     * Devuelve `null` si se abrió correctamente o un mensaje de error si falló.
     */
    fun openPdf(context: Context, contentUri: Uri): String? {
        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(contentUri, PDF_MIME_TYPE)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (context !is Activity) {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        return try {
            context.startActivity(viewIntent)
            null
        } catch (_: ActivityNotFoundException) {
            context.getString(R.string.error_no_pdf_viewer)
        } catch (_: Exception) {
            context.getString(R.string.error_no_pdf_viewer)
        }
    }

    /**
     * Comparte el PDF usando el selector del sistema con permisos de lectura temporales.
     * Devuelve `null` si se lanzó correctamente o un mensaje de error si falló.
     */
    fun sharePdf(context: Context, contentUri: Uri, fileName: String): String? {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = PDF_MIME_TYPE
            putExtra(Intent.EXTRA_STREAM, contentUri)
            putExtra(Intent.EXTRA_SUBJECT, fileName)
            clipData = ClipData.newRawUri(fileName, contentUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooserIntent = Intent.createChooser(
            shareIntent,
            context.getString(R.string.share_chooser_title),
        ).apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (context !is Activity) {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        return try {
            context.startActivity(chooserIntent)
            null
        } catch (_: Exception) {
            context.getString(R.string.error_share_failed)
        }
    }
}

tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
