package com.uplixam3e.ui.pebble

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import kotlin.math.abs

/**
 * Whether the floating bar is showing.
 *
 * The bar is chrome, and chrome that never moves is chrome that eats a strip of a small screen. So
 * it follows the reading: scrolling down hides it, scrolling up brings it back, and it always comes
 * back when the page does — a new tab, a new section, the top of a list.
 *
 * Direction is accumulated rather than decided per frame: a finger wobbles, and a bar that flickers
 * on every wobble is worse than one that never hides.
 */
@Stable
class NavScrollState {
    var visible by mutableStateOf(true)
        private set

    private var travelled by mutableFloatStateOf(0f)

    /** [delta] is a scroll in pixels: positive is downwards, the way content moves up. */
    fun report(delta: Float) {
        if (delta == 0f) return
        // A change of direction starts the count again, so a slow drag up is not cancelled by the
        // leftover distance from a fast flick down.
        if ((travelled > 0f && delta < 0f) || (travelled < 0f && delta > 0f)) travelled = 0f
        travelled += delta
        if (travelled > HIDE_AFTER && visible) {
            visible = false
            travelled = 0f
        } else if (travelled < -SHOW_AFTER && !visible) {
            visible = true
            travelled = 0f
        }
        if (abs(travelled) > MAX_TRAVEL) travelled = 0f
    }

    /** Shows the bar and forgets the last gesture — for a tab change, or a page that opens. */
    fun reset() {
        visible = true
        travelled = 0f
    }

    private companion object {
        const val HIDE_AFTER = 120f
        const val SHOW_AFTER = 64f
        const val MAX_TRAVEL = 600f
    }
}

/** Feeds every drag on a scrollable under it into [state]. */
@Composable
fun Modifier.navScrollReporter(state: NavScrollState): Modifier {
    val connection =
        object : NestedScrollConnection {
            override fun onPreScroll(
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                if (source == NestedScrollSource.UserInput) state.report(available.y)
                return Offset.Zero
            }
        }
    return this.nestedScroll(connection)
}
