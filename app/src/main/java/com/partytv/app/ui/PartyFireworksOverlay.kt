package com.partytv.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private enum class FireworkStyle {
    DOUBLE_RING,
    WILLOW_PALM,
    PEONY_BURST
}

private data class SparkRay(
    val angleRad: Float,
    val speedScale: Float,
    val lengthScale: Float,
    val hasSubSpark: Boolean
)

private data class FireworkBurst(
    val cxFrac: Float,
    val cyFrac: Float,
    val startDelaySec: Float,
    val periodSec: Float,
    val primaryColor: Color,
    val secondaryColor: Color,
    val maxRadiusFrac: Float,
    val sparkRays: List<SparkRay>,
    val style: FireworkStyle
)

private data class ConfettiFlake(
    val xFrac: Float,
    val startYFrac: Float,
    val fallSpeed: Float,
    val swayAmp: Float,
    val swayFreq: Float,
    val phase: Float,
    val widthDp: Float,
    val heightDp: Float,
    val color: Color
)

/**
 * Overlay plein écran de feux d'artifice multi-étages et pluie de confettis dorés
 * encadrant les écrans de victoire TV sans jamais masquer le podium central.
 */
@Composable
fun PartyFireworksOverlay(
    modifier: Modifier = Modifier,
    luxuryGoldOnly: Boolean = false
) {
    val burstSeed = remember { (System.nanoTime() and 0x7fffffffL).toInt() }
    val bursts = remember(luxuryGoldOnly, burstSeed) {
        val pairs = if (luxuryGoldOnly) {
            listOf(
                Color(0xFFF6DC86) to Color(0xFFD4AF37),
                Color(0xFFFFE7A3) to Color(0xFFF59E0B),
                Color(0xFFFDE68A) to Color(0xFFFFFFFF),
                Color(0xFFD4AF37) to Color(0xFFFDFBF7)
            )
        } else {
            listOf(
                Color(0xFFFFE082) to Color(0xFFFF6E40),
                Color(0xFF7EE7FF) to Color(0xFFFFFFFF),
                Color(0xFFFF5C93) to Color(0xFFFFE082),
                Color(0xFFC084FC) to Color(0xFF7EE7FF),
                Color(0xFF6EE7B7) to Color(0xFFFEF08A),
                Color(0xFFFCD34D) to Color(0xFFFFFFFF)
            )
        }
        val rng = Random(burstSeed)
        val styles = listOf(
            FireworkStyle.PEONY_BURST,
            FireworkStyle.WILLOW_PALM,
            FireworkStyle.DOUBLE_RING,
            FireworkStyle.PEONY_BURST,
            FireworkStyle.DOUBLE_RING,
            FireworkStyle.WILLOW_PALM
        )
        val slots = listOf(
            Triple(0.068f, 0.19f, 0.125f),
            Triple(0.932f, 0.21f, 0.125f),
            Triple(0.072f, 0.50f, 0.115f),
            Triple(0.928f, 0.51f, 0.115f),
            Triple(0.068f, 0.81f, 0.110f),
            Triple(0.932f, 0.79f, 0.110f)
        )
        slots.mapIndexed { idx, (bx, by, rad) ->
            val st = styles[idx % styles.size]
            val rayCount = when (st) {
                FireworkStyle.WILLOW_PALM -> 16
                FireworkStyle.DOUBLE_RING -> 22
                FireworkStyle.PEONY_BURST -> 28
            }
            val sparkRays = List(rayCount) { r ->
                val jitter = (rng.nextFloat() - 0.5f) * (1.4f / rayCount)
                SparkRay(
                    angleRad = ((2.0 * PI * r / rayCount) + jitter).toFloat(),
                    speedScale = when (st) {
                        FireworkStyle.WILLOW_PALM -> 0.82f + rng.nextFloat() * 0.36f
                        FireworkStyle.PEONY_BURST -> 0.52f + rng.nextFloat() * 0.65f
                        FireworkStyle.DOUBLE_RING -> 0.84f + rng.nextFloat() * 0.28f
                    },
                    lengthScale = 0.70f + rng.nextFloat() * 0.50f,
                    hasSubSpark = rng.nextFloat() < 0.65f
                )
            }
            val (c1, c2) = pairs[idx % pairs.size]
            FireworkBurst(
                cxFrac = (bx + (rng.nextFloat() - 0.5f) * 0.02f).coerceIn(0.05f, 0.95f),
                cyFrac = (by + (rng.nextFloat() - 0.5f) * 0.03f).coerceIn(0.12f, 0.85f),
                startDelaySec = idx * 0.42f,
                periodSec = 2.4f + (idx % 3) * 0.40f,
                primaryColor = c1,
                secondaryColor = c2,
                maxRadiusFrac = rad,
                sparkRays = sparkRays,
                style = st
            )
        }
    }

    val confetti = remember(luxuryGoldOnly) {
        val rng = Random(777)
        val colors = if (luxuryGoldOnly) {
            listOf(
                Color(0xFFF6DC86),
                Color(0xFFD4AF37),
                Color(0xFFFDF3C7),
                Color(0xFFB88E28)
            )
        } else {
            listOf(
                Color(0xFFF6DC86),
                Color(0xFFD4AF37),
                Color(0xFFFF4D8D),
                Color(0xFF38BDF8),
                Color(0xFFFDFBF7)
            )
        }
        List(24) { idx ->
            val onLeft = idx % 2 == 0
            val x = if (onLeft) 0.02f + rng.nextFloat() * 0.08f else 0.90f + rng.nextFloat() * 0.08f
            ConfettiFlake(
                xFrac = x,
                startYFrac = rng.nextFloat(),
                fallSpeed = 0.09f + rng.nextFloat() * 0.11f,
                swayAmp = 6f + rng.nextFloat() * 14f,
                swayFreq = 1.6f + rng.nextFloat() * 2.0f,
                phase = rng.nextFloat() * 6.28f,
                widthDp = 4f + rng.nextFloat() * 4f,
                heightDp = 2.2f + rng.nextFloat() * 2.5f,
                color = colors[idx % colors.size]
            )
        }
    }

    var elapsedSec by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(Unit) {
        var firstNs = -1L
        while (true) {
            withFrameNanos { ns ->
                if (firstNs < 0L) firstNs = ns
                elapsedSec = ((ns - firstNs) / 1_000_000_000f)
            }
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        // Paillettes losanges or & champagne (aucun carré CSS plat)
        for (c in confetti) {
            val yFrac = (c.startYFrac + elapsedSec * c.fallSpeed) % 1.12f - 0.06f
            val cx = c.xFrac * w + sin(elapsedSec * c.swayFreq + c.phase) * c.swayAmp
            val cy = yFrac * h
            val rotDeg = (elapsedSec * 90f + c.phase * 40f) % 360f
            val flakeAlpha = (0.50f + 0.38f * sin(elapsedSec * 3f + c.phase)).coerceIn(0.25f, 0.90f)
            val rx = c.widthDp.dp.toPx() * 0.65f
            val ry = c.heightDp.dp.toPx() * 0.95f
            rotate(degrees = rotDeg, pivot = Offset(cx, cy)) {
                val diamond = Path().apply {
                    moveTo(cx, cy - ry)
                    lineTo(cx + rx, cy)
                    lineTo(cx, cy + ry)
                    lineTo(cx - rx, cy)
                    close()
                }
                drawPath(path = diamond, color = c.color.copy(alpha = flakeAlpha))
            }
        }

        // Layered pyrotechnic chrysanthemum & double-ring bursts
        for (b in bursts) {
            val tLocal = elapsedSec - b.startDelaySec
            if (tLocal < 0f) continue
            val cycle = (tLocal % b.periodSec) / b.periodSec
            if (cycle > 0.86f) continue
            val p = (cycle / 0.86f).coerceIn(0f, 1f)
            if (p < 0.06f) continue
            val easeOut = 1f - (1f - p) * (1f - p) * (1f - p)
            val alpha = ((1f - p) * 1.25f).coerceIn(0f, 1f)
            val bloomFade = (easeOut * 2.8f).coerceIn(0.25f, 1f)

            val center = Offset(b.cxFrac * w, b.cyFrac * h)
            val maxRadius = h * b.maxRadiusFrac
            val gravMult = when (b.style) {
                FireworkStyle.WILLOW_PALM -> 0.16f
                FireworkStyle.PEONY_BURST -> 0.045f
                FireworkStyle.DOUBLE_RING -> 0.065f
            }
            val gravity = h * gravMult * p * p

            val glowRadius = (maxRadius * (0.42f + 0.45f * easeOut)).coerceAtLeast(22f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        b.primaryColor.copy(alpha = alpha * 0.28f),
                        b.secondaryColor.copy(alpha = alpha * 0.14f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = glowRadius
                ),
                radius = glowRadius,
                center = center
            )

            for (ray in b.sparkRays) {
                val dist = maxRadius * easeOut * ray.speedScale
                val px = center.x + cos(ray.angleRad) * dist
                val py = center.y + sin(ray.angleRad) * dist + gravity * ray.speedScale
                val sparkle = if (ray.hasSubSpark && ((elapsedSec * 14f + ray.angleRad * 10f).toInt() % 2 == 0)) {
                    alpha
                } else {
                    alpha * 0.85f
                }
                val headR = (4.4f * bloomFade * (1f - p * 0.22f)).coerceAtLeast(1.8f)

                when (b.style) {
                    FireworkStyle.WILLOW_PALM -> {
                        val tailDist = dist * 0.24f
                        val tailPx = center.x + cos(ray.angleRad) * tailDist
                        val tailPy = center.y + sin(ray.angleRad) * tailDist + gravity * ray.speedScale * 0.18f
                        val ctrlX = (tailPx + px) * 0.5f + cos(ray.angleRad) * dist * 0.12f
                        val ctrlY = (tailPy + py) * 0.5f - gravity * ray.speedScale * 0.34f
                        val arcPath = Path().apply {
                            moveTo(tailPx, tailPy)
                            quadraticTo(ctrlX, ctrlY, px, py)
                        }
                        drawPath(
                            path = arcPath,
                            brush = Brush.linearGradient(
                                colors = listOf(Color.Transparent, Color(0xFFFFD54F).copy(alpha = alpha * 0.78f * bloomFade), Color.White.copy(alpha = alpha * 0.94f)),
                                start = Offset(tailPx, tailPy),
                                end = Offset(px, py)
                            ),
                            style = androidx.compose.ui.graphics.drawscope.Stroke(width = (3.4f * bloomFade).coerceAtLeast(1.5f), cap = StrokeCap.Round)
                        )
                    }
                    FireworkStyle.PEONY_BURST -> {
                        val tipTail = dist * 0.65f
                        val tx = center.x + cos(ray.angleRad) * tipTail
                        val ty = center.y + sin(ray.angleRad) * tipTail + gravity * ray.speedScale * 0.62f
                        drawLine(
                            brush = Brush.linearGradient(
                                colors = listOf(Color.Transparent, b.primaryColor.copy(alpha = alpha * 0.88f * bloomFade)),
                                start = Offset(tx, ty),
                                end = Offset(px, py)
                            ),
                            start = Offset(tx, ty),
                            end = Offset(px, py),
                            strokeWidth = (3.0f * ray.lengthScale * bloomFade).coerceAtLeast(1.4f),
                            cap = StrokeCap.Round
                        )
                        val midDist = dist * 0.42f
                        val mx = center.x + cos(ray.angleRad + 0.18f) * midDist
                        val my = center.y + sin(ray.angleRad + 0.18f) * midDist + gravity * 0.32f
                        drawCircle(color = Color(0xFFFFF3C4).copy(alpha = sparkle * 0.90f), radius = headR * 0.78f, center = Offset(mx, my))
                    }
                    FireworkStyle.DOUBLE_RING -> {
                        val outerTail = dist * 0.48f
                        val ox = center.x + cos(ray.angleRad) * outerTail
                        val oy = center.y + sin(ray.angleRad) * outerTail + gravity * ray.speedScale * 0.48f
                        drawLine(
                            brush = Brush.linearGradient(
                                colors = listOf(Color.Transparent, b.primaryColor.copy(alpha = alpha * 0.90f * bloomFade)),
                                start = Offset(ox, oy),
                                end = Offset(px, py)
                            ),
                            start = Offset(ox, oy),
                            end = Offset(px, py),
                            strokeWidth = (2.6f * bloomFade).coerceAtLeast(1.1f),
                            cap = StrokeCap.Round
                        )
                        val innerDist = dist * 0.56f
                        val ix = center.x + cos(ray.angleRad + 0.14f) * innerDist
                        val iy = center.y + sin(ray.angleRad + 0.14f) * innerDist + gravity * 0.40f
                        drawCircle(color = b.secondaryColor.copy(alpha = sparkle * 0.85f), radius = 1.9f * bloomFade, center = Offset(ix, iy))
                    }
                }

                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(b.primaryColor.copy(alpha = sparkle * 0.52f), Color.Transparent),
                        center = Offset(px, py),
                        radius = headR * 2.8f
                    ),
                    radius = headR * 2.8f,
                    center = Offset(px, py)
                )
                drawCircle(
                    color = Color.White.copy(alpha = sparkle),
                    radius = headR * 0.85f,
                    center = Offset(px, py)
                )
            }
        }
    }
}
