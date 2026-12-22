package com.uplixam3e.core

/**
 * Who made this, and where to find them.
 *
 * One place, because these strings appear on two pages — About and Developer — and a handle that
 * says two different things on two screens is a handle nobody trusts. It is also what the "Copy
 * details" button copies, so what a user pastes into a chat is exactly what the app shows.
 */
object Developer {
    const val APP = "Uplixa M3e"
    const val NAME = "BonkerUnkil (Bonki)"
    const val ROLE = "Age 20 · Prompt Engineering · Android Debugging · UI/UX Designer"
    const val OWNER = "MockUpToAlive"

    /** The channel the app is announced on. */
    const val CHANNEL = "MockUpToAlive"
    const val CHANNEL_URL = "https://t.me/MockUpToAlive"

    /** The group that was here first, kept for support. */
    const val GROUP = "WorkFluentlySupport"
    const val GROUP_URL = "https://t.me/WorkFluentlySupport"

    const val GITHUB = "https://github.com/SwitchToWork/Uplixa"
    const val WEBSITE = "https://github.com/SwitchToWork/Uplixa"
    const val WEBSITE_LABEL = "github.com/SwitchToWork/Uplixa"
    const val LICENSE = "GNU GPL v3"
    const val LICENSE_URL = "https://github.com/SwitchToWork/Uplixa/blob/uplixa-m3e/LICENSE"

    /** What the app is built with, said plainly. */
    val stack: List<Pair<String, String>> =
        listOf(
            "Language" to "Kotlin",
            "Interface" to "Jetpack Compose",
            "Design" to "PebbleTube's design language",
            "Typeface" to "OneGit Sans",
            "Icons" to "Material Symbols Rounded",
            "Networking" to "HttpURLConnection — no SDKs",
        )

    /** Everything above, as one block of text for a chat or a bug report. */
    fun details(): String =
        buildString {
            appendLine("$APP — developer details")
            appendLine("Creator: $NAME")
            appendLine("Role: $ROLE")
            appendLine("Owned by: $OWNER")
            appendLine("Telegram channel: @$CHANNEL — $CHANNEL_URL")
            appendLine("Support group: @$GROUP — $GROUP_URL")
            appendLine("GitHub: $GITHUB")
            appendLine("Licence: $LICENSE")
        }
}
