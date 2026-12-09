package com.example.qrscanner.ui.files

import com.example.qrscanner.ui.common.ScannerNoticeKind
import com.example.qrscanner.ui.common.rememberScannerNotice
import androidx.compose.foundation.background
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.ui.platform.LocalContext
import com.example.qrscanner.data.ViewMode
import com.example.qrscanner.ui.common.CollectionItem
import com.example.qrscanner.ui.common.CollectionSection
import com.example.qrscanner.ui.common.ItemAction
import com.example.qrscanner.ui.common.ViewModeMenu
import com.example.qrscanner.ui.common.cells
import com.example.qrscanner.ui.common.collectionSections
import com.example.qrscanner.ui.common.fullWidth
import com.example.qrscanner.ui.common.spacing
import androidx.compose.ui.res.stringResource
import com.example.qrscanner.R
import androidx.compose.foundation.layout.heightIn
import android.app.Application
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.qrscanner.QrScannerApp
import com.example.qrscanner.data.library.DocumentWithPages
import com.example.qrscanner.scan.rememberDocumentScanner
import com.example.qrscanner.ui.common.PageImage
import com.example.qrscanner.ui.common.PlayServicesNote
import com.example.qrscanner.ui.common.rememberPlayServicesAvailable
import com.example.qrscanner.ui.common.friendlyTime
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import androidx.compose.runtime.LaunchedEffect
import com.example.qrscanner.ui.common.SavingOffBanner
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class FilesViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as QrScannerApp
    private val repo = app.docRepository

    val saveDocs = app.settingsRepository.settings.map { it.saveDocs }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    val docs = repo.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val busy = MutableStateFlow(false)

    fun create(uris: List<Uri>, onCreated: (Long) -> Unit) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            busy.value = true
            val keep = app.settingsRepository.settings.first().saveDocs
            val id = repo.create(uris, keep)
            busy.value = false
            if (id != null) onCreated(id)
        }
    }

    /** Back on the list: anything scanned while saving was off goes now. */
    fun deleteTemporary() { viewModelScope.launch { repo.deleteTemporary() } }

    fun turnOnSaving() {
        viewModelScope.launch {
            app.settingsRepository.setSaveDocs(true)
            repo.keepTemporary()
        }
    }

    /** Layout chosen for the documents list (remembered between visits). */
    val viewMode = app.settingsRepository.settings.map { it.docsView }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ViewMode.GRID)

    fun setViewMode(mode: ViewMode) { viewModelScope.launch { app.settingsRepository.setDocsView(mode) } }
    fun setFavourite(id: Long, favourite: Boolean) { viewModelScope.launch { repo.setFavourite(id, favourite) } }

    fun rename(id: Long, name: String) { viewModelScope.launch { repo.rename(id, name) } }
    fun delete(id: Long) { viewModelScope.launch { repo.delete(id) } }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FilesScreen(
    onOpenDoc: (Long) -> Unit,
    /** True when opened from the widget's "Scan document": the scanner starts by itself. */
    autoScan: Boolean = false,
    onAutoScanHandled: () -> Unit = {},
    onEditNewDoc: (Long) -> Unit,
    onOpenSettings: () -> Unit,
    viewModel: FilesViewModel = viewModel(),
) {
    val docs by viewModel.docs.collectAsState()
    val busy by viewModel.busy.collectAsState()
    val saveDocs by viewModel.saveDocs.collectAsState()
    val viewMode by viewModel.viewMode.collectAsState()
    LaunchedEffect(Unit) { viewModel.deleteTemporary() }
    var renaming by remember { mutableStateOf<DocumentWithPages?>(null) }
    var deleting by remember { mutableStateOf<DocumentWithPages?>(null) }

    val playServices = rememberPlayServicesAvailable()
    val openScanner = rememberDocumentScanner(pageLimit = 30) { uris -> viewModel.create(uris, onEditNewDoc) }
    // First time only: explain that the camera opens in Google's scanner (no permission prompt from Imbas)
    val scan = rememberScannerNotice(ScannerNoticeKind.DOCUMENT, openScanner)
    // Without Play services the screen (with its note) is shown instead
    LaunchedEffect(autoScan) {
        if (autoScan) {
            if (playServices) scan()
            onAutoScanHandled()
        }
    }
    val pickPhotos = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(30)
    ) { uris -> viewModel.create(uris, onEditNewDoc) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.files_title), fontWeight = FontWeight.SemiBold) },
                actions = {
                    ViewModeMenu(viewMode, viewModel::setViewMode)
                    IconButton(onClick = onOpenSettings) { Icon(Icons.Outlined.Settings, contentDescription = stringResource(R.string.scan_settings)) }
                }
            )
        }
    ) { padding ->
        val res = LocalContext.current.resources
        val renameLabel = stringResource(R.string.action_rename)
        val deleteLabel = stringResource(R.string.action_delete)
        fun toItem(d: DocumentWithPages): CollectionItem {
            val pages = d.sortedPages
            return CollectionItem(
                key = d.doc.id,
                title = d.doc.name,
                subtitle = res.getString(
                    R.string.files_row_meta,
                    res.getQuantityString(R.plurals.files_pages, pages.size, pages.size),
                    friendlyTime(d.doc.updatedAt)
                ),
                favourite = d.doc.favourite,
                preview = { m ->
                    val first = pages.firstOrNull()
                    if (first != null) PageImage(first, maxSide = 512, modifier = m, contentScale = ContentScale.Crop)
                    else Box(m.background(MaterialTheme.colorScheme.surfaceContainerHigh))
                },
                smallIcon = Icons.Outlined.Description,
                onClick = { onOpenDoc(d.doc.id) },
                onToggleFavourite = { viewModel.setFavourite(d.doc.id, !d.doc.favourite) },
                menu = listOf(
                    ItemAction(renameLabel, Icons.Outlined.Edit) { renaming = d },
                    ItemAction(deleteLabel, Icons.Outlined.DeleteOutline, destructive = true) { deleting = d },
                ),
            )
        }

        LazyVerticalGrid(
            columns = viewMode.cells(),
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(viewMode.spacing()),
            verticalArrangement = Arrangement.spacedBy(viewMode.spacing()),
        ) {
            fullWidth("actions") {
                Column {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ActionTile(
                        stringResource(R.string.files_scan), Icons.Outlined.DocumentScanner, primary = true,
                        modifier = Modifier.weight(1f), onClick = scan,
                        enabled = playServices,
                        disabledNote = stringResource(R.string.files_not_available)
                    )
                    ActionTile(
                        stringResource(R.string.files_import), Icons.Outlined.PhotoLibrary, primary = false,
                        modifier = Modifier.weight(1f),
                        onClick = { pickPhotos.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
                    )
                }
                PlayServicesNote(
                    feature = stringResource(R.string.files_scan),
                    available = playServices,
                    availableHint = stringResource(R.string.files_gms_available_hint),
                    unavailableHint = stringResource(R.string.files_gms_unavailable_hint),
                    modifier = Modifier.padding(top = 12.dp)
                )
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 12.dp))
                }
            }
            if (!saveDocs) fullWidth("savingOff") {
                SavingOffBanner(
                    title = stringResource(R.string.files_saving_off_title),
                    message = stringResource(R.string.files_saving_off_msg),
                    onTurnOn = viewModel::turnOnSaving,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            val list = docs
            when {
                list == null -> Unit
                list.isEmpty() -> fullWidth("empty") {
                    Text(
                        stringResource(R.string.files_empty),
                        textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.fillMaxWidth().padding(32.dp)
                    )
                }
                // Favourites first, then every document (favourites are marked with a star there too)
                else -> collectionSections(
                    listOf(
                        CollectionSection("favourites", res.getString(R.string.fav_section), list.filter { it.doc.favourite }.map(::toItem)),
                        CollectionSection("all", res.getString(R.string.files_all), list.map(::toItem)),
                    ),
                    viewMode,
                )
            }
        }
    }

    renaming?.let { d ->
        var name by remember(d.doc.id) { mutableStateOf(d.doc.name) }
        AlertDialog(
            onDismissRequest = { renaming = null },
            title = { Text(stringResource(R.string.action_rename)) },
            text = { OutlinedTextField(name, { name = it }, singleLine = true, label = { Text(stringResource(R.string.export_file_name)) }) },
            confirmButton = { TextButton(onClick = { viewModel.rename(d.doc.id, name); renaming = null }) { Text(stringResource(R.string.action_save)) } },
            dismissButton = { TextButton(onClick = { renaming = null }) { Text(stringResource(R.string.action_cancel)) } }
        )
    }
    deleting?.let { d ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text(stringResource(R.string.files_delete_title, d.doc.name)) },
            text = { Text(stringResource(R.string.files_delete_msg)) },
            confirmButton = {
                TextButton(onClick = { viewModel.delete(d.doc.id); deleting = null }) {
                    Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text(stringResource(R.string.action_cancel)) } }
        )
    }
}

@Composable
private fun ActionTile(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    primary: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
    enabled: Boolean = true,
    disabledNote: String? = null,
) {
    val colors = if (primary) {
        CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    } else {
        CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            contentColor = MaterialTheme.colorScheme.onSurface
        )
    }
    Card(
        onClick = onClick, enabled = enabled, modifier = modifier.heightIn(min = 100.dp), colors = colors,
        shape = RoundedCornerShape(20.dp),
        border = if (primary) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.Center) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(26.dp))
            Spacer(Modifier.height(8.dp))
            Text(label, style = MaterialTheme.typography.titleSmall)
            if (!enabled && disabledNote != null) {
                Text(disabledNote, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

