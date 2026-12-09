package com.example.qrscanner.ui.common

import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.pluralStringResource
import com.example.qrscanner.R
import android.content.Context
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
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability

/** True when Google Play services is installed and usable (needed by the ML Kit document scanner). */
fun Context.hasPlayServices(): Boolean = runCatching {
    GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(this) == ConnectionResult.SUCCESS
}.getOrDefault(false)

@Composable
fun rememberPlayServicesAvailable(): Boolean {
    val context = LocalContext.current
    return remember { context.hasPlayServices() }
}

/**
 * Tells the user that [feature] runs on Google's ML Kit document scanner (part of Google Play services).
 * With Play services: a quiet info note. Without: a warning explaining why the feature is off.
 */
@Composable
fun PlayServicesNote(
    feature: String,
    available: Boolean,
    /** Extra sentence shown when Play services is present, e.g. what to use on other phones. */
    availableHint: String,
    /** Extra sentence shown when it's missing, e.g. what still works. */
    unavailableHint: String,
    modifier: Modifier = Modifier,
) {
    val c = MaterialTheme.colorScheme
    val container = if (available) c.surfaceContainerHigh else c.errorContainer
    val content = if (available) c.onSurface else c.onErrorContainer
    val iconTint = if (available) c.primary else c.onErrorContainer

    Row(
        modifier
            .fillMaxWidth()
            .background(container, RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .then(if (available) Modifier else Modifier.semantics { liveRegion = LiveRegionMode.Polite }),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            if (available) Icons.Outlined.Info else Icons.Outlined.WarningAmber,
            contentDescription = null, tint = iconTint,
            modifier = Modifier.size(20.dp).padding(top = 1.dp)
        )
        Spacer(Modifier.width(10.dp))
        Column {
            if (available) {
                // The feature's name is shown in bold wherever the translation puts it
                val sentence = stringResource(R.string.gms_uses_scanner, feature) + " " + availableHint
                Text(
                    buildAnnotatedString {
                        append(sentence)
                        val at = sentence.indexOf(feature)
                        if (at >= 0) addStyle(SpanStyle(fontWeight = FontWeight.SemiBold), at, at + feature.length)
                    },
                    style = MaterialTheme.typography.bodySmall, color = content
                )
            } else {
                Text(
                    stringResource(R.string.gms_not_found),
                    style = MaterialTheme.typography.titleSmall, color = content
                )
                Text(
                    stringResource(R.string.gms_cant_run, feature) + " " + unavailableHint,
                    style = MaterialTheme.typography.bodySmall, color = content
                )
            }
        }
    }
}
