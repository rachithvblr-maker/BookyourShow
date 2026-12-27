package com.doomsday.launcher.charging

import android.service.dreams.DreamService

/** The same show as an Android screen saver, for while the phone sits on charge. */
class ChargingDream : DreamService() {
    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        isInteractive = false
        isFullscreen = true
        isScreenBright = false
        setContentView(ChargingView(this))
    }
}
