package com.uplixam3e.core

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * The activity log: what the app tried, against which host, and what came back.
 *
 * A transfer that fails has to be explainable from inside the app — a user cannot attach a debugger
 * to their phone. Every attempt writes one line here, and Settings → Activity shows them, copyable.
 */
object Logs {
    private const val LIMIT = 400

    private val _lines = MutableStateFlow<List<String>>(emptyList())
    val lines: StateFlow<List<String>> = _lines

    private val stamp = SimpleDateFormat("HH:mm:ss", Locale.US)

    fun add(
        tag: String,
        message: String,
    ) {
        val line = "${stamp.format(Date())}  $tag  $message"
        val next = _lines.value + line
        _lines.value = if (next.size > LIMIT) next.takeLast(LIMIT) else next
    }

    fun clear() {
        _lines.value = emptyList()
    }

    fun text(): String = _lines.value.joinToString("\n")

    /** The first [max] characters of a reply body, on one line, for a log that has to stay readable. */
    fun snippet(
        body: String?,
        max: Int = 160,
    ): String {
        val clean = (body ?: "").replace(Regex("\\s+"), " ").trim()
        return if (clean.length <= max) clean else clean.take(max) + "…"
    }
}
