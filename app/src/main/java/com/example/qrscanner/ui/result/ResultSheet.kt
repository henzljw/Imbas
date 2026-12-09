package com.example.qrscanner.ui.result

import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalView
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.res.stringResource
import com.example.qrscanner.R
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import android.net.Uri
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import kotlinx.coroutines.delay
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.automirrored.outlined.Notes
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.qrscanner.scan.ContentType
import com.example.qrscanner.scan.ScanContent
import com.example.qrscanner.util.Actions

/** Icon and colours for each kind of code — shared by the result sheet and history list. */
data class TypeStyle(val label: String, val icon: ImageVector, val container: Color, val content: Color)

/** Theme-aware, so it follows light, dark, AMOLED and Material You colours. */
@Composable
fun ContentType.style(): TypeStyle {
    val c = MaterialTheme.colorScheme
    return when (this) {
        ContentType.LINK -> TypeStyle(stringResource(R.string.type_link), Icons.Outlined.Link, c.primaryContainer, c.onPrimaryContainer)
        ContentType.WIFI -> TypeStyle(stringResource(R.string.type_wifi), Icons.Outlined.Wifi, c.secondaryContainer, c.onSecondaryContainer)
        ContentType.CONTACT -> TypeStyle(stringResource(R.string.type_contact), Icons.Outlined.Person, c.tertiaryContainer, c.onTertiaryContainer)
        ContentType.TEXT -> TypeStyle(stringResource(R.string.type_text), Icons.AutoMirrored.Outlined.Notes, c.surfaceContainerHighest, c.onSurfaceVariant)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResultSheet(
    content: ScanContent,
    savedToHistory: Boolean,
    onDismiss: () -> Unit,
    /** Whether the scan is a favourite; null hides the star (scan not kept in history). */
    favourite: Boolean? = null,
    onToggleFavourite: () -> Unit = {},
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Header(content, favourite, onToggleFavourite, onDismiss, Modifier.staggered(0))
            when (content) {
                // The link sheet animates each part in turn: address, warning, then the buttons
                is ScanContent.Link -> LinkBody(content)
                else -> Column(Modifier.staggered(1), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                    when (content) {
                        is ScanContent.Wifi -> WifiBody(content)
                        is ScanContent.Contact -> ContactBody(content)
                        is ScanContent.Text -> TextBody(content)
                        is ScanContent.Link -> Unit
                    }
                }
            }
            if (savedToHistory) {
                Text(
                    stringResource(R.string.result_saved), fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.CenterHorizontally).staggered(6)
                )
            }
        }
    }
}

/**
 * Fades and lifts a part of the sheet into place, a little after the one before it,
 * so the sheet's content arrives in reading order rather than all at once.
 */
@Composable
private fun Modifier.staggered(index: Int): Modifier {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(90L + index * 65L)
        progress.animateTo(1f, tween(320, easing = FastOutSlowInEasing))
    }
    return this.graphicsLayer {
        alpha = progress.value
        translationY = (1f - progress.value) * 20.dp.toPx()
    }
}

@Composable
private fun Header(
    content: ScanContent,
    favourite: Boolean?,
    onToggleFavourite: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val style = content.type.style()
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Icon(
            style.icon, contentDescription = null, tint = style.content,
            modifier = Modifier
                .size(44.dp)
                .background(style.container, RoundedCornerShape(12.dp))
                .padding(11.dp)
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(style.label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = style.content)
            Text(content.title, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, maxLines = 2)
        }
        if (favourite != null) {
            FavouriteButton(favourite, onToggleFavourite)
            Spacer(Modifier.width(4.dp))
        }
        FilledTonalIconButton(onClick = onDismiss) {
            Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.result_close))
        }
    }
}

/** Star that pops when tapped; TalkBack hears "Added to favourites" / "Removed from favourites". */
@Composable
private fun FavouriteButton(favourite: Boolean, onToggle: () -> Unit) {
    val haptics = LocalHapticFeedback.current
    val view = LocalView.current
    val added = stringResource(R.string.fav_added)
    val removed = stringResource(R.string.fav_removed)
    val scale = remember { Animatable(1f) }
    var tapped by remember { mutableStateOf(false) }
    LaunchedEffect(favourite) {
        if (!tapped) return@LaunchedEffect
        scale.animateTo(1.3f, tween(110))
        scale.animateTo(1f, spring(dampingRatio = 0.4f, stiffness = Spring.StiffnessMedium))
    }
    FilledTonalIconButton(onClick = {
        tapped = true
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        @Suppress("DEPRECATION")
        view.announceForAccessibility(if (favourite) removed else added)
        onToggle()
    }) {
        Icon(
            if (favourite) Icons.Filled.Star else Icons.Outlined.StarOutline,
            contentDescription = stringResource(if (favourite) R.string.fav_remove else R.string.fav_add),
            tint = if (favourite) MaterialTheme.colorScheme.tertiary else LocalContentColor.current,
            modifier = Modifier.graphicsLayer { scaleX = scale.value; scaleY = scale.value }
        )
    }
}

@Composable
private fun ValueBox(text: String, modifier: Modifier = Modifier) = ValueBox(AnnotatedString(text), modifier)

@Composable
private fun ValueBox(text: AnnotatedString, modifier: Modifier = Modifier, ltr: Boolean = false) {
    Text(
        text,
        fontSize = 15.sp, lineHeight = 22.sp,
        style = if (ltr) LocalTextStyle.current.copy(textDirection = TextDirection.Ltr) else LocalTextStyle.current,
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerHighest, RoundedCornerShape(14.dp))
            .padding(horizontal = 16.dp, vertical = 14.dp)
    )
}

@Composable
private fun PrimaryAction(label: String, icon: ImageVector, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Button(onClick = onClick, modifier = modifier.fillMaxWidth().heightIn(min = 52.dp)) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text(label, fontSize = 16.sp)
    }
}

@Composable
private fun SecondaryActions(vararg actions: Triple<String, ImageVector, () -> Unit>, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        actions.forEach { (label, icon, onClick) ->
            OutlinedButton(onClick = onClick, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(label, textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
private fun LinkBody(link: ScanContent.Link) {
    val context = LocalContext.current
    val c = MaterialTheme.colorScheme
    val uri = remember(link.url) { runCatching { Uri.parse(link.url) }.getOrNull() }
    val scheme = uri?.scheme?.lowercase()
    val host = uri?.host

    // Secure / not secure, so an unencrypted link stands out before it's opened
    when (scheme) {
        "https" -> SecurityLine(Icons.Outlined.Lock, stringResource(R.string.link_secure), c.onSurfaceVariant, Modifier.staggered(1))
        "http" -> SecurityLine(Icons.Outlined.LockOpen, stringResource(R.string.link_not_secure), c.error, Modifier.staggered(1))
    }
    // The website's name in bold, so look-alike addresses are easier to spot
    val emphasised = remember(link.url, c) {
        buildAnnotatedString {
            val start = host?.let { link.url.indexOf(it) } ?: -1
            if (host.isNullOrEmpty() || start < 0) {
                append(link.url)
            } else {
                withStyle(SpanStyle(color = c.onSurfaceVariant)) { append(link.url.substring(0, start)) }
                withStyle(SpanStyle(color = c.onSurface, fontWeight = FontWeight.Bold)) { append(host) }
                withStyle(SpanStyle(color = c.onSurfaceVariant)) { append(link.url.substring(start + host.length)) }
            }
        }
    }
    // Web addresses always read left-to-right, even in right-to-left languages
    ValueBox(emphasised, Modifier.staggered(2), ltr = true)

    // Opening, copying or sharing a link always goes through the safety prompt first
    var confirming by remember { mutableStateOf<LinkAction?>(null) }
    PrimaryAction(stringResource(R.string.link_open), Icons.AutoMirrored.Outlined.OpenInNew, Modifier.staggered(3)) {
        confirming = LinkAction.OPEN
    }
    SecondaryActions(
        Triple(stringResource(R.string.link_copy), Icons.Outlined.ContentCopy) { confirming = LinkAction.COPY },
        Triple(stringResource(R.string.action_share), Icons.Outlined.Share) { confirming = LinkAction.SHARE },
        modifier = Modifier.staggered(4),
    )

    confirming?.let { action ->
        LinkSafetyDialog(
            action = action,
            address = emphasised,
            onConfirm = {
                confirming = null
                when (action) {
                    LinkAction.OPEN -> Actions.openLink(context, link.url)
                    LinkAction.COPY -> Actions.copy(context, "Link", link.url)
                    LinkAction.SHARE -> Actions.share(context, link.url)
                }
            },
            onDismiss = { confirming = null },
        )
    }
}

private enum class LinkAction { OPEN, COPY, SHARE }

/** The safety reminder, shown in its own window before a link is opened, copied or shared. */
@Composable
private fun LinkSafetyDialog(
    action: LinkAction,
    address: AnnotatedString,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary) },
        title = {
            Text(
                when (action) {
                    LinkAction.OPEN -> stringResource(R.string.link_dialog_open_title)
                    LinkAction.COPY -> stringResource(R.string.link_dialog_copy_title)
                    LinkAction.SHARE -> stringResource(R.string.link_dialog_share_title)
                }
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(
                    stringResource(R.string.link_warning),
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    address,
                    style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Ltr),
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest, RoundedCornerShape(12.dp))
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(
                    when (action) {
                        LinkAction.OPEN -> stringResource(R.string.link_open)
                        LinkAction.COPY -> stringResource(R.string.link_copy)
                        LinkAction.SHARE -> stringResource(R.string.action_share)
                    }
                )
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@Composable
private fun SecurityLine(icon: ImageVector, text: String, color: Color, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(text, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = color)
    }
}

@Composable
private fun WifiBody(wifi: ScanContent.Wifi) {
    val context = LocalContext.current
    val password = wifi.password
    var showPassword by remember { mutableStateOf(false) }
    Column(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerHighest, RoundedCornerShape(14.dp))
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp)) {
            Text(stringResource(R.string.wifi_security), color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
            Text(wifi.security ?: stringResource(R.string.wifi_open_network), fontWeight = FontWeight.Medium)
        }
        if (password != null) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(stringResource(R.string.wifi_password), color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                Text(
                    if (showPassword) password else "•".repeat(10),
                    fontWeight = FontWeight.Medium
                )
                IconButton(onClick = { showPassword = !showPassword }) {
                    Icon(
                        if (showPassword) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                        contentDescription = stringResource(if (showPassword) R.string.wifi_hide_password else R.string.wifi_show_password)
                    )
                }
            }
        }
    }
    PrimaryAction(stringResource(R.string.wifi_connect), Icons.Outlined.Wifi) { Actions.connectWifi(context, wifi) }
    if (password != null) {
        SecondaryActions(
            Triple(stringResource(R.string.wifi_copy_password), Icons.Outlined.ContentCopy) { Actions.copy(context, "Wi-Fi password", password) },
            Triple(stringResource(R.string.action_share), Icons.Outlined.Share) { Actions.share(context, wifi.raw) },
        )
    } else {
        SecondaryActions(Triple(stringResource(R.string.action_share), Icons.Outlined.Share) { Actions.share(context, wifi.raw) })
    }
}

@Composable
private fun ContactBody(contact: ScanContent.Contact) {
    val context = LocalContext.current
    val lines = buildList {
        contact.organization?.let { add(it) }
        addAll(contact.phones)
        addAll(contact.emails)
    }
    if (lines.isNotEmpty()) ValueBox(lines.joinToString("\n"))
    PrimaryAction(stringResource(R.string.contact_add), Icons.Outlined.PersonAdd) { Actions.addContact(context, contact) }
    SecondaryActions(
        Triple(stringResource(R.string.action_copy), Icons.Outlined.ContentCopy) { Actions.copy(context, "Contact", contact.raw) },
        Triple(stringResource(R.string.action_share), Icons.Outlined.Share) { Actions.share(context, contact.raw) },
    )
}

@Composable
private fun TextBody(text: ScanContent.Text) {
    val context = LocalContext.current
    ValueBox(text.raw)
    PrimaryAction(stringResource(R.string.text_copy), Icons.Outlined.ContentCopy) { Actions.copy(context, "Text", text.raw) }
    SecondaryActions(Triple(stringResource(R.string.action_share), Icons.Outlined.Share) { Actions.share(context, text.raw) })
}
