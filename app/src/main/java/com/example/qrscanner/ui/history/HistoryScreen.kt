package com.example.qrscanner.ui.history

import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import com.example.qrscanner.data.ViewMode
import com.example.qrscanner.ui.common.CollectionItem
import com.example.qrscanner.ui.common.CollectionSection
import com.example.qrscanner.ui.common.ItemAction
import com.example.qrscanner.ui.common.TypeIconPreview
import com.example.qrscanner.ui.common.ViewModeMenu
import com.example.qrscanner.ui.common.cells
import com.example.qrscanner.ui.common.collectionSections
import com.example.qrscanner.ui.common.spacing
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.pluralStringResource
import com.example.qrscanner.R
import android.text.format.DateUtils
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TriStateCheckbox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.qrscanner.data.ScanEntity
import com.example.qrscanner.scan.ContentType
import com.example.qrscanner.scan.QrParser
import com.example.qrscanner.ui.common.SavingOffBanner
import com.example.qrscanner.ui.result.ResultSheet
import com.example.qrscanner.ui.result.style
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * QR scan history. Tap a scan to reopen it. To delete several at once, tap "Select"
 * (or long-press a scan), tick the ones you want or use "Select all", then delete.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(onBack: () -> Unit, viewModel: HistoryViewModel = viewModel()) {
    val scans by viewModel.scans.collectAsState()
    val query by viewModel.query.collectAsState()
    val filter by viewModel.filter.collectAsState()
    val saveHistory by viewModel.saveHistory.collectAsState()
    val viewMode by viewModel.viewMode.collectAsState()
    var opened by remember { mutableStateOf<ScanEntity?>(null) }

    // Selection mode
    var selecting by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf(setOf<Long>()) }
    var confirmDelete by remember { mutableStateOf(false) }
    val visibleIds = scans.orEmpty().map { it.id }.toSet()
    // Search/filter changes: only keep ticks on scans that are still shown
    LaunchedEffect(visibleIds) { selected = selected intersect visibleIds }
    val exitSelection = { selecting = false; selected = emptySet() }
    BackHandler(enabled = selecting) { exitSelection() }

    val allState = when {
        selected.isEmpty() -> ToggleableState.Off
        selected.containsAll(visibleIds) -> ToggleableState.On
        else -> ToggleableState.Indeterminate
    }

    Scaffold(
        topBar = {
            AnimatedContent(
                targetState = selecting,
                transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(150)) },
                label = "historyTopBar"
            ) { inSelection ->
            if (inSelection) {
                TopAppBar(
                    navigationIcon = {
                        IconButton(onClick = exitSelection) {
                            Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.history_cancel_selection))
                        }
                    },
                    title = {
                        Text(
                            if (selected.isEmpty()) stringResource(R.string.history_select_scans)
                            else pluralStringResource(R.plurals.history_selected_count, selected.size, selected.size)
                        )
                    },
                    actions = {
                        // Star all selected (or un-star them if they're all favourites already)
                        val allFav = selected.isNotEmpty() &&
                            scans.orEmpty().filter { it.id in selected }.all { it.favourite }
                        IconButton(
                            onClick = { viewModel.setFavourite(selected, !allFav); exitSelection() },
                            enabled = selected.isNotEmpty()
                        ) {
                            Icon(
                                if (allFav) Icons.Filled.Star else Icons.Outlined.StarOutline,
                                contentDescription = stringResource(
                                    if (allFav) R.string.history_unfav_selected else R.string.history_fav_selected
                                )
                            )
                        }
                        IconButton(
                            onClick = { confirmDelete = true },
                            enabled = selected.isNotEmpty()
                        ) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = stringResource(R.string.history_delete_selected))
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        titleContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        navigationIconContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        actionIconContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                )
            } else {
                TopAppBar(
                    title = { Text(stringResource(R.string.history_title), fontWeight = FontWeight.SemiBold) },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.history_back))
                        }
                    },
                    actions = {
                        ViewModeMenu(viewMode, viewModel::setViewMode)
                        TextButton(onClick = { selecting = true }, enabled = !scans.isNullOrEmpty()) { Text(stringResource(R.string.history_select)) }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
                )
            }
            }
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            TextField(
                value = query,
                onValueChange = { viewModel.query.value = it },
                placeholder = { Text(stringResource(R.string.history_search)) },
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
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 8.dp)
            )
            FilterRow(selected = filter, onSelect = { viewModel.filter.value = it })
            if (!saveHistory) {
                SavingOffBanner(
                    title = stringResource(R.string.history_saving_off_title),
                    message = stringResource(R.string.history_saving_off_msg),
                    onTurnOn = viewModel::turnOnHistory,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp)
                )
            }

            // "Select all" row: applies to the scans currently shown (after search and filter)
            AnimatedVisibility(
                visible = selecting && visibleIds.isNotEmpty(),
                enter = expandVertically(tween(220)) + fadeIn(tween(220)),
                exit = shrinkVertically(tween(180)) + fadeOut(tween(150)),
            ) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 8.dp)
                        .background(MaterialTheme.colorScheme.surfaceContainerLow, RoundedCornerShape(14.dp))
                        .clickable(role = Role.Checkbox) {
                            selected = if (allState == ToggleableState.On) emptySet() else visibleIds
                        }
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TriStateCheckbox(state = allState, onClick = null, modifier = Modifier.padding(8.dp))
                    Text(
                        if (query.isNotEmpty() || filter != null)
                            pluralStringResource(R.plurals.history_select_all_shown, visibleIds.size, visibleIds.size)
                        else pluralStringResource(R.plurals.history_select_all, visibleIds.size, visibleIds.size),
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            }

            val list = scans
            when {
                list == null -> Unit // first load
                list.isEmpty() -> EmptyState(searching = query.isNotEmpty() || filter != null)
                else -> HistoryList(
                    scans = list,
                    mode = viewMode,
                    selecting = selecting,
                    selected = selected,
                    onOpen = { opened = it },
                    onToggle = { id -> selected = if (id in selected) selected - id else selected + id },
                    onStartSelecting = { id -> selecting = true; selected = setOf(id) },
                    onFavourite = { scan -> viewModel.setFavourite(setOf(scan.id), !scan.favourite) },
                    onDelete = { viewModel.delete(it.id) },
                )
            }
        }
    }

    opened?.let { scan ->
        ResultSheet(
            content = remember(scan.id) { QrParser.parse(scan.rawValue) },
            savedToHistory = false,
            // Live value from the list, so the star updates as soon as it's tapped
            favourite = scans.orEmpty().firstOrNull { it.id == scan.id }?.favourite ?: scan.favourite,
            onToggleFavourite = {
                val now = scans.orEmpty().firstOrNull { it.id == scan.id }?.favourite ?: scan.favourite
                viewModel.setFavourite(setOf(scan.id), !now)
            },
            onDismiss = { opened = null }
        )
    }

    if (confirmDelete) {
        val count = selected.size
        val everything = count == visibleIds.size && query.isEmpty() && filter == null
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = {
                Text(
                    when {
                        everything -> stringResource(R.string.history_delete_all_title)
                        else -> pluralStringResource(R.plurals.history_delete_count, count, count)
                    }
                )
            },
            text = { Text(stringResource(R.string.history_delete_msg)) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteMany(selected)
                    confirmDelete = false
                    exitSelection()
                }) { Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.action_cancel)) } }
        )
    }
}

@Composable
private fun FilterRow(selected: ContentType?, onSelect: (ContentType?) -> Unit) {
    val options = listOf(
        null to stringResource(R.string.filter_all),
        ContentType.LINK to stringResource(R.string.filter_links),
        ContentType.WIFI to stringResource(R.string.filter_wifi),
        ContentType.TEXT to stringResource(R.string.filter_text),
        ContentType.CONTACT to stringResource(R.string.filter_contacts),
    )
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(options) { (type, label) ->
            FilterChip(selected = selected == type, onClick = { onSelect(type) }, label = { Text(label) })
        }
    }
}

/**
 * Favourites first, then Today and Earlier, in the chosen layout (Grid, Large, List, Small,
 * Icon or Compact). Favourites also stay in their date section, marked with a star.
 */
@Composable
private fun HistoryList(
    scans: List<ScanEntity>,
    mode: ViewMode,
    selecting: Boolean,
    selected: Set<Long>,
    onOpen: (ScanEntity) -> Unit,
    onToggle: (Long) -> Unit,
    onStartSelecting: (Long) -> Unit,
    onFavourite: (ScanEntity) -> Unit,
    onDelete: (ScanEntity) -> Unit,
) {
    val today = LocalDate.now()
    val zone = ZoneId.systemDefault()
    val deleteLabel = stringResource(R.string.history_delete_scan)
    val typeLabels = mapOf(
        ContentType.LINK to stringResource(R.string.type_link),
        ContentType.WIFI to stringResource(R.string.type_wifi_short),
        ContentType.CONTACT to stringResource(R.string.type_contact),
        ContentType.TEXT to stringResource(R.string.type_text),
    )
    val styles = ContentType.entries.associateWith { it.style() }

    fun toItem(scan: ScanEntity): CollectionItem {
        val style = styles.getValue(scan.type)
        val time = DateUtils.getRelativeTimeSpanString(
            scan.scannedAt, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS, DateUtils.FORMAT_ABBREV_RELATIVE
        ).toString()
        return CollectionItem(
            key = scan.id,
            title = if (scan.type == ContentType.LINK) scan.rawValue else scan.title,
            subtitle = "${typeLabels.getValue(scan.type)} · $time",
            favourite = scan.favourite,
            preview = { m -> TypeIconPreview(style.icon, style.container, style.content, m) },
            smallIcon = style.icon,
            smallIconTint = style.content,
            onClick = { if (selecting) onToggle(scan.id) else onOpen(scan) },
            onLongClick = { if (selecting) onToggle(scan.id) else onStartSelecting(scan.id) },
            onToggleFavourite = { onFavourite(scan) },
            menu = listOf(ItemAction(deleteLabel, Icons.Outlined.DeleteOutline, destructive = true) { onDelete(scan) }),
        )
    }

    val (todayScans, earlier) = scans.partition {
        Instant.ofEpochMilli(it.scannedAt).atZone(zone).toLocalDate() == today
    }
    val sections = listOf(
        CollectionSection("favourites", stringResource(R.string.fav_section), scans.filter { it.favourite }.map(::toItem)),
        CollectionSection("today", stringResource(R.string.history_today), todayScans.map(::toItem)),
        CollectionSection("earlier", stringResource(R.string.history_earlier), earlier.map(::toItem)),
    )
    LazyVerticalGrid(
        columns = mode.cells(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(mode.spacing()),
        verticalArrangement = Arrangement.spacedBy(mode.spacing()),
    ) {
        collectionSections(sections, mode, selecting, selected)
    }
}

@Composable
private fun EmptyState(searching: Boolean) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 60.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            stringResource(if (searching) R.string.history_empty_search else R.string.history_empty),
            fontSize = 17.sp, fontWeight = FontWeight.SemiBold
        )
        Text(
            stringResource(if (searching) R.string.history_empty_search_hint else R.string.history_empty_hint),
            fontSize = 14.sp, textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
