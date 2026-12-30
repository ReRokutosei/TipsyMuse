package elfy.tipsy.muse.model

import android.app.WallpaperManager
import elfy.tipsy.muse.engine.AnimeFaceBox
import elfy.tipsy.muse.engine.AnimeFaceDetector
import elfy.tipsy.muse.engine.ImageStore
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

class ModelsAndFramingTest {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = false
    }

    @Test
    fun wallRecipeRoundTripSerializationPreservesAllFields() {
        val recipe = WallRecipe(
            id = "recipe-1",
            originalPath = "/data/originals/recipe-1.png",
            renderedPath = "/data/rendered/recipe-1.jpg",
            displayName = "elysia.png",
            srcWidth = 1440,
            srcHeight = 2560,
            fitMode = FitMode.PAD,
            backdropStyle = BackdropStyle.BLUR_SCRIM,
            contentScale = 0.88f,
            cropOffsetX = 0.42f,
            cropOffsetY = -0.18f,
            autoCropOffsetX = 0.12f,
            autoCropOffsetY = -0.05f,
            padOffsetY = 0.15f,
            roundedCorners = false,
            cornerRadius = 0.10f,
            rotationDegrees = 90,
            topColorArgb = 0xFF102030.toInt(),
            bottomColorArgb = 0xFF405060.toInt(),
            solidColorArgb = 0xFF203040.toInt(),
            desaturateAmount = 0.45f,
            blurRadius = 0.85f,
            scrimAlpha = 0.36f,
            seamSoften = false,
            enabled = false,
            manualCrop = true,
            usedFaceDetector = true,
            addedAt = 1_700_000_123_000L,
            lastShownAt = 1_700_000_456_000L,
            renderVersion = 4,
        )

        val encoded = json.encodeToString(recipe)
        val decoded = json.decodeFromString<WallRecipe>(encoded)

        assertEquals(recipe, decoded)
    }

    @Test
    fun wallRecipeDeserializationAppliesDefaultsAndInheritsAutoCropOffsets() {
        val legacyJson = """
            {
                "id": "legacy-1",
                "originalPath": "/orig/legacy.jpg",
                "renderedPath": "/rend/legacy.jpg",
                "displayName": "legacy.jpg",
                "srcWidth": 1080,
                "srcHeight": 1920,
                "fitMode": "SMART_CROP",
                "cropOffsetX": 0.35,
                "cropOffsetY": -0.4,
                "topColorArgb": -16777216,
                "bottomColorArgb": -1,
                "solidColorArgb": -7829368,
                "addedAt": 1700000000000,
                "unknownLegacyField": "ignored"
            }
        """.trimIndent()

        val decoded = json.decodeFromString<WallRecipe>(legacyJson)

        assertEquals("legacy-1", decoded.id)
        assertEquals(BackdropStyle.VERTICAL_GRADIENT, decoded.backdropStyle)
        assertEquals(1.0f, decoded.contentScale, 1e-6f)
        assertEquals(0.35f, decoded.cropOffsetX, 1e-6f)
        assertEquals(-0.4f, decoded.cropOffsetY, 1e-6f)
        assertEquals(0.35f, decoded.autoCropOffsetX, 1e-6f)
        assertEquals(-0.4f, decoded.autoCropOffsetY, 1e-6f)
        assertEquals(0.06f, decoded.padOffsetY, 1e-6f)
        assertTrue(decoded.roundedCorners)
        assertEquals(0.06f, decoded.cornerRadius, 1e-6f)
        assertEquals(0, decoded.rotationDegrees)
        assertEquals(0.25f, decoded.desaturateAmount, 1e-6f)
        assertEquals(0.72f, decoded.blurRadius, 1e-6f)
        assertEquals(0.28f, decoded.scrimAlpha, 1e-6f)
        assertTrue(decoded.seamSoften)
        assertTrue(decoded.enabled)
        assertFalse(decoded.manualCrop)
        assertFalse(decoded.usedFaceDetector)
        assertEquals(0L, decoded.lastShownAt)
        assertEquals(1, decoded.renderVersion)
    }

    @Test
    fun appSettingsDeserializationFromEmptyAndPartialJsonUsesDefaults() {
        val fromEmpty = json.decodeFromString<AppSettings>("{}")
        assertEquals(AppSettings(), fromEmpty)

        val partialJson = """
            {
                "rotationEnabled": true,
                "interval": "HOUR_1",
                "pickerMode": "EMBEDDED",
                "deprecatedSetting": 123
            }
        """.trimIndent()

        val fromPartial = json.decodeFromString<AppSettings>(partialJson)
        assertTrue(fromPartial.rotationEnabled)
        assertEquals(RotationInterval.HOUR_1, fromPartial.interval)
        assertEquals(PickerMode.EMBEDDED, fromPartial.pickerMode)
        assertEquals(RotationTarget.BOTH, fromPartial.target)
        assertFalse(fromPartial.separateTargets)
        assertFalse(fromPartial.shuffle)
        assertNull(fromPartial.lastWallId)
        assertNull(fromPartial.lastSystemWallId)
        assertNull(fromPartial.lastLockWallId)
        assertEquals(ImportFitPolicy.AUTO, fromPartial.defaultFitPolicy)
        assertEquals(BackdropStyle.VERTICAL_GRADIENT, fromPartial.defaultBackdropStyle)
        assertEquals(0.25f, fromPartial.defaultDesaturate, 1e-6f)
        assertTrue(fromPartial.defaultSeamSoften)
        assertTrue(fromPartial.defaultRoundedCorners)
        assertEquals(0.06f, fromPartial.defaultCornerRadius, 1e-6f)
        assertFalse(fromPartial.autoRotateLandscape)
        assertTrue(fromPartial.useAnimeFaceDetection)
        assertEquals(LibraryLayoutMode.WATERFALL, fromPartial.libraryLayoutMode)
    }

    @Test
    fun rotationIntervalTimedFlagsAndDurationsAreConsistent() {
        val timed = listOf(
            RotationInterval.MIN_5 to 5 * 60_000L,
            RotationInterval.MIN_15 to 15 * 60_000L,
            RotationInterval.MIN_30 to 30 * 60_000L,
            RotationInterval.HOUR_1 to 60 * 60_000L,
            RotationInterval.HOUR_3 to 3 * 60 * 60_000L,
            RotationInterval.DAY_1 to 24 * 60 * 60_000L,
        )
        var prevMs = 0L
        for ((interval, expectedMs) in timed) {
            assertTrue("${interval.name} should be timed", interval.isTimed)
            assertEquals(expectedMs, interval.intervalMs)
            assertTrue("${interval.name} should be strictly ascending", interval.intervalMs > prevMs)
            prevMs = interval.intervalMs
        }

        for (eventBased in listOf(RotationInterval.SCREEN_OFF, RotationInterval.UNLOCK)) {
            assertFalse("${eventBased.name} should not be timed", eventBased.isTimed)
            assertEquals(0L, eventBased.intervalMs)
        }
    }

    @Test
    fun rotationTargetFlagsMatchWallpaperManagerConstants() {
        assertEquals(WallpaperManager.FLAG_SYSTEM, RotationTarget.SYSTEM.flag)
        assertEquals(WallpaperManager.FLAG_LOCK, RotationTarget.LOCK.flag)
        assertEquals(
            WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK,
            RotationTarget.BOTH.flag,
        )
        assertEquals(RotationTarget.SYSTEM.flag or RotationTarget.LOCK.flag, RotationTarget.BOTH.flag)
    }

    @Test
    fun autoRotationDegreesRespectsSettingAndAspectRatioThreshold() {
        val disabled = AppSettings(autoRotateLandscape = false)
        val enabled = AppSettings(autoRotateLandscape = true)

        assertEquals(0, ImageStore.resolveAutoRotationDegrees(1920, 1080, disabled))
        assertEquals(0, ImageStore.resolveAutoRotationDegrees(0, 1080, enabled))
        assertEquals(0, ImageStore.resolveAutoRotationDegrees(1920, 0, enabled))
        assertEquals(0, ImageStore.resolveAutoRotationDegrees(-1920, 1080, enabled))
        assertEquals(0, ImageStore.resolveAutoRotationDegrees(1080, 2400, enabled))
        assertEquals(0, ImageStore.resolveAutoRotationDegrees(1000, 1000, enabled))
        assertEquals(0, ImageStore.resolveAutoRotationDegrees(1399, 1000, enabled))
        assertEquals(90, ImageStore.resolveAutoRotationDegrees(1400, 1000, enabled))
        assertEquals(90, ImageStore.resolveAutoRotationDegrees(1920, 1080, enabled))
    }

    @Test
    fun animeFaceImportanceMapHandlesEmptySingleAndMultipleFaces() {
        assertNull(AnimeFaceDetector.buildImportanceMap(emptyList(), outW = 100, outH = 100))

        val singleFace = AnimeFaceBox(
            left = 0.4f,
            top = 0.2f,
            width = 0.2f,
            height = 0.2f,
            confidence = 1.0f,
        )
        val singleMap = AnimeFaceDetector.buildImportanceMap(listOf(singleFace), outW = 100, outH = 100)
        assertNotNull(singleMap)
        singleMap!!
        assertEquals(100 * 100, singleMap.size)
        assertTrue(singleMap.all { it.isFinite() && it in 0f..1f })

        val faceCenter = singleMap[29 * 100 + 50]
        val torsoCenter = singleMap[57 * 100 + 50]
        val farCorner = singleMap[99 * 100 + 0]
        assertTrue("Expected face center peak > 0.9, got $faceCenter", faceCenter > 0.9f)
        assertTrue("Expected torso > 0.3, got $torsoCenter", torsoCenter > 0.3f)
        assertTrue("Expected faceCenter > torsoCenter", faceCenter > torsoCenter)
        assertTrue("Expected torsoCenter > farCorner", torsoCenter > farCorner)
        assertTrue("Expected farCorner < 0.05, got $farCorner", farCorner < 0.05f)

        val leftFace = AnimeFaceBox(left = 0.1f, top = 0.2f, width = 0.15f, height = 0.15f, confidence = 0.8f)
        val rightFace = AnimeFaceBox(left = 0.75f, top = 0.2f, width = 0.15f, height = 0.15f, confidence = 0.8f)
        val dualMap = AnimeFaceDetector.buildImportanceMap(listOf(leftFace, rightFace), outW = 100, outH = 100)!!
        val leftPeak = dualMap[27 * 100 + 18]
        val rightPeak = dualMap[27 * 100 + 82]
        val bottomEdge = dualMap[99 * 100 + 50]
        assertTrue("Expected left face peak > 0.7, got $leftPeak", leftPeak > 0.7f)
        assertTrue("Expected right face peak > 0.7, got $rightPeak", rightPeak > 0.7f)
        assertTrue("Expected bottom edge much lower than peaks", bottomEdge < 0.05f)
    }

    @Test
    fun copyAndSha256CopiesAllBytesAndMatchesKnownDigest() {
        val payload = "tipsymuse-sha256-check".toByteArray(Charsets.UTF_8)
        val out = ByteArrayOutputStream()
        val digest = ImageStore.copyAndSha256(ByteArrayInputStream(payload), out)
        assertArrayEquals(payload, out.toByteArray())
        assertEquals("e76b0bbebd067563ebafade3a666aaf900859d49431cabdb6c5468c3cd44f805", digest)

        // Multi-chunk stream (> 16 KiB buffer)
        val largePayload = ByteArray(40 * 1024) { (it % 251).toByte() }
        val largeOut = ByteArrayOutputStream()
        val largeDigest1 = ImageStore.copyAndSha256(ByteArrayInputStream(largePayload), largeOut)
        val largeDigest2 = ImageStore.copyAndSha256(ByteArrayInputStream(largePayload), ByteArrayOutputStream())
        assertArrayEquals(largePayload, largeOut.toByteArray())
        assertEquals(64, largeDigest1.length)
        assertEquals(largeDigest1, largeDigest2)

        val recipe = WallRecipe(
            id = "h1",
            originalPath = "/tmp/o.jpg",
            renderedPath = "/tmp/r.jpg",
            displayName = "o.jpg",
            srcWidth = 100,
            srcHeight = 200,
            fitMode = FitMode.SMART_CROP,
            topColorArgb = 0,
            bottomColorArgb = 0,
            solidColorArgb = 0,
            contentHash = largeDigest1,
        )
        val decoded = json.decodeFromString<WallRecipe>(json.encodeToString(recipe))
        assertEquals(largeDigest1, decoded.contentHash)
    }
}
