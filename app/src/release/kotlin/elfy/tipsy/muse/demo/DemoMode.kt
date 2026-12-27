package elfy.tipsy.muse.demo

import android.content.Context
import android.content.Intent
import elfy.tipsy.muse.data.WallRepository
import java.io.File

enum class DemoScene {
    LIBRARY,
    CAROUSEL,
    ROTATION,
    EDITOR,
    SETTINGS,
}

data class DemoRequest(
    val scene: DemoScene = DemoScene.LIBRARY,
)

object DemoMode {
    fun parseRequest(intent: Intent?): DemoRequest? = null

    fun resolveBaseDir(context: Context): File = context.filesDir

    suspend fun seedIfNeeded(
        context: Context,
        repo: WallRepository,
        scene: DemoScene,
        onProgress: (done: Int, total: Int) -> Unit = { _, _ -> },
    ) = Unit
}
