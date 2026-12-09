package com.example.qrscanner.ui.common

import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.pluralStringResource
import com.example.qrscanner.R
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.HistoryToggleOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/** Shown on a list when its "Save …" setting is off, with a shortcut to switch it back on. */
@Composable
fun SavingOffBanner(title: String, message: String, onTurnOn: () -> Unit, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    Row(
        modifier
            .fillMaxWidth()
            .background(c.surfaceContainerHighest, RoundedCornerShape(14.dp))
            .padding(start = 14.dp, end = 4.dp, top = 12.dp, bottom = 12.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            Icons.Outlined.HistoryToggleOff, contentDescription = null,
            tint = c.onSurfaceVariant, modifier = Modifier.size(20.dp).padding(top = 1.dp)
        )
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = c.onSurface)
            Text(message, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
        }
        TextButton(onClick = onTurnOn) { Text(stringResource(R.string.action_turn_on)) }
    }
}
