package com.partytv.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.zIndex
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.partytv.app.R
import com.partytv.app.core.Player
import com.partytv.app.core.PlayerColor
import com.partytv.app.games.dixcord.DixCordCardView
import com.partytv.app.games.dixcord.DixCordPhase
import com.partytv.app.games.dixcord.DixCordPlayerView
import com.partytv.app.games.dixcord.DixCordStatePayload
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

private val DcBgTop = Color(0xFF070A1F)
private val DcBgMid = Color(0xFF130E36)
private val DcBgBot = Color(0xFF07091C)
private val DcGold = Color(0xFFFACC15)
private val DcGoldDeep = Color(0xFFD97706)
private val DcCyan = Color(0xFF38BDF8)
private val DcPink = Color(0xFFFF2E6E)
private val DcGreen = Color(0xFF22C55E)
private val DcRed = Color(0xFFEF4444)
private val DcCardPaper = Color(0xFFF8FAFC)
private val DcDisplay = FontFamily(
    Font(R.font.picasso_display, FontWeight.Normal),
    Font(R.font.picasso_display, FontWeight.Bold),
    Font(R.font.picasso_display, FontWeight.ExtraBold),
    Font(R.font.picasso_display, FontWeight.Black)
)

private val ScaleColors = listOf(
    Color(0xFFE11D48), // 1
    Color(0xFFF43F5E), // 2
    Color(0xFFC026D3), // 3
    Color(0xFF7C3AED), // 4
    Color(0xFF3B82F6), // 5
    Color(0xFF06B6D4), // 6
    Color(0xFF14B8A6), // 7
    Color(0xFF84CC16), // 8
    Color(0xFFF59E0B), // 9
    Color(0xFFFACC15)  // 10
)

private fun parseCardHex(hex: String, fallback: Color = DcCyan): Color =
    runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(fallback)

@Composable
fun DixCordTvScreen(state: DixCordStatePayload?) {
    val st = state ?: DixCordStatePayload()

    val infiniteTransition = rememberInfiniteTransition(label = "dix_cord_studio")
    val spotlightSwing by infiniteTransition.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(5200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "spot_swing"
    )
    val spotlightPulse by infiniteTransition.animateFloat(
        initialValue = 0.16f,
        targetValue = 0.30f,
        animationSpec = infiniteRepeatable(
            animation = tween(2800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "spot_pulse"
    )
    val levitateClock by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "levitate_clock"
    )
    val scaleShimmer by infiniteTransition.animateFloat(
        initialValue = -0.25f,
        targetValue = 1.25f,
        animationSpec = infiniteRepeatable(
            animation = tween(3200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "scale_shimmer"
    )
    val bulbBlink by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "bulb_blink"
    )
    val arrowPulse by infiniteTransition.animateFloat(
        initialValue = 0.52f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(750, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "arrow_pulse"
    )

    // Screen shake & red flash on error (life lost)
    val shakeX = remember { Animatable(0f) }
    val errorFlashAlpha = remember { Animatable(0f) }
    LaunchedEffect(st.lastEventSeq) {
        if (st.lastEventSeq > 0L && st.lastEventKind == "ERROR") {
            errorFlashAlpha.snapTo(0.45f)
            errorFlashAlpha.animateTo(0f, tween(520))
        }
    }
    LaunchedEffect(st.lastEventSeq) {
        if (st.lastEventSeq > 0L && st.lastEventKind == "ERROR") {
            val offsets = listOf(-18f, 16f, -12f, 10f, -6f, 4f, 0f)
            for (x in offsets) {
                shakeX.animateTo(x, tween(45))
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(DcBgTop, DcBgMid, DcBgBot)))
            .graphicsLayer { translationX = shakeX.value }
    ) {
        // 1. Bespoke Studio Arena Backdrop + Animated Spotlights & Neon Rim
        Image(
            painter = painterResource(id = R.drawable.dixcord_stage_bg),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .alpha(0.76f)
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0x5A060818), Color(0x400E1032), Color(0x68050716))
                    )
                )
        )
        StudioStageBackdrop(
            swing = spotlightSwing,
            pulse = spotlightPulse
        )

        // 2. Confetti & Gold Sparks strictly in side margins behind HUD on Perfect Round or Game Over
        if ((st.phase == DixCordPhase.ROUND_RESULT && st.perfectRound) || st.phase == DixCordPhase.GAME_OVER) {
            DixCordFestiveSideFxOverlay(
                showBursts = st.phase == DixCordPhase.GAME_OVER,
                modifier = Modifier.fillMaxSize()
            )
        }

        // 3. Main Vertical TV Layout (rendered above confetti so text is never obscured)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            DixCordTopHeader(st = st, bulbBlink = bulbBlink)

            when (st.phase) {
                DixCordPhase.GAME_OVER -> {
                    DixCordGameOverCenter(st = st, modifier = Modifier.weight(1f))
                }
                DixCordPhase.ROUND_RESULT -> {
                    DixCordRoundResultCenter(
                        st = st,
                        levitateClock = levitateClock,
                        scaleShimmer = scaleShimmer,
                        modifier = Modifier.weight(1f)
                    )
                }
                else -> {
                    DixCordActiveRoundCenter(
                        st = st,
                        levitateClock = levitateClock,
                        scaleShimmer = scaleShimmer,
                        arrowPulse = arrowPulse,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            DixCordBottomBar(st = st)
        }

        // 4. Red Flash Vignette on Life Lost
        if (errorFlashAlpha.value > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            0.35f to Color.Transparent,
                            1.0f to DcRed.copy(alpha = errorFlashAlpha.value)
                        )
                    )
            )
        }
    }
}

@Composable
private fun StudioStageBackdrop(swing: Float, pulse: Float) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        // Subtle studio radial vignette
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x552E1065), Color.Transparent),
                center = Offset(w * 0.5f, h * 0.42f),
                radius = w * 0.55f
            )
        )

        // Subtle tribune steps in background left & right
        val stepStroke = Color(0x2864748B)
        for (i in 0..4) {
            val y = h * (0.52f + i * 0.036f)
            drawLine(stepStroke, Offset(w * 0.02f, y), Offset(w * 0.24f, y - h * 0.02f), strokeWidth = 2f)
            drawLine(stepStroke, Offset(w * 0.76f, y - h * 0.02f), Offset(w * 0.98f, y), strokeWidth = 2f)
        }

        // Neon side rim lines (red left, cyan right)
        drawLine(
            brush = Brush.horizontalGradient(listOf(DcPink.copy(alpha = 0.7f), Color.Transparent)),
            start = Offset(0f, h * 0.22f),
            end = Offset(w * 0.16f, h * 0.28f),
            strokeWidth = 3.5f
        )
        drawLine(
            brush = Brush.horizontalGradient(listOf(DcCyan.copy(alpha = 0.65f), Color.Transparent)),
            start = Offset(0f, h * 0.27f),
            end = Offset(w * 0.14f, h * 0.32f),
            strokeWidth = 2.5f
        )
        drawLine(
            brush = Brush.horizontalGradient(listOf(Color.Transparent, DcPink.copy(alpha = 0.7f))),
            start = Offset(w * 0.84f, h * 0.28f),
            end = Offset(w, h * 0.22f),
            strokeWidth = 3.5f
        )
        drawLine(
            brush = Brush.horizontalGradient(listOf(Color.Transparent, DcCyan.copy(alpha = 0.65f))),
            start = Offset(w * 0.86f, h * 0.32f),
            end = Offset(w, h * 0.27f),
            strokeWidth = 2.5f
        )

        // Sweeping top-left spotlight beam
        val leftOffset = swing * w * 0.08f
        val leftBeam = Path().apply {
            moveTo(w * 0.08f, -20f)
            lineTo(w * 0.16f, -20f)
            lineTo(w * 0.44f + leftOffset, h * 0.88f)
            lineTo(w * 0.18f + leftOffset, h * 0.88f)
            close()
        }
        drawPath(
            path = leftBeam,
            brush = Brush.verticalGradient(
                0f to DcCyan.copy(alpha = pulse),
                0.75f to DcCyan.copy(alpha = pulse * 0.25f),
                1f to Color.Transparent
            )
        )

        // Sweeping top-right spotlight beam
        val rightOffset = -swing * w * 0.08f
        val rightBeam = Path().apply {
            moveTo(w * 0.84f, -20f)
            lineTo(w * 0.92f, -20f)
            lineTo(w * 0.82f + rightOffset, h * 0.88f)
            lineTo(w * 0.56f + rightOffset, h * 0.88f)
            close()
        }
        drawPath(
            path = rightBeam,
            brush = Brush.verticalGradient(
                0f to DcCyan.copy(alpha = pulse),
                0.75f to DcCyan.copy(alpha = pulse * 0.25f),
                1f to Color.Transparent
            )
        )

        // Warm gold bottom stage floor uplights
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(DcGold.copy(alpha = 0.24f), Color.Transparent),
                center = Offset(w * 0.08f, h * 0.78f),
                radius = w * 0.15f
            ),
            radius = w * 0.15f,
            center = Offset(w * 0.08f, h * 0.78f)
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(DcGold.copy(alpha = 0.24f), Color.Transparent),
                center = Offset(w * 0.92f, h * 0.78f),
                radius = w * 0.15f
            ),
            radius = w * 0.15f,
            center = Offset(w * 0.92f, h * 0.78f)
        )

        // Curved studio stage floor edge
        drawArc(
            brush = Brush.horizontalGradient(listOf(Color.Transparent, DcCyan.copy(alpha = 0.45f), Color.Transparent)),
            startAngle = 190f,
            sweepAngle = 160f,
            useCenter = false,
            topLeft = Offset(w * 0.04f, h * 0.78f),
            size = Size(w * 0.92f, h * 0.28f),
            style = Stroke(width = 3f)
        )
    }
}

@Composable
private fun DixCordTopHeader(st: DixCordStatePayload, bulbBlink: Float) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        // Left: Logo + Round Badge
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xD8111636))
                .border(1.4.dp, Color(0x6638BDF8), RoundedCornerShape(16.dp))
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.logo_dix_cord_cutout),
                contentDescription = "Dix-Cord",
                contentScale = ContentScale.Fit,
                modifier = Modifier.height(36.dp)
            )
            Box(
                modifier = Modifier
                    .width(1.5.dp)
                    .height(28.dp)
                    .background(Color(0x44CBD5E1))
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = if (st.phase == DixCordPhase.GAME_OVER) "FIN DE PARTIE" else "MANCHE ${st.roundNumber}",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF94A3B8),
                    letterSpacing = 0.8.sp
                )
                Text(
                    text = when (st.phase) {
                        DixCordPhase.ROUND_RESULT -> "TERMINÉE !"
                        DixCordPhase.GAME_OVER -> "${st.totalRounds} MANCHES"
                        else -> "${st.roundNumber} / ${st.totalRounds}"
                    },
                    fontFamily = DcDisplay,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White
                )
            }
        }

        // Center: Marquee Theme Banner with Animated Golden Bulbs
        Box(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 18.dp),
            contentAlignment = Alignment.TopCenter
        ) {
            val isResult = st.phase == DixCordPhase.ROUND_RESULT
            val isGameOver = st.phase == DixCordPhase.GAME_OVER

            Box(contentAlignment = Alignment.TopCenter) {
                // Bulbs marquee panel
                Box(
                    modifier = Modifier
                        .padding(top = if (isResult || isGameOver) 4.dp else 14.dp)
                        .widthIn(min = 440.dp, max = 720.dp)
                        .shadow(16.dp, RoundedCornerShape(18.dp), ambientColor = DcGold, spotColor = DcGold)
                        .clip(RoundedCornerShape(18.dp))
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0xFF17184A), Color(0xFF0C0E2C))
                            )
                        )
                        .border(2.5.dp, DcGold, RoundedCornerShape(18.dp))
                        .drawBehind {
                            val pad = 7.dp.toPx()
                            val innerW = (size.width - pad * 2).coerceAtLeast(20f)
                            val innerH = (size.height - pad * 2).coerceAtLeast(20f)
                            val idealStep = 22.dp.toPx()
                            val countX = (innerW / idealStep).roundToInt().coerceAtLeast(10)
                            val countY = (innerH / idealStep).roundToInt().coerceAtLeast(2)
                            val stepX = innerW / countX
                            val stepY = innerH / countY
                            val rCore = 2.6.dp.toPx()
                            val rBrass = 4.2.dp.toPx()
                            val rHalo = 9.5.dp.toPx()
                            val drawMarqueeBulb = { pos: Offset, lit: Float ->
                                drawCircle(
                                    brush = Brush.radialGradient(
                                        colors = listOf(DcGold.copy(alpha = lit * 0.48f), Color.Transparent),
                                        center = pos,
                                        radius = rHalo
                                    ),
                                    radius = rHalo,
                                    center = pos
                                )
                                drawCircle(Color(0xFF92400E), rBrass, pos)
                                drawCircle(
                                    brush = Brush.radialGradient(
                                        colors = listOf(Color(0xFFFFFBEB), DcGold.copy(alpha = lit), Color(0xFFD97706)),
                                        center = Offset(pos.x - 0.8f, pos.y - 0.8f),
                                        radius = rCore * 1.2f
                                    ),
                                    radius = rCore,
                                    center = pos
                                )
                            }
                            for (i in 0..countX) {
                                val lit = if ((i % 2) == 0) (0.56f + bulbBlink * 0.44f) else (1f - bulbBlink * 0.44f)
                                drawMarqueeBulb(Offset(pad + i * stepX, pad), lit)
                                drawMarqueeBulb(Offset(pad + i * stepX, size.height - pad), lit)
                            }
                            for (j in 1 until countY) {
                                val lit = if ((j % 2) == 0) (0.56f + bulbBlink * 0.44f) else (1f - bulbBlink * 0.44f)
                                drawMarqueeBulb(Offset(pad, pad + j * stepY), lit)
                                drawMarqueeBulb(Offset(size.width - pad, pad + j * stepY), lit)
                            }
                        }
                        .padding(horizontal = 26.dp, vertical = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val themeFontSize = when {
                        isResult || isGameOver -> 22.sp
                        st.theme.length > 56 -> 16.sp
                        st.theme.length > 42 -> 17.5.sp
                        else -> 19.sp
                    }
                    Text(
                        text = when {
                            isGameOver -> "PALMARÈS FINAL DE L'ÉQUIPE !"
                            isResult -> "RÉSULTAT DE LA MANCHE !"
                            else -> "«\u00A0${st.theme}\u00A0»"
                        },
                        fontFamily = DcDisplay,
                        fontSize = themeFontSize,
                        fontWeight = FontWeight.Black,
                        letterSpacing = if (isResult || isGameOver) 1.2.sp else 0.4.sp,
                        textAlign = TextAlign.Center,
                        lineHeight = if (isResult || isGameOver) 24.sp else 21.sp,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        style = TextStyle(
                            brush = if (isResult || isGameOver) {
                                Brush.verticalGradient(listOf(Color(0xFFFFFBEB), DcGold, Color(0xFFF59E0B)))
                            } else {
                                Brush.verticalGradient(listOf(Color(0xFFFEF08A), DcGold))
                            },
                            shadow = Shadow(color = Color(0xCC000000), offset = Offset(0f, 3f), blurRadius = 10f)
                        )
                    )
                }

                // Overlapping neon purple header pill for active theme
                if (!isResult && !isGameOver) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(Brush.horizontalGradient(listOf(Color(0xFF4C1D95), Color(0xFF701A75))))
                            .border(1.5.dp, Color(0xFFE879F9), RoundedCornerShape(10.dp))
                            .padding(horizontal = 16.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = "THÈME DU TOUR :",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 1.4.sp,
                            color = Color.White
                        )
                    }
                }
            }
        }

        // Right: Cap'Ten + Lives (or Team Total on GAME_OVER)
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xD8111636))
                .border(1.4.dp, Color(0x6638BDF8), RoundedCornerShape(16.dp))
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (st.phase == DixCordPhase.GAME_OVER) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "ÉQUIPE",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF94A3B8),
                        letterSpacing = 0.8.sp
                    )
                    Text(
                        text = "${st.players.size} JOUEURS",
                        fontFamily = DcDisplay,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Black,
                        color = Color.White
                    )
                }
                Box(
                    modifier = Modifier
                        .width(1.5.dp)
                        .height(28.dp)
                        .background(Color(0x44CBD5E1))
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "SCORE FINAL :",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF94A3B8),
                        letterSpacing = 0.8.sp
                    )
                    Text(
                        text = "${st.teamScore} PTS",
                        fontFamily = DcDisplay,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Black,
                        color = DcGold
                    )
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CaptainCapBadge(modifier = Modifier.size(30.dp))
                    Column {
                        Text(
                            text = "CAP'TEN :",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF94A3B8),
                            letterSpacing = 0.8.sp
                        )
                        Text(
                            text = st.capTenName.uppercase().ifBlank { "—" },
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            maxLines = 1
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .width(1.5.dp)
                        .height(28.dp)
                        .background(Color(0x44CBD5E1))
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = if (st.phase == DixCordPhase.ROUND_RESULT) "VIES RESTANTES :" else "VIES :",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF94A3B8),
                        letterSpacing = 0.8.sp
                    )
                    Spacer(Modifier.height(3.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        for (i in 0 until st.maxLives.coerceIn(1, 6)) {
                            HeartLifeIcon(
                                alive = i < st.lives,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        if (st.phase == DixCordPhase.ROUND_RESULT) {
                            Spacer(Modifier.width(3.dp))
                            Text(
                                text = "(${st.lives}/${st.maxLives})",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFCBD5E1)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DixCordActiveRoundCenter(
    st: DixCordStatePayload,
    levitateClock: Float,
    scaleShimmer: Float,
    arrowPulse: Float,
    modifier: Modifier = Modifier
) {
    val cardCenterX = remember { mutableStateMapOf<String, Float>() }
    var stageRootX by remember { mutableFloatStateOf(0f) }
    var scaleLeftX by remember { mutableFloatStateOf(0f) }
    var scaleWidthPx by remember { mutableFloatStateOf(0f) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .onGloballyPositioned { coords -> stageRootX = coords.positionInRoot().x },
        verticalArrangement = Arrangement.SpaceEvenly,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Writing Timer / Submission Pill
        if (st.phase == DixCordPhase.WRITING) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xDD151A42))
                    .border(
                        1.5.dp,
                        if (st.timerRemainingSec in 1..10) DcRed else DcCyan,
                        RoundedCornerShape(50)
                    )
                    .padding(horizontal = 18.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "SAISIE SECRÈTE EN COURS : ${st.submittedCount} / ${st.expectedCount} RÉPONSES",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    letterSpacing = 0.8.sp
                )
                if (st.timerMaxSec > 0) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (st.timerRemainingSec <= 10) DcRed else DcGold)
                            .padding(horizontal = 10.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "${st.timerRemainingSec}s",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Black,
                            color = if (st.timerRemainingSec <= 10) Color.White else Color(0xFF0B0E24)
                        )
                    }
                }
            }
        }

        // Cards + Flush Anchored Bezier Connectors + 1..10 Scale Bar (zero vertical air gap)
        val revealedCards = remember(st.cards) {
            st.cards.filter { it.revealed && it.secretNumber != null }
        }
        val revealedNumbers = remember(st.cards) {
            revealedCards.mapNotNull { it.secretNumber }.toSet()
        }
        val compactCards = st.cards.size >= 6
        val ultraCompactCards = st.cards.size >= 8
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = if (ultraCompactCards) 4.dp else 8.dp),
                horizontalArrangement = Arrangement.spacedBy(if (ultraCompactCards) 5.dp else if (compactCards) 8.dp else 12.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                st.cards.forEachIndexed { idx, card ->
                    val phaseOffset = idx * 0.65f
                    val floatY = sin(levitateClock + phaseOffset) * 3f

                    Column(
                        modifier = Modifier
                            .then(
                                if (compactCards) Modifier.weight(1f, fill = false).widthIn(min = if (ultraCompactCards) 76.dp else 120.dp, max = if (ultraCompactCards) 102.dp else 142.dp)
                                else Modifier.widthIn(min = 112.dp, max = 152.dp)
                            )
                            .graphicsLayer { translationY = floatY }
                            .onGloballyPositioned { coords ->
                                cardCenterX[card.playerId] = (coords.positionInRoot().x - stageRootX) + coords.size.width / 2f
                            },
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        DixCordPlayerCard(
                            card = card,
                            phase = st.phase,
                            showDownArrow = false,
                            arrowAlpha = arrowPulse,
                            totalCards = st.cards.size
                        )
                        if (st.phase == DixCordPhase.REVEALING && card.revealed && card.secretNumber != null) {
                            Spacer(Modifier.height(4.dp))
                            val numColor = ScaleColors[(card.secretNumber - 1).coerceIn(0, 9)]
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(numColor.copy(alpha = 0.34f))
                                    .border(1.4.dp, numColor, RoundedCornerShape(50))
                                    .padding(horizontal = 12.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "CASE ${card.secretNumber}",
                                    fontFamily = DcDisplay,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Black,
                                    color = Color.White,
                                    letterSpacing = 0.6.sp
                                )
                            }
                        }
                    }
                }
            }

            DixCordScaleConnectorStrip(
                cards = revealedCards,
                cardCenterX = cardCenterX,
                scaleLeftX = scaleLeftX - stageRootX,
                scaleWidthPx = scaleWidthPx,
                pulse = arrowPulse,
                height = 30.dp
            )

            DixCordScaleBar(
                minLabel = st.minLabel,
                maxLabel = st.maxLabel,
                revealedNumbers = revealedNumbers,
                shimmerPos = scaleShimmer,
                onBarPositioned = { leftRootX, widthPx ->
                    scaleLeftX = leftRootX
                    scaleWidthPx = widthPx
                }
            )
        }

        // Instruction Strip below Scale
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ChevronTriple(facingRight = true, color = DcGold)
            Text(
                text = if (st.phase == DixCordPhase.WRITING) {
                    "Regardez votre numéro secret sur votre téléphone et écrivez une réponse adaptée !"
                } else {
                    "${st.capTenName} doit révéler les réponses du plus petit (1) au plus grand (10) !"
                },
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFFF1F5F9),
                letterSpacing = 0.3.sp
            )
            ChevronTriple(facingRight = false, color = DcCyan)
        }
    }
}

@Composable
private fun DixCordRoundResultCenter(
    st: DixCordStatePayload,
    levitateClock: Float,
    scaleShimmer: Float,
    modifier: Modifier = Modifier
) {
    val cardCenterX = remember { mutableStateMapOf<String, Float>() }
    var stageRootX by remember { mutableFloatStateOf(0f) }
    var scaleLeftX by remember { mutableFloatStateOf(0f) }
    var scaleWidthPx by remember { mutableFloatStateOf(0f) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .onGloballyPositioned { coords -> stageRootX = coords.positionInRoot().x },
        verticalArrangement = Arrangement.SpaceEvenly,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Ribbon ABOVE cards so Bezier links between CASE pills & 1..10 Scale are 100% unobstructed
        val ribbonBrush = when {
            st.perfectRound -> Brush.horizontalGradient(listOf(Color(0xFFD97706), Color(0xFFFACC15), Color(0xFFD97706)))
            st.lives <= 0 -> Brush.horizontalGradient(listOf(Color(0xFF991B1B), Color(0xFFEF4444), Color(0xFF991B1B)))
            else -> Brush.horizontalGradient(listOf(Color(0xFFB45309), Color(0xFFF59E0B), Color(0xFFB45309)))
        }
        val ribbonBorder = if (st.perfectRound) Color(0xFFFFFBEB) else Color(0xFFFDE68A)
        val ribbonTextCol = if (st.perfectRound || st.lives > 0) Color(0xFF1E1B4B) else Color.White
        Box(
            modifier = Modifier
                .shadow(12.dp, RoundedCornerShape(12.dp), ambientColor = DcGold, spotColor = DcGold)
                .clip(RoundedCornerShape(12.dp))
                .background(ribbonBrush)
                .border(1.8.dp, ribbonBorder, RoundedCornerShape(12.dp))
                .padding(horizontal = 24.dp, vertical = 5.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StarSparkleIcon(color = ribbonTextCol, modifier = Modifier.size(15.dp))
                Text(
                    text = st.statusBanner,
                    fontFamily = DcDisplay,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.sp,
                    color = ribbonTextCol
                )
                StarSparkleIcon(color = ribbonTextCol, modifier = Modifier.size(15.dp))
            }
        }

        // Flush Cards + Connectors + 1..10 Scale group
        val sortedCards = remember(st.cards) { st.cards.sortedBy { it.secretNumber ?: 99 } }
        val revealedNumbers = remember(st.cards) { st.cards.mapNotNull { it.secretNumber }.toSet() }
        val compactResCards = sortedCards.size >= 6
        val ultraCompactResCards = sortedCards.size >= 8
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = if (ultraCompactResCards) 4.dp else 16.dp),
                horizontalArrangement = Arrangement.spacedBy(if (ultraCompactResCards) 5.dp else if (compactResCards) 8.dp else 12.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                sortedCards.forEachIndexed { idx, card ->
                    val floatY = sin(levitateClock + idx * 0.65f) * 3f
                    Column(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .widthIn(
                                min = if (ultraCompactResCards) 76.dp else if (compactResCards) 120.dp else 128.dp,
                                max = if (ultraCompactResCards) 102.dp else if (compactResCards) 142.dp else 164.dp
                            )
                            .graphicsLayer { translationY = floatY }
                            .onGloballyPositioned { coords ->
                                cardCenterX[card.playerId] = (coords.positionInRoot().x - stageRootX) + coords.size.width / 2f
                            },
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        DixCordPlayerCard(
                            card = card,
                            phase = st.phase,
                            showDownArrow = false,
                            arrowAlpha = 1f,
                            totalCards = sortedCards.size
                        )
                        Spacer(Modifier.height(4.dp))
                        val numColor = ScaleColors[((card.secretNumber ?: 1) - 1).coerceIn(0, 9)]
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(numColor.copy(alpha = 0.34f))
                                .border(1.4.dp, numColor, RoundedCornerShape(50))
                                .padding(horizontal = 12.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "CASE ${card.secretNumber ?: "?"}",
                                fontFamily = DcDisplay,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                                color = Color.White,
                                letterSpacing = 0.6.sp
                            )
                        }
                    }
                }
            }

            DixCordScaleConnectorStrip(
                cards = sortedCards,
                cardCenterX = cardCenterX,
                scaleLeftX = scaleLeftX - stageRootX,
                scaleWidthPx = scaleWidthPx,
                pulse = 1f,
                height = 32.dp
            )

            DixCordScaleBar(
                minLabel = st.minLabel,
                maxLabel = st.maxLabel,
                revealedNumbers = revealedNumbers,
                shimmerPos = scaleShimmer,
                onBarPositioned = { leftRootX, widthPx ->
                    scaleLeftX = leftRootX
                    scaleWidthPx = widthPx
                }
            )
        }

        // Team Points Earned Pill
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(Color(0xE6111636))
                .border(2.dp, DcGold, RoundedCornerShape(50))
                .padding(horizontal = 24.dp, vertical = 6.dp)
        ) {
            Text(
                text = "+${st.roundPointsEarned} PTS POUR L'ÉQUIPE !  •  TOTAL : ${st.teamScore} PTS",
                fontFamily = DcDisplay,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 1.sp,
                color = DcGold
            )
        }
    }
}

@Composable
private fun DixCordScaleConnectorStrip(
    cards: List<DixCordCardView>,
    cardCenterX: Map<String, Float>,
    scaleLeftX: Float,
    scaleWidthPx: Float,
    pulse: Float,
    height: Dp = 30.dp
) {
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
    ) {
        if (scaleWidthPx <= 10f) return@Canvas
        cards.forEach { card ->
            val num = card.secretNumber ?: return@forEach
            val fromX = cardCenterX[card.playerId] ?: return@forEach
            val toX = scaleLeftX + scaleWidthPx * ((num - 0.5f) / 10f)
            val col = ScaleColors[(num - 1).coerceIn(0, 9)]
            val alpha = (0.78f + 0.22f * pulse).coerceIn(0f, 1f)
            val topPinY = 3.dp.toPx()
            val botPinY = size.height - 2.dp.toPx()
            val p = Path().apply {
                moveTo(fromX, topPinY)
                cubicTo(fromX, size.height * 0.58f, toX, size.height * 0.42f, toX, botPinY)
            }
            drawPath(
                path = p,
                color = col.copy(alpha = alpha * 0.42f),
                style = Stroke(width = 5.5.dp.toPx(), cap = StrokeCap.Round)
            )
            drawPath(
                path = p,
                color = col.copy(alpha = alpha),
                style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
            )
            drawCircle(color = col, radius = 3.5.dp.toPx(), center = Offset(fromX, topPinY))
            drawCircle(color = Color.White, radius = 1.6.dp.toPx(), center = Offset(fromX, topPinY))
            drawCircle(color = col, radius = 4.dp.toPx(), center = Offset(toX, botPinY))
            drawCircle(color = Color.White, radius = 2.dp.toPx(), center = Offset(toX, botPinY))
        }
    }
}

@Composable
private fun DixCordGameOverCenter(st: DixCordStatePayload, modifier: Modifier = Modifier) {
    val sortedPlayers = remember(st.players) {
        st.players.sortedWith(compareByDescending<DixCordPlayerView> { it.score }.thenBy { it.name.lowercase() })
    }
    val teamVerdict = when {
        st.teamScore >= st.totalRounds * 80 -> "LÉGENDES ABSOLUES DU 1 À 10 !"
        st.teamScore >= st.totalRounds * 50 -> "ÉQUIPE SUR LA MÊME LONGUEUR D'ONDE !"
        else -> "BEL EFFORT D'ÉQUIPE !"
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Unified Symmetrical Team Score Showcase (Trophy Crest integrated directly inside marquee card)
        Box(
            modifier = Modifier
                .padding(top = 2.dp)
                .shadow(20.dp, RoundedCornerShape(22.dp), ambientColor = DcGold, spotColor = DcGold)
                .clip(RoundedCornerShape(22.dp))
                .background(Brush.verticalGradient(listOf(Color(0xF2232868), Color(0xF20B0E2A))))
                .border(2.2.dp, Brush.horizontalGradient(listOf(DcCyan, DcGold, DcPink)), RoundedCornerShape(22.dp))
                .padding(horizontal = 20.dp, vertical = 9.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.dixcord_trophy_emblem),
                    contentDescription = "Trophée Champion",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(60.dp)
                        .shadow(14.dp, CircleShape, ambientColor = DcGold, spotColor = DcGold)
                        .clip(CircleShape)
                        .border(2.2.dp, DcGold, CircleShape)
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "$teamVerdict  •  SCORE COOPÉRATIF",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.1.sp,
                        color = DcCyan
                    )
                    Spacer(Modifier.height(1.dp))
                    Text(
                        text = "${st.teamScore} PTS D'ÉQUIPE",
                        fontFamily = DcDisplay,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 0.8.sp,
                        style = TextStyle(
                            brush = Brush.verticalGradient(listOf(Color(0xFFFFFBEB), DcGold, Color(0xFFF59E0B))),
                            shadow = Shadow(color = Color(0xAA000000), offset = Offset(0f, 2f), blurRadius = 8f)
                        )
                    )
                    Text(
                        text = "CLASSEMENT INDIVIDUEL MVP (BONUS RÉPONSES & CAP'TEN)",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                        color = Color(0xFFCBD5E1)
                    )
                }
                Column(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0x99080B20))
                        .border(1.3.dp, Color(0x8838BDF8), RoundedCornerShape(14.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "${(st.teamScore.toFloat() / st.totalRounds.coerceAtLeast(1)).roundToInt()}",
                        fontFamily = DcDisplay,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Black,
                        color = Color.White
                    )
                    Text(
                        text = "PTS / MANCHE",
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 0.7.sp,
                        color = DcCyan
                    )
                }
            }
        }

        // Compute competition ranks with tie support (EX-ÆQUO)
        val ranks = remember(sortedPlayers) {
            val out = mutableListOf<Int>()
            sortedPlayers.forEachIndexed { idx, p ->
                if (idx == 0) out.add(1)
                else if (p.score == sortedPlayers[idx - 1].score) out.add(out[idx - 1])
                else out.add(idx + 1)
            }
            out
        }
        val top3 = sortedPlayers.take(3)
        // When #1 is ex-aequo keep L->R deterministic order matching Mobile list; otherwise classic 2nd - 1st - 3rd
        val podiumOrder = when (top3.size) {
            3 -> if (ranks.size >= 2 && ranks[0] == ranks[1]) {
                listOf(0 to top3[0], 1 to top3[1], 2 to top3[2])
            } else {
                listOf(1 to top3[1], 0 to top3[0], 2 to top3[2])
            }
            2 -> listOf(0 to top3[0], 1 to top3[1])
            1 -> listOf(0 to top3[0])
            else -> emptyList()
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp)
                .drawBehind {
                    // Wide luminous elliptical studio arena floor platform grounding all podium risers
                    val discW = size.width * 0.68f
                    val discH = 38.dp.toPx()
                    val discLeft = (size.width - discW) / 2f
                    val discTop = size.height - discH * 0.62f
                    drawOval(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0x991E3A8A), Color(0x770F172A), Color.Transparent),
                            center = Offset(size.width / 2f, discTop + discH / 2f),
                            radius = discW * 0.54f
                        ),
                        topLeft = Offset(discLeft, discTop),
                        size = Size(discW, discH)
                    )
                    drawOval(
                        brush = Brush.horizontalGradient(listOf(Color.Transparent, DcCyan.copy(alpha = 0.78f), DcGold.copy(alpha = 0.92f), DcCyan.copy(alpha = 0.78f), Color.Transparent)),
                        topLeft = Offset(discLeft, discTop),
                        size = Size(discW, discH),
                        style = Stroke(width = 2.4.dp.toPx())
                    )
                },
            horizontalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.Bottom
        ) {
            podiumOrder.forEach { (slotIdx, p) ->
                val actualRank = ranks.getOrElse(slotIdx) { slotIdx + 1 }
                val isTied = ranks.count { it == actualRank } > 1
                val isGold = actualRank == 1
                val isSilver = actualRank == 2
                val accentCol = when {
                    isGold -> DcGold
                    isSilver -> Color(0xFFE2E8F0)
                    else -> Color(0xFFEA8C44)
                }
                val accentDeep = when {
                    isGold -> Color(0xFF92400E)
                    isSilver -> Color(0xFF475569)
                    else -> Color(0xFF7C2D12)
                }
                val riserHeight = when (actualRank) {
                    1 -> 44.dp
                    2 -> 28.dp
                    else -> 16.dp
                }
                val plaqueHeight = when (actualRank) {
                    1 -> 114.dp
                    2 -> 102.dp
                    else -> 92.dp
                }
                val colWidth = if (isGold) 198.dp else 178.dp
                val playerCol = parseCardHex(p.colorHex, accentCol)

                Column(
                    modifier = Modifier.width(colWidth),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Studio Winner Portrait anchored snugly atop Art-Deco plaque top frame
                    Box(
                        modifier = Modifier
                            .offset(y = 10.dp)
                            .zIndex(3f)
                            .drawBehind {
                                drawCircle(
                                    brush = Brush.radialGradient(
                                        listOf(accentCol.copy(alpha = 0.48f), Color.Transparent),
                                        center = center,
                                        radius = size.minDimension * 0.92f
                                    ),
                                    radius = size.minDimension * 0.92f,
                                    center = center
                                )
                            }
                            .shadow(18.dp, CircleShape, ambientColor = accentCol, spotColor = accentCol)
                    ) {
                        PlayerToken(
                            player = Player(
                                id = p.id,
                                name = p.name,
                                color = p.color,
                                avatar = p.avatar,
                                selfieBase64 = p.selfieBase64
                            ),
                            size = if (isGold) 64.dp else 54.dp,
                            borderWidth = 3.dp,
                            overrideBorderColor = accentCol
                        )
                    }

                    // Art-Deco Studio Championship Plaque (zero flat brown slabs, cohesive with TV cards)
                    Box(
                        modifier = Modifier
                            .width(colWidth - 10.dp)
                            .height(plaqueHeight)
                            .shadow(
                                elevation = if (isGold) 26.dp else 16.dp,
                                shape = RoundedCornerShape(16.dp),
                                ambientColor = accentCol,
                                spotColor = accentCol
                            )
                            .clip(RoundedCornerShape(16.dp))
                            .border(
                                width = if (isGold) 2.2.dp else 1.7.dp,
                                brush = Brush.verticalGradient(listOf(Color(0xFFFFFBEB), accentCol, accentDeep)),
                                shape = RoundedCornerShape(16.dp)
                            )
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.dixcord_card_front_frame),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        // Rich deep velvet-navy plaque core framing rank, player name & score tightly
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 14.dp, vertical = 9.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color(0xF0171D4E), Color(0xF50B0F2E))
                                    )
                                )
                                .border(1.2.dp, accentCol.copy(alpha = 0.72f), RoundedCornerShape(11.dp))
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(Brush.horizontalGradient(listOf(accentDeep.copy(alpha = 0.85f), Color(0xEE10153A), accentDeep.copy(alpha = 0.85f))))
                                        .border(1.2.dp, accentCol, RoundedCornerShape(50))
                                        .padding(horizontal = 11.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = if (isTied) "#$actualRank EX-ÆQUO" else "#$actualRank",
                                        fontFamily = DcDisplay,
                                        fontSize = if (isTied) 10.sp else if (isGold) 13.sp else 12.sp,
                                        fontWeight = FontWeight.Black,
                                        letterSpacing = 0.6.sp,
                                        color = accentCol
                                    )
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = p.name.uppercase(),
                                        fontFamily = DcDisplay,
                                        fontSize = if (isGold) 18.sp else 15.sp,
                                        fontWeight = FontWeight.Black,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        style = TextStyle(shadow = Shadow(color = Color(0xAA000000), offset = Offset(0f, 1.5f), blurRadius = 5f))
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Box(
                                        modifier = Modifier
                                            .width(42.dp)
                                            .height(2.dp)
                                            .clip(RoundedCornerShape(50))
                                            .background(playerCol)
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(Brush.horizontalGradient(listOf(accentCol.copy(alpha = 0.28f), accentCol.copy(alpha = 0.14f))))
                                        .border(1.dp, accentCol.copy(alpha = 0.78f), RoundedCornerShape(50))
                                        .padding(horizontal = 12.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = "${p.score} PTS",
                                        fontFamily = DcDisplay,
                                        fontSize = if (isGold) 14.sp else 12.5.sp,
                                        fontWeight = FontWeight.Black,
                                        color = if (isSilver) Color(0xFFF8FAFC) else accentCol
                                    )
                                }
                            }
                        }
                    }

                    // True Symmetrical Stepped Perspective Studio Riser (zero flat slabs, zero crooked 90° edges)
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(riserHeight)
                    ) {
                        val w = size.width
                        val h = size.height
                        val stepSplit = h * 0.45f
                        // Upper bevel tier
                        val upperTier = Path().apply {
                            moveTo(w * 0.08f, 0f)
                            lineTo(w * 0.92f, 0f)
                            lineTo(w * 0.95f, stepSplit)
                            lineTo(w * 0.05f, stepSplit)
                            close()
                        }
                        drawPath(
                            upperTier,
                            brush = Brush.verticalGradient(listOf(accentCol.copy(alpha = 0.85f), accentDeep))
                        )
                        drawLine(
                            brush = Brush.horizontalGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.85f), Color.Transparent)),
                            start = Offset(w * 0.08f, 1.dp.toPx()),
                            end = Offset(w * 0.92f, 1.dp.toPx()),
                            strokeWidth = 1.6.dp.toPx()
                        )
                        // Lower stepped studio tier
                        val lowerTier = Path().apply {
                            moveTo(w * 0.03f, stepSplit)
                            lineTo(w * 0.97f, stepSplit)
                            lineTo(w, h)
                            lineTo(0f, h)
                            close()
                        }
                        drawPath(
                            lowerTier,
                            brush = Brush.verticalGradient(listOf(Color(0xFF1A2156), Color(0xFF070A20)))
                        )
                        drawLine(
                            brush = Brush.horizontalGradient(listOf(Color.Transparent, accentCol, Color.Transparent)),
                            start = Offset(w * 0.03f, stepSplit),
                            end = Offset(w * 0.97f, stepSplit),
                            strokeWidth = 1.8.dp.toPx()
                        )
                    }
                }
            }
        }

        val rest = sortedPlayers.drop(3)
        if (rest.isNotEmpty()) {
            Row(
                modifier = Modifier.padding(bottom = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                rest.take(5).forEachIndexed { idx, p ->
                    val actualRank = ranks.getOrElse(idx + 3) { idx + 4 }
                    val isTied = ranks.count { it == actualRank } > 1
                    val pCol = parseCardHex(p.colorHex, Color(0xFF94A3B8))
                    Row(
                        modifier = Modifier
                            .shadow(10.dp, RoundedCornerShape(50))
                            .clip(RoundedCornerShape(50))
                            .background(Brush.horizontalGradient(listOf(Color(0xEE171D4E), Color(0xEE0B0E2A))))
                            .border(1.4.dp, pCol.copy(alpha = 0.72f), RoundedCornerShape(50))
                            .padding(start = 7.dp, end = 14.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PlayerToken(
                            player = Player(
                                id = p.id,
                                name = p.name,
                                color = p.color,
                                avatar = p.avatar,
                                selfieBase64 = p.selfieBase64
                            ),
                            size = 24.dp,
                            borderWidth = 1.6.dp,
                            overrideBorderColor = pCol
                        )
                        Text(
                            text = if (isTied) "#$actualRank EX-ÆQUO" else "#$actualRank",
                            fontFamily = DcDisplay,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Black,
                            color = Color(0xFFCBD5E1)
                        )
                        Text(p.name.uppercase(), fontSize = 12.5.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                        Text("${p.score} PTS", fontFamily = DcDisplay, fontSize = 12.sp, fontWeight = FontWeight.Black, color = DcGold)
                    }
                }
            }
        } else {
            Spacer(Modifier.height(4.dp))
        }
    }
}

@Composable
private fun DixCordPlayerCard(
    card: DixCordCardView,
    phase: DixCordPhase,
    showDownArrow: Boolean,
    arrowAlpha: Float,
    totalCards: Int = 3
) {
    val playerCol = parseCardHex(card.colorHex, DcCyan)
    val isHighlighted = card.isHighlighted && !card.revealed && phase == DixCordPhase.REVEALING
    val isWritingMystery = phase == DixCordPhase.WRITING && !card.hasSubmitted
    val isResult = phase == DixCordPhase.ROUND_RESULT
    val isUnrankedResult = isResult && card.revealOrder == null
    val backWidth = when {
        totalCards >= 8 -> 80.dp
        totalCards >= 6 -> 130.dp
        else -> 136.dp
    }
    val backHeight = when {
        totalCards >= 8 -> 152.dp
        totalCards >= 6 -> 166.dp
        else -> 172.dp
    }
    val frontWidth = when {
        totalCards >= 8 -> 84.dp
        totalCards >= 6 -> 138.dp
        else -> 150.dp
    }
    val frontHeight = when {
        totalCards >= 8 -> 156.dp
        totalCards >= 6 -> 172.dp
        else -> 178.dp
    }
    val innerPadH = when {
        totalCards >= 8 -> 10.dp
        totalCards >= 6 -> 14.dp
        else -> 26.dp
    }

    // Hover glow scale (uniform clean elevation)
    val targetScale = if (isHighlighted) 1.04f else 1f
    val animScale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "card_hover_scale"
    )
    val flipAngle by animateFloatAsState(
        targetValue = if (card.revealed || isResult) 360f else 0f,
        animationSpec = tween(durationMillis = 560, easing = FastOutSlowInEasing),
        label = "card_flip"
    )
    val density = LocalDensity.current.density

    val borderCol = when {
        isHighlighted -> DcGold
        isUnrankedResult -> Color(0xFF94A3B8)
        card.revealed && card.isError -> DcRed
        card.revealed -> DcGreen
        else -> playerCol.copy(alpha = 0.85f)
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.graphicsLayer {
            scaleX = animScale
            scaleY = animScale
        }
    ) {
        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier.graphicsLayer {
                rotationY = flipAngle
                cameraDistance = 14f * density
            }
        ) {
            if (isWritingMystery) {
                // Real 3D ornate sapphire & brushed-gold lattice playing card back + dark nameplate pill
                Box(
                    modifier = Modifier
                        .padding(top = 14.dp)
                        .width(backWidth)
                        .height(backHeight)
                        .shadow(18.dp, RoundedCornerShape(14.dp), ambientColor = DcGold, spotColor = DcCyan)
                        .clip(RoundedCornerShape(14.dp))
                        .border(2.dp, Brush.verticalGradient(listOf(Color(0xFFFEF08A), DcGold, Color(0xFFB45309))), RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.dixcord_card_back),
                        contentDescription = "Carte cachée",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xEE080B22))))
                            .padding(top = 14.dp, bottom = 7.dp, start = 8.dp, end = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(Color(0xE60B0F2C))
                                .border(1.2.dp, DcGold.copy(alpha = 0.85f), RoundedCornerShape(50))
                                .padding(horizontal = 12.dp, vertical = 2.5.dp)
                        ) {
                            Text(
                                text = card.playerName.uppercase(),
                                fontFamily = DcDisplay,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Black,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            } else {
                // Real 3D Art-Deco brushed-gold & midnight-sapphire playing card FRONT matching card-back
                val frameRim = when {
                    isHighlighted -> Brush.verticalGradient(listOf(Color(0xFFFEF08A), DcGold, Color(0xFFF59E0B)))
                    isUnrankedResult -> Brush.verticalGradient(listOf(Color(0xFFCBD5E1), Color(0xFF64748B), Color(0xFF334155)))
                    card.revealed && card.isError -> Brush.verticalGradient(listOf(Color(0xFFFCA5A5), DcRed, Color(0xFF991B1B)))
                    card.revealed || isResult -> Brush.verticalGradient(listOf(Color(0xFF86EFAC), DcGreen, Color(0xFF15803D)))
                    else -> Brush.verticalGradient(listOf(Color(0xFFFEF08A), DcGold, Color(0xFFB45309)))
                }
                Box(
                    modifier = Modifier
                        .padding(top = 14.dp)
                        .width(frontWidth)
                        .height(frontHeight)
                        .shadow(
                            elevation = if (isHighlighted) 26.dp else 18.dp,
                            shape = RoundedCornerShape(14.dp),
                            ambientColor = borderCol,
                            spotColor = borderCol
                        )
                        .clip(RoundedCornerShape(14.dp))
                        .border(width = if (isHighlighted) 2.8.dp else 2.dp, brush = frameRim, shape = RoundedCornerShape(14.dp))
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.dixcord_card_front_frame),
                        contentDescription = null,
                        contentScale = ContentScale.FillBounds,
                        modifier = Modifier.fillMaxSize()
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(start = innerPadH, end = innerPadH, top = 16.dp, bottom = 15.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        // Top sapphire player plaque nested inside Art-Deco frame
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(7.dp))
                                .background(Brush.verticalGradient(listOf(Color(0xEB1B2158), Color(0xEB0C1030))))
                                .border(1.dp, Color(0x88FACC15), RoundedCornerShape(7.dp))
                                .padding(horizontal = 5.dp, vertical = 3.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.5.dp)
                                        .clip(CircleShape)
                                        .background(playerCol)
                                        .border(0.8.dp, Color.White, CircleShape)
                                )
                                val headerText = if (isResult && card.secretNumber != null) {
                                    "${card.secretNumber} • ${card.playerName.uppercase()}"
                                } else {
                                    card.playerName.uppercase()
                                }
                                Text(
                                    text = headerText,
                                    fontFamily = DcDisplay,
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Black,
                                    color = Color(0xFFF8FAFC),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        // Warm Parchment Ivory central tablet with Art-Deco hairline filigree & diamond watermark
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clip(RoundedCornerShape(7.dp))
                                .background(Brush.verticalGradient(listOf(Color(0xFFFFFDF7), Color(0xFFF6EFE0), Color(0xFFECE2CC))))
                                .border(1.2.dp, Color(0x66B45309), RoundedCornerShape(7.dp))
                                .drawBehind {
                                    val pad = 4.dp.toPx()
                                    drawRoundRect(
                                        color = Color(0x28D97706),
                                        topLeft = Offset(pad, pad),
                                        size = Size(size.width - pad * 2, size.height - pad * 2),
                                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                                        style = Stroke(width = 0.8.dp.toPx())
                                    )
                                    val cx = size.width / 2f
                                    val cy = size.height / 2f
                                    val r = minOf(size.width, size.height) * 0.28f
                                    val wm = Path().apply {
                                        moveTo(cx, cy - r)
                                        lineTo(cx + r, cy)
                                        lineTo(cx, cy + r)
                                        lineTo(cx - r, cy)
                                        close()
                                    }
                                    drawPath(wm, Color(0x0CD97706))
                                }
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (phase == DixCordPhase.WRITING) "Réponse prête !" else card.answerText,
                                fontSize = if (totalCards >= 8) 9.5.sp else 10.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF141838),
                                textAlign = TextAlign.Center,
                                lineHeight = if (totalCards >= 8) 12.sp else 13.sp,
                                maxLines = 5,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        // Uniform Status Badge cleanly anchored inside bottom filigree
                        val bottomBg = when {
                            card.revealed && card.isError -> Brush.verticalGradient(listOf(Color(0xFFEF4444), Color(0xFFB91C1C)))
                            isResult && card.revealOrder == null -> Brush.verticalGradient(listOf(Color(0xFF475569), Color(0xFF1E293B)))
                            card.revealed || isResult -> Brush.verticalGradient(listOf(Color(0xFF22C55E), Color(0xFF15803D)))
                            else -> Brush.verticalGradient(listOf(Color(0xFF1B2256), Color(0xFF0A0E24)))
                        }
                        val orderPrefix = if (isResult && card.revealOrder != null) "TOUR ${card.revealOrder} · " else ""
                        val bottomLabel = when {
                            isResult && card.revealOrder == null -> "NON CLASSÉE"
                            isResult && !card.isError -> "${orderPrefix}✓"
                            isResult && card.isError -> "${orderPrefix}✗"
                            card.revealed && !card.isError -> "✓ RÉVÉLÉE : ${card.secretNumber ?: "?"}"
                            card.revealed && card.isError -> "✗ ERREUR : ${card.secretNumber ?: "?"}"
                            phase == DixCordPhase.WRITING -> "ENVOYÉE ✓"
                            isHighlighted -> "★ CIBLÉE : ?"
                            else -> "À RÉVÉLER : ?"
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(7.dp))
                                .background(bottomBg)
                                .border(1.dp, Color(0x55FFFFFF), RoundedCornerShape(7.dp))
                                .padding(vertical = 3.5.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = bottomLabel,
                                fontFamily = DcDisplay,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 0.4.sp,
                                color = if (isHighlighted && !card.revealed && !isResult) DcGold else Color.White,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // Centered Player Avatar (clean, no overlapping numbers)
            Box(
                modifier = Modifier.size(30.dp),
                contentAlignment = Alignment.Center
            ) {
                PlayerToken(
                    player = Player(
                        id = card.playerId,
                        name = card.playerName,
                        color = PlayerColor.BLUE,
                        avatar = card.avatar,
                        selfieBase64 = card.selfieBase64
                    ),
                    size = 30.dp,
                    borderWidth = 2.dp,
                    overrideBorderColor = playerCol
                )
            }
        }

        // Pulsing Down Double-Arrow below card
        if (showDownArrow) {
            Spacer(Modifier.height(5.dp))
            DoubleDownChevron(
                color = when {
                    card.revealed && card.isError -> DcRed
                    card.revealed -> DcGreen
                    isHighlighted -> DcGold
                    else -> playerCol
                },
                modifier = Modifier
                    .size(20.dp)
                    .alpha(arrowAlpha)
            )
        }
    }
}

@Composable
private fun DixCordScaleBar(
    minLabel: String,
    maxLabel: String,
    revealedNumbers: Set<Int>,
    shimmerPos: Float,
    onBarPositioned: (Float, Float) -> Unit = { _, _ -> }
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .onGloballyPositioned { coords ->
                    onBarPositioned(coords.positionInRoot().x, coords.size.width.toFloat())
                }
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xCC090D24))
                .border(1.5.dp, Color(0x66FACC15), RoundedCornerShape(10.dp))
                .drawBehind {
                    // Sweeping Shimmer Wave across 1..10
                    val cx = size.width * shimmerPos
                    drawRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(Color.Transparent, Color.White.copy(alpha = 0.24f), Color.Transparent),
                            startX = cx - size.width * 0.14f,
                            endX = cx + size.width * 0.14f
                        )
                    )
                },
            verticalAlignment = Alignment.CenterVertically
        ) {
            for (n in 1..10) {
                val baseCol = ScaleColors[n - 1]
                val isLit = n in revealedNumbers
                val bounceScale by animateFloatAsState(
                    targetValue = if (isLit) 1.08f else 1.0f,
                    animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                    label = "scale_cell_$n"
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .graphicsLayer {
                            scaleX = bounceScale
                            scaleY = bounceScale
                        }
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    baseCol.copy(alpha = if (isLit) 1.0f else 0.88f),
                                    baseCol.copy(alpha = if (isLit) 0.86f else 0.72f)
                                )
                            )
                        )
                        .drawBehind {
                            drawRect(
                                brush = Brush.verticalGradient(
                                    listOf(Color.White.copy(alpha = if (isLit) 0.34f else 0.20f), Color.Transparent)
                                ),
                                size = Size(size.width, size.height * 0.45f)
                            )
                        }
                        .border(
                            width = if (isLit) 2.2.dp else 0.8.dp,
                            color = if (isLit) Color.White else Color.White.copy(alpha = 0.32f)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    val isDarkNum = (n == 10) || (n >= 8 && isLit)
                    Text(
                        text = "$n",
                        fontFamily = DcDisplay,
                        fontSize = if (isLit) 22.sp else 17.sp,
                        fontWeight = FontWeight.Black,
                        color = if (isDarkNum) Color(0xFF0F172A) else Color.White,
                        style = if (isDarkNum) {
                            TextStyle(shadow = Shadow(color = Color(0x66FFFFFF), offset = Offset(0f, 1f), blurRadius = 2f))
                        } else {
                            TextStyle(shadow = Shadow(color = Color(0xCC000000), offset = Offset(0f, 1.5f), blurRadius = 6f))
                        }
                    )
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = minLabel.uppercase(),
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color(0xFFFCA5A5),
                letterSpacing = 0.6.sp
            )
            Text(
                text = maxLabel.uppercase(),
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color(0xFFFDE047),
                letterSpacing = 0.6.sp
            )
        }
    }
}

@Composable
private fun DixCordBottomBar(st: DixCordStatePayload) {
    val sorted = remember(st.players) { st.players.sortedByDescending { it.score } }
    val splitIdx = (sorted.size + 1) / 2
    val leftPlayers = sorted.take(splitIdx)
    val rightPlayers = sorted.drop(splitIdx)
    val compactFooter = sorted.size > 6

    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Row(
            modifier = Modifier
                .then(if (st.phase == DixCordPhase.GAME_OVER) Modifier.wrapContentWidth() else Modifier.fillMaxWidth())
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xE00C102B))
                .border(1.2.dp, Color(0x5538BDF8), RoundedCornerShape(16.dp))
                .padding(horizontal = if (compactFooter) 14.dp else 24.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (st.phase != DixCordPhase.GAME_OVER) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(if (compactFooter) 7.dp else 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    leftPlayers.forEach { p -> FooterPlayerBadge(p, compact = compactFooter) }
                }
            }

            Column(
                modifier = Modifier
                    .then(if (st.phase != DixCordPhase.GAME_OVER) Modifier.weight(1f) else Modifier)
                    .padding(horizontal = if (compactFooter) 8.dp else 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val footerTitle = if (st.phase == DixCordPhase.ROUND_RESULT) {
                    if (st.roundNumber >= st.totalRounds) "FIN DE PARTIE IMMINENTE !" else "MANCHE ${st.roundNumber} TERMINÉE"
                } else {
                    st.statusBanner
                }
                Text(
                    text = footerTitle,
                    fontSize = if (compactFooter) 14.sp else 15.5.sp,
                    fontWeight = FontWeight.Black,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (st.subStatusBanner.isNotBlank()) {
                    Text(
                        text = st.subStatusBanner,
                        fontSize = if (compactFooter) 10.5.sp else 11.5.sp,
                        lineHeight = 13.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color(0xFFCBD5E1),
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (st.phase != DixCordPhase.GAME_OVER) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(if (compactFooter) 7.dp else 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    rightPlayers.forEach { p -> FooterPlayerBadge(p, compact = compactFooter) }
                }
            }
        }
    }
}

@Composable
private fun FooterPlayerBadge(p: DixCordPlayerView, compact: Boolean = false) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp)
    ) {
        PlayerToken(
            player = Player(
                id = p.id,
                name = p.name,
                color = p.color,
                avatar = p.avatar,
                selfieBase64 = p.selfieBase64
            ),
            size = if (compact) 23.dp else 28.dp,
            borderWidth = 1.6.dp
        )
        Column {
            Text(
                text = p.name.uppercase(),
                fontSize = if (compact) 9.5.sp else 11.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White,
                maxLines = 1
            )
            Text(
                text = if (p.score <= 1) "${p.score} pt" else "${p.score} pts",
                fontSize = if (compact) 9.5.sp else 11.sp,
                fontWeight = FontWeight.Bold,
                color = DcGold
            )
        }
    }
}

@Composable
private fun CaptainCapBadge(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        // Rounded white officer cap crown
        val crown = Path().apply {
            moveTo(w * 0.12f, h * 0.36f)
            quadraticTo(w * 0.50f, h * 0.06f, w * 0.88f, h * 0.36f)
            lineTo(w * 0.78f, h * 0.62f)
            lineTo(w * 0.22f, h * 0.62f)
            close()
        }
        drawPath(crown, brush = Brush.verticalGradient(listOf(Color.White, Color(0xFFCBD5E1))))
        drawPath(crown, color = Color(0xFF334155), style = Stroke(width = 1.2.dp.toPx()))
        // Navy officer band + gold chin cord
        drawRoundRect(
            color = Color(0xFF0F172A),
            topLeft = Offset(w * 0.20f, h * 0.56f),
            size = Size(w * 0.60f, h * 0.16f),
            cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
        )
        drawLine(
            color = DcGold,
            start = Offset(w * 0.22f, h * 0.66f),
            end = Offset(w * 0.78f, h * 0.66f),
            strokeWidth = 1.6.dp.toPx()
        )
        // Curved glossy visor
        val visor = Path().apply {
            moveTo(w * 0.18f, h * 0.72f)
            quadraticTo(w * 0.50f, h * 0.94f, w * 0.82f, h * 0.72f)
            quadraticTo(w * 0.50f, h * 0.78f, w * 0.18f, h * 0.72f)
            close()
        }
        drawPath(visor, brush = Brush.verticalGradient(listOf(Color(0xFF334155), Color(0xFF020617))))
        // Gold star emblem on cap front
        val star = Path().apply {
            moveTo(w * 0.50f, h * 0.24f)
            lineTo(w * 0.55f, h * 0.36f)
            lineTo(w * 0.66f, h * 0.38f)
            lineTo(w * 0.57f, h * 0.45f)
            lineTo(w * 0.60f, h * 0.54f)
            lineTo(w * 0.50f, h * 0.48f)
            lineTo(w * 0.40f, h * 0.54f)
            lineTo(w * 0.43f, h * 0.45f)
            lineTo(w * 0.34f, h * 0.38f)
            lineTo(w * 0.45f, h * 0.36f)
            close()
        }
        drawPath(star, color = DcGold)
    }
}

@Composable
private fun PodiumTrophyIcon(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        // Left & right handles
        drawArc(
            color = DcGold,
            startAngle = 95f,
            sweepAngle = 175f,
            useCenter = false,
            topLeft = Offset(w * 0.08f, h * 0.18f),
            size = Size(w * 0.26f, h * 0.36f),
            style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
        )
        drawArc(
            color = DcGold,
            startAngle = 270f,
            sweepAngle = 175f,
            useCenter = false,
            topLeft = Offset(w * 0.66f, h * 0.18f),
            size = Size(w * 0.26f, h * 0.36f),
            style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
        )
        // Golden cup body
        val cup = Path().apply {
            moveTo(w * 0.22f, h * 0.12f)
            lineTo(w * 0.78f, h * 0.12f)
            cubicTo(w * 0.76f, h * 0.56f, w * 0.60f, h * 0.64f, w * 0.50f, h * 0.66f)
            cubicTo(w * 0.40f, h * 0.64f, w * 0.24f, h * 0.56f, w * 0.22f, h * 0.12f)
            close()
        }
        drawPath(cup, brush = Brush.verticalGradient(listOf(Color(0xFFFEF9C3), DcGold, DcGoldDeep)))
        // Stem & pedestal base
        drawLine(DcGold, Offset(w * 0.50f, h * 0.65f), Offset(w * 0.50f, h * 0.84f), strokeWidth = 3.2.dp.toPx())
        drawRoundRect(
            brush = Brush.horizontalGradient(listOf(DcGoldDeep, DcGold, DcGoldDeep)),
            topLeft = Offset(w * 0.24f, h * 0.82f),
            size = Size(w * 0.52f, h * 0.12f),
            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
        )
    }
}

@Composable
private fun PodiumMedalIcon(accent: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val ribbon = Path().apply {
            moveTo(w * 0.26f, h * 0.08f)
            lineTo(w * 0.44f, h * 0.08f)
            lineTo(w * 0.50f, h * 0.42f)
            lineTo(w * 0.56f, h * 0.08f)
            lineTo(w * 0.74f, h * 0.08f)
            lineTo(w * 0.56f, h * 0.52f)
            lineTo(w * 0.44f, h * 0.52f)
            close()
        }
        drawPath(ribbon, color = DcCyan.copy(alpha = 0.85f))
        drawCircle(
            brush = Brush.radialGradient(listOf(Color.White, accent, accent.copy(alpha = 0.65f))),
            radius = w * 0.28f,
            center = Offset(w * 0.50f, h * 0.66f)
        )
    }
}

@Composable
private fun HeartLifeIcon(alive: Boolean, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val heart = Path().apply {
            moveTo(w * 0.50f, h * 0.86f)
            cubicTo(w * 0.10f, h * 0.60f, w * 0.04f, h * 0.24f, w * 0.28f, h * 0.16f)
            cubicTo(w * 0.40f, h * 0.12f, w * 0.48f, h * 0.22f, w * 0.50f, h * 0.30f)
            cubicTo(w * 0.52f, h * 0.22f, w * 0.60f, h * 0.12f, w * 0.72f, h * 0.16f)
            cubicTo(w * 0.96f, h * 0.24f, w * 0.90f, h * 0.60f, w * 0.50f, h * 0.86f)
            close()
        }
        if (alive) {
            drawPath(heart, color = Color(0xFFEF4444))
            drawPath(heart, color = Color(0xFFFCA5A5), style = Stroke(width = 1.2.dp.toPx()))
        } else {
            drawPath(heart, color = Color(0x441E1B4B))
            drawPath(heart, color = Color(0xAA64748B), style = Stroke(width = 1.4.dp.toPx()))
            // Crack line down the middle
            val crack = Path().apply {
                moveTo(w * 0.50f, h * 0.28f)
                lineTo(w * 0.43f, h * 0.48f)
                lineTo(w * 0.57f, h * 0.62f)
                lineTo(w * 0.49f, h * 0.82f)
            }
            drawPath(crack, color = Color(0xFF94A3B8), style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round))
        }
    }
}

@Composable
private fun DoubleDownChevron(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        val c1 = Path().apply {
            moveTo(w * 0.22f, h * 0.18f)
            lineTo(w * 0.50f, h * 0.46f)
            lineTo(w * 0.78f, h * 0.18f)
        }
        val c2 = Path().apply {
            moveTo(w * 0.22f, h * 0.52f)
            lineTo(w * 0.50f, h * 0.80f)
            lineTo(w * 0.78f, h * 0.52f)
        }
        drawPath(c1, color = color.copy(alpha = 0.75f), style = stroke)
        drawPath(c2, color = color, style = stroke)
    }
}

@Composable
private fun ChevronTriple(facingRight: Boolean, color: Color) {
    Canvas(modifier = Modifier.size(width = 24.dp, height = 14.dp)) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        for (i in 0..2) {
            val x = if (facingRight) w * (0.15f + i * 0.28f) else w * (0.85f - i * 0.28f)
            val tip = if (facingRight) x + w * 0.16f else x - w * 0.16f
            val p = Path().apply {
                moveTo(x, h * 0.16f)
                lineTo(tip, h * 0.50f)
                lineTo(x, h * 0.84f)
            }
            drawPath(p, color = color.copy(alpha = 0.45f + i * 0.25f), style = stroke)
        }
    }
}

@Composable
private fun StarSparkleIcon(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val p = Path().apply {
            moveTo(w * 0.5f, 0f)
            lineTo(w * 0.64f, h * 0.36f)
            lineTo(w, h * 0.5f)
            lineTo(w * 0.64f, h * 0.64f)
            lineTo(w * 0.5f, h)
            lineTo(w * 0.36f, h * 0.64f)
            lineTo(0f, h * 0.5f)
            lineTo(w * 0.36f, h * 0.36f)
            close()
        }
        drawPath(p, color = color)
    }
}

private data class DcConfettiPiece(
    val xFrac: Float,
    val startY: Float,
    val speed: Float,
    val swayAmp: Float,
    val phase: Float,
    val rotSpeed: Float,
    val wDp: Float,
    val hDp: Float,
    val color: Color
)

@Composable
private fun DixCordFestiveSideFxOverlay(
    showBursts: Boolean,
    modifier: Modifier = Modifier
) {
    val pieces = remember(showBursts) {
        val palette = listOf(DcGold, DcCyan, DcPink, DcGreen, Color(0xFFA855F7), Color.White)
        val count = if (showBursts) 84 else 56
        List(count) { idx ->
            val rnd = Random(idx * 97 + 13)
            val xFrac = if (showBursts) {
                if (idx % 2 == 0) (0.02f + rnd.nextFloat() * 0.14f) else (0.84f + rnd.nextFloat() * 0.14f)
            } else {
                if (idx % 2 == 0) (0.02f + rnd.nextFloat() * 0.09f) else (0.89f + rnd.nextFloat() * 0.09f)
            }
            val startY = if (showBursts) {
                0.15f + rnd.nextFloat() * 0.68f
            } else {
                0.15f + rnd.nextFloat() * 0.45f
            }
            DcConfettiPiece(
                xFrac = xFrac,
                startY = startY,
                speed = 0.14f + rnd.nextFloat() * 0.18f,
                swayAmp = 10f + rnd.nextFloat() * 14f,
                phase = rnd.nextFloat() * 6.28f,
                rotSpeed = 90f + rnd.nextFloat() * 180f,
                wDp = 5.5f + rnd.nextFloat() * 5.5f,
                hDp = 3f + rnd.nextFloat() * 3.5f,
                color = palette[idx % palette.size]
            )
        }
    }
    val clock by rememberInfiniteTransition(label = "dc_confetti").animateFloat(
        initialValue = 0f,
        targetValue = 10f,
        animationSpec = infiniteRepeatable(
            animation = tween(10_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "dc_confetti_t"
    )
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (showBursts) {
            val wingGlows = listOf(
                Triple(Offset(w * 0.12f, h * 0.30f), DcGold, 0f),
                Triple(Offset(w * 0.88f, h * 0.28f), DcCyan, 1.8f),
                Triple(Offset(w * 0.15f, h * 0.66f), DcPink, 3.1f),
                Triple(Offset(w * 0.85f, h * 0.64f), DcGold, 4.4f)
            )
            wingGlows.forEach { (center, col, phase) ->
                val cycle = ((clock * 0.55f + phase) % 2.0f) / 2.0f
                val maxR = w * 0.12f
                val r = maxR * (0.45f + cycle * 0.55f)
                val alpha = (1f - cycle).coerceIn(0f, 1f) * 0.52f
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(Color.White.copy(alpha = alpha * 0.45f), col.copy(alpha = alpha * 0.34f), Color.Transparent),
                        center = center,
                        radius = r
                    ),
                    radius = r,
                    center = center
                )
            }
        }
        pieces.forEachIndexed { idx, c ->
            val ySpan = if (showBursts) 0.70f else 0.48f
            val yStart = 0.15f
            val yFrac = yStart + ((c.startY + clock * c.speed) % ySpan)
            val x = c.xFrac * w + sin(clock * 2.5f + c.phase) * c.swayAmp
            val y = yFrac * h
            val pw = c.wDp.dp.toPx()
            val ph = c.hDp.dp.toPx()
            val tumbleScale = (0.35f + 0.65f * kotlin.math.abs(cos(clock * 3.2f + c.phase)))
            rotate(degrees = clock * c.rotSpeed + c.phase * 57f, pivot = Offset(x, y)) {
                when (idx % 3) {
                    0 -> {
                        val dia = Path().apply {
                            moveTo(x, y - ph * 1.1f)
                            lineTo(x + pw * 0.7f, y)
                            lineTo(x, y + ph * 1.1f)
                            lineTo(x - pw * 0.7f, y)
                            close()
                        }
                        drawPath(dia, color = c.color.copy(alpha = 0.92f))
                    }
                    1 -> {
                        // Four-point metallic light sparkle
                        val star = Path().apply {
                            moveTo(x, y - pw * 0.7f)
                            lineTo(x + pw * 0.22f, y - ph * 0.28f)
                            lineTo(x + pw * 0.7f, y)
                            lineTo(x + pw * 0.22f, y + ph * 0.28f)
                            lineTo(x, y + pw * 0.7f)
                            lineTo(x - pw * 0.22f, y + ph * 0.28f)
                            lineTo(x - pw * 0.7f, y)
                            lineTo(x - pw * 0.22f, y - ph * 0.28f)
                            close()
                        }
                        drawPath(star, color = c.color.copy(alpha = 0.88f))
                    }
                    else -> {
                        // Curved metallic foil streamer
                        val ribbon = Path().apply {
                            moveTo(x - pw * 0.8f, y - ph * 0.35f)
                            quadraticTo(x, y - ph * 1.1f * tumbleScale, x + pw * 0.8f, y + ph * 0.35f)
                        }
                        drawPath(
                            ribbon,
                            color = c.color.copy(alpha = 0.86f),
                            style = Stroke(width = (ph * 0.75f).coerceAtLeast(2f), cap = StrokeCap.Round)
                        )
                    }
                }
            }
        }
    }
}
