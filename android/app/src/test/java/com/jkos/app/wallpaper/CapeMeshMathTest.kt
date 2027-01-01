package com.jkos.app.wallpaper

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs

class CapeMeshMathTest {

    @Test
    fun catalog_registersDoomUserCustomFirstAsDefault() {
        assertEquals("doom_user_custom", WallpaperCatalog.ID_USER_CUSTOM)
        assertEquals(WallpaperCatalog.ID_USER_CUSTOM, WallpaperCatalog.DEFAULT_WALLPAPER_ID)
        assertEquals(WallpaperCatalog.ID_USER_CUSTOM, WallpaperCatalog.builtInWallpapers.first().id)
        assertTrue(WallpaperCatalog.isValidChoice(WallpaperCatalog.ID_USER_CUSTOM))
    }

    @Test
    fun computeCapeWeight_strictlyPinsEntireBrokenShieldGroundAndTitle() {
        // Doom's hood & mask: x in 0.42..0.60, y in 0.26..0.39 (no cloth wind ripple)
        assertCapeStrictlyZero(0.42f, 0.60f, 0.26f, 0.39f, "hood/mask")

        // Iron Man's helmet & raised gauntlet: x in 0.66..0.81, y in 0.31..0.44 (no cloth wind ripple)
        assertCapeStrictlyZero(0.66f, 0.81f, 0.31f, 0.44f, "Iron Man helmet/hand")

        // Belt & torso: x in 0.36..0.62, y in 0.39..0.55
        assertCapeStrictlyZero(0.36f, 0.62f, 0.39f, 0.55f, "belt/torso")

        // Armored right leg & left half of Captain America shield: x in 0.16..0.45, y in 0.60..0.88
        assertStaticStrictlyZero(0.16f, 0.45f, 0.60f, 0.88f, "leg/left shield")

        // Right jagged half of broken Captain America shield: x in 0.45..0.60, y in 0.72..0.88 (and up to 0.62, 0.68..0.92)
        assertStaticStrictlyZero(0.45f, 0.60f, 0.72f, 0.88f, "broken shield right side")
        assertStaticStrictlyZero(0.12f, 0.62f, 0.68f, 0.92f, "entire shattered shield")

        // Foreground ground debris across full width: y >= 0.85
        assertStaticStrictlyZero(0.00f, 1.00f, 0.85f, 1.00f, "foreground ground debris")

        // "DOOM" title: y >= 0.895 across full width
        assertStaticStrictlyZero(0.00f, 1.00f, 0.895f, 1.00f, "DOOM title")
    }

    @Test
    fun computeCapeWeight_swaysOuterCapeEdgesAndUpperMidDraperySmoothly() {
        // Left outer cape fold (above armored leg/shield)
        val leftWeight = CapeMeshMath.computeCapeWeight(0.25f, 0.49f)
        assertTrue("Expected positive left cape weight, got $leftWeight", leftWeight > 0.45f)

        // Sweeping right cape edge (mid & lower, clearing shield & ground)
        val rightMidWeight = CapeMeshMath.computeCapeWeight(0.76f, 0.62f)
        val rightLowWeight = CapeMeshMath.computeCapeWeight(0.81f, 0.75f)
        assertTrue("Expected strong right mid-cape weight, got $rightMidWeight", rightMidWeight > 0.70f)
        assertTrue("Expected strong right lower-cape weight, got $rightLowWeight", rightLowWeight > 0.70f)

        // Upper-mid central cloth drapery strictly above the broken shield (v < 0.68)
        val draperyWeight = CapeMeshMath.computeCapeWeight(0.55f, 0.62f)
        assertTrue("Expected positive upper-mid drapery weight, got $draperyWeight", draperyWeight > 0.40f)
    }

    @Test
    fun breathingMotion_isRigidAndCoherentForHeadAndHandHelmetUnit() {
        // 1. Hooded head & mask core plateau must have uniform weight == 1.0f (zero facial distortion)
        val headPoints = listOf(
            0.44f to 0.30f,
            0.52f to 0.313f,
            0.548f to 0.313f,
            0.58f to 0.35f
        )
        for ((u, v) in headPoints) {
            assertEquals("Head plateau at ($u,$v) must be 1.0f", 1.0f, CapeMeshMath.computeHeadBreathWeight(u, v), 0.0001f)
            assertEquals("Head plateau must have 0 hand weight", 0.0f, CapeMeshMath.computeHandHelmetBreathWeight(u, v), 0.0001f)
            assertEquals("Head plateau must have 0 cape weight", 0.0f, CapeMeshMath.computeCapeWeight(u, v), 0.0001f)
        }

        // 2. Raised left hand + Iron Man helmet + eye slits must move together as ONE rigid unit (weight == 1.0f)
        val handHelmetPoints = listOf(
            0.70f to 0.34f,                                                      // Helmet dome
            CapeMeshMath.IRON_MAN_LEFT_EYE_U to CapeMeshMath.IRON_MAN_LEFT_EYE_V, // Left eye slit
            CapeMeshMath.IRON_MAN_RIGHT_EYE_U to CapeMeshMath.IRON_MAN_RIGHT_EYE_V, // Right eye slit
            0.75f to 0.40f,                                                      // Fingers gripping jaw
            0.73f to 0.43f                                                       // Gauntlet palm
        )
        for ((u, v) in handHelmetPoints) {
            assertEquals("Hand+helmet plateau at ($u,$v) must be 1.0f", 1.0f, CapeMeshMath.computeHandHelmetBreathWeight(u, v), 0.0001f)
            assertEquals("Hand+helmet plateau must have 0 head weight", 0.0f, CapeMeshMath.computeHeadBreathWeight(u, v), 0.0001f)
            assertEquals("Hand+helmet plateau must have 0 cape weight", 0.0f, CapeMeshMath.computeCapeWeight(u, v), 0.0001f)
        }

        // 3. Calibrated subtle amplitude (~1–2.5 px at 1080w) and exact 2*PI periodicity
        val headPeak = CapeMeshMath.computeHeadBreathOffset(PI, 1080f, normalIntensity = true, powerSaveMode = false)
        val headZero = CapeMeshMath.computeHeadBreathOffset(0.0, 1080f, normalIntensity = true, powerSaveMode = false)
        val headLoop = CapeMeshMath.computeHeadBreathOffset(2.0 * PI, 1080f, normalIntensity = true, powerSaveMode = false)
        assertEquals(0f, headPeak.dx, 0.0001f)
        assertTrue("Head breath lift (${abs(headPeak.dy)}) should be in 1.0..2.5px at 1080w", abs(headPeak.dy) in 1.0f..2.5f)
        assertEquals(headZero.dy, headLoop.dy, 0.0001f)

        val handPeak = CapeMeshMath.computeHandHelmetBreathOffset(
            PI + CapeMeshMath.HAND_BREATH_PHASE_LAG_RAD,
            1080f,
            normalIntensity = true,
            powerSaveMode = false
        )
        val handZero = CapeMeshMath.computeHandHelmetBreathOffset(0.0, 1080f, normalIntensity = true, powerSaveMode = false)
        val handLoop = CapeMeshMath.computeHandHelmetBreathOffset(2.0 * PI, 1080f, normalIntensity = true, powerSaveMode = false)
        assertTrue("Hand+helmet lift (${abs(handPeak.dy)}) should be in 1.0..2.5px at 1080w", abs(handPeak.dy) in 1.0f..2.5f)
        assertEquals(handZero.dx, handLoop.dx, 0.0001f)
        assertEquals(handZero.dy, handLoop.dy, 0.0001f)
    }

    @Test
    fun fillDisplacedMeshVerts_preservesStaticShieldRigidBreathUnitsAndSeamlessLoop() {
        val bitmapWidth = 1382 // Xiaomi 17T Pro (1280px) with parallax overscan
        val bitmapHeight = 2772
        val template = CapeMeshMath.buildTemplate(
            bitmapWidth = bitmapWidth,
            bitmapHeight = bitmapHeight,
            zoom = 1.00f,
            panX = 0.50f
        )

        val ampPx = CapeMeshMath.amplitudePxForWidth(
            bitmapWidth = bitmapWidth,
            normalIntensity = true,
            powerSaveMode = false
        )
        val scaledW = template.cropTransform.scaledWidth
        val breathPhase = PI * 0.9
        val headOffset = CapeMeshMath.computeHeadBreathOffset(breathPhase, scaledW, normalIntensity = true, powerSaveMode = false)
        val handOffset = CapeMeshMath.computeHandHelmetBreathOffset(breathPhase, scaledW, normalIntensity = true, powerSaveMode = false)

        val drawLeft = -48f
        val vertsPhase0 = FloatArray(CapeMeshMath.VERTEX_FLOAT_COUNT)
        val vertsPhaseMid = FloatArray(CapeMeshMath.VERTEX_FLOAT_COUNT)
        val vertsPhase2Pi = FloatArray(CapeMeshMath.VERTEX_FLOAT_COUNT)

        val head0 = CapeMeshMath.computeHeadBreathOffset(0.0, scaledW, normalIntensity = true, powerSaveMode = false)
        val hand0 = CapeMeshMath.computeHandHelmetBreathOffset(0.0, scaledW, normalIntensity = true, powerSaveMode = false)
        val head2Pi = CapeMeshMath.computeHeadBreathOffset(2.0 * PI, scaledW, normalIntensity = true, powerSaveMode = false)
        val hand2Pi = CapeMeshMath.computeHandHelmetBreathOffset(2.0 * PI, scaledW, normalIntensity = true, powerSaveMode = false)

        CapeMeshMath.fillDisplacedMeshVerts(template, drawLeft, 0.0, ampPx, vertsPhase0, head0.dx, head0.dy, hand0.dx, hand0.dy)
        CapeMeshMath.fillDisplacedMeshVerts(template, drawLeft, PI * 0.75, ampPx, vertsPhaseMid, headOffset.dx, headOffset.dy, handOffset.dx, handOffset.dy)
        CapeMeshMath.fillDisplacedMeshVerts(template, drawLeft, 2.0 * PI, ampPx, vertsPhase2Pi, head2Pi.dx, head2Pi.dy, hand2Pi.dx, hand2Pi.dy)

        var movingCapeVertCount = 0
        var rigidHeadVertCount = 0
        var rigidHandVertCount = 0
        var maxHorizontalDisp = 0f

        for (r in 0..template.rows) {
            for (c in 0..template.cols) {
                val i = r * (template.cols + 1) + c
                val expectedBaseX = template.baseX[i] + drawLeft
                val expectedBaseY = template.baseY[i]
                val vx0 = vertsPhase0[i * 2]
                val vy0 = vertsPhase0[i * 2 + 1]
                val vxMid = vertsPhaseMid[i * 2]
                val vyMid = vertsPhaseMid[i * 2 + 1]
                val vx2Pi = vertsPhase2Pi[i * 2]
                val vy2Pi = vertsPhase2Pi[i * 2 + 1]

                // Exact 2*PI seamless loop across wind + breathing
                assertEquals(vx0, vx2Pi, 0.002f)
                assertEquals(vy0, vy2Pi, 0.002f)

                val isBorder = r == 0 || r == template.rows || c == 0 || c == template.cols
                val isStatic = CapeMeshMath.isStrictlyStaticRegion(template.imgU[i], template.imgV[i])
                if (isBorder || isStatic) {
                    assertEquals("Border/static vertex ($c,$r) X moved", expectedBaseX, vx0, 0.0001f)
                    assertEquals("Border/static vertex ($c,$r) Y moved", expectedBaseY, vy0, 0.0001f)
                    assertEquals("Border/static vertex ($c,$r) X moved at phase", expectedBaseX, vxMid, 0.0001f)
                    assertEquals("Border/static vertex ($c,$r) Y moved at phase", expectedBaseY, vyMid, 0.0001f)
                } else if (template.headBreathWeights[i] == 1.0f) {
                    assertEquals("Rigid head vertex X should match headOffset", expectedBaseX + headOffset.dx, vxMid, 0.001f)
                    assertEquals("Rigid head vertex Y should match headOffset", expectedBaseY + headOffset.dy, vyMid, 0.001f)
                    rigidHeadVertCount++
                } else if (template.handBreathWeights[i] == 1.0f) {
                    assertEquals("Rigid hand+helmet vertex X should match handOffset", expectedBaseX + handOffset.dx, vxMid, 0.001f)
                    assertEquals("Rigid hand+helmet vertex Y should match handOffset", expectedBaseY + handOffset.dy, vyMid, 0.001f)
                    rigidHandVertCount++
                } else if (template.weights[i] > 0.1f) {
                    val dx = abs(vxMid - expectedBaseX)
                    val dy = abs(vyMid - expectedBaseY)
                    assertTrue("Horizontal displacement $dx exceeded amp $ampPx", dx <= ampPx + 0.01f)
                    assertTrue("Vertical displacement $dy exceeded subtle cap", dy <= ampPx * 0.45f + 0.01f)
                    if (abs(vxMid - vx0) > 0.25f) {
                        movingCapeVertCount++
                    }
                    if (dx > maxHorizontalDisp) maxHorizontalDisp = dx
                }
            }
        }

        assertTrue("Expected multiple animated cape vertices, found $movingCapeVertCount", movingCapeVertCount >= 8)
        assertTrue("Expected rigid head breathing vertices, found $rigidHeadVertCount", rigidHeadVertCount >= 4)
        assertTrue("Expected rigid hand+helmet breathing vertices, found $rigidHandVertCount", rigidHandVertCount >= 4)
        assertTrue("Expected visible cape sway > 2px, got $maxHorizontalDisp", maxHorizontalDisp > 2.0f)
    }

    @Test
    fun amplitudeCalibration_matchesSubtleNormalEcoAndBatterySaverSpec() {
        val normal1080 = CapeMeshMath.amplitudePxForWidth(1080, normalIntensity = true, powerSaveMode = false)
        val eco1080 = CapeMeshMath.amplitudePxForWidth(1080, normalIntensity = false, powerSaveMode = false)
        val saver1080 = CapeMeshMath.amplitudePxForWidth(1080, normalIntensity = true, powerSaveMode = true)

        assertTrue("Normal 1080w amp ($normal1080) should be in 10..14px", normal1080 in 10f..14f)
        assertTrue("Eco 1080w amp ($eco1080) should be in 7..9px", eco1080 in 7f..9f)
        assertTrue("Battery saver amp ($saver1080) should be <= eco ($eco1080)", saver1080 <= eco1080)
    }

    private fun assertCapeStrictlyZero(
        minU: Float,
        maxU: Float,
        minV: Float,
        maxV: Float,
        label: String
    ) {
        val steps = 8
        for (iu in 0..steps) {
            val u = minU + (maxU - minU) * (iu.toFloat() / steps)
            for (iv in 0..steps) {
                val v = minV + (maxV - minV) * (iv.toFloat() / steps)
                assertEquals("Expected $label cape weight at ($u, $v) == 0f", 0f, CapeMeshMath.computeCapeWeight(u, v), 0.0001f)
            }
        }
    }

    private fun assertStaticStrictlyZero(
        minU: Float,
        maxU: Float,
        minV: Float,
        maxV: Float,
        label: String
    ) {
        val steps = 8
        for (iu in 0..steps) {
            val u = minU + (maxU - minU) * (iu.toFloat() / steps)
            for (iv in 0..steps) {
                val v = minV + (maxV - minV) * (iv.toFloat() / steps)
                assertEquals("Expected $label cape weight at ($u, $v) == 0f", 0f, CapeMeshMath.computeCapeWeight(u, v), 0.0001f)
                assertEquals("Expected $label head breath weight at ($u, $v) == 0f", 0f, CapeMeshMath.computeHeadBreathWeight(u, v), 0.0001f)
                assertEquals("Expected $label hand breath weight at ($u, $v) == 0f", 0f, CapeMeshMath.computeHandHelmetBreathWeight(u, v), 0.0001f)
            }
        }
    }
}
