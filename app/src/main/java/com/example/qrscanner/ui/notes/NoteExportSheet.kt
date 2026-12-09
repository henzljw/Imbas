package com.example.qrscanner.ui.notes

import androidx.compose.ui.res.stringResource
import com.example.qrscanner.R
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.qrscanner.export.ExportFormat
import com.example.qrscanner.export.Exporter
import com.example.qrscanner.ui.files.ExportAction
import com.example.qrscanner.ui.notes.NoteViewModel.Content
import java.io.File

/**
 * Save the note to Google Keep, another notes app, a PDF or a PNG, or share / print it.
 * Keep and other notes apps can't be written to directly: we hand them the note and the
 * user taps save there.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteExportSheet(viewModel: NoteViewModel, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val note by viewModel.note.collectAsState()
    val busy by viewModel.busy.collectAsState()
    val n = note ?: return
    var content by remember { mutableStateOf(Content.TEXT) }
    var pending by remember { mutableStateOf<File?>(null) }
    val plain = remember(n.title, n.body) { Exporter.notePlainText(n.title, n.body) }

    val saved: (Boolean) -> Unit = { ok ->
        Toast.makeText(context, context.getString(if (ok) R.string.note_saved else R.string.export_failed_save), Toast.LENGTH_SHORT).show()
    }
    val savePdf = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        val f = pending
        if (uri != null && f != null) viewModel.copyOut(f, uri, saved)
    }
    val savePng = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { uri ->
        val f = pending
        if (uri != null && f != null) viewModel.copyOut(f, uri, saved)
    }

    /** Text goes as text; the handwriting goes as a PNG with the title as a caption. */
    fun sendToApp(targetPackage: String?) {
        if (content == Content.TEXT) {
            Exporter.share(context, emptyList(), "text/plain", text = plain, subject = n.title, targetPackage = targetPackage)
        } else {
            viewModel.buildFile(Content.IMAGE, ExportFormat.PNG) { file ->
                Exporter.share(context, listOf(file), ExportFormat.PNG.mime, text = n.title, subject = n.title, targetPackage = targetPackage)
            }
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 16.dp)) {
            Text(n.title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(horizontal = 24.dp))
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp)) {
                SegmentedButton(selected = content == Content.TEXT, onClick = { content = Content.TEXT },
                    shape = SegmentedButtonDefaults.itemShape(0, 2)) { Text(stringResource(R.string.note_typed_text)) }
                SegmentedButton(selected = content == Content.IMAGE, onClick = { content = Content.IMAGE },
                    shape = SegmentedButtonDefaults.itemShape(1, 2)) { Text(stringResource(R.string.note_handwriting)) }
            }
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth().padding(horizontal = 24.dp))

            Label(stringResource(R.string.note_save_to))
            SaveRow(stringResource(R.string.note_keep), stringResource(R.string.note_keep_hint), Icons.Outlined.Lightbulb) {
                sendToApp(Exporter.KEEP)
            }
            SaveRow(stringResource(R.string.note_notes_app), stringResource(R.string.note_notes_app_hint), Icons.Outlined.Description) {
                sendToApp(null)
            }
            SaveRow(
                stringResource(R.string.note_pdf_file), if (content == Content.TEXT) stringResource(R.string.note_pdf_text_hint) else stringResource(R.string.note_image_hint),
                Icons.Outlined.PictureAsPdf
            ) {
                viewModel.buildFile(content, ExportFormat.PDF) { pending = it; savePdf.launch(it.name) }
            }
            SaveRow(
                stringResource(R.string.note_png_file), if (content == Content.TEXT) stringResource(R.string.note_png_text_hint) else stringResource(R.string.note_image_hint),
                Icons.Outlined.Image
            ) {
                viewModel.buildFile(content, ExportFormat.PNG) { pending = it; savePng.launch(it.name) }
            }

            Label(stringResource(R.string.note_share_or_print))
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
                ExportAction(stringResource(R.string.note_share_pdf), Icons.Outlined.PictureAsPdf, enabled = !busy) {
                    viewModel.buildFile(content, ExportFormat.PDF) {
                        Exporter.share(context, listOf(it), ExportFormat.PDF.mime, subject = n.title)
                    }
                }
                ExportAction(stringResource(R.string.note_share_image), Icons.Outlined.Image, enabled = !busy) {
                    viewModel.buildFile(content, ExportFormat.PNG) {
                        Exporter.share(context, listOf(it), ExportFormat.PNG.mime, subject = n.title)
                    }
                }
                ExportAction(stringResource(R.string.note_share_text), Icons.Outlined.TextFields, enabled = !busy) {
                    Exporter.share(context, emptyList(), "text/plain", text = plain, subject = n.title)
                }
                ExportAction(stringResource(R.string.action_print), Icons.Outlined.Print, enabled = !busy) {
                    viewModel.buildFile(content, ExportFormat.PDF) { Exporter.print(context, it, n.title) }
                }
            }
        }
    }
}

@Composable
private fun Label(text: String) {
    Text(
        text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 24.dp, top = 16.dp, bottom = 4.dp)
    )
}

@Composable
private fun SaveRow(title: String, subtitle: String, icon: ImageVector, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(subtitle) },
        leadingContent = {
            Box(
                Modifier.size(44.dp).background(MaterialTheme.colorScheme.secondaryContainer, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) { Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer) }
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.clickable(onClick = onClick).padding(horizontal = 8.dp)
    )
}
