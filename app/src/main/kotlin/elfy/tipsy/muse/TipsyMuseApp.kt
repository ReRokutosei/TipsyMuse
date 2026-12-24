package elfy.tipsy.muse

import android.app.Application
import elfy.tipsy.muse.rotation.RotationScheduler

class TipsyMuseApp : Application() {
    override fun onCreate() {
        super.onCreate()
        RotationScheduler.sync(this)
    }
}
