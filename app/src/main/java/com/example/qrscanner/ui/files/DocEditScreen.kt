package com.example.qrscanner.ui.files

import androidx.compose.ui.res.stringResource
import com.example.qrscanner.R
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.outlined.East
import androidx.compose.material.icons.outlined.North
import androidx.compose.material.icons.outlined.OpenWith
import androidx.compose.material.icons.outlined.South
import androidx.compose.material.icons.outlined.West
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import kotlin.math.roundToInt
import android.app.Application
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.RotateLeft
import androidx.compose.material.icons.automirrored.outlined.RotateRight
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CropFree
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.SettingsBackupRestore
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.qrscanner.QrScannerApp
import com.example.qrscanner.data.library.PageEntity
import com.example.qrscanner.imaging.NPoint
import com.example.qrscanner.imaging.PageRenderer
import com.example.qrscanner.imaging.Quad
import com.example.qrscanner.scan.rememberDocumentScanner
import com.example.qrscanner.ui.common.PageImage
import com.example.qrscanner.ui.common.rememberPlayServicesAvailable
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.hypot
import kotlin.math.min

class DocEditViewModel(application: Application, handle: SavedStateHandle) : AndroidViewModel(application) {
    private val repo = (application as QrScannerApp).docRepository
    val docId: Long = checkNotNull(handle["docId"])

    val doc = repo.observe(docId).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Crop kept aside while "Full scope" is on, so the user can switch back. */
    private val beforeFull = mutableMapOf<Long, String>()

    fun hasSavedBorders(page: PageEntity) = beforeFull.containsKey(page.id)

    /** Newest crop per page, so quick repeated button presses never use a stale one. */
    private val latestQuad = mutableMapOf<Long, String>()
    private fun quadOf(page: PageEntity) = latestQuad[page.id] ?: page.quad

    /** Moves one corner (0 TL, 1 TR, 2 BR, 3 BL) by a fraction of the photo's width/height. */
    fun nudge(page: PageEntity, corner: Int, dx: Float, dy: Float) {
        val q = Quad.parse(quadOf(page)).toMutableList()
        q[corner] = NPoint((q[corner].x + dx).coerceIn(0f, 1f), (q[corner].y + dy).coerceIn(0f, 1f))
        setQuad(page, q)
    }

    fun rotate(page: PageEntity, clockwise: Boolean) {
        beforeFull.remove(page.id)
        save(
            page.copy(
                rotation = ((page.rotation + if (clockwise) 90 else -90) + 360) % 360,
                quad = Quad.format(Quad.rotate(Quad.parse(quadOf(page)), clockwise))
            )
        )
    }

    fun toggleFullScope(page: PageEntity) {
        val saved = beforeFull.remove(page.id)
        if (saved != null) {
            save(page.copy(quad = saved))
        } else if (!Quad.isFull(Quad.parse(quadOf(page)))) {
            beforeFull[page.id] = quadOf(page)
            save(page.copy(quad = PageEntity.FULL_QUAD))
        }
    }

    fun setQuad(page: PageEntity, quad: List<NPoint>) {
        beforeFull.remove(page.id)
        save(page.copy(quad = Quad.format(quad)))
    }

    fun deletePage(page: PageEntity, onDocEmpty: () -> Unit) {
        viewModelScope.launch {
            val last = (doc.value?.pages?.size ?: 0) <= 1
            if (last) { repo.delete(docId); onDocEmpty() } else repo.deletePage(page)
        }
    }

    fun addPages(uris: List<android.net.Uri>) { viewModelScope.launch { repo.addPages(docId, uris) } }

    private fun save(page: PageEntity) {
        latestQuad[page.id] = page.quad
        viewModelScope.launch { repo.updatePage(page) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocEditScreen(onClose: () -> Unit, onDone: (Long) -> Unit, viewModel: DocEditViewModel = viewModel()) {
    val doc by viewModel.doc.collectAsState()
    val pages = doc?.sortedPages.orEmpty()
    var selected by remember { mutableIntStateOf(0) }
    val index = selected.coerceIn(0, (pages.size - 1).coerceAtLeast(0))
    val page = pages.getOrNull(index)
    val playServices = rememberPlayServicesAvailable()
    val scanMore = rememberDocumentScanner(pageLimit = 30) { viewModel.addPages(it) }
    val pickMore = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(30)
    ) { viewModel.addPages(it) }
    // Without Google Play services, new pages come from the photo picker instead
    val addMore: () -> Unit = {
        if (playServices) scanMore()
        else pickMore.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }
    // Button-based border adjustment (works with TalkBack, switch access and keyboards)
    var adjusting by remember { mutableStateOf(false) }
    var corner by remember { mutableIntStateOf(0) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onClose) {
                        Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.edit_close))
                    }
                },
                title = {
                    Text(
                        if (pages.isEmpty()) stringResource(R.string.edit_title)
                        else stringResource(R.string.edit_page_of, index + 1, pages.size),
                        fontWeight = FontWeight.SemiBold
                    )
                },
                actions = {
                    Button(onClick = { onDone(viewModel.docId) }, enabled = pages.isNotEmpty(),
                        modifier = Modifier.padding(end = 8.dp)) { Text(stringResource(R.string.edit_done)) }
                }
            )
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Box(Modifier.weight(1f).fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                if (page == null) CircularProgressIndicator()
                else CropEditor(
                    page,
                    highlightCorner = if (adjusting) corner else -1,
                    onQuadChanged = { viewModel.setQuad(page, it) }
                )
            }
            Text(
                stringResource(R.string.edit_drag_hint),
                style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
            )

            if (page != null) {
                val fullOn = viewModel.hasSavedBorders(page)
                Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp)) {
                    Tool(stringResource(R.string.edit_turn_left), Icons.AutoMirrored.Outlined.RotateLeft, Modifier.weight(1f)) {
                        viewModel.rotate(page, false)
                    }
                    Tool(stringResource(R.string.edit_turn_right), Icons.AutoMirrored.Outlined.RotateRight, Modifier.weight(1f)) {
                        viewModel.rotate(page, true)
                    }
                    Tool(
                        stringResource(if (fullOn) R.string.edit_restore_borders else R.string.edit_full_scope),
                        if (fullOn) Icons.Outlined.SettingsBackupRestore else Icons.Outlined.CropFree,
                        Modifier.weight(1f)
                    ) { viewModel.toggleFullScope(page) }
                    Tool(
                        stringResource(if (adjusting) R.string.edit_adjust_close else R.string.edit_adjust),
                        Icons.Outlined.OpenWith, Modifier.weight(1f), selected = adjusting
                    ) { adjusting = !adjusting }
                    Tool(stringResource(R.string.edit_delete_page), Icons.Outlined.DeleteOutline, Modifier.weight(1f)) {
                        viewModel.deletePage(page, onDocEmpty = onClose)
                    }
                }
            }

            if (adjusting && page != null) {
                AdjustPanel(
                    page = page,
                    corner = corner,
                    onCornerChange = { corner = it },
                    onMove = { dx, dy -> viewModel.nudge(page, corner, dx, dy) },
                )
            } else {
                PageStrip(pages, index, onSelect = { selected = it }, onAdd = addMore)
            }
        }
    }
}

@Composable
private fun PageStrip(pages: List<PageEntity>, index: Int, onSelect: (Int) -> Unit, onAdd: () -> Unit) {
    LazyRow(
        Modifier.fillMaxWidth().padding(bottom = 16.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        itemsIndexed(pages, key = { _, p -> p.id }) { i, p ->
            val isSel = i == index
            val label = stringResource(if (isSel) R.string.edit_page_thumb_selected else R.string.edit_page_thumb, i + 1)
            Box(
                Modifier
                    .size(width = 52.dp, height = 68.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .border(
                        if (isSel) 3.dp else 1.dp,
                        if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                        RoundedCornerShape(8.dp)
                    )
                    .semantics { contentDescription = label }
            ) {
                TextButton(onClick = { onSelect(i) }, modifier = Modifier.fillMaxSize(),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) {
                    PageImage(p, maxSide = 200, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                }
            }
        }
        item {
            OutlinedButton(
                onClick = onAdd, modifier = Modifier.heightIn(min = 68.dp), shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Icon(Icons.Outlined.Add, contentDescription = null)
                Text(stringResource(R.string.edit_add_page), modifier = Modifier.padding(start = 6.dp))
            }
        }
    }
}

/**
 * Moving page borders without dragging: pick a corner, then use the arrow buttons.
 * Each press moves the corner 1% of the photo (½% with "Small steps"), and the new
 * position is read out by TalkBack.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdjustPanel(
    page: PageEntity,
    corner: Int,
    onCornerChange: (Int) -> Unit,
    onMove: (dx: Float, dy: Float) -> Unit,
) {
    var fine by remember { mutableStateOf(false) }
    val step = if (fine) 0.005f else 0.01f
    val names = listOf(
        stringResource(R.string.corner_top_left), stringResource(R.string.corner_top_right),
        stringResource(R.string.corner_bottom_right), stringResource(R.string.corner_bottom_left),
    )
    val name = names[corner]
    val point = Quad.parse(page.quad)[corner]
    val position = stringResource(
        R.string.adjust_position, name, (point.x * 100).roundToInt(), (point.y * 100).roundToInt()
    )

    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(stringResource(R.string.adjust_corner_label), style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            names.forEachIndexed { i, n ->
                FilterChip(selected = corner == i, onClick = { onCornerChange(i) }, label = { Text(n) })
            }
        }
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Directions are on the photo itself, so they never flip for right-to-left languages
            NudgeButton(Icons.Outlined.West, stringResource(R.string.adjust_left, name)) { onMove(-step, 0f) }
            NudgeButton(Icons.Outlined.North, stringResource(R.string.adjust_up, name)) { onMove(0f, -step) }
            NudgeButton(Icons.Outlined.South, stringResource(R.string.adjust_down, name)) { onMove(0f, step) }
            NudgeButton(Icons.Outlined.East, stringResource(R.string.adjust_right, name)) { onMove(step, 0f) }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                position,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                // Read out each time the corner moves
                modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite }
            )
            FilterChip(selected = fine, onClick = { fine = !fine }, label = { Text(stringResource(R.string.adjust_fine)) })
        }
    }
}

@Composable
private fun NudgeButton(icon: ImageVector, description: String, onClick: () -> Unit) {
    FilledTonalIconButton(onClick = onClick, modifier = Modifier.size(56.dp)) {
        Icon(icon, contentDescription = description)
    }
}

@Composable
private fun Tool(
    label: String,
    icon: ImageVector,
    modifier: Modifier,
    selected: Boolean = false,
    onClick: () -> Unit,
) {
    val colors = if (selected) {
        ButtonDefaults.textButtonColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
        )
    } else ButtonDefaults.textButtonColors()
    TextButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = 68.dp).semantics { if (selected) stateDescription = label },
        shape = RoundedCornerShape(16.dp),
        colors = colors,
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 2.dp, vertical = 8.dp)
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(icon, contentDescription = null)
            Text(label, style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center)
        }
    }
}

/**
 * Shows the turned (uncropped) photo with the crop outline on top.
 * 4 corner handles move one corner; 4 edge handles move a whole side.
 */
@Composable
private fun CropEditor(page: PageEntity, highlightCorner: Int, onQuadChanged: (List<NPoint>) -> Unit) {
    val image by produceState<ImageBitmap?>(null, page.imagePath, page.rotation) {
        value = withContext(Dispatchers.IO) {
            PageRenderer.decode(page.imagePath, 1600)?.let { PageRenderer.rotate(it, page.rotation) }?.asImageBitmap()
        }
    }
    var quad by remember(page.id) { mutableStateOf(Quad.parse(page.quad)) }
    // Follow outside changes (rotate, full scope) but not while the user is dragging
    var dragging by remember { mutableStateOf(false) }
    LaunchedEffect(page.quad) { if (!dragging) quad = Quad.parse(page.quad) }
    val commit by rememberUpdatedState(onQuadChanged)

    val img = image ?: run { CircularProgressIndicator(); return }
    val accent = MaterialTheme.colorScheme.primary
    val handleRadius = with(LocalDensity.current) { 11.dp.toPx() }
    val touchRadius = with(LocalDensity.current) { 40.dp.toPx() }

    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val aspect = img.width.toFloat() / img.height
        val boxW = constraints.maxWidth.toFloat()
        val boxH = constraints.maxHeight.toFloat()
        val dispW = min(boxW, boxH * aspect)
        val dispH = dispW / aspect
        val density = LocalDensity.current
        val wDp = with(density) { dispW.toDp() }
        val hDp = with(density) { dispH.toDp() }

        Box(Modifier.size(wDp, hDp)) {
            Image(
                img, contentDescription = stringResource(R.string.edit_photo_desc),
                modifier = Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds
            )
            Canvas(
                Modifier
                    .fillMaxSize()
                    .pointerInput(page.id) {
                        var active = -1
                        detectDragGestures(
                            onDragStart = { start ->
                                val handles = handlePoints(quad, size.width.toFloat(), size.height.toFloat())
                                active = handles.withIndex()
                                    .minByOrNull { hypot(it.value.x - start.x, it.value.y - start.y) }
                                    ?.takeIf { hypot(it.value.x - start.x, it.value.y - start.y) <= touchRadius }
                                    ?.index ?: -1
                                dragging = active >= 0
                            },
                            onDragEnd = { if (active >= 0) commit(quad); active = -1; dragging = false },
                            onDragCancel = { active = -1; dragging = false },
                            onDrag = { change, delta ->
                                if (active < 0) return@detectDragGestures
                                change.consume()
                                val dx = delta.x / size.width
                                val dy = delta.y / size.height
                                val moved = quad.toMutableList()
                                fun move(i: Int) {
                                    moved[i] = NPoint((moved[i].x + dx).coerceIn(0f, 1f), (moved[i].y + dy).coerceIn(0f, 1f))
                                }
                                if (active < 4) move(active) else { move(active - 4); move((active - 3) % 4) }
                                quad = moved
                            }
                        )
                    }
            ) {
                val pts = quad.map { Offset(it.x * size.width, it.y * size.height) }
                val outline = Path().apply {
                    moveTo(pts[0].x, pts[0].y); pts.drop(1).forEach { lineTo(it.x, it.y) }; close()
                }
                // Dim everything outside the crop
                val mask = Path().apply {
                    fillType = PathFillType.EvenOdd
                    addRect(androidx.compose.ui.geometry.Rect(0f, 0f, size.width, size.height))
                    addPath(outline)
                }
                drawPath(mask, Color.Black.copy(alpha = 0.5f))
                drawPath(outline, accent, style = Stroke(2.5.dp.toPx()))
                handlePoints(quad, size.width, size.height).forEachIndexed { i, p ->
                    if (i < 4) {
                        val r = if (i == highlightCorner) handleRadius * 1.45f else handleRadius
                        drawCircle(if (i == highlightCorner) accent else Color.White, r, p)
                        drawCircle(accent, r, p, style = Stroke(3.dp.toPx()))
                    } else {
                        drawCircle(Color.White, handleRadius * 0.7f, p)
                        drawCircle(accent, handleRadius * 0.7f, p, style = Stroke(2.dp.toPx()))
                    }
                }
            }
        }
    }
}

/** Corners 0–3, then the midpoints of each side (top, right, bottom, left) as 4–7. */
private fun handlePoints(q: List<NPoint>, w: Float, h: Float): List<Offset> {
    val c = q.map { Offset(it.x * w, it.y * h) }
    return c + (0 until 4).map { i -> (c[i] + c[(i + 1) % 4]) / 2f }
}
