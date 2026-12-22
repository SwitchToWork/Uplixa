package com.uplixam3e.ui.pebble

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Whether a panel, sheet or picker is open over the page.
 *
 * The floating nav bar belongs to the page, not to what is on top of it: a sheet that opens over the
 * app must not leave the tabs sitting across its middle. So the bar asks this, and slides out of the
 * way while anything is open — and slides back when it closes.
 *
 * A count rather than a flag, because one panel can open another (a picker inside a sheet), and the
 * bar must not come back until the last of them has gone.
 */
@Stable
class OverlayState {
    var open by mutableStateOf(false)
        private set

    private var depth by mutableIntStateOf(0)

    fun push() {
        depth += 1
        open = true
    }

    fun pop() {
        depth = (depth - 1).coerceAtLeast(0)
        open = depth > 0
    }
}

val LocalOverlayState = staticCompositionLocalOf { OverlayState() }

/** Registers this composition as an open overlay for as long as it is on screen. */
@Composable
fun OverlayScope() {
    val state = LocalOverlayState.current
    DisposableEffect(Unit) {
        state.push()
        onDispose { state.pop() }
    }
}
