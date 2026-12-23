package com.uplixam3e.core

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * The three settings that decide how the app looks, as one value.
 *
 * They are a single flow rather than three getters because Compose only redraws what it can observe:
 * a plain `SharedPreferences` getter changes without telling anyone, which is exactly how a palette
 * picker ends up doing nothing. One snapshot, one recomposition, no doubt.
 */
data class Look(
    val palette: String,
    val mode: String,
    val accent: String,
)

/**
 * The settings store, shared by the app and the transfer service.
 *
 * Every write bumps [version], a counter the screens collect: Compose then redraws the page that
 * asked, without each setting needing its own flow or the store needing to know who is looking.
 */
object Prefs {
    private lateinit var sp: SharedPreferences

    private val _version = MutableStateFlow(0)
    val version: StateFlow<Int> = _version

    private val _look = MutableStateFlow(Look("sage", "system", "palette"))
    val look: StateFlow<Look> = _look

    fun init(context: Context) {
        if (!::sp.isInitialized) {
            sp = context.applicationContext.getSharedPreferences(NAME, Context.MODE_PRIVATE)
            _look.value = Look(palette, themeMode, accent)
        }
    }

    private const val NAME = "uplixa_m3e"

    private fun bump() {
        _version.value = _version.value + 1
    }

    /** The raw store, for the two places that keep their own keys (drive tokens, the link list). */
    fun raw(): SharedPreferences = sp

    /* ------------------------------------------------------------------ look */

    var palette: String
        get() = sp.getString("palette", "sage") ?: "sage"
        set(value) {
            sp.edit().putString("palette", value).apply()
            _look.value = _look.value.copy(palette = value)
            bump()
        }

    var themeMode: String
        get() = sp.getString("theme", "system") ?: "system"
        set(value) {
            sp.edit().putString("theme", value).apply()
            _look.value = _look.value.copy(mode = value)
            bump()
        }

    var accent: String
        get() = sp.getString("accent", "palette") ?: "palette"
        set(value) {
            sp.edit().putString("accent", value).apply()
            _look.value = _look.value.copy(accent = value)
            bump()
        }

    /* --------------------------------------------------------------- uploads */

    /** The host new uploads go to. */
    var provider: String
        get() = sp.getString("provider", "gofile") ?: "gofile"
        set(value) {
            sp.edit().putString("provider", value).apply()
            bump()
        }

    /** The API key the chosen host needs, or the GoFile account token. */
    var token: String
        get() = sp.getString("token", "") ?: ""
        set(value) {
            sp.edit().putString("token", value).apply()
            bump()
        }

    /* ------------------------------------------------------- the build server */

    /**
     * A Linux build server, for people who compile a ROM and want the finished zip on a host.
     *
     * The password is kept in the app's private preferences — readable only by this app on an
     * unrooted phone — because there is nowhere else to keep it: the app has no account and no
     * server of its own. The screen says so where the field is.
     */
    var sshHost: String
        get() = sp.getString("sshHost", "") ?: ""
        set(value) {
            sp.edit().putString("sshHost", value.trim()).apply()
            bump()
        }

    var sshPort: Int
        get() = sp.getInt("sshPort", 22)
        set(value) {
            sp.edit().putInt("sshPort", value).apply()
            bump()
        }

    var sshUser: String
        get() = sp.getString("sshUser", "") ?: ""
        set(value) {
            sp.edit().putString("sshUser", value.trim()).apply()
            bump()
        }

    var sshPassword: String
        get() = sp.getString("sshPassword", "") ?: ""
        set(value) {
            sp.edit().putString("sshPassword", value).apply()
            bump()
        }

    /** The folder the build writes into, e.g. `~/android/out/target/product/veux`. */
    var sshDir: String
        get() = sp.getString("sshDir", "out/target/product") ?: "out/target/product"
        set(value) {
            sp.edit().putString("sshDir", value.trim()).apply()
            bump()
        }

    /** Upload a finished build to the chosen host without being asked. */
    var sshAutoUpload: Boolean
        get() = sp.getBoolean("sshAutoUpload", true)
        set(value) {
            sp.edit().putBoolean("sshAutoUpload", value).apply()
            bump()
        }

    /** The user's own server, for the "My server" host. */
    var server: String
        get() = sp.getString("server", "") ?: ""
        set(value) {
            sp.edit().putString("server", value).apply()
            bump()
        }

    /**
     * Where the host strip sits in the share panel: at the top, or at the foot under the buttons.
     *
     * "bottom" is the default because the panel is used one-handed: the thumb is already there.
     */
    var panelHostsBottom: Boolean
        get() = sp.getBoolean("panelHostsBottom", true)
        set(value) {
            sp.edit().putBoolean("panelHostsBottom", value).apply()
            bump()
        }

    /** The order the hosts are shown in, as a comma-separated list of ids. Empty means catalogue order. */
    var hostOrder: String
        get() = sp.getString("hostOrder", "") ?: ""
        set(value) {
            sp.edit().putString("hostOrder", value).apply()
            bump()
        }

    /** Whether the setup pages have been through once. */
    var setupDone: Boolean
        get() = sp.getBoolean("setupDone", false)
        set(value) {
            sp.edit().putBoolean("setupDone", value).apply()
            bump()
        }

    /** Which launcher icon room is in force. */
    var iconStyle: String
        get() = sp.getString("iconStyle", "light") ?: "light"
        set(value) {
            sp.edit().putString("iconStyle", value).apply()
            bump()
        }

    /** The build whose notes have been read, so a new build can announce itself once. */
    var lastSeenWhatsNew: String
        get() = sp.getString("lastSeenWhatsNew", "") ?: ""
        set(value) {
            sp.edit().putString("lastSeenWhatsNew", value).apply()
            bump()
        }

    /** When the update check last ran, for the line under it. */
    var lastUpdateCheck: Long
        get() = sp.getLong("lastUpdateCheck", 0L)
        set(value) {
            sp.edit().putLong("lastUpdateCheck", value).apply()
            bump()
        }

    /** Copy a finished upload's link to the clipboard without being asked. */
    var autoCopy: Boolean
        get() = sp.getBoolean("autoCopy", true)
        set(value) {
            sp.edit().putBoolean("autoCopy", value).apply()
            bump()
        }

    /* ------------------------------------------------------------- downloads */

    /** Connections per file. One disables segmented downloading. */
    var parts: Int
        get() = sp.getInt("parts", 1).coerceIn(1, 16)
        set(value) {
            sp.edit().putInt("parts", value.coerceIn(1, 16)).apply()
            bump()
        }

    /** Files downloading at the same time. */
    var concurrent: Int
        get() = sp.getInt("concurrent", 1).coerceIn(1, 5)
        set(value) {
            sp.edit().putInt("concurrent", value.coerceIn(1, 5)).apply()
            bump()
        }

    /** Refuse to download over mobile data. */
    var wifiOnly: Boolean
        get() = sp.getBoolean("wifiOnly", false)
        set(value) {
            sp.edit().putBoolean("wifiOnly", value).apply()
            bump()
        }

    /** Cap in KB/s shared by every part of every download. Zero is unlimited. */
    var speedKb: Int
        get() = sp.getInt("speedKb", 0).coerceAtLeast(0)
        set(value) {
            sp.edit().putInt("speedKb", value.coerceAtLeast(0)).apply()
            bump()
        }

    /** Verify a finished download with SHA-256. */
    var checksum: Boolean
        get() = sp.getBoolean("checksum", false)
        set(value) {
            sp.edit().putBoolean("checksum", value).apply()
            bump()
        }

    /** Start downloading as soon as a link opens the app. */
    var autoLink: Boolean
        get() = sp.getBoolean("autoLink", true)
        set(value) {
            sp.edit().putBoolean("autoLink", value).apply()
            bump()
        }
}
