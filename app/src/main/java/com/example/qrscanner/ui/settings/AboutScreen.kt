package com.example.qrscanner.ui.settings

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material.icons.outlined.NewReleases
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.qrscanner.BuildConfig
import com.example.qrscanner.R
import com.example.qrscanner.util.Actions
import java.util.Calendar

/** A library the app is built with, and its licence. */
private data class Library(val name: String, val url: String)

/** Open-source libraries in this app (all Apache License 2.0). */
private val libraries = listOf(
    Library("Jetpack Compose & Material 3", "https://developer.android.com/jetpack/androidx/releases/compose"),
    Library("AndroidX (Activity, Core, Lifecycle, Navigation)", "https://developer.android.com/jetpack/androidx"),
    Library("CameraX", "https://developer.android.com/jetpack/androidx/releases/camera"),
    Library("Room", "https://developer.android.com/jetpack/androidx/releases/room"),
    Library("DataStore", "https://developer.android.com/jetpack/androidx/releases/datastore"),
    Library("ExifInterface", "https://developer.android.com/jetpack/androidx/releases/exifinterface"),
    Library("Kotlin & kotlinx.coroutines", "https://github.com/Kotlin/kotlinx.coroutines"),
)

private const val APACHE_LICENSE_URL = "https://www.apache.org/licenses/LICENSE-2.0"
private const val MLKIT_TERMS_URL = "https://developers.google.com/ml-kit/terms"

/** About: app, version, and links to What's new and Legal and copyright. */
@Composable
fun AboutScreen(onBack: () -> Unit, onOpenWhatsNew: () -> Unit, onOpenLegal: () -> Unit) {
    AboutScaffold(stringResource(R.string.about_title), onBack) {
            // ---- App and version ----
            Column(
                Modifier.fillMaxWidth().padding(vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    Modifier.size(80.dp).background(MaterialTheme.colorScheme.primary, RoundedCornerShape(24.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Outlined.QrCodeScanner, contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(44.dp)
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    stringResource(R.string.app_name), style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.semantics { heading() }
                )
                Text(
                    stringResource(R.string.about_version, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    stringResource(R.string.about_tagline), style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            AboutCard {
                NavRow(
                    Icons.Outlined.NewReleases, stringResource(R.string.about_whats_new),
                    stringResource(R.string.about_whats_new_version, BuildConfig.VERSION_NAME),
                    onClick = onOpenWhatsNew
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                NavRow(
                    Icons.Outlined.Gavel, stringResource(R.string.about_legal_copyright),
                    stringResource(R.string.about_legal_copyright_hint),
                    onClick = onOpenLegal
                )
            }
    }
}

/** What's new: the changes in this version. */
@Composable
fun WhatsNewScreen(onBack: () -> Unit) {
    AboutScaffold(stringResource(R.string.about_whats_new), onBack) {
            Spacer(Modifier.height(4.dp))
            AboutCard {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        stringResource(R.string.about_whats_new_version, BuildConfig.VERSION_NAME),
                        style = MaterialTheme.typography.titleSmall
                    )
                    stringArrayResource(R.array.changelog_1_0).forEach { item ->
                        Row {
                            Text("•", modifier = Modifier.width(16.dp), color = MaterialTheme.colorScheme.primary)
                            Text(item, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }

    }
}

/** Legal and copyright: privacy, ML Kit terms, open-source licences and copyright. */
@Composable
fun LegalScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val year = Calendar.getInstance().get(Calendar.YEAR)
    AboutScaffold(stringResource(R.string.about_legal_copyright), onBack) {
            // ---- Legal ----
            Section(stringResource(R.string.about_legal))
            AboutCard {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(R.string.about_privacy), style = MaterialTheme.typography.titleSmall)
                    Text(
                        stringResource(R.string.about_privacy_text), style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                LinkRow(
                    stringResource(R.string.about_mlkit_terms), stringResource(R.string.about_mlkit_terms_hint)
                ) { openLink(context, MLKIT_TERMS_URL) }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp)) {
                    Text(stringResource(R.string.about_licences), style = MaterialTheme.typography.titleSmall)
                    Text(
                        stringResource(R.string.about_licences_hint), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                libraries.forEach { lib ->
                    LinkRow(lib.name, stringResource(R.string.about_licence_apache)) { openLink(context, lib.url) }
                }
                LinkRow(
                    stringResource(R.string.about_licence_apache), APACHE_LICENSE_URL.removePrefix("https://")
                ) { openLink(context, APACHE_LICENSE_URL) }
            }

            // ---- Copyright ----
            Section(stringResource(R.string.about_copyright))
            AboutCard {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        stringResource(R.string.about_copyright_text, year, stringResource(R.string.about_author)),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        stringResource(R.string.about_trademarks), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
    }
}

/** Top bar with Back and a scrolling column, shared by the About screens. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AboutScaffold(title: String, onBack: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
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
                .padding(horizontal = 16.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            content()
            Spacer(Modifier.height(16.dp))
        }
    }
}

/** A row that opens another screen. */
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
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(
            Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun Section(text: String) {
    Text(
        text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 4.dp, top = 8.dp).semantics { heading() }
    )
}

@Composable
private fun AboutCard(content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerLow, RoundedCornerShape(16.dp))
    ) { content() }
}

/** A row that opens a web page; says so to TalkBack. */
@Composable
private fun LinkRow(title: String, subtitle: String, onClick: () -> Unit) {
    val opens = stringResource(R.string.about_open_link)
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClickLabel = opens, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(
            Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp)
        )
    }
}

/** These are fixed, trusted addresses, so they open directly (no QR link warning). */
private fun openLink(context: Context, url: String) = Actions.openLink(context, url)
