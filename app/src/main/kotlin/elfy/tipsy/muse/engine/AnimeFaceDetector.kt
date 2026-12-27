package elfy.tipsy.muse.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.util.Log
import android.util.Xml
import elfy.tipsy.muse.BuildConfig
import org.xmlpull.v1.XmlPullParser
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Detected anime face bounding box normalized in [0f..1f] image coordinates.
 */
data class AnimeFaceBox(
    val left: Float,
    val top: Float,
    val width: Float,
    val height: Float,
    val confidence: Float,
)

/**
 * Zero-dependency pure Kotlin OpenCV LBP cascade detector using nagadomi's
 * MIT-licensed `lbpcascade_animeface.xml` (242 KB, no native runtime required).
 */
object AnimeFaceDetector {
    private const val TAG = "AnimeFaceDetector"
    private const val MODEL_ASSET_PATH = "models/lbpcascade_animeface.xml"

    private class WeakClassifier(
        val featureIndex: Int,
        val masks: IntArray, // 8 x 32-bit lookup table (256 LBP codes)
        val leftLeaf: Float,
        val rightLeaf: Float,
    )

    private class Stage(
        val threshold: Float,
        val weaks: Array<WeakClassifier>,
    )

    private class Cascade(
        val winW: Int,
        val winH: Int,
        val featX: IntArray,
        val featY: IntArray,
        val featW: IntArray,
        val featH: IntArray,
        val stages: Array<Stage>,
    )

    private val lock = Any()
    @Volatile private var cachedCascade: Cascade? = null
    @Volatile private var loadFailed = false

    private fun ensureCascade(context: Context): Cascade? {
        if (loadFailed) return null
        cachedCascade?.let { return it }
        return synchronized(lock) {
            if (loadFailed) return@synchronized null
            cachedCascade?.let { return@synchronized it }
            try {
                context.assets.open(MODEL_ASSET_PATH).use { stream ->
                    parseCascade(stream).also { cachedCascade = it }
                }
            } catch (t: Throwable) {
                loadFailed = true
                if (BuildConfig.DEBUG) {
                    Log.w(TAG, "Failed to load anime face cascade", t)
                }
                null
            }
        }
    }

    private fun parseCascade(stream: java.io.InputStream): Cascade {
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(stream, "UTF-8")

        var winW = 24
        var winH = 24
        val stages = ArrayList<Stage>(24)
        val featX = ArrayList<Int>(700)
        val featY = ArrayList<Int>(700)
        val featW = ArrayList<Int>(700)
        val featH = ArrayList<Int>(700)

        var inStages = false
        var inWeakClassifiers = false
        var inFeatures = false
        var stageThreshold = 0f
        var currentWeaks: ArrayList<WeakClassifier>? = null
        var currentNodes: IntArray? = null
        var currentLeaves: FloatArray? = null
        var currentTag: String? = null

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    currentTag = parser.name
                    when (currentTag) {
                        "stages" -> inStages = true
                        "features" -> inFeatures = true
                        "weakClassifiers" -> {
                            inWeakClassifiers = true
                            currentWeaks = ArrayList()
                        }
                    }
                }
                XmlPullParser.TEXT -> {
                    val text = parser.text?.trim().orEmpty()
                    if (text.isNotEmpty()) {
                        when (currentTag) {
                            "width" -> if (!inStages && !inFeatures) winW = text.toInt()
                            "height" -> if (!inStages && !inFeatures) winH = text.toInt()
                            "stageThreshold" -> if (inStages) stageThreshold = text.toFloat()
                            "internalNodes" -> if (inWeakClassifiers) {
                                currentNodes = parseInts(text)
                            }
                            "leafValues" -> if (inWeakClassifiers) {
                                currentLeaves = parseFloats(text)
                            }
                            "rect" -> if (inFeatures) {
                                val r = parseInts(text)
                                if (r.size >= 4) {
                                    featX.add(r[0])
                                    featY.add(r[1])
                                    featW.add(r[2])
                                    featH.add(r[3])
                                }
                            }
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    val name = parser.name
                    when (name) {
                        "_" -> {
                            if (inWeakClassifiers && currentNodes != null && currentLeaves != null) {
                                val nodes = currentNodes
                                val leaves = currentLeaves
                                if (nodes.size >= 11 && leaves.size >= 2) {
                                    val masks = IntArray(8) { idx -> nodes[3 + idx] }
                                    currentWeaks?.add(
                                        WeakClassifier(
                                            featureIndex = nodes[2],
                                            masks = masks,
                                            leftLeaf = leaves[0],
                                            rightLeaf = leaves[1],
                                        ),
                                    )
                                }
                                currentNodes = null
                                currentLeaves = null
                            } else if (inStages && !inWeakClassifiers && currentWeaks != null) {
                                stages.add(
                                    Stage(
                                        threshold = stageThreshold,
                                        weaks = currentWeaks.toTypedArray(),
                                    ),
                                )
                                currentWeaks = null
                            }
                        }
                        "weakClassifiers" -> inWeakClassifiers = false
                        "stages" -> inStages = false
                        "features" -> inFeatures = false
                    }
                    currentTag = null
                }
            }
            event = parser.next()
        }

        return Cascade(
            winW = winW,
            winH = winH,
            featX = featX.toIntArray(),
            featY = featY.toIntArray(),
            featW = featW.toIntArray(),
            featH = featH.toIntArray(),
            stages = stages.toTypedArray(),
        )
    }

    private fun parseInts(text: String): IntArray {
        val parts = text.split(Regex("\\s+"))
        val out = IntArray(parts.size)
        var n = 0
        for (p in parts) {
            if (p.isNotEmpty()) {
                // OpenCV XML may store 32-bit unsigned-like negative signed ints safely parseable by toInt().
                out[n++] = p.toLong().toInt()
            }
        }
        return if (n == out.size) out else out.copyOf(n)
    }

    private fun parseFloats(text: String): FloatArray {
        val parts = text.split(Regex("\\s+"))
        val out = FloatArray(parts.size)
        var n = 0
        for (p in parts) {
            if (p.isNotEmpty()) out[n++] = p.toFloat()
        }
        return if (n == out.size) out else out.copyOf(n)
    }

    /**
     * Detects anime faces in [source] and returns clustered, NMS-filtered normalized bounding boxes.
     */
    fun detectFaces(
        context: Context,
        source: Bitmap,
        maxEdge: Int = 320,
        scaleFactor: Float = 1.12f,
        minNeighbors: Int = 2,
    ): List<AnimeFaceBox> {
        val cascade = ensureCascade(context.applicationContext) ?: return emptyList()
        return try {
            val origW = source.width
            val origH = source.height
            if (origW < cascade.winW || origH < cascade.winH) return emptyList()

            val ratio = min(1f, maxEdge.toFloat() / max(origW, origH).toFloat())
            val workW = max(cascade.winW, (origW * ratio).roundToInt())
            val workH = max(cascade.winH, (origH * ratio).roundToInt())

            val baseScaled = if (workW == origW && workH == origH) {
                source
            } else {
                Bitmap.createScaledBitmap(source, workW, workH, true)
            }
            val baseGray = try {
                toGrayscale(baseScaled)
            } finally {
                if (baseScaled !== source) baseScaled.recycle()
            }

            val rawHits = ArrayList<RawBox>()
            val minFacePx = max(cascade.winW, (min(workW, workH) * 0.085f).roundToInt())

            val winW = cascade.winW
            val winH = cascade.winH
            val fxArr = cascade.featX
            val fyArr = cascade.featY
            val fwArr = cascade.featW
            val fhArr = cascade.featH
            val stages = cascade.stages

            var scale = 1f
            while (true) {
                val sw = (workW / scale).roundToInt()
                val sh = (workH / scale).roundToInt()
                if (sw < winW || sh < winH) break

                val effectiveFaceSize = winW * scale
                if (effectiveFaceSize >= minFacePx) {
                    val gray = if (sw == workW && sh == workH) {
                        baseGray
                    } else {
                        downsampleBilinear(baseGray, workW, workH, sw, sh)
                    }
                    val stride = sw + 1
                    val ii = buildIntegralImage(gray, sw, sh)
                    val step = if (min(sw, sh) > 140) 2 else 1

                    val maxY = sh - winH
                    val maxX = sw - winW
                    var y = 0
                    while (y <= maxY) {
                        var x = 0
                        while (x <= maxX) {
                            var passed = true
                            var marginSum = 0f
                            for (si in stages.indices) {
                                val st = stages[si]
                                var sum = 0f
                                val weaks = st.weaks
                                for (wi in weaks.indices) {
                                    val wc = weaks[wi]
                                    val fidx = wc.featureIndex
                                    val fw = fwArr[fidx]
                                    val fh = fhArr[fidx]
                                    val x0 = x + fxArr[fidx]
                                    val x1 = x0 + fw
                                    val x2 = x1 + fw
                                    val x3 = x2 + fw
                                    val y0 = y + fyArr[fidx]
                                    val y1 = y0 + fh
                                    val y2 = y1 + fh
                                    val y3 = y2 + fh

                                    val r0 = y0 * stride
                                    val r1 = y1 * stride
                                    val r2 = y2 * stride
                                    val r3 = y3 * stride

                                    val c = ii[r2 + x2] - ii[r1 + x2] - ii[r2 + x1] + ii[r1 + x1]
                                    val p0 = ii[r1 + x1] - ii[r0 + x1] - ii[r1 + x0] + ii[r0 + x0]
                                    val p1 = ii[r1 + x2] - ii[r0 + x2] - ii[r1 + x1] + ii[r0 + x1]
                                    val p2 = ii[r1 + x3] - ii[r0 + x3] - ii[r1 + x2] + ii[r0 + x2]
                                    val p3 = ii[r2 + x1] - ii[r1 + x1] - ii[r2 + x0] + ii[r1 + x0]
                                    val p5 = ii[r2 + x3] - ii[r1 + x3] - ii[r2 + x2] + ii[r1 + x2]
                                    val p6 = ii[r3 + x1] - ii[r2 + x1] - ii[r3 + x0] + ii[r2 + x0]
                                    val p7 = ii[r3 + x2] - ii[r2 + x2] - ii[r3 + x1] + ii[r2 + x1]
                                    val p8 = ii[r3 + x3] - ii[r2 + x3] - ii[r3 + x2] + ii[r2 + x2]

                                    val code =
                                        (if (p0 >= c) 128 else 0) or
                                            (if (p1 >= c) 64 else 0) or
                                            (if (p2 >= c) 32 else 0) or
                                            (if (p5 >= c) 16 else 0) or
                                            (if (p8 >= c) 8 else 0) or
                                            (if (p7 >= c) 4 else 0) or
                                            (if (p6 >= c) 2 else 0) or
                                            (if (p3 >= c) 1 else 0)

                                    val bit = (wc.masks[code ushr 5] ushr (code and 31)) and 1
                                    sum += if (bit != 0) wc.leftLeaf else wc.rightLeaf
                                }
                                if (sum < st.threshold) {
                                    passed = false
                                    break
                                }
                                marginSum += (sum - st.threshold)
                            }
                            if (passed) {
                                rawHits.add(
                                    RawBox(
                                        left = (x * scale) / workW,
                                        top = (y * scale) / workH,
                                        width = (winW * scale) / workW,
                                        height = (winH * scale) / workH,
                                        score = marginSum,
                                    ),
                                )
                            }
                            x += step
                        }
                        y += step
                    }
                }
                scale *= scaleFactor
            }

            clusterAndFilter(rawHits, minNeighbors)
        } catch (t: Throwable) {
            if (BuildConfig.DEBUG) {
                Log.w(TAG, "Anime face detection failed", t)
            }
            emptyList()
        }
    }

    /**
     * Builds a smooth [0f..1f] importance mask of size [outW] x [outH] covering each detected
     * face plus generous hair/headroom and shoulder context for framing.
     */
    fun buildImportanceMap(
        faces: List<AnimeFaceBox>,
        outW: Int,
        outH: Int,
    ): FloatArray? {
        if (faces.isEmpty()) return null
        val map = FloatArray(outW * outH)
        for (f in faces) {
            val fcx = (f.left + f.width * 0.5f) * outW
            val fcy = (f.top + f.height * 0.45f) * outH
            val fw = max(4f, f.width * outW)
            val fh = max(4f, f.height * outH)
            val weight = (0.75f + 0.25f * f.confidence.coerceIn(0f, 1f))

            // Primary head/face ellipse (includes crown/hair margin above face)
            val rxHead = fw * 0.95f
            val ryHead = fh * 1.15f
            // Secondary torso/shoulder ellipse beneath the face
            val tcy = (f.top + f.height * 1.85f) * outH
            val rxTorso = fw * 1.35f
            val ryTorso = fh * 1.55f

            val yStart = max(0, (fcy - ryHead * 2.1f).toInt())
            val yEnd = min(outH - 1, (tcy + ryTorso * 2.0f).toInt())
            val xStart = max(0, (fcx - rxTorso * 2.0f).toInt())
            val xEnd = min(outW - 1, (fcx + rxTorso * 2.0f).toInt())

            for (y in yStart..yEnd) {
                val rowOff = y * outW
                val dyHead = (y - fcy) / ryHead
                val dyTorso = (y - tcy) / ryTorso
                for (x in xStart..xEnd) {
                    val dxHead = (x - fcx) / rxHead
                    val dxTorso = (x - fcx) / rxTorso
                    val dHead = dxHead * dxHead + dyHead * dyHead
                    val dTorso = dxTorso * dxTorso + dyTorso * dyTorso
                    val headVal = exp(-dHead * 1.35f) * weight
                    val torsoVal = exp(-dTorso * 1.2f) * weight * 0.45f
                    val v = max(headVal, torsoVal).coerceIn(0f, 1f)
                    if (v > map[rowOff + x]) map[rowOff + x] = v
                }
            }
        }
        return map
    }

    private data class RawBox(
        val left: Float,
        val top: Float,
        val width: Float,
        val height: Float,
        val score: Float,
    )

    private fun clusterAndFilter(raw: List<RawBox>, minNeighbors: Int): List<AnimeFaceBox> {
        if (raw.isEmpty()) return emptyList()
        val n = raw.size
        val parent = IntArray(n) { it }
        fun find(i: Int): Int {
            var x = i
            while (parent[x] != x) {
                parent[x] = parent[parent[x]]
                x = parent[x]
            }
            return x
        }
        fun union(a: Int, b: Int) {
            val ra = find(a)
            val rb = find(b)
            if (ra != rb) parent[ra] = rb
        }

        for (i in 0 until n) {
            val a = raw[i]
            for (j in i + 1 until n) {
                val b = raw[j]
                val delta = min(a.width, b.width) * 0.35f
                if (abs(a.left - b.left) <= delta &&
                    abs(a.top - b.top) <= delta &&
                    abs(a.width - b.width) <= delta &&
                    abs(a.height - b.height) <= delta
                ) {
                    union(i, j)
                }
            }
        }

        val clusters = HashMap<Int, ArrayList<RawBox>>()
        for (i in 0 until n) {
            clusters.getOrPut(find(i)) { ArrayList() }.add(raw[i])
        }

        val merged = clusters.values
            .filter { it.size >= minNeighbors }
            .map { group ->
                val count = group.size.toFloat()
                val l = group.sumOf { it.left.toDouble() }.toFloat() / count
                val t = group.sumOf { it.top.toDouble() }.toFloat() / count
                val w = group.sumOf { it.width.toDouble() }.toFloat() / count
                val h = group.sumOf { it.height.toDouble() }.toFloat() / count
                val conf = min(1f, group.size / 6f)
                AnimeFaceBox(
                    left = l.coerceIn(0f, 1f),
                    top = t.coerceIn(0f, 1f),
                    width = w.coerceIn(0f, 1f - l.coerceIn(0f, 1f)),
                    height = h.coerceIn(0f, 1f - t.coerceIn(0f, 1f)),
                    confidence = conf,
                )
            }
            .sortedByDescending { it.width * it.height * (0.5f + it.confidence) }

        // Final IoU NMS to collapse overlapping multi-scale clusters
        val kept = ArrayList<AnimeFaceBox>()
        for (box in merged) {
            if (kept.none { iou(it, box) > 0.35f }) {
                kept.add(box)
            }
        }
        return kept
    }

    private fun iou(a: AnimeFaceBox, b: AnimeFaceBox): Float {
        val x1 = max(a.left, b.left)
        val y1 = max(a.top, b.top)
        val x2 = min(a.left + a.width, b.left + b.width)
        val y2 = min(a.top + a.height, b.top + b.height)
        val inter = max(0f, x2 - x1) * max(0f, y2 - y1)
        val union = a.width * a.height + b.width * b.height - inter
        return if (union <= 0f) 0f else inter / union
    }

    private fun toGrayscale(bitmap: Bitmap): IntArray {
        val w = bitmap.width
        val h = bitmap.height
        val px = IntArray(w * h)
        bitmap.getPixels(px, 0, w, 0, 0, w, h)
        val gray = IntArray(w * h)
        for (i in px.indices) {
            val c = px[i]
            gray[i] = (Color.red(c) * 299 + Color.green(c) * 587 + Color.blue(c) * 114) / 1000
        }
        return gray
    }

    private fun downsampleBilinear(src: IntArray, sw: Int, sh: Int, dw: Int, dh: Int): IntArray {
        val dst = IntArray(dw * dh)
        val rx = sw.toFloat() / dw
        val ry = sh.toFloat() / dh
        for (y in 0 until dh) {
            val sy = min(sh - 1f, (y + 0.5f) * ry - 0.5f).coerceAtLeast(0f)
            val y0 = sy.toInt()
            val y1 = min(sh - 1, y0 + 1)
            val fy = sy - y0
            val offDst = y * dw
            val row0 = y0 * sw
            val row1 = y1 * sw
            for (x in 0 until dw) {
                val sx = min(sw - 1f, (x + 0.5f) * rx - 0.5f).coerceAtLeast(0f)
                val x0 = sx.toInt()
                val x1 = min(sw - 1, x0 + 1)
                val fx = sx - x0
                val v0 = src[row0 + x0] * (1f - fx) + src[row0 + x1] * fx
                val v1 = src[row1 + x0] * (1f - fx) + src[row1 + x1] * fx
                dst[offDst + x] = (v0 * (1f - fy) + v1 * fy).roundToInt().coerceIn(0, 255)
            }
        }
        return dst
    }

    private fun buildIntegralImage(gray: IntArray, w: Int, h: Int): IntArray {
        val stride = w + 1
        val ii = IntArray(stride * (h + 1))
        for (y in 0 until h) {
            var rowSum = 0
            val srcOff = y * w
            val dstOff = (y + 1) * stride
            val prevOff = y * stride
            for (x in 0 until w) {
                rowSum += gray[srcOff + x]
                ii[dstOff + x + 1] = ii[prevOff + x + 1] + rowSum
            }
        }
        return ii
    }
}
