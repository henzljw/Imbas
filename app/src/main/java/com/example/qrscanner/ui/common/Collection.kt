package com.example.qrscanner.ui.common

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material.icons.outlined.ViewHeadline
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material.icons.outlined.ViewModule
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.qrscanner.R
import com.example.qrscanner.data.ViewMode
import kotlinx.coroutines.launch

/*
 * One shared way to show scans, documents and notes in six layouts:
 *  - List     rows with a preview, title and details
 *  - Compact  dense one-line rows
 *  - Large    full-width cards with a big preview
 *  - Grid     two-column cards
 *  - Small    three-column tiles
 *  - Icon     four-column icons with a name underneath
 * The same items, favourites, menus and selection work in every layout.
 */

/** An action in an item's ⋮ menu (also offered to TalkBack as an accessibility action). */
data class ItemAction(
    val label: String,
    val icon: ImageVector,
    val destructive: Boolean = false,
    val onClick: () -> Unit,
)

/** Everything a layout needs to draw one scan, document or note. */
data class CollectionItem(
    val key: Long,
    val title: String,
    val subtitle: String,
    /** Extra text (e.g. a note's first lines), shown in Large and Grid. */
    val detail: String? = null,
    val favourite: Boolean,
    /** Fills the given modifier: a thumbnail or a coloured type icon. */
    val preview: @Composable (Modifier) -> Unit,
    /** Small icon for Compact rows. */
    val smallIcon: ImageVector,
    val smallIconTint: Color? = null,
    val onClick: () -> Unit,
    /** Long-press; when null, long-press opens the item's menu instead. */
    val onLongClick: (() -> Unit)? = null,
    val onToggleFavourite: () -> Unit,
    val menu: List<ItemAction> = emptyList(),
)

data class CollectionSection(val key: String, val title: String, val items: List<CollectionItem>)

/** Column layout for each view; adaptive, so tablets simply get more columns. */
fun ViewMode.cells(): GridCells = when (this) {
    ViewMode.LIST, ViewMode.COMPACT -> GridCells.Adaptive(340.dp)
    ViewMode.LARGE -> GridCells.Adaptive(300.dp)
    ViewMode.GRID -> GridCells.Adaptive(160.dp)
    ViewMode.SMALL -> GridCells.Adaptive(104.dp)
    ViewMode.ICON -> GridCells.Adaptive(80.dp)
}

fun ViewMode.spacing() = when (this) {
    ViewMode.COMPACT -> 4.dp
    ViewMode.LIST -> 8.dp
    else -> 12.dp
}

private val ViewMode.labelRes
    get() = when (this) {
        ViewMode.GRID -> R.string.view_grid
        ViewMode.LARGE -> R.string.view_large
        ViewMode.LIST -> R.string.view_list
        ViewMode.SMALL -> R.string.view_small
        ViewMode.ICON -> R.string.view_icon
        ViewMode.COMPACT -> R.string.view_compact
    }

private val ViewMode.icon: ImageVector
    get() = when (this) {
        ViewMode.GRID -> Icons.Outlined.GridView
        ViewMode.LARGE -> Icons.Outlined.ViewAgenda
        ViewMode.LIST -> Icons.AutoMirrored.Outlined.ViewList
        ViewMode.SMALL -> Icons.Outlined.ViewModule
        ViewMode.ICON -> Icons.Outlined.Apps
        ViewMode.COMPACT -> Icons.Outlined.ViewHeadline
    }

/** Top-bar button that shows the current layout and lets the user pick another. */
@Composable
fun ViewModeMenu(current: ViewMode, onChange: (ViewMode) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) {
            Icon(
                current.icon,
                contentDescription = stringResource(R.string.view_menu) + ", " +
                    stringResource(R.string.view_current, stringResource(current.labelRes))
            )
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            listOf(ViewMode.GRID, ViewMode.LARGE, ViewMode.LIST, ViewMode.SMALL, ViewMode.ICON, ViewMode.COMPACT)
                .forEach { mode ->
                    val selected = mode == current
                    DropdownMenuItem(
                        text = { Text(stringResource(mode.labelRes)) },
                        leadingIcon = { Icon(mode.icon, contentDescription = null) },
                        trailingIcon = { if (selected) Icon(Icons.Outlined.Check, contentDescription = null) },
                        onClick = { open = false; onChange(mode) },
                        modifier = Modifier.semantics { this.selected = selected }
                    )
                }
        }
    }
}

/**
 * Adds sections (e.g. Favourites, All documents) to a LazyVerticalGrid that uses [ViewMode.cells].
 * [selected] holds item keys ticked in selection mode.
 */
fun LazyGridScope.collectionSections(
    sections: List<CollectionSection>,
    mode: ViewMode,
    selecting: Boolean = false,
    selected: Set<Long> = emptySet(),
) {
    sections.filter { it.items.isNotEmpty() }.forEach { section ->
        item(key = "header_${section.key}", span = { GridItemSpan(maxLineSpan) }, contentType = "header") {
            Text(
                section.title,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp, top = 8.dp, bottom = 2.dp).semantics { heading() }
            )
        }
        items(section.items, key = { "${section.key}_${it.key}" }, contentType = { mode }) { item ->
            CollectionItemView(item, mode, selecting, item.key in selected)
        }
    }
}

/** Puts something (search box, buttons, banners) across the full width of the grid. */
fun LazyGridScope.fullWidth(key: String, content: @Composable () -> Unit) {
    item(key = key, span = { GridItemSpan(maxLineSpan) }) { content() }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CollectionItemView(item: CollectionItem, mode: ViewMode, selecting: Boolean, checked: Boolean) {
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val pop = remember { Animatable(1f) }
    var menuOpen by remember { mutableStateOf(false) }
    val favLabel = stringResource(if (item.favourite) R.string.fav_remove else R.string.fav_add)
    val selectedLabel = stringResource(R.string.state_selected)
    val notSelectedLabel = stringResource(R.string.state_not_selected)
    val background by animateColorAsState(
        if (checked) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
        tween(200), label = "itemBackground"
    )
    val shape = RoundedCornerShape(if (mode == ViewMode.COMPACT) 10.dp else 16.dp)

    val container = Modifier
        .graphicsLayer { scaleX = pop.value; scaleY = pop.value }
        .clip(shape)
        .background(background)
        .combinedClickable(
            role = if (selecting) Role.Checkbox else Role.Button,
            onClick = item.onClick,
            onLongClick = {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                scope.launch {
                    pop.animateTo(0.95f, tween(90))
                    pop.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMedium))
                }
                val long = item.onLongClick
                if (long != null) long() else if (item.menu.isNotEmpty()) menuOpen = true
            },
        )
        .semantics {
            if (selecting) stateDescription = if (checked) selectedLabel else notSelectedLabel
            // Favourite and menu actions reachable from TalkBack's actions menu in every layout
            customActions = listOf(CustomAccessibilityAction(favLabel) { item.onToggleFavourite(); true }) +
                item.menu.map { a -> CustomAccessibilityAction(a.label) { a.onClick(); true } }
        }

    val menu: @Composable () -> Unit = {
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            DropdownMenuItem(
                text = { Text(favLabel) },
                leadingIcon = { Icon(if (item.favourite) Icons.Filled.Star else Icons.Outlined.StarOutline, null) },
                onClick = { menuOpen = false; item.onToggleFavourite() }
            )
            item.menu.forEach { a ->
                DropdownMenuItem(
                    text = {
                        Text(a.label, color = if (a.destructive) MaterialTheme.colorScheme.error else Color.Unspecified)
                    },
                    leadingIcon = {
                        Icon(a.icon, null, tint = if (a.destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
                    },
                    onClick = { menuOpen = false; a.onClick() }
                )
            }
        }
    }

    when (mode) {
        ViewMode.LIST -> Row(container.padding(start = 6.dp, end = 2.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            SelectBox(selecting, checked)
            item.preview(Modifier.padding(start = 6.dp).size(48.dp).clip(RoundedCornerShape(12.dp)))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(item.title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(item.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            TrailingButtons(item, selecting, favLabel, onMenu = { menuOpen = true }, menu = menu)
        }

        ViewMode.COMPACT -> Row(container.heightIn(min = 48.dp).padding(start = 8.dp, end = 0.dp), verticalAlignment = Alignment.CenterVertically) {
            SelectBox(selecting, checked)
            Icon(
                item.smallIcon, contentDescription = null, modifier = Modifier.padding(start = 4.dp).size(20.dp),
                tint = item.smallIconTint ?: MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.width(12.dp))
            Text(
                item.title, style = MaterialTheme.typography.bodyMedium, maxLines = 1,
                overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f)
            )
            Text(
                item.subtitle, style = MaterialTheme.typography.labelSmall, maxLines = 1,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 8.dp)
            )
            if (!selecting) StarButton(item, favLabel, small = true) else Spacer(Modifier.width(12.dp))
            menu()
        }

        ViewMode.LARGE -> Column(container) {
            Box {
                item.preview(Modifier.fillMaxWidth().height(180.dp))
                SelectOverlay(selecting, checked)
            }
            Row(Modifier.padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(item.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(item.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    item.detail?.takeIf { it.isNotBlank() }?.let {
                        Text(
                            it, style = MaterialTheme.typography.bodyMedium, maxLines = 3, overflow = TextOverflow.Ellipsis,
                            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
                TrailingButtons(item, selecting, favLabel, onMenu = { menuOpen = true }, menu = menu)
            }
        }

        ViewMode.GRID -> Column(container) {
            Box {
                item.preview(Modifier.fillMaxWidth().height(110.dp))
                SelectOverlay(selecting, checked)
                if (!selecting) StarOverlay(item, favLabel)
            }
            Row(Modifier.padding(start = 12.dp, end = 0.dp, top = 8.dp, bottom = 8.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(item.title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    item.detail?.takeIf { it.isNotBlank() }?.let {
                        Text(
                            it, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        item.subtitle, style = MaterialTheme.typography.labelSmall, maxLines = 1,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp)
                    )
                }
                if (!selecting && item.menu.isNotEmpty()) {
                    Box {
                        IconButton(onClick = { menuOpen = true }) {
                            Icon(Icons.Outlined.MoreVert, stringResource(R.string.item_more, item.title))
                        }
                        menu()
                    }
                } else menu()
            }
        }

        ViewMode.SMALL -> Column(container) {
            Box {
                item.preview(Modifier.fillMaxWidth().aspectRatio(1f))
                SelectOverlay(selecting, checked)
                if (!selecting) StarOverlay(item, favLabel)
                menu()
            }
            Text(
                item.title, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
            )
        }

        ViewMode.ICON -> Column(
            container.padding(vertical = 10.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box {
                item.preview(Modifier.size(56.dp).clip(RoundedCornerShape(14.dp)))
                SelectOverlay(selecting, checked, small = true)
                if (item.favourite) {
                    // Badge only; favourites are toggled from the long-press menu in this view
                    Icon(
                        Icons.Filled.Star, contentDescription = stringResource(R.string.fav_badge),
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.align(Alignment.TopEnd).size(18.dp)
                            .background(MaterialTheme.colorScheme.surface, CircleShape).padding(2.dp)
                    )
                }
                menu()
            }
            Spacer(Modifier.height(6.dp))
            Text(
                item.title, style = MaterialTheme.typography.labelSmall, maxLines = 2, overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

/** Tick box that slides in at the start of rows while selecting. */
@Composable
private fun SelectBox(selecting: Boolean, checked: Boolean) {
    Row {
        AnimatedVisibility(
            visible = selecting,
            enter = expandHorizontally(tween(220)) + fadeIn(tween(220)),
            exit = shrinkHorizontally(tween(180)) + fadeOut(tween(120)),
        ) {
            Checkbox(checked = checked, onCheckedChange = null, modifier = Modifier.padding(horizontal = 6.dp))
        }
    }
}

/** Tick box that pops in over the corner of tiles while selecting. */
@Composable
private fun BoxScope.SelectOverlay(selecting: Boolean, checked: Boolean, small: Boolean = false) {
    Box(Modifier.align(Alignment.TopStart).padding(if (small) 0.dp else 6.dp)) {
        AnimatedVisibility(
            visible = selecting,
            enter = scaleIn(spring(dampingRatio = 0.6f)) + fadeIn(),
            exit = scaleOut() + fadeOut(),
        ) {
            Box(
                Modifier.size(if (small) 22.dp else 28.dp)
                    .background(
                        if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                        CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (checked) Icon(
                    Icons.Outlined.Check, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(if (small) 14.dp else 18.dp)
                )
            }
        }
    }
}

@Composable
private fun StarButton(item: CollectionItem, label: String, small: Boolean = false) {
    IconButton(onClick = item.onToggleFavourite) {
        Icon(
            if (item.favourite) Icons.Filled.Star else Icons.Outlined.StarOutline,
            contentDescription = label,
            tint = if (item.favourite) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(if (small) 20.dp else 24.dp)
        )
    }
}

/** Star in a small round backing, over a tile's top corner. */
@Composable
private fun BoxScope.StarOverlay(item: CollectionItem, label: String) {
    IconButton(onClick = item.onToggleFavourite, modifier = Modifier.align(Alignment.TopEnd)) {
        Box(
            Modifier.size(30.dp).background(MaterialTheme.colorScheme.surface.copy(alpha = 0.85f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                if (item.favourite) Icons.Filled.Star else Icons.Outlined.StarOutline,
                contentDescription = label,
                tint = if (item.favourite) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

/** Star + ⋮ at the end of List and Large items (hidden while selecting). */
@Composable
private fun TrailingButtons(
    item: CollectionItem,
    selecting: Boolean,
    favLabel: String,
    onMenu: () -> Unit,
    menu: @Composable () -> Unit,
) {
    if (selecting) {
        Spacer(Modifier.width(12.dp))
        menu()
        return
    }
    StarButton(item, favLabel)
    Box {
        if (item.menu.isNotEmpty()) {
            IconButton(onClick = onMenu) { Icon(Icons.Outlined.MoreVert, stringResource(R.string.item_more, item.title)) }
        }
        menu()
    }
}

/** Coloured rounded square with an icon: the preview for items without a picture. */
@Composable
fun TypeIconPreview(icon: ImageVector, container: Color, content: Color, modifier: Modifier) {
    Box(modifier.background(container), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, tint = content, modifier = Modifier.fillMaxWidth(0.42f).aspectRatio(1f))
    }
}
