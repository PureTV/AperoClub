package com.partytv.app.ui

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.partytv.app.R
import com.partytv.app.core.Player
import com.partytv.app.games.picasso.PicassoChainView
import com.partytv.app.games.picasso.PicassoPhase
import com.partytv.app.games.picasso.PicassoPlayerView
import com.partytv.app.games.picasso.PicassoStatePayload
import com.partytv.app.games.picasso.PicassoStepType
import com.partytv.app.games.picasso.PicassoStepView
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val PicObsidian = Color(0xFF080B1A)
private val PicCyan = Color(0xFF38BDF8)
private val PicPink = Color(0xFFEC4899)
private val PicYellow = Color(0xFFFACC15)
private val PicGreen = Color(0xFF22C55E)
private val PicOrange = Color(0xFFF59E0B)
private val PicRed = Color(0xFFEF4444)
private val PicDisplay = FontFamily(Font(R.font.picasso_display, FontWeight.Bold))

private fun parseColorHex(hex: String, fallback: Color = PicCyan): Color =
    runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(fallback)

@Composable
private fun rememberDecodedDrawing(dataUrl: String?): ImageBitmap? {
    return remember(dataUrl) {
        if (dataUrl.isNullOrBlank()) return@remember null
        runCatching {
            val b64 = dataUrl.substringAfter("base64,", dataUrl)
            val bytes = Base64.decode(b64, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        }.getOrNull()
    }
}

@Composable
fun PicassoTvScreen(state: PicassoStatePayload?) {
    val st = state ?: PicassoStatePayload()
    val isUrgent = (st.phase == PicassoPhase.WRITING_INITIAL || st.phase == PicassoPhase.PLAYING_TURN) &&
        st.timerRemainingSec in 1..10

    val infiniteTransition = rememberInfiniteTransition(label = "picasso_fx")
    val urgentPulse by infiniteTransition.animateFloat(
        initialValue = 0.18f,
        targetValue = 0.55f,
        animationSpec = infiniteRepeatable(
            animation = tween(420, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "urgent_aura"
    )
    val doodlePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "doodle_anim"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PicObsidian)
    ) {
        Image(
            painter = painterResource(
                id = if (st.phase == PicassoPhase.GAME_OVER) R.drawable.picasso_podium_bg else R.drawable.picasso_tv_bg
            ),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = if (st.phase == PicassoPhase.GAME_OVER) {
                            listOf(Color(0x22080B1A), Color(0x66060916))
                        } else {
                            listOf(Color(0x52080B1A), Color(0x88060916))
                        },
                        radius = 1200f
                    )
                )
        )

        // Soft crimson neon edge aura on final 10s (does not clash harshly with corner artwork)
        if (isUrgent) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            0.45f to Color.Transparent,
                            0.85f to Color(0xFFFF1E42).copy(alpha = urgentPulse * 0.42f),
                            1.0f to Color(0xFFFF1E42).copy(alpha = urgentPulse * 0.78f),
                            radius = 950f
                        )
                    )
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 40.dp, vertical = 22.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            PicassoTopBar(state = st)

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                when (st.phase) {
                    PicassoPhase.WRITING_INITIAL,
                    PicassoPhase.PLAYING_TURN -> PicassoActiveTurnStage(state = st, isUrgent = isUrgent, animPhase = doodlePhase)
                    PicassoPhase.REVEALING -> PicassoRevealStage(state = st)
                    PicassoPhase.GAME_OVER -> PicassoPodiumStage(state = st)
                }
            }

            PicassoBottomScoreAndStatus(state = st)
        }
    }
}

@Composable
private fun PicassoTopBar(state: PicassoStatePayload) {
    val phaseText = when (state.phase) {
        PicassoPhase.WRITING_INITIAL -> "${state.roundLabel} • IDÉES DE DÉPART !"
        PicassoPhase.PLAYING_TURN -> if (state.turnKind == "DRAW") {
            "${state.roundLabel} • À VOS PINCEAUX !"
        } else {
            "${state.roundLabel} • QU'EST-CE QUE C'EST ?"
        }
        PicassoPhase.REVEALING -> "${state.roundLabel} • LA RÉVÉLATION !"
        PicassoPhase.GAME_OVER -> "PALMARÈS FINAL !"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(62.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .height(60.dp)
                .widthIn(max = 160.dp)
                .background(
                    Brush.radialGradient(
                        colors = listOf(Color(0xF0080B1A), Color(0xCC080B1A), Color.Transparent),
                        radius = 165f
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(id = R.drawable.logo_picasso_cutout),
                contentDescription = "Picasso de Wish",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .height(58.dp)
                    .widthIn(max = 148.dp)
            )
        }

        // Tactile 3D comic phase banner
        Box(
            modifier = Modifier
                .shadow(14.dp, RoundedCornerShape(50), ambientColor = PicPink, spotColor = PicCyan)
                .clip(RoundedCornerShape(50))
                .background(Color(0xFF0A0F28))
                .padding(bottom = 3.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(
                        Brush.verticalGradient(listOf(Color(0xF5222D5C), Color(0xF5111838)))
                    )
                    .border(
                        width = 2.dp,
                        brush = Brush.horizontalGradient(listOf(PicCyan, PicYellow, PicPink)),
                        shape = RoundedCornerShape(50)
                    )
                    .padding(horizontal = 28.dp, vertical = 9.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = phaseText,
                    color = Color(0xFFFDF8EE),
                    fontFamily = PicDisplay,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (state.phase == PicassoPhase.REVEALING && state.currentChain != null) {
            val ownerName = state.currentChain.ownerName.uppercase()
            Row(
                modifier = Modifier
                    .shadow(14.dp, RoundedCornerShape(50), ambientColor = PicCyan)
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xFF0A1024))
                    .border(
                        2.dp,
                        Brush.horizontalGradient(listOf(PicCyan, Color(0xFF818CF8))),
                        RoundedCornerShape(50)
                    )
                    .padding(horizontal = 20.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "CHAÎNE DE : $ownerName",
                    color = Color(0xFFF8FAFC),
                    fontFamily = PicDisplay,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                    maxLines = 1
                )
            }
        } else if (state.phase == PicassoPhase.GAME_OVER) {
            Row(
                modifier = Modifier
                    .shadow(12.dp, RoundedCornerShape(50), ambientColor = PicYellow)
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xFF1A1407))
                    .border(2.dp, PicYellow, RoundedCornerShape(50))
                    .padding(horizontal = 18.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${state.players.size} ARTISTES",
                    color = PicYellow,
                    fontFamily = PicDisplay,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp
                )
            }
        } else {
            Row(
                modifier = Modifier
                    .shadow(10.dp, RoundedCornerShape(50))
                    .clip(RoundedCornerShape(50))
                    .background(Brush.verticalGradient(listOf(Color(0xF2152348), Color(0xF20B132B))))
                    .border(1.8.dp, PicCyan.copy(alpha = 0.78f), RoundedCornerShape(50))
                    .padding(horizontal = 16.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${state.submittedCount} / ${state.expectedCount} PRÊTS",
                    color = if (state.submittedCount >= state.expectedCount && state.expectedCount > 0) PicGreen else Color(0xFFE0F2FE),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.6.sp
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PicassoActiveTurnStage(state: PicassoStatePayload, isUrgent: Boolean, animPhase: Float) {
    val maxSec = state.timerMaxSec.coerceAtLeast(1)
    val remSec = state.timerRemainingSec.coerceIn(0, maxSec)
    val progress = remSec.toFloat() / maxSec.toFloat()

    val timerColor = when {
        remSec <= 15 -> PicRed
        progress <= 0.50f -> PicOrange
        else -> PicGreen
    }

    val animatedProgress by animateFloatAsState(
        targetValue = progress,
        animationSpec = tween(durationMillis = 450, easing = FastOutSlowInEasing),
        label = "timer_arc"
    )

    val bounceScale by animateFloatAsState(
        targetValue = if (isUrgent && remSec % 2 == 1) 1.20f else if (isUrgent) 1.10f else 1.0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "urgent_bounce"
    )

    // 2-zone lively Atelier Stage: Left (Tactile Studio Dial + Action Banner) | Right (Live Player Easel Cards)
    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(28.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Left Zone: Studio Dial & Prompt
        Column(
            modifier = Modifier.weight(0.42f),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(226.dp)
                    .shadow(26.dp, CircleShape, ambientColor = timerColor, spotColor = timerColor),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val stroke = 17.dp.toPx()
                    val pad = stroke / 2f + 12.dp.toPx()
                    val arcSize = Size(size.width - pad * 2f, size.height - pad * 2f)
                    val topLeft = Offset(pad, pad)
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val outerR = size.minDimension / 2f

                    // 3D Sculpted Metallic Stopwatch Bezel + Top Highlight Rim
                    drawCircle(
                        brush = Brush.verticalGradient(listOf(Color(0xFF64748B), Color(0xFF1E293B), Color(0xFF090D1F))),
                        radius = outerR
                    )
                    drawCircle(
                        brush = Brush.verticalGradient(listOf(Color(0x88FFFFFF), Color.Transparent)),
                        radius = outerR - 1.5.dp.toPx(),
                        style = Stroke(width = 3.dp.toPx())
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0xFF18244D), Color(0xFF090D1F)),
                            radius = outerR - 10.dp.toPx()
                        ),
                        radius = outerR - 10.dp.toPx()
                    )
                    drawCircle(
                        color = timerColor.copy(alpha = 0.65f),
                        radius = outerR - 6.dp.toPx(),
                        style = Stroke(width = 2.8.dp.toPx())
                    )
                    for (i in 0 until 12) {
                        val ang = (i * 30.0) * PI / 180.0
                        val r1 = outerR - 26.dp.toPx()
                        val r2 = outerR - 32.dp.toPx()
                        drawLine(
                            color = Color(0x66CBD5E1),
                            start = Offset(cx + (r1 * cos(ang)).toFloat(), cy + (r1 * sin(ang)).toFloat()),
                            end = Offset(cx + (r2 * cos(ang)).toFloat(), cy + (r2 * sin(ang)).toFloat()),
                            strokeWidth = 2.4.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }
                    drawArc(
                        color = Color(0x33FFFFFF),
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = stroke, cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = timerColor,
                        startAngle = -90f,
                        sweepAngle = 360f * animatedProgress,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = stroke, cap = StrokeCap.Round)
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "${remSec}s",
                        color = if (isUrgent) Color(0xFFFFE4E6) else Color.White,
                        fontFamily = PicDisplay,
                        fontSize = if (isUrgent) 72.sp else 60.sp,
                        fontWeight = FontWeight.Bold,
                        style = TextStyle(
                            shadow = Shadow(
                                color = timerColor.copy(alpha = 0.9f),
                                offset = Offset(0f, 0f),
                                blurRadius = if (isUrgent) 28f else 16f
                            )
                        ),
                        modifier = Modifier.graphicsLayer {
                            scaleX = bounceScale
                            scaleY = bounceScale
                        }
                    )
                    Text(
                        text = if (isUrgent) "VITE !" else "CHRONO",
                        color = if (isUrgent) Color(0xFFFCA5A5) else Color(0xFF94A3B8),
                        fontFamily = PicDisplay,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.6.sp
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            // Tactile comic callout banner
            Box(
                modifier = Modifier
                    .shadow(12.dp, RoundedCornerShape(16.dp))
                    .clip(RoundedCornerShape(16.dp))
                    .background(Brush.verticalGradient(listOf(Color(0xF51A244A), Color(0xF50E1530))))
                    .border(1.8.dp, if (isUrgent) PicRed else PicCyan.copy(alpha = 0.72f), RoundedCornerShape(16.dp))
                    .padding(horizontal = 18.dp, vertical = 10.dp)
            ) {
                Text(
                    text = when {
                        isUrgent -> "Dépêchez-vous ! Envoi auto à 0s !"
                        state.phase == PicassoPhase.WRITING_INITIAL -> "Inventez une phrase drôle et visuelle !"
                        state.turnKind == "DRAW" -> "Dessinez l'idée reçue sur votre téléphone !"
                        else -> "Devinez ce que représente le dessin !"
                    },
                    color = if (isUrgent) Color(0xFFFCA5A5) else Color(0xFFF8FAFC),
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
            }
        }

        // Right Zone: Live Artist Easels Grid (supports 2..12 players cleanly without clipping)
        val count = state.players.size
        val cols = when {
            count <= 4 -> 2
            count <= 9 -> 3
            else -> 4
        }
        val compactMode = count > 4
        FlowRow(
            modifier = Modifier.weight(0.58f),
            maxItemsInEachRow = cols,
            horizontalArrangement = Arrangement.spacedBy(if (count > 6) 10.dp else 12.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(if (count > 6) 10.dp else 12.dp, Alignment.CenterVertically)
        ) {
            state.players.take(12).forEachIndexed { idx, pv ->
                ArtistEaselStatusCard(
                    pv = pv,
                    playerIndex = idx,
                    turnKind = state.turnKind,
                    animPhase = animPhase + idx * 0.9f,
                    compact = compactMode,
                    playerCount = count
                )
            }
        }
    }
}

@Composable
private fun ArtistEaselStatusCard(
    pv: PicassoPlayerView,
    playerIndex: Int,
    turnKind: String,
    animPhase: Float,
    compact: Boolean,
    playerCount: Int = 4
) {
    val pColor = parseColorHex(pv.colorHex)
    val cardW = when {
        playerCount > 9 -> 108.dp
        playerCount > 4 -> 144.dp
        else -> 198.dp
    }
    val cardH = when {
        playerCount > 9 -> 102.dp
        playerCount > 6 -> 106.dp
        playerCount > 4 -> 144.dp
        else -> 158.dp
    }
    val borderColor = if (pv.hasSubmitted) PicGreen else pColor
    val statusText = when {
        pv.hasSubmitted -> "TERMINÉ ✓"
        turnKind == "DRAW" -> "EN DESSIN..."
        turnKind == "GUESS" -> "EN DEVINETTE..."
        else -> "EN ÉCRITURE..."
    }

    Box(
        modifier = Modifier
            .width(cardW)
            .height(cardH)
            .shadow(18.dp, RoundedCornerShape(18.dp), ambientColor = borderColor)
            .clip(RoundedCornerShape(18.dp))
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFFD6B98C), Color(0xFFA67B5B), Color(0xFF6B4423))
                )
            )
            .padding(5.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(14.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(
                            if (pv.hasSubmitted) Color(0xFF164A38) else Color(0xFF213066),
                            if (pv.hasSubmitted) Color(0xFF0A241B) else Color(0xFF0D142E)
                        )
                    )
                )
                .border(1.8.dp, borderColor.copy(alpha = 0.9f), RoundedCornerShape(14.dp))
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Name & Score Ribbon
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(9.dp))
                    .background(Color(0xCC060A17))
                    .border(1.dp, borderColor.copy(alpha = 0.55f), RoundedCornerShape(9.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = pv.name.uppercase(),
                    color = Color.White,
                    fontFamily = PicDisplay,
                    fontSize = if (compact) 12.5.sp else 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = ptsLabel(pv.score),
                    color = PicYellow,
                    fontFamily = PicDisplay,
                    fontSize = if (compact) 11.sp else 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            // Prominent Framed Artist Avatar
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(if (compact) 70.dp else 84.dp)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(borderColor.copy(alpha = 0.45f), Color.Transparent),
                                radius = 115f
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    PlayerToken(
                        player = Player(
                            id = pv.id,
                            name = pv.name,
                            color = pv.color,
                            avatar = pv.avatar,
                            selfieBase64 = pv.selfieBase64
                        ),
                        size = if (compact) 60.dp else 74.dp,
                        borderWidth = 3.2.dp,
                        overrideBorderColor = borderColor
                    )
                }
            }

            // Bottom Tactile Status Pill with Animated Vector Brush Stroke (replaces ambiguous dots)
            if (pv.hasSubmitted) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF14532D))
                        .padding(bottom = 2.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(Brush.horizontalGradient(listOf(Color(0xFF22C55E), Color(0xFF16A34A))))
                        .border(1.2.dp, Color(0xFF86EFAC), RoundedCornerShape(9.dp))
                        .padding(vertical = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "TERMINÉ ✓",
                        color = Color.White,
                        fontFamily = PicDisplay,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp
                    )
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xCC060A17))
                        .border(1.2.dp, borderColor.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 9.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    // Animated Paint Wave & Nib Vector Indicator
                    Canvas(modifier = Modifier.size(width = 30.dp, height = 14.dp)) {
                        val wave = Path().apply {
                            moveTo(2f, size.height * 0.72f)
                            quadraticTo(size.width * 0.28f, size.height * 0.15f, size.width * 0.52f, size.height * 0.68f)
                            quadraticTo(size.width * 0.75f, size.height * 0.95f, size.width * 0.92f, size.height * 0.35f)
                        }
                        drawPath(wave, color = borderColor, style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round))
                        val tipOffset = ((sin(animPhase + playerIndex) + 1f) * 0.5f)
                        drawCircle(PicYellow, radius = 2.6.dp.toPx(), center = Offset(size.width * (0.25f + 0.6f * tipOffset), size.height * 0.45f))
                    }
                    Text(
                        text = statusText,
                        color = Color(0xFFF8FAFC),
                        fontFamily = PicDisplay,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.4.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun PicassoRevealStage(state: PicassoStatePayload) {
    val chain: PicassoChainView = state.currentChain ?: return
    val visibleSteps = chain.steps.filter { it.revealed }
    val compactMode = chain.steps.size > 4

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        if (state.totalChains > 1) {
            Box(
                modifier = Modifier
                    .padding(bottom = 8.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xCC0E1634))
                    .border(1.2.dp, PicCyan.copy(alpha = 0.65f), RoundedCornerShape(50))
                    .padding(horizontal = 16.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "CHAÎNE ${state.revealedChainIndex + 1} / ${state.totalChains}",
                    color = Color(0xFFE0F2FE),
                    fontFamily = PicDisplay,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(if (compactMode) 6.dp else 10.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            chain.steps.forEachIndexed { idx, step ->
                if (idx > 0 && idx < visibleSteps.size) {
                    CartoonRightArrow(compact = compactMode)
                }
                if (idx < visibleSteps.size) {
                    AnimatedVisibility(
                        visible = true,
                        enter = fadeIn(tween(380)) + scaleIn(
                            initialScale = 0.86f,
                            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy)
                        ),
                        modifier = Modifier.weight(1f, fill = false)
                    ) {
                        RevealStepCard(step = step, compact = compactMode)
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .width(if (compactMode) 174.dp else 210.dp)
                            .height(if (compactMode) 218.dp else 252.dp)
                            .padding(top = 22.dp)
                            .shadow(12.dp, RoundedCornerShape(14.dp))
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(Color(0xF5192654), Color(0xF80B112B), Color(0xF5141E45))
                                )
                            )
                            .border(2.dp, Color(0x7738BDF8), RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val w = size.width
                            val h = size.height
                            // Subtle artist sketchbook diagonal crosshatch & gold corner brackets
                            val step = 16.dp.toPx()
                            var x = -h
                            while (x < w) {
                                drawLine(
                                    color = Color(0x1038BDF8),
                                    start = Offset(x, 0f),
                                    end = Offset(x + h, h),
                                    strokeWidth = 1.2.dp.toPx()
                                )
                                x += step
                            }
                            val pad = 10.dp.toPx()
                            val arm = 16.dp.toPx()
                            val st = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                            val corners = listOf(
                                Offset(pad, pad) to listOf(Offset(pad + arm, pad), Offset(pad, pad + arm)),
                                Offset(w - pad, pad) to listOf(Offset(w - pad - arm, pad), Offset(w - pad, pad + arm)),
                                Offset(pad, h - pad) to listOf(Offset(pad + arm, h - pad), Offset(pad, h - pad - arm)),
                                Offset(w - pad, h - pad) to listOf(Offset(w - pad - arm, h - pad), Offset(w - pad, h - pad - arm))
                            )
                            corners.forEach { (origin, ends) ->
                                ends.forEach { endPt ->
                                    drawLine(Color(0xAAEC4899), origin, endPt, strokeWidth = st.width)
                                }
                            }
                        }
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(Color(0xAA0F172A))
                                    .border(1.3.dp, Color(0x8838BDF8), RoundedCornerShape(50))
                                    .padding(horizontal = 12.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = "ÉTAPE ${idx + 1}",
                                    color = Color(0xFF7DD3FC),
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Black,
                                    letterSpacing = 0.8.sp
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(if (compactMode) 58.dp else 68.dp)
                                    .shadow(8.dp, CircleShape, ambientColor = PicPink, spotColor = PicCyan)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.radialGradient(listOf(Color(0x88EC4899), Color(0x991E293B)))
                                    )
                                    .border(2.2.dp, Color(0xCC38BDF8), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "?",
                                    color = Color.White,
                                    fontFamily = PicDisplay,
                                    fontSize = if (compactMode) 28.sp else 34.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = "À DÉCOUVRIR",
                                color = Color(0xFFE2E8F0),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.9.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CartoonRightArrow(compact: Boolean) {
    Canvas(modifier = Modifier.size(width = if (compact) 28.dp else 36.dp, height = 32.dp)) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(w * 0.06f, h * 0.34f)
            lineTo(w * 0.54f, h * 0.34f)
            lineTo(w * 0.54f, h * 0.12f)
            lineTo(w * 0.95f, h * 0.50f)
            lineTo(w * 0.54f, h * 0.88f)
            lineTo(w * 0.54f, h * 0.66f)
            lineTo(w * 0.06f, h * 0.66f)
            close()
        }
        drawPath(path, color = Color(0xFF0F172A), style = Stroke(width = 6.5f, join = StrokeJoin.Round))
        drawPath(
            path,
            brush = Brush.verticalGradient(listOf(Color(0xFFFDE047), Color(0xFF38BDF8)))
        )
    }
}

@Composable
private fun RevealStepCard(step: PicassoStepView, compact: Boolean) {
    val cardW = if (compact) 174.dp else 210.dp
    val cardH = if (compact) 218.dp else 252.dp

    val (badgeTop, badgeBot, badgeLip, verb) = when (step.type) {
        PicassoStepType.PROMPT -> listOf(Color(0xFF38BDF8), Color(0xFF1D4ED8), Color(0xFF1E3A8A), "DÉPART")
        PicassoStepType.DRAWING -> if (step.stepIndex <= 2) {
            listOf(Color(0xFFFB7185), Color(0xFFE11D48), Color(0xFF9F1239), "DESSINÉ")
        } else {
            listOf(Color(0xFFFACC15), Color(0xFFD97706), Color(0xFF92400E), "DESSINÉ")
        }
        PicassoStepType.GUESS -> listOf(Color(0xFF22D3EE), Color(0xFF0284C7), Color(0xFF075985), "DEVINÉ")
    }

    Box(
        modifier = Modifier
            .width(cardW)
            .height(cardH + 22.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        Box(
            modifier = Modifier
                .padding(top = 22.dp)
                .fillMaxWidth()
                .height(cardH)
                .shadow(16.dp, RoundedCornerShape(14.dp))
                .clip(RoundedCornerShape(14.dp))
        ) {
            when (step.type) {
                PicassoStepType.PROMPT -> LinedNotebookCard(text = step.text ?: "", compact = compact)
                PicassoStepType.DRAWING -> ArtCanvasCard(imageDataUrl = step.imageDataUrl)
                PicassoStepType.GUESS -> WhiteboardCard(text = step.text ?: "", compact = compact)
            }
        }

        // Tactile comic badge tab with matte ink border
        Box(
            modifier = Modifier
                .shadow(10.dp, RoundedCornerShape(12.dp))
                .clip(RoundedCornerShape(12.dp))
                .background(badgeLip as Color)
                .padding(bottom = 4.dp)
        ) {
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(11.dp))
                    .background(badgeBot as Color)
                    .border(2.dp, Color(0xFF0F172A), RoundedCornerShape(11.dp))
                    .padding(horizontal = 15.dp, vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "${step.stepIndex + 1}. ${verb as String}",
                    color = Color.White,
                    fontSize = if (compact) 12.sp else 14.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 0.5.sp,
                    maxLines = 1
                )
                Text(
                    text = "par ${step.authorName.uppercase()}",
                    color = Color(0xFFF8FAFC),
                    fontSize = if (compact) 10.sp else 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (step.voteCount > 0) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = (-6).dp, y = (-4).dp)
                    .shadow(8.dp, RoundedCornerShape(50))
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xFFEC4899))
                    .border(1.5.dp, Color.White, RoundedCornerShape(50))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Canvas(modifier = Modifier.size(12.dp)) {
                    val w = size.width
                    val h = size.height
                    val star = Path().apply {
                        moveTo(w * 0.50f, h * 0.05f)
                        lineTo(w * 0.64f, h * 0.36f)
                        lineTo(w * 0.98f, h * 0.40f)
                        lineTo(w * 0.72f, h * 0.62f)
                        lineTo(w * 0.80f, h * 0.95f)
                        lineTo(w * 0.50f, h * 0.77f)
                        lineTo(w * 0.20f, h * 0.95f)
                        lineTo(w * 0.28f, h * 0.62f)
                        lineTo(w * 0.02f, h * 0.40f)
                        lineTo(w * 0.36f, h * 0.36f)
                        close()
                    }
                    drawPath(star, color = Color(0xFFFDE047))
                }
                Text(
                    text = "${step.voteCount}",
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Black
                )
            }
        }
    }
}

@Composable
private fun LinedNotebookCard(text: String, compact: Boolean) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFFDFCF7))
            .border(2.dp, Color(0xFFE2DDD2), RoundedCornerShape(14.dp))
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            // Horizontal notebook lines spaced cleanly between text baselines (never crossing letters)
            val stepY = 26.dp.toPx()
            var y = 34.dp.toPx()
            while (y < h - 18.dp.toPx()) {
                drawLine(Color(0xFFBFDBFE), Offset(0f, y), Offset(w, y), strokeWidth = 1.4.dp.toPx())
                y += stepY
            }
            drawLine(Color(0xFFFDA4AF), Offset(w * 0.115f, 0f), Offset(w * 0.115f, h), strokeWidth = 2.dp.toPx())
            for (i in 0..7) {
                val cy = h * (0.12f + i * 0.11f)
                drawCircle(Color(0xFF334155), radius = 2.5.dp.toPx(), center = Offset(w * 0.055f, cy))
                drawArc(
                    color = Color(0xFF94A3B8),
                    startAngle = 110f,
                    sweepAngle = 140f,
                    useCenter = false,
                    topLeft = Offset(-2.dp.toPx(), cy - 5.dp.toPx()),
                    size = Size(w * 0.075f, 10.dp.toPx()),
                    style = Stroke(width = 2.2f, cap = StrokeCap.Round)
                )
            }
            val dogEar = Path().apply {
                moveTo(w - 18.dp.toPx(), h)
                lineTo(w, h - 18.dp.toPx())
                lineTo(w - 18.dp.toPx(), h - 18.dp.toPx())
                close()
            }
            drawPath(dogEar, Color(0xFFE2E8F0))
            drawPath(dogEar, Color(0xFF94A3B8), style = Stroke(width = 1.4.dp.toPx(), join = StrokeJoin.Round))
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 40.dp, end = 14.dp, top = 34.dp, bottom = 22.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = text,
                color = Color(0xFF111827),
                fontFamily = PicDisplay,
                fontSize = if (compact) 14.5.sp else 16.5.sp,
                fontWeight = FontWeight.Bold,
                lineHeight = 26.sp,
                textAlign = TextAlign.Center,
                maxLines = 5,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ArtCanvasCard(imageDataUrl: String?) {
    val img = rememberDecodedDrawing(imageDataUrl)
    // Mitered oak wooden gallery frame matching craftsmanship of Notebook & Whiteboard cards
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFFE7C896), Color(0xFFB4814C), Color(0xFF7A4B26))
                )
            )
            .padding(9.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(Color(0xFFFAF9F5))
            .border(2.dp, Color(0xFF8C5E3C), RoundedCornerShape(9.dp))
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            // Subtle warm inner gallery mat bevel + bottom wooden easel ledge line
            drawRect(
                color = Color(0x140F172A),
                style = Stroke(width = 6.dp.toPx())
            )
            // Corner brass framing brackets
            val br = 12.dp.toPx()
            listOf(
                Offset(0f, 0f) to Offset(br, br),
                Offset(w, 0f) to Offset(w - br, br),
                Offset(0f, h) to Offset(br, h - br),
                Offset(w, h) to Offset(w - br, h - br)
            ).forEach { (p1, p2) ->
                drawLine(Color(0xFF6B4423), p1, p2, strokeWidth = 2.dp.toPx())
            }
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 18.dp, bottom = 6.dp, start = 6.dp, end = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            if (img != null) {
                Image(
                    bitmap = img,
                    contentDescription = "Dessin",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(6.dp))
                )
            } else {
                Text(
                    text = "Dessin vide",
                    color = Color(0xFF94A3B8),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun WhiteboardCard(text: String, compact: Boolean) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF8FAFC))
            .border(6.dp, Brush.linearGradient(listOf(Color(0xFFCBD5E1), Color(0xFF64748B))), RoundedCornerShape(14.dp))
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val inset = 13.dp.toPx()
            listOf(
                Offset(inset, inset),
                Offset(size.width - inset, inset),
                Offset(inset, size.height - inset),
                Offset(size.width - inset, size.height - inset)
            ).forEach { pos ->
                drawCircle(Color(0xFFCBD5E1), radius = 4.dp.toPx(), center = pos)
                drawCircle(Color(0xFF64748B), radius = 1.8.dp.toPx(), center = pos)
            }
            val trayY = size.height - 13.dp.toPx()
            drawRoundRect(
                color = Color(0xFF475569),
                topLeft = Offset(size.width * 0.11f, trayY),
                size = Size(size.width * 0.36f, 6.dp.toPx()),
                cornerRadius = CornerRadius(4f, 4f)
            )
            // Capped blue whiteboard marker (positioned safely left of ★ badge)
            drawRoundRect(
                color = Color(0xFFE2E8F0),
                topLeft = Offset(size.width * 0.14f, trayY - 5.dp.toPx()),
                size = Size(size.width * 0.11f, 5.dp.toPx()),
                cornerRadius = CornerRadius(3f, 3f)
            )
            drawRoundRect(
                color = Color(0xFF0284C7),
                topLeft = Offset(size.width * 0.23f, trayY - 5.5.dp.toPx()),
                size = Size(size.width * 0.045f, 6.dp.toPx()),
                cornerRadius = CornerRadius(3f, 3f)
            )
            // Capped red whiteboard marker
            drawRoundRect(
                color = Color(0xFFE2E8F0),
                topLeft = Offset(size.width * 0.32f, trayY - 5.dp.toPx()),
                size = Size(size.width * 0.11f, 5.dp.toPx()),
                cornerRadius = CornerRadius(3f, 3f)
            )
            drawRoundRect(
                color = Color(0xFFEF4444),
                topLeft = Offset(size.width * 0.295f, trayY - 5.5.dp.toPx()),
                size = Size(size.width * 0.045f, 6.dp.toPx()),
                cornerRadius = CornerRadius(3f, 3f)
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 18.dp, end = 18.dp, top = 36.dp, bottom = 22.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = text,
                color = Color(0xFF0F172A),
                fontSize = if (compact) 15.5.sp else 18.5.sp,
                fontWeight = FontWeight.ExtraBold,
                lineHeight = if (compact) 20.sp else 24.sp,
                textAlign = TextAlign.Center,
                maxLines = 5,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun PicassoPodiumStage(state: PicassoStatePayload) {
    val ranked = state.players.sortedByDescending { it.score }
    val topScore = ranked.firstOrNull()?.score ?: 0
    val tieCount = ranked.count { it.score == topScore }
    val allFourTie = tieCount >= 4 && ranked.size == 4
    // If all 4 players tie #1, put all 4 side-by-side as equal champions; otherwise Olympics #2 - #1 - #3
    val podiumDisplay = if (allFourTie) {
        ranked
    } else {
        listOfNotNull(
            ranked.getOrNull(1),
            ranked.getOrNull(0),
            ranked.getOrNull(2)
        )
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        if (tieCount > 1) {
            Text(
                text = "ÉGALITÉ AU SOMMET !",
                color = PicYellow,
                fontSize = 24.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 1.6.sp,
                style = TextStyle(shadow = Shadow(Color(0xCC000000), Offset(0f, 3f), 12f)),
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.Bottom
        ) {
            podiumDisplay.forEach { pv ->
                val rank = ranked.indexOfFirst { it.score == pv.score } + 1
                val medalTop = when (rank) {
                    1 -> Color(0xFFFEF08A)
                    2 -> Color(0xFFF1F5F9)
                    else -> Color(0xFFFDBA74)
                }
                val medalMid = when (rank) {
                    1 -> Color(0xFFEAB308)
                    2 -> Color(0xFF94A3B8)
                    else -> Color(0xFFEA580C)
                }
                val medalDark = when (rank) {
                    1 -> Color(0xFF854D0E)
                    2 -> Color(0xFF334155)
                    else -> Color(0xFF7C2D12)
                }
                val pillarTop = when (rank) {
                    1 -> Color(0xFF282012)
                    2 -> Color(0xFF1A2438)
                    else -> Color(0xFF271712)
                }
                val pillarBot = Color(0xFF0A0F22)
                val pedestalH = when (rank) {
                    1 -> 142.dp
                    2 -> 108.dp
                    else -> 90.dp
                }
                val pedestalW = if (allFourTie) 178.dp else if (rank == 1) 208.dp else 174.dp

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom
                ) {
                    if (rank == 1) {
                        Canvas(modifier = Modifier.size(width = 40.dp, height = 24.dp)) {
                            val w = size.width
                            val h = size.height
                            val crown = Path().apply {
                                moveTo(w * 0.10f, h * 0.90f)
                                lineTo(w * 0.04f, h * 0.24f)
                                lineTo(w * 0.34f, h * 0.56f)
                                lineTo(w * 0.50f, h * 0.04f)
                                lineTo(w * 0.66f, h * 0.56f)
                                lineTo(w * 0.96f, h * 0.24f)
                                lineTo(w * 0.90f, h * 0.90f)
                                close()
                            }
                            drawPath(crown, brush = Brush.verticalGradient(listOf(Color(0xFFFEF9C3), Color(0xFFEAB308))))
                            drawPath(crown, color = Color(0xFF713F12), style = Stroke(width = 2.2.dp.toPx(), join = StrokeJoin.Round))
                        }
                    }

                    PlayerToken(
                        player = Player(
                            id = pv.id,
                            name = pv.name,
                            color = pv.color,
                            avatar = pv.avatar,
                            selfieBase64 = pv.selfieBase64
                        ),
                        size = if (rank == 1) 74.dp else 58.dp,
                        borderWidth = if (rank == 1) 3.5.dp else 2.8.dp,
                        overrideBorderColor = medalTop
                    )

                    Spacer(Modifier.height(4.dp))

                    // Beveled player name plaque resting directly onto the pedestal rim
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
                            .background(Color(0xF50B1126))
                            .border(1.8.dp, medalTop.copy(alpha = 0.9f), RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
                            .padding(horizontal = 15.dp, vertical = 3.5.dp)
                    ) {
                        Text(
                            text = pv.name.uppercase(),
                            color = medalTop,
                            fontSize = if (rank == 1) 15.sp else 13.5.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 0.8.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // 3D Stage Monolith Pedestal (dark obsidian core + metallic gold/silver/bronze bevel trim)
                    Box(
                        modifier = Modifier
                            .width(pedestalW)
                            .height(pedestalH + 12.dp),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val w = size.width
                            val h = size.height
                            val topDeckH = 15.dp.toPx()
                            val deckInset = 15.dp.toPx()
                            val sideChamfer = 9.dp.toPx()
                            val bodyTop = topDeckH
                            val bodyBot = h - 7.dp.toPx()

                            drawOval(
                                color = Color(0xAA000000),
                                topLeft = Offset(w * 0.04f, bodyBot - 4.dp.toPx()),
                                size = Size(w * 0.92f, 12.dp.toPx())
                            )

                            val topDeck = Path().apply {
                                moveTo(deckInset, 0f)
                                lineTo(w - deckInset, 0f)
                                lineTo(w - 2.dp.toPx(), bodyTop)
                                lineTo(2.dp.toPx(), bodyTop)
                                close()
                            }
                            drawPath(topDeck, brush = Brush.verticalGradient(listOf(medalTop, medalMid)))
                            drawPath(topDeck, color = medalDark.copy(alpha = 0.55f), style = Stroke(width = 1.4.dp.toPx()))

                            val leftSide = Path().apply {
                                moveTo(2.dp.toPx(), bodyTop)
                                lineTo(sideChamfer + 2.dp.toPx(), bodyTop + 2.dp.toPx())
                                lineTo(sideChamfer + 2.dp.toPx(), bodyBot)
                                lineTo(2.dp.toPx(), bodyBot - 3.dp.toPx())
                                close()
                            }
                            drawPath(leftSide, brush = Brush.verticalGradient(listOf(medalMid, medalDark)))

                            val rightSide = Path().apply {
                                moveTo(w - 2.dp.toPx(), bodyTop)
                                lineTo(w - sideChamfer - 2.dp.toPx(), bodyTop + 2.dp.toPx())
                                lineTo(w - sideChamfer - 2.dp.toPx(), bodyBot)
                                lineTo(w - 2.dp.toPx(), bodyBot - 3.dp.toPx())
                                close()
                            }
                            drawPath(rightSide, brush = Brush.verticalGradient(listOf(medalMid.copy(alpha = 0.85f), medalDark)))

                            val frontFace = Rect(
                                left = sideChamfer + 2.dp.toPx(),
                                top = bodyTop,
                                right = w - sideChamfer - 2.dp.toPx(),
                                bottom = bodyBot
                            )
                            drawRoundRect(
                                brush = Brush.verticalGradient(listOf(pillarTop, pillarBot)),
                                topLeft = frontFace.topLeft,
                                size = frontFace.size,
                                cornerRadius = CornerRadius(4f, 4f)
                            )
                            // Diagonal stage spotlight reflection across dark monolith face
                            drawRoundRect(
                                brush = Brush.horizontalGradient(
                                    listOf(Color.Transparent, medalTop.copy(alpha = 0.16f), Color.Transparent),
                                    startX = frontFace.left + frontFace.width * 0.10f,
                                    endX = frontFace.left + frontFace.width * 0.56f
                                ),
                                topLeft = frontFace.topLeft,
                                size = frontFace.size,
                                cornerRadius = CornerRadius(4f, 4f)
                            )
                            // Metallic glowing outer bevel & recessed stage frame
                            drawRoundRect(
                                color = medalMid.copy(alpha = 0.72f),
                                topLeft = frontFace.topLeft,
                                size = frontFace.size,
                                cornerRadius = CornerRadius(4f, 4f),
                                style = Stroke(width = 2.dp.toPx())
                            )
                            val inner = frontFace.deflate(6.dp.toPx())
                            drawRoundRect(
                                color = medalTop.copy(alpha = 0.30f),
                                topLeft = inner.topLeft,
                                size = inner.size,
                                cornerRadius = CornerRadius(8f, 8f),
                                style = Stroke(width = 1.2.dp.toPx())
                            )
                            // Architectural fluted column ribs inside pedestal body
                            for (fl in 1..4) {
                                val fx = inner.left + (inner.width * fl / 5f)
                                drawLine(
                                    color = medalTop.copy(alpha = 0.10f),
                                    start = Offset(fx, inner.top + 6.dp.toPx()),
                                    end = Offset(fx, inner.bottom - 6.dp.toPx()),
                                    strokeWidth = 1.5.dp.toPx()
                                )
                            }
                            // Top & bottom metallic rim plinth bars
                            drawRoundRect(
                                brush = Brush.horizontalGradient(listOf(medalDark, medalTop, medalDark)),
                                topLeft = Offset(2.dp.toPx(), bodyBot - 4.dp.toPx()),
                                size = Size(w - 4.dp.toPx(), 6.dp.toPx()),
                                cornerRadius = CornerRadius(4f, 4f)
                            )
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(top = 15.dp, bottom = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = "#$rank",
                                color = medalTop,
                                fontFamily = PicDisplay,
                                fontSize = if (rank == 1) 34.sp else 25.sp,
                                fontWeight = FontWeight.Bold,
                                style = TextStyle(shadow = Shadow(medalMid.copy(alpha = 0.65f), Offset(0f, 2f), 10f))
                            )
                            Box(
                                modifier = Modifier
                                    .padding(top = 4.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(medalMid.copy(alpha = 0.22f))
                                    .border(1.dp, medalTop.copy(alpha = 0.55f), RoundedCornerShape(50))
                                    .padding(horizontal = 12.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = ptsLabel(pv.score),
                                    color = medalTop,
                                    fontFamily = PicDisplay,
                                    fontSize = if (rank == 1) 13.5.sp else 11.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }

        val runnersUp = ranked.drop(podiumDisplay.size)
        if (runnersUp.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                runnersUp.take(5).forEach { pv ->
                    val pColor = parseColorHex(pv.colorHex)
                    val rank = ranked.indexOfFirst { it.score == pv.score } + 1
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color(0xE80E1530))
                            .border(1.6.dp, pColor.copy(alpha = 0.85f), RoundedCornerShape(50))
                            .padding(start = 9.dp, end = 14.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "#$rank",
                            color = PicYellow,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Black
                        )
                        PlayerToken(
                            player = Player(
                                id = pv.id,
                                name = pv.name,
                                color = pv.color,
                                avatar = pv.avatar,
                                selfieBase64 = pv.selfieBase64
                            ),
                            size = 24.dp,
                            borderWidth = 1.6.dp,
                            overrideBorderColor = pColor
                        )
                        Text(
                            text = "${pv.name.uppercase()} • ${ptsLabel(pv.score)}",
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ptsLabel(score: Int): String = if (score <= 1) "$score PT" else "$score PTS"

@Composable
private fun PicassoBottomScoreAndStatus(state: PicassoStatePayload) {
    val maxScore = state.players.maxOfOrNull { it.score } ?: 0
    val isActiveTurn = state.phase == PicassoPhase.WRITING_INITIAL || state.phase == PicassoPhase.PLAYING_TURN

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (state.phase == PicassoPhase.REVEALING) {
            // Player Score Strip (only during Reveal so active-turn player cards are never duplicated!)
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(22.dp))
                    .background(Color(0xE00A0F24))
                    .border(
                        width = 1.4.dp,
                        brush = Brush.horizontalGradient(listOf(PicCyan.copy(0.55f), PicPink.copy(0.55f))),
                        shape = RoundedCornerShape(22.dp)
                    )
                    .padding(horizontal = 16.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                state.players.take(8).forEach { pv ->
                    val pColor = parseColorHex(pv.colorHex)
                    val isLeader = maxScore > 0 && pv.score == maxScore
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(pColor.copy(alpha = 0.18f))
                            .border(1.5.dp, pColor, RoundedCornerShape(50))
                            .padding(start = 5.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PlayerToken(
                            player = Player(
                                id = pv.id,
                                name = pv.name,
                                color = pv.color,
                                avatar = pv.avatar,
                                selfieBase64 = pv.selfieBase64
                            ),
                            size = 26.dp,
                            borderWidth = 1.8.dp,
                            overrideBorderColor = pColor
                        )
                        if (isLeader) {
                            Canvas(modifier = Modifier.size(14.dp)) {
                                val w = size.width
                                val h = size.height
                                val crown = Path().apply {
                                    moveTo(w * 0.10f, h * 0.86f)
                                    lineTo(w * 0.05f, h * 0.28f)
                                    lineTo(w * 0.34f, h * 0.56f)
                                    lineTo(w * 0.50f, h * 0.12f)
                                    lineTo(w * 0.66f, h * 0.56f)
                                    lineTo(w * 0.95f, h * 0.28f)
                                    lineTo(w * 0.90f, h * 0.86f)
                                    close()
                                }
                                drawPath(crown, color = Color(0xFFFACC15))
                            }
                        }
                        Text(
                            text = "${pv.name.uppercase()} • ${ptsLabel(pv.score)}",
                            color = Color(0xFFF8FAFC),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        val footerText = if (isActiveTurn) {
            "Mode ${state.difficultyLabel} • ${state.drawSeconds}s par tour"
        } else {
            state.statusBanner.ifBlank { "Picasso de Wish • En cours..." }
        }
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(Color(0xE00C132C))
                .border(1.dp, Color(0x5538BDF8), RoundedCornerShape(50))
                .padding(horizontal = 24.dp, vertical = 6.dp)
        ) {
            Text(
                text = footerText,
                color = Color(0xFFE2E8F0),
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
