package com.example.qrscanner.ui.notes

import androidx.compose.ui.res.stringResource
import com.example.qrscanner.R
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.Title
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.qrscanner.ui.common.PathImage

/**
 * Edit a note's text. Formatting is line-based: the toolbar turns the current line into a
 * heading, bullet or tick box (tap again to undo). "Compare" shows the original handwriting.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteEditScreen(onDone: () -> Unit, viewModel: NoteViewModel = viewModel()) {
    val note by viewModel.note.collectAsState()
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf(TextFieldValue("")) }
    var loaded by remember { mutableStateOf(false) }
    val undo = remember { mutableStateListOf<TextFieldValue>() }
    val redo = remember { mutableStateListOf<TextFieldValue>() }
    var comparing by remember { mutableStateOf(false) }

    LaunchedEffect(note) {
        val n = note
        if (n != null && !loaded) {
            title = n.title
            body = TextFieldValue(n.body, TextRange(n.body.length))
            loaded = true
        }
    }

    fun change(next: TextFieldValue) {
        if (next.text != body.text) {
            undo.add(body); if (undo.size > 100) undo.removeAt(0)
            redo.clear()
        }
        body = next
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onDone) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.note_back_without_saving)) }
                },
                title = { Text(stringResource(R.string.note_edit_title), fontWeight = FontWeight.SemiBold) },
                actions = {
                    Button(
                        onClick = {
                            note?.let { n -> viewModel.save(n.copy(title = title.ifBlank { n.title }, body = body.text), onDone) }
                        },
                        enabled = loaded,
                        modifier = Modifier.padding(end = 8.dp)
                    ) { Text(stringResource(R.string.action_save)) }
                }
            )
        }
    ) { padding ->
        val n = note
        if (n == null || !loaded) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Scaffold
        }
        Column(Modifier.fillMaxSize().padding(padding).imePadding()) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                OutlinedCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
                    Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        PathImage(
                            n.originalImagePath, maxSide = 300,
                            modifier = Modifier.size(width = 64.dp, height = 44.dp).clip(RoundedCornerShape(8.dp)),
                            contentScale = ContentScale.Crop
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(stringResource(R.string.note_original_handwriting), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        TextButton(onClick = { comparing = true }) { Text(stringResource(R.string.note_compare)) }
                    }
                }
                val plain = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
                )
                TextField(
                    value = title, onValueChange = { title = it },
                    placeholder = { Text(stringResource(R.string.note_title_hint)) }, singleLine = true,
                    textStyle = MaterialTheme.typography.headlineSmall, colors = plain,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp)
                )
                TextField(
                    value = body, onValueChange = ::change,
                    placeholder = { Text(stringResource(R.string.note_body_hint)) },
                    textStyle = MaterialTheme.typography.bodyLarge, colors = plain,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp)
                )
                Text(
                    stringResource(R.string.note_markup_help),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)
                )
            }
            HorizontalDivider()
            Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    FormatButton(Icons.Outlined.Title, stringResource(R.string.note_heading)) { change(toggleLinePrefix(body, Markup.HEADING)) }
                    FormatButton(Icons.AutoMirrored.Outlined.FormatListBulleted, stringResource(R.string.note_bullets)) { change(toggleLinePrefix(body, Markup.BULLET)) }
                    FormatButton(Icons.Outlined.CheckBox, stringResource(R.string.note_tick_box)) { change(toggleLinePrefix(body, Markup.TODO)) }
                    FormatButton(Icons.AutoMirrored.Outlined.Undo, stringResource(R.string.note_undo), enabled = undo.isNotEmpty()) {
                        redo.add(body); body = undo.removeAt(undo.lastIndex)
                    }
                    FormatButton(Icons.AutoMirrored.Outlined.Redo, stringResource(R.string.note_redo), enabled = redo.isNotEmpty()) {
                        undo.add(body); body = redo.removeAt(redo.lastIndex)
                    }
                }
            }
        }
    }

    if (comparing) {
        val n = note
        AlertDialog(
            onDismissRequest = { comparing = false },
            confirmButton = { TextButton(onClick = { comparing = false }) { Text(stringResource(R.string.action_close)) } },
            title = { Text(stringResource(R.string.note_original_handwriting)) },
            text = {
                if (n != null) PathImage(
                    n.originalImagePath, maxSide = 1600,
                    modifier = Modifier.fillMaxWidth().height(420.dp), contentScale = ContentScale.Fit
                )
            }
        )
    }
}

@Composable
private fun FormatButton(icon: ImageVector, label: String, enabled: Boolean = true, onClick: () -> Unit) {
    IconButton(onClick = onClick, enabled = enabled) { Icon(icon, contentDescription = label) }
}

/** Adds [prefix] to the line under the cursor, swaps it for another prefix, or removes it. */
private fun toggleLinePrefix(v: TextFieldValue, prefix: String): TextFieldValue {
    val text = v.text
    val cursor = v.selection.start.coerceIn(0, text.length)
    val lineStart = text.lastIndexOf('\n', cursor - 1) + 1
    val lineEnd = text.indexOf('\n', lineStart).let { if (it < 0) text.length else it }
    val line = text.substring(lineStart, lineEnd)
    val existing = Markup.PREFIXES.firstOrNull { line.startsWith(it) }
    val sameKind = existing == prefix || (prefix == Markup.TODO && existing == Markup.DONE)
    val content = existing?.let { line.removePrefix(it) } ?: line
    val newLine = if (sameKind) content else prefix + content
    val newText = text.substring(0, lineStart) + newLine + text.substring(lineEnd)
    val newCursor = (cursor + newLine.length - line.length).coerceIn(lineStart, lineStart + newLine.length)
    return TextFieldValue(newText, TextRange(newCursor))
}
