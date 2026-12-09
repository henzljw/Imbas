package com.example.qrscanner

import com.example.qrscanner.ui.settings.AboutScreen
import com.example.qrscanner.ui.settings.LegalScreen
import com.example.qrscanner.ui.settings.WhatsNewScreen
import androidx.compose.animation.Crossfade
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.res.stringResource
import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.remember
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.service.quicksettings.TileService
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.qrscanner.data.AppSettings
import com.example.qrscanner.data.ThemeMode
import com.example.qrscanner.ui.files.DocEditScreen
import com.example.qrscanner.ui.files.DocExportScreen
import com.example.qrscanner.ui.files.FilesScreen
import com.example.qrscanner.ui.history.HistoryScreen
import com.example.qrscanner.ui.notes.NoteEditScreen
import com.example.qrscanner.ui.notes.NoteReviewScreen
import com.example.qrscanner.ui.notes.NoteViewScreen
import com.example.qrscanner.ui.notes.NotesScreen
import com.example.qrscanner.ui.scanner.ScannerRoute
import com.example.qrscanner.ui.settings.SettingsPage
import com.example.qrscanner.ui.settings.SettingsPageScreen
import com.example.qrscanner.ui.settings.SettingsScreen
import com.example.qrscanner.ui.theme.QrScannerTheme

private object Routes {
    /** The main screen: Scan QR, Scan document and Snap notes are tabs inside it. */
    const val MAIN = "main"
    const val HISTORY = "history"
    const val SETTINGS = "settings"
    const val ABOUT = "about"
    const val SETTINGS_PAGE = "settings_page"
    const val WHATS_NEW = "whats_new"
    const val LEGAL = "legal"
    const val DOC_EDIT = "doc/{docId}/edit"
    const val DOC_EXPORT = "doc/{docId}/export"
    const val NOTE_REVIEW = "note/{noteId}/review"
    const val NOTE_VIEW = "note/{noteId}"
    const val NOTE_EDIT = "note/{noteId}/edit"

    fun docEdit(id: Long) = "doc/$id/edit"
    fun docExport(id: Long) = "doc/$id/export"
    fun noteReview(id: Long) = "note/$id/review"
    fun noteView(id: Long) = "note/$id"
    fun noteEdit(id: Long) = "note/$id/edit"
}

private data class Tab(@androidx.annotation.StringRes val label: Int, val icon: ImageVector)

private const val TAB_SCAN = 0
private const val TAB_DOCS = 1
private const val TAB_NOTES = 2

private const val SLIDE_MS = 300
/** Length of the fade when the phone itself changes theme. */
private const val THEME_FADE_MS = 380
/** Length of the circular reveal after tapping a theme option. */
private const val REVEAL_MS = 560
/** A tap this recent counts as the cause of a theme change (so the reveal starts from it). */
private const val TAP_WINDOW_MS = 1500L

/** Everything that decides the app's colours. */
private data class ThemeKey(val dark: Boolean, val amoled: Boolean, val dynamic: Boolean)
private const val TAB_FADE_MS = 180


private val tabs = listOf(
    Tab(R.string.tab_scan_qr, Icons.Outlined.QrCodeScanner),
    Tab(R.string.tab_scan_document, Icons.Outlined.DocumentScanner),
    Tab(R.string.tab_snap_notes, Icons.Outlined.EditNote),
)

class MainActivity : ComponentActivity() {

    companion object {
        /** Sent by the Quick Settings tile. */
        const val ACTION_SCAN = "com.example.qrscanner.action.SCAN"
        /** Sent by the home screen widgets: open the document scanner / note camera straight away. */
        const val ACTION_SCAN_DOC = "com.example.qrscanner.action.SCAN_DOC"
        const val ACTION_SNAP_NOTE = "com.example.qrscanner.action.SNAP_NOTE"
    }

    /** Tab asked for by the latest intent (tile or widget), used when it brings up the main screen. */
    private var pendingTab: Int? = null

    /** Tab whose scanner should open by itself (widget "Scan document" / "Snap notes"). */
    private var autoScanTab by mutableStateOf<Int?>(null)

    /** Screen requested by the latest intent (tile tap or tile long-press). */
    private var requested by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // A widget tap starts the scanner, but not again when the screen is only being rebuilt (e.g. rotation)
        val start = handleIntent(intent, fresh = savedInstanceState == null) ?: Routes.MAIN
        val settingsFlow = (application as QrScannerApp).settingsRepository.settings
        // Read once before the first frame so the app never draws a blank or wrong-theme frame
        val initialSettings = runBlocking { settingsFlow.first() }

        setContent {
            val s by settingsFlow.collectAsState(initial = initialSettings)
            val targetDark = when (s.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            val target = ThemeKey(targetDark, s.amoled, s.dynamicColor)

            // Theme change: take a picture of the old screen, switch the theme underneath in one
            // frame, then remove the picture. If the change came from a tap (the Light/Dark buttons),
            // the new theme spreads out in a circle from that spot; otherwise (the phone switching
            // dark mode by itself) the old picture simply fades away. Only one image moves, so it's
            // smooth on any phone.
            var applied by remember { mutableStateOf(target) }
            var barsDark by remember { mutableStateOf(target.dark) }
            val screen = rememberGraphicsLayer()
            var snapshot by remember { mutableStateOf<ImageBitmap?>(null) }
            var revealFrom by remember { mutableStateOf<Offset?>(null) }
            val progress = remember { Animatable(0f) }
            var lastTouch by remember { mutableStateOf(Offset.Unspecified) }
            var lastTouchAt by remember { mutableLongStateOf(0L) }

            LaunchedEffect(target) {
                if (target == applied) return@LaunchedEffect
                val picture = runCatching { screen.toImageBitmap() }.getOrNull()
                val tappedRecently = SystemClock.uptimeMillis() - lastTouchAt < TAP_WINDOW_MS
                revealFrom = if (tappedRecently && lastTouch.isSpecified) lastTouch else null
                snapshot = picture
                progress.snapTo(0f)
                applied = target
                if (picture == null) {
                    barsDark = target.dark
                    return@LaunchedEffect
                }
                val duration = if (revealFrom != null) REVEAL_MS else THEME_FADE_MS
                launch {
                    // Flip the status bar icons when the new theme covers about half the screen
                    delay(duration / 2L)
                    barsDark = target.dark
                }
                progress.animateTo(1f, tween(duration, easing = FastOutSlowInEasing))
                snapshot = null
            }

            // Status/navigation bar icons follow the app theme, not just the system one
            DisposableEffect(barsDark) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { barsDark },
                    navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { barsDark },
                )
                onDispose {}
            }

            QrScannerTheme(darkTheme = applied.dark, amoled = applied.amoled, dynamicColor = applied.dynamic) {
                Box(
                    Modifier
                        .fillMaxSize()
                        // Remembers where the last tap was (without taking it from the app)
                        .pointerInput(Unit) {
                            awaitPointerEventScope {
                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Initial)
                                    event.changes.firstOrNull { it.pressed }?.let {
                                        lastTouch = it.position
                                        lastTouchAt = SystemClock.uptimeMillis()
                                    }
                                }
                            }
                        }
                        // Keeps a recording of the screen so a picture can be taken instantly
                        .drawWithContent {
                            screen.record { this@drawWithContent.drawContent() }
                            drawLayer(screen)
                        }
                ) {
                    AppNavigation(start, s)
                    snapshot?.let { old ->
                        ThemeTransitionOverlay(old, revealFrom, progress.value)
                    }
                }
            }
        }
    }

    /** Draws the old screen on top: with a growing hole (reveal) or fading out. */
    @androidx.compose.runtime.Composable
    private fun ThemeTransitionOverlay(old: ImageBitmap, revealFrom: Offset?, progress: Float) {
        Canvas(Modifier.fillMaxSize()) {
            val dst = IntSize(size.width.toInt(), size.height.toInt())
            if (revealFrom != null) {
                // Radius that reaches the farthest corner, so the circle ends off-screen
                val maxRadius = listOf(
                    Offset.Zero, Offset(size.width, 0f), Offset(0f, size.height), Offset(size.width, size.height)
                ).maxOf { (it - revealFrom).getDistance() }
                val hole = Path().apply { addOval(Rect(revealFrom, maxRadius * progress)) }
                clipPath(hole, clipOp = ClipOp.Difference) {
                    drawImage(old, dstSize = dst)
                }
            } else {
                drawImage(old, dstSize = dst, alpha = 1f - progress)
            }
        }
    }

    @androidx.compose.runtime.Composable
    private fun AppNavigation(start: String, @Suppress("UNUSED_PARAMETER") settings: AppSettings) {
        val nav = rememberNavController()
        val entry by nav.currentBackStackEntryAsState()
        val route = entry?.destination?.route
        val showBar = route == Routes.MAIN
        var tab by rememberSaveable { mutableIntStateOf(pendingTab ?: TAB_SCAN) }

        /** Go back; if nothing is behind (e.g. opened from the tile), show the main screen on [fallbackTab]. */
        fun backOr(fallbackTab: Int) {
            if (nav.previousBackStackEntry != null) {
                nav.popBackStack()
            } else {
                tab = fallbackTab
                nav.navigate(Routes.MAIN) {
                    popUpTo(nav.graph.id) { inclusive = true }
                    launchSingleTop = true
                }
            }
        }

        // Tile pressed while the app was already open: jump to the right screen.
        LaunchedEffect(requested) {
            val target = requested ?: return@LaunchedEffect
            if (target == Routes.MAIN) tab = pendingTab ?: TAB_SCAN
            nav.navigate(target) {
                popUpTo(nav.graph.id) { inclusive = true }
                launchSingleTop = true
            }
            requested = null
        }

        Scaffold(
            contentWindowInsets = WindowInsets(0),
            bottomBar = {
                if (showBar) {
                    NavigationBar {
                        tabs.forEachIndexed { i, t ->
                            NavigationBarItem(
                                selected = tab == i,
                                onClick = { tab = i },
                                icon = { Icon(t.icon, contentDescription = null) },
                                label = { Text(stringResource(t.label)) }
                            )
                        }
                    }
                }
            }
        ) { inner ->
            NavHost(
                navController = nav,
                startDestination = start,
                modifier = Modifier.padding(inner).consumeWindowInsets(inner),
                // Opening a screen slides it in from the right; going back slides it out again.
                enterTransition = {
                    slideIntoContainer(SlideDirection.Start, tween(SLIDE_MS, easing = FastOutSlowInEasing))
                },
                exitTransition = {
                    slideOutOfContainer(
                        SlideDirection.Start, tween(SLIDE_MS, easing = FastOutSlowInEasing),
                        targetOffset = { it / 4 }
                    ) + fadeOut(tween(SLIDE_MS), targetAlpha = 0.6f)
                },
                popEnterTransition = {
                    slideIntoContainer(
                        SlideDirection.End, tween(SLIDE_MS, easing = FastOutSlowInEasing),
                        initialOffset = { it / 4 }
                    ) + fadeIn(tween(SLIDE_MS), initialAlpha = 0.6f)
                },
                popExitTransition = {
                    slideOutOfContainer(SlideDirection.End, tween(SLIDE_MS, easing = FastOutSlowInEasing))
                },
            ) {
                // The main screen. Its three tabs live inside this one screen, so there is nothing
                // behind it: Back (button or swipe) on any tab goes straight to the home screen.
                composable(Routes.MAIN) {
                    val tabStates = rememberSaveableStateHolder()
                    Crossfade(targetState = tab, animationSpec = tween(TAB_FADE_MS), label = "tabs") { current ->
                        // Each tab keeps its own scroll position and text while you switch between them
                        tabStates.SaveableStateProvider(current) {
                            when (current) {
                                TAB_SCAN -> ScannerRoute(
                                    onOpenHistory = { nav.navigate(Routes.HISTORY) },
                                    onOpenSettings = { nav.navigate(Routes.SETTINGS) },
                                )
                                TAB_DOCS -> FilesScreen(
                                    autoScan = autoScanTab == TAB_DOCS,
                                    onAutoScanHandled = { autoScanTab = null },
                                    onOpenDoc = { nav.navigate(Routes.docExport(it)) },
                                    onEditNewDoc = { nav.navigate(Routes.docEdit(it)) },
                                    onOpenSettings = { nav.navigate(Routes.SETTINGS) },
                                )
                                else -> NotesScreen(
                                    autoSnap = autoScanTab == TAB_NOTES,
                                    onAutoSnapHandled = { autoScanTab = null },
                                    onOpenNote = { nav.navigate(Routes.noteView(it)) },
                                    onReviewNew = { nav.navigate(Routes.noteReview(it)) },
                                    onOpenSettings = { nav.navigate(Routes.SETTINGS) },
                                )
                            }
                        }
                    }
                }
                composable(Routes.HISTORY) {
                    HistoryScreen(onBack = { backOr(TAB_SCAN) })
                }
                composable(Routes.SETTINGS) {
                    SettingsScreen(
                        onBack = { backOr(tab) },
                        onOpenPage = { page -> nav.navigate("${Routes.SETTINGS_PAGE}/${page.name}") },
                        onOpenAbout = { nav.navigate(Routes.ABOUT) }
                    )
                }
                composable(
                    "${Routes.SETTINGS_PAGE}/{page}",
                    arguments = listOf(navArgument("page") { type = NavType.StringType })
                ) { entry ->
                    val page = entry.arguments?.getString("page")
                        ?.let { name -> SettingsPage.entries.firstOrNull { it.name == name } }
                        ?: SettingsPage.APPEARANCE
                    SettingsPageScreen(page, onBack = { nav.popBackStack() })
                }
                composable(Routes.ABOUT) {
                    AboutScreen(
                        onBack = { nav.popBackStack() },
                        onOpenWhatsNew = { nav.navigate(Routes.WHATS_NEW) },
                        onOpenLegal = { nav.navigate(Routes.LEGAL) },
                    )
                }
                composable(Routes.WHATS_NEW) { WhatsNewScreen(onBack = { nav.popBackStack() }) }
                composable(Routes.LEGAL) { LegalScreen(onBack = { nav.popBackStack() }) }

                val docArg = listOf(navArgument("docId") { type = NavType.LongType })
                composable(Routes.DOC_EDIT, arguments = docArg) {
                    DocEditScreen(
                        onClose = { backOr(TAB_DOCS) },
                        onDone = { id ->
                            nav.navigate(Routes.docExport(id)) { popUpTo(Routes.MAIN) }
                        },
                    )
                }
                composable(Routes.DOC_EXPORT, arguments = docArg) {
                    DocExportScreen(
                        onBack = { backOr(TAB_DOCS) },
                        onEdit = { id -> nav.navigate(Routes.docEdit(id)) },
                    )
                }

                val noteArg = listOf(navArgument("noteId") { type = NavType.LongType })
                composable(Routes.NOTE_REVIEW, arguments = noteArg) {
                    NoteReviewScreen(
                        onDiscarded = { backOr(TAB_NOTES) },
                        onSaved = { id -> nav.navigate(Routes.noteView(id)) { popUpTo(Routes.MAIN) } },
                    )
                }
                composable(Routes.NOTE_VIEW, arguments = noteArg) {
                    NoteViewScreen(
                        onBack = { backOr(TAB_NOTES) },
                        onEdit = { id -> nav.navigate(Routes.noteEdit(id)) },
                    )
                }
                composable(Routes.NOTE_EDIT, arguments = noteArg) {
                    NoteEditScreen(onDone = { backOr(TAB_NOTES) })
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        requested = handleIntent(intent, fresh = true)
    }

    /** Works out where an intent should go, and whether a widget asked to start a scanner. */
    private fun handleIntent(intent: Intent?, fresh: Boolean): String? {
        pendingTab = when (intent?.action) {
            ACTION_SCAN -> TAB_SCAN
            ACTION_SCAN_DOC -> TAB_DOCS
            ACTION_SNAP_NOTE -> TAB_NOTES
            else -> null
        }
        autoScanTab = if (fresh) pendingTab?.takeIf { it != TAB_SCAN } else null
        return destinationFor(intent)
    }

    private fun destinationFor(intent: Intent?): String? = when (intent?.action) {
        ACTION_SCAN, ACTION_SCAN_DOC, ACTION_SNAP_NOTE -> Routes.MAIN
        TileService.ACTION_QS_TILE_PREFERENCES -> Routes.SETTINGS
        else -> null
    }

}
