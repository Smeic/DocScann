package com.example.quickscanpdf.data

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object PdfFormatters {
    private val INVALID_FILENAME_CHARS = Regex("[\\\\/:*?\"<>|\\p{Cntrl}]")

    /**
     * Limpia y normaliza el nombre de archivo ingresado por el usuario (sin extensión `.pdf`).
     * Devuelve cadena vacía si no queda ningún carácter válido.
     */
    fun sanitizeBaseName(rawName: String): String {
        val withoutExtension = rawName.trim().replace(Regex("\\.pdf$", RegexOption.IGNORE_CASE), "")
        return withoutExtension
            .replace(INVALID_FILENAME_CHARS, "_")
            .trim()
            .trim('.')
            .trim()
    }

    /**
     * Genera el nombre sugerido por defecto con el formato `Escaneo_YYYYMMDD_HHmm`.
     */
    fun defaultScanName(timestampMillis: Long = System.currentTimeMillis()): String {
        val formatter = SimpleDateFormat("yyyyMMdd_HHmm", Locale.getDefault())
        return "Escaneo_${formatter.format(Date(timestampMillis))}"
    }

    /**
     * Formatea el tamaño de un archivo en B, KB o MB legible para el usuario.
     */
    fun formatFileSize(sizeBytes: Long, locale: Locale = Locale.getDefault()): String {
        val safeBytes = sizeBytes.coerceAtLeast(0L)
        return when {
            safeBytes < 1024L -> "$safeBytes B"
            safeBytes < 1024L * 1024L -> {
                val kb = safeBytes / 1024.0
                if (kb >= 100.0) {
                    String.format(locale, "%.0f KB", kb)
                } else {
                    String.format(locale, "%.1f KB", kb)
                }
            }
            else -> {
                val mb = safeBytes / (1024.0 * 1024.0)
                String.format(locale, "%.2f MB", mb)
            }
        }
    }

    /**
     * Formatea el número de páginas de un PDF (`1 pág.` / `3 págs.`), o `null` si no está disponible.
     */
    fun formatPageCount(pageCount: Int?): String? {
        if (pageCount == null || pageCount <= 0) return null
        return if (pageCount == 1) "1 pág." else "$pageCount págs."
    }

    /**
     * Formatea la fecha de modificación/creación de un documento.
     */
    fun formatDate(timestampMillis: Long, locale: Locale = Locale.getDefault()): String {
        val formatter = SimpleDateFormat("dd MMM yyyy, HH:mm", locale)
        return formatter.format(Date(timestampMillis))
    }
}
