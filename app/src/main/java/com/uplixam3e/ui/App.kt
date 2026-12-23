package com.uplixam3e.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.uplixam3e.BuildConfig
import com.uplixam3e.core.Prefs
import com.uplixam3e.ui.screens.SetupScreen
import com.uplixam3e.ui.screens.WhatsNewScreen
import androidx.compose.foundation.background
import com.uplixam3e.ui.pebble.PebbleDim
import com.uplixam3e.ui.pebble.PebbleIcons
import com.uplixam3e.ui.pebble.PebbleNavBar
import com.uplixam3e.ui.pebble.LocalOverlayState
import com.uplixam3e.ui.pebble.OverlayState
import com.uplixam3e.ui.pebble.PebblePage
import com.uplixam3e.ui.pebble.PebbleTab
import com.uplixam3e.ui.pebble.PebbleToast
import com.uplixam3e.ui.pebble.ToastTone
import com.uplixam3e.ui.screens.DownloadScreen
import com.uplixam3e.ui.screens.FilesScreen
import com.uplixam3e.ui.screens.LinksScreen
import com.uplixam3e.ui.screens.SettingsScreen
import com.uplixam3e.ui.screens.UploadScreen
import com.uplixam3e.ui.theme.PaletteId
import com.uplixam3e.ui.theme.ThemeMode
import com.uplixam3e.ui.theme.UplixaTheme
import com.uplixam3e.ui.theme.pebble
import kotlinx.coroutines.delay

/** The five pages, in the order the nav bar shows them. */
enum class Tab(
    val label: String,
    val icon: ImageVector,
) {
    UPLOAD("Upload", PebbleIcons.CloudUpload),
    FILES("Files", PebbleIcons.Folder),
    LINKS("Links", PebbleIcons.Link),
    DOWNLOAD("Download", PebbleIcons.Download),
    SETTINGS("Settings", PebbleIcons.Settings),
}

private data class ToastMessage(
    val text: String,
    val tone: ToastTone,
)

/**
 * The app: a page, a floating nav bar, and one voice for everything it has to say.
 *
 * The theme is read from the settings store here and nowhere else, so changing the palette repaints
 * the whole tree from one place. Tabs cross-fade rather than slide: a tab is a place, not a step, and
 * sliding the full width for a place you have already been reads as a mistake.
 */
@Composable
fun UplixaRoot() {
    // One snapshot of the three look settings: the palette, the mode and the accent. Collected, so
    // choosing a palette in Settings repaints the whole app and not just the settings page.
    val look by Prefs.look.collectAsStateWithLifecycle()

    UplixaTheme(
        palette = PaletteId.fromKey(look.palette),
        mode = ThemeMode.fromKey(look.mode),
        accentKey = look.accent,
    ) {
        val overlay = remember { OverlayState() }
        // A build the user has not read the notes for announces itself once, over the page.
        var showSetup by remember { mutableStateOf(!Prefs.setupDone) }
        var showWhatsNew by remember {
            mutableStateOf(Prefs.lastSeenWhatsNew != BuildConfig.VERSION_NAME)
        }
        var tab by remember { mutableStateOf(Tab.UPLOAD) }
        var draftLink by remember { mutableStateOf("") }
        var toast by remember { mutableStateOf<ToastMessage?>(null) }

        val showToast: (String, ToastTone) -> Unit = { text, tone ->
            toast = ToastMessage(text, tone)
        }

        // Back is navigation before it is exit: from any tab it returns to Upload, and only then
        // does it leave the app. Without this the gesture closed Uplixa from wherever you were.
        // The setup pages are the only thing on screen until they are done with.
        BackHandler(enabled = showSetup) { /* the first run is not dismissed with back */ }
        BackHandler(enabled = showWhatsNew && !showSetup) { showWhatsNew = false }
        BackHandler(enabled = tab != Tab.UPLOAD) { tab = Tab.UPLOAD }

        // A first run is not the place for a bar under the pages.
        LaunchedEffect(showSetup) { if (showSetup) overlay.push() else overlay.pop() }

        LaunchedEffect(toast) {
            if (toast != null) {
                delay(2_600)
                toast = null
            }
        }

        androidx.compose.runtime.CompositionLocalProvider(LocalOverlayState provides overlay) {
            PebblePage {
                Box(Modifier.fillMaxSize()) {
                    AnimatedContent(
                        targetState = tab,
                        // A fade-through, the way a tab change should read: the page you leave is
                        // gone in 120ms, and the one you arrive on settles up from 97% over 280ms.
                        // A plain cross-fade showed both at once and looked like a smear.
                        transitionSpec = {
                            (
                                fadeIn(tween(durationMillis = 280, delayMillis = 40)) +
                                    scaleIn(initialScale = 0.97f, animationSpec = tween(280))
                                ) togetherWith (
                                fadeOut(tween(120)) +
                                    scaleOut(targetScale = 1.02f, animationSpec = tween(120))
                                )
                        },
                        label = "tab",
                        // The page's wash runs under the status bar; the content starts below it, so
                        // no title ever sits under the clock.
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .statusBarsPadding(),
                    ) { current ->
                        when (current) {
                            Tab.UPLOAD -> UploadScreen(toast = showToast)
                            Tab.FILES -> FilesScreen(toast = showToast)
                            Tab.LINKS -> LinksScreen(toast = showToast)
                            Tab.DOWNLOAD -> DownloadScreen(
                                toast = showToast,
                                draftLink = draftLink,
                                onDraftConsumed = { draftLink = "" },
                            )
                            Tab.SETTINGS -> SettingsScreen(toast = showToast)
                        }
                    }

                    // The bar belongs to the page: while a sheet or picker is open it steps aside,
                    // and comes back the moment the last one closes.
                    AnimatedVisibility(
                        // The bar is always there; only a panel or a page opened over it takes it away.
                        visible = !overlay.open,
                        enter = slideInVertically(tween(220)) { height -> height } + fadeIn(tween(160)),
                        exit = slideOutVertically(tween(180)) { height -> height } + fadeOut(tween(120)),
                        modifier = Modifier.align(Alignment.BottomCenter),
                    ) {
                        PebbleNavBar(
                            tabs = Tab.entries.map { PebbleTab(icon = it.icon, label = it.label) },
                            selected = tab.ordinal,
                            onSelect = { index -> tab = Tab.entries[index] },
                        )
                    }

                    if (showSetup) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(pebble.bg),
                    ) {
                        SetupScreen(onDone = { showSetup = false })
                    }
                }

                if (showWhatsNew && !showSetup) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(pebble.bg),
                    ) {
                        WhatsNewScreen(
                            onDone = { showWhatsNew = false },
                            toast = showToast,
                        )
                    }
                }

                toast?.let { message ->
                        PebbleToast(
                            text = message.text,
                            tone = message.tone,
                            modifier =
                                Modifier
                                    .align(Alignment.BottomCenter)
                                    .systemBarsPadding()
                                    .padding(bottom = PebbleDim.navClearance),
                        )
                    }
                }
            }
        }
    }
}
