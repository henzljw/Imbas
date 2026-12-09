package com.example.qrscanner.ui.permission

import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.pluralStringResource
import com.example.qrscanner.R
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Shown while the camera permission isn't granted.
 * [permanentlyDenied] = the system won't show the prompt again, so point to app settings.
 */
@Composable
fun PermissionScreen(
    permanentlyDenied: Boolean,
    onAllow: () -> Unit,
    onOpenSettings: () -> Unit,
    onPickPhoto: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .padding(horizontal = 28.dp, vertical = 24.dp)
    ) {
        Column(
            Modifier.weight(1f).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                Modifier.size(112.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Outlined.PhotoCamera, contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(52.dp)
                )
            }
            Spacer(Modifier.height(28.dp))
            Text(stringResource(R.string.perm_title), fontSize = 26.sp, textAlign = TextAlign.Center, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(12.dp))
            Text(
                stringResource(R.string.perm_body),
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 16.sp, lineHeight = 24.sp,
                modifier = Modifier.widthIn(max = 300.dp)
            )
        }
        Button(
            onClick = if (permanentlyDenied) onOpenSettings else onAllow,
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
        ) { Text(stringResource(if (permanentlyDenied) R.string.perm_open_settings else R.string.perm_allow), fontSize = 16.sp) }
        Spacer(Modifier.height(12.dp))
        OutlinedButton(onClick = onPickPhoto, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
            Text(stringResource(R.string.perm_photo_instead), fontSize = 16.sp, textAlign = TextAlign.Center)
        }
        if (!permanentlyDenied) {
            TextButton(onClick = onOpenSettings, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Text(stringResource(R.string.perm_turned_off_earlier), fontSize = 13.sp, textAlign = TextAlign.Center)
            }
        } else {
            Spacer(Modifier.height(12.dp))
            Text(
                stringResource(R.string.perm_denied_hint),
                fontSize = 13.sp, textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
