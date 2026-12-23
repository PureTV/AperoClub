package com.partytv.app.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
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
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.partytv.app.core.Player
import com.partytv.app.games.sansgene.SansGenePhase
import com.partytv.app.games.sansgene.SansGenePlayerView
import com.partytv.app.games.sansgene.SansGeneStatePayload
import com.partytv.app.games.sansgene.SansGeneSubmissionView
import kotlin.math.PI
import kotlin.math.sin

private val SgObsidian = Color(0xFF0C0914)
private val SgCardBlackTop = Color(0xFF1A1622)
private val SgCardBlackBot = Color(0xFF0A080F)
private val SgGold = Color(0xFFD4AF37)
private val SgGoldBright = Color(0xFFF6DC86)
private val SgGoldMuted = Color(0xFFB5964C)
private val SgCrimson = Color(0xFFD31B3A)
private val SgIvoryTop = Color(0xFFFDFCF9)
private val SgIvoryBot = Color(0xFFEEE8DA)
private val SgIvoryEdge = Color(0xFFC9BFA9)
private val SgInk = Color(0xFF141118)

private fun frenchTypography(text: String): String = text
    .replace(" :", "\u00A0:")
    .replace(" ?", "\u00A0?")
    .replace(" !", "\u00A0!")
    .replace(" ;", "\u00A0;")
    .replace("« ", "«\u00A0")
    .replace(" »", "\u00A0»")

private fun formatFrenchFilledSentence(promptText: String, rawAnswer: String): Triple<String, String, String> {
    val cleanPrompt = frenchTypography(promptText)
    val parts = cleanPrompt.split("______")
    if (parts.size < 2) return Triple(cleanPrompt, "", "")
    var prefix = parts[0]
    val suffix = parts.drop(1).joinToString("______")
    val ans = rawAnswer.trim()
    val lowerAns = ans.lowercase()
    val startsWithVowelOrSilentH = lowerAns.firstOrNull() in setOf('a', 'e', 'é', 'è', 'ê', 'i', 'o', 'u', 'y', 'h', 'à', 'â', 'î', 'ô', 'û')
    val trimmedPrefix = prefix.trimEnd()
    if (trimmedPrefix.endsWith(" de", ignoreCase = true) || trimmedPrefix.equals("de", ignoreCase = true)) {
        if (lowerAns.startsWith("l'") || lowerAns.startsWith("l’")) {
            // Keep "de l'..."
        } else if (lowerAns.startsWith("un ") || lowerAns.startsWith("une ") || startsWithVowelOrSilentH) {
            prefix = trimmedPrefix.dropLast(1) + "'"
        }
    }
    return Triple(prefix, ans, suffix)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SansGeneTvScreen(state: SansGeneStatePayload?) {
    val bgBmp = rememberAssetImage("tv/tex/sans_gene_tv_bg.jpg", 1920, 1080)
    val inf = rememberInfiniteTransition(label = "sgAmbience")
    val pulse by inf.animateFloat(
        initialValue = 0.74f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(2400, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "sgPulse"
    )
    val dustShift by inf.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Restart),
        label = "sgDust"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SgObsidian)
    ) {
        if (bgBmp != null) {
            Image(
                bitmap = bgBmp,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            SgCrimson.copy(alpha = 0.16f * pulse),
                            Color(0x55090610),
                            Color(0xD8050309)
                        )
                    )
                )
        )
        StageFiligreeOverlay(dustPhase = dustShift)

        if (state == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "SANS GÊNE — Mélange des cartes...",
                    color = SgGoldBright,
                    fontSize = 24.sp,
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold
                )
            }
            return@Box
        }

        if (state.phase == SansGenePhase.GAME_OVER) {
            SansGeneGameOverOverlay(state = state)
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 36.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                SansGeneTopBar(state = state)

                val winningSub = state.submissions.firstOrNull { it.isWinner }
                BlackPromptCard(
                    promptText = state.blackCardText,
                    filledAnswer = if (state.phase == SansGenePhase.ROUND_RESULT) winningSub?.text else null,
                    subBanner = state.statusBanner,
                    pulse = pulse
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    when (state.phase) {
                        SansGenePhase.CHOOSING -> WaitingSubmissionsRow(state = state)
                        SansGenePhase.REVEALING,
                        SansGenePhase.PATRON_PICKING,
                        SansGenePhase.ROUND_RESULT -> {
                            val subs = state.submissions
                            val compact = subs.size > 4
                            val maxPerRow = when {
                                subs.size <= 4 -> 4
                                subs.size <= 6 -> 3
                                subs.size <= 8 -> 4
                                else -> 5
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(if (compact) 14.dp else 18.dp, Alignment.CenterHorizontally),
                                verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
                                maxItemsInEachRow = maxPerRow
                            ) {
                                subs.forEachIndexed { idx, sub ->
                                    val tilt = when (idx % 4) {
                                        0 -> -2.2f
                                        1 -> 1.6f
                                        2 -> -1.4f
                                        else -> 2.1f
                                    }
                                    WhiteSubmissionCard(
                                        sub = sub,
                                        isFocused = state.phase == SansGenePhase.PATRON_PICKING && state.focusedSubmissionId == sub.submissionId,
                                        dimmed = state.phase == SansGenePhase.ROUND_RESULT && !sub.isWinner,
                                        tiltDeg = tilt,
                                        compact = compact
                                    )
                                }
                            }
                        }
                        SansGenePhase.GAME_OVER -> Unit
                    }
                }

                BottomPlayerDock(players = state.players, phase = state.phase)
            }
        }
    }
}

@Composable
private fun StageFiligreeOverlay(dustPhase: Float) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val pad = 16.dp.toPx()

        drawRoundRect(
            color = SgGold.copy(alpha = 0.28f),
            topLeft = Offset(pad, pad),
            size = Size(w - pad * 2f, h - pad * 2f),
            cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx()),
            style = Stroke(width = 1.dp.toPx())
        )

        val seeds = listOf(
            0.05f to 0.22f, 0.07f to 0.62f, 0.06f to 0.80f,
            0.94f to 0.24f, 0.93f to 0.58f, 0.95f to 0.78f,
            0.34f to 0.09f, 0.66f to 0.09f
        )
        seeds.forEachIndexed { idx, (rx, ry) ->
            val driftY = sin(dustPhase + idx * 0.9f) * 8.dp.toPx()
            val alpha = 0.22f + 0.22f * ((sin(dustPhase * 1.4f + idx) + 1f) * 0.5f)
            drawCircle(
                color = SgGoldBright.copy(alpha = alpha),
                radius = (1.6f + (idx % 3) * 0.9f).dp.toPx(),
                center = Offset(w * rx, h * ry + driftY)
            )
        }
    }
}

@Composable
private fun SansGeneTopBar(state: SansGeneStatePayload) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        // Emblem plaque matching the reference's smoked-glass & embossed gold SANS GÊNE badge
        Box(
            modifier = Modifier
                .shadow(16.dp, RoundedCornerShape(14.dp), spotColor = SgCrimson, ambientColor = SgGold)
                .clip(RoundedCornerShape(14.dp))
                .background(Brush.verticalGradient(listOf(Color(0xE622192A), Color(0xE6100C18))))
                .border(
                    width = 1.4.dp,
                    brush = Brush.horizontalGradient(listOf(SgGold.copy(alpha = 0.4f), SgCrimson, SgGoldBright, SgCrimson, SgGold.copy(alpha = 0.4f))),
                    shape = RoundedCornerShape(14.dp)
                )
                .padding(horizontal = 20.dp, vertical = 6.dp)
        ) {
            Text(
                text = "SANS GÊNE",
                style = TextStyle(
                    brush = Brush.verticalGradient(listOf(SgGoldBright, SgGold, Color(0xFF9C7622))),
                    fontSize = 27.sp,
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 2.sp,
                    shadow = Shadow(
                        color = SgCrimson.copy(alpha = 0.72f),
                        offset = Offset(0f, 2f),
                        blurRadius = 14f
                    )
                )
            )
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Brush.verticalGradient(listOf(Color(0xE61E162B), Color(0xE60E0A16))))
                    .border(1.3.dp, SgGold.copy(alpha = 0.85f), RoundedCornerShape(50))
                    .padding(horizontal = 22.dp, vertical = 8.dp)
            ) {
                val modeBadge = when (state.gameMode) {
                    "famille" -> "FAMILLE"
                    "adulte" -> "ADULTE +18"
                    else -> "MIXTE"
                }
                Text(
                    text = "MANCHE ${state.roundNumber} · $modeBadge · OBJECTIF ${state.targetScore} PTS",
                    color = Color(0xFFF6EFE0),
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.3.sp
                )
            }
            if (state.phaseTimerSec > 0 && (state.phase == SansGenePhase.CHOOSING || state.phase == SansGenePhase.PATRON_PICKING)) {
                val urgent = state.phaseTimerSec <= 10
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (urgent) SgCrimson.copy(alpha = 0.35f) else Color(0xCC161022))
                        .border(1.3.dp, if (urgent) SgCrimson else SgGold.copy(alpha = 0.65f), RoundedCornerShape(50))
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = "${state.phaseTimerSec}s",
                        color = if (urgent) Color(0xFFFFB4BE) else SgGoldBright,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Black
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .shadow(14.dp, RoundedCornerShape(50), spotColor = SgCrimson, ambientColor = SgGold)
                .clip(RoundedCornerShape(50))
                .background(Brush.horizontalGradient(listOf(Color(0xE6431322), Color(0xE61D121B))))
                .border(1.5.dp, SgGold, RoundedCornerShape(50))
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CrownVectorIcon(modifier = Modifier.size(18.dp), color = SgGoldBright)
            Text(
                text = "PATRON : ${state.patronName.uppercase()}",
                color = SgGoldBright,
                fontSize = 14.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.2.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun BlackPromptCard(
    promptText: String,
    filledAnswer: String?,
    subBanner: String,
    pulse: Float
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.padding(vertical = 6.dp)
    ) {
        Box(
            modifier = Modifier
                .widthIn(min = 580.dp, max = 820.dp)
                .heightIn(min = 172.dp, max = 216.dp)
                .shadow(
                    elevation = 28.dp,
                    shape = RoundedCornerShape(18.dp),
                    ambientColor = SgCrimson.copy(alpha = 0.88f * pulse),
                    spotColor = SgCrimson.copy(alpha = 0.95f * pulse)
                )
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xFF4F3B12))
                .padding(bottom = 4.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(
                    Brush.linearGradient(
                        colors = listOf(Color(0xFF211A2B), SgCardBlackTop, SgCardBlackBot),
                        start = Offset(0f, 0f),
                        end = Offset(700f, 400f)
                    )
                )
                .border(
                    width = 2.dp,
                    brush = Brush.linearGradient(listOf(SgGoldBright, SgCrimson.copy(alpha = 0.85f), SgGold, SgCrimson.copy(alpha = 0.75f))),
                    shape = RoundedCornerShape(16.dp)
                )
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0x2CD31B3A), Color.Transparent),
                        center = Offset(size.width * 0.5f, size.height * 0.45f),
                        radius = size.width * 0.6f
                    )
                )
                drawLine(
                    brush = Brush.linearGradient(
                        listOf(Color.Transparent, Color(0x14FFFFFF), Color.Transparent)
                    ),
                    start = Offset(0f, size.height * 0.15f),
                    end = Offset(size.width * 0.85f, size.height),
                    strokeWidth = 34.dp.toPx()
                )
            }

            OrnateCardFiligree(
                color = SgGold.copy(alpha = 0.88f),
                insetDp = 10.dp
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.Center)
                    .padding(start = 36.dp, end = 36.dp, top = 22.dp, bottom = 40.dp),
                contentAlignment = Alignment.Center
            ) {
                val cleanPrompt = frenchTypography(promptText)
                val combinedLen = cleanPrompt.length + (filledAnswer?.length ?: 0)
                val promptFontSize = if (combinedLen > 125) 20.sp else if (combinedLen > 95) 22.sp else 24.sp
                val promptLineHeight = if (combinedLen > 125) 26.sp else if (combinedLen > 95) 29.sp else 32.sp
                val annotated = buildAnnotatedString {
                    if (!filledAnswer.isNullOrBlank()) {
                        val (prefix, ans, suffix) = formatFrenchFilledSentence(cleanPrompt, filledAnswer)
                        append(prefix)
                        withStyle(
                            SpanStyle(
                                color = SgGoldBright,
                                fontWeight = FontWeight.Black,
                                textDecoration = TextDecoration.Underline
                            )
                        ) {
                            append(ans)
                        }
                        append(suffix)
                    } else {
                        val parts = cleanPrompt.split("______")
                        if (parts.size >= 2) {
                            // Keep last short word attached to the blank via non-breaking space so lines stay balanced
                            val formattedPrefix = parts[0].replace(Regex(" (de|du|des|à|au|avec|pour|dans|sur|en|par|et) $"), " $1\u00A0")
                                .replace(Regex(" $"), "\u00A0")
                            append(formattedPrefix)
                            withStyle(SpanStyle(color = SgGoldBright, fontWeight = FontWeight.Bold)) {
                                append("_______")
                            }
                            append(parts.drop(1).joinToString("______"))
                        } else {
                            append(cleanPrompt)
                        }
                    }
                }

                Text(
                    text = annotated,
                    color = Color(0xFFFDFBF7),
                    fontSize = promptFontSize,
                    lineHeight = promptLineHeight,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    maxLines = 5,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 22.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xCC0D0914))
                    .padding(horizontal = 10.dp, vertical = 2.dp)
            ) {
                Text(
                    text = "CARTE NOIRE",
                    color = SgGold.copy(alpha = 0.78f),
                    fontSize = 9.5.sp,
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.8.sp
                )
            }
        }

        if (subBanner.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = subBanner,
                color = Color(0xFFE7DFD0),
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.6.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WaitingSubmissionsRow(state: SansGeneStatePayload) {
    val nonPatrons = state.players.filter { !it.isPatron }
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        maxItemsInEachRow = 6
    ) {
        nonPatrons.forEachIndexed { idx, p ->
            val tilt = if (idx % 2 == 0) -1.8f else 1.8f
            val ready = p.hasSubmitted
            val pModel = Player(
                id = p.id,
                name = p.name,
                color = p.color,
                avatar = p.avatar,
                selfieBase64 = p.selfieBase64,
                isHost = p.isHost,
                isBot = p.isBot,
                connected = true
            )
            Box(
                modifier = Modifier
                    .width(196.dp)
                    .height(152.dp)
                    .graphicsLayer { rotationZ = tilt }
                    .shadow(if (ready) 18.dp else 8.dp, RoundedCornerShape(14.dp), spotColor = if (ready) SgGold else SgCrimson)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (ready) Color(0xFF5D4618) else Color(0xFF281C33))
                    .padding(bottom = 4.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        Brush.linearGradient(
                            if (ready) listOf(Color(0xFF261834), Color(0xFF130C1C), Color(0xFF0A0610))
                            else listOf(Color(0xDD1A1326), Color(0xDD0D0914))
                        )
                    )
                    .border(
                        width = if (ready) 2.dp else 1.2.dp,
                        brush = if (ready) Brush.linearGradient(listOf(SgGoldBright, SgGold, SgCrimson))
                        else Brush.linearGradient(listOf(SgGold.copy(alpha = 0.36f), SgGold.copy(alpha = 0.16f))),
                        shape = RoundedCornerShape(12.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                OrnateCardFiligree(
                    color = if (ready) SgGold.copy(alpha = 0.85f) else SgGold.copy(alpha = 0.3f),
                    insetDp = 8.dp
                )
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(14.dp)
                ) {
                    PlayerToken(
                        player = pModel,
                        size = 36.dp,
                        borderWidth = if (ready) 2.2.dp else 1.5.dp,
                        overrideBorderColor = if (ready) SgGoldBright else SgGold.copy(alpha = 0.45f)
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = p.name.uppercase(),
                        color = if (ready) SgGoldBright else Color(0xFFABA1B8),
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(6.dp))
                    if (ready) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(Brush.horizontalGradient(listOf(Color(0xFFD4AF37), Color(0xFFF6DC86))))
                                .padding(horizontal = 12.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = "CARTE POSÉE",
                                color = SgInk,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 0.8.sp
                            )
                        }
                    } else {
                        Text(
                            text = "Réfléchit…",
                            color = Color(0xFF9389A3),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WhiteSubmissionCard(
    sub: SansGeneSubmissionView,
    isFocused: Boolean,
    dimmed: Boolean,
    tiltDeg: Float,
    compact: Boolean
) {
    val flipRotation by animateFloatAsState(
        targetValue = if (sub.revealed) 0f else 180f,
        animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing),
        label = "cardFlip"
    )
    val scale by animateFloatAsState(
        targetValue = when {
            sub.isWinner -> 1.06f
            isFocused -> 1.06f
            else -> 1.0f
        },
        animationSpec = tween(260),
        label = "cardScale"
    )
    val cardW = if (compact) 210.dp else 258.dp
    val cardH = if (compact) 154.dp else 174.dp
    val showFront = flipRotation < 90f

    val borderBrush = when {
        sub.isWinner -> Brush.linearGradient(listOf(SgGoldBright, Color(0xFFFFF6C7), SgGold))
        isFocused -> Brush.linearGradient(listOf(SgGoldBright, SgCrimson, SgGoldBright))
        else -> Brush.linearGradient(listOf(Color(0xFFEAE3D5), Color(0xFFCFC4AE)))
    }

    Box(
        modifier = Modifier
            .width(cardW)
            .height(cardH)
            .graphicsLayer {
                rotationZ = if (sub.isWinner || isFocused) 0f else tiltDeg
                rotationY = flipRotation
                scaleX = scale
                scaleY = scale
                cameraDistance = 14f * density
            }
            .shadow(
                elevation = when {
                    sub.isWinner -> 26.dp
                    isFocused -> 26.dp
                    else -> 14.dp
                },
                shape = RoundedCornerShape(14.dp),
                spotColor = if (sub.isWinner) SgGoldBright else if (isFocused) SgCrimson else Color.Black
            )
            .clip(RoundedCornerShape(14.dp))
            .background(if (showFront) (if (sub.isWinner) SgGold else if (isFocused) SgCrimson else if (dimmed) Color(0xFF9C9486) else SgIvoryEdge) else Color(0xFF473612))
            .padding(bottom = 4.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (showFront) {
                    if (dimmed) Brush.linearGradient(listOf(Color(0xFFC5BEB2), Color(0xFFB9B2A5), Color(0xFFABA397)))
                    else Brush.linearGradient(listOf(SgIvoryTop, Color(0xFFF6F1E6), SgIvoryBot))
                } else Brush.verticalGradient(listOf(Color(0xFF1D1426), Color(0xFF0E0914)))
            )
            .border(
                width = when {
                    sub.isWinner -> 3.dp
                    isFocused -> 3.2.dp
                    else -> 1.2.dp
                },
                brush = borderBrush,
                shape = RoundedCornerShape(12.dp)
            )
    ) {
        if (showFront) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawLine(
                    brush = Brush.linearGradient(
                        listOf(Color.Transparent, Color(0x55FFFFFF), Color.Transparent)
                    ),
                    start = Offset(0f, size.height * 0.1f),
                    end = Offset(size.width, size.height * 0.9f),
                    strokeWidth = 28.dp.toPx()
                )
            }

            OrnateCardFiligree(
                color = if (sub.isWinner) SgGold else SgGoldMuted.copy(alpha = 0.85f),
                insetDp = 8.dp
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                if (sub.isCustom) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color(0x22D4AF37))
                            .border(1.dp, SgGold.copy(alpha = 0.65f), RoundedCornerShape(50))
                            .padding(horizontal = 9.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "CARTE LIBRE",
                            color = Color(0xFF8C6715),
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 0.8.sp
                        )
                    }
                } else {
                    Text(
                        text = "CARTE BLANCHE",
                        color = Color(0xFF705318),
                        fontSize = 9.sp,
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.4.sp
                    )
                }

                val isLongSub = sub.text.length > 52
                val subFontSize = when {
                    compact && isLongSub -> 13.5.sp
                    compact -> 15.sp
                    isLongSub -> 15.5.sp
                    else -> 17.5.sp
                }
                val subLineHeight = when {
                    compact && isLongSub -> 17.sp
                    compact -> 19.sp
                    isLongSub -> 20.sp
                    else -> 23.sp
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = sub.text,
                        color = if (dimmed) SgInk.copy(alpha = 0.78f) else SgInk,
                        fontSize = subFontSize,
                        lineHeight = subLineHeight,
                        fontWeight = FontWeight.ExtraBold,
                        textAlign = TextAlign.Center,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (sub.authorName != null) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (sub.isWinner) SgGold else Color(0xFF201A29))
                            .padding(horizontal = 12.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = if (sub.isWinner) "${sub.authorName.uppercase()} (+1 PT)" else sub.authorName.uppercase(),
                            color = if (sub.isWinner) SgInk else Color(0xFFE7DFD0),
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 0.6.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                } else if (isFocused) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(SgCrimson)
                            .border(1.dp, SgGoldBright, RoundedCornerShape(50))
                            .padding(horizontal = 11.dp, vertical = 2.5.dp)
                    ) {
                        Text(
                            text = "EN LECTURE",
                            color = Color(0xFFFFF8EA),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 0.8.sp
                        )
                    }
                } else {
                    Spacer(Modifier.height(14.dp))
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { rotationY = 180f },
                contentAlignment = Alignment.Center
            ) {
                OrnateCardFiligree(color = SgGold.copy(alpha = 0.65f), insetDp = 9.dp)
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "SANS",
                        color = SgGoldBright,
                        fontSize = 17.sp,
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 2.sp
                    )
                    Text(
                        text = "GÊNE",
                        color = SgGold,
                        fontSize = 17.sp,
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 2.sp
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BottomPlayerDock(players: List<SansGenePlayerView>, phase: SansGenePhase) {
    val crowded = players.size > 6
    val tokenSize = if (crowded) 32.dp else 40.dp
    FlowRow(
        modifier = Modifier
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0xD915101F))
            .border(1.dp, SgGold.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
            .padding(horizontal = if (crowded) 18.dp else 24.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(if (crowded) 14.dp else 24.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
        maxItemsInEachRow = 6
    ) {
        players.forEach { p ->
            val playerModel = Player(
                id = p.id,
                name = p.name,
                color = p.color,
                avatar = p.avatar,
                selfieBase64 = p.selfieBase64,
                isHost = p.isHost,
                isBot = p.isBot,
                connected = true
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (crowded) 7.dp else 10.dp)
            ) {
                Box {
                    PlayerToken(
                        player = playerModel,
                        size = tokenSize,
                        borderWidth = if (p.isPatron) 2.5.dp else 2.dp,
                        overrideBorderColor = if (p.isPatron) SgGoldBright else null
                    )
                    if (phase == SansGenePhase.CHOOSING && p.hasSubmitted && !p.isPatron) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(if (crowded) 13.dp else 15.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF16A34A))
                                .border(1.5.dp, Color(0xFF0C0914), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            CheckVectorIcon(modifier = Modifier.size(if (crowded) 8.dp else 9.dp), color = Color.White)
                        }
                    }
                }
                Column {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = p.name.uppercase(),
                            color = if (p.isPatron) SgGoldBright else Color.White,
                            fontSize = if (crowded) 12.sp else 13.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (p.isPatron) {
                            CrownVectorIcon(modifier = Modifier.size(if (crowded) 11.dp else 13.dp), color = SgCrimson)
                        }
                    }
                    val ptLabel = if (p.score <= 1) "PT" else "PTS"
                    Text(
                        text = "${p.score} $ptLabel",
                        color = SgGold.copy(alpha = 0.9f),
                        fontSize = if (crowded) 10.5.sp else 11.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun SansGeneGameOverOverlay(state: SansGeneStatePayload) {
    val sorted = state.players.sortedByDescending { it.score }
    val champion = sorted.firstOrNull()
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0x66D31B3A), Color(0xCC0D0816), Color(0xF5050309))
                )
            )
            .padding(horizontal = 48.dp, vertical = 22.dp),
        contentAlignment = Alignment.Center
    ) {
        // Beveled 3D Art Deco Gala Victory Plaque sized cleanly inside 1080p/720p TV safe margins
        Box(
            modifier = Modifier
                .widthIn(min = 500.dp, max = 640.dp)
                .shadow(30.dp, RoundedCornerShape(22.dp), spotColor = SgCrimson, ambientColor = SgGold)
                .clip(RoundedCornerShape(22.dp))
                .background(Color(0xFF5A4114))
                .padding(bottom = 4.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(
                    Brush.linearGradient(
                        colors = listOf(Color(0xFF261836), Color(0xFF140D1E), Color(0xFF0A0712)),
                        start = Offset(0f, 0f),
                        end = Offset(700f, 700f)
                    )
                )
                .border(
                    width = 2.dp,
                    brush = Brush.linearGradient(listOf(SgGoldBright, SgCrimson, SgGoldBright)),
                    shape = RoundedCornerShape(20.dp)
                )
        ) {
            OrnateCardFiligree(color = SgGold.copy(alpha = 0.65f), insetDp = 10.dp)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 32.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Brush.horizontalGradient(listOf(Color(0xFF581427), Color(0xFF2D0D1A))))
                        .border(1.3.dp, SgGold, RoundedCornerShape(50))
                        .padding(horizontal = 14.dp, vertical = 4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        CrownVectorIcon(modifier = Modifier.size(16.dp), color = SgGoldBright)
                        Text(
                            text = "COURONNE SANS GÊNE",
                            color = SgGoldBright,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 1.5.sp
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "VICTOIRE SANS GÊNE !",
                    style = TextStyle(
                        brush = Brush.verticalGradient(listOf(SgGoldBright, SgGold, Color(0xFF9C7622))),
                        fontSize = 26.sp,
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.8.sp,
                        shadow = Shadow(color = SgCrimson.copy(alpha = 0.7f), offset = Offset(0f, 2f), blurRadius = 10f)
                    )
                )
                if (champion != null) {
                    Spacer(Modifier.height(10.dp))
                    Box(
                        modifier = Modifier
                            .shadow(18.dp, CircleShape, spotColor = SgGoldBright)
                            .clip(CircleShape)
                            .background(Brush.radialGradient(listOf(SgGoldBright.copy(alpha = 0.3f), Color.Transparent)))
                            .padding(4.dp)
                    ) {
                        PlayerToken(
                            player = Player(
                                id = champion.id,
                                name = champion.name,
                                color = champion.color,
                                avatar = champion.avatar,
                                selfieBase64 = champion.selfieBase64
                            ),
                            size = 68.dp,
                            borderWidth = 3.dp,
                            overrideBorderColor = SgGoldBright
                        )
                    }
                    Spacer(Modifier.height(7.dp))
                    Text(
                        text = "${champion.name.uppercase()} REMPORTE LA PARTIE !",
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.7.sp
                    )
                    Spacer(Modifier.height(5.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Brush.horizontalGradient(listOf(SgCrimson, Color(0xFF991229))))
                            .border(1.2.dp, SgGoldBright, RoundedCornerShape(50))
                            .padding(horizontal = 14.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = "${champion.score} POINTS · OBJECTIF ${state.targetScore}",
                            color = SgGoldBright,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 1.1.sp
                        )
                    }
                }
                Spacer(Modifier.height(13.dp))
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    sorted.take(5).forEachIndexed { idx, p ->
                        val isChamp = idx == 0
                        val pModel = Player(
                            id = p.id,
                            name = p.name,
                            color = p.color,
                            avatar = p.avatar,
                            selfieBase64 = p.selfieBase64
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    Brush.horizontalGradient(
                                        if (isChamp) listOf(Color(0x45D4AF37), Color(0x28D31B3A))
                                        else listOf(Color(0xAA161022), Color(0xAA0C0814))
                                    )
                                )
                                .border(
                                    width = if (isChamp) 1.4.dp else 1.dp,
                                    color = if (isChamp) SgGoldBright else SgGold.copy(alpha = 0.30f),
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .padding(horizontal = 13.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(9.dp)
                            ) {
                                Text(
                                    text = "#${idx + 1}",
                                    color = if (isChamp) SgGoldBright else SgGold.copy(alpha = 0.75f),
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Black
                                )
                                PlayerToken(
                                    player = pModel,
                                    size = 26.dp,
                                    borderWidth = 1.5.dp,
                                    overrideBorderColor = if (isChamp) SgGoldBright else null
                                )
                                Text(
                                    text = p.name.uppercase(),
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                            val ptLabel = if (p.score <= 1) "PT" else "PTS"
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(if (isChamp) SgGold else Color(0x22D4AF37))
                                    .padding(horizontal = 11.dp, vertical = 2.5.dp)
                            ) {
                                Text(
                                    text = "${p.score} $ptLabel",
                                    color = if (isChamp) SgInk else SgGoldBright,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Black
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Ornate gold filigree card border inspired by luxury French playing cards:
 * double hairline, center diamond notches, and swirling scroll corners.
 */
@Composable
private fun OrnateCardFiligree(color: Color, insetDp: Dp) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val inset = insetDp.toPx()
        val innerInset = inset + 3.2.dp.toPx()
        val w = size.width
        val h = size.height
        val stroke = 1.15.dp.toPx()
        val thinStroke = 0.75.dp.toPx()

        // Outer gold border
        drawRoundRect(
            color = color.copy(alpha = color.alpha * 0.82f),
            topLeft = Offset(inset, inset),
            size = Size(w - inset * 2f, h - inset * 2f),
            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
            style = Stroke(width = stroke)
        )
        // Inner delicate second hairline
        drawRoundRect(
            color = color.copy(alpha = color.alpha * 0.42f),
            topLeft = Offset(innerInset, innerInset),
            size = Size(w - innerInset * 2f, h - innerInset * 2f),
            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
            style = Stroke(width = thinStroke)
        )

        // Top & Bottom center diamond crest notches
        val diamondR = 5.dp.toPx()
        drawCenterDiamond(Offset(w * 0.5f, inset), diamondR, color, stroke)
        drawCenterDiamond(Offset(w * 0.5f, h - inset), diamondR, color, stroke)

        // Ornate swirling corner scrolls
        val r = 10.dp.toPx()
        val corners = listOf(
            Triple(Offset(inset + 2.dp.toPx(), inset + 2.dp.toPx()), 1f, 1f),
            Triple(Offset(w - inset - 2.dp.toPx(), inset + 2.dp.toPx()), -1f, 1f),
            Triple(Offset(inset + 2.dp.toPx(), h - inset - 2.dp.toPx()), 1f, -1f),
            Triple(Offset(w - inset - 2.dp.toPx(), h - inset - 2.dp.toPx()), -1f, -1f)
        )
        corners.forEach { (pt, sx, sy) ->
            val scroll = Path().apply {
                moveTo(pt.x + sx * r * 1.45f, pt.y)
                cubicTo(
                    pt.x + sx * r * 0.85f, pt.y + sy * r * 0.1f,
                    pt.x + sx * r * 0.9f, pt.y + sy * r * 0.95f,
                    pt.x + sx * r * 0.45f, pt.y + sy * r * 0.65f
                )
                cubicTo(
                    pt.x + sx * r * 0.15f, pt.y + sy * r * 0.45f,
                    pt.x + sx * r * 0.55f, pt.y + sy * r * 0.15f,
                    pt.x + sx * r * 0.68f, pt.y + sy * r * 0.45f
                )
                moveTo(pt.x, pt.y + sy * r * 1.45f)
                cubicTo(
                    pt.x + sx * r * 0.1f, pt.y + sy * r * 0.85f,
                    pt.x + sx * r * 0.95f, pt.y + sy * r * 0.9f,
                    pt.x + sx * r * 0.65f, pt.y + sy * r * 0.45f
                )
            }
            drawPath(scroll, color = color, style = Stroke(width = stroke, cap = StrokeCap.Round))
            drawCircle(
                color = color,
                radius = 1.6.dp.toPx(),
                center = Offset(pt.x + sx * r * 0.25f, pt.y + sy * r * 0.25f)
            )
        }
    }
}

private fun DrawScope.drawCenterDiamond(center: Offset, r: Float, color: Color, stroke: Float) {
    val d = Path().apply {
        moveTo(center.x, center.y - r)
        lineTo(center.x + r * 1.3f, center.y)
        lineTo(center.x, center.y + r)
        lineTo(center.x - r * 1.3f, center.y)
        close()
    }
    drawPath(d, color = color, style = Stroke(width = stroke, join = StrokeJoin.Miter))
    drawCircle(color = color, radius = r * 0.28f, center = center)
}

@Composable
private fun CrownVectorIcon(modifier: Modifier = Modifier, color: Color = SgGoldBright) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val p = Path().apply {
            moveTo(w * 0.10f, h * 0.78f)
            lineTo(w * 0.08f, h * 0.28f)
            lineTo(w * 0.32f, h * 0.50f)
            lineTo(w * 0.50f, h * 0.18f)
            lineTo(w * 0.68f, h * 0.50f)
            lineTo(w * 0.92f, h * 0.28f)
            lineTo(w * 0.90f, h * 0.78f)
            close()
        }
        drawPath(p, color = color)
        drawLine(
            color = color,
            start = Offset(w * 0.12f, h * 0.88f),
            end = Offset(w * 0.88f, h * 0.88f),
            strokeWidth = h * 0.10f,
            cap = StrokeCap.Round
        )
    }
}

@Composable
private fun CheckVectorIcon(modifier: Modifier = Modifier, color: Color = Color.White) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val p = Path().apply {
            moveTo(w * 0.18f, h * 0.54f)
            lineTo(w * 0.42f, h * 0.78f)
            lineTo(w * 0.84f, h * 0.24f)
        }
        drawPath(
            p,
            color = color,
            style = Stroke(width = w * 0.18f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}
