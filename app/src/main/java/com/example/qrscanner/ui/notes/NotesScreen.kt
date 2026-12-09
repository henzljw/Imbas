package com.example.qrscanner.ui.notes

import com.example.qrscanner.ui.common.ScannerNoticeKind
import com.example.qrscanner.ui.common.rememberScannerNotice
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.automirrored.outlined.StickyNote2
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import android.app.Application
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.qrscanner.QrScannerApp
import com.example.qrscanner.data.library.NoteEntity
import com.example.qrscanner.scan.rememberDocumentScanner
import com.example.qrscanner.ui.common.PathImage
import com.example.qrscanner.ui.common.PlayServicesNote
import com.example.qrscanner.ui.common.rememberPlayServicesAvailable
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import com.example.qrscanner.ui.common.friendlyTime
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import androidx.compose.runtime.LaunchedEffect
import com.example.qrscanner.ui.common.SavingOffBanner
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class NotesViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as QrScannerApp
    private val repo = app.noteRepository

    val saveNotes = app.settingsRepository.settings.map { it.saveNotes }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    /** Back on the list: anything snapped while saving was off goes now. */
    fun deleteTemporary() { viewModelScope.launch { repo.deleteTemporary() } }

    fun turnOnSaving() {
        viewModelScope.launch {
            app.settingsRepository.setSaveNotes(true)
            repo.keepTemporary()
        }
    }

    val query = MutableStateFlow("")
    val folder = MutableStateFlow<String?>(null)
    val processing = MutableStateFlow(false)

    @OptIn(ExperimentalCoroutinesApi::class)
    val notes = combine(query, folder) { q, f -> q to f }
        .flatMapLatest { (q, f) -> repo.observe(q, f) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val folders = repo.folders.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Layout chosen for the notes list (remembered between visits). */
    val viewMode = app.settingsRepository.settings.map { it.notesView }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ViewMode.GRID)

    fun setViewMode(mode: ViewMode) { viewModelScope.launch { app.settingsRepository.setNotesView(mode) } }
    fun setFavourite(id: Long, favourite: Boolean) { viewModelScope.launch { repo.setFavourite(id, favourite) } }
    fun delete(id: Long) { viewModelScope.launch { repo.delete(id) } }

    fun snap(uri: Uri, onCreated: (Long) -> Unit, onFailed: () -> Unit) {
        viewModelScope.launch {
            processing.value = true
            val keep = app.settingsRepository.settings.first().saveNotes
            val id = repo.createFromPhoto(uri, keep)
            processing.value = false
            if (id != null) onCreated(id) else onFailed()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotesScreen(
    onOpenNote: (Long) -> Unit,
    /** True when opened from the widget's "Snap notes": the camera opens by itself. */
    autoSnap: Boolean = false,
    onAutoSnapHandled: () -> Unit = {},
    onReviewNew: (Long) -> Unit,
    onOpenSettings: () -> Unit,
    viewModel: NotesViewModel = viewModel(),
) {
    val context = LocalContext.current
    val notes by viewModel.notes.collectAsState()
    val folders by viewModel.folders.collectAsState()
    val folder by viewModel.folder.collectAsState()
    val query by viewModel.query.collectAsState()
    val processing by viewModel.processing.collectAsState()
    val saveNotes by viewModel.saveNotes.collectAsState()
    val viewMode by viewModel.viewMode.collectAsState()
    var deleting by remember { mutableStateOf<NoteEntity?>(null) }
    LaunchedEffect(Unit) { viewModel.deleteTemporary() }

    val playServices = rememberPlayServicesAvailable()
    val openCamera = rememberDocumentScanner(pageLimit = 1) { uris ->
        uris.firstOrNull()?.let { uri ->
            viewModel.snap(uri, onCreated = onReviewNew, onFailed = {
                Toast.makeText(context, context.getString(R.string.notes_read_failed), Toast.LENGTH_SHORT).show()
            })
        }
    }
    // First time only: explain that the camera opens in Google's scanner (no permission prompt from Imbas)
    val snap = rememberScannerNotice(ScannerNoticeKind.NOTE, openCamera)
    LaunchedEffect(autoSnap) {
        if (autoSnap) {
            if (playServices) snap()
            onAutoSnapHandled()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.notes_title), fontWeight = FontWeight.SemiBold) },
                actions = {
                    ViewModeMenu(viewMode, viewModel::setViewMode)
                    IconButton(onClick = onOpenSettings) { Icon(Icons.Outlined.Settings, contentDescription = stringResource(R.string.scan_settings)) }
                }
            )
        },
        floatingActionButton = {
            val c = MaterialTheme.colorScheme
            ExtendedFloatingActionButton(
                // FABs have no "enabled" flag: without Play services it looks and reads as disabled
                onClick = { if (playServices) snap() },
                icon = { Icon(Icons.Outlined.CameraAlt, contentDescription = null) },
                text = { Text(stringResource(R.string.notes_snap)) },
                expanded = !processing,
                containerColor = if (playServices) c.primaryContainer else c.surfaceContainerHighest,
                contentColor = if (playServices) c.onPrimaryContainer else c.onSurfaceVariant.copy(alpha = 0.6f),
                modifier = if (playServices) Modifier else Modifier.semantics { disabled() }
            )
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            val res = context.resources
            val deleteLabel = stringResource(R.string.note_delete)
            fun toItem(n: NoteEntity) = CollectionItem(
                key = n.id,
                title = n.title,
                subtitle = res.getString(R.string.note_meta, friendlyTime(n.updatedAt), n.folder),
                detail = Markup.preview(n.body),
                favourite = n.favourite,
                preview = { m -> PathImage(n.cleanImagePath, maxSide = 512, modifier = m, contentScale = ContentScale.Crop) },
                smallIcon = Icons.AutoMirrored.Outlined.StickyNote2,
                onClick = { onOpenNote(n.id) },
                onToggleFavourite = { viewModel.setFavourite(n.id, !n.favourite) },
                menu = listOf(ItemAction(deleteLabel, Icons.Outlined.DeleteOutline, destructive = true) { deleting = n }),
            )

            // One scrolling grid: search, folders and notices scroll away with the notes
            LazyVerticalGrid(
                columns = viewMode.cells(),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
                horizontalArrangement = Arrangement.spacedBy(viewMode.spacing()),
                verticalArrangement = Arrangement.spacedBy(viewMode.spacing()),
            ) {
                fullWidth("search") {
                TextField(
                    value = query,
                    onValueChange = { viewModel.query.value = it },
                    placeholder = { Text(stringResource(R.string.notes_search)) },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) IconButton(onClick = { viewModel.query.value = "" }) {
                            Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.action_clear_search))
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(24.dp),
                    colors = TextFieldDefaults.colors(
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                }
                fullWidth("folders") {
                LazyRow(
                    contentPadding = PaddingValues(vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item { FilterChip(selected = folder == null, onClick = { viewModel.folder.value = null }, label = { Text(stringResource(R.string.filter_all)) }) }
                    items(folders) { f ->
                        FilterChip(selected = folder == f, onClick = { viewModel.folder.value = f }, label = { Text(f) })
                    }
                }
                }
                fullWidth("gms") {
                PlayServicesNote(
                    feature = stringResource(R.string.notes_snap),
                    available = playServices,
                    availableHint = stringResource(R.string.notes_gms_available_hint),
                    unavailableHint = stringResource(R.string.notes_gms_unavailable_hint),
                )
                }
                if (!saveNotes) fullWidth("savingOff") {
                    SavingOffBanner(
                        title = stringResource(R.string.notes_saving_off_title),
                        message = stringResource(R.string.notes_saving_off_msg),
                        onTurnOn = viewModel::turnOnSaving,
                    )
                }
                val list = notes
                when {
                    list == null -> Unit
                    list.isEmpty() -> fullWidth("empty") {
                        Text(
                            stringResource(if (query.isNotEmpty() || folder != null) R.string.notes_empty_search else R.string.notes_empty),
                            textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.fillMaxWidth().padding(32.dp)
                        )
                    }
                    // Favourites first, then every note (favourites are marked with a star there too)
                    else -> collectionSections(
                        listOf(
                            CollectionSection("favourites", res.getString(R.string.fav_section), list.filter { it.favourite }.map(::toItem)),
                            CollectionSection("all", res.getString(R.string.notes_all), list.map(::toItem)),
                        ),
                        viewMode,
                    )
                }
            }
            if (processing) {
                Surface(
                    Modifier.align(Alignment.Center), shape = RoundedCornerShape(20.dp),
                    tonalElevation = 6.dp, shadowElevation = 6.dp
                ) {
                    Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator()
                        Spacer(Modifier.height(12.dp))
                        Text(stringResource(R.string.notes_processing))
                    }
                }
            }
        }
    }
    deleting?.let { n ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text(stringResource(R.string.note_delete_title)) },
            text = { Text(stringResource(R.string.note_delete_msg)) },
            confirmButton = {
                TextButton(onClick = { viewModel.delete(n.id); deleting = null }) {
                    Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text(stringResource(R.string.action_cancel)) } }
        )
    }
}

