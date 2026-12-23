package com.uplixam3e.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.uplixam3e.core.Fmt
import com.uplixam3e.core.LinkStore
import com.uplixam3e.core.SavedLink
import com.uplixam3e.net.Providers
import com.uplixam3e.ui.pebble.PebbleCard
import com.uplixam3e.ui.pebble.PebbleDialog
import com.uplixam3e.ui.pebble.PebbleDim
import com.uplixam3e.ui.pebble.PebbleEmptyState
import com.uplixam3e.ui.pebble.PebbleIcons
import com.uplixam3e.ui.pebble.PebblePill
import com.uplixam3e.ui.pebble.PebblePopIn
import com.uplixam3e.ui.pebble.PebbleRoundButton
import com.uplixam3e.ui.pebble.PebbleTextField
import com.uplixam3e.ui.pebble.PebbleTopBar
import com.uplixam3e.ui.pebble.ToastTone
import com.uplixam3e.ui.theme.PebbleType
import com.uplixam3e.ui.theme.pebble

/**
 * The Links page: every link the app has made, newest first.
 *
 * This is the page the app exists for after the upload — the link is the thing the user came for,
 * so it is one tap to copy, one to share, and never more than a row away.
 */
@Composable
fun LinksScreen(toast: (String, ToastTone) -> Unit) {
    val context = LocalContext.current
    val links by LinkStore.links.collectAsStateWithLifecycle()
    var query by remember { mutableStateOf("") }
    var confirmClear by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<SavedLink?>(null) }

    val shown =
        remember(links, query) {
            if (query.isBlank()) {
                links
            } else {
                links.filter {
                    it.name.contains(query, ignoreCase = true) ||
                        it.url.contains(query, ignoreCase = true) ||
                        Providers.nameOf(it.provider).contains(query, ignoreCase = true)
                }
            }
        }

    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(bottom = PebbleDim.navClearance),
    ) {
        item {
            PebbleTopBar(
                eyebrow = if (links.isEmpty()) "Nothing yet" else "${links.size} links",
                title = "Links",
                actions = {
                    if (links.isNotEmpty()) {
                        PebbleRoundButton(
                            icon = PebbleIcons.Trash,
                            description = "Clear the history",
                            onClick = { confirmClear = true },
                            iconSize = 20.dp,
                        )
                    }
                },
            )
        }

        item {
            Column(Modifier.padding(horizontal = PebbleDim.gutter)) {
                PebbleTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = "Search name, host or link",
                    leading = PebbleIcons.Search,
                )
                Spacer(Modifier.height(14.dp))
            }
        }

        if (shown.isEmpty()) {
            item {
                PebbleEmptyState(
                    icon = PebbleIcons.Link,
                    title = if (links.isEmpty()) "No links yet" else "Nothing matches",
                    body =
                        if (links.isEmpty()) {
                            "Upload something and its link lands here, ready to copy or share again."
                        } else {
                            "No link in the history matches \"$query\"."
                        },
                    modifier = Modifier.padding(horizontal = PebbleDim.gutter),
                )
            }
        } else {
            itemsIndexed(shown, key = { _, link -> link.id }) { index, link ->
                Box(Modifier.padding(horizontal = PebbleDim.gutter, vertical = 5.dp)) {
                    PebblePopIn(index = index) {
                    LinkCard(
                        link = link,
                        onCopy = {
                            copyLink(context, link.url)
                            toast("Link copied", ToastTone.Ok)
                        },
                        onShare = { shareLink(context, link.url, link.name) },
                        onOpen = { openLink(context, link.url) },
                        onDelete = { pendingDelete = link },
                    )
                    }
                }
            }
        }
    }

    if (confirmClear) {
        PebbleDialog(
            title = "Clear the history?",
            body = "Every link in this list is forgotten. The files themselves stay on the hosts.",
            confirmText = "Clear",
            destructive = true,
            onConfirm = {
                LinkStore.clear()
                confirmClear = false
                toast("History cleared", ToastTone.Plain)
            },
            onDismiss = { confirmClear = false },
        )
    }

    pendingDelete?.let { link ->
        PebbleDialog(
            title = "Forget this link?",
            body = link.name,
            confirmText = "Forget",
            destructive = true,
            onConfirm = {
                LinkStore.remove(link.id)
                pendingDelete = null
            },
            onDismiss = { pendingDelete = null },
        )
    }
}

@Composable
private fun LinkCard(
    link: SavedLink,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onOpen: () -> Unit,
    onDelete: () -> Unit,
) {
    val pal = pebble
    PebbleCard {
        Column(Modifier.padding(horizontal = PebbleDim.cardPad, vertical = 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                KindTile(Fmt.kindOf(link.name, ""))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        link.name,
                        style = PebbleType.row,
                        color = pal.ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        "${Providers.nameOf(link.provider)} · ${Fmt.size(link.size)} · ${Fmt.ago(link.at)}",
                        style = PebbleType.body,
                        color = pal.muted,
                        maxLines = 1,
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                link.url,
                style = PebbleType.caption,
                color = pal.accentDeep,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(12.dp))
            // Four actions on one line, each given a share of the width. Before this they were
            // content-sized, so the fourth ran out of room and its label collapsed to a bare glyph.
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PebblePill(
                    text = "Copy",
                    onClick = onCopy,
                    selected = true,
                    icon = PebbleIcons.ContentCopy,
                    modifier = Modifier.weight(1.15f),
                )
                PebblePill("Share", onClick = onShare, modifier = Modifier.weight(1f))
                PebblePill("Open", onClick = onOpen, modifier = Modifier.weight(0.95f))
                PebblePill("Forget", onClick = onDelete, modifier = Modifier.weight(1.1f))
            }
        }
    }
}

private fun copyLink(
    context: Context,
    url: String,
) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText("Uplixa link", url))
}

private fun shareLink(
    context: Context,
    url: String,
    name: String,
) {
    val intent =
        Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, url)
            putExtra(Intent.EXTRA_SUBJECT, name)
        }
    context.startActivity(Intent.createChooser(intent, "Share link"))
}

private fun openLink(
    context: Context,
    url: String,
) {
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url)))
    }
}
