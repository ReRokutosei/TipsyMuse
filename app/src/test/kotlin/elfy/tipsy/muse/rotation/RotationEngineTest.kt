package elfy.tipsy.muse.rotation

import android.content.Context
import android.content.ContextWrapper
import elfy.tipsy.muse.data.WallRepository
import elfy.tipsy.muse.model.FitMode
import elfy.tipsy.muse.model.RotationTarget
import elfy.tipsy.muse.model.WallRecipe
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class RotationEngineTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun createFakeContext(filesDir: File): Context {
        return object : ContextWrapper(null) {
            override fun getApplicationContext(): Context = this
            override fun getFilesDir(): File = filesDir
        }
    }

    private fun createRenderedRecipe(
        id: String,
        baseDir: File,
        enabled: Boolean = true,
    ): WallRecipe {
        val original = File(baseDir, "originals/$id.jpg").apply {
            parentFile?.mkdirs()
            writeBytes(byteArrayOf(1, 2, 3))
        }
        val rendered = File(baseDir, "rendered/$id.jpg").apply {
            parentFile?.mkdirs()
            writeBytes(byteArrayOf(4, 5, 6))
        }
        return WallRecipe(
            id = id,
            originalPath = original.absolutePath,
            renderedPath = rendered.absolutePath,
            displayName = "$id.jpg",
            srcWidth = 1080,
            srcHeight = 2400,
            fitMode = FitMode.SMART_CROP,
            topColorArgb = 0xFF112233.toInt(),
            bottomColorArgb = 0xFF334455.toInt(),
            solidColorArgb = 0xFF223344.toInt(),
            enabled = enabled,
            addedAt = 1_700_000_000_000L,
        )
    }

    @Test
    fun rotateStepReturnsFalseWhenQueueHasNoEnabledWalls() {
        val baseDir = tempFolder.newFolder("rotation-empty")
        val context = createFakeContext(baseDir)
        val repo = WallRepository.createIsolated(context, baseDir)

        assertFalse(
            RotationEngine.rotateStep(
                context = context,
                source = "test_empty",
                repo = repo,
                applySystemWallpaper = false,
            ),
        )

        repo.addWall(createRenderedRecipe("disabled-only", baseDir, enabled = false))
        assertFalse(
            RotationEngine.rotateStep(
                context = context,
                source = "test_disabled",
                repo = repo,
                applySystemWallpaper = false,
            ),
        )
    }

    @Test
    fun rotateStepSequentialForwardAndBackwardWrapsAndSkipsDisabled() {
        val baseDir = tempFolder.newFolder("rotation-seq")
        val context = createFakeContext(baseDir)
        val repo = WallRepository.createIsolated(context, baseDir)

        val w1 = createRenderedRecipe("w1", baseDir, enabled = true)
        val w2 = createRenderedRecipe("w2", baseDir, enabled = false)
        val w3 = createRenderedRecipe("w3", baseDir, enabled = true)
        // addWalls reverses incoming order -> stored order is [w1, w2, w3].
        repo.addWalls(listOf(w3, w2, w1))
        repo.updateSettings {
            it.copy(
                target = RotationTarget.BOTH,
                separateTargets = false,
                shuffle = false,
            )
        }

        assertTrue(RotationEngine.rotateStep(context, "test", forward = true, repo = repo, applySystemWallpaper = false))
        assertEquals("w1", repo.settings.value.lastWallId)
        assertEquals("w1", repo.settings.value.lastSystemWallId)
        assertEquals("w1", repo.settings.value.lastLockWallId)
        assertTrue(repo.walls.value.first { it.id == "w1" }.lastShownAt > 0L)

        assertTrue(RotationEngine.rotateStep(context, "test", forward = true, repo = repo, applySystemWallpaper = false))
        assertEquals("w3", repo.settings.value.lastWallId)

        assertTrue(RotationEngine.rotateStep(context, "test", forward = true, repo = repo, applySystemWallpaper = false))
        assertEquals("w1", repo.settings.value.lastWallId)

        assertTrue(RotationEngine.rotateStep(context, "test", forward = false, repo = repo, applySystemWallpaper = false))
        assertEquals("w3", repo.settings.value.lastWallId)
    }

    @Test
    fun rotateStepSplitTargetsOffsetsLockOutOfPhaseWhenPointersMatch() {
        val baseDir = tempFolder.newFolder("rotation-split")
        val context = createFakeContext(baseDir)
        val repo = WallRepository.createIsolated(context, baseDir)

        val w1 = createRenderedRecipe("w1", baseDir)
        val w2 = createRenderedRecipe("w2", baseDir)
        val w3 = createRenderedRecipe("w3", baseDir)
        repo.addWalls(listOf(w3, w2, w1))
        repo.updateSettings {
            it.copy(
                target = RotationTarget.BOTH,
                separateTargets = true,
                shuffle = false,
            )
        }

        assertTrue(RotationEngine.rotateStep(context, "split", forward = true, repo = repo, applySystemWallpaper = false))
        assertEquals("w1", repo.settings.value.lastSystemWallId)
        assertEquals("w2", repo.settings.value.lastLockWallId)

        assertTrue(RotationEngine.rotateStep(context, "split", forward = true, repo = repo, applySystemWallpaper = false))
        assertEquals("w2", repo.settings.value.lastSystemWallId)
        assertEquals("w3", repo.settings.value.lastLockWallId)
    }

    @Test
    fun rotateStepSingleTargetOnlyUpdatesTargetedPointer() {
        val baseDir = tempFolder.newFolder("rotation-single-target")
        val context = createFakeContext(baseDir)
        val repo = WallRepository.createIsolated(context, baseDir)

        val w1 = createRenderedRecipe("w1", baseDir)
        val w2 = createRenderedRecipe("w2", baseDir)
        val w3 = createRenderedRecipe("w3", baseDir)
        repo.addWalls(listOf(w3, w2, w1))
        repo.updateSettings {
            it.copy(
                target = RotationTarget.SYSTEM,
                separateTargets = false,
                shuffle = false,
                lastSystemWallId = "w1",
                lastLockWallId = "w3",
            )
        }

        assertTrue(RotationEngine.rotateStep(context, "sys", forward = true, repo = repo, applySystemWallpaper = false))
        assertEquals("w2", repo.settings.value.lastSystemWallId)
        assertEquals("w3", repo.settings.value.lastLockWallId)

        repo.updateSettings { it.copy(target = RotationTarget.LOCK) }
        assertTrue(RotationEngine.rotateStep(context, "lock", forward = true, repo = repo, applySystemWallpaper = false))
        assertEquals("w2", repo.settings.value.lastSystemWallId)
        assertEquals("w1", repo.settings.value.lastLockWallId)
    }

    @Test
    fun rotateStepShuffleNeverRepeatsImmediatePreviousWall() {
        val baseDir = tempFolder.newFolder("rotation-shuffle")
        val context = createFakeContext(baseDir)
        val repo = WallRepository.createIsolated(context, baseDir)

        repo.addWalls(
            listOf(
                createRenderedRecipe("w3", baseDir),
                createRenderedRecipe("w2", baseDir),
                createRenderedRecipe("w1", baseDir),
            ),
        )
        repo.updateSettings {
            it.copy(
                target = RotationTarget.BOTH,
                separateTargets = false,
                shuffle = true,
            )
        }

        var prevId: String? = null
        repeat(15) {
            assertTrue(RotationEngine.rotateStep(context, "shuffle", repo = repo, applySystemWallpaper = false))
            val currentId = repo.settings.value.lastWallId
            assertTrue(currentId in setOf("w1", "w2", "w3"))
            assertNotEquals(prevId, currentId)
            prevId = currentId
        }
    }
}
