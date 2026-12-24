package com.pulsecheck.goals.ui.growth

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import com.pulsecheck.goals.domain.TreeStage
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

private data class TreePalette(
    val skyTop: Color,
    val skyBottom: Color,
    val sunGlow: Color,
    val sunCore: Color,
    val hillBack: Color,
    val hillFront: Color,
    val soil: Color,
    val trunk: Color,
    val trunkHighlight: Color,
    val seed: Color,
    val leafDeep: Color,
    val leafMid: Color,
    val leafLight: Color,
    val blossom: Color,
    val fruit: Color,
    val grass: Color,
)

private val LightTreePalette = TreePalette(
    skyTop = Color(0xFFD9F3EE),
    skyBottom = Color(0xFFF3FBF8),
    sunGlow = Color(0x55FDE68A),
    sunCore = Color(0xFFFCD34D),
    hillBack = Color(0xFFB7E4C7),
    hillFront = Color(0xFF74C69D),
    soil = Color(0xFF6B4F3A),
    trunk = Color(0xFF6D4C41),
    trunkHighlight = Color(0xFF8D6E63),
    seed = Color(0xFF8B5E34),
    leafDeep = Color(0xFF0F766E),
    leafMid = Color(0xFF159A7C),
    leafLight = Color(0xFF4ADE80),
    blossom = Color(0xFFFFD6E0),
    fruit = Color(0xFFF59E0B),
    grass = Color(0xFF2D9B6E),
)

private val DarkTreePalette = TreePalette(
    skyTop = Color(0xFF0B1F1D),
    skyBottom = Color(0xFF14332F),
    sunGlow = Color(0x3399F6E4),
    sunCore = Color(0xFFCCFBF1),
    hillBack = Color(0xFF17453C),
    hillFront = Color(0xFF1B5E4F),
    soil = Color(0xFF3E2C22),
    trunk = Color(0xFF5D4037),
    trunkHighlight = Color(0xFF795548),
    seed = Color(0xFFA47551),
    leafDeep = Color(0xFF0D9488),
    leafMid = Color(0xFF14B8A6),
    leafLight = Color(0xFF5EEAD4),
    blossom = Color(0xFFFBCFE8),
    fruit = Color(0xFFFBBF24),
    grass = Color(0xFF2DD4BF),
)

@Composable
fun TreeIllustration(
    growthDays: Int,
    stage: TreeStage,
    grewToday: Boolean,
    modifier: Modifier = Modifier,
) {
    val palette = if (isSystemInDarkTheme()) DarkTreePalette else LightTreePalette

    // Continuous visual growth score so every single growth day produces a visible step upward.
    val targetDays = growthDays.toFloat().coerceIn(0f, 75f)
    val animatedDays by animateFloatAsState(
        targetValue = targetDays,
        animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing),
        label = "tree_growth_days",
    )

    val infinite = rememberInfiniteTransition(label = "tree_breeze")
    val swayPhase by infinite.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "sway",
    )
    val floatPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 6000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "float",
    )

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val groundY = h * 0.79f
        val centerX = w * 0.5f
        val unit = min(w, h)

        // 1. Sky gradient
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(palette.skyTop, palette.skyBottom),
                startY = 0f,
                endY = groundY,
            ),
        )

        // 2. Sun / moon glow
        val sunCenter = Offset(w * 0.78f, h * 0.22f)
        val sunPulse = if (grewToday) 1.12f + 0.05f * swayPhase else 1f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(palette.sunGlow, Color.Transparent),
                center = sunCenter,
                radius = unit * 0.28f * sunPulse,
            ),
            radius = unit * 0.28f * sunPulse,
            center = sunCenter,
        )
        drawCircle(
            color = palette.sunCore.copy(alpha = if (grewToday) 0.95f else 0.72f),
            radius = unit * 0.075f,
            center = sunCenter,
        )

        // 3. Soft distant hill
        val backHill = Path().apply {
            moveTo(0f, groundY + h * 0.03f)
            cubicTo(w * 0.25f, groundY - h * 0.08f, w * 0.6f, groundY + h * 0.04f, w, groundY - h * 0.05f)
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        drawPath(backHill, color = palette.hillBack)

        // 4. Foreground meadow hill
        val frontHill = Path().apply {
            moveTo(0f, groundY + h * 0.05f)
            quadraticTo(centerX, groundY - h * 0.07f, w, groundY + h * 0.05f)
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        drawPath(frontHill, color = palette.hillFront)

        // 5. Tree shadow on the hill
        val shadowScale = (0.28f + (animatedDays / 60f).coerceIn(0f, 1f) * 0.72f)
        drawOval(
            color = Color.Black.copy(alpha = 0.10f),
            topLeft = Offset(centerX - unit * 0.22f * shadowScale, groundY - unit * 0.015f),
            size = Size(unit * 0.44f * shadowScale, unit * 0.048f),
        )

        // 6. Small soil patch at the base
        drawOval(
            color = palette.soil,
            topLeft = Offset(centerX - unit * 0.14f, groundY - unit * 0.022f),
            size = Size(unit * 0.28f, unit * 0.055f),
        )

        // 7. Draw tree according to continuous growth
        val swayDeg = swayPhase * (1.2f + (animatedDays / 60f).coerceIn(0f, 1f) * 1.4f)
        when {
            animatedDays < 0.5f -> {
                drawSeed(centerX, groundY, unit, palette, swayPhase, grewToday)
            }

            animatedDays < 3f -> {
                val t = ((animatedDays - 0.5f) / 2.5f).coerceIn(0f, 1f)
                drawSprout(centerX, groundY, unit, t, palette, swayDeg * 1.6f)
            }

            animatedDays < 7f -> {
                val t = ((animatedDays - 3f) / 4f).coerceIn(0f, 1f)
                drawSeedling(centerX, groundY, unit, t, palette, swayDeg * 1.3f)
            }

            else -> {
                val treeProgress = ((animatedDays - 7f) / 53f).coerceIn(0f, 1f)
                val showBlossoms = stage.ordinal >= TreeStage.MATURE_TREE.ordinal || animatedDays >= 30f
                val showFruits = stage == TreeStage.ANCIENT_TREE || animatedDays >= 60f
                drawGrowingTree(
                    centerX = centerX,
                    groundY = groundY,
                    unit = unit,
                    progress = treeProgress,
                    palette = palette,
                    swayDeg = swayDeg,
                    showBlossoms = showBlossoms,
                    showFruits = showFruits,
                )
            }
        }

        // 8. Decorative grass tufts
        drawGrassTufts(centerX, groundY, unit, palette.grass, swayPhase, (animatedDays / 20f).coerceIn(0f, 1f))

        // 9. Gentle floating sparkles / pollen when watered today or mature
        if (grewToday || animatedDays >= 14f) {
            val particleCount = if (animatedDays >= 30f) 6 else 3
            for (i in 0 until particleCount) {
                val angle = floatPhase + i * (2 * PI / particleCount).toFloat()
                val px = centerX + cos(angle) * unit * (0.20f + (i % 3) * 0.08f)
                val py = groundY - unit * (0.28f + (i % 4) * 0.09f) + sin(angle * 1.3f) * unit * 0.03f
                val alpha = (0.35f + 0.35f * sin(angle * 2f)).coerceIn(0.15f, 0.75f)
                drawCircle(
                    color = (if (i % 2 == 0) palette.sunCore else palette.leafLight).copy(alpha = alpha),
                    radius = unit * (0.008f + (i % 2) * 0.004f),
                    center = Offset(px, py),
                )
            }
        }
    }
}

private fun DrawScope.drawSeed(
    centerX: Float,
    groundY: Float,
    unit: Float,
    palette: TreePalette,
    swayPhase: Float,
    grewToday: Boolean,
) {
    val seedW = unit * 0.09f
    val seedH = unit * 0.068f
    val bob = sin(swayPhase * PI.toFloat()) * unit * 0.004f
    val center = Offset(centerX, groundY - seedH * 0.32f + bob)

    if (grewToday) {
        drawCircle(
            color = palette.leafLight.copy(alpha = 0.28f),
            radius = unit * 0.09f,
            center = center,
        )
    }

    rotate(degrees = -18f + swayPhase * 2f, pivot = center) {
        drawOval(
            color = palette.seed,
            topLeft = Offset(center.x - seedW / 2f, center.y - seedH / 2f),
            size = Size(seedW, seedH),
        )
        // Little highlight on seed coat
        drawOval(
            color = palette.trunkHighlight.copy(alpha = 0.55f),
            topLeft = Offset(center.x - seedW * 0.22f, center.y - seedH * 0.28f),
            size = Size(seedW * 0.36f, seedH * 0.22f),
        )
    }

    // Tiny mound of earth covering the bottom
    drawOval(
        color = palette.soil,
        topLeft = Offset(centerX - unit * 0.09f, groundY - unit * 0.008f),
        size = Size(unit * 0.18f, unit * 0.032f),
    )
}

private fun DrawScope.drawSprout(
    centerX: Float,
    groundY: Float,
    unit: Float,
    progress: Float,
    palette: TreePalette,
    swayDeg: Float,
) {
    val stemHeight = unit * (0.10f + 0.09f * progress)
    val leafSize = unit * (0.045f + 0.035f * progress)

    rotate(degrees = swayDeg, pivot = Offset(centerX, groundY)) {
        val stemPath = Path().apply {
            moveTo(centerX, groundY)
            quadraticTo(
                centerX - unit * 0.015f,
                groundY - stemHeight * 0.5f,
                centerX,
                groundY - stemHeight,
            )
        }
        drawPath(
            path = stemPath,
            color = palette.leafMid,
            style = Stroke(width = unit * (0.018f + 0.006f * progress), cap = StrokeCap.Round),
        )

        val top = Offset(centerX, groundY - stemHeight)
        drawLeaf(
            base = top,
            length = leafSize,
            width = leafSize * 0.58f,
            angleDeg = -48f - 10f * progress,
            color = palette.leafLight,
        )
        drawLeaf(
            base = top,
            length = leafSize * 0.92f,
            width = leafSize * 0.54f,
            angleDeg = 46f + 10f * progress,
            color = palette.leafMid,
        )
    }
}

private fun DrawScope.drawSeedling(
    centerX: Float,
    groundY: Float,
    unit: Float,
    progress: Float,
    palette: TreePalette,
    swayDeg: Float,
) {
    val stemHeight = unit * (0.20f + 0.13f * progress)
    val leafScale = 0.065f + 0.025f * progress

    rotate(degrees = swayDeg, pivot = Offset(centerX, groundY)) {
        // Stem transitioning slightly toward bark tone
        val stemPath = Path().apply {
            moveTo(centerX, groundY)
            quadraticTo(
                centerX + unit * 0.012f,
                groundY - stemHeight * 0.5f,
                centerX,
                groundY - stemHeight,
            )
        }
        drawPath(
            path = stemPath,
            color = palette.trunk.copy(alpha = 0.4f + 0.45f * progress),
            style = Stroke(width = unit * (0.024f + 0.012f * progress), cap = StrokeCap.Round),
        )
        drawPath(
            path = stemPath,
            color = palette.leafDeep.copy(alpha = 0.5f * (1f - progress)),
            style = Stroke(width = unit * (0.020f + 0.008f * progress), cap = StrokeCap.Round),
        )

        val midY = groundY - stemHeight * 0.55f
        val upperY = groundY - stemHeight * 0.80f
        val topY = groundY - stemHeight

        // Lower pair
        drawLeaf(Offset(centerX, midY), unit * leafScale, unit * leafScale * 0.58f, -62f, palette.leafDeep)
        drawLeaf(Offset(centerX, midY + unit * 0.01f), unit * leafScale, unit * leafScale * 0.58f, 60f, palette.leafMid)

        // Upper pair
        drawLeaf(Offset(centerX, upperY), unit * leafScale * 0.92f, unit * leafScale * 0.55f, -45f, palette.leafMid)
        drawLeaf(Offset(centerX, upperY), unit * leafScale * 0.92f, unit * leafScale * 0.55f, 45f, palette.leafLight)

        // Crown bud / top leaves
        drawLeaf(Offset(centerX, topY), unit * leafScale * 0.8f, unit * leafScale * 0.5f, -10f, palette.leafLight)
        drawLeaf(Offset(centerX, topY), unit * leafScale * 0.72f, unit * leafScale * 0.46f, 22f, palette.leafLight)
    }
}

private fun DrawScope.drawGrowingTree(
    centerX: Float,
    groundY: Float,
    unit: Float,
    progress: Float,
    palette: TreePalette,
    swayDeg: Float,
    showBlossoms: Boolean,
    showFruits: Boolean,
) {
    // Trunk dimensions scale smoothly from Sapling (progress=0) to Ancient Tree (progress=1)
    val trunkHeight = unit * (0.29f + 0.19f * progress)
    val baseHalfWidth = unit * (0.028f + 0.036f * progress)
    val topHalfWidth = unit * (0.014f + 0.018f * progress)

    // Trunk + roots
    val trunkPath = Path().apply {
        moveTo(centerX - baseHalfWidth * (1.2f + 0.4f * progress), groundY + unit * 0.008f)
        quadraticTo(
            centerX - baseHalfWidth * 0.95f,
            groundY - trunkHeight * 0.35f,
            centerX - topHalfWidth,
            groundY - trunkHeight,
        )
        lineTo(centerX + topHalfWidth, groundY - trunkHeight)
        quadraticTo(
            centerX + baseHalfWidth * 0.95f,
            groundY - trunkHeight * 0.35f,
            centerX + baseHalfWidth * (1.2f + 0.4f * progress),
            groundY + unit * 0.008f,
        )
        close()
    }
    drawPath(trunkPath, color = palette.trunk)

    // Warm highlight strip on trunk
    drawRoundRect(
        color = palette.trunkHighlight.copy(alpha = 0.45f),
        topLeft = Offset(centerX - topHalfWidth * 0.4f, groundY - trunkHeight * 0.9f),
        size = Size(topHalfWidth * 0.7f, trunkHeight * 0.72f),
        cornerRadius = CornerRadius(unit * 0.01f, unit * 0.01f),
    )

    // Side branches
    val branchStroke = unit * (0.018f + 0.016f * progress)
    val branchOriginY = groundY - trunkHeight * 0.68f
    val leftBranchEnd = Offset(centerX - unit * (0.10f + 0.12f * progress), branchOriginY - unit * (0.06f + 0.06f * progress))
    val rightBranchEnd = Offset(centerX + unit * (0.10f + 0.12f * progress), branchOriginY - unit * (0.055f + 0.065f * progress))

    drawLine(
        color = palette.trunk,
        start = Offset(centerX, branchOriginY),
        end = leftBranchEnd,
        strokeWidth = branchStroke,
        cap = StrokeCap.Round,
    )
    drawLine(
        color = palette.trunk,
        start = Offset(centerX, branchOriginY + unit * 0.015f),
        end = rightBranchEnd,
        strokeWidth = branchStroke,
        cap = StrokeCap.Round,
    )

    // Swaying canopy
    val canopyCenterY = groundY - trunkHeight - unit * (0.03f + 0.02f * progress)
    val canopyScale = 0.55f + 0.62f * progress

    rotate(degrees = swayDeg, pivot = Offset(centerX, groundY - trunkHeight * 0.55f)) {
        // Deep back clusters
        drawCircle(
            color = palette.leafDeep,
            radius = unit * 0.13f * canopyScale,
            center = Offset(centerX - unit * 0.13f * canopyScale, canopyCenterY + unit * 0.03f * canopyScale),
        )
        drawCircle(
            color = palette.leafDeep,
            radius = unit * 0.125f * canopyScale,
            center = Offset(centerX + unit * 0.135f * canopyScale, canopyCenterY + unit * 0.025f * canopyScale),
        )
        drawCircle(
            color = palette.leafDeep,
            radius = unit * 0.145f * canopyScale,
            center = Offset(centerX, canopyCenterY - unit * 0.05f * canopyScale),
        )

        // Mid vibrant layer
        drawCircle(
            color = palette.leafMid,
            radius = unit * 0.115f * canopyScale,
            center = Offset(centerX - unit * 0.10f * canopyScale, canopyCenterY - unit * 0.02f * canopyScale),
        )
        drawCircle(
            color = palette.leafMid,
            radius = unit * 0.12f * canopyScale,
            center = Offset(centerX + unit * 0.10f * canopyScale, canopyCenterY - unit * 0.015f * canopyScale),
        )
        drawCircle(
            color = palette.leafMid,
            radius = unit * 0.13f * canopyScale,
            center = Offset(centerX, canopyCenterY - unit * 0.09f * canopyScale),
        )

        // Sunlit top highlights
        drawCircle(
            color = palette.leafLight.copy(alpha = 0.90f),
            radius = unit * 0.085f * canopyScale,
            center = Offset(centerX + unit * 0.045f * canopyScale, canopyCenterY - unit * 0.105f * canopyScale),
        )
        drawCircle(
            color = palette.leafLight.copy(alpha = 0.65f),
            radius = unit * 0.07f * canopyScale,
            center = Offset(centerX - unit * 0.075f * canopyScale, canopyCenterY - unit * 0.06f * canopyScale),
        )

        // Blossoms at Mature Tree+
        if (showBlossoms) {
            val blossomOffsets = listOf(
                Offset(-0.11f, -0.01f),
                Offset(0.09f, -0.06f),
                Offset(-0.03f, -0.12f),
                Offset(0.14f, 0.02f),
                Offset(-0.06f, 0.04f),
                Offset(0.02f, -0.03f),
            )
            blossomOffsets.forEachIndexed { idx, rel ->
                val center = Offset(
                    centerX + rel.x * unit * canopyScale,
                    canopyCenterY + rel.y * unit * canopyScale,
                )
                drawCircle(
                    color = palette.blossom,
                    radius = unit * (0.016f + (idx % 2) * 0.004f) * canopyScale.coerceAtMost(1.1f),
                    center = center,
                )
            }
        }

        // Warm golden fruits at Ancient Tree
        if (showFruits) {
            val fruitOffsets = listOf(
                Offset(-0.09f, 0.03f),
                Offset(0.08f, 0.02f),
                Offset(-0.01f, -0.06f),
                Offset(0.12f, -0.04f),
                Offset(-0.13f, -0.04f),
            )
            fruitOffsets.forEach { rel ->
                val center = Offset(
                    centerX + rel.x * unit * canopyScale,
                    canopyCenterY + rel.y * unit * canopyScale,
                )
                drawCircle(
                    color = palette.fruit,
                    radius = unit * 0.020f,
                    center = center,
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.5f),
                    radius = unit * 0.006f,
                    center = Offset(center.x - unit * 0.005f, center.y - unit * 0.005f),
                )
            }
        }
    }
}

private fun DrawScope.drawLeaf(
    base: Offset,
    length: Float,
    width: Float,
    angleDeg: Float,
    color: Color,
) {
    rotate(degrees = angleDeg, pivot = base) {
        val path = Path().apply {
            moveTo(base.x, base.y)
            quadraticTo(base.x - width, base.y - length * 0.48f, base.x, base.y - length)
            quadraticTo(base.x + width, base.y - length * 0.48f, base.x, base.y)
            close()
        }
        drawPath(path, color = color)
    }
}

private fun DrawScope.drawGrassTufts(
    centerX: Float,
    groundY: Float,
    unit: Float,
    color: Color,
    swayPhase: Float,
    richness: Float,
) {
    val positions = listOf(-0.34f, -0.22f, 0.21f, 0.33f)
    positions.forEachIndexed { idx, relX ->
        val baseX = centerX + unit * relX
        val baseY = groundY + unit * (0.015f + (idx % 2) * 0.01f)
        val bladeH = unit * (0.032f + richness * 0.018f)
        val sway = swayPhase * unit * 0.006f
        for (b in -1..1) {
            val endX = baseX + b * unit * 0.018f + sway
            drawLine(
                color = color.copy(alpha = 0.72f),
                start = Offset(baseX, baseY),
                end = Offset(endX, baseY - bladeH + kotlin.math.abs(b) * unit * 0.007f),
                strokeWidth = unit * 0.008f,
                cap = StrokeCap.Round,
            )
        }
    }
}
