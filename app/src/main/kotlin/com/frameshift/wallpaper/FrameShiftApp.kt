package com.frameshift.wallpaper

import android.app.Application
import com.frameshift.wallpaper.rotation.RotationScheduler

class FrameShiftApp : Application() {
    override fun onCreate() {
        super.onCreate()
        RotationScheduler.sync(this)
    }
}
