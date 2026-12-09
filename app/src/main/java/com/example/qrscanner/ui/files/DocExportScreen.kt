package com.example.qrscanner.ui.files

import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.LocalContentColor
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.pluralStringResource
import com.example.qrscanner.R
import androidx.compose.foundation.layout.RowScope
import android.app.Application
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.qrscanner.QrScannerApp
import com.example.qrscanner.export.ExportFormat
import com.example.qrscanner.export.Exporter
import com.example.qrscanner.imaging.PageRenderer
import com.example.qrscanner.ui.common.PageImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class DocExportViewModel(application: Application, handle: SavedStateHandle) : AndroidViewModel(application) {
    private val app = application as QrScannerApp
    private val repo = app.docRepository
    val docId: Long = checkNotNull(handle["docId"])

    val doc = repo.observe(docId).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val busy = MutableStateFlow(false)

    /** Builds the export files (fresh each time, so they always match the latest edits). */
    fun toggleFavourite() {
        val d = doc.value ?: return
        viewModelScope.launch { repo.setFavourite(docId, !d.doc.favourite) }
    }

    fun prepare(name: String, format: ExportFormat, then: (List<File>) -> Unit) {
        viewModelScope.launch {
            busy.value = true
            repo.rename(docId, name)
            val files = withContext(Dispatchers.IO) {
                val pages = repo.get(docId)?.sortedPages.orEmpty()
                val dir = Exporter.exportDir(app).also { d -> d.listFiles()?.forEach { it.delete() } }
                val base = Exporter.safeName(name)
                when (format) {
                    ExportFormat.PDF -> listOf(
                        Exporter.imagesToPdf(pages.map { p -> { PageRenderer.render(p) } }, File(dir, "$base.pdf"))
                    )
                    ExportFormat.PNG -> pages.mapIndexedNotNull { i, p ->
                        val bmp = PageRenderer.render(p) ?: return@mapIndexedNotNull null
                        val fileName = if (pages.size == 1) "$base.png" else "${base}_${i + 1}.png"
                        Exporter.bitmapToPng(bmp, File(dir, fileName)).also { bmp.recycle() }
                    }
                }
            }
            busy.value = false
            then(files)
        }
    }

    fun copyOut(files: List<File>, target: Uri, isTree: Boolean, mime: String, done: (Int) -> Unit) {
        viewModelScope.launch {
            val n = withContext(Dispatchers.IO) {
                if (isTree) Exporter.copyToTree(app, files, mime, target)
                else if (Exporter.copyToUri(app, files.first(), target)) 1 else 0
            }
            done(n)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocExportScreen(onBack: () -> Unit, onEdit: (Long) -> Unit, viewModel: DocExportViewModel = viewModel()) {
    val context = LocalContext.current
    val doc by viewModel.doc.collectAsState()
    val busy by viewModel.busy.collectAsState()
    val pages = doc?.sortedPages.orEmpty()
    var name by remember { mutableStateOf("") }
    LaunchedEffect(doc?.doc?.id) { doc?.doc?.name?.let { if (name.isEmpty()) name = it } }
    var format by remember { mutableStateOf(ExportFormat.PDF) }

    // Files waiting for the user to pick a save location
    var pending by remember { mutableStateOf<List<File>>(emptyList()) }
    val report: (Int) -> Unit = { n ->
        val msg = if (n > 0) context.resources.getQuantityString(R.plurals.export_saved_files, n, n)
        else context.getString(R.string.export_failed_save)
        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
    }
    val savePdf = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null) viewModel.copyOut(pending, uri, false, ExportFormat.PDF.mime, report)
    }
    val savePng = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { uri ->
        if (uri != null) viewModel.copyOut(pending, uri, false, ExportFormat.PNG.mime, report)
    }
    val saveFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) viewModel.copyOut(pending, uri, true, ExportFormat.PNG.mime, report)
    }

    fun withFiles(block: (List<File>) -> Unit) = viewModel.prepare(name, format) { files ->
        if (files.isEmpty()) Toast.makeText(context, context.getString(R.string.export_nothing), Toast.LENGTH_SHORT).show()
        else block(files)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.action_back)) }
                },
                title = {
                    // The document's file name (updates as you rename it below)
                    Text(
                        name.ifBlank { doc?.doc?.name ?: stringResource(R.string.export_title) },
                        fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                },
                actions = {
                    doc?.let { d ->
                        IconButton(onClick = viewModel::toggleFavourite) {
                            Icon(
                                if (d.doc.favourite) Icons.Filled.Star else Icons.Outlined.StarOutline,
                                contentDescription = stringResource(if (d.doc.favourite) R.string.fav_remove else R.string.fav_add),
                                tint = if (d.doc.favourite) MaterialTheme.colorScheme.tertiary else LocalContentColor.current
                            )
                        }
                    }
                    TextButton(onClick = { onEdit(viewModel.docId) }) { Text(stringResource(R.string.action_edit)) }
                }
            )
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            LazyRow(
                Modifier.fillMaxWidth().height(200.dp).padding(vertical = 12.dp),
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally)
            ) {
                items(pages, key = { it.id }) { p ->
                    Surface(shape = RoundedCornerShape(6.dp), tonalElevation = 2.dp, shadowElevation = 2.dp) {
                        PageImage(p, maxSide = 600, modifier = Modifier.width(132.dp).fillMaxSize())
                    }
                }
            }

            Surface(
                Modifier.fillMaxSize(),
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow
            ) {
                Column(
                    Modifier.verticalScroll(rememberScrollState()).padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    OutlinedTextField(
                        value = name, onValueChange = { name = it }, label = { Text(stringResource(R.string.export_file_name)) },
                        singleLine = true, modifier = Modifier.fillMaxWidth()
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(R.string.export_format), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        val options = listOf(ExportFormat.PDF to stringResource(R.string.format_pdf), ExportFormat.PNG to stringResource(R.string.format_png))
                        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                            options.forEachIndexed { i, (f, label) ->
                                SegmentedButton(
                                    selected = format == f, onClick = { format = f },
                                    shape = SegmentedButtonDefaults.itemShape(i, options.size)
                                ) { Text(label) }
                            }
                        }
                        Text(
                            if (format == ExportFormat.PDF) pluralStringResource(R.plurals.export_pdf_hint, pages.size, pages.size)
                            else stringResource(R.string.export_png_hint),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        ExportAction(stringResource(R.string.action_share), Icons.Outlined.Share, enabled = !busy) {
                            withFiles { Exporter.share(context, it, format.mime, subject = name) }
                        }
                        ExportAction(stringResource(R.string.export_whatsapp), Icons.AutoMirrored.Outlined.Chat, enabled = !busy) {
                            withFiles { Exporter.share(context, it, format.mime, targetPackage = Exporter.WHATSAPP) }
                        }
                        ExportAction(stringResource(R.string.export_save_phone), Icons.Outlined.Download, enabled = !busy) {
                            withFiles { files ->
                                pending = files
                                when {
                                    format == ExportFormat.PDF -> savePdf.launch(files.first().name)
                                    files.size == 1 -> savePng.launch(files.first().name)
                                    else -> saveFolder.launch(null)
                                }
                            }
                        }
                        ExportAction(stringResource(R.string.action_print), Icons.Outlined.Print, enabled = !busy) {
                            // Printing always goes through a PDF, whatever format is picked
                            viewModel.prepare(name, ExportFormat.PDF) { files ->
                                files.firstOrNull()?.let { Exporter.print(context, it, name) }
                            }
                        }
                    }
                    Text(
                        stringResource(R.string.export_help),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun RowScope.ExportAction(label: String, icon: ImageVector, enabled: Boolean = true, onClick: () -> Unit) {
    // Each action takes an equal share of the row, so long or enlarged labels wrap instead of being cut off
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f).padding(horizontal = 4.dp)) {
        FilledTonalIconButton(onClick = onClick, enabled = enabled, modifier = Modifier.size(56.dp),
            shape = RoundedCornerShape(18.dp)) {
            Icon(icon, contentDescription = null)
        }
        Spacer(Modifier.height(8.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center)
    }
}
