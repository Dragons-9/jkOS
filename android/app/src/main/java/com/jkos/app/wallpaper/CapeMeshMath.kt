package com.jkos.app.wallpaper

import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/**
 * Pure, JVM-testable cloth-wind & subtle breathing displacement math for `Canvas.drawBitmapMesh`
 * on the default 1080×1920 hooded Dr. Doom wallpaper (`doom_user_custom.jpg`).
 */
object CapeMeshMath {

    const val SOURCE_WIDTH = 1080
    const val SOURCE_HEIGHT = 1920

    const val MESH_COLS = 16
    const val MESH_ROWS = 24
    const val VERTEX_COUNT = (MESH_COLS + 1) * (MESH_ROWS + 1)
    const val VERTEX_FLOAT_COUNT = VERTEX_COUNT * 2

    const val AMP_NORMAL_AT_1080 = 12.0f
    const val AMP_ECO_AT_1080 = 8.0f
    const val AMP_BATTERY_SAVER_AT_1080 = 6.0f

    const val BREATH_HEAD_NORMAL_AT_1080 = 2.0f
    const val BREATH_HEAD_ECO_AT_1080 = 1.5f
    const val BREATH_HEAD_SAVER_AT_1080 = 1.0f

    const val BREATH_HAND_Y_NORMAL_AT_1080 = 2.3f
    const val BREATH_HAND_Y_ECO_AT_1080 = 1.7f
    const val BREATH_HAND_Y_SAVER_AT_1080 = 1.1f

    const val BREATH_HAND_X_NORMAL_AT_1080 = 0.45f
    const val BREATH_HAND_X_ECO_AT_1080 = 0.35f
    const val BREATH_HAND_X_SAVER_AT_1080 = 0.20f

    const val HAND_BREATH_PHASE_LAG_RAD = 0.35

    const val IRON_MAN_LEFT_EYE_U = 0.754f
    const val IRON_MAN_LEFT_EYE_V = 0.3565f
    const val IRON_MAN_LEFT_EYE_HALF_W_U = 0.011f
    const val IRON_MAN_LEFT_EYE_ANGLE_DEG = 14.0f

    const val IRON_MAN_RIGHT_EYE_U = 0.783f
    const val IRON_MAN_RIGHT_EYE_V = 0.3625f
    const val IRON_MAN_RIGHT_EYE_HALF_W_U = 0.0048f
    const val IRON_MAN_RIGHT_EYE_ANGLE_DEG = 24.0f

    const val DOOM_VISOR_GLINT_LEFT_U = 0.528f
    const val DOOM_VISOR_GLINT_LEFT_V = 0.313f
    const val DOOM_VISOR_GLINT_RIGHT_U = 0.548f
    const val DOOM_VISOR_GLINT_RIGHT_V = 0.313f

    const val DOOM_SHOULDER_BACKLIGHT_U = 0.515f
    const val DOOM_SHOULDER_BACKLIGHT_V = 0.375f

    data class OffsetPx(val dx: Float, val dy: Float)

    class MeshTemplate(
        val cols: Int,
        val rows: Int,
        val baseX: FloatArray,
        val baseY: FloatArray,
        val imgU: FloatArray,
        val imgV: FloatArray,
        val weights: FloatArray,
        val headBreathWeights: FloatArray,
        val handBreathWeights: FloatArray,
        val cropTransform: WallpaperFramingMath.CropTransform
    ) {
        val vertexCount: Int get() = (cols + 1) * (rows + 1)
    }

    fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
        if (edge1 == edge0) return if (x < edge0) 0f else 1f
        val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    private fun smoothBand(
        x: Float,
        outerMin: Float,
        innerMin: Float,
        innerMax: Float,
        outerMax: Float
    ): Float {
        if (x <= outerMin || x >= outerMax) return 0f
        val rise = smoothstep(outerMin, innerMin, x)
        val fall = 1f - smoothstep(innerMax, outerMax, x)
        return (rise * fall).coerceIn(0f, 1f)
    }

    fun isStrictlyStaticRegion(imgU: Float, imgV: Float): Boolean {
        if (imgV <= 0.23f) return true
        if (imgV >= 0.85f) return true
        if (imgU in 0.12f..0.62f && imgV in 0.68f..0.92f) return true
        if (imgU in 0.16f..0.45f && imgV in 0.58f..0.92f) return true
        return false
    }

    fun isPinnedFocalRegion(imgU: Float, imgV: Float): Boolean {
        if (isStrictlyStaticRegion(imgU, imgV)) return true
        if (imgV <= 0.40f) return true
        if (imgU in 0.40f..0.62f && imgV in 0.25f..0.42f) return true
        if (imgU in 0.64f..0.85f && imgV in 0.29f..0.47f) return true
        if (imgU in 0.34f..0.64f && imgV in 0.38f..0.56f) return true
        return false
    }

    fun computeCapeWeight(imgU: Float, imgV: Float): Float {
        if (imgU !in 0f..1f || imgV !in 0f..1f) return 0f
        if (isPinnedFocalRegion(imgU, imgV)) return 0f

        val leftX = smoothBand(imgU, 0.11f, 0.21f, 0.29f, 0.34f)
        val leftY = smoothBand(imgV, 0.41f, 0.46f, 0.53f, 0.58f)
        val leftCape = 0.72f * leftX * leftY

        val tRight = ((imgV - 0.47f) / (0.85f - 0.47f)).coerceIn(0f, 1f)
        val rightCenterU = 0.73f + tRight * 0.12f
        val rightX = smoothBand(
            imgU,
            outerMin = (rightCenterU - 0.10f).coerceAtLeast(0.635f),
            innerMin = rightCenterU - 0.03f,
            innerMax = rightCenterU + 0.05f,
            outerMax = (rightCenterU + 0.13f).coerceAtMost(0.93f)
        )
        val rightY = smoothBand(imgV, 0.47f, 0.56f, 0.78f, 0.85f)
        val rightCape = 1.00f * rightX * rightY

        val centerX = smoothBand(imgU, 0.45f, 0.51f, 0.60f, 0.67f)
        val centerY = smoothBand(imgV, 0.56f, 0.60f, 0.64f, 0.68f)
        val midDrapery = 0.52f * centerX * centerY

        return max(leftCape, max(rightCape, midDrapery)).coerceIn(0f, 1f)
    }

    fun computeHeadBreathWeight(imgU: Float, imgV: Float): Float {
        if (imgU !in 0f..1f || imgV !in 0f..1f) return 0f
        if (isStrictlyStaticRegion(imgU, imgV)) return 0f
        if (imgU >= 0.66f) return 0f

        val wx = smoothBand(imgU, 0.32f, 0.41f, 0.61f, 0.655f)
        val wy = smoothBand(imgV, 0.235f, 0.27f, 0.385f, 0.475f)
        return (wx * wy).coerceIn(0f, 1f)
    }

    fun computeHandHelmetBreathWeight(imgU: Float, imgV: Float): Float {
        if (imgU !in 0f..1f || imgV !in 0f..1f) return 0f
        if (isStrictlyStaticRegion(imgU, imgV)) return 0f

        val wx = smoothBand(imgU, 0.645f, 0.675f, 0.810f, 0.855f)
        val wy = smoothBand(imgV, 0.285f, 0.315f, 0.445f, 0.485f)
        return (wx * wy).coerceIn(0f, 1f)
    }

    fun computeHeadBreathDy(
        breathPhaseRad: Double,
        scaledImageWidth: Float,
        normalIntensity: Boolean,
        powerSaveMode: Boolean
    ): Float {
        val ampAt1080 = when {
            powerSaveMode -> BREATH_HEAD_SAVER_AT_1080
            normalIntensity -> BREATH_HEAD_NORMAL_AT_1080
            else -> BREATH_HEAD_ECO_AT_1080
        }
        val scale = (scaledImageWidth.coerceAtLeast(1f) / SOURCE_WIDTH.toFloat())
        val lift = (0.5 - 0.5 * cos(breathPhaseRad)).toFloat()
        return -(ampAt1080 * scale * lift)
    }

    fun computeHeadBreathOffset(
        breathPhaseRad: Double,
        scaledImageWidth: Float,
        normalIntensity: Boolean,
        powerSaveMode: Boolean
    ): OffsetPx = OffsetPx(
        dx = 0f,
        dy = computeHeadBreathDy(breathPhaseRad, scaledImageWidth, normalIntensity, powerSaveMode)
    )

    fun computeHandHelmetBreathDx(
        breathPhaseRad: Double,
        scaledImageWidth: Float,
        normalIntensity: Boolean,
        powerSaveMode: Boolean
    ): Float {
        val ampXAt1080 = when {
            powerSaveMode -> BREATH_HAND_X_SAVER_AT_1080
            normalIntensity -> BREATH_HAND_X_NORMAL_AT_1080
            else -> BREATH_HAND_X_ECO_AT_1080
        }
        val scale = (scaledImageWidth.coerceAtLeast(1f) / SOURCE_WIDTH.toFloat())
        val lagged = breathPhaseRad - HAND_BREATH_PHASE_LAG_RAD
        return ampXAt1080 * scale * sin(lagged).toFloat()
    }

    fun computeHandHelmetBreathDy(
        breathPhaseRad: Double,
        scaledImageWidth: Float,
        normalIntensity: Boolean,
        powerSaveMode: Boolean
    ): Float {
        val ampYAt1080 = when {
            powerSaveMode -> BREATH_HAND_Y_SAVER_AT_1080
            normalIntensity -> BREATH_HAND_Y_NORMAL_AT_1080
            else -> BREATH_HAND_Y_ECO_AT_1080
        }
        val scale = (scaledImageWidth.coerceAtLeast(1f) / SOURCE_WIDTH.toFloat())
        val lagged = breathPhaseRad - HAND_BREATH_PHASE_LAG_RAD
        val lift = (0.5 - 0.5 * cos(lagged)).toFloat()
        return -(ampYAt1080 * scale * lift)
    }

    fun computeHandHelmetBreathOffset(
        breathPhaseRad: Double,
        scaledImageWidth: Float,
        normalIntensity: Boolean,
        powerSaveMode: Boolean
    ): OffsetPx = OffsetPx(
        dx = computeHandHelmetBreathDx(breathPhaseRad, scaledImageWidth, normalIntensity, powerSaveMode),
        dy = computeHandHelmetBreathDy(breathPhaseRad, scaledImageWidth, normalIntensity, powerSaveMode)
    )

    fun amplitudePxForWidth(
        bitmapWidth: Int,
        normalIntensity: Boolean,
        powerSaveMode: Boolean
    ): Float {
        val baseAt1080 = when {
            powerSaveMode -> AMP_BATTERY_SAVER_AT_1080
            normalIntensity -> AMP_NORMAL_AT_1080
            else -> AMP_ECO_AT_1080
        }
        val scale = (bitmapWidth.coerceAtLeast(1) / SOURCE_WIDTH.toFloat())
        return baseAt1080 * scale
    }

    fun buildTemplate(
        bitmapWidth: Int,
        bitmapHeight: Int,
        zoom: Float,
        panX: Float,
        cols: Int = MESH_COLS,
        rows: Int = MESH_ROWS
    ): MeshTemplate {
        val safeCols = cols.coerceAtLeast(2)
        val safeRows = rows.coerceAtLeast(2)
        val safeW = bitmapWidth.coerceAtLeast(1).toFloat()
        val safeH = bitmapHeight.coerceAtLeast(1).toFloat()

        val transform = WallpaperFramingMath.computeCropTransform(
            sourceWidth = SOURCE_WIDTH,
            sourceHeight = SOURCE_HEIGHT,
            targetWidth = bitmapWidth.coerceAtLeast(1),
            targetHeight = bitmapHeight.coerceAtLeast(1),
            zoom = zoom,
            panX = panX
        )

        val count = (safeCols + 1) * (safeRows + 1)
        val baseX = FloatArray(count)
        val baseY = FloatArray(count)
        val imgU = FloatArray(count)
        val imgV = FloatArray(count)
        val weights = FloatArray(count)
        val headBreathWeights = FloatArray(count)
        val handBreathWeights = FloatArray(count)

        var idx = 0
        for (r in 0..safeRows) {
            val vy = (r.toFloat() / safeRows.toFloat()) * safeH
            val origV = (vy - transform.translateY) / transform.scaledHeight
            val isRowBorder = (r == 0 || r == safeRows)

            for (c in 0..safeCols) {
                val vx = (c.toFloat() / safeCols.toFloat()) * safeW
                val origU = (vx - transform.translateX) / transform.scaledWidth
                val isColBorder = (c == 0 || c == safeCols)

                baseX[idx] = vx
                baseY[idx] = vy
                imgU[idx] = origU
                imgV[idx] = origV
                if (isRowBorder || isColBorder) {
                    weights[idx] = 0f
                    headBreathWeights[idx] = 0f
                    handBreathWeights[idx] = 0f
                } else {
                    weights[idx] = computeCapeWeight(origU, origV)
                    headBreathWeights[idx] = computeHeadBreathWeight(origU, origV)
                    handBreathWeights[idx] = computeHandHelmetBreathWeight(origU, origV)
                }
                idx++
            }
        }

        return MeshTemplate(
            cols = safeCols,
            rows = safeRows,
            baseX = baseX,
            baseY = baseY,
            imgU = imgU,
            imgV = imgV,
            weights = weights,
            headBreathWeights = headBreathWeights,
            handBreathWeights = handBreathWeights,
            cropTransform = transform
        )
    }

    fun fillDisplacedMeshVerts(
        template: MeshTemplate,
        drawLeft: Float,
        phaseRad: Double,
        amplitudePx: Float,
        outVerts: FloatArray,
        headBreathDx: Float = 0f,
        headBreathDy: Float = 0f,
        handBreathDx: Float = 0f,
        handBreathDy: Float = 0f,
        drawTop: Float = 0f
    ) {
        val count = template.vertexCount
        val baseX = template.baseX
        val baseY = template.baseY
        val imgU = template.imgU
        val imgV = template.imgV
        val weights = template.weights
        val headWeights = template.headBreathWeights
        val handWeights = template.handBreathWeights

        var outIdx = 0
        for (i in 0 until count) {
            val bx = baseX[i] + drawLeft
            val by = baseY[i] + drawTop

            var dx = 0f
            var dy = 0f

            val wCape = weights[i]
            if (wCape > 0f && amplitudePx > 0f) {
                val u = imgU[i].toDouble()
                val v = imgV[i].toDouble()

                val waveX = sin(phaseRad - v * 6.8 + u * 2.2) +
                    0.38 * sin(2.0 * phaseRad - v * 11.5 - u * 4.0)
                val waveY = cos(phaseRad - v * 5.6 + u * 1.8) +
                    0.30 * sin(2.0 * phaseRad - v * 9.0)

                dx += (wCape * amplitudePx * 0.72 * waveX).toFloat()
                dy += (wCape * amplitudePx * 0.24 * waveY).toFloat()
            }

            val wHead = headWeights[i]
            if (wHead > 0f) {
                dx += wHead * headBreathDx
                dy += wHead * headBreathDy
            }

            val wHand = handWeights[i]
            if (wHand > 0f) {
                dx += wHand * handBreathDx
                dy += wHand * handBreathDy
            }

            outVerts[outIdx++] = bx + dx
            outVerts[outIdx++] = by + dy
        }
    }
}
