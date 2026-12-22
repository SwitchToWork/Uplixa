package com.uplixam3e

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.core.view.WindowCompat
import com.uplixam3e.core.Logs
import com.uplixam3e.ui.UplixaRoot

/**
 * The app's one screen host, and the launcher entry.
 *
 * It no longer receives shares or links: those open the share panel ([com.uplixam3e.ui.panel.PanelActivity])
 * as a sheet over the app the user was in, which is what the original Uplixa did and what makes the
 * share sheet feel like one tap rather than a jump into another app.
 */
class MainActivity : ComponentActivity() {
    private val askNotifications =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            Logs.add("app", if (granted) "notifications allowed" else "notifications refused")
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        setContent {
            LaunchedEffect(Unit) { Logs.add("app", "Uplixa M3e opened") }
            UplixaRoot()
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            askNotifications.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}
