package com.partytv.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.partytv.app.games.poker.PokerCard
import com.partytv.app.games.poker.PokerPlayerView
import com.partytv.app.games.poker.PokerStatePayload
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private data class PipPoint(val xFrac: Float, val yFrac: Float, val flipped: Boolean = false)

private fun pokerPipCoords(rank: Int): List<PipPoint> = when (rank) {
    2 -> listOf(PipPoint(0.50f, 0.25f, false), PipPoint(0.50f, 0.75f, true))
    3 -> listOf(PipPoint(0.50f, 0.23f, false), PipPoint(0.50f, 0.50f, false), PipPoint(0.50f, 0.77f, true))
    4 -> listOf(
        PipPoint(0.24f, 0.22f, false), PipPoint(0.76f, 0.22f, false),
        PipPoint(0.24f, 0.78f, true), PipPoint(0.76f, 0.78f, true)
    )
    5 -> pokerPipCoords(4) + PipPoint(0.50f, 0.50f, false)
    6 -> listOf(
        PipPoint(0.24f, 0.20f, false), PipPoint(0.76f, 0.20f, false),
        PipPoint(0.24f, 0.50f, false), PipPoint(0.76f, 0.50f, false),
        PipPoint(0.24f, 0.80f, true), PipPoint(0.76f, 0.80f, true)
    )
    7 -> pokerPipCoords(6) + PipPoint(0.50f, 0.35f, false)
    8 -> pokerPipCoords(6) + listOf(PipPoint(0.50f, 0.35f, false), PipPoint(0.50f, 0.65f, true))
    9 -> listOf(
        PipPoint(0.24f, 0.16f, false), PipPoint(0.76f, 0.16f, false),
        PipPoint(0.24f, 0.38f, false), PipPoint(0.76f, 0.38f, false),
        PipPoint(0.50f, 0.50f, false),
        PipPoint(0.24f, 0.62f, true), PipPoint(0.76f, 0.62f, true),
        PipPoint(0.24f, 0.84f, true), PipPoint(0.76f, 0.84f, true)
    )
    10 -> listOf(
        PipPoint(0.24f, 0.16f, false), PipPoint(0.76f, 0.16f, false),
        PipPoint(0.50f, 0.27f, false),
        PipPoint(0.24f, 0.38f, false), PipPoint(0.76f, 0.38f, false),
        PipPoint(0.24f, 0.62f, true), PipPoint(0.76f, 0.62f, true),
        PipPoint(0.50f, 0.73f, true),
        PipPoint(0.24f, 0.84f, true), PipPoint(0.76f, 0.84f, true)
    )
    else -> emptyList()
}

private fun isFemaleFrenchName(name: String): Boolean =
    name.trim().lowercase() in setOf(
        "chloé", "sarah", "emma", "léa", "julie", "camille", "manon",
        "clara", "zoé", "alice", "laura", "marie", "lucie", "inès", "jade"
    )

@Composable
fun PokerTvScreen(state: PokerStatePayload?) {
    // Table 4K Speakeasy (bois chaud, cuir capitonné, laiton & feutre bleu roi harmonisé au lobby)
    val tableBmp = rememberAssetImage("tv/tex/poker_table_saloon.jpg", 1920, 1080)
    val plaqueBmp = rememberAssetImage("tv/tex/poker_plaque.png", 960, 420)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF140A06))
    ) {
        if (tableBmp != null) {
            Image(
                bitmap = tableBmp,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }

        if (state == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "POKER ROYALE — Préparation de la table...",
                    color = Color(0xFFF7D788),
                    fontSize = 26.sp,
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold
                )
            }
            return@Box
        }

        val total = state.players.size
        val isShowdown = state.phase == "SHOWDOWN"
        val winnerIds = state.winners.map { it.playerId }.toSet()
        val winCardsSet = state.winningCards.toSet()

        if (state.phase != "GAME_OVER" && !state.isPaused) {
            // Top-Left HUD (compact so top seat stays roomy)
            Column(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 26.dp, top = 16.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Brush.verticalGradient(listOf(Color(0xD933190D), Color(0xEE180B05))))
                    .border(1.2.dp, Color(0x99D4A853), RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "POKER ROYALE",
                        color = Color(0xFFF7D788),
                        fontSize = 19.sp,
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.2.sp
                    )
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0xCC1A0C08))
                            .border(1.dp, Color(0xFFD4A853), RoundedCornerShape(6.dp))
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "EN DIRECT",
                            color = Color(0xFFF7D788),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Canvas(modifier = Modifier.size(width = 44.dp, height = 12.dp)) {
                        for (i in 0 until 4) {
                            val cx = 5.dp.toPx() + i * 11.dp.toPx()
                            val cy = size.height / 2f
                            val r = 3.5.dp.toPx()
                            val path = Path().apply {
                                moveTo(cx, cy - r)
                                lineTo(cx + r, cy)
                                lineTo(cx, cy + r)
                                lineTo(cx - r, cy)
                                close()
                            }
                            drawPath(path, color = Color(0xFFD4A853))
                        }
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Main #${state.handNumber} • Blindes ${state.sb} / ${state.bb}",
                    color = Color(0xFFDFD2BE),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            // Top-Right Mode Pill + Live Countdown
            val activeInHandCount = state.players.count { !it.folded && (it.stack > 0 || it.cardsCount > 0) }
            val phaseLabelFr = when (state.phase) {
                "PREFLOP" -> "PRÉ-FLOP"
                "FLOP" -> "FLOP"
                "TURN" -> "TURN"
                "RIVER" -> "RIVER"
                "SHOWDOWN" -> "ABATTAGE"
                else -> "FIN"
            }
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = 26.dp, top = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (state.turnRemainingMs != null) {
                    val remSec = ((state.turnRemainingMs + 999L) / 1000L).coerceAtLeast(0L)
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (remSec <= 5L) Color(0xFF6B1410) else Color(0xEE2B1609))
                            .border(1.5.dp, if (remSec <= 5L) Color(0xFFFF6B6B) else Color(0xFFF7D788), RoundedCornerShape(50))
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = "${remSec}s",
                            color = if (remSec <= 5L) Color(0xFFFFD4D4) else Color(0xFFF7D788),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Black
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Brush.verticalGradient(listOf(Color(0xFF4E2918), Color(0xFF190A05))))
                        .border(1.5.dp, Color(0xFFE5C47A), RoundedCornerShape(50))
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = "${state.formatLabel} • $phaseLabelFr • $activeInHandCount EN JEU",
                        color = Color(0xFFF7D788),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }

            // 1) Elliptical Saloon Seats FIRST in Z-order so Center Board + Showdown Banner never sit behind hole cards
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val density = LocalDensity.current
                val wPx = with(density) { maxWidth.toPx() }
                val hPx = with(density) { maxHeight.toPx() }
                val centerY = hPx * 0.484f

                // Saloon table outer rim -> clamped within 28dp TV overscan safe-zone
                val rxOuter = wPx * 0.376f
                val ryOuter = hPx * 0.374f

                // Keep 34x48dp hole cards centered cleanly inside open blue felt (never touching leather rail, plaques, or board)
                val rxCards = if (total <= 4) wPx * 0.228f else if (total <= 6) wPx * 0.244f else wPx * 0.250f
                val ryCards = if (total <= 4) hPx * 0.178f else hPx * 0.176f

                val compact = total >= 7
                val safeEdgePx = with(density) { 28.dp.toPx() }.roundToInt()

                state.players.forEachIndexed { idx, p ->
                    val angle = PI / 2.0 + (idx.toDouble() / total.coerceAtLeast(1)) * PI * 2.0
                    val cosA = cos(angle).toFloat()
                    val sinA = sin(angle).toFloat()

                    val px = wPx / 2f + cosA * rxOuter
                    val py = centerY + sinA * ryOuter
                    val plateW = with(density) { (if (compact) 166.dp else 196.dp).toPx() }
                    val plateH = with(density) { 62.dp.toPx() }
                    val maxX = (wPx - plateW - safeEdgePx).roundToInt().coerceAtLeast(safeEdgePx)
                    val finalX = (px - plateW / 2f).roundToInt().coerceIn(safeEdgePx, maxX)
                    Box(
                        modifier = Modifier.offset {
                            IntOffset(finalX, (py - plateH / 2f).roundToInt())
                        }
                    ) {
                        PokerNameplate(
                            player = p,
                            isTurn = p.id == state.currentTurnId,
                            isWinner = isShowdown && p.id in winnerIds,
                            compact = compact,
                            alignRight = cosA > 0.35f
                        )
                    }

                    // Cards strictly inside open blue felt
                    val cxCards = wPx / 2f + cosA * rxCards
                    val cyCards = centerY + sinA * ryCards
                    val cardGroupW = with(density) { 66.dp.toPx() }
                    val cardGroupH = with(density) { 50.dp.toPx() }
                    Box(
                        modifier = Modifier.offset {
                            IntOffset((cxCards - cardGroupW / 2f).roundToInt(), (cyCards - cardGroupH / 2f).roundToInt())
                        }
                    ) {
                        PokerHoleCards(
                            player = p,
                            tiltOffset = ((idx % 3) - 1) * 2f,
                            isShowdown = isShowdown,
                            winCardsSet = winCardsSet
                        )
                    }

                    // Active round Bet Chips & Dealer Button anchored cleanly on open felt without overlapping center pot/flop
                    if (!p.folded && (p.isDealer || (p.currentBet > 0 && !isShowdown))) {
                        val isTopOrBot = abs(cosA) < 0.35f
                        val isMidSide = !isTopOrBot && abs(sinA) < 0.35f
                        val signX = if (cosA < 0f) -1f else 1f
                        val bx = when {
                            isTopOrBot -> cxCards + with(density) { 78.dp.toPx() }
                            isMidSide -> cxCards
                            else -> wPx / 2f + signX * maxOf(abs(cosA) * (wPx * 0.202f), wPx * 0.178f)
                        }
                        val by = when {
                            isTopOrBot -> cyCards
                            isMidSide -> cyCards - with(density) { 46.dp.toPx() }
                            else -> {
                                val vShift = with(density) { (if (sinA < 0f) -26.dp else 28.dp).toPx() }
                                (cyCards + vShift).coerceIn(hPx * 0.315f, hPx * 0.635f)
                            }
                        }
                        val chipW = with(density) { 72.dp.toPx() }
                        val chipH = with(density) { 28.dp.toPx() }
                        Box(
                            modifier = Modifier.offset {
                                IntOffset((bx - chipW / 2f).roundToInt(), (by - chipH / 2f).roundToInt())
                            },
                            contentAlignment = Alignment.Center
                        ) {
                            PokerBetAndDealerOnFelt(
                                player = p,
                                showBet = p.currentBet > 0 && !isShowdown
                            )
                        }
                    }
                }
            }

            // 2) Center Pot / Showdown Banner + 5 Community Cards ON TOP cleanly centered inside felt
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .offset(y = (-6).dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (isShowdown && state.winners.isNotEmpty()) {
                    val remShow = ((state.turnRemainingMs ?: 0L) + 999L) / 1000L
                    val winHeadline = if (state.winners.size == 1) {
                        "${state.winners[0].name} remporte ${formatPokerChips(state.winners[0].amount)}\u00A0!"
                    } else {
                        state.winners.joinToString(" · ") { "${it.name} +${formatPokerChips(it.amount)}" }
                    }
                    val handLabel = state.winners.first().handName
                    val timerTxt = if (remShow > 0) " • Prochaine main dans ${remShow}s" else ""
                    Box(
                        modifier = Modifier
                            .shadow(16.dp, RoundedCornerShape(12.dp), ambientColor = Color(0xFFF7CF73), spotColor = Color(0xFFF7CF73))
                            .clip(RoundedCornerShape(12.dp))
                            .background(Brush.verticalGradient(listOf(Color(0xFA3B1C0D), Color(0xFC1A0C06))))
                            .border(2.dp, Color(0xFFF7CF73), RoundedCornerShape(12.dp))
                            .padding(horizontal = 18.dp, vertical = 4.dp)
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = winHeadline,
                                color = Color(0xFFF7CF73),
                                fontSize = 15.sp,
                                fontFamily = FontFamily.Serif,
                                fontWeight = FontWeight.Black
                            )
                            Text(
                                text = "$handLabel$timerTxt",
                                color = Color(0xFFFFF4DC),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .shadow(10.dp, RoundedCornerShape(10.dp))
                                .clip(RoundedCornerShape(10.dp))
                                .background(Brush.horizontalGradient(listOf(Color(0xFFA8792D), Color(0xFFF2D279), Color(0xFFA8792D))))
                                .border(1.5.dp, Color(0xFFFFF0BD), RoundedCornerShape(10.dp))
                                .padding(horizontal = 22.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "POT TOTAL : ${formatPokerChips(state.pot)}",
                                color = Color(0xFF231206),
                                fontSize = 16.sp,
                                fontFamily = FontFamily.Serif,
                                fontWeight = FontWeight.Black
                            )
                        }
                        if (state.pot > 0) {
                            DynamicPotChipsRow(pot = state.pot)
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .shadow(10.dp, RoundedCornerShape(12.dp))
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0x9E081C2E))
                        .border(1.4.dp, Color(0xAAD4A853), RoundedCornerShape(12.dp))
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    for (i in 0 until 5) {
                        val card = state.communityCards.getOrNull(i)
                        if (card != null) {
                            val isWinHighlight = isShowdown && winCardsSet.isNotEmpty() && card in winCardsSet
                            PokerCardView(
                                card = card,
                                widthDp = 46,
                                heightDp = 66,
                                isWinnerCard = isWinHighlight,
                                dimmed = false
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(width = 46.dp, height = 66.dp)
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(Brush.verticalGradient(listOf(Color(0x99061624), Color(0x550C2B42))))
                                    .border(1.2.dp, Color(0x80D4A853), RoundedCornerShape(7.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Canvas(modifier = Modifier.size(14.dp)) {
                                    val w = size.width
                                    val h = size.height
                                    val p = Path().apply {
                                        moveTo(w / 2f, 0f)
                                        lineTo(w, h / 2f)
                                        lineTo(w / 2f, h)
                                        lineTo(0f, h / 2f)
                                        close()
                                    }
                                    drawPath(p, color = Color(0x44D4A853), style = Stroke(width = 1.5f))
                                }
                            }
                        }
                    }
                }
            }
        }

        // Pause Overlay on Disconnect (lighter saloon scrim + textured mahogany plaque)
        if (state.isPaused && state.phase != "GAME_OVER") {
            val discPlayers = state.players.filter { it.name in state.disconnectedPlayers }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xBA080403)),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .width(560.dp)
                        .shadow(28.dp, RoundedCornerShape(22.dp), ambientColor = Color(0xFFF7CF73), spotColor = Color(0xFFF7CF73))
                        .clip(RoundedCornerShape(22.dp))
                        .background(Brush.verticalGradient(listOf(Color(0xFF432111), Color(0xFF1A0B05))))
                        .border(2.5.dp, Color(0xFFF7CF73), RoundedCornerShape(22.dp))
                        .padding(10.dp)
                ) {
                    if (plaqueBmp != null) {
                        Image(
                            bitmap = plaqueBmp,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .matchParentSize()
                                .clip(RoundedCornerShape(15.dp))
                                .alpha(0.24f)
                        )
                    }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(15.dp))
                            .border(1.dp, Color(0x66F7CF73), RoundedCornerShape(15.dp))
                            .padding(horizontal = 28.dp, vertical = 22.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(Color(0x33F7CF73))
                                .border(1.dp, Color(0xAAF7CF73), RoundedCornerShape(50))
                                .padding(horizontal = 14.dp, vertical = 5.dp)
                        ) {
                            Canvas(modifier = Modifier.size(14.dp)) {
                                drawRect(Color(0xFFF7CF73), Offset(size.width * 0.16f, size.height * 0.15f), androidx.compose.ui.geometry.Size(size.width * 0.24f, size.height * 0.7f))
                                drawRect(Color(0xFFF7CF73), Offset(size.width * 0.58f, size.height * 0.15f), androidx.compose.ui.geometry.Size(size.width * 0.24f, size.height * 0.7f))
                            }
                            Text("TABLE EN PAUSE", color = Color(0xFFF7CF73), fontSize = 13.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
                        }
                        Spacer(Modifier.height(14.dp))
                        if (discPlayers.isNotEmpty()) {
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                discPlayers.forEach { dp ->
                                    val avKey = if (dp.avatar.startsWith("avatar_")) dp.avatar else "avatar_1"
                                    val bmp = rememberSelfieImage(dp.selfieBase64) ?: rememberAssetImage("tv/tex/$avKey.jpg", 128, 128)
                                    Box(
                                        modifier = Modifier
                                            .size(58.dp)
                                            .clip(CircleShape)
                                            .border(2.5.dp, Color(0xFFF7CF73), CircleShape)
                                            .background(Color(0xFF28140B))
                                    ) {
                                        if (bmp != null) {
                                            Image(bitmap = bmp, contentDescription = dp.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.height(12.dp))
                        }
                        val discVerb = if (state.disconnectedPlayers.size > 1) "sont hors ligne" else "est hors ligne"
                        Text(
                            text = "${state.disconnectedPlayers.joinToString(", ")} $discVerb",
                            color = Color.White,
                            fontSize = 22.sp,
                            fontFamily = FontFamily.Serif,
                            fontWeight = FontWeight.Black,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "Reconnecte le téléphone ou appuie sur son profil depuis l'appareil\u00A0hôte.",
                            color = Color(0xFFDFD2BE),
                            fontSize = 14.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }

        // Rich Game Over Overlay with Champion Portrait & Full Podium Standings
        if (state.phase == "GAME_OVER" && state.winners.isNotEmpty()) {
            val champWinner = state.winners.first()
            val champPlayer = state.players.find { it.id == champWinner.playerId } ?: state.players.maxByOrNull { it.stack }
            val rankedPlayers = state.players.sortedByDescending { it.stack }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xBA080402)),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .width(740.dp)
                        .shadow(32.dp, RoundedCornerShape(24.dp), ambientColor = Color(0xFFF7CF73), spotColor = Color(0xFFF7CF73))
                        .clip(RoundedCornerShape(24.dp))
                        .background(Brush.verticalGradient(listOf(Color(0xFF431F10), Color(0xFF190A04))))
                        .border(2.5.dp, Color(0xFFF7CF73), RoundedCornerShape(24.dp))
                        .padding(10.dp)
                ) {
                    if (plaqueBmp != null) {
                        Image(
                            bitmap = plaqueBmp,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .matchParentSize()
                                .clip(RoundedCornerShape(16.dp))
                                .alpha(0.24f)
                        )
                    }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .border(1.dp, Color(0x77F7CF73), RoundedCornerShape(16.dp))
                            .padding(horizontal = 32.dp, vertical = 22.dp)
                    ) {
                        Text(
                            text = "PARTIE TERMINÉE",
                            color = Color(0xFFD4AF37),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 3.sp
                        )
                        Spacer(Modifier.height(10.dp))
                        if (champPlayer != null) {
                            val avKey = if (champPlayer.avatar.startsWith("avatar_")) champPlayer.avatar else "avatar_1"
                            val avBmp = rememberSelfieImage(champPlayer.selfieBase64) ?: rememberAssetImage("tv/tex/$avKey.jpg", 160, 160)
                            Canvas(modifier = Modifier.size(width = 40.dp, height = 24.dp)) {
                                val cw = size.width
                                val ch = size.height
                                val crown = Path().apply {
                                    moveTo(cw * 0.08f, ch * 0.88f)
                                    lineTo(cw * 0.04f, ch * 0.24f)
                                    lineTo(cw * 0.30f, ch * 0.56f)
                                    lineTo(cw * 0.50f, ch * 0.05f)
                                    lineTo(cw * 0.70f, ch * 0.56f)
                                    lineTo(cw * 0.96f, ch * 0.24f)
                                    lineTo(cw * 0.92f, ch * 0.88f)
                                    close()
                                }
                                drawPath(crown, color = Color(0x55000000))
                                drawPath(
                                    crown,
                                    brush = Brush.verticalGradient(listOf(Color(0xFFFFF6C9), Color(0xFFF7CF73), Color(0xFF9E6B1A)))
                                )
                                drawPath(crown, color = Color(0xFF5A3707), style = Stroke(width = 1.4.dp.toPx()))
                                drawCircle(Color(0xFFE53935), radius = 2.6.dp.toPx(), center = Offset(cw * 0.50f, ch * 0.62f))
                                drawCircle(Color(0xFFFFF4C8), radius = 1.6.dp.toPx(), center = Offset(cw * 0.50f, ch * 0.05f))
                                drawCircle(Color(0xFFFFF4C8), radius = 1.3.dp.toPx(), center = Offset(cw * 0.04f, ch * 0.24f))
                                drawCircle(Color(0xFFFFF4C8), radius = 1.3.dp.toPx(), center = Offset(cw * 0.96f, ch * 0.24f))
                            }
                            Spacer(Modifier.height(3.dp))
                            Box(
                                modifier = Modifier
                                    .size(80.dp)
                                    .shadow(16.dp, CircleShape, ambientColor = Color(0xFFF7CF73), spotColor = Color(0xFFF7CF73))
                                    .clip(CircleShape)
                                    .border(3.dp, Color(0xFFF7CF73), CircleShape)
                                    .background(Color(0xFF28140A))
                            ) {
                                if (avBmp != null) {
                                    Image(bitmap = avBmp, contentDescription = champWinner.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                        }
                        val winNoun = if (isFemaleFrenchName(champWinner.name)) "Championne" else "Champion"
                        val amtFmt = "%,d".format(java.util.Locale.FRANCE, champWinner.amount).replace('\u202F', ' ').replace('\u00A0', ' ')
                        Text(
                            text = "${champWinner.name} remporte la table !",
                            color = Color(0xFFF7CF73),
                            fontSize = 30.sp,
                            fontFamily = FontFamily.Serif,
                            fontWeight = FontWeight.Black,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "${champWinner.handName} • $amtFmt jetons",
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(14.dp))

                        // Stepped Saloon Podium Grid
                        val perRow = if (rankedPlayers.size <= 4) rankedPlayers.size.coerceAtLeast(1) else 4
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            rankedPlayers.chunked(perRow).forEachIndexed { rowIdx, rowList ->
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom, modifier = Modifier.fillMaxWidth()) {
                                    rowList.forEachIndexed { colIdx, rp ->
                                        val place = rowIdx * perRow + colIdx + 1
                                        val isChamp = place == 1
                                        val avKey = if (rp.avatar.startsWith("avatar_")) rp.avatar else "avatar_1"
                                        val rBmp = rememberSelfieImage(rp.selfieBase64) ?: rememberAssetImage("tv/tex/$avKey.jpg", 96, 96)
                                        val medalColor = when (place) {
                                            1 -> Color(0xFFF7CF73)
                                            2 -> Color(0xFFE2E8F0)
                                            3 -> Color(0xFFE09F5A)
                                            else -> Color(0xFF9E8A6E)
                                        }
                                        val elimText = if (isFemaleFrenchName(rp.name)) "Éliminée" else "Éliminé"
                                        val stackFmt = "%,d".format(java.util.Locale.FRANCE, rp.stack).replace('\u202F', ' ').replace('\u00A0', ' ')
                                        val rowHeight = when (place) {
                                            1 -> 62.dp
                                            2 -> 55.dp
                                            3 -> 50.dp
                                            else -> 46.dp
                                        }
                                        val rowBg = when (place) {
                                            1 -> listOf(Color(0xFF633D0E), Color(0xFF2B1706))
                                            2 -> listOf(Color(0xFF3E444F), Color(0xFF1F232A))
                                            3 -> listOf(Color(0xFF472C19), Color(0xFF1F1108))
                                            else -> listOf(Color(0xFF26140A), Color(0xFF140904))
                                        }
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(rowHeight)
                                                .shadow(if (isChamp) 12.dp else 4.dp, RoundedCornerShape(10.dp), ambientColor = medalColor, spotColor = medalColor)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(Brush.verticalGradient(rowBg))
                                                .border(if (isChamp) 1.8.dp else 1.2.dp, if (isChamp) Color(0xFFF7CF73) else medalColor.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                                                .padding(horizontal = 9.dp)
                                        ) {
                                            Text(
                                                text = "#$place",
                                                color = medalColor,
                                                fontSize = if (isChamp) 14.sp else 12.sp,
                                                fontWeight = FontWeight.Black
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Box(
                                                modifier = Modifier
                                                    .size(if (isChamp) 30.dp else 26.dp)
                                                    .clip(CircleShape)
                                                    .border(1.4.dp, medalColor, CircleShape)
                                            ) {
                                                if (rBmp != null) {
                                                    Image(bitmap = rBmp, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                                }
                                            }
                                            Spacer(Modifier.width(6.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(rp.name, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text(
                                                    text = if (rp.stack > 0) "$stackFmt jetons" else elimText,
                                                    color = if (rp.stack > 0) Color(0xFFF7CF73) else Color(0xFFFCA5A5),
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = "L'hôte peut rejouer ou revenir au salon depuis son téléphone.",
                            color = Color(0xFFDFD2BE),
                            fontSize = 13.sp
                        )
                    }
                }
            }
        }

        // Bottom Status Bar (hidden on GAME_OVER & PAUSED)
        if (state.phase != "GAME_OVER" && !state.isPaused) {
            val turnPlayer = state.players.firstOrNull { it.id == state.currentTurnId }
            val statusText = if (turnPlayer != null) {
                "Au tour de ${turnPlayer.name.uppercase()} • ${state.players.size} joueurs à table"
            } else {
                "Poker Royale • Main #${state.handNumber}"
            }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 8.dp)
                    .shadow(12.dp, RoundedCornerShape(50), ambientColor = Color(0xFFD4A853), spotColor = Color(0xFFD4A853))
                    .clip(RoundedCornerShape(50))
                    .background(Brush.verticalGradient(listOf(Color(0xFF532814), Color(0xFF2A1207), Color(0xFF170903))))
                    .border(1.4.dp, Brush.horizontalGradient(listOf(Color(0xFFB3822D), Color(0xFFF7CF73), Color(0xFFB3822D))), RoundedCornerShape(50))
                    .padding(horizontal = 24.dp, vertical = 5.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = statusText,
                    color = Color(0xFFFFF4DC),
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

private fun formatPokerChips(v: Int): String =
    "%,d".format(java.util.Locale.FRANCE, v).replace('\u202F', ' ').replace('\u00A0', ' ')

@Composable
private fun DynamicPotChipsRow(pot: Int) {
    val chips = buildList {
        if (pot >= 500) add("tv/tex/poker_chip_500.png" to (pot / 450).coerceIn(2, 5))
        if (pot >= 150) add("tv/tex/poker_chip_100.png" to ((pot % 500) / 100 + 2).coerceIn(2, 5))
        if (pot >= 25) add("tv/tex/poker_chip_25.png" to ((pot % 100) / 25 + 1).coerceIn(1, 4))
        if (isEmpty()) add("tv/tex/poker_chip_5.png" to 2)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.Bottom) {
        chips.forEach { (asset, layers) ->
            val bmp = rememberAssetImage(asset, 64, 64)
            if (bmp != null) {
                Box(modifier = Modifier.size(width = 20.dp, height = (16 + layers * 2).dp)) {
                    repeat(layers) { layer ->
                        Image(
                            bitmap = bmp,
                            contentDescription = null,
                            modifier = Modifier
                                .size(20.dp)
                                .align(Alignment.BottomCenter)
                                .offset(y = (-2 * layer).dp)
                                .shadow(3.dp, CircleShape)
                                .clip(CircleShape)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PokerHoleCards(
    player: PokerPlayerView,
    tiltOffset: Float,
    isShowdown: Boolean,
    winCardsSet: Set<PokerCard>
) {
    val backBmp = rememberAssetImage("tv/tex/poker_card_back_red.jpg", 96, 144)
    if (player.folded || player.cardsCount <= 0) return

    Row(
        horizontalArrangement = Arrangement.spacedBy((-6).dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        for (c in 0 until 2) {
            val rev = player.revealedCards?.getOrNull(c)
            if (rev != null) {
                val isWin = isShowdown && winCardsSet.isNotEmpty() && rev in winCardsSet
                Box(modifier = Modifier.graphicsLayer { rotationZ = (if (c == 0) -4f else 4f) }) {
                    PokerCardView(
                        card = rev,
                        widthDp = 34,
                        heightDp = 48,
                        isWinnerCard = isWin,
                        dimmed = false
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .size(width = 32.dp, height = 46.dp)
                        .graphicsLayer { rotationZ = (if (c == 0) -6f else 6f) + tiltOffset }
                        .shadow(6.dp, RoundedCornerShape(5.dp))
                        .clip(RoundedCornerShape(5.dp))
                        .border(1.2.dp, Color(0xAAD4A853), RoundedCornerShape(5.dp))
                        .background(Color(0xFF5A1111))
                ) {
                    if (backBmp != null) {
                        Image(bitmap = backBmp, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    }
                }
            }
        }
    }
}

@Composable
private fun PokerBetAndDealerOnFelt(player: PokerPlayerView, showBet: Boolean) {
    val dealerBmp = if (player.isDealer) rememberAssetImage("tv/tex/poker_dealer_d.png", 64, 64) else null
    val chipAsset = when {
        player.currentBet >= 500 -> "tv/tex/poker_chip_500.png"
        player.currentBet >= 50 -> "tv/tex/poker_chip_100.png"
        player.currentBet >= 25 -> "tv/tex/poker_chip_25.png"
        else -> "tv/tex/poker_chip_5.png"
    }
    val betChipBmp = if (showBet) rememberAssetImage(chipAsset, 64, 64) else null
    val betLayers = when {
        player.currentBet >= 500 -> 4
        player.currentBet >= 100 -> 3
        player.currentBet >= 25 -> 2
        else -> 1
    }

    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        if (showBet && betChipBmp != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .shadow(6.dp, RoundedCornerShape(50))
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xEB221006))
                    .border(1.3.dp, Color(0xFFF7CF73), RoundedCornerShape(50))
                    .padding(start = 4.dp, end = 8.dp, top = 2.dp, bottom = 2.dp)
            ) {
                Box(modifier = Modifier.size(width = 18.dp, height = 22.dp)) {
                    repeat(betLayers) { layer ->
                        Image(
                            bitmap = betChipBmp,
                            contentDescription = null,
                            modifier = Modifier
                                .size(18.dp)
                                .align(Alignment.BottomCenter)
                                .offset(y = (-2 * layer).dp)
                                .clip(CircleShape)
                        )
                    }
                }
                Text(
                    text = "${player.currentBet}",
                    color = Color(0xFFF7CF73),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Black
                )
            }
        }
        if (player.isDealer) {
            if (dealerBmp != null) {
                Image(
                    bitmap = dealerBmp,
                    contentDescription = "Donneur",
                    modifier = Modifier
                        .size(26.dp)
                        .shadow(6.dp, CircleShape)
                        .clip(CircleShape)
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFFBF3DC))
                        .border(1.5.dp, Color(0xFF4B2810), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text("D", color = Color(0xFF231206), fontSize = 12.sp, fontWeight = FontWeight.Black)
                }
            }
        }
    }
}

@Composable
private fun PokerNameplate(
    player: PokerPlayerView,
    isTurn: Boolean,
    isWinner: Boolean,
    compact: Boolean,
    alignRight: Boolean = false
) {
    val avatarKey = if (player.avatar.startsWith("avatar_")) player.avatar else "avatar_1"
    val avBmp = rememberSelfieImage(player.selfieBase64) ?: rememberAssetImage("tv/tex/$avatarKey.jpg", 128, 128)
    val isBusted = player.stack <= 0 && player.folded
    val borderCol = when {
        isWinner -> Color(0xFFFFE066)
        isTurn -> Color(0xFFF7CF73)
        else -> Color(0x88C48E37)
    }
    Row(
        modifier = Modifier
            .width(if (compact) 166.dp else 196.dp)
            .alpha(if (isBusted) 0.44f else if (player.folded) 0.66f else 1f)
            .shadow(if (isWinner || isTurn) 16.dp else 4.dp, RoundedCornerShape(14.dp), ambientColor = borderCol, spotColor = borderCol)
            .clip(RoundedCornerShape(14.dp))
            .background(
                Brush.verticalGradient(
                    if (isWinner) listOf(Color(0xFF6B3A18), Color(0xFF2B1206))
                    else listOf(Color(0xFF4E2918), Color(0xFF190A05))
                )
            )
            .border(
                width = if (isWinner || isTurn) 2.5.dp else 1.2.dp,
                color = borderCol,
                shape = RoundedCornerShape(14.dp)
            )
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (!alignRight) {
            Box(
                modifier = Modifier
                    .size(if (compact) 34.dp else 40.dp)
                    .clip(CircleShape)
                    .border(2.dp, Color(0xFFE5C47A), CircleShape)
                    .background(Color(0xFF2B180E))
            ) {
                if (avBmp != null) {
                    Image(bitmap = avBmp, contentDescription = player.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                }
            }
            Spacer(Modifier.width(7.dp))
        }
        Column(
            modifier = Modifier.weight(1f),
            horizontalAlignment = if (alignRight) Alignment.End else Alignment.Start
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = player.name,
                    color = Color(0xFFFFF4DC),
                    fontSize = if (compact) 11.5.sp else 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (player.isDealer) {
                    Text("D", color = Color(0xFF1A0C06), fontSize = 8.5.sp, fontWeight = FontWeight.Black, modifier = Modifier.background(Color(0xFFFDF3D7), RoundedCornerShape(4.dp)).padding(horizontal = 4.dp, vertical = 1.dp))
                }
                if (player.isSB) {
                    Text("PB", color = Color(0xFF1A0C06), fontSize = 8.5.sp, fontWeight = FontWeight.Black, modifier = Modifier.background(Color(0xFF93C5FD), RoundedCornerShape(4.dp)).padding(horizontal = 4.dp, vertical = 1.dp))
                } else if (player.isBB) {
                    Text("GB", color = Color(0xFF1A0C06), fontSize = 8.5.sp, fontWeight = FontWeight.Black, modifier = Modifier.background(Color(0xFFFCD34D), RoundedCornerShape(4.dp)).padding(horizontal = 4.dp, vertical = 1.dp))
                }
            }
            val elimTag = if (isFemaleFrenchName(player.name)) "ÉLIMINÉE" else "ÉLIMINÉ"
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    text = if (isBusted) elimTag else formatPokerChips(player.stack),
                    color = if (isBusted) Color(0xFFFCA5A5) else Color(0xFFF7CF73),
                    fontSize = if (compact) 12.sp else 14.sp,
                    fontWeight = FontWeight.Black,
                    maxLines = 1
                )
                if (isWinner) {
                    Text(
                        text = if (isFemaleFrenchName(player.name)) "• GAGNANTE" else "• GAGNANT",
                        color = Color(0xFFFFE066),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black,
                        maxLines = 1
                    )
                } else if (player.stack <= 0 && !player.folded) {
                    Text(
                        text = "• TAPIS !",
                        color = Color(0xFFFCD34D),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black,
                        maxLines = 1
                    )
                } else if (!isBusted && player.lastAction.isNotEmpty() && !player.lastAction.startsWith("TAPIS", ignoreCase = false)) {
                    Text(
                        text = "• ${player.lastAction}",
                        color = Color(0xFFE6D5B8),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                } else if (!isBusted && player.lastAction.isNotEmpty()) {
                    Text(
                        text = "• ${player.lastAction}",
                        color = Color(0xFFFCD34D),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black,
                        maxLines = 1
                    )
                }
            }
        }
        if (alignRight) {
            Spacer(Modifier.width(7.dp))
            Box(
                modifier = Modifier
                    .size(if (compact) 34.dp else 40.dp)
                    .clip(CircleShape)
                    .border(2.dp, Color(0xFFE5C47A), CircleShape)
                    .background(Color(0xFF2B180E))
            ) {
                if (avBmp != null) {
                    Image(bitmap = avBmp, contentDescription = player.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                }
            }
        }
    }
}

@Composable
private fun PokerCardView(
    card: PokerCard,
    widthDp: Int,
    heightDp: Int,
    isWinnerCard: Boolean = false,
    dimmed: Boolean = false
) {
    val isRed = card.suit == "HEARTS" || card.suit == "DIAMONDS"
    val col = if (isRed) Color(0xFFB81D18) else Color(0xFF14161A)
    val suit = when (card.suit) {
        "HEARTS" -> "♥"
        "DIAMONDS" -> "♦"
        "CLUBS" -> "♣"
        else -> "♠"
    }
    val rank = when (card.rank) {
        11 -> "V"
        12 -> "D"
        13 -> "R"
        14 -> "A"
        else -> card.rank.toString()
    }
    val courtBmp = when (card.rank) {
        11 -> rememberAssetImage("tv/tex/card_court_valet.jpg", 128, 192)
        12 -> rememberAssetImage("tv/tex/card_court_dame.jpg", 128, 192)
        13 -> rememberAssetImage("tv/tex/card_court_roi.jpg", 128, 192)
        else -> null
    }
    Box(
        modifier = Modifier
            .offset(y = if (isWinnerCard) (-5).dp else 0.dp)
            .alpha(if (dimmed) 0.56f else 1f)
            .size(width = widthDp.dp, height = heightDp.dp)
            .shadow(
                elevation = if (isWinnerCard) 5.dp else 4.dp,
                shape = RoundedCornerShape(7.dp),
                ambientColor = if (isWinnerCard) Color(0xFFFFE066) else Color.Black,
                spotColor = if (isWinnerCard) Color(0xFFFFE066) else Color.Black
            )
            .clip(RoundedCornerShape(7.dp))
            .background(Brush.linearGradient(listOf(Color(0xFFFFFDF8), Color(0xFFF3ECE0))))
            .border(
                width = if (isWinnerCard) 2.6.dp else 1.2.dp,
                color = if (isWinnerCard) Color(0xFFFFE066) else Color(0xFFB89652),
                shape = RoundedCornerShape(7.dp)
            )
            .padding(2.5.dp)
    ) {
        if (courtBmp != null) {
            Image(
                bitmap = courtBmp,
                contentDescription = rank,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 5.dp, vertical = 9.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .alpha(0.90f)
            )
        } else if (card.rank == 14) {
            // Ace Ornate Medallion Centerpiece
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Canvas(modifier = Modifier.size((widthDp * 0.62f).dp)) {
                    drawCircle(color = col.copy(alpha = 0.14f), style = Stroke(width = 2.dp.toPx()))
                    drawCircle(color = Color(0xFFD4A853).copy(alpha = 0.45f), radius = size.minDimension * 0.36f, style = Stroke(width = 1.dp.toPx()))
                }
                Text(
                    text = suit,
                    color = col,
                    fontSize = (widthDp * 0.44f).sp
                )
            }
        } else {
            // Authentic standard pip layout bounded cleanly away from top-left and bottom-right corner pills
            val coords = pokerPipCoords(card.rank)
            val pipSp = (if (card.rank >= 8) widthDp * 0.145f else widthDp * 0.175f).sp
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = (widthDp * 0.225f).dp, vertical = (heightDp * 0.085f).dp)
            ) {
                val innerW = maxWidth
                val innerH = maxHeight
                val cellDp = (widthDp * 0.22f).dp
                coords.forEach { pt ->
                    Box(
                        modifier = Modifier
                            .size(cellDp)
                            .offset(
                                x = innerW * pt.xFrac - cellDp / 2f,
                                y = innerH * pt.yFrac - cellDp / 2f
                            )
                            .graphicsLayer { if (pt.flipped) rotationZ = 180f },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(text = suit, color = col, fontSize = pipSp, lineHeight = pipSp)
                    }
                }
            }
        }

        // Sleek compact corner indices sized smaller than center pips so zero pip overlap ever occurs
        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .clip(RoundedCornerShape(3.dp))
                .background(Color(0xEBFFFDF8))
                .padding(horizontal = 1.5.dp, vertical = 1.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text = rank, color = col, fontSize = (widthDp * 0.19f).sp, fontWeight = FontWeight.Black, lineHeight = (widthDp * 0.19f).sp)
            Text(text = suit, color = col, fontSize = (widthDp * 0.14f).sp, lineHeight = (widthDp * 0.14f).sp)
        }
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .graphicsLayer { rotationZ = 180f }
                .clip(RoundedCornerShape(3.dp))
                .background(Color(0xEBFFFDF8))
                .padding(horizontal = 1.5.dp, vertical = 1.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text = rank, color = col, fontSize = (widthDp * 0.19f).sp, fontWeight = FontWeight.Black, lineHeight = (widthDp * 0.19f).sp)
            Text(text = suit, color = col, fontSize = (widthDp * 0.14f).sp, lineHeight = (widthDp * 0.14f).sp)
        }
    }
}
