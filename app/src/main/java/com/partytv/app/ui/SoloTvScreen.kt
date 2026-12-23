package com.partytv.app.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.partytv.app.games.solo.SoloColor
import com.partytv.app.games.solo.SoloPhase
import com.partytv.app.games.solo.SoloPlayerView
import com.partytv.app.games.solo.SoloStatePayload
import kotlin.math.ceil

@Composable
fun SoloTvScreen(state: SoloStatePayload?) {
    val activeColor = when (state?.activeColor) {
        SoloColor.RUBY -> Color(0xFFFF2E55)
        SoloColor.SAPPHIRE -> Color(0xFF00B4FF)
        SoloColor.EMERALD -> Color(0xFF00E676)
        SoloColor.AMBER -> Color(0xFFFFD600)
        else -> Color(0xFFC04CFD)
    }
    val animatedNeon by animateColorAsState(
        targetValue = activeColor,
        animationSpec = tween(320),
        label = "soloNeon"
    )
    val colorLabel = when (state?.activeColor) {
        SoloColor.RUBY -> "ROUGE"
        SoloColor.SAPPHIRE -> "BLEU"
        SoloColor.EMERALD -> "VERT"
        SoloColor.AMBER -> "JAUNE"
        else -> "CHOIX COULEUR"
    }

    val bgBmp = rememberAssetImage("tv/tex/solo_table_bg.jpg", 1920, 1080)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF05060E))
    ) {
        if (bgBmp != null) {
            Image(
                bitmap = bgBmp,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        Box(modifier = Modifier.fillMaxSize().background(Color(0x6605060E)))
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(
                brush = Brush.radialGradient(
                    0f to animatedNeon.copy(alpha = 0.24f),
                    0.50f to animatedNeon.copy(alpha = 0.09f),
                    1f to Color.Transparent,
                    center = Offset(size.width / 2f, size.height * 0.52f),
                    radius = size.maxDimension * 0.56f
                )
            )
            drawLine(
                color = Color(0x1C00E5FF),
                start = Offset(0f, size.height * 0.8f),
                end = Offset(size.width * 0.35f, 0f),
                strokeWidth = 2.dp.toPx()
            )
            drawLine(
                color = Color(0x1CFF2E55),
                start = Offset(size.width, size.height * 0.2f),
                end = Offset(size.width * 0.65f, size.height),
                strokeWidth = 2.dp.toPx()
            )
        }
        if (state == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "SOLO — Connexion...",
                    color = Color.White,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            return@Box
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 28.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Slim Neon HUD
            SoloHud(state = state, neonColor = animatedNeon)
            Spacer(Modifier.height(26.dp))

            // Top Players Row
            val players = state.players
            val half = ceil(players.size / 2.0).toInt().coerceAtLeast(1)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally)
            ) {
                players.take(half).forEach { p ->
                    SoloPlayerSeat(
                        player = p,
                        isTurn = p.id == state.currentTurnId,
                        neonColor = animatedNeon,
                        isSwapCandidate = state.phase == SoloPhase.CHOOSE_SWAP_TARGET && p.id != state.currentTurnId
                    )
                }
            }

            // Center Neon Arena
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(width = 470.dp, height = 290.dp)) {
                    val cr = androidx.compose.ui.geometry.CornerRadius(140.dp.toPx(), 140.dp.toPx())
                    drawRoundRect(
                        brush = Brush.radialGradient(
                            colors = listOf(animatedNeon.copy(alpha = 0.24f), Color.Transparent)
                        ),
                        cornerRadius = cr
                    )
                    drawRoundRect(
                        color = animatedNeon.copy(alpha = 0.22f),
                        cornerRadius = cr,
                        style = Stroke(width = 14.dp.toPx())
                    )
                    drawRoundRect(
                        color = animatedNeon.copy(alpha = 0.88f),
                        cornerRadius = cr,
                        style = Stroke(width = 4.dp.toPx())
                    )
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.35f),
                        cornerRadius = cr,
                        style = Stroke(width = 1.2.dp.toPx())
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(48.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Draw Pile (stacked 3D deck look)
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(contentAlignment = Alignment.TopEnd) {
                            val backImg = rememberAssetImage("tv/tex/solo_card_back.jpg", 256, 384)
                            if (state.drawPileCount > 2) {
                                Box(
                                    modifier = Modifier
                                        .offset(x = (-7).dp, y = 7.dp)
                                        .size(width = 112.dp, height = 162.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Color(0xFF0A0D1D))
                                        .border(1.5.dp, Color(0x44FFFFFF), RoundedCornerShape(14.dp))
                                )
                            }
                            if (state.drawPileCount > 1) {
                                Box(
                                    modifier = Modifier
                                        .offset(x = (-3.5).dp, y = 3.5.dp)
                                        .size(width = 112.dp, height = 162.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Color(0xFF10152B))
                                        .border(1.5.dp, Color(0x55FFFFFF), RoundedCornerShape(14.dp))
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(width = 112.dp, height = 162.dp)
                                    .shadow(14.dp, RoundedCornerShape(14.dp))
                                    .clip(RoundedCornerShape(14.dp))
                                    .border(2.dp, Color(0x88FFFFFF), RoundedCornerShape(14.dp))
                                    .background(Color(0xFF14182D))
                            ) {
                                if (backImg != null) {
                                    Image(
                                        bitmap = backImg,
                                        contentDescription = "Pioche",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }
                            if (state.pendingDrawCount > 0) {
                                Box(
                                    modifier = Modifier
                                        .offset(x = 12.dp, y = (-10).dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(Color(0xFFFF2E55))
                                        .border(2.dp, Color.White, RoundedCornerShape(50))
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = "+${state.pendingDrawCount}",
                                        color = Color.White,
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Black
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "PIOCHE (${state.drawPileCount})",
                            color = Color(0xFFB8C4E0),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                    }

                    // Discard Pile with throw/landing animation when a new card is played
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        val cName = (state.topCard?.color ?: SoloColor.RUBY).name.lowercase()
                        val vName = (state.topCard?.value ?: com.partytv.app.games.solo.SoloValue.N7).name.lowercase()
                        val cardImg = rememberAssetImage("tv/tex/sc_${cName}_${vName}.jpg", 256, 384)
                        var prevCard by remember { mutableStateOf(state.topCard) }
                        var lastShownCard by remember { mutableStateOf(state.topCard) }
                        val landAnim = remember { Animatable(1f) }
                        LaunchedEffect(state.playSeq, state.topCard?.id) {
                            if (state.playSeq > 0 && state.topCard != null && state.topCard != lastShownCard) {
                                prevCard = lastShownCard
                                lastShownCard = state.topCard
                                landAnim.snapTo(0f)
                                landAnim.animateTo(1f, tween(durationMillis = 320, easing = FastOutSlowInEasing))
                            } else if (lastShownCard == null) {
                                lastShownCard = state.topCard
                                prevCard = state.topCard
                            }
                        }
                        val prevCName = (prevCard?.color ?: SoloColor.RUBY).name.lowercase()
                        val prevVName = (prevCard?.value ?: com.partytv.app.games.solo.SoloValue.N7).name.lowercase()
                        val prevImg = rememberAssetImage("tv/tex/sc_${prevCName}_${prevVName}.jpg", 256, 384)
                        val prog = landAnim.value

                        Box(contentAlignment = Alignment.Center) {
                            // Underlying card visible beneath while the newly thrown card lands
                            if (prog < 1f && prevImg != null) {
                                Box(
                                    modifier = Modifier
                                        .size(width = 124.dp, height = 178.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .border(2.dp, Color(0x66FFFFFF), RoundedCornerShape(16.dp))
                                        .background(Color(0xFF1A1F38))
                                ) {
                                    Image(
                                        bitmap = prevImg,
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }
                            // Impact neon ring flash as the card touches down
                            if (prog < 0.98f) {
                                val flashAlpha = ((1f - prog) * 0.75f).coerceIn(0f, 1f)
                                Box(
                                    modifier = Modifier
                                        .size(width = 124.dp, height = 178.dp)
                                        .graphicsLayer {
                                            val s = 0.94f + prog * 0.28f
                                            scaleX = s
                                            scaleY = s
                                            alpha = flashAlpha
                                        }
                                        .border(3.5.dp, animatedNeon, RoundedCornerShape(18.dp))
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(width = 124.dp, height = 178.dp)
                                    .graphicsLayer {
                                        val s = 1.38f - 0.38f * prog
                                        scaleX = s
                                        scaleY = s
                                        translationY = -74f * (1f - prog)
                                        rotationZ = -9f * (1f - prog)
                                        alpha = 0.5f + 0.5f * prog
                                    }
                                    .shadow(18.dp, RoundedCornerShape(16.dp), ambientColor = animatedNeon, spotColor = animatedNeon)
                                    .clip(RoundedCornerShape(16.dp))
                                    .border(3.dp, animatedNeon, RoundedCornerShape(16.dp))
                                    .background(Color(0xFF1A1F38))
                            ) {
                                if (cardImg != null) {
                                    Image(
                                        bitmap = cardImg,
                                        contentDescription = "Défausse",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = colorLabel,
                            color = animatedNeon,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 1.5.sp
                        )
                    }
                }
            }

            // Bottom Players Row (reversed right-to-left so turn order 0->1->...->n-1 forms a true clockwise loop)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally)
            ) {
                players.drop(half).reversed().forEach { p ->
                    SoloPlayerSeat(
                        player = p,
                        isTurn = p.id == state.currentTurnId,
                        neonColor = animatedNeon,
                        isSwapCandidate = state.phase == SoloPhase.CHOOSE_SWAP_TARGET && p.id != state.currentTurnId
                    )
                }
            }
        }

        // Game Over Overlay
        if (state.phase == SoloPhase.GAME_OVER) {
            SoloGameOverOverlay(state = state)
        } else if (state.isPaused) {
            SoloPauseOverlay(state = state)
        }
    }
}

@Composable
private fun SoloHud(state: SoloStatePayload, neonColor: Color) {
    val pct by animateFloatAsState(
        targetValue = if (state.turnMaxSec > 0) (state.turnTimerSec.toFloat() / state.turnMaxSec).coerceIn(0f, 1f) else 1f,
        animationSpec = tween(250),
        label = "soloTimer"
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(10.dp, RoundedCornerShape(16.dp), ambientColor = neonColor, spotColor = neonColor)
            .clip(RoundedCornerShape(16.dp))
            .background(Brush.verticalGradient(listOf(Color(0xEE141933), Color(0xDD0A0D1C))))
            .border(1.dp, neonColor.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
            .padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .graphicsLayer { rotationZ = -3f }
                    .shadow(12.dp, RoundedCornerShape(10.dp), ambientColor = neonColor, spotColor = neonColor)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF1F1238), Color(0xFF0E1630))))
                    .border(2.dp, Brush.linearGradient(listOf(Color(0xFF00E5FF), Color(0xFFFF2E55))), RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            ) {
                Text(
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(color = Color.White)) { append("SO") }
                        withStyle(SpanStyle(color = Color(0xFFFF2E55))) { append("LO") }
                    },
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 2.sp
                )
            }
            Spacer(Modifier.width(12.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Color(0x3300E5FF))
                    .border(1.dp, Color(0x8800E5FF), RoundedCornerShape(50))
                    .padding(horizontal = 11.dp, vertical = 5.dp)
            ) {
                Text(
                    text = if (state.stackingEnabled) "CUMUL +2/+4" else "CLASSIQUE",
                    color = Color(0xFFB8F4FF),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            if (state.zeroSevenEnabled) {
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color(0x33FFD600))
                        .border(1.dp, Color(0xAAFFD600), RoundedCornerShape(50))
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = "RÈGLE 7 & 0",
                        color = Color(0xFFFFE57F),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Column(
            modifier = Modifier.weight(1f).padding(horizontal = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = state.statusBanner,
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(0.76f)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(6.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color(0x26FFFFFF))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(pct)
                            .height(6.dp)
                            .clip(RoundedCornerShape(50))
                            .background(neonColor)
                    )
                }
                Text(
                    text = "${state.turnTimerSec}s",
                    color = Color(0xFFCBD5E1),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(Color(0x22FFFFFF))
                .border(1.dp, Color(0x44FFFFFF), RoundedCornerShape(50))
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Canvas(
                modifier = Modifier
                    .size(18.dp)
                    .graphicsLayer { scaleX = if (state.direction == 1) 1f else -1f }
            ) {
                drawArc(
                    color = Color(0xFF00E5FF),
                    startAngle = -35f,
                    sweepAngle = 265f,
                    useCenter = false,
                    style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
                )
                val tip = Offset(size.width * 0.87f, size.height * 0.23f)
                drawLine(Color(0xFF00E5FF), tip, Offset(tip.x - 4.5.dp.toPx(), tip.y - 0.5.dp.toPx()), strokeWidth = 2.4.dp.toPx(), cap = StrokeCap.Round)
                drawLine(Color(0xFF00E5FF), tip, Offset(tip.x - 0.5.dp.toPx(), tip.y - 4.5.dp.toPx()), strokeWidth = 2.4.dp.toPx(), cap = StrokeCap.Round)
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (state.direction == 1) "HORAIRE" else "ANTI-HORAIRE",
                color = Color(0xFF00E5FF),
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold
            )
        }
    }
}

@Composable
private fun SoloPlayerSeat(
    player: SoloPlayerView,
    isTurn: Boolean,
    neonColor: Color,
    isSwapCandidate: Boolean = false
) {
    val avatarKey = if (player.avatar.startsWith("avatar_")) player.avatar else "avatar_1"
    val assetBmp = rememberAssetImage("tv/tex/$avatarKey.jpg", 128, 128)
    val selfieBmp = rememberSelfieImage(player.selfieBase64)
    val backBmp = rememberAssetImage("tv/tex/solo_card_back.jpg", 64, 96)
    val swapGlow = Color(0xFF00E5FF)
    val seatScale by animateFloatAsState(
        targetValue = if (isTurn) 1.04f else if (isSwapCandidate) 1.01f else 0.97f,
        animationSpec = tween(220)
    )
    val seatAlpha by animateFloatAsState(
        targetValue = if (isTurn || isSwapCandidate) 1f else 0.74f,
        animationSpec = tween(220)
    )

    Box(
        modifier = Modifier.graphicsLayer {
            scaleX = seatScale
            scaleY = seatScale
            alpha = seatAlpha
        }
    ) {
        Row(
            modifier = Modifier
                .shadow(
                    elevation = if (isTurn) 22.dp else if (isSwapCandidate) 12.dp else 4.dp,
                    shape = RoundedCornerShape(16.dp),
                    ambientColor = if (isSwapCandidate) swapGlow else neonColor,
                    spotColor = if (isSwapCandidate) swapGlow else neonColor
                )
                .clip(RoundedCornerShape(16.dp))
                .background(
                    Brush.verticalGradient(
                        if (isTurn) listOf(Color(0xFF2B356A), Color(0xEE141A3D))
                        else if (isSwapCandidate) listOf(Color(0xEE13304A), Color(0xDD0B172A))
                        else listOf(Color(0xD91A2040), Color(0xCC0D1024))
                    )
                )
                .border(
                    width = if (isTurn) 3.dp else if (isSwapCandidate) 2.dp else 1.2.dp,
                    color = if (isTurn) Color(0xFFFFD600) else if (isSwapCandidate) swapGlow else Color(0x4DFFFFFF),
                    shape = RoundedCornerShape(16.dp)
                )
                .padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(38.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color(player.color.hex))
            )
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .border(2.dp, Color(player.color.hex), CircleShape)
                    .background(Color(0xFF1A1F38))
            ) {
                val bmp = selfieBmp ?: assetBmp
                if (bmp != null) {
                    Image(
                        bitmap = bmp,
                        contentDescription = player.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            Column {
                Text(
                    text = player.name,
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(3.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(width = 16.dp, height = 22.dp)
                            .clip(RoundedCornerShape(3.5.dp))
                            .border(1.dp, Color(0xAAFFFFFF), RoundedCornerShape(3.5.dp))
                            .background(Color(0xFF202648))
                    ) {
                        if (backBmp != null) {
                            Image(
                                bitmap = backBmp,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "${player.cardCount} carte${if (player.cardCount > 1) "s" else ""}",
                        color = Color(0xFFF1F5F9),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }
        if (isTurn && !isSwapCandidate) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .offset(x = (-4).dp, y = (-8).dp)
                    .shadow(8.dp, RoundedCornerShape(50), ambientColor = Color(0xFFFFD600), spotColor = Color(0xFFFFD600))
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xFFFFD600))
                    .border(1.dp, Color.White, RoundedCornerShape(50))
                    .padding(horizontal = 9.dp, vertical = 2.dp)
            ) {
                Text(
                    text = "À SON TOUR",
                    color = Color(0xFF141004),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 0.8.sp
                )
            }
        }
        if (isSwapCandidate) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .offset(x = (-6).dp, y = (-8).dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xFF00E5FF))
                    .border(1.dp, Color.White.copy(alpha = 0.75f), RoundedCornerShape(50))
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            ) {
                Text(
                    text = "CIBLE ⇄",
                    color = Color(0xFF04131D),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Black
                )
            }
        }
        if (player.cardCount == 1) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 6.dp, y = (-8).dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xFFFFD600))
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            ) {
                Text(
                    text = "SOLO !",
                    color = Color(0xFF141004),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Black
                )
            }
        }
    }
}

@Composable
private fun SoloPauseOverlay(state: SoloStatePayload) {
    val discPlayers = state.players.filter { it.name in state.disconnectedPlayers }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xEC04060F)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .width(540.dp)
                .shadow(28.dp, RoundedCornerShape(24.dp), ambientColor = Color(0xFF00E5FF), spotColor = Color(0xFF00E5FF))
                .clip(RoundedCornerShape(24.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFF172044), Color(0xFF0B0F24))))
                .border(2.dp, Brush.linearGradient(listOf(Color(0xFF00E5FF), Color(0xFFFF9800))), RoundedCornerShape(24.dp))
                .padding(horizontal = 36.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Color(0x28FF9800))
                    .border(1.dp, Color(0xAAFF9800), RoundedCornerShape(50))
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            ) {
                Canvas(modifier = Modifier.size(16.dp)) {
                    drawRect(Color(0xFFFFB74D), Offset(size.width * 0.18f, size.height * 0.15f), androidx.compose.ui.geometry.Size(size.width * 0.24f, size.height * 0.7f))
                    drawRect(Color(0xFFFFB74D), Offset(size.width * 0.58f, size.height * 0.15f), androidx.compose.ui.geometry.Size(size.width * 0.24f, size.height * 0.7f))
                }
                Text(
                    text = "PARTIE EN PAUSE",
                    color = Color(0xFFFFCC80),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 2.sp
                )
            }
            Spacer(Modifier.height(14.dp))
            if (discPlayers.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    discPlayers.forEach { p ->
                        val avKey = if (p.avatar.startsWith("avatar_")) p.avatar else "avatar_1"
                        val bmp = rememberSelfieImage(p.selfieBase64) ?: rememberAssetImage("tv/tex/$avKey.jpg", 128, 128)
                        Box(
                            modifier = Modifier
                                .size(62.dp)
                                .shadow(12.dp, CircleShape, ambientColor = Color(0xFFFF9800), spotColor = Color(0xFFFF9800))
                                .clip(CircleShape)
                                .border(2.5.dp, Color(p.color.hex), CircleShape)
                                .background(Color(0xFF141830))
                        ) {
                            if (bmp != null) {
                                Image(bitmap = bmp, contentDescription = p.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
            val discVerb = if (state.disconnectedPlayers.size > 1) "se sont déconnectés" else "s'est déconnecté"
            Text(
                text = "${state.disconnectedPlayers.joinToString(", ")} $discVerb",
                color = Color.White,
                fontSize = 23.sp,
                fontWeight = FontWeight.Black,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Reconnecte son téléphone et appuie sur son profil pour reprendre.",
                color = Color(0xFFCBD5E1),
                fontSize = 15.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun SoloGameOverOverlay(state: SoloStatePayload) {
    val sorted = state.players.sortedBy { it.cardCount }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xEA050711)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .width(560.dp)
                .shadow(30.dp, RoundedCornerShape(24.dp), ambientColor = Color(0xFF00E5FF), spotColor = Color(0xFF00E5FF))
                .clip(RoundedCornerShape(24.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFF161E42), Color(0xFF0B0E22))))
                .border(2.dp, Brush.linearGradient(listOf(Color(0xFF00E5FF), Color(0xFFFFD600))), RoundedCornerShape(24.dp))
                .padding(horizontal = 30.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(54.dp)
                    .shadow(14.dp, CircleShape, ambientColor = Color(0xFFFFD600), spotColor = Color(0xFFFFD600))
                    .clip(CircleShape)
                    .background(Brush.radialGradient(listOf(Color(0x55FFD600), Color(0xFF141834))))
                    .border(1.5.dp, Color(0xFFFFD600), CircleShape)
            ) {
                Canvas(modifier = Modifier.size(30.dp)) {
                    val w = size.width
                    val h = size.height
                    val gold = Brush.verticalGradient(listOf(Color(0xFFFFF8D6), Color(0xFFFFD600), Color(0xFFD97706)))
                    val strokeW = 2.4.dp.toPx()
                    drawArc(
                        brush = gold,
                        startAngle = 90f,
                        sweepAngle = 180f,
                        useCenter = false,
                        topLeft = Offset(w * 0.08f, h * 0.16f),
                        size = androidx.compose.ui.geometry.Size(w * 0.24f, h * 0.30f),
                        style = Stroke(width = strokeW, cap = StrokeCap.Round)
                    )
                    drawArc(
                        brush = gold,
                        startAngle = -90f,
                        sweepAngle = 180f,
                        useCenter = false,
                        topLeft = Offset(w * 0.68f, h * 0.16f),
                        size = androidx.compose.ui.geometry.Size(w * 0.24f, h * 0.30f),
                        style = Stroke(width = strokeW, cap = StrokeCap.Round)
                    )
                    val cup = androidx.compose.ui.graphics.Path().apply {
                        moveTo(w * 0.23f, h * 0.10f)
                        lineTo(w * 0.77f, h * 0.10f)
                        lineTo(w * 0.69f, h * 0.50f)
                        quadraticTo(w * 0.5f, h * 0.68f, w * 0.31f, h * 0.50f)
                        close()
                    }
                    drawPath(cup, brush = gold)
                    drawLine(Color(0xAAFFFFFF), Offset(w * 0.28f, h * 0.16f), Offset(w * 0.72f, h * 0.16f), strokeWidth = 1.5.dp.toPx(), cap = StrokeCap.Round)
                    drawRect(gold, Offset(w * 0.43f, h * 0.57f), androidx.compose.ui.geometry.Size(w * 0.14f, h * 0.19f))
                    drawRoundRect(
                        gold,
                        topLeft = Offset(w * 0.26f, h * 0.76f),
                        size = androidx.compose.ui.geometry.Size(w * 0.48f, h * 0.14f),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(3.dp.toPx(), 3.dp.toPx())
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = "MANCHE TERMINÉE",
                color = Color(0xFFFFD600),
                fontSize = 13.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 2.5.sp
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "${state.winnerName ?: "Un joueur"} remporte la manche !",
                color = Color.White,
                fontSize = 25.sp,
                fontWeight = FontWeight.Black,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(14.dp))
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                var effRank = 0
                sorted.forEachIndexed { idx, p ->
                    if (idx > 0 && p.cardCount > sorted[idx - 1].cardCount) effRank = idx
                    val isFirst = effRank == 0
                    val rankColor = when (effRank) {
                        0 -> Color(0xFFFFD600)
                        1 -> Color(0xFFE2E8F0)
                        2 -> Color(0xFFCD7F32)
                        else -> Color(0xFF94A3B8)
                    }
                    val avatarKey = if (p.avatar.startsWith("avatar_")) p.avatar else "avatar_1"
                    val assetBmp = rememberAssetImage("tv/tex/$avatarKey.jpg", 128, 128)
                    val selfieBmp = rememberSelfieImage(p.selfieBase64)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (isFirst) Color(0x2EFFD600) else Color(0x1CFFFFFF))
                            .border(
                                width = if (isFirst) 1.5.dp else 1.dp,
                                color = if (isFirst) Color(0xAAFFD600) else Color(0x33FFFFFF),
                                shape = RoundedCornerShape(14.dp)
                            )
                            .padding(horizontal = 14.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = "#${effRank + 1}",
                                color = rankColor,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Black,
                                modifier = Modifier.width(34.dp)
                            )
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .border(2.dp, Color(p.color.hex), CircleShape)
                                    .background(Color(0xFF1A1F38))
                            ) {
                                val bmp = selfieBmp ?: assetBmp
                                if (bmp != null) {
                                    Image(
                                        bitmap = bmp,
                                        contentDescription = p.name,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = p.name,
                                color = Color.White,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = if (p.cardCount == 0) "VAINQUEUR" else "${p.cardCount} carte${if (p.cardCount > 1) "s" else ""}",
                            color = rankColor,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = "L'hôte peut lancer une revanche ou revenir au salon depuis son téléphone.",
                color = Color(0xFF94A3B8),
                fontSize = 12.5.sp,
                textAlign = TextAlign.Center
            )
        }
    }
}
