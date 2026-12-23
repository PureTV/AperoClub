package com.partytv.app.ui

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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.partytv.app.core.Player
import com.partytv.app.games.casseroyal.CasseCardType
import com.partytv.app.games.casseroyal.CasseHackEvent
import com.partytv.app.games.casseroyal.CassePhase
import com.partytv.app.games.casseroyal.CassePlayerView
import com.partytv.app.games.casseroyal.CasseRole
import com.partytv.app.games.casseroyal.CasseStatePayload
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private val GoldCasino = Color(0xFFD4AF37)
private val GoldBright = Color(0xFFFFE082)
private val NeonEmerald = Color(0xFF00E676)
private val AlarmRed = Color(0xFFFF1744)
private val SmokedGlass = Color(0xD90D1322)

@Composable
fun CasseRoyalTvScreen(state: CasseStatePayload?) {
    val bgBmp = rememberAssetImage("tv/tex/casse_vault_bg.jpg", 1920, 1080)
    val wheelBmp = rememberAssetImage("tv/tex/casse_vault_wheel.png", 512, 512)
    val decryptorBmp = rememberAssetImage("tv/tex/casse_decryptor.png", 384, 384)
    val badgeBraqueursBmp = rememberAssetImage("tv/tex/casse_badge_braqueurs.png", 384, 384)
    val badgeTaupesBmp = rememberAssetImage("tv/tex/casse_badge_taupes.png", 384, 384)
    val cardBackBmp = rememberAssetImage("tv/tex/casse_card_back.jpg", 240, 360)
    val greenLocks = listOf(
        rememberAssetImage("tv/tex/casse_card_green_lock.jpg", 240, 360),
        rememberAssetImage("tv/tex/casse_card_green_lock_2.jpg", 240, 360),
        rememberAssetImage("tv/tex/casse_card_green_lock_3.jpg", 240, 360)
    )
    val falseWires = listOf(
        rememberAssetImage("tv/tex/casse_card_false_wire.jpg", 240, 360),
        rememberAssetImage("tv/tex/casse_card_false_wire_2.jpg", 240, 360),
        rememberAssetImage("tv/tex/casse_card_false_wire_3.jpg", 240, 360),
        rememberAssetImage("tv/tex/casse_card_false_wire_4.jpg", 240, 360),
        rememberAssetImage("tv/tex/casse_card_false_wire_5.jpg", 240, 360)
    )
    val redAlarmBmp = rememberAssetImage("tv/tex/casse_card_red_alarm.jpg", 240, 360)
    val infiniteTransition = rememberInfiniteTransition(label = "casseInf")

    val alarmTriggered = state?.hackEvent?.resultType == CasseCardType.RED_ALARM ||
        (state?.phase == CassePhase.GAME_OVER && state.winnerCamp == "TAUPES" && state.alarmTriggeredByPlayerName != null)

    val shakeOffset by infiniteTransition.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(75, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "shake"
    )

    val strobeAlpha by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 0.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(280, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "strobe"
    )

    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )

    fun cardBmpFor(type: CasseCardType?, variant: Int): ImageBitmap? = when (type) {
        CasseCardType.GREEN_LOCK -> greenLocks.getOrNull(variant.mod(greenLocks.size)) ?: greenLocks.firstOrNull()
        CasseCardType.FALSE_WIRE -> falseWires.getOrNull(variant.mod(falseWires.size)) ?: falseWires.firstOrNull()
        CasseCardType.RED_ALARM -> redAlarmBmp
        null -> cardBackBmp
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF050811))
            .graphicsLayer {
                if (alarmTriggered) {
                    translationX = shakeOffset * 10f
                    translationY = shakeOffset * 6f
                }
            }
    ) {
        if (bgBmp != null) {
            Image(
                bitmap = bgBmp,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x94050811))
            )
        }

        if (state == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "CASSE ROYAL — Préparation de la salle des coffres...",
                    color = GoldCasino,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            return@Box
        }

        if (state.phase != CassePhase.GAME_OVER && !state.isPaused) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 24.dp, vertical = 14.dp)
            ) {
                CasseTopHud(state)

                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    val w = constraints.maxWidth.toFloat()
                    val h = constraints.maxHeight.toFloat()
                    val cx = w / 2f
                    val cy = h / 2f
                    val players = state.players
                    val n = players.size.coerceAtLeast(1)
                    val rx = if (n >= 7) w * 0.37f else w * 0.355f
                    val ry = if (n >= 7) h * 0.37f else h * 0.365f

                    val playerCenters = players.mapIndexed { idx, p ->
                        val angle = -PI / 2.0 + (2.0 * PI * idx / n)
                        p.id to Offset(
                            x = cx + (rx * cos(angle)).toFloat(),
                            y = cy + (ry * sin(angle)).toFloat()
                        )
                    }.toMap()

                    // Central Vault Door
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        VaultDoorCenter(
                            wheelBmp = wheelBmp,
                            greenLocksFound = state.greenLocksFound,
                            totalGreenLocks = state.totalGreenLocks,
                            alarmTriggered = alarmTriggered
                        )
                    }

                    // Laser beam during HACK_SUSPENSE
                    val hack = state.hackEvent
                    if (state.phase == CassePhase.HACK_SUSPENSE && hack != null) {
                        val from = playerCenters[hack.attackerId]
                        val to = playerCenters[hack.targetId]
                        if (from != null && to != null) {
                            val laserColor = when (hack.resultType) {
                                CasseCardType.RED_ALARM -> AlarmRed
                                CasseCardType.FALSE_WIRE -> Color(0xFF90A4AE)
                                else -> NeonEmerald
                            }
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                drawLine(
                                    color = laserColor.copy(alpha = 0.32f),
                                    start = from,
                                    end = to,
                                    strokeWidth = 16f,
                                    cap = StrokeCap.Round
                                )
                                drawLine(
                                    color = laserColor,
                                    start = from,
                                    end = to,
                                    strokeWidth = 5f,
                                    cap = StrokeCap.Round
                                )
                            }
                        }
                    }

                    // Centered Player Seats around Ellipse (fixed single-row terminals = zero vertical growth)
                    Layout(
                        modifier = Modifier.fillMaxSize(),
                        content = {
                            val compact = n >= 7
                            players.forEach { p ->
                                CassePlayerNode(
                                    player = p,
                                    compact = compact,
                                    isTargeted = state.phase == CassePhase.HACK_SUSPENSE && state.hackEvent?.targetId == p.id,
                                    decryptorBmp = decryptorBmp,
                                    pulseAlpha = pulseAlpha,
                                    cardBackBmp = cardBackBmp,
                                    cardBmpResolver = ::cardBmpFor
                                )
                            }
                        }
                    ) { measurables, constraints ->
                        val placeables = measurables.map { it.measure(constraints.copy(minWidth = 0, minHeight = 0)) }
                        layout(constraints.maxWidth, constraints.maxHeight) {
                            placeables.forEachIndexed { idx, placeable ->
                                val center = playerCenters[players[idx].id] ?: Offset(cx, cy)
                                val px = (center.x - placeable.width / 2f).roundToInt().coerceIn(0, (constraints.maxWidth - placeable.width).coerceAtLeast(0))
                                val py = (center.y - placeable.height / 2f).roundToInt().coerceIn(0, (constraints.maxHeight - placeable.height).coerceAtLeast(0))
                                placeable.placeRelative(px, py)
                            }
                        }
                    }

                    // Central Hack Suspense & Result Intercept Modal (dimmed arena prevents overlapping seat text)
                    if (state.phase == CassePhase.HACK_SUSPENSE && hack != null) {
                        CasseHackSuspenseModal(
                            hack = hack,
                            players = players,
                            cardBackBmp = cardBackBmp,
                            cardBmpResolver = ::cardBmpFor
                        )
                    }

                    // Round End Banner
                    if (state.phase == CassePhase.ROUND_END) {
                        CasseRoundEndBanner(round = state.round)
                    }
                }
            }
        }

        // Alarm strobe & red laser grid overlay
        if (alarmTriggered) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRect(color = AlarmRed.copy(alpha = strobeAlpha))
                val step = 120f
                var x = 0f
                while (x < size.width) {
                    drawLine(
                        color = AlarmRed.copy(alpha = 0.25f),
                        start = Offset(x, 0f),
                        end = Offset(x, size.height),
                        strokeWidth = 2f
                    )
                    x += step
                }
            }
        }

        if (state.phase == CassePhase.GAME_OVER) {
            CasseGameOverOverlay(
                state = state,
                badgeBraqueursBmp = badgeBraqueursBmp,
                badgeTaupesBmp = badgeTaupesBmp,
                cardBmpResolver = ::cardBmpFor
            )
        } else if (state.isPaused) {
            CassePauseOverlay(state = state)
        }
    }
}

@Composable
private fun CasseTopHud(state: CasseStatePayload) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(14.dp, RoundedCornerShape(16.dp), ambientColor = GoldCasino, spotColor = GoldCasino)
            .clip(RoundedCornerShape(16.dp))
            .background(Brush.verticalGradient(listOf(Color(0xEE18213A), Color(0xF5090E1B))))
            .border(1.8.dp, Brush.linearGradient(listOf(GoldBright, GoldCasino, Color(0xFF9E7B23))), RoundedCornerShape(16.dp))
            .padding(horizontal = 20.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "CASSE ",
                    color = Color(0xFFFFFBF2),
                    fontSize = 22.sp,
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 2.sp
                )
                Text(
                    text = "ROYAL",
                    color = GoldBright,
                    fontSize = 22.sp,
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 2.sp
                )
            }
            Spacer(Modifier.width(14.dp))
            HudPill(
                label = "MANCHE ${state.round}/${state.maxRounds}",
                borderColor = GoldCasino
            )
            Spacer(Modifier.width(10.dp))
            HudPill(
                label = "TOURS : ${state.turnsRemainingInRound}",
                borderColor = Color(0xFF4FC3F7)
            )
        }

        val phaseText = when (state.phase) {
            CassePhase.OBSERVATION -> "OBSERVATION DES TERMINAUX : ${state.observationRemainingSec}s"
            CassePhase.ACTION -> {
                val holder = state.players.find { it.id == state.decryptorPlayerId }?.name ?: "Joueur"
                "DÉCRYPTEUR : $holder • ${state.actionRemainingSec}s"
            }
            CassePhase.HACK_SUSPENSE -> {
                val h = state.hackEvent
                if (h?.resultType != null) {
                    val atk = state.players.find { it.id == h.attackerId }?.name ?: "Joueur"
                    val tgt = state.players.find { it.id == h.targetId }?.name ?: "Cible"
                    "TERMINAL RÉVÉLÉ : $atk ➔ $tgt"
                } else {
                    "PIRATAGE DU TERMINAL..."
                }
            }
            CassePhase.ROUND_END -> "FIN DE MANCHE — REMÉLANGE"
            CassePhase.GAME_OVER -> state.winnerTitle ?: "FIN DU BRAQUAGE"
        }

        Text(
            text = phaseText,
            color = if (state.phase == CassePhase.OBSERVATION || state.phase == CassePhase.ROUND_END) GoldBright else NeonEmerald,
            fontSize = 15.5.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 12.dp)
        )

        HudPill(
            label = "VERROUS : ${state.greenLocksFound}/${state.totalGreenLocks}",
            borderColor = NeonEmerald,
            textColor = NeonEmerald
        )
    }
}

@Composable
private fun HudPill(
    label: String,
    borderColor: Color,
    textColor: Color = Color.White
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xBB0A0F1C))
            .border(1.dp, borderColor.copy(alpha = 0.8f), RoundedCornerShape(10.dp))
            .padding(horizontal = 11.dp, vertical = 5.dp)
    ) {
        Text(
            text = label,
            color = textColor,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun VaultDoorCenter(
    wheelBmp: ImageBitmap?,
    greenLocksFound: Int,
    totalGreenLocks: Int,
    alarmTriggered: Boolean
) {
    val wheelAngle by animateFloatAsState(
        targetValue = greenLocksFound * 45f,
        animationSpec = tween(700),
        label = "vaultWheel"
    )

    Box(
        modifier = Modifier.size(182.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val radius = size.minDimension / 2f - 14f
            val center = Offset(size.width / 2f, size.height / 2f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF232C44), Color(0xFF0A0E17)),
                    center = center,
                    radius = radius
                ),
                radius = radius,
                center = center
            )
            // Outer brass bevel + inner dark hairline
            drawCircle(
                color = if (alarmTriggered) AlarmRed.copy(alpha = 0.45f) else GoldCasino.copy(alpha = 0.35f),
                radius = radius + 2f,
                center = center,
                style = Stroke(width = 8f)
            )
            drawCircle(
                color = if (alarmTriggered) AlarmRed else GoldBright,
                radius = radius,
                center = center,
                style = Stroke(width = 3.5f)
            )
            val lockCount = totalGreenLocks.coerceAtLeast(1)
            for (i in 0 until lockCount) {
                val a = -PI / 2.0 + (2.0 * PI * i / lockCount)
                val bx = center.x + ((radius + 5f) * cos(a)).toFloat()
                val by = center.y + ((radius + 5f) * sin(a)).toFloat()
                val unlocked = i < greenLocksFound
                val boltColor = when {
                    alarmTriggered -> AlarmRed
                    unlocked -> NeonEmerald
                    else -> Color(0xFF37474F)
                }
                val bezel = Offset(bx, by)
                drawCircle(color = Color(0xFF0A0E18), radius = 12f, center = bezel)
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(Color.White.copy(alpha = if (unlocked) 0.95f else 0.35f), boltColor),
                        center = Offset(bx - 2f, by - 2f),
                        radius = 10f
                    ),
                    radius = 9f,
                    center = bezel
                )
                drawCircle(
                    color = if (unlocked) NeonEmerald else GoldCasino.copy(alpha = 0.7f),
                    radius = 10.5f,
                    center = bezel,
                    style = Stroke(width = 1.8f)
                )
            }
        }

        if (wheelBmp != null) {
            Image(
                bitmap = wheelBmp,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(138.dp)
                    .graphicsLayer { rotationZ = wheelAngle }
                    .clip(CircleShape)
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .shadow(10.dp, CircleShape, ambientColor = if (alarmTriggered) AlarmRed else NeonEmerald, spotColor = if (alarmTriggered) AlarmRed else NeonEmerald)
                .clip(CircleShape)
                .background(Brush.radialGradient(listOf(Color(0xF0111A2E), Color(0xF5050811))))
                .border(2.dp, if (alarmTriggered) AlarmRed else GoldBright, CircleShape)
                .padding(horizontal = 13.dp, vertical = 8.dp)
        ) {
            Text(
                text = "$greenLocksFound/$totalGreenLocks",
                color = if (alarmTriggered) AlarmRed else NeonEmerald,
                fontSize = 19.sp,
                fontWeight = FontWeight.Black
            )
            Text(
                text = "VERROUS",
                color = GoldBright,
                fontSize = 7.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            )
        }
    }
}

@Composable
private fun CassePlayerNode(
    player: CassePlayerView,
    compact: Boolean,
    isTargeted: Boolean,
    decryptorBmp: ImageBitmap?,
    pulseAlpha: Float,
    cardBackBmp: ImageBitmap?,
    cardBmpResolver: (CasseCardType?, Int) -> ImageBitmap?
) {
    val nodeW = if (compact) 232.dp else 258.dp
    val borderColor = when {
        !player.connected -> Color(0xFFFFB300)
        isTargeted -> AlarmRed
        player.hasDecryptor -> NeonEmerald.copy(alpha = pulseAlpha)
        else -> Color(0x99D4AF37)
    }

    Column(
        modifier = Modifier
            .width(nodeW)
            .shadow(if (player.hasDecryptor || !player.connected) 18.dp else 10.dp, RoundedCornerShape(16.dp), ambientColor = borderColor, spotColor = borderColor)
            .clip(RoundedCornerShape(16.dp))
            .background(Brush.verticalGradient(listOf(Color(0xCC161F38), Color(0xDC080D1B))))
            .border(
                width = if (player.hasDecryptor || isTargeted || !player.connected) 2.5.dp else 1.5.dp,
                color = borderColor,
                shape = RoundedCornerShape(16.dp)
            )
            .padding(4.dp)
            .clip(RoundedCornerShape(12.dp))
            .border(0.8.dp, Color(0x4DFFE082), RoundedCornerShape(12.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            PlayerToken(
                player = Player(
                    id = player.id,
                    name = player.name,
                    color = player.color,
                    avatar = player.avatar.ifBlank { "avatar_1" },
                    selfieBase64 = player.selfieBase64
                ),
                size = if (compact) 34.dp else 38.dp,
                borderWidth = 2.dp
            )
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = player.name,
                    color = Color.White,
                    fontSize = if (compact) 13.5.sp else 15.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!player.connected) {
                    Text(
                        text = "HORS LIGNE",
                        color = Color(0xFFFFB74D),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                } else if (player.hasDecryptor) {
                    Text(
                        text = "DÉCRYPTEUR",
                        color = NeonEmerald,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
            if (player.hasDecryptor && decryptorBmp != null) {
                Spacer(Modifier.width(6.dp))
                Image(
                    bitmap = decryptorBmp,
                    contentDescription = "Décrypteur",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(if (compact) 32.dp else 38.dp)
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        // Unified single-row terminals (unrevealed face-down backs + inline revealed cards = constant box height)
        val backW = if (compact) 30.dp else 34.dp
        val backH = if (compact) 43.dp else 49.dp
        Row(
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            for (i in 0 until player.unrevealedCount) {
                Box(
                    modifier = Modifier
                        .size(width = backW, height = backH)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xFF0E1526))
                        .border(1.dp, GoldCasino.copy(alpha = 0.78f), RoundedCornerShape(6.dp))
                ) {
                    if (cardBackBmp != null) {
                        Image(
                            bitmap = cardBackBmp,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
            player.revealedCards.forEachIndexed { rIdx, cardType ->
                val variant = player.revealedVariants.getOrElse(rIdx) { rIdx }
                val accent = when (cardType) {
                    CasseCardType.GREEN_LOCK -> NeonEmerald
                    CasseCardType.FALSE_WIRE -> Color(0xFF90A4AE)
                    CasseCardType.RED_ALARM -> AlarmRed
                }
                val cardBmp = cardBmpResolver(cardType, variant)
                Box(
                    modifier = Modifier
                        .size(width = backW, height = backH)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xFF0B111E))
                        .border(1.6.dp, accent, RoundedCornerShape(6.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    if (cardBmp != null) {
                        Image(
                            bitmap = cardBmp,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CasseHackSuspenseModal(
    hack: CasseHackEvent,
    players: List<CassePlayerView>,
    cardBackBmp: ImageBitmap?,
    cardBmpResolver: (CasseCardType?, Int) -> ImageBitmap?
) {
    val attacker = players.find { it.id == hack.attackerId }?.name ?: "Joueur"
    val target = players.find { it.id == hack.targetId }?.name ?: "Cible"
    val revealed = hack.resultType
    val borderColor = when (revealed) {
        CasseCardType.GREEN_LOCK -> NeonEmerald
        CasseCardType.RED_ALARM -> AlarmRed
        CasseCardType.FALSE_WIRE -> Color(0xFF90A4AE)
        null -> GoldBright
    }
    val subtitle = when (revealed) {
        CasseCardType.GREEN_LOCK -> "VERROU VERT DÉBLOQUÉ !"
        CasseCardType.RED_ALARM -> "ALARME ROUGE DÉCLENCHÉE !"
        CasseCardType.FALSE_WIRE -> "LEURRE NEUTRALISÉ"
        null -> "DÉCRYPTAGE DU TERMINAL..."
    }
    val art = if (revealed != null) cardBmpResolver(revealed, hack.resultVariant) else cardBackBmp

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xEA04060E)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .width(308.dp)
                .shadow(34.dp, RoundedCornerShape(22.dp), ambientColor = borderColor, spotColor = borderColor)
                .clip(RoundedCornerShape(22.dp))
                .background(Brush.verticalGradient(listOf(Color(0xF017213A), Color(0xF5090E1B))))
                .border(2.5.dp, borderColor, RoundedCornerShape(22.dp))
                .padding(7.dp)
                .clip(RoundedCornerShape(16.dp))
                .border(1.2.dp, GoldBright.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
                .padding(horizontal = 18.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(borderColor.copy(alpha = 0.14f))
                    .border(1.dp, borderColor.copy(alpha = 0.65f), RoundedCornerShape(999.dp))
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "$attacker ➔ $target",
                    color = GoldBright,
                    fontSize = 14.5.sp,
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Black,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .size(width = 160.dp, height = 236.dp)
                    .shadow(22.dp, RoundedCornerShape(14.dp), ambientColor = borderColor, spotColor = borderColor)
                    .clip(RoundedCornerShape(14.dp))
                    .border(2.5.dp, borderColor, RoundedCornerShape(14.dp))
                    .padding(3.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .border(1.dp, GoldBright.copy(alpha = 0.7f), RoundedCornerShape(11.dp))
                    .background(Color(0xFF060A14))
            ) {
                if (art != null) {
                    Image(
                        bitmap = art,
                        contentDescription = subtitle,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = subtitle,
                color = borderColor,
                fontSize = 17.5.sp,
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Black,
                letterSpacing = 0.8.sp,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun CasseRoundEndBanner(round: Int) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xEA04060E)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .width(460.dp)
                .shadow(28.dp, RoundedCornerShape(22.dp), ambientColor = GoldBright, spotColor = GoldBright)
                .clip(RoundedCornerShape(22.dp))
                .background(Brush.verticalGradient(listOf(Color(0xF017213A), Color(0xF5090E1B))))
                .border(2.4.dp, GoldBright, RoundedCornerShape(22.dp))
                .padding(8.dp)
                .clip(RoundedCornerShape(15.dp))
                .border(1.2.dp, GoldCasino.copy(alpha = 0.6f), RoundedCornerShape(15.dp))
                .padding(horizontal = 26.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "TRANSITION DE MANCHE",
                color = GoldCasino,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 2.sp
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "FIN DE LA MANCHE $round",
                color = GoldBright,
                fontSize = 24.sp,
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Black,
                letterSpacing = 1.5.sp
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Récupération des câbles restants et mélange des\u00A0terminaux…",
                color = Color(0xFFE2E8F0),
                fontSize = 14.5.sp,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun CassePauseOverlay(state: CasseStatePayload) {
    val discPlayers = state.players.filter { it.name in state.disconnectedPlayers }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xBE04060F)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .width(560.dp)
                .shadow(28.dp, RoundedCornerShape(24.dp), ambientColor = GoldBright, spotColor = GoldBright)
                .clip(RoundedCornerShape(24.dp))
                .background(Brush.verticalGradient(listOf(Color(0xF2151E38), Color(0xF70A0E1B))))
                .border(2.2.dp, GoldBright, RoundedCornerShape(24.dp))
                .padding(9.dp)
                .clip(RoundedCornerShape(17.dp))
                .border(1.2.dp, GoldCasino.copy(alpha = 0.6f), RoundedCornerShape(17.dp))
                .padding(horizontal = 28.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "BRAQUAGE EN PAUSE",
                color = GoldBright,
                fontSize = 14.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 2.sp
            )
            Spacer(Modifier.height(14.dp))
            if (discPlayers.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    discPlayers.forEach { p ->
                        PlayerToken(
                            player = Player(p.id, p.name, p.color, p.avatar.ifBlank { "avatar_1" }, p.selfieBase64),
                            size = 56.dp,
                            borderWidth = 2.5.dp
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
            val offVerb = if (state.disconnectedPlayers.size > 1) "sont hors ligne" else "est hors ligne"
            Text(
                text = "${state.disconnectedPlayers.joinToString(", ")} $offVerb",
                color = Color.White,
                fontSize = 22.sp,
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Black,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Reconnecte le téléphone ou appuie sur « Reprendre sans attendre » depuis le téléphone de\u00A0l'hôte.",
                color = Color(0xFFCBD5E1),
                fontSize = 14.5.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun CasseGameOverOverlay(
    state: CasseStatePayload,
    badgeBraqueursBmp: ImageBitmap?,
    badgeTaupesBmp: ImageBitmap?,
    cardBmpResolver: (CasseCardType?, Int) -> ImageBitmap?
) {
    val isBraqueursWin = state.winnerCamp == "BRAQUEURS"
    val accent = if (isBraqueursWin) NeonEmerald else AlarmRed
    val emblemBmp = if (isBraqueursWin) badgeBraqueursBmp else badgeTaupesBmp

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xC404060E))
            .padding(vertical = 26.dp, horizontal = 32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .width(860.dp)
                .shadow(32.dp, RoundedCornerShape(24.dp), ambientColor = GoldCasino, spotColor = GoldCasino)
                .clip(RoundedCornerShape(24.dp))
                .background(Brush.verticalGradient(listOf(Color(0xF2151E38), Color(0xF7090E1B))))
                .border(2.4.dp, accent, RoundedCornerShape(24.dp))
                .padding(8.dp)
                .clip(RoundedCornerShape(18.dp))
                .border(1.4.dp, GoldBright.copy(alpha = 0.78f), RoundedCornerShape(18.dp))
                .padding(horizontal = 24.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (emblemBmp != null) {
                Image(
                    bitmap = emblemBmp,
                    contentDescription = state.winnerCamp,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(48.dp)
                )
                Spacer(Modifier.height(4.dp))
            }
            Text(
                text = if (isBraqueursWin) "VICTOIRE DES BRAQUEURS" else "VICTOIRE DES TAUPES",
                color = accent,
                fontSize = 24.sp,
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Black,
                letterSpacing = 2.sp,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(4.dp))
            HudPill(
                label = "MANCHE ${state.round}/${state.maxRounds} • VERROUS ${state.greenLocksFound}/${state.totalGreenLocks}",
                borderColor = accent,
                textColor = GoldBright
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = state.winnerTitle ?: "",
                color = GoldBright,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = state.winnerReason ?: "",
                color = Color(0xFFD0D8E8),
                fontSize = 15.5.sp,
                textAlign = TextAlign.Center
            )

            if (!state.aperoGage.isNullOrBlank()) {
                Spacer(Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Brush.horizontalGradient(listOf(Color(0xFF1B1508), Color(0xFF2B200B), Color(0xFF1B1508))))
                        .border(1.5.dp, Brush.horizontalGradient(listOf(GoldCasino, GoldBright, GoldCasino)), RoundedCornerShape(12.dp))
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "MODE APÉRO : ${state.aperoGage}",
                        color = GoldBright,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        textAlign = TextAlign.Center
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
            Text(
                text = "RÉVÉLATION DES RÔLES & TERMINAUX",
                color = GoldCasino,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.5.sp
            )
            Spacer(Modifier.height(5.dp))

            val perRow = when {
                state.players.size <= 4 -> 2
                state.players.size <= 6 -> 3
                else -> 4
            }
            val rows = state.players.chunked(perRow)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                rows.forEach { rowPlayers ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        rowPlayers.forEach { p ->
                            val isTaupe = p.role == CasseRole.TAUPE
                            val roleAccent = if (isTaupe) AlarmRed else NeonEmerald
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Brush.verticalGradient(listOf(Color(0xFF18223A), Color(0xFF0E1424))))
                                    .border(1.4.dp, roleAccent.copy(alpha = 0.85f), RoundedCornerShape(12.dp))
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    PlayerToken(
                                        player = Player(p.id, p.name, p.color, p.avatar.ifBlank { "avatar_1" }, p.selfieBase64),
                                        size = 24.dp,
                                        borderWidth = 1.6.dp
                                    )
                                    Spacer(Modifier.width(7.dp))
                                    Text(
                                        text = p.name,
                                        color = Color.White,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(roleAccent.copy(alpha = 0.16f))
                                            .border(1.dp, roleAccent.copy(alpha = 0.65f), RoundedCornerShape(999.dp))
                                            .padding(horizontal = 7.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = if (isTaupe) "TAUPE" else "BRAQUEUR",
                                            color = roleAccent,
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                                if (p.terminals.isNotEmpty()) {
                                    Spacer(Modifier.height(5.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                        p.terminals.forEach { c ->
                                            val bmp = cardBmpResolver(c.type, c.variant)
                                            Box(
                                                modifier = Modifier
                                                    .size(width = 27.dp, height = 40.dp)
                                                    .clip(RoundedCornerShape(4.dp))
                                                    .background(Color(0xFF0A0F1D))
                                                    .border(
                                                        if (c.revealed) 1.5.dp else 1.dp,
                                                        when (c.type) {
                                                            CasseCardType.GREEN_LOCK -> NeonEmerald
                                                            CasseCardType.RED_ALARM -> AlarmRed
                                                            else -> Color(0xFF90A4AE)
                                                        },
                                                        RoundedCornerShape(4.dp)
                                                    )
                                            ) {
                                                if (bmp != null) {
                                                    Image(
                                                        bitmap = bmp,
                                                        contentDescription = null,
                                                        contentScale = ContentScale.Fit,
                                                        modifier = Modifier.fillMaxSize()
                                                    )
                                                }
                                                if (c.revealed) {
                                                    Box(
                                                        modifier = Modifier
                                                            .fillMaxSize()
                                                            .background(Color(0x66050810))
                                                    )
                                                    Box(
                                                        modifier = Modifier
                                                            .align(Alignment.TopEnd)
                                                            .padding(1.5.dp)
                                                            .clip(RoundedCornerShape(3.dp))
                                                            .background(Color(0xE6050912))
                                                            .border(0.7.dp, GoldBright, RoundedCornerShape(3.dp))
                                                            .padding(horizontal = 2.dp),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Text("✓", color = GoldBright, fontSize = 7.sp, fontWeight = FontWeight.Black)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        repeat((perRow - rowPlayers.size).coerceAtLeast(0)) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = "L'hôte peut relancer ou revenir au salon depuis son téléphone.",
                color = Color(0xFF94A3B8),
                fontSize = 12.sp,
                textAlign = TextAlign.Center
            )
        }
    }
}
