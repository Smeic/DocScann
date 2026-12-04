---
name: android-doc-scanner
description: Guía de arquitectura y buenas prácticas para desarrollar una app Android de escaneo de documentos a PDF usando Kotlin, Jetpack Compose y ML Kit Document Scanner API.
---

# Reglas de Desarrollo Android (Document Scanner to PDF)

## Stack Técnico Obligatorio
- **Lenguaje y UI:** Kotlin, Jetpack Compose, Material 3 y Gradle con Kotlin DSL (`build.gradle.kts`).
- **Arquitectura:** MVVM (`ViewModel` + `StateFlow` para el estado de la UI).
- **Motor de escaneo:** Usar exclusivamente **ML Kit Document Scanner API** (`com.google.android.gms:play-services-mlkit-document-scanner`).
  - Configurar `GmsDocumentScannerOptions` con `SCANNER_MODE_FULL`, `RESULT_FORMAT_PDF` (y `RESULT_FORMAT_JPEG` si se requiere miniatura), permitiendo escaneo multipágina y importación desde galería (`setGalleryImportAllowed(true)`).
  - Lanzar el escáner con `ActivityResultContracts.StartIntentSenderForResult`.
  - **PROHIBIDO:** No implementar CameraX, no usar OpenCV y no solicitar `Manifest.permission.CAMERA` ni permisos de almacenamiento obsoletos (`WRITE_EXTERNAL_STORAGE`).
- **Gestión de archivos PDF:**
  - Copiar el PDF generado por ML Kit desde su `Uri` temporal al almacenamiento interno de la app (`context.filesDir/scanned_pdfs`) con un nombre legible.
  - Configurar un `FileProvider` en `AndroidManifest.xml` y `res/xml/file_paths.xml` para poder abrir los PDFs con el visor del sistema (`Intent.ACTION_VIEW`) y compartirlos (`Intent.ACTION_SEND`) con `FLAG_GRANT_READ_URI_PERMISSION`.
  - Para guardar una copia en la carpeta Descargas del usuario, usar `MediaStore.Downloads` (Android 10+) o Storage Access Framework (`ActivityResultContracts.CreateDocument`).

## Estándares de Código
- Realizar todas las operaciones de copia, renombrado y borrado de archivos en `Dispatchers.IO`.
- Manejar correctamente el caso en que el usuario cancela el escaneo sin crashear la app.
- Mostrar tamaño del archivo (KB/MB) y fecha de creación formateada en la lista de documentos.