package com.example.quickscanpdf.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class PdfFormattersTest {

    @Test
    fun sanitizeBaseName_stripsExtensionAndInvalidCharacters() {
        assertEquals("Factura_Luz", PdfFormatters.sanitizeBaseName("  Factura_Luz.pdf  "))
        assertEquals("Recibo_01_2026", PdfFormatters.sanitizeBaseName("Recibo/01:2026.PDF"))
        assertEquals("", PdfFormatters.sanitizeBaseName("   ...   "))
        assertEquals("", PdfFormatters.sanitizeBaseName(".pdf"))
    }

    @Test
    fun defaultScanName_followsExpectedPattern() {
        val name = PdfFormatters.defaultScanName()
        assertTrue(
            "Expected Escaneo_YYYYMMDD_HHmm but got $name",
            Regex("^Escaneo_\\d{8}_\\d{4}$").matches(name),
        )
    }

    @Test
    fun formatFileSize_formatsBytesKbAndMb() {
        assertEquals("512 B", PdfFormatters.formatFileSize(512L, Locale.US))
        assertEquals("10.0 KB", PdfFormatters.formatFileSize(10_240L, Locale.US))
        assertEquals("250 KB", PdfFormatters.formatFileSize(256_000L, Locale.US))
        assertEquals("1.50 MB", PdfFormatters.formatFileSize(1_572_864L, Locale.US))
    }
}
