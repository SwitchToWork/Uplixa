package com.uplixam3e.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.uplixam3e.BuildConfig
import com.uplixam3e.core.Fmt
import com.uplixam3e.core.Prefs
import com.uplixam3e.core.Release
import com.uplixam3e.core.Releases
import com.uplixam3e.ui.pebble.CookieTile
import com.uplixam3e.ui.pebble.PebbleBadge
import com.uplixam3e.ui.pebble.OverlayScope
import com.uplixam3e.ui.pebble.PebbleCard
import com.uplixam3e.ui.pebble.PebbleDim
import com.uplixam3e.ui.pebble.PebbleIcons
import com.uplixam3e.ui.pebble.PebblePill
import com.uplixam3e.ui.pebble.PebblePrimaryButton
import com.uplixam3e.ui.pebble.PebbleSecondaryButton
import com.uplixam3e.ui.pebble.PebbleSpinner
import com.uplixam3e.ui.pebble.PebbleTopBar
import com.uplixam3e.ui.pebble.ToastTone
import com.uplixam3e.ui.theme.PebbleType
import com.uplixam3e.ui.theme.pebble
import kotlinx.coroutines.launch

/** What the page is doing right now. One value, so the page cannot show two answers at once. */
private sealed interface Check {
    data object Idle : Check

    data object Checking : Check

    data class UpToDate(
        val latest: String,
    ) : Check

    data class Available(
        val release: Release,
    ) : Check

    data class Failed(
        val reason: String,
    ) : Check
}

/**
 * Update: the build in hand, the newest one published, and the way between them.
 *
 * It reads the project's GitHub releases — the one place a build is published — and it says what it
 * found. A check that cannot reach GitHub says so rather than claiming the app is current, because
 * an update page that lies is worse than one that is offline.
 */
@Composable
fun UpdateScreen(
    onBack: () -> Unit,
    onOpenWhatsNew: () -> Unit,
    toast: (String, ToastTone) -> Unit,
) {
    val pal = pebble
    val uri = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    // This page is a component over the tabs: the bar steps aside while it is open.
    OverlayScope()
    var check by remember { mutableStateOf<Check>(Check.Idle) }
    var checkedAt by remember { mutableStateOf(Prefs.lastUpdateCheck) }

    val runCheck: () -> Unit = {
        if (check !is Check.Checking) {
            check = Check.Checking
            scope.launch {
                val result = Releases.fetch(force = true)
                checkedAt = System.currentTimeMillis()
                Prefs.lastUpdateCheck = checkedAt
                check =
                    result.fold(
                        onSuccess = { releases ->
                            val newer = releases.firstOrNull { it.isNewerThanInstalled }
                            if (newer != null) Check.Available(newer) else Check.UpToDate(releases.firstOrNull()?.version ?: BuildConfig.VERSION_NAME)
                        },
                        onFailure = { Check.Failed(it.message ?: "Could not reach GitHub") },
                    )
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = PebbleDim.navClearance),
    ) {
        item {
            PebbleTopBar(
                eyebrow = "Uplixa",
                title = "Update",
                onBack = onBack,
            )
        }

        item {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = PebbleDim.gutter),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                CookieTile(
                    icon = PebbleIcons.RefreshClockwise,
                    size = 80.dp,
                    color = pal.accent,
                    tint = pal.onAccent,
                    iconSize = 36.dp,
                )
                Spacer(Modifier.height(16.dp))
                Text("Uplixa", style = PebbleType.title, color = pal.ink, textAlign = TextAlign.Center)
                Spacer(Modifier.height(4.dp))
                Text(
                    "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                    style = PebbleType.body,
                    color = pal.muted,
                )
                Spacer(Modifier.height(18.dp))
            }
        }

        item {
            Column(Modifier.padding(horizontal = PebbleDim.gutter)) {
                PebbleCard {
                    Column(
                        Modifier
                            .animateContentSize()
                            .padding(horizontal = PebbleDim.cardPad, vertical = 18.dp),
                    ) {
                        when (val state = check) {
                            Check.Idle -> {
                                Text("Check for a newer build", style = PebbleType.row, color = pal.ink)
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    "Reads the project's GitHub releases. Nothing is downloaded until you ask.",
                                    style = PebbleType.body,
                                    color = pal.muted,
                                )
                            }
                            Check.Checking -> {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    PebbleSpinner(size = 20.dp)
                                    Spacer(Modifier.width(12.dp))
                                    Text("Reading the releases…", style = PebbleType.row, color = pal.ink)
                                }
                            }
                            is Check.UpToDate -> {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    CookieTile(
                                        icon = PebbleIcons.Check,
                                        size = 44.dp,
                                        color = pal.accent,
                                        tint = pal.onAccent,
                                        iconSize = 20.dp,
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column {
                                        Text("You're on the latest build", style = PebbleType.row, color = pal.ink)
                                        Text(
                                            "Newest published: ${state.latest}",
                                            style = PebbleType.body,
                                            color = pal.muted,
                                        )
                                    }
                                }
                            }
                            is Check.Available -> {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    PebbleBadge("v${state.release.version} available")
                                    Spacer(Modifier.width(8.dp))
                                    if (state.release.published.isNotEmpty()) {
                                        Text(state.release.published, style = PebbleType.caption, color = pal.muted)
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    state.release.notes.lines().filter { it.isNotBlank() }.take(8)
                                        .joinToString("\n") { it.trim() },
                                    style = PebbleType.body,
                                    color = pal.ink,
                                )
                            }
                            is Check.Failed -> {
                                Text("Could not check", style = PebbleType.row, color = pal.danger)
                                Spacer(Modifier.height(4.dp))
                                Text(state.reason, style = PebbleType.body, color = pal.muted)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))

                when (val state = check) {
                    is Check.Available -> {
                        PebblePrimaryButton(
                            text = "Download the APK",
                            icon = PebbleIcons.Download,
                            onClick = {
                                val target = state.release.apkUrl ?: state.release.pageUrl
                                runCatching { uri.openUri(target) }
                                toast("Opening the download", ToastTone.Plain)
                            },
                        )
                        Spacer(Modifier.height(10.dp))
                        PebbleSecondaryButton(
                            text = "Read the release",
                            icon = PebbleIcons.ArrowForward,
                            onClick = { runCatching { uri.openUri(state.release.pageUrl) } },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    else -> {
                        PebblePrimaryButton(
                            text = if (check is Check.Checking) "Checking…" else "Check for updates",
                            icon = PebbleIcons.Refresh,
                            enabled = check !is Check.Checking,
                            onClick = runCheck,
                        )
                    }
                }

                if (checkedAt > 0) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "Last checked ${Fmt.ago(checkedAt)}",
                        style = PebbleType.caption,
                        color = pal.muted,
                    )
                }

                Spacer(Modifier.height(18.dp))
                PebblePill(
                    text = "What's new",
                    onClick = onOpenWhatsNew,
                    icon = PebbleIcons.Article,
                )
                Spacer(Modifier.height(20.dp))
                Text(
                    "Builds are published on GitHub. Uplixa has no store listing and no silent updates: " +
                        "the APK you install is the one you chose to download.",
                    style = PebbleType.caption,
                    color = pal.muted,
                )
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}
