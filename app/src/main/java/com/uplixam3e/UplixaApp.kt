package com.uplixam3e

import android.app.Application
import com.uplixam3e.core.LinkStore
import com.uplixam3e.core.Logs
import com.uplixam3e.core.Prefs
import com.uplixam3e.engine.UploadEngine
import com.uplixam3e.net.Downloads
import com.uplixam3e.net.Notifier
import com.uplixam3e.service.TransferService

/**
 * Wires the process up once: the settings store, the link history, both engines, and the rule that
 * the transfer service runs exactly as long as something is moving.
 */
class UplixaApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Prefs.init(this)
        LinkStore.load()
        Downloads.init(this)
        UploadEngine.init(this)
        Notifier.ensureChannels(this)

        val keepAlive: () -> Unit = {
            if (UploadEngine.hasActive() || Downloads.hasActive()) {
                TransferService.start(this)
                TransferService.refresh(this)
            } else {
                TransferService.stop(this)
            }
        }
        UploadEngine.onActivityChanged = keepAlive
        Downloads.onActivityChanged = keepAlive
        Logs.add("app", "Uplixa M3e started")
    }
}
