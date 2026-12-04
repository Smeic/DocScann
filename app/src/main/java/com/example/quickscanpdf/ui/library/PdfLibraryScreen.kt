package com.example.quickscanpdf.ui.library

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.quickscanpdf.R
import com.example.quickscanpdf.data.PdfDocument
import com.example.quickscanpdf.data.PdfFormatters
import com.example.quickscanpdf.theme.PdfAccentDark
import com.example.quickscanpdf.theme.PdfAccentLight
import com.example.quickscanpdf.theme.PdfContainerDark
import com.example.quickscanpdf.theme.PdfContainerLight
import com.example.quickscanpdf.theme.QuickScanPDFTheme
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult
import java.io.File

@Composable
fun PdfLibraryRoute() {
    val context = LocalContext.current
    val viewModel: PdfLibraryViewModel = viewModel(
        factory = PdfLibraryViewModel.provideFactory(context),
    )

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    // Configuración oficial de ML Kit Document Scanner API (modo completo, multipágina y galería)
    val scannerOptions = remember {
        GmsDocumentScannerOptions.Builder()
            .setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_FULL)
            .setResultFormats(GmsDocumentScannerOptions.RESULT_FORMAT_PDF)
            .setGalleryImportAllowed(true)
            .build()
    }
    val scanner = remember(scannerOptions) {
        GmsDocumentScanning.getClient(scannerOptions)
    }

    val scannerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult(),
    ) { activityResult ->
        if (activityResult.resultCode != Activity.RESULT_OK) {
            // El usuario canceló el escaneo; manejar sin errores ni crashes
            return@rememberLauncherForActivityResult
        }
        val scanningResult = GmsDocumentScanningResult.fromActivityResultIntent(activityResult.data)
        val scannedPdf = scanningResult?.pdf
        if (scannedPdf != null) {
            viewModel.onScanCompleted(
                pdfUri = scannedPdf.uri,
                pageCount = scannedPdf.pageCount,
            )
        } else {
            viewModel.onExternalError("No se obtuvo ningún PDF del escaneo.")
        }
    }

    // Storage Access Framework para guardar una copia en Android < 10
    val legacyExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf"),
    ) { destinationUri ->
        viewModel.onLegacyExportUriSelected(destinationUri)
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is PdfLibraryEvent.ShowSnackbar -> {
                    snackbarHostState.showSnackbar(
                        message = event.message,
                        duration = SnackbarDuration.Short,
                    )
                }
                is PdfLibraryEvent.OpenPdf -> {
                    PdfIntentHelper.openPdf(context, event.uri)?.let { errorMsg ->
                        snackbarHostState.showSnackbar(
                            message = errorMsg,
                            duration = SnackbarDuration.Short,
                        )
                    }
                }
                is PdfLibraryEvent.SharePdf -> {
                    PdfIntentHelper.sharePdf(context, event.uri, event.document.name)?.let { errorMsg ->
                        snackbarHostState.showSnackbar(
                            message = errorMsg,
                            duration = SnackbarDuration.Short,
                        )
                    }
                }
                is PdfLibraryEvent.RequestLegacyExport -> {
                    legacyExportLauncher.launch(event.document.name)
                }
            }
        }
    }

    val launchDocumentScanner: () -> Unit = {
        val activity = context.findActivity()
        if (activity == null) {
            viewModel.onExternalError(context.getString(R.string.error_scanner_start))
        } else {
            scanner.getStartScanIntent(activity)
                .addOnSuccessListener { intentSender ->
                    try {
                        scannerLauncher.launch(
                            IntentSenderRequest.Builder(intentSender).build(),
                        )
                    } catch (_: Exception) {
                        viewModel.onExternalError(context.getString(R.string.error_scanner_start))
                    }
                }
                .addOnFailureListener { error ->
                    val detail = error.localizedMessage?.takeIf { it.isNotBlank() }
                    viewModel.onExternalError(
                        detail ?: context.getString(R.string.error_scanner_start),
                    )
                }
        }
    }

    PdfLibraryScreen(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        onSearchQueryChange = viewModel::onSearchQueryChange,
        onScanClick = launchDocumentScanner,
        onOpenDocument = viewModel::onOpenDocument,
        onShareDocument = viewModel::onShareDocument,
        onRenameDocument = viewModel::onRequestRename,
        onSaveToDownloads = viewModel::onSaveToDownloads,
        onDeleteDocument = viewModel::onRequestDelete,
        onConfirmSaveScan = viewModel::onConfirmSaveScan,
        onDismissSaveScan = viewModel::onDismissSaveScanDialog,
        onConfirmRename = viewModel::onConfirmRename,
        onDismissRename = viewModel::onDismissRenameDialog,
        onConfirmDelete = viewModel::onConfirmDelete,
        onDismissDelete = viewModel::onDismissDeleteDialog,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfLibraryScreen(
    uiState: PdfLibraryUiState,
    snackbarHostState: SnackbarHostState,
    onSearchQueryChange: (String) -> Unit,
    onScanClick: () -> Unit,
    onOpenDocument: (PdfDocument) -> Unit,
    onShareDocument: (PdfDocument) -> Unit,
    onRenameDocument: (PdfDocument) -> Unit,
    onSaveToDownloads: (PdfDocument) -> Unit,
    onDeleteDocument: (PdfDocument) -> Unit,
    onConfirmSaveScan: (String) -> Unit,
    onDismissSaveScan: () -> Unit,
    onConfirmRename: (String) -> Unit,
    onDismissRename: () -> Unit,
    onConfirmDelete: () -> Unit,
    onDismissDelete: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                        if (uiState.documents.isNotEmpty()) {
                            val count = uiState.documents.size
                            val subtitle = if (count == 1) "1 documento PDF" else "$count documentos PDF"
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onScanClick,
                icon = {
                    Icon(
                        imageVector = Icons.Rounded.DocumentScanner,
                        contentDescription = null,
                    )
                },
                text = {
                    Text(
                        text = stringResource(R.string.scan_button),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            if (uiState.isProcessing) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            SearchBarField(
                query = uiState.searchQuery,
                onQueryChange = onSearchQueryChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            )

            when {
                uiState.isLoading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator()
                    }
                }
                uiState.documents.isEmpty() -> {
                    EmptyLibraryState(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 32.dp),
                    )
                }
                uiState.filteredDocuments.isEmpty() -> {
                    EmptySearchState(
                        query = uiState.searchQuery,
                        onClearSearch = { onSearchQueryChange("") },
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 32.dp),
                    )
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 8.dp,
                            bottom = 96.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(
                            items = uiState.filteredDocuments,
                            key = { it.file.absolutePath },
                        ) { document ->
                            PdfDocumentRow(
                                document = document,
                                onClick = { onOpenDocument(document) },
                                onOpen = { onOpenDocument(document) },
                                onShare = { onShareDocument(document) },
                                onRename = { onRenameDocument(document) },
                                onSaveToDownloads = { onSaveToDownloads(document) },
                                onDelete = { onDeleteDocument(document) },
                            )
                        }
                    }
                }
            }
        }
    }

    uiState.pendingScan?.let { pending ->
        SaveScanDialog(
            pendingScan = pending,
            onDismiss = onDismissSaveScan,
            onConfirm = onConfirmSaveScan,
        )
    }

    uiState.documentToRename?.let { document ->
        RenameDocumentDialog(
            document = document,
            onDismiss = onDismissRename,
            onConfirm = onConfirmRename,
        )
    }

    uiState.documentToDelete?.let { document ->
        DeleteDocumentDialog(
            document = document,
            onDismiss = onDismissDelete,
            onConfirm = onConfirmDelete,
        )
    }
}

@Composable
private fun SearchBarField(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = modifier,
        singleLine = true,
        shape = RoundedCornerShape(28.dp),
        placeholder = {
            Text(
                text = stringResource(R.string.search_placeholder),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        leadingIcon = {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.clear_search),
                    )
                }
            }
        },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surface,
            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
        ),
    )
}

@Composable
private fun PdfDocumentRow(
    document: PdfDocument,
    onClick: () -> Unit,
    onOpen: () -> Unit,
    onShare: () -> Unit,
    onRename: () -> Unit,
    onSaveToDownloads: () -> Unit,
    onDelete: () -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val isDark = isSystemInDarkTheme()
    val pdfIconTint = if (isDark) PdfAccentDark else PdfAccentLight
    val pdfBadgeContainer = if (isDark) PdfContainerDark else PdfContainerLight

    val metadataText = remember(document.lastModifiedMillis, document.pageCount, document.sizeBytes) {
        buildList {
            add(PdfFormatters.formatDate(document.lastModifiedMillis))
            PdfFormatters.formatPageCount(document.pageCount)?.let { add(it) }
            add(PdfFormatters.formatFileSize(document.sizeBytes))
        }.joinToString(" • ")
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface,
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(pdfBadgeContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.PictureAsPdf,
                    contentDescription = stringResource(R.string.pdf_icon_description),
                    tint = pdfIconTint,
                    modifier = Modifier.size(26.dp),
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = document.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = metadataText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = stringResource(R.string.menu_more_options),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                ) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.action_open)) },
                        leadingIcon = {
                            Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null)
                        },
                        onClick = {
                            menuExpanded = false
                            onOpen()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.action_share)) },
                        leadingIcon = {
                            Icon(Icons.Rounded.Share, contentDescription = null)
                        },
                        onClick = {
                            menuExpanded = false
                            onShare()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.action_rename)) },
                        leadingIcon = {
                            Icon(Icons.Rounded.DriveFileRenameOutline, contentDescription = null)
                        },
                        onClick = {
                            menuExpanded = false
                            onRename()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.action_save_downloads)) },
                        leadingIcon = {
                            Icon(Icons.Rounded.Download, contentDescription = null)
                        },
                        onClick = {
                            menuExpanded = false
                            onSaveToDownloads()
                        },
                    )
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = stringResource(R.string.action_delete),
                                color = MaterialTheme.colorScheme.error,
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onDelete()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyLibraryState(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(84.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.DocumentScanner,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(42.dp),
            )
        }
        Spacer(modifier = Modifier.height(20.dp))
        Text(
            text = stringResource(R.string.empty_library_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.empty_library_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(64.dp))
    }
}

@Composable
private fun EmptySearchState(
    query: String,
    onClearSearch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = Icons.Rounded.SearchOff,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(52.dp),
        )
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = stringResource(R.string.empty_search_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.empty_search_subtitle, query.trim()),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(16.dp))
        OutlinedButton(onClick = onClearSearch) {
            Text(text = stringResource(R.string.clear_search))
        }
        Spacer(modifier = Modifier.height(64.dp))
    }
}

@Preview(showBackground = true)
@Composable
private fun PdfLibraryScreenPreview() {
    val sampleDocs = listOf(
        PdfDocument(
            file = File("/scanned_pdfs/Factura_Electricidad.pdf"),
            name = "Factura_Electricidad.pdf",
            displayName = "Factura_Electricidad",
            sizeBytes = 248_500L,
            lastModifiedMillis = 1_764_864_000_000L,
            pageCount = 2,
        ),
        PdfDocument(
            file = File("/scanned_pdfs/Contrato_Alquiler.pdf"),
            name = "Contrato_Alquiler.pdf",
            displayName = "Contrato_Alquiler",
            sizeBytes = 1_450_000L,
            lastModifiedMillis = 1_764_777_600_000L,
            pageCount = 6,
        ),
    )

    QuickScanPDFTheme(dynamicColor = false) {
        PdfLibraryScreen(
            uiState = PdfLibraryUiState(
                documents = sampleDocs,
                filteredDocuments = sampleDocs,
                isLoading = false,
            ),
            snackbarHostState = remember { SnackbarHostState() },
            onSearchQueryChange = {},
            onScanClick = {},
            onOpenDocument = {},
            onShareDocument = {},
            onRenameDocument = {},
            onSaveToDownloads = {},
            onDeleteDocument = {},
            onConfirmSaveScan = {},
            onDismissSaveScan = {},
            onConfirmRename = {},
            onDismissRename = {},
            onConfirmDelete = {},
            onDismissDelete = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun PdfLibraryEmptyPreview() {
    QuickScanPDFTheme(dynamicColor = false) {
        PdfLibraryScreen(
            uiState = PdfLibraryUiState(isLoading = false),
            snackbarHostState = remember { SnackbarHostState() },
            onSearchQueryChange = {},
            onScanClick = {},
            onOpenDocument = {},
            onShareDocument = {},
            onRenameDocument = {},
            onSaveToDownloads = {},
            onDeleteDocument = {},
            onConfirmSaveScan = {},
            onDismissSaveScan = {},
            onConfirmRename = {},
            onDismissRename = {},
            onConfirmDelete = {},
            onDismissDelete = {},
        )
    }
}
