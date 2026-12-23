package com.partytv.app.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp

enum class CardSuit { PIQUE, COEUR, CARREAU, TREFLE }
enum class CardRank { R1, R2, R3, R4, R5, R6, R7, R8, R9, R10, V, D, R, A, J }

/**
 * Dynamic 2:3 PlayingCard compositor for PartyTV (Fire TV Stick 1GB friendly).
 * Layers:
 * 1) carte_base_vierge.png
 * 2) Top-left & 180Â°-rotated bottom-right corner indices (rank + 65% suit)
 * 3) Center pip grid (1..10) or full-height (75-80%) character art (V, D, R, J)
 */
@Composable
fun PlayingCard(
    suit: CardSuit,
    rank: CardRank,
    basePainter: Painter,
    rankPainter: Painter,
    suitPainter: Painter?,
    characterPainter: Painter? = null,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.aspectRatio(2f / 3f)
    ) {
        // Layer 1: Base card frame
        Image(
            painter = basePainter,
            contentDescription = null,
            contentScale = ContentScale.FillBounds,
            modifier = Modifier.fillMaxSize()
        )

        val isCourt = characterPainter != null && rank in listOf(CardRank.V, CardRank.D, CardRank.R, CardRank.J)

        // Layer 2: Top-left corner index (dark pill only over full-bleed court illustrations)
        CornerIndex(
            rankPainter = rankPainter,
            suitPainter = if (rank == CardRank.J) null else suitPainter,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 32.dp, top = 24.dp)
                .then(
                    if (isCourt) Modifier.background(Color(0xD80A0A0D), RoundedCornerShape(4.dp)).padding(horizontal = 3.dp, vertical = 2.dp)
                    else Modifier
                )
        )

        // Layer 2: Bottom-right corner index (rotated 180°)
        CornerIndex(
            rankPainter = rankPainter,
            suitPainter = if (rank == CardRank.J) null else suitPainter,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 32.dp, bottom = 24.dp)
                .rotate(180f)
                .then(
                    if (isCourt) Modifier.background(Color(0xD80A0A0D), RoundedCornerShape(4.dp)).padding(horizontal = 3.dp, vertical = 2.dp)
                    else Modifier
                )
        )

        // Layer 3: Center zone (bounded inside corners; Ace & Pip cards include Art Deco filigree)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 42.dp, vertical = 44.dp),
            contentAlignment = Alignment.Center
        ) {
            if (isCourt) {
                Image(
                    painter = characterPainter!!,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxHeight(0.86f)
                )
            } else if (suitPainter != null) {
                PipGrid(rank = rank, suitPainter = suitPainter)
            }
        }
    }
}

@Composable
private fun CornerIndex(
    rankPainter: Painter,
    suitPainter: Painter?,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Image(
            painter = rankPainter,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier.width(22.dp).height(26.dp)
        )
        if (suitPainter != null) {
            Spacer(modifier = Modifier.height(3.dp))
            Image(
                painter = suitPainter,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

@Composable
private fun PipGrid(rank: CardRank, suitPainter: Painter) {
    val pipPositions: List<Triple<Float, Float, Boolean>> = when (rank) {
        CardRank.R1, CardRank.A -> listOf(Triple(0.5f, 0.5f, false))
        CardRank.R2 -> listOf(Triple(0.5f, 0.22f, false), Triple(0.5f, 0.78f, true))
        CardRank.R3 -> listOf(Triple(0.5f, 0.20f, false), Triple(0.5f, 0.50f, false), Triple(0.5f, 0.80f, true))
        CardRank.R4 -> listOf(
            Triple(0.30f, 0.22f, false), Triple(0.70f, 0.22f, false),
            Triple(0.30f, 0.78f, true), Triple(0.70f, 0.78f, true)
        )
        CardRank.R5 -> listOf(
            Triple(0.30f, 0.22f, false), Triple(0.70f, 0.22f, false),
            Triple(0.50f, 0.50f, false),
            Triple(0.30f, 0.78f, true), Triple(0.70f, 0.78f, true)
        )
        CardRank.R6 -> listOf(
            Triple(0.30f, 0.20f, false), Triple(0.70f, 0.20f, false),
            Triple(0.30f, 0.50f, false), Triple(0.70f, 0.50f, false),
            Triple(0.30f, 0.80f, true), Triple(0.70f, 0.80f, true)
        )
        CardRank.R7 -> listOf(
            Triple(0.30f, 0.20f, false), Triple(0.70f, 0.20f, false),
            Triple(0.50f, 0.35f, false),
            Triple(0.30f, 0.50f, false), Triple(0.70f, 0.50f, false),
            Triple(0.30f, 0.80f, true), Triple(0.70f, 0.80f, true)
        )
        CardRank.R8 -> listOf(
            Triple(0.30f, 0.20f, false), Triple(0.70f, 0.20f, false),
            Triple(0.50f, 0.35f, false),
            Triple(0.30f, 0.50f, false), Triple(0.70f, 0.50f, false),
            Triple(0.50f, 0.65f, true),
            Triple(0.30f, 0.80f, true), Triple(0.70f, 0.80f, true)
        )
        CardRank.R9 -> listOf(
            Triple(0.30f, 0.16f, false), Triple(0.70f, 0.16f, false),
            Triple(0.30f, 0.38f, false), Triple(0.70f, 0.38f, false),
            Triple(0.50f, 0.50f, false),
            Triple(0.30f, 0.62f, true), Triple(0.70f, 0.62f, true),
            Triple(0.30f, 0.84f, true), Triple(0.70f, 0.84f, true)
        )
        CardRank.R10 -> listOf(
            Triple(0.30f, 0.16f, false), Triple(0.70f, 0.16f, false),
            Triple(0.50f, 0.27f, false),
            Triple(0.30f, 0.38f, false), Triple(0.70f, 0.38f, false),
            Triple(0.30f, 0.62f, true), Triple(0.70f, 0.62f, true),
            Triple(0.50f, 0.73f, true),
            Triple(0.30f, 0.84f, true), Triple(0.70f, 0.84f, true)
        )
        else -> emptyList()
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isAce = rank == CardRank.R1 || rank == CardRank.A
        if (isAce) {
            androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
                val c = androidx.compose.ui.geometry.Offset(size.width / 2f, size.height / 2f)
                val rOuter = size.minDimension * 0.44f
                val rInner = size.minDimension * 0.34f
                val gold = Color(0xFFD4AF37)
                drawCircle(
                    brush = androidx.compose.ui.graphics.Brush.radialGradient(
                        listOf(gold.copy(alpha = 0.16f), Color.Transparent),
                        center = c,
                        radius = rOuter * 1.15f
                    ),
                    radius = rOuter * 1.15f,
                    center = c
                )
                drawCircle(color = gold.copy(alpha = 0.55f), radius = rOuter, center = c, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.6.dp.toPx()))
                drawCircle(color = gold.copy(alpha = 0.32f), radius = rInner, center = c, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 0.9.dp.toPx()))
                val diamond = androidx.compose.ui.graphics.Path().apply {
                    moveTo(c.x, c.y - rOuter * 1.12f)
                    lineTo(c.x + rOuter * 1.12f, c.y)
                    lineTo(c.x, c.y + rOuter * 1.12f)
                    lineTo(c.x - rOuter * 1.12f, c.y)
                    close()
                }
                drawPath(diamond, color = gold.copy(alpha = 0.28f), style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.dp.toPx()))
            }
        }
        val pipSize = if (isAce) maxWidth * 0.46f else maxWidth * 0.22f
        pipPositions.forEach { (nx, ny, flipped) ->
            Image(
                painter = suitPainter,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .size(pipSize)
                    .offset(x = maxWidth * nx - pipSize / 2f, y = maxHeight * ny - pipSize / 2f)
                    .rotate(if (flipped) 180f else 0f)
            )
        }
    }
}
