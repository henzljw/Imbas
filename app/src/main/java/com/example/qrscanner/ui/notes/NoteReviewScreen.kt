package com.example.qrscanner.ui.notes

import androidx.compose.ui.res.stringResource
import com.example.qrscanner.R
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.qrscanner.scan.rememberDocumentScanner
import com.example.qrscanner.ui.common.PathImage

/** Shown right after snapping: compare original vs cleaned, check the text, name and file the note. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun NoteReviewScreen(onDiscarded: () -> Unit, onSaved: (Long) -> Unit, viewModel: NoteViewModel = viewModel()) {
    val note by viewModel.note.collectAsState()
    val folders by viewModel.folders.collectAsState()
    val busy by viewModel.busy.collectAsState()
    var showClean by remember { mutableStateOf(true) }
    var title by remember { mutableStateOf("") }
    var folder by remember { mutableStateOf("") }
    var newFolder by remember { mutableStateOf<String?>(null) }
    var confirmDiscard by remember { mutableStateOf(false) }
    // Load (or reload after Retake) the fields from the stored note
    LaunchedEffect(note?.cleanImagePath) {
        note?.let { title = it.title; folder = it.folder }
    }
    val retake = rememberDocumentScanner(pageLimit = 1) { uris -> uris.firstOrNull()?.let(viewModel::retake) }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = { confirmDiscard = true }) { Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.note_discard)) }
                },
                title = { Text(stringResource(R.string.note_new), fontWeight = FontWeight.SemiBold) },
                actions = { TextButton(onClick = retake, enabled = !busy) { Text(stringResource(R.string.note_retake)) } }
            )
        }
    ) { padding ->
        val n = note
        if (n == null || busy) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Scaffold
        }
        Column(
            Modifier.fillMaxSize().padding(padding).imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                SegmentedButton(selected = !showClean, onClick = { showClean = false },
                    shape = SegmentedButtonDefaults.itemShape(0, 2)) { Text(stringResource(R.string.note_original)) }
                SegmentedButton(selected = showClean, onClick = { showClean = true },
                    shape = SegmentedButtonDefaults.itemShape(1, 2)) { Text(stringResource(R.string.note_cleaned)) }
            }
            PathImage(
                if (showClean) n.cleanImagePath else n.originalImagePath, maxSide = 1400,
                modifier = Modifier.fillMaxWidth().height(220.dp).clip(RoundedCornerShape(14.dp)),
                contentScale = ContentScale.Fit
            )
            OutlinedTextField(
                value = title, onValueChange = { title = it }, label = { Text(stringResource(R.string.note_title_hint)) },
                singleLine = true, modifier = Modifier.fillMaxWidth()
            )
            Text(stringResource(R.string.note_text_found), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            val unsure = n.uncertainWords.split("\n").filter { it.isNotBlank() }.toSet()
            OutlinedCard(Modifier.fillMaxWidth()) {
                if (n.body.isBlank()) {
                    Text(
                        stringResource(R.string.note_no_text),
                        modifier = Modifier.padding(14.dp)
                    )
                } else {
                    val plain = n.body.lines().joinToString("\n") { Markup.strip(it) }
                    Text(highlightUncertain(plain, unsure), modifier = Modifier.padding(14.dp))
                }
            }
            if (unsure.isNotEmpty()) {
                Text(
                    stringResource(R.string.note_unsure_hint),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(stringResource(R.string.note_folder), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                (folders + folder).distinct().forEach { f ->
                    FilterChip(selected = folder == f, onClick = { folder = f }, label = { Text(f) })
                }
                InputChip(
                    selected = false, onClick = { newFolder = "" },
                    label = { Text(stringResource(R.string.note_new_folder)) },
                    leadingIcon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                )
            }
            Button(
                onClick = { viewModel.save(n.copy(title = title.ifBlank { n.title }, folder = folder)) { onSaved(n.id) } },
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
            ) { Text(stringResource(R.string.note_save)) }
            Box(Modifier.navigationBarsPadding().height(8.dp))
        }
    }

    newFolder?.let { value ->
        AlertDialog(
            onDismissRequest = { newFolder = null },
            title = { Text(stringResource(R.string.note_new_folder)) },
            text = { OutlinedTextField(value, { newFolder = it }, singleLine = true, label = { Text(stringResource(R.string.note_folder_name)) }) },
            confirmButton = {
                TextButton(onClick = { if (value.isNotBlank()) folder = value.trim(); newFolder = null }) { Text(stringResource(R.string.action_add)) }
            },
            dismissButton = { TextButton(onClick = { newFolder = null }) { Text(stringResource(R.string.action_cancel)) } }
        )
    }
    if (confirmDiscard) {
        AlertDialog(
            onDismissRequest = { confirmDiscard = false },
            title = { Text(stringResource(R.string.note_discard_title)) },
            text = { Text(stringResource(R.string.note_discard_msg)) },
            confirmButton = {
                TextButton(onClick = { confirmDiscard = false; viewModel.delete(onDiscarded) }) {
                    Text(stringResource(R.string.note_discard_confirm), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { confirmDiscard = false }) { Text(stringResource(R.string.note_keep_it)) } }
        )
    }
}
