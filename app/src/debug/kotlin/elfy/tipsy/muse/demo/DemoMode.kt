package elfy.tipsy.muse.demo

import android.content.Context
import android.content.Intent
import elfy.tipsy.muse.data.WallRepository
import elfy.tipsy.muse.engine.ImageStore
import elfy.tipsy.muse.model.AppSettings
import elfy.tipsy.muse.model.LibraryLayoutMode
import elfy.tipsy.muse.model.RotationInterval
import elfy.tipsy.muse.model.RotationTarget
import elfy.tipsy.muse.model.WallRecipe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

enum class DemoScene {
    LIBRARY,
    CAROUSEL,
    ROTATION,
    EDITOR,
    SETTINGS,
    ;

    companion object {
        fun fromExtra(raw: String?): DemoScene = when (raw?.trim()?.lowercase()) {
            "carousel" -> CAROUSEL
            "rotation" -> ROTATION
            "editor" -> EDITOR
            "settings" -> SETTINGS
            else -> LIBRARY
        }
    }
}

data class DemoRequest(
    val scene: DemoScene = DemoScene.LIBRARY,
)

object DemoMode {
    private const val EXTRA_DEMO = "demo"
    private const val EXTRA_DEMO_SCENE = "demo_scene"
    private const val DEMO_DIR_NAME = "demo_mode"
    private const val ASSETS_DIR = "demo"

    private val DEMO_ASSETS = listOf(
        "hk3rd_01.webp",
        "hk3rd_02.webp",
        "hk3rd_03.webp",
        "hk3rd_04.webp",
        "hk3rd_05.webp",
        "hk3rd_06.webp",
        "hk3rd_07.webp",
    )

    fun parseRequest(intent: Intent?): DemoRequest? {
        if (intent == null || !intent.getBooleanExtra(EXTRA_DEMO, false)) return null
        return DemoRequest(scene = DemoScene.fromExtra(intent.getStringExtra(EXTRA_DEMO_SCENE)))
    }

    fun resolveBaseDir(context: Context): File = File(context.cacheDir, DEMO_DIR_NAME).apply { mkdirs() }

    suspend fun seedIfNeeded(
        context: Context,
        repo: WallRepository,
        scene: DemoScene,
        onProgress: (done: Int, total: Int) -> Unit = { _, _ -> },
    ): Unit = withContext(Dispatchers.IO) {
        val baseDir = repo.baseDir
        val existingById = repo.walls.value.associateBy { it.id }
        val expectedIds = DEMO_ASSETS.map { assetId(it) }

        val seedSettings = AppSettings(
            rotationEnabled = true,
            interval = RotationInterval.MIN_15,
            target = RotationTarget.BOTH,
            separateTargets = true,
            libraryLayoutMode = if (scene == DemoScene.CAROUSEL) {
                LibraryLayoutMode.CAROUSEL
            } else {
                LibraryLayoutMode.WATERFALL
            },
        )

        val missing = DEMO_ASSETS.filter { name ->
            val id = assetId(name)
            val wall = existingById[id] ?: return@filter true
            val orig = File(wall.originalPath)
            val rend = File(wall.renderedPath)
            !orig.exists() || orig.length() == 0L || !rend.exists() || rend.length() == 0L
        }

        if (missing.isNotEmpty()) {
            withContext(Dispatchers.Main) { onProgress(0, missing.size) }
            val created = ArrayList<WallRecipe>(missing.size)
            missing.forEachIndexed { index, assetName ->
                val id = assetId(assetName)
                val ext = assetName.substringAfterLast('.', "webp")
                val recipe = ImageStore.importFromStream(
                    context = context,
                    id = id,
                    displayName = assetName,
                    ext = ext,
                    settings = seedSettings,
                    baseDir = baseDir,
                ) { target ->
                    context.assets.open("$ASSETS_DIR/$assetName").use { input ->
                        FileOutputStream(target).use { output -> ImageStore.copyAndSha256(input, output) }
                    }
                }
                created.add(recipe)
                withContext(Dispatchers.Main) { onProgress(index + 1, missing.size) }
            }
            // addWalls prepends in reverse order; reverse once so hk3rd_01..07 stays ordered.
            val ordered = created.sortedBy { it.id }
            repo.addWalls(ordered.asReversed())
            repo.log("Demo seeded ${created.size}/${DEMO_ASSETS.size} wallpapers in ${baseDir.absolutePath}")
        }

        val currentWalls = repo.walls.value
        val validIds = currentWalls.map { it.id }.toSet()
        val systemId = expectedIds.getOrNull(0)?.takeIf { it in validIds } ?: currentWalls.firstOrNull()?.id
        val lockId = expectedIds.getOrNull(1)?.takeIf { it in validIds } ?: systemId
        val now = System.currentTimeMillis()
        repo.updateSettings { prev ->
            prev.copy(
                rotationEnabled = true,
                interval = if (prev.interval.isTimed) prev.interval else RotationInterval.MIN_15,
                target = RotationTarget.BOTH,
                separateTargets = true,
                lastWallId = prev.lastWallId?.takeIf { it in validIds } ?: systemId,
                lastSystemWallId = prev.lastSystemWallId?.takeIf { it in validIds } ?: systemId,
                lastLockWallId = prev.lastLockWallId?.takeIf { it in validIds } ?: lockId,
                lastRotatedAt = if (prev.lastRotatedAt > 0L) prev.lastRotatedAt else now - 6 * 60_000L,
                nextRotationAt = if (prev.nextRotationAt > now) prev.nextRotationAt else now + 9 * 60_000L,
                libraryLayoutMode = if (scene == DemoScene.CAROUSEL) {
                    LibraryLayoutMode.CAROUSEL
                } else {
                    LibraryLayoutMode.WATERFALL
                },
            )
        }
    }

    private fun assetId(assetName: String): String =
        "demo_${assetName.substringBeforeLast('.')}"
}
