package com.uplixam3e.core

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager

/**
 * The launcher icon's six rooms.
 *
 * Each one is an `<activity-alias>` in the manifest with its own icon, exactly as Pebble does
 * it: Android will not let an app change its own icon at runtime, but it will let it enable one
 * launcher entry and disable the others. The glyph is the same drawing in all six — only the field
 * behind it changes, so the icon on the home screen can match the palette in use.
 */
enum class LauncherIcon(
    val key: String,
    val label: String,
    val alias: String,
    val field: String,
    /** True when the field is dark and the glyph has to be drawn in cream. */
    val lightGlyph: Boolean = false,
) {
    LIGHT("light", "Light", "IconLight", "#A8C97D"),
    SNOW("snow", "Snow", "IconSnow", "#F2F5EA"),
    VIVID("vivid", "Vivid", "IconVivid", "#4C6B2F", lightGlyph = true),
    CARBON("carbon", "Carbon", "IconCarbon", "#272B23", lightGlyph = true),
    MIDNIGHT("midnight", "Midnight", "IconMidnight", "#10131A", lightGlyph = true),
    BLACK("black", "Black", "IconBlack", "#000000", lightGlyph = true),
    ;

    companion object {
        fun fromKey(key: String?): LauncherIcon = entries.firstOrNull { it.key == key } ?: LIGHT
    }
}

/**
 * Switches the launcher icon to [icon].
 *
 * The alias being turned off is the one the launcher is holding, so the change lands after the
 * launcher next reads its entries — the app itself is not restarted (`DONT_KILL_APP`), and the
 * chosen key is stored so the picker can show what is in force.
 */
fun applyLauncherIcon(
    context: Context,
    icon: LauncherIcon,
): Boolean {
    val manager = context.packageManager
    val packageName = context.packageName
    var ok = true
    LauncherIcon.entries.forEach { candidate ->
        val component = ComponentName(packageName, "$packageName.${candidate.alias}")
        val state =
            if (candidate == icon) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            } else {
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            }
        val result =
            runCatching {
                manager.setComponentEnabledSetting(component, state, PackageManager.DONT_KILL_APP)
            }
        if (result.isFailure) {
            ok = false
            Logs.add("icon", "could not set ${candidate.alias}: ${result.exceptionOrNull()?.message}")
        }
    }
    if (ok) {
        Prefs.iconStyle = icon.key
        Logs.add("icon", "launcher icon -> ${icon.label}")
    }
    return ok
}
