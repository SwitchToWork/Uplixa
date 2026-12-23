@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.uplixam3e.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.toPath
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.uplixam3e.BuildConfig
import java.net.URL
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import com.uplixam3e.core.TelegramDirectory
import com.uplixam3e.core.RepoInfo
import com.uplixam3e.core.GitHubRepo
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.runtime.produceState
import androidx.compose.material3.Icon
import android.graphics.BitmapFactory
import com.uplixam3e.ui.pebble.Cookies
import com.uplixam3e.core.Developer
import com.uplixam3e.R
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.Image
import androidx.compose.foundation.Canvas
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.LinearEasing
import com.uplixam3e.core.Prefs
import com.uplixam3e.net.Providers
import com.uplixam3e.ui.pebble.CookieTile
import com.uplixam3e.ui.pebble.PebbleBadge
import com.uplixam3e.ui.pebble.OverlayScope
import com.uplixam3e.ui.pebble.PebbleCard
import com.uplixam3e.ui.pebble.PebbleDim
import com.uplixam3e.ui.pebble.PebbleIcons
import com.uplixam3e.ui.pebble.PebblePopIn
import com.uplixam3e.ui.pebble.PebblePrimaryButton
import com.uplixam3e.ui.pebble.PebbleRoundButton
import com.uplixam3e.ui.pebble.PebbleSecondaryButton
import com.uplixam3e.ui.pebble.PebbleSegmented
import com.uplixam3e.ui.pebble.PebbleToggleRow
import com.uplixam3e.ui.theme.PebbleType
import com.uplixam3e.ui.theme.pebble

/** The setup pages, in order. */
private enum class SetupStep(
    val title: String,
    val body: String,
) {
    WELCOME(
        title = "Uplixa",
        body = "Upload to twelve free hosts, download straight from a link, and share from any app.",
    ),
    HOST(
        title = "Where files go",
        body = "Pick the host new uploads go to. Every one of them is free, and the panel can change it later.",
    ),
    DOWNLOADS(
        title = "How downloads run",
        body = "One connection is the most reliable. Several beat a host that throttles a single stream.",
    ),
    DEVELOPER(
        title = "Built by one person",
        body = "Uplixa is a single developer's app: no company, no analytics, no store listing.",
    ),
    READY(
        title = "You're set",
        body = "Share a file into Uplixa from any app and it uploads as a sheet over what you were doing.",
    ),
}

/**
 * The first run, built like Pebble's setup pages: a stage at the top with the mark in a cookie
 * shape and its satellites popping in around it, one statement, the real controls for the step,
 * and one large button at the foot.
 *
 * It is not a tour with nothing behind it — every step sets the thing it describes, and the same
 * page can be reopened from Settings when someone wants to change their mind.
 */
@Composable
fun SetupScreen(
    onDone: () -> Unit,
    onSkip: (() -> Unit)? = null,
) {
    val pal = pebble
    val steps = SetupStep.entries
    // This page is a component over the tabs: the bar steps aside while it is open.
    OverlayScope()
    var index by remember { mutableStateOf(0) }
    val step = steps[index]
    val last = index == steps.lastIndex

    Box(Modifier.fillMaxSize()) {
        // The cookies behind everything, and the insets the page was missing: the hero used to sit
        // under the clock.
        SetupBackdrop(step = index)
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding(),
        ) {
            // The progress rail: the current segment is wider than the rest, as Pebble's is.
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 24.dp, end = 8.dp, top = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    steps.forEachIndexed { i, _ ->
                        val current = i == index
                        val done = i < index
                        Box(
                            Modifier
                                .weight(if (current) 2.4f else 1f)
                                .height(6.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(
                                    when {
                                        current -> pal.accent
                                        done -> pal.accentDeep
                                        else -> pal.seg
                                    },
                                ),
                        )
                    }
                }
                if (!last && onSkip != null) {
                    Text(
                        "Skip",
                        style = PebbleType.pill,
                        color = pal.muted,
                        modifier =
                            Modifier
                                .clip(RoundedCornerShape(PebbleDim.pill))
                                .clickable { onSkip() }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                    )
                }
            }

            AnimatedContent(
                targetState = step,
                transitionSpec = {
                    val forward = steps.indexOf(targetState) > steps.indexOf(initialState)
                    val direction = if (forward) 1 else -1
                    (
                        slideInHorizontally(tween(260)) { width -> direction * width / 3 } +
                            fadeIn(tween(180))
                        ) togetherWith (
                        slideOutHorizontally(tween(200)) { width -> -direction * width / 6 } +
                            fadeOut(tween(140))
                        )
                },
                label = "setupStep",
                modifier = Modifier.weight(1f),
            ) { current ->
                Column(
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Spacer(Modifier.height(20.dp))
                    Stage(step = current)
                    Spacer(Modifier.height(22.dp))
                    Text(
                        current.title,
                        style = PebbleType.title,
                        color = pal.ink,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        current.body,
                        style = PebbleType.body,
                        color = pal.muted,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(22.dp))
                    when (current) {
                        SetupStep.WELCOME -> WelcomeFacts()
                        SetupStep.HOST -> HostChoice()
                        SetupStep.DOWNLOADS -> DownloadChoice()
                        SetupStep.DEVELOPER -> DeveloperStep()
                        SetupStep.READY -> ReadyCard()
                    }
                    Spacer(Modifier.height(20.dp))
                }
            }

            // Both actions on one line, at the foot, where a thumb already is: Back is a narrow
            // pill beside the one the page is asking for, rather than a second full-width row.
            Row(
                Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = PebbleDim.gutter)
                    .padding(bottom = 18.dp, top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (index > 0) {
                    PebbleSecondaryButton(
                        text = "Back",
                        icon = PebbleIcons.ArrowBackIosNew,
                        onClick = { index -= 1 },
                        modifier = Modifier.weight(0.38f),
                    )
                }
                PebblePrimaryButton(
                    text = if (last) "Start" else "Continue",
                    icon = if (last) PebbleIcons.Check else PebbleIcons.ArrowForward,
                    onClick = {
                        if (last) {
                            Prefs.setupDone = true
                            onDone()
                        } else {
                            index += 1
                        }
                    },
                    modifier = Modifier.weight(if (index > 0) 0.62f else 1f),
                )
            }
        }
    }
}

/**
 * Two large cookies behind the page, turning slowly.
 *
 * Without it the setup reads as a settings list on a flat field; with it the page has a room. They
 * are drawn, not drawn over: the content sits on top and nothing is dimmed.
 */
@Composable
private fun SetupBackdrop(step: Int) {
    val pal = pebble
    val spin = rememberInfiniteTransition(label = "setupBackdrop")
    val turn by spin.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(90_000, easing = LinearEasing)),
        label = "setupTurn",
    )
    val shapeProgress = 0.5f + 0.5f * (step.toFloat() / (SetupStep.entries.size - 1).toFloat())
    Canvas(Modifier.fillMaxSize()) {
        val path = Path()
        Cookies.morph.toPath(shapeProgress, path)
        val big = size.minDimension * 0.95f
        withTransform({
            translate(size.width - big * 0.45f, -big * 0.30f)
            rotate(turn, pivot = Offset(big / 2f, big / 2f))
            scale(big, big, pivot = Offset.Zero)
        }) {
            drawPath(path, pal.soft.copy(alpha = 0.55f))
        }
        val small = size.minDimension * 0.7f
        withTransform({
            translate(-small * 0.30f, size.height * 0.58f)
            rotate(-turn * 0.6f, pivot = Offset(small / 2f, small / 2f))
            scale(small, small, pivot = Offset.Zero)
        }) {
            drawPath(path, pal.soft.copy(alpha = 0.40f))
        }
    }
}

/** The person who wrote it, with the two doors into their world. */
@Composable
private fun DeveloperStep() {
    val pal = pebble
    val uri = LocalUriHandler.current
    PebbleCard {
        Column(Modifier.padding(PebbleDim.cardPad)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(
                    painter = painterResource(R.drawable.dev_avatar),
                    contentDescription = Developer.NAME,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(54.dp).clip(CircleShape),
                )
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(Developer.NAME, style = PebbleType.row, color = pal.ink, maxLines = 1)
                    Text(
                        Developer.ROLE,
                        style = PebbleType.caption,
                        color = pal.muted,
                        maxLines = 2,
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Text(
                "Uplixa is published on GitHub, announced on Telegram, and updated the same way. " +
                    "No account is needed for any of it.",
                style = PebbleType.body,
                color = pal.muted,
            )
            Spacer(Modifier.height(16.dp))
            // Both of the developer's Telegram rooms: the channel the app is announced on, and the
            // group that was here first and still answers questions.
            ChannelRow(
                handle = Developer.CHANNEL,
                fallback = "@${Developer.CHANNEL}",
                onOpen = { runCatching { uri.openUri(Developer.CHANNEL_URL) } },
            )
            Spacer(Modifier.height(10.dp))
            ChannelRow(
                handle = Developer.GROUP,
                fallback = "@${Developer.GROUP}",
                onOpen = { runCatching { uri.openUri(Developer.GROUP_URL) } },
            )
            Spacer(Modifier.height(10.dp))
            RepoRow(onOpen = { runCatching { uri.openUri(Developer.GITHUB) } })
            Spacer(Modifier.height(12.dp))
            Text(
                "Owned by ${Developer.OWNER} · ${Developer.LICENSE}",
                style = PebbleType.caption,
                color = pal.muted,
            )
        }
    }
}

/**
 * The Telegram channel, read from Telegram: its own picture, its own name, its member count.
 *
 * Falls back to the handle while the page is on its way — the handle never needs the network.
 */
@Composable
private fun ChannelRow(
    handle: String,
    fallback: String,
    onOpen: () -> Unit,
) {
    val pal = pebble
    var info by remember(handle) { mutableStateOf(TelegramDirectory.cached(handle)) }
    LaunchedEffect(handle) { info = TelegramDirectory.fetch(handle) }

    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(PebbleDim.panel))
            .background(pal.chip)
            .clickable(onClick = onOpen)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RemoteAvatar(url = info?.photoUrl, size = 38.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                info?.title ?: fallback,
                style = PebbleType.row,
                color = pal.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                info?.members ?: "@$handle on Telegram",
                style = PebbleType.caption,
                color = pal.muted,
                maxLines = 1,
            )
        }
        Icon(PebbleIcons.ArrowForward, null, tint = pal.muted, modifier = Modifier.size(18.dp))
    }
}

/** The repository, read from GitHub: the owner's picture and the star count. */
@Composable
private fun RepoRow(onOpen: () -> Unit) {
    val pal = pebble
    var repo by remember { mutableStateOf<RepoInfo?>(null) }
    LaunchedEffect(Unit) { repo = GitHubRepo.fetch() }

    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(PebbleDim.panel))
            .background(pal.chip)
            .clickable(onClick = onOpen)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RemoteAvatar(url = repo?.avatarUrl, size = 38.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                "github.com/${repo?.owner ?: "SwitchToWork"}/Uplixa",
                style = PebbleType.caption,
                color = pal.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                if (repo == null) "Reading the repository…" else "${repo!!.stars} star(s) · ${repo!!.forks} fork(s)",
                style = PebbleType.caption,
                color = pal.muted,
                maxLines = 1,
            )
        }
        if (repo != null) {
            PebbleBadge("★ ${repo!!.stars}")
        } else {
            Icon(PebbleIcons.ArrowForward, null, tint = pal.muted, modifier = Modifier.size(18.dp))
        }
    }
}

/** A picture from the network, kept in the same memory as the About page's. */
@Composable
private fun RemoteAvatar(
    url: String?,
    size: androidx.compose.ui.unit.Dp,
) {
    val pal = pebble
    val bitmap by produceState<ImageBitmap?>(
        initialValue = url?.let { ImageMemory.get(it) },
        url,
    ) {
        if (value != null) return@produceState
        val loaded =
            withContext(Dispatchers.IO) {
                url?.let { link ->
                    runCatching {
                        URL(link).openStream().use { stream ->
                            BitmapFactory.decodeStream(stream)?.asImageBitmap()
                        }
                    }.getOrNull()
                }
            }
        if (loaded != null && url != null) ImageMemory.put(url, loaded)
        value = loaded
    }
    Box(
        Modifier
            .size(size)
            .clip(CircleShape)
            .background(pal.seg),
        contentAlignment = Alignment.Center,
    ) {
        val image = bitmap
        if (image != null) {
            Image(
                bitmap = image,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Icon(PebbleIcons.ChatBubble, null, tint = pal.accentDeep, modifier = Modifier.size(size * 0.45f))
        }
    }
}

/** The hero: the mark in its cookie, with three satellites popping in around it. */
@Composable
private fun Stage(step: SetupStep) {
    val pal = pebble
    Box(
        Modifier
            .fillMaxWidth()
            .height(196.dp),
        contentAlignment = Alignment.Center,
    ) {
        val heroIcon =
            when (step) {
                SetupStep.WELCOME -> PebbleIcons.CloudUpload
                SetupStep.HOST -> PebbleIcons.CloudDone
                SetupStep.DOWNLOADS -> PebbleIcons.Download
                SetupStep.DEVELOPER -> PebbleIcons.Person
                SetupStep.READY -> PebbleIcons.Check
            }
        // The cookie fills out as the pages go by: a circle at the start, the full nine lobes by the
        // end. It is the same shape, arriving.
        val shape =
            0.55f +
                0.45f * (SetupStep.entries.indexOf(step).toFloat() / (SetupStep.entries.size - 1).toFloat())
        if (step == SetupStep.DEVELOPER) {
            // The centre of the stage is the person the page is about, not a glyph standing in.
            CookieTile(
                size = 96.dp,
                color = pal.accent,
                tint = pal.onAccent,
                shapeProgress = shape,
            ) {
                Image(
                    painter = painterResource(R.drawable.dev_avatar),
                    contentDescription = Developer.NAME,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        } else {
            CookieTile(
                icon = heroIcon,
                size = 96.dp,
                color = pal.accent,
                tint = pal.onAccent,
                iconSize = 44.dp,
                shapeProgress = shape,
            )
        }
        PebblePopIn(index = 1, modifier = Modifier.offset(x = (-104).dp, y = (-54).dp)) {
            CookieTile(
                icon = PebbleIcons.Link,
                size = 52.dp,
                color = pal.soft,
                tint = pal.accentDeep,
                iconSize = 22.dp,
            )
        }
        PebblePopIn(index = 2, modifier = Modifier.offset(x = 108.dp, y = (-58).dp)) {
            CookieTile(
                icon = PebbleIcons.Share,
                size = 44.dp,
                color = pal.soft,
                tint = pal.accentDeep,
                iconSize = 20.dp,
            )
        }
        PebblePopIn(index = 3, modifier = Modifier.offset(x = 104.dp, y = 58.dp)) {
            CookieTile(
                icon = PebbleIcons.Storage,
                size = 56.dp,
                color = pal.soft,
                tint = pal.accentDeep,
                iconSize = 24.dp,
            )
        }
    }
}

@Composable
private fun WelcomeFacts() {
    val pal = pebble
    PebbleCard {
        Column(Modifier.padding(PebbleDim.cardPad)) {
            listOf(
                "Twelve hosts" to "From GoFile's no fixed limit to file.io's 2 GB.",
                "Links that last" to "The link is copied the moment an upload lands.",
                "Nothing hidden" to "No account, no tracking, no store listing.",
            ).forEachIndexed { i, (title, body) ->
                if (i > 0) Spacer(Modifier.height(12.dp))
                Text(title, style = PebbleType.row, color = pal.ink)
                Text(body, style = PebbleType.body, color = pal.muted)
            }
        }
    }
}

@Composable
private fun HostChoice() {
    val pal = pebble
    val chosen = Prefs.provider
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Providers.groups.forEach { (category, hosts) ->
            Text(category, style = PebbleType.label, color = pal.muted, modifier = Modifier.padding(top = 6.dp))
            hosts.forEach { host ->
                val on = host.id == chosen
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(PebbleDim.panel))
                        .background(if (on) pal.soft else pal.card)
                        .clickable { Prefs.provider = host.id }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier
                            .size(20.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (on) pal.accent else pal.seg),
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(host.name, style = PebbleType.row, color = pal.ink, maxLines = 1)
                        Text(
                            host.limit,
                            style = PebbleType.body,
                            color = pal.muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DownloadChoice() {
    val pal = pebble
    val parts = listOf(1, 4, 8, 16)
    val concurrent = listOf(1, 2, 3, 5)
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        PebbleCard {
            Column(Modifier.padding(PebbleDim.cardPad)) {
                Text("Parts per file", style = PebbleType.row, color = pal.ink)
                Spacer(Modifier.height(10.dp))
                PebbleSegmented(
                    options = parts.map { if (it == 1) "1 (off)" else "$it" },
                    selected = parts.indexOf(Prefs.parts).coerceAtLeast(0),
                    onSelect = { Prefs.parts = parts[it] },
                )
                Spacer(Modifier.height(14.dp))
                Text("Downloads at once", style = PebbleType.row, color = pal.ink)
                Spacer(Modifier.height(10.dp))
                PebbleSegmented(
                    options = concurrent.map { "$it" },
                    selected = concurrent.indexOf(Prefs.concurrent).coerceAtLeast(0),
                    onSelect = { Prefs.concurrent = concurrent[it] },
                )
            }
            PebbleToggleRow(
                icon = PebbleIcons.Wifi,
                title = "Wi-Fi only",
                subtitle = "Refuses to download over mobile data.",
                checked = Prefs.wifiOnly,
                onCheckedChange = { Prefs.wifiOnly = it },
            )
        }
    }
}

@Composable
private fun ReadyCard() {
    val pal = pebble
    PebbleCard {
        Column(Modifier.padding(PebbleDim.cardPad)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CookieTile(
                    icon = PebbleIcons.CloudUpload,
                    size = 44.dp,
                    color = pal.soft,
                    tint = pal.accentDeep,
                    iconSize = 20.dp,
                )
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Share into Uplixa", style = PebbleType.row, color = pal.ink)
                    Text(
                        "From Gallery, Files or any app's share sheet.",
                        style = PebbleType.body,
                        color = pal.muted,
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PebbleBadge("v${BuildConfig.VERSION_NAME}")
                PebbleBadge("${Providers.all.size} hosts")
                PebbleBadge("No account")
            }
        }
    }
}
