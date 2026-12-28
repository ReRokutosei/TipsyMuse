package elfy.tipsy.muse.data

import android.content.Context
import android.content.ContextWrapper
import elfy.tipsy.muse.model.AppSettings
import elfy.tipsy.muse.model.BackdropStyle
import elfy.tipsy.muse.model.FitMode
import elfy.tipsy.muse.model.ImportFitPolicy
import elfy.tipsy.muse.model.LibraryLayoutMode
import elfy.tipsy.muse.model.PickerMode
import elfy.tipsy.muse.model.RotationInterval
import elfy.tipsy.muse.model.RotationTarget
import elfy.tipsy.muse.model.WallRecipe
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.Collections
import java.util.concurrent.CountDownLatch

class WallRepositoryTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun createFakeContext(filesDir: File): Context {
        return object : ContextWrapper(null) {
            override fun getApplicationContext(): Context = this
            override fun getFilesDir(): File = filesDir
        }
    }

    private fun createRecipe(
        id: String,
        baseDir: File,
        displayName: String = "wall_$id.jpg",
        fitMode: FitMode = FitMode.SMART_CROP,
        enabled: Boolean = true,
        createFiles: Boolean = false,
    ): WallRecipe {
        val original = File(baseDir, "originals/$id.jpg")
        val rendered = File(baseDir, "rendered/$id.jpg")
        if (createFiles) {
            original.parentFile?.mkdirs()
            rendered.parentFile?.mkdirs()
            original.writeBytes(byteArrayOf(1, 2, 3))
            rendered.writeBytes(byteArrayOf(4, 5, 6))
        }
        return WallRecipe(
            id = id,
            originalPath = original.absolutePath,
            renderedPath = rendered.absolutePath,
            displayName = displayName,
            srcWidth = 1080,
            srcHeight = 2400,
            fitMode = fitMode,
            topColorArgb = 0xFF112233.toInt(),
            bottomColorArgb = 0xFF445566.toInt(),
            solidColorArgb = 0xFF223344.toInt(),
            enabled = enabled,
            addedAt = 1_700_000_000_000L,
        )
    }

    @Test
    fun createIsolatedInitializesEmptyStateAndCreatesDirectory() {
        val baseDir = File(tempFolder.root, "isolated-init")
        assertFalse(baseDir.exists())

        val repo = WallRepository.createIsolated(createFakeContext(baseDir), baseDir)

        assertTrue(baseDir.isDirectory)
        assertEquals(baseDir, repo.baseDir)
        assertTrue(repo.walls.value.isEmpty())
        assertEquals(AppSettings(), repo.settings.value)
        assertTrue(repo.logs.value.isEmpty())
    }

    @Test
    fun addAndUpdateWallsPersistAtomicallyWithoutTmpLeftovers() {
        val baseDir = tempFolder.newFolder("atomic-walls")
        val context = createFakeContext(baseDir)
        val repo = WallRepository.createIsolated(context, baseDir)

        val w1 = createRecipe("w1", baseDir, displayName = "first.png")
        val w2 = createRecipe("w2", baseDir, displayName = "second.png", fitMode = FitMode.PAD)
        repo.addWalls(listOf(w1, w2))

        // addWalls prepends incoming recipes in reversed order.
        assertEquals(listOf("w2", "w1"), repo.walls.value.map { it.id })

        // Re-adding an existing ID deduplicates and moves it to the front.
        val w1Readded = w1.copy(displayName = "first_readded.png")
        repo.addWall(w1Readded)
        assertEquals(listOf("w1", "w2"), repo.walls.value.map { it.id })

        // Update an existing wall in-place.
        val w2Updated = w2.copy(
            displayName = "second_edited.png",
            backdropStyle = BackdropStyle.BLUR_SCRIM,
            manualCrop = true,
            cropOffsetX = 0.25f,
            cropOffsetY = -0.35f,
            enabled = false,
            renderVersion = 3,
        )
        repo.updateWall(w2Updated)

        assertTrue(File(baseDir, "library.json").isFile)
        assertFalse(File(baseDir, "library.json.tmp").exists())
        assertTrue(baseDir.listFiles().orEmpty().none { it.name.endsWith(".tmp") })

        val reloaded = WallRepository.createIsolated(context, baseDir)
        assertEquals(listOf(w1Readded, w2Updated), reloaded.walls.value)
    }

    @Test
    fun deleteWallsClearsMatchingPointersPreservesUnmatchedAndDeletesFiles() {
        val baseDir = tempFolder.newFolder("delete-walls")
        val context = createFakeContext(baseDir)
        val repo = WallRepository.createIsolated(context, baseDir)

        val w1 = createRecipe("w1", baseDir, createFiles = true)
        val w2 = createRecipe("w2", baseDir, createFiles = true)
        val w3 = createRecipe("w3", baseDir, createFiles = true)
        repo.addWalls(listOf(w3, w2, w1))

        repo.updateSettings {
            it.copy(
                lastWallId = "w1",
                lastSystemWallId = "w2",
                lastLockWallId = "w3",
            )
        }

        repo.deleteWalls(setOf("w1", "w2"))

        assertEquals(listOf("w3"), repo.walls.value.map { it.id })
        assertFalse(File(w1.originalPath).exists())
        assertFalse(File(w1.renderedPath).exists())
        assertFalse(File(w2.originalPath).exists())
        assertFalse(File(w2.renderedPath).exists())
        assertTrue(File(w3.originalPath).exists())
        assertTrue(File(w3.renderedPath).exists())

        assertNull(repo.settings.value.lastWallId)
        assertNull(repo.settings.value.lastSystemWallId)
        assertEquals("w3", repo.settings.value.lastLockWallId)
        assertTrue(baseDir.listFiles().orEmpty().none { it.name.endsWith(".tmp") })

        val reloaded = WallRepository.createIsolated(context, baseDir)
        assertEquals(listOf("w3"), reloaded.walls.value.map { it.id })
        assertNull(reloaded.settings.value.lastWallId)
        assertNull(reloaded.settings.value.lastSystemWallId)
        assertEquals("w3", reloaded.settings.value.lastLockWallId)
    }

    @Test
    fun deleteWallsPreservesAllPointersWhenNoneMatch() {
        val baseDir = tempFolder.newFolder("delete-unmatched")
        val context = createFakeContext(baseDir)
        val repo = WallRepository.createIsolated(context, baseDir)

        val w1 = createRecipe("w1", baseDir, createFiles = true)
        val w2 = createRecipe("w2", baseDir, createFiles = true)
        repo.addWalls(listOf(w2, w1))
        repo.updateSettings {
            it.copy(
                lastWallId = "w1",
                lastSystemWallId = "w1",
                lastLockWallId = "w1",
            )
        }

        repo.deleteWall("w2")

        assertEquals(listOf("w1"), repo.walls.value.map { it.id })
        assertEquals("w1", repo.settings.value.lastWallId)
        assertEquals("w1", repo.settings.value.lastSystemWallId)
        assertEquals("w1", repo.settings.value.lastLockWallId)
    }

    @Test
    fun updateSettingsPersistsAtomicallyAcrossReload() {
        val baseDir = tempFolder.newFolder("settings-persist")
        val context = createFakeContext(baseDir)
        val repo = WallRepository.createIsolated(context, baseDir)

        val updated = repo.updateSettings {
            it.copy(
                rotationEnabled = true,
                interval = RotationInterval.HOUR_3,
                target = RotationTarget.LOCK,
                separateTargets = true,
                shuffle = true,
                lastWallId = "w9",
                lastSystemWallId = "w8",
                lastLockWallId = "w9",
                lastRotatedAt = 1_700_000_001_000L,
                nextRotationAt = 1_700_010_801_000L,
                defaultFitPolicy = ImportFitPolicy.FORCE_PAD,
                defaultBackdropStyle = BackdropStyle.SOLID,
                defaultDesaturate = 0.5f,
                defaultSeamSoften = false,
                defaultRoundedCorners = false,
                defaultCornerRadius = 0.12f,
                autoRotateLandscape = true,
                useAnimeFaceDetection = false,
                pickerMode = PickerMode.EMBEDDED,
                libraryLayoutMode = LibraryLayoutMode.CAROUSEL,
            )
        }

        assertEquals(updated, repo.settings.value)
        assertTrue(File(baseDir, "settings.json").isFile)
        assertFalse(File(baseDir, "settings.json.tmp").exists())

        val reloaded = WallRepository.createIsolated(context, baseDir)
        assertEquals(updated, reloaded.settings.value)
    }

    @Test
    fun corruptedJsonFilesFallBackToDefaults() {
        val baseDir = tempFolder.newFolder("corrupted-json")
        File(baseDir, "library.json").writeText("{not valid json")
        File(baseDir, "settings.json").writeText("[also invalid")

        val repo = WallRepository.createIsolated(createFakeContext(baseDir), baseDir)

        assertTrue(repo.walls.value.isEmpty())
        assertEquals(AppSettings(), repo.settings.value)
    }

    @Test
    fun logPersistsCapsAt120AndClearsCleanly() {
        val baseDir = tempFolder.newFolder("events-log")
        val context = createFakeContext(baseDir)
        val repo = WallRepository.createIsolated(context, baseDir)

        for (i in 0 until 130) {
            repo.log("entry-$i")
        }

        assertEquals(120, repo.logs.value.size)
        assertTrue(repo.logs.value.first().endsWith("| entry-10"))
        assertTrue(repo.logs.value.last().endsWith("| entry-129"))

        val reloaded = WallRepository.createIsolated(context, baseDir)
        assertEquals(120, reloaded.logs.value.size)
        assertTrue(reloaded.logs.value.last().endsWith("| entry-129"))

        repo.clearLogs()
        assertTrue(repo.logs.value.isEmpty())
        assertFalse(File(baseDir, "events.log").exists())
    }

    @Test
    fun createIsolatedSharesPathLockAcrossSameCanonicalDirAndIsolatesOtherDirs() {
        val baseDir = tempFolder.newFolder("shared-lock-a")
        val aliasDir = File(baseDir, ".")
        val otherDir = tempFolder.newFolder("shared-lock-b")
        val context = createFakeContext(baseDir)

        val repoA = WallRepository.createIsolated(context, baseDir)
        val repoB = WallRepository.createIsolated(context, aliasDir)
        val repoOther = WallRepository.createIsolated(createFakeContext(otherDir), otherDir)

        assertNotSame(repoA, repoB)
        assertSame(repoA.ioLock, repoB.ioLock)
        assertNotSame(repoA.ioLock, repoOther.ioLock)

        val errors = Collections.synchronizedList(mutableListOf<Throwable>())
        val startGate = CountDownLatch(1)
        val threads = listOf(repoA, repoB).mapIndexed { workerIdx, repo ->
            Thread {
                try {
                    startGate.await()
                    repeat(20) { i ->
                        repo.addWall(createRecipe("w_${workerIdx}_$i", baseDir))
                    }
                } catch (t: Throwable) {
                    errors.add(t)
                }
            }
        }
        threads.forEach { it.start() }
        startGate.countDown()
        threads.forEach { it.join() }

        assertTrue("Unexpected concurrent write errors: $errors", errors.isEmpty())
        assertTrue(baseDir.listFiles().orEmpty().none { it.name.endsWith(".tmp") })

        val reloaded = WallRepository.createIsolated(context, baseDir)
        assertTrue(reloaded.walls.value.isNotEmpty())
        assertTrue(repoOther.walls.value.isEmpty())
    }
}
