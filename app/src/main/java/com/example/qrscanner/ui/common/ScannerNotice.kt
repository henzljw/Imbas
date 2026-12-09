package com.example.qrscanner.ui.common

import android.content.Context
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.example.qrscanner.R

/** Which feature the notice is for; each one is shown once. */
enum class ScannerNoticeKind(val key: String, val titleRes: Int) {
    DOCUMENT("notice_doc_scanner", R.string.notice_doc_title),
    NOTE("notice_note_scanner", R.string.notice_note_title),
}

/**
 * Scan document and Snap notes open Google's document scanner, which uses Google Play
 * services' own camera access, so Android never asks Imbas for the camera here.
 * The first time, explain that before the camera opens; after that, open it straight away.
 *
 * Returns the function to call instead of [launch].
 */
@Composable
fun rememberScannerNotice(kind: ScannerNoticeKind, launch: () -> Unit): () -> Unit {
    val context = LocalContext.current
    val currentLaunch by rememberUpdatedState(launch)
    var showing by remember { mutableStateOf(false) }

    if (showing) {
        AlertDialog(
            onDismissRequest = { showing = false },
            icon = { Icon(Icons.Outlined.PhotoCamera, contentDescription = null) },
            title = { Text(stringResource(kind.titleRes)) },
            text = { Text(stringResource(R.string.notice_scanner_msg)) },
            confirmButton = {
                TextButton(onClick = {
                    showing = false
                    markSeen(context, kind)
                    currentLaunch()
                }) { Text(stringResource(R.string.notice_continue)) }
            },
            dismissButton = {
                TextButton(onClick = { showing = false }) { Text(stringResource(R.string.action_cancel)) }
            }
        )
    }

    return remember(kind) {
        { if (seen(context, kind)) currentLaunch() else showing = true }
    }
}

private fun prefs(context: Context) = context.getSharedPreferences("notices", Context.MODE_PRIVATE)
private fun seen(context: Context, kind: ScannerNoticeKind) = prefs(context).getBoolean(kind.key, false)
private fun markSeen(context: Context, kind: ScannerNoticeKind) = prefs(context).edit().putBoolean(kind.key, true).apply()
