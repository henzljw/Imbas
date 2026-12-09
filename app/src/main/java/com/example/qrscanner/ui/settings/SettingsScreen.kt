package com.example.qrscanner.ui.settings

import android.appwidget.AppWidgetManager
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.OutlinedButton
import androidx.compose.material.icons.outlined.Widgets
import com.example.qrscanner.widget.SmallScanWidget
import com.example.qrscanner.widget.MediumScanWidget
import com.example.qrscanner.widget.LargeScanWidget
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.automirrored.outlined.StickyNote2
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.heightIn
import android.app.Application
import android.app.StatusBarManager
import android.content.ComponentName
import android.content.Context
import android.graphics.drawable.Icon as AndroidIcon
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.ui.draw.alpha
import com.example.qrscanner.data.ThemeMode
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.qrscanner.BuildConfig
import com.example.qrscanner.QrScannerApp
import com.example.qrscanner.R
import com.example.qrscanner.data.AppSettings
import com.example.qrscanner.tile.ScanTileService
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(application: Application) : AndroidViewModel(application) {
    private val repo = (application as QrScannerApp).settingsRepository

    val settings = repo.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettings())

    fun setVibrate(on: Boolean) { viewModelScope.launch { repo.setVibrate(on) } }
    fun setBeep(on: Boolean) { viewModelScope.launch { repo.setBeep(on) } }
    fun setAutoOpen(on: Boolean) { viewModelScope.launch { repo.setAutoOpenLinks(on) } }
    fun setSaveHistory(on: Boolean) { viewModelScope.launch { repo.setSaveHistory(on) } }
    fun setSaveDocs(on: Boolean) { viewModelScope.launch { repo.setSaveDocs(on) } }
    fun setSaveNotes(on: Boolean) { viewModelScope.launch { repo.setSaveNotes(on) } }
    fun setThemeMode(mode: ThemeMode) { viewModelScope.launch { repo.setThemeMode(mode) } }
    fun setAmoled(on: Boolean) { viewModelScope.launch { repo.setAmoled(on) } }
    fun setDynamicColor(on: Boolean) { viewModelScope.launch { repo.setDynamicColor(on) } }
}

/** Which settings page a row on the main Settings screen opens. */
enum class SettingsPage { WIDGETS, APPEARANCE, QR, DOCUMENTS, NOTES }

/**
 * Main Settings screen: Quick Settings stays here; every other section has its own page.
 */
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onOpenPage: (SettingsPage) -> Unit,
    onOpenAbout: () -> Unit,
    viewModel: SettingsViewModel = viewModel(),
) {
    val s by viewModel.settings.collectAsState()
    val on = stringResource(R.string.state_on)
    val off = stringResource(R.string.state_off)
    val themeName = stringResource(
        when (s.themeMode) {
            ThemeMode.SYSTEM -> R.string.theme_system
            ThemeMode.LIGHT -> R.string.theme_light
            ThemeMode.DARK -> R.string.theme_dark
        }
    )

    SettingsScaffold(stringResource(R.string.settings_title), onBack) {
        Card {
            NavRow(
                Icons.Outlined.Widgets, stringResource(R.string.settings_widgets),
                stringResource(R.string.settings_row_widgets_hint),
            ) { onOpenPage(SettingsPage.WIDGETS) }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            NavRow(
                Icons.Outlined.Palette, stringResource(R.string.settings_appearance),
                stringResource(R.string.settings_row_appearance_hint, themeName),
            ) { onOpenPage(SettingsPage.APPEARANCE) }
        }

        Spacer(Modifier.height(4.dp))
        Card {
            NavRow(
                Icons.Outlined.QrCode2, stringResource(R.string.settings_qr),
                stringResource(R.string.settings_row_qr_hint),
            ) { onOpenPage(SettingsPage.QR) }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            NavRow(
                Icons.Outlined.Description, stringResource(R.string.settings_documents),
                stringResource(R.string.settings_row_docs_hint, if (s.saveDocs) on else off),
            ) { onOpenPage(SettingsPage.DOCUMENTS) }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            NavRow(
                Icons.AutoMirrored.Outlined.StickyNote2, stringResource(R.string.settings_notes),
                stringResource(R.string.settings_row_notes_hint, if (s.saveNotes) on else off),
            ) { onOpenPage(SettingsPage.NOTES) }
        }

        Spacer(Modifier.height(4.dp))
        Card {
            NavRow(
                Icons.Outlined.Info, stringResource(R.string.settings_about_row),
                stringResource(R.string.settings_about_row_hint, BuildConfig.VERSION_NAME),
                onClick = onOpenAbout
            )
        }
    }
}

/** Opens one settings page (Appearance, QR codes scanning, Documents or Notes). */
@Composable
fun SettingsPageScreen(page: SettingsPage, onBack: () -> Unit, viewModel: SettingsViewModel = viewModel()) {
    when (page) {
        SettingsPage.WIDGETS -> WidgetSettings(onBack)
        SettingsPage.APPEARANCE -> AppearanceSettings(onBack, viewModel)
        SettingsPage.QR -> QrSettings(onBack, viewModel)
        SettingsPage.DOCUMENTS -> DocumentSettings(onBack, viewModel)
        SettingsPage.NOTES -> NoteSettings(onBack, viewModel)
    }
}

/** Widgets: the Quick Settings tile and the home screen widgets. */
@Composable
private fun WidgetSettings(onBack: () -> Unit) {
    val context = LocalContext.current
    SettingsScaffold(stringResource(R.string.settings_widgets), onBack) {
        SectionLabel(stringResource(R.string.settings_quick))
        Card {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(56.dp).background(MaterialTheme.colorScheme.primary, RoundedCornerShape(16.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Outlined.QrCodeScanner, null, tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(28.dp))
                    }
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text(stringResource(R.string.settings_tile_title), fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            stringResource(R.string.settings_tile_hint),
                            fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    Button(
                        onClick = { requestAddTile(context) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) { Text(stringResource(R.string.settings_tile_add)) }
                } else {
                    Text(
                        stringResource(R.string.settings_tile_manual),
                        fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }


        Spacer(Modifier.height(4.dp))
        SectionLabel(stringResource(R.string.settings_widget))
        Card {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(56.dp).background(MaterialTheme.colorScheme.secondaryContainer, RoundedCornerShape(16.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Outlined.Widgets, null, tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(28.dp))
                    }
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text(stringResource(R.string.settings_widget_title), fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            stringResource(R.string.settings_widget_hint),
                            fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (canPinWidgets(context)) {
                    // One button per size; the launcher then shows its own "Add to home screen?" dialog
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        WidgetSizes.forEach { (label, cls) ->
                            OutlinedButton(
                                onClick = { requestPinWidget(context, cls) },
                                contentPadding = PaddingValues(horizontal = 8.dp),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) { Text(stringResource(label), maxLines = 1) }
                        }
                    }
                } else {
                    Text(
                        stringResource(R.string.settings_widget_manual),
                        fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun AppearanceSettings(onBack: () -> Unit, viewModel: SettingsViewModel) {
    val s by viewModel.settings.collectAsState()
    SettingsScaffold(stringResource(R.string.settings_appearance), onBack) {
        Card {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.settings_theme), fontSize = 15.sp, fontWeight = FontWeight.Medium)
                val modes = listOf(ThemeMode.SYSTEM to stringResource(R.string.theme_system), ThemeMode.LIGHT to stringResource(R.string.theme_light), ThemeMode.DARK to stringResource(R.string.theme_dark))
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    modes.forEachIndexed { i, (mode, label) ->
                        SegmentedButton(
                            selected = s.themeMode == mode,
                            onClick = { viewModel.setThemeMode(mode) },
                            shape = SegmentedButtonDefaults.itemShape(i, modes.size),
                        ) { Text(label) }
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            ToggleRow(
                stringResource(R.string.settings_amoled),
                stringResource(R.string.settings_amoled_hint),
                s.amoled, viewModel::setAmoled,
                enabled = s.themeMode != ThemeMode.LIGHT
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                ToggleRow(
                    stringResource(R.string.settings_dynamic),
                    stringResource(R.string.settings_dynamic_hint),
                    s.dynamicColor, viewModel::setDynamicColor
                )
            }
        }
    }
}

@Composable
private fun QrSettings(onBack: () -> Unit, viewModel: SettingsViewModel) {
    val s by viewModel.settings.collectAsState()
    // Turning on "Open links automatically" removes the link safety reminder, so confirm first
    var confirmAutoOpen by remember { mutableStateOf(false) }
    var confirmSaveOff by remember { mutableStateOf(false) }
    SettingsScaffold(stringResource(R.string.settings_qr), onBack) {
        Card {
            ToggleRow(stringResource(R.string.settings_vibrate), stringResource(R.string.settings_vibrate_hint), s.vibrate, viewModel::setVibrate)
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            ToggleRow(stringResource(R.string.settings_beep), stringResource(R.string.settings_beep_hint), s.beep, viewModel::setBeep)
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            ToggleRow(
                stringResource(R.string.settings_auto_open), stringResource(R.string.settings_auto_open_hint),
                s.autoOpenLinks,
                onChange = { on -> if (on) confirmAutoOpen = true else viewModel.setAutoOpen(false) }
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            ToggleRow(
                stringResource(R.string.settings_save_history), stringResource(R.string.settings_save_history_hint),
                s.saveHistory,
                onChange = { on -> if (on) viewModel.setSaveHistory(true) else confirmSaveOff = true }
            )
        }
    }

    if (confirmAutoOpen) {
        AlertDialog(
            onDismissRequest = { confirmAutoOpen = false },
            icon = { Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary) },
            title = { Text(stringResource(R.string.auto_open_dialog_title)) },
            text = { Text(stringResource(R.string.auto_open_dialog_msg)) },
            confirmButton = {
                TextButton(onClick = { viewModel.setAutoOpen(true); confirmAutoOpen = false }) {
                    Text(stringResource(R.string.auto_open_dialog_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmAutoOpen = false }) { Text(stringResource(R.string.action_cancel)) }
            }
        )
    }
    if (confirmSaveOff) {
        ConfirmSavingOff(
            title = stringResource(R.string.save_off_history_title),
            message = stringResource(R.string.save_off_history_msg),
            onConfirm = { viewModel.setSaveHistory(false); confirmSaveOff = false },
            onDismiss = { confirmSaveOff = false }
        )
    }
}

@Composable
private fun DocumentSettings(onBack: () -> Unit, viewModel: SettingsViewModel) {
    val s by viewModel.settings.collectAsState()
    var confirmSaveOff by remember { mutableStateOf(false) }
    SettingsScaffold(stringResource(R.string.settings_documents), onBack) {
        Card {
            ToggleRow(
                stringResource(R.string.settings_save_docs),
                stringResource(R.string.settings_save_docs_hint),
                s.saveDocs,
                onChange = { on -> if (on) viewModel.setSaveDocs(true) else confirmSaveOff = true }
            )
        }
    }
    if (confirmSaveOff) {
        ConfirmSavingOff(
            title = stringResource(R.string.save_off_docs_title),
            message = stringResource(R.string.save_off_docs_msg),
            onConfirm = { viewModel.setSaveDocs(false); confirmSaveOff = false },
            onDismiss = { confirmSaveOff = false }
        )
    }
}

@Composable
private fun NoteSettings(onBack: () -> Unit, viewModel: SettingsViewModel) {
    val s by viewModel.settings.collectAsState()
    var confirmSaveOff by remember { mutableStateOf(false) }
    SettingsScaffold(stringResource(R.string.settings_notes), onBack) {
        Card {
            ToggleRow(
                stringResource(R.string.settings_save_notes),
                stringResource(R.string.settings_save_notes_hint),
                s.saveNotes,
                onChange = { on -> if (on) viewModel.setSaveNotes(true) else confirmSaveOff = true }
            )
        }
    }
    if (confirmSaveOff) {
        ConfirmSavingOff(
            title = stringResource(R.string.save_off_notes_title),
            message = stringResource(R.string.save_off_notes_msg),
            onConfirm = { viewModel.setSaveNotes(false); confirmSaveOff = false },
            onDismiss = { confirmSaveOff = false }
        )
    }
}

/** Asks before a "Save …" switch is turned off; the switch stays on if the user cancels. */
@Composable
private fun ConfirmSavingOff(title: String, message: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary) },
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(stringResource(R.string.save_off_confirm), color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.save_off_keep)) } }
    )
}

/** Top bar with Back and a scrolling column: shared by Settings and each of its pages. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsScaffold(title: String, onBack: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title, fontWeight = FontWeight.SemiBold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        }
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            content = content
        )
    }
}

/** A row that opens another page: icon, title, current state, and a chevron. */
@Composable
private fun NavRow(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 56.dp)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(
            Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** The three home screen widgets, in the order of the buttons. */
private val WidgetSizes = listOf(
    R.string.settings_widget_small to SmallScanWidget::class.java,
    R.string.settings_widget_medium to MediumScanWidget::class.java,
    R.string.settings_widget_large to LargeScanWidget::class.java,
)

private fun canPinWidgets(context: Context) =
    AppWidgetManager.getInstance(context).isRequestPinAppWidgetSupported

/** Asks the launcher to add a widget; it shows its own confirmation. */
private fun requestPinWidget(context: Context, provider: Class<*>) {
    val ok = AppWidgetManager.getInstance(context).requestPinAppWidget(ComponentName(context, provider), null, null)
    if (!ok) Toast.makeText(context, context.getString(R.string.settings_widget_manual), Toast.LENGTH_LONG).show()
}

/** Android 13+: shows the system "Add tile to Quick Settings?" dialog. */
private fun requestAddTile(context: Context) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    val sbm = context.getSystemService(StatusBarManager::class.java) ?: return
    sbm.requestAddTileService(
        ComponentName(context, ScanTileService::class.java),
        context.getString(R.string.tile_label),
        AndroidIcon.createWithResource(context, R.drawable.ic_qr_tile),
        ContextCompat.getMainExecutor(context)
    ) { result ->
        val msg = when (result) {
            StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED -> context.getString(R.string.tile_added)
            StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED -> context.getString(R.string.tile_already)
            StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_NOT_ADDED -> null
            else -> context.getString(R.string.tile_failed)
        }
        msg?.let { Toast.makeText(context, it, Toast.LENGTH_SHORT).show() }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 4.dp, top = 4.dp)
    )
}

@Composable
private fun Card(content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerLow, RoundedCornerShape(16.dp))
    ) { content() }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    enabled: Boolean = true,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onChange)
            .alpha(if (enabled) 1f else 0.5f)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = null, enabled = enabled)
    }
}
