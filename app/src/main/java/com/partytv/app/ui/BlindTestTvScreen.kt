package com.partytv.app.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.partytv.app.core.Player
import com.partytv.app.core.PlayerColor
import com.partytv.app.games.blindtest.BlindTestPhase
import com.partytv.app.games.blindtest.BlindTestPlayerView
import com.partytv.app.games.blindtest.BlindTestRoundType
import com.partytv.app.games.blindtest.BlindTestStatePayload
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val BtCyan = Color(0xFF00E5FF)
private val BtMagenta = Color(0xFFFF2E93)
private val BtPurple = Color(0xFF9C4DFF)
private val BtGlass = Color(0xB80E0A24)
private val BtGold = Color(0xFFFFD54F)
private val BtGreen = Color(0xFF00E676)

@Composable
fun BlindTestTvScreen(state: BlindTestStatePayload?) {
    val bgBmp = rememberAssetImage("tv/tex/blindtest_tv_bg.jpg", 1920, 1080)
    val vinylBmp = rememberAssetImage("tv/tex/blindtest_vinyl.jpg", 768, 768)

    val infinite = rememberInfiniteTransition(label = "btInf")
    val spinAngle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(4200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "vinylSpin"
    )
    val eqPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "eqPhase"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF090617))
    ) {
        if (bgBmp != null) {
            Image(
                bitmap = bgBmp,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }

        if (state == null || state.phase == BlindTestPhase.LOADING) {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(180.dp)
                        .graphicsLayer { rotationZ = spinAngle }
                        .clip(CircleShape)
                        .border(2.dp, Brush.sweepGradient(listOf(BtCyan, BtMagenta, BtCyan)), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    if (vinylBmp != null) {
                        Image(
                            bitmap = vinylBmp,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize().clip(CircleShape)
                        )
                    }
                }
                Spacer(Modifier.height(22.dp))
                Text(
                    text = "BLIND TEST — Chargement de la playlist Deezer…",
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            return@Box
        }

        if (state.phase == BlindTestPhase.ERROR) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 560.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(BtGlass)
                        .border(1.5.dp, BtMagenta, RoundedCornerShape(22.dp))
                        .padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "OUPS !",
                        color = BtMagenta,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = state.errorMessage ?: "Impossible de récupérer les extraits musicaux.",
                        color = Color.White,
                        fontSize = 18.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }
            return@Box
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 28.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            BtTopBar(state)

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                when (state.phase) {
                    BlindTestPhase.SETUP -> BtSetupCenter(state, vinylBmp, spinAngle, eqPhase)
                    BlindTestPhase.GAME_OVER -> BtGameOverCenter(state)
                    else -> BtStageCenter(state, vinylBmp, spinAngle, eqPhase)
                }
            }

            if (state.phase != BlindTestPhase.GAME_OVER || state.players.size > 6) {
                BtPlayersDock(
                    players = state.players,
                    isSetup = state.phase == BlindTestPhase.SETUP,
                    isGameOver = state.phase == BlindTestPhase.GAME_OVER
                )
            }
        }
    }
}

@Composable
private fun BtTopBar(state: BlindTestStatePayload) {
    val roundModeLabel = when (state.roundType) {
        BlindTestRoundType.QCM -> "QCM RAPIDE"
        BlindTestRoundType.TYPING -> "CLAVIER"
        BlindTestRoundType.BUZZER -> "BUZZER ORAL"
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0x88120D29))
            .padding(horizontal = 18.dp, vertical = 10.dp)
    ) {
        // Left: Manche X / Y
        Row(
            modifier = Modifier.align(Alignment.CenterStart),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xCC130F2A))
                    .border(
                        1.5.dp,
                        Brush.horizontalGradient(listOf(BtCyan, BtMagenta)),
                        RoundedCornerShape(50)
                    )
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            ) {
                Text(
                    text = when (state.phase) {
                        BlindTestPhase.SETUP -> "SALON BLIND TEST"
                        BlindTestPhase.GAME_OVER -> "CLASSEMENT FINAL"
                        else -> "MANCHE ${state.round} / ${state.totalRounds}"
                    },
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.sp
                )
            }
            if (state.phase != BlindTestPhase.SETUP && state.phase != BlindTestPhase.GAME_OVER) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color(0x881A1438))
                        .border(1.dp, Color(0x5500E5FF), RoundedCornerShape(50))
                        .padding(horizontal = 12.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = roundModeLabel,
                        color = BtCyan,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp
                    )
                }
            }
        }

        // Center: Theme pill
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .clip(RoundedCornerShape(50))
                .background(
                    Brush.horizontalGradient(
                        listOf(Color(0xCC0D2840), Color(0xCC2A1038))
                    )
                )
                .border(
                    1.5.dp,
                    Brush.horizontalGradient(listOf(BtCyan, BtMagenta)),
                    RoundedCornerShape(50)
                )
                .padding(horizontal = 24.dp, vertical = 6.dp)
        ) {
            Text(
                text = state.themeLabel,
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.8.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Right: Speaker vector icon (hidden on GAME_OVER)
        if (state.phase != BlindTestPhase.GAME_OVER) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .size(36.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(26.dp)) {
                    val w = size.width
                    val h = size.height
                    val speakerColor = if (state.isAudioPlaying || state.phase == BlindTestPhase.SETUP) BtCyan else BtMagenta
                    val path = Path().apply {
                        moveTo(w * 0.12f, h * 0.36f)
                        lineTo(w * 0.34f, h * 0.36f)
                        lineTo(w * 0.58f, h * 0.16f)
                        lineTo(w * 0.58f, h * 0.84f)
                        lineTo(w * 0.34f, h * 0.64f)
                        lineTo(w * 0.12f, h * 0.64f)
                        close()
                    }
                    drawPath(path, speakerColor, style = Stroke(width = 2.4f, cap = StrokeCap.Round))
                    if (state.isAudioPlaying || state.phase == BlindTestPhase.SETUP) {
                        drawArc(
                            color = BtMagenta,
                            startAngle = -45f,
                            sweepAngle = 90f,
                            useCenter = false,
                            topLeft = Offset(w * 0.56f, h * 0.25f),
                            size = Size(w * 0.24f, h * 0.50f),
                            style = Stroke(width = 2.4f, cap = StrokeCap.Round)
                        )
                        drawArc(
                            color = BtCyan,
                            startAngle = -50f,
                            sweepAngle = 100f,
                            useCenter = false,
                            topLeft = Offset(w * 0.60f, h * 0.12f),
                            size = Size(w * 0.36f, h * 0.76f),
                            style = Stroke(width = 2.4f, cap = StrokeCap.Round)
                        )
                    } else {
                        drawLine(
                            color = BtPurple,
                            start = Offset(w * 0.72f, h * 0.30f),
                            end = Offset(w * 0.72f, h * 0.70f),
                            strokeWidth = 3.2f,
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = BtPurple,
                            start = Offset(w * 0.88f, h * 0.30f),
                            end = Offset(w * 0.88f, h * 0.70f),
                            strokeWidth = 3.2f,
                            cap = StrokeCap.Round
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BtStageCenter(
    state: BlindTestStatePayload,
    vinylBmp: androidx.compose.ui.graphics.ImageBitmap?,
    spinAngle: Float,
    eqPhase: Float
) {
    val progressTarget = if (state.totalMs > 0L) {
        (state.remainingMs.toFloat() / state.totalMs.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val progress by animateFloatAsState(
        targetValue = progressTarget,
        animationSpec = tween(180, easing = LinearEasing),
        label = "btProg"
    )
    val revealCover = rememberNetworkImage(state.reveal?.coverUrl, 512)
    val stageSize = if (state.roundType == BlindTestRoundType.QCM) 198.dp else 236.dp
    val vinylSize = if (state.roundType == BlindTestRoundType.QCM) 170.dp else 204.dp
    val hubSize = if (state.roundType == BlindTestRoundType.QCM) 78.dp else 92.dp
    val revealSize = if (state.roundType == BlindTestRoundType.QCM) 168.dp else 188.dp

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            // Left Equalizer
            BtEqualizerCanvas(
                modifier = Modifier
                    .weight(1f)
                    .height(if (state.roundType == BlindTestRoundType.QCM) 140.dp else 170.dp)
                    .padding(end = 18.dp),
                phase = eqPhase,
                active = state.isAudioPlaying,
                mirrored = false
            )

            // Center Vinyl + Circular Progress Ring (strict 1:1 non-compressible circle)
            Box(
                modifier = Modifier
                    .size(stageSize)
                    .aspectRatio(1f),
                contentAlignment = Alignment.Center
            ) {
                if (state.phase == BlindTestPhase.PLAYING || state.phase == BlindTestPhase.BUZZ_LOCKED) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val strokeW = 7.dp.toPx()
                        val pad = strokeW / 2f + 2.dp.toPx()
                        val arcSize = Size(size.width - pad * 2, size.height - pad * 2)
                        drawArc(
                            color = Color(0x33FFFFFF),
                            startAngle = -90f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = Offset(pad, pad),
                            size = arcSize,
                            style = Stroke(width = strokeW)
                        )
                        val sweep = 360f * progress
                        drawArc(
                            brush = Brush.linearGradient(listOf(BtCyan, BtMagenta, BtCyan)),
                            startAngle = -90f,
                            sweepAngle = sweep,
                            useCenter = false,
                            topLeft = Offset(pad, pad),
                            size = arcSize,
                            style = Stroke(width = strokeW, cap = StrokeCap.Round)
                        )
                        val rad = ((-90f + sweep) * PI / 180.0)
                        val r = arcSize.width / 2f
                        val cx = size.width / 2f + (r * cos(rad)).toFloat()
                        val cy = size.height / 2f + (r * sin(rad)).toFloat()
                        drawCircle(color = Color.White, radius = 6.dp.toPx(), center = Offset(cx, cy))
                    }
                } else if (state.phase == BlindTestPhase.REVEAL) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawCircle(
                            brush = Brush.radialGradient(
                                listOf(Color(0x5500E5FF), Color(0x33FF2E93), Color.Transparent)
                            ),
                            radius = size.minDimension / 2f
                        )
                    }
                }

                if (state.phase != BlindTestPhase.REVEAL) {
                    Box(
                        modifier = Modifier
                            .size(vinylSize)
                            .aspectRatio(1f)
                            .graphicsLayer {
                                rotationZ = if (state.isAudioPlaying) spinAngle else 0f
                            }
                            .clip(CircleShape)
                    ) {
                        if (vinylBmp != null) {
                            Image(
                                bitmap = vinylBmp,
                                contentDescription = "Vinyle",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color(0xFF14121D))
                            )
                        }
                    }
                }

                if (state.phase == BlindTestPhase.REVEAL && revealCover != null) {
                    Box(
                        modifier = Modifier
                            .size(revealSize)
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF110C24))
                            .border(2.dp, Brush.linearGradient(listOf(BtCyan, BtMagenta)), RoundedCornerShape(10.dp))
                            .padding(3.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            bitmap = revealCover,
                            contentDescription = state.reveal?.title,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(6.dp))
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .size(hubSize)
                            .aspectRatio(1f)
                            .clip(CircleShape)
                            .background(Color(0xFF110C24))
                            .border(2.5.dp, Brush.linearGradient(listOf(BtCyan, BtMagenta)), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        if (state.phase == BlindTestPhase.BUZZ_LOCKED && state.buzzedPlayerName != null) {
                            Text(
                                text = "BUZZ !",
                                color = BtMagenta,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        } else {
                            val sec = ((state.remainingMs + 999L) / 1000L).toInt().coerceAtLeast(0)
                            Text(
                                text = if (state.phase == BlindTestPhase.PLAYING) "${sec}s" else "?",
                                color = BtCyan,
                                fontSize = if (state.phase == BlindTestPhase.PLAYING) 28.sp else 38.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }
            }

            // Right Equalizer
            BtEqualizerCanvas(
                modifier = Modifier
                    .weight(1f)
                    .height(if (state.roundType == BlindTestRoundType.QCM) 140.dp else 170.dp)
                    .padding(start = 18.dp),
                phase = eqPhase,
                active = state.isAudioPlaying,
                mirrored = true
            )
        }

        // Bottom prompt / Reveal info / QCM preview
        Spacer(Modifier.height(6.dp))
        when (state.phase) {
            BlindTestPhase.ROUND_INTRO -> {
                Text(
                    text = "PRÉPAREZ-VOUS : ${state.questionPrompt}",
                    color = BtCyan,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.5.sp
                )
                if (state.roundType == BlindTestRoundType.BUZZER && !state.arbitratorName.isNullOrBlank()) {
                    Spacer(Modifier.height(6.dp))
                    BtStatusPill("ARBITRE : ${state.arbitratorName.uppercase()} • VALIDE SUR SON TÉLÉPHONE")
                } else if (state.roundType == BlindTestRoundType.TYPING) {
                    Spacer(Modifier.height(6.dp))
                    BtStatusPill("TAPEZ LA RÉPONSE SUR VOTRE TÉLÉPHONE")
                }
            }
            BlindTestPhase.BUZZ_LOCKED -> {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Brush.horizontalGradient(listOf(Color(0xDD380A3E), Color(0xDD1A0B2E))))
                            .border(2.dp, BtMagenta, RoundedCornerShape(50))
                            .padding(horizontal = 26.dp, vertical = 9.dp)
                    ) {
                        Text(
                            text = "${state.buzzedPlayerName?.uppercase() ?: "UN JOUEUR"} A BUZZÉ ! RÉPONSE À L'ORAL…",
                            color = Color.White,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    if (!state.arbitratorName.isNullOrBlank()) {
                        Spacer(Modifier.height(6.dp))
                        BtArbitratorPill(state.arbitratorName)
                    }
                }
            }
            BlindTestPhase.REVEAL -> {
                val rev = state.reveal
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clip(RoundedCornerShape(18.dp))
                        .background(Brush.horizontalGradient(listOf(Color(0xCC191136), Color(0xCC291038))))
                        .border(1.5.dp, Brush.horizontalGradient(listOf(BtCyan, BtMagenta)), RoundedCornerShape(18.dp))
                        .padding(horizontal = 28.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = rev?.title ?: "",
                        color = Color.White,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = rev?.artist ?: "",
                        color = BtCyan,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!rev?.winnerName.isNullOrBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(Color(0x3300E676))
                                .border(1.dp, BtGreen, RoundedCornerShape(50))
                                .padding(horizontal = 12.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = "MEILLEUR TEMPS : ${rev?.winnerName?.uppercase()} (+${formatFrenchPoints(rev?.winnerDelta ?: 0)} PTS)",
                                color = BtGreen,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }
            }
            else -> {
                Text(
                    text = state.questionPrompt,
                    color = Color.White,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.2.sp
                )
                if (state.roundType == BlindTestRoundType.BUZZER && !state.arbitratorName.isNullOrBlank()) {
                    Spacer(Modifier.height(6.dp))
                    BtStatusPill("ARBITRE : ${state.arbitratorName.uppercase()} • VALIDE SUR SON TÉLÉPHONE")
                } else if (state.roundType == BlindTestRoundType.TYPING) {
                    Spacer(Modifier.height(6.dp))
                    BtStatusPill("TAPEZ LA RÉPONSE SUR VOTRE TÉLÉPHONE")
                }
                if (state.roundType == BlindTestRoundType.QCM && state.qcmOptions.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    val letters = listOf("A", "B", "C", "D")
                    val badgeColors = listOf(BtCyan, BtMagenta, BtGold, BtPurple)
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 48.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        for (rowIdx in 0..1) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                for (colIdx in 0..1) {
                                    val i = rowIdx * 2 + colIdx
                                    val opt = state.qcmOptions.getOrNull(i)
                                    if (opt != null) {
                                        val bCol = badgeColors[i]
                                        Row(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(
                                                    Brush.verticalGradient(
                                                        listOf(
                                                            bCol.copy(alpha = 0.28f),
                                                            Color(0xFF140D2B)
                                                        )
                                                    )
                                                )
                                                .border(1.5.dp, bCol, RoundedCornerShape(14.dp))
                                                .padding(horizontal = 12.dp, vertical = 9.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(30.dp)
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(bCol),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = letters[i],
                                                    color = Color(0xFF090617),
                                                    fontSize = 15.sp,
                                                    fontWeight = FontWeight.ExtraBold
                                                )
                                            }
                                            Spacer(Modifier.width(10.dp))
                                            Text(
                                                text = opt.label,
                                                color = Color.White,
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun BtEqualizerCanvas(
    modifier: Modifier,
    phase: Float,
    active: Boolean,
    mirrored: Boolean
) {
    Canvas(modifier = modifier) {
        val barCount = 16
        val gap = size.width / (barCount * 1.8f)
        val barW = (size.width - gap * (barCount - 1)) / barCount
        val centerY = size.height / 2f

        for (i in 0 until barCount) {
            val idx = if (mirrored) i else (barCount - 1 - i)
            val env = sin((idx + 1).toFloat() / (barCount + 1) * PI).toFloat()
            val wave = if (active) {
                0.35f + 0.65f * ((sin(phase * 2f + idx * 0.65f) + 1f) / 2f)
            } else {
                0.14f
            }
            val barH = (size.height * 0.88f * env * wave).coerceAtLeast(10f)
            val x = i * (barW + gap)
            val t = idx.toFloat() / barCount.toFloat()
            val col = if (t < 0.5f) BtCyan else BtMagenta
            drawRoundRect(
                brush = Brush.verticalGradient(listOf(col, BtPurple, col)),
                topLeft = Offset(x, centerY - barH / 2f),
                size = Size(barW, barH),
                cornerRadius = CornerRadius(barW / 2f, barW / 2f)
            )
        }
    }
}

@Composable
private fun BtSetupCenter(
    state: BlindTestStatePayload,
    vinylBmp: androidx.compose.ui.graphics.ImageBitmap?,
    spinAngle: Float,
    eqPhase: Float
) {
    val modeFr = when (state.configMode) {
        "qcm" -> "100% QCM"
        "typing" -> "100% CLAVIER"
        "buzzer" -> "100% BUZZER"
        else -> "MIXTE"
    }
    val diffFr = when (state.configDifficulty) {
        "easy" -> "HITS"
        "expert" -> "EXPERT"
        else -> "ÉQUILIBRÉ"
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        // Neon typographic wordmark + glow bar
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "BLIND TEST",
                color = Color.White,
                fontSize = 38.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 5.sp
            )
            Spacer(Modifier.height(4.dp))
            Box(
                modifier = Modifier
                    .width(220.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Brush.horizontalGradient(listOf(BtCyan, BtMagenta, BtGold)))
            )
        }
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            BtEqualizerCanvas(
                modifier = Modifier
                    .weight(1f)
                    .height(140.dp)
                    .padding(end = 18.dp),
                phase = eqPhase,
                active = true,
                mirrored = false
            )

            Box(
                modifier = Modifier.size(220.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(200.dp)
                        .graphicsLayer { rotationZ = spinAngle * 0.4f }
                        .clip(CircleShape)
                        .border(2.dp, Brush.sweepGradient(listOf(BtCyan, BtMagenta, BtCyan)), CircleShape)
                ) {
                    if (vinylBmp != null) {
                        Image(
                            bitmap = vinylBmp,
                            contentDescription = "Vinyle",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .size(84.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF110C24))
                        .border(2.dp, Brush.linearGradient(listOf(BtCyan, BtMagenta)), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.size(34.dp)) {
                        val w = size.width
                        val h = size.height
                        drawCircle(color = BtCyan, radius = w * 0.14f, center = Offset(w * 0.28f, h * 0.76f))
                        drawCircle(color = BtMagenta, radius = w * 0.14f, center = Offset(w * 0.74f, h * 0.68f))
                        drawLine(color = BtCyan, start = Offset(w * 0.40f, h * 0.76f), end = Offset(w * 0.40f, h * 0.22f), strokeWidth = 4f, cap = StrokeCap.Round)
                        drawLine(color = BtMagenta, start = Offset(w * 0.86f, h * 0.68f), end = Offset(w * 0.86f, h * 0.14f), strokeWidth = 4f, cap = StrokeCap.Round)
                        drawLine(color = BtCyan, start = Offset(w * 0.40f, h * 0.22f), end = Offset(w * 0.86f, h * 0.14f), strokeWidth = 5f, cap = StrokeCap.Round)
                    }
                }
            }

            BtEqualizerCanvas(
                modifier = Modifier
                    .weight(1f)
                    .height(140.dp)
                    .padding(start = 18.dp),
                phase = eqPhase,
                active = true,
                mirrored = true
            )
        }

        Text(
            text = "${state.hostName.uppercase().ifBlank { "L'HÔTE" }} PRÉPARE LA PLAYLIST…",
            color = Color.White,
            fontSize = 22.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 1.4.sp
        )
        Spacer(Modifier.height(10.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val pills = buildList {
                add(modeFr to BtCyan)
                add("${state.configRoundCount} MANCHES" to BtMagenta)
                add("${state.configClipSeconds}s / EXTRAIT" to BtGold)
                add(diffFr to BtPurple)
                if (state.aperoMode) add("MODE APÉRO" to BtGreen)
            }
            pills.forEach { (txt, col) ->
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(col.copy(alpha = 0.16f))
                        .border(1.5.dp, col.copy(alpha = 0.75f), RoundedCornerShape(50))
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = txt,
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.8.sp
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun BtStatusPill(text: String) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(Color(0xAA161036))
            .border(1.2.dp, BtCyan.copy(alpha = 0.7f), RoundedCornerShape(50))
            .padding(horizontal = 14.dp, vertical = 4.dp)
    ) {
        Text(
            text = text,
            color = BtCyan,
            fontSize = 12.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 1.sp
        )
    }
}

@Composable
private fun BtArbitratorPill(name: String) {
    BtStatusPill("ARBITRE : ${name.uppercase()} • VALIDE SUR SON TÉLÉPHONE")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BtPlayersDock(
    players: List<BlindTestPlayerView>,
    isSetup: Boolean = false,
    isGameOver: Boolean = false
) {
    val shown = players.take(12)
    val bestDelta = players.maxOfOrNull { it.roundDelta } ?: 0
    val overallMax = players.maxOfOrNull { it.score } ?: 0
    val compact = shown.size > 6
    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xBB191238), Color(0xCC0D0920))
                )
            )
            .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(18.dp))
            .padding(horizontal = 14.dp, vertical = if (compact) 8.dp else 10.dp),
        horizontalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 12.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        shown.forEach { p ->
            val pCol = parseHexColor(p.colorHex)
            val isRoundBest = !isSetup && !isGameOver && p.roundDelta > 0 && p.roundDelta == bestDelta
            val isOverallWinner = isGameOver && p.score == overallMax && overallMax > 0
            val showRoundGain = !isSetup && !isGameOver && p.roundDelta > 0
            val isBuzzedActive = !isSetup && !isGameOver && p.buzzed
            val isCorrectActive = !isSetup && !isGameOver && p.answeredCorrect
            val fakePlayer = Player(
                id = p.id,
                name = p.name,
                color = PlayerColor.RED,
                avatar = p.avatar,
                selfieBase64 = p.selfieBase64,
                isHost = p.isHost,
                isBot = p.isBot,
                connected = true
            )
            Row(
                modifier = Modifier
                    .width(if (compact) 168.dp else 210.dp)
                    .shadow(if (isOverallWinner || isBuzzedActive) 10.dp else 4.dp, RoundedCornerShape(14.dp))
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        when {
                            isOverallWinner -> Brush.verticalGradient(listOf(Color(0xFF3E3012), Color(0xFF1A140B)))
                            isBuzzedActive -> Brush.verticalGradient(listOf(Color(0x66FF2E93), Color(0xCC1E0E2E)))
                            else -> Brush.verticalGradient(listOf(Color(0xFF211A48), Color(0xFF120D28)))
                        }
                    )
                    .border(
                        width = if (isOverallWinner || isBuzzedActive || isRoundBest || isCorrectActive) 2.dp else 1.2.dp,
                        color = when {
                            isOverallWinner -> BtGold
                            isBuzzedActive -> BtMagenta
                            isCorrectActive -> BtGreen
                            else -> pCol.copy(alpha = 0.72f)
                        },
                        shape = RoundedCornerShape(14.dp)
                    )
                    .padding(horizontal = if (compact) 8.dp else 10.dp, vertical = if (compact) 6.dp else 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PlayerToken(
                    player = fakePlayer,
                    size = if (compact) 32.dp else 40.dp,
                    borderWidth = 2.dp,
                    overrideBorderColor = if (isOverallWinner) BtGold else pCol
                )
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = p.name.uppercase(),
                        color = if (isOverallWinner) BtGold else Color.White,
                        fontSize = if (compact) 12.sp else 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = when {
                            isSetup -> if (p.isHost) "HÔTE" else "EN LIGNE"
                            showRoundGain -> "${formatFrenchPoints(p.score)} PTS (+${formatFrenchPoints(p.roundDelta)})"
                            else -> "${formatFrenchPoints(p.score)} PTS"
                        },
                        color = when {
                            isSetup -> if (p.isHost) BtGold else BtCyan
                            isOverallWinner -> BtGold
                            showRoundGain -> BtGreen
                            else -> Color(0xFFD6D2F0)
                        },
                        fontSize = if (compact) 11.sp else 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (isRoundBest || isOverallWinner) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(BtGold)
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "#1",
                            color = Color(0xFF090617),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BtGameOverCenter(state: BlindTestStatePayload) {
    val sorted = state.players.sortedByDescending { it.score }
    val winnerLabel = (state.winnerName ?: "CHAMPION").uppercase()
    val verb = if (winnerLabel.contains(" & ")) "REMPORTENT" else "REMPORTE"
    val top3 = sorted.take(3)
    val rest = sorted.drop(3).take(3)
    Column(
        modifier = Modifier
            .widthIn(max = 660.dp)
            .clip(RoundedCornerShape(26.dp))
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF1B133F), Color(0xFF0B081D))
                )
            )
            .border(2.dp, Brush.horizontalGradient(listOf(BtCyan, BtMagenta)), RoundedCornerShape(26.dp))
            .padding(horizontal = 24.dp, vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Vector Trophy Crest
        Canvas(modifier = Modifier.size(38.dp)) {
            val w = size.width
            val h = size.height
            val cup = Path().apply {
                moveTo(w * 0.24f, h * 0.16f)
                lineTo(w * 0.76f, h * 0.16f)
                lineTo(w * 0.68f, h * 0.56f)
                lineTo(w * 0.32f, h * 0.56f)
                close()
            }
            drawPath(cup, BtGold)
            drawArc(
                color = BtGold,
                startAngle = 90f,
                sweepAngle = 180f,
                useCenter = false,
                topLeft = Offset(w * 0.10f, h * 0.20f),
                size = Size(w * 0.20f, h * 0.28f),
                style = Stroke(width = 3.2f, cap = StrokeCap.Round)
            )
            drawArc(
                color = BtGold,
                startAngle = -90f,
                sweepAngle = 180f,
                useCenter = false,
                topLeft = Offset(w * 0.70f, h * 0.20f),
                size = Size(w * 0.20f, h * 0.28f),
                style = Stroke(width = 3.2f, cap = StrokeCap.Round)
            )
            drawLine(BtGold, Offset(w * 0.50f, h * 0.56f), Offset(w * 0.50f, h * 0.78f), strokeWidth = 4.5f)
            drawRoundRect(
                color = BtGold,
                topLeft = Offset(w * 0.30f, h * 0.78f),
                size = Size(w * 0.40f, h * 0.12f),
                cornerRadius = CornerRadius(6f, 6f)
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = "FIN DU BLIND TEST",
            color = BtCyan,
            fontSize = 13.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 2.4.sp
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = "$winnerLabel $verb LA PARTIE !",
            color = BtGold,
            fontSize = 25.sp,
            fontWeight = FontWeight.Black,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(12.dp))

        // Podium Top 3 (2nd - 1st - 3rd) with competition tie ranks
        val ranksById = buildMap<String, Int> {
            var curRank = 1
            sorted.forEachIndexed { idx, pl ->
                if (idx > 0 && pl.score < sorted[idx - 1].score) curRank = idx + 1
                put(pl.id, curRank)
            }
        }
        if (top3.size >= 3) {
            val podiumOrder = listOf(1 to top3[1], 0 to top3[0], 2 to top3[2])
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                podiumOrder.forEach { (rankIdx, p) ->
                    val actualRank = ranksById[p.id] ?: (rankIdx + 1)
                    val pCol = parseHexColor(p.colorHex)
                    val accent = when (actualRank) {
                        1 -> BtGold
                        2 -> BtCyan
                        else -> BtMagenta
                    }
                    val cardH = when (actualRank) {
                        1 -> 142.dp
                        2 -> 124.dp
                        else -> 114.dp
                    }
                    val fakePlayer = Player(
                        id = p.id,
                        name = p.name,
                        color = PlayerColor.RED,
                        avatar = p.avatar,
                        selfieBase64 = p.selfieBase64,
                        isHost = p.isHost,
                        isBot = p.isBot,
                        connected = true
                    )
                    val cardBg = when (actualRank) {
                        1 -> Color(0xFF3E3015)
                        2 -> Color(0xFF122C42)
                        else -> Color(0xFF331438)
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .height(cardH)
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                Brush.verticalGradient(
                                    listOf(cardBg, Color(0xFF100B24))
                                )
                            )
                            .border(if (actualRank == 1) 2.dp else 1.4.dp, accent, RoundedCornerShape(16.dp))
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(accent)
                                .padding(horizontal = 10.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "#$actualRank",
                                color = Color(0xFF090617),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Black
                            )
                        }
                        PlayerToken(
                            player = fakePlayer,
                            size = if (rankIdx == 0) 46.dp else 36.dp,
                            borderWidth = 2.dp,
                            overrideBorderColor = if (actualRank == 1) BtGold else pCol
                        )
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = p.name.uppercase(),
                                color = if (actualRank == 1) BtGold else Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${formatFrenchPoints(p.score)} PTS",
                                color = accent,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Black
                            )
                        }
                    }
                }
            }
        }

        val listRows = if (top3.size >= 3) rest else sorted
        if (listRows.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            listRows.forEachIndexed { idx, p ->
                val rank = ranksById[p.id] ?: (if (top3.size >= 3) idx + 4 else idx + 1)
                val pCol = parseHexColor(p.colorHex)
                val fakePlayer = Player(
                    id = p.id,
                    name = p.name,
                    color = PlayerColor.RED,
                    avatar = p.avatar,
                    selfieBase64 = p.selfieBase64,
                    isHost = p.isHost,
                    isBot = p.isBot,
                    connected = true
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Brush.verticalGradient(listOf(Color(0x99201846), Color(0xAA120D28))))
                        .border(1.dp, Color(0x44FFFFFF), RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Text(
                            text = "#$rank",
                            color = BtCyan,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Spacer(Modifier.width(8.dp))
                        PlayerToken(player = fakePlayer, size = 28.dp, borderWidth = 1.5.dp, overrideBorderColor = pCol)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = p.name.uppercase(),
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = "${formatFrenchPoints(p.score)} PTS",
                        color = BtCyan,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }

        if (!state.aperoGage.isNullOrBlank()) {
            Spacer(Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Brush.horizontalGradient(listOf(Color(0x44FF2E93), Color(0x449C4DFF))))
                    .border(1.4.dp, BtMagenta.copy(alpha = 0.8f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "GAGE APÉRO : ${state.aperoGage}",
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

private fun formatFrenchPoints(points: Int): String {
    val absVal = kotlin.math.abs(points)
    val prefix = if (points < 0) "-" else ""
    val s = absVal.toString()
    if (s.length <= 3) return points.toString()
    val sb = StringBuilder()
    var count = 0
    for (i in s.length - 1 downTo 0) {
        sb.append(s[i])
        count++
        if (count % 3 == 0 && i != 0) sb.append(' ')
    }
    return prefix + sb.reverse().toString()
}

private fun parseHexColor(hex: String): Color {
    return runCatching {
        Color(android.graphics.Color.parseColor(hex))
    }.getOrDefault(BtCyan)
}
