package com.uplixam3e.net

import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import com.uplixam3e.core.Logs

/** Copies a link from a notification's own action, so the app need not be opened to get it. */
class CopyLinkReceiver : BroadcastReceiver() {
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        val url = intent.getStringExtra("url") ?: return
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        clipboard.setPrimaryClip(ClipData.newPlainText("Uplixa link", url))
        Logs.add("clip", "copied from notification: $url")
    }
}
