package com.partytv.app.ui

import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.partytv.app.games.undercover.UndercoverPhase
import com.partytv.app.games.undercover.UndercoverPlayerView
import com.partytv.app.games.undercover.UndercoverRole
import com.partytv.app.games.undercover.UndercoverStatePayload

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UndercoverTvScreen(state: UndercoverStatePayload?) {
    val bgBmp = rememberAssetImage("tv/tex/uc_noir_stage_bg.jpg", 1920, 1080)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF070605))
    ) {
        if (bgBmp != null) {
            Image(
                bitmap = bgBmp,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        Box(modifier = Modifier.fillMaxSize().background(Color(0x660A0806)))
        if (state == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "UNDERCOVER — Chargement du dossier...",
                    color = Color(0xFFE5C47A),
                    fontSize = 24.sp,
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
            UndercoverHud(state = state)

            Spacer(Modifier.height(12.dp))

            // Investigation Board (3 to 12 agents)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                val compact = state.players.size > 4
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(if (compact) 16.dp else 20.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(if (compact) 14.dp else 18.dp, Alignment.CenterVertically),
                    maxItemsInEachRow = when {
                        state.players.size <= 4 -> 4
                        state.players.size <= 6 -> 3
                        state.players.size <= 8 -> 4
                        else -> 6
                    }
                ) {
                    state.players.forEachIndexed { idx, p ->
                        val isSpeaker = state.phase == UndercoverPhase.CLUE_TURN && state.activeSpeakerId == p.id
                        AgentDossierCard(
                            player = p,
                            dossierNumber = idx + 1,
                            phase = state.phase,
                            isSpeaker = isSpeaker,
                            showWaxReady = state.phase == UndercoverPhase.BRIEFING && p.ready,
                            tiltDeg = if (idx % 2 == 0) -1.2f else 1.2f,
                            compact = compact
                        )
                    }
                }
            }
        }

        // Overlays
        when (state.phase) {
            UndercoverPhase.ELIMINATION_REVEAL -> EliminationOverlay(state)
            UndercoverPhase.MR_WHITE_GUESS -> MrWhiteOverlay(state)
            UndercoverPhase.GAME_OVER -> UndercoverGameOverOverlay(state)
            else -> Unit
        }
    }
}

@Composable
private fun UndercoverHud(state: UndercoverStatePayload) {
    val pct by animateFloatAsState(
        targetValue = if (state.phaseMaxSec > 0) (state.phaseTimerSec.toFloat() / state.phaseMaxSec).coerceIn(0f, 1f) else 1f,
        animationSpec = tween(250),
        label = "ucTimer"
    )
    val aliveCount = state.players.count { it.alive }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Brush.verticalGradient(listOf(Color(0xEE181410), Color(0xDD0D0B09))))
            .border(1.dp, Color(0x66E5C47A), RoundedCornerShape(16.dp))
            .padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = buildAnnotatedString {
                    withStyle(SpanStyle(color = Color.White)) { append("UNDER") }
                    withStyle(SpanStyle(color = Color(0xFFE5C47A))) { append("COVER") }
                },
                fontSize = 26.sp,
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Black,
                letterSpacing = 1.5.sp
            )
            Spacer(Modifier.width(12.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Color(0x33E5C47A))
                    .border(1.dp, Color(0x88E5C47A), RoundedCornerShape(50))
                    .padding(horizontal = 12.dp, vertical = 5.dp)
            ) {
                Text(
                    text = "MISSION #${state.missionNumber} • TOUR ${state.roundNumber}",
                    color = Color(0xFFE5C47A),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f).padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = state.statusBanner,
                color = Color(0xFFF6EFE2),
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.75f)
                    .height(6.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color(0x26FFFFFF))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(pct)
                        .height(6.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color(0xFFE5C47A))
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatPill(label = "EN VIE", value = aliveCount.toString(), danger = false)
            StatPill(label = "INTRUS", value = state.aliveIntrudersEst.toString(), danger = true)
        }
    }
}

@Composable
private fun StatPill(label: String, value: String, danger: Boolean) {
    val border = if (danger) Color(0x88E5534B) else Color(0x55E5C47A)
    val accent = if (danger) Color(0xFFFF7B72) else Color(0xFFE5C47A)
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xAA171411))
            .border(1.dp, border, RoundedCornerShape(10.dp))
            .padding(horizontal = 12.dp, vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(text = label, color = Color(0xFFA89F91), fontSize = 9.sp, fontWeight = FontWeight.Bold)
        Text(text = value, color = accent, fontSize = 16.sp, fontWeight = FontWeight.Black)
    }
}

@Composable
private fun AgentDossierCard(
    player: UndercoverPlayerView,
    dossierNumber: Int,
    phase: UndercoverPhase,
    isSpeaker: Boolean,
    showWaxReady: Boolean,
    tiltDeg: Float,
    compact: Boolean
) {
    val avatarKey = if (player.avatar.startsWith("avatar_")) player.avatar else "avatar_1"
    val assetBmp = rememberAssetImage("tv/tex/$avatarKey.jpg", 128, 128)
    val selfieBmp = rememberSelfieImage(player.selfieBase64)
    val waxBmp = if (showWaxReady) rememberAssetImage("tv/tex/uc_wax_seal.png", 96, 96) else null

    val dossierBmp = rememberAssetImage("tv/tex/uc_card_dossier.jpg", 320, 384)
    val cardW = if (compact) 178.dp else 204.dp
    val cardH = if (compact) 196.dp else 222.dp

    Box(
        modifier = Modifier
            .width(cardW)
            .height(cardH)
            .graphicsLayer { rotationZ = tiltDeg }
            .alpha(if (player.alive) 1f else 0.55f)
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFFC4A878))
            .border(
                width = if (isSpeaker) 2.5.dp else 1.5.dp,
                color = if (isSpeaker) Color(0xFFE5C47A) else Color(0x88E5C47A),
                shape = RoundedCornerShape(14.dp)
            )
    ) {
        if (dossierBmp != null) {
            val tintAlpha = 0.06f + ((dossierNumber % 3) * 0.05f)
            Image(
                bitmap = dossierBmp,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = if (dossierNumber % 2 == 0) -1f else 1f
                        scaleY = if (dossierNumber % 3 == 0) -1f else 1f
                    }
            )
            Box(modifier = Modifier.fillMaxSize().background(Color(0xFF1C1208).copy(alpha = tintAlpha)))
        }
        Box(modifier = Modifier.fillMaxSize().padding(10.dp)) {
            Text(
                text = "N°%02d".format(dossierNumber),
                color = Color(0xBB3B2816),
                fontSize = 9.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.TopStart)
            )
            // 3D Gold Thumbtack
            androidx.compose.foundation.Canvas(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .size(16.dp)
            ) {
                drawCircle(color = Color(0x55000000), radius = 6.dp.toPx(), center = Offset(center.x, center.y + 2.dp.toPx()))
                drawCircle(
                    brush = Brush.radialGradient(listOf(Color(0xFFFFF3B0), Color(0xFFD4A853), Color(0xFF7A5612))),
                    radius = 6.dp.toPx()
                )
            }
            Column(
                modifier = Modifier.fillMaxSize().padding(top = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
            if (isSpeaker) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color(0xFFE5C47A))
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "EN DÉPOSITION",
                        color = Color(0xFF1A140B),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Black
                    )
                }
                Spacer(Modifier.height(4.dp))
            }

            Box(
                modifier = Modifier
                    .size(if (compact) 70.dp else 84.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xFFF5EFE4))
                    .padding(4.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .border(1.5.dp, Color(player.color.hex).copy(alpha = 0.72f), RoundedCornerShape(4.dp))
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

            Spacer(Modifier.height(6.dp))
            Text(
                text = player.name,
                color = Color(0xFF1E140B),
                fontSize = if (compact) 15.sp else 17.sp,
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Black,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(4.dp))

            if (player.clues.isNotEmpty()) {
                player.clues.takeLast(2).forEach { clue ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Brush.horizontalGradient(listOf(Color(0xFF1E1711), Color(0xFF120D09))))
                            .border(1.2.dp, Color(0xFFE5C47A), RoundedCornerShape(6.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = clue,
                            color = Color(0xFFFFF4D6),
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Black,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            } else {
                val statusText = when {
                    !player.alive -> "ÉLIMINÉ(E)"
                    phase == UndercoverPhase.BRIEFING && player.ready -> "DOSSIER PRÊT"
                    phase == UndercoverPhase.BRIEFING -> "EN LECTURE..."
                    else -> "EN ATTENTE D'INDICE"
                }
                val statusColor = if (phase == UndercoverPhase.BRIEFING && player.ready) Color(0xFF1B5E20) else Color(0xFF4E342E)
                Box(
                    modifier = Modifier
                        .graphicsLayer { rotationZ = -2.0f }
                        .border(1.5.dp, statusColor.copy(alpha = 0.8f), RoundedCornerShape(2.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = statusText,
                        color = statusColor,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.ExtraBold,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
        }

        if (waxBmp != null) {
            Image(
                bitmap = waxBmp,
                contentDescription = "Prêt",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .size(28.dp)
                    .shadow(6.dp, CircleShape)
                    .clip(CircleShape)
                    .graphicsLayer { scaleX = 1.28f; scaleY = 1.28f }
            )
        }

        if (player.votesReceived > 0) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xFFC81D25))
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            ) {
                Text(
                    text = "${player.votesReceived} vote${if (player.votesReceived > 1) "s" else ""}",
                    color = Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Black
                )
            }
        }

        if (!player.alive && player.revealedRole != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = if (compact) 46.dp else 54.dp)
                    .graphicsLayer { rotationZ = -10f }
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xEB120E0B))
                    .border(2.dp, roleColor(player.revealedRole), RoundedCornerShape(6.dp))
                    .padding(horizontal = 10.dp, vertical = 3.dp)
            ) {
                Text(
                    text = roleLabel(player.revealedRole),
                    color = roleColor(player.revealedRole),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Black
                )
            }
        }
    }
}

@Composable
private fun EliminationOverlay(state: UndercoverStatePayload) {
    val elim = state.players.firstOrNull { it.id == state.eliminatedPlayerId }
    val role = state.eliminatedRole ?: UndercoverRole.CIVIL
    val badgeBmp = rememberAssetImage(roleBadgeAsset(role), 192, 192)
    val avatarKey = if (elim?.avatar?.startsWith("avatar_") == true) elim.avatar else "avatar_1"
    val avBmp = rememberSelfieImage(elim?.selfieBase64) ?: rememberAssetImage("tv/tex/$avatarKey.jpg", 192, 192)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xD9080706)),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(24.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFF2B2219), Color(0xFF15110D), Color(0xFF0C0907))))
                .border(
                    2.2.dp,
                    Brush.linearGradient(listOf(Color(0xFFFFF3B0), Color(0xFFD4A853), Color(0xFF8A6218))),
                    RoundedCornerShape(24.dp)
                )
                .padding(8.dp)
        ) {
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(18.dp))
                    .border(1.dp, Color(0x44E5C47A), RoundedCornerShape(18.dp))
                    .padding(horizontal = 36.dp, vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "DOSSIER DÉCLASSIFIÉ",
                    color = Color(0xFFE5C47A),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 2.sp
                )
                Spacer(Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    if (avBmp != null) {
                        Image(
                            bitmap = avBmp,
                            contentDescription = elim?.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(92.dp)
                                .clip(CircleShape)
                                .border(3.dp, Color(0xFFE5C47A), CircleShape)
                        )
                    }
                    if (badgeBmp != null) {
                        Box(
                            modifier = Modifier
                                .size(90.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF0B0B0B))
                                .border(
                                    2.5.dp,
                                    Brush.linearGradient(listOf(Color(0xFFFFF3B0), Color(0xFFD4A853), Color(0xFF8A6218))),
                                    CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                bitmap = badgeBmp,
                                contentDescription = roleLabel(role),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize().clip(CircleShape).graphicsLayer { scaleX = 1.24f; scaleY = 1.24f }
                            )
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    text = elim?.name ?: "Agent",
                    color = Color.White,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Black
                )
                Spacer(Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(roleColor(role).copy(alpha = 0.16f))
                        .border(2.dp, roleColor(role), RoundedCornerShape(8.dp))
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = roleLabel(role),
                        color = roleColor(role),
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Black
                    )
                }
            }
        }
    }
}

@Composable
private fun MrWhiteOverlay(state: UndercoverStatePayload) {
    val mw = state.players.firstOrNull { it.id == state.eliminatedPlayerId }
    val badgeBmp = rememberAssetImage("tv/tex/uc_badge_mrwhite.png", 192, 192)
    val pct = if (state.phaseMaxSec > 0) (state.phaseTimerSec.toFloat() / state.phaseMaxSec).coerceIn(0f, 1f) else 1f
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xD9080706)),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(24.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFF2B1C1B), Color(0xFF16100D), Color(0xFF0C0907))))
                .border(
                    2.2.dp,
                    Brush.linearGradient(listOf(Color(0xFFFF8A80), Color(0xFFE5534B), Color(0xFFE5C47A))),
                    RoundedCornerShape(24.dp)
                )
                .padding(8.dp)
        ) {
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(18.dp))
                    .border(1.dp, Color(0x44FF7B72), RoundedCornerShape(18.dp))
                    .padding(horizontal = 36.dp, vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color(0x33FF5349))
                        .border(1.dp, Color(0x88FF7B72), RoundedCornerShape(50))
                        .padding(horizontal = 14.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "ALERTE INTERCEPTION",
                        color = Color(0xFFFF8A80),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 2.sp
                    )
                }
                Spacer(Modifier.height(12.dp))
                if (badgeBmp != null) {
                    Box(
                        modifier = Modifier
                            .size(88.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF0B0B0B))
                            .border(
                                2.5.dp,
                                Brush.linearGradient(listOf(Color(0xFFFFF3B0), Color(0xFFD4A853), Color(0xFF8A6218))),
                                CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            bitmap = badgeBmp,
                            contentDescription = "Mr. White",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize().clip(CircleShape).graphicsLayer { scaleX = 1.24f; scaleY = 1.24f }
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = mw?.let { "${it.name} (Mr. White)" } ?: "Mr. White",
                    color = Color.White,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Black
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Dernière chance pour voler la victoire : devine le mot secret des Civils !",
                    color = Color(0xFFE5D9C5),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(14.dp))
                Box(modifier = Modifier.size(82.dp), contentAlignment = Alignment.Center) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val sw = 5.dp.toPx()
                        val pad = sw / 2f
                        val s = Size(size.width - sw, size.height - sw)
                        drawArc(Color(0x33FFFFFF), -90f, 360f, false, Offset(pad, pad), s, style = Stroke(sw))
                        drawArc(
                            brush = Brush.linearGradient(listOf(Color(0xFFE5C47A), Color(0xFFFF7B72))),
                            startAngle = -90f,
                            sweepAngle = 360f * pct,
                            useCenter = false,
                            topLeft = Offset(pad, pad),
                            size = s,
                            style = Stroke(sw, cap = StrokeCap.Round)
                        )
                    }
                    Text(
                        text = "${state.phaseTimerSec}s",
                        color = Color(0xFFFFF4D6),
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Black
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UndercoverGameOverOverlay(state: UndercoverStatePayload) {
    val camp = state.winnerCamp ?: "CIVILS"
    val badgeAsset = when (camp) {
        "UNDERCOVER" -> "tv/tex/uc_badge_undercover.png"
        "MR_WHITE" -> "tv/tex/uc_badge_mrwhite.png"
        else -> "tv/tex/uc_badge_civil.png"
    }
    val badgeBmp = rememberAssetImage(badgeAsset, 256, 256)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xE0080706)),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .padding(horizontal = 76.dp, vertical = 20.dp)
                .clip(RoundedCornerShape(26.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFF2B2219), Color(0xFF15110D), Color(0xFF0C0907))))
                .border(
                    2.2.dp,
                    Brush.linearGradient(listOf(Color(0xFFFFF3B0), Color(0xFFD4A853), Color(0xFF8A6218))),
                    RoundedCornerShape(26.dp)
                )
                .padding(8.dp)
        ) {
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .border(1.dp, Color(0x44E5C47A), RoundedCornerShape(20.dp))
                    .padding(horizontal = 32.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Brush.horizontalGradient(listOf(Color(0x44D4A853), Color(0x227A5612))))
                        .border(1.2.dp, Color(0xFFE5C47A), RoundedCornerShape(50))
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "RAPPORT FINAL DE MISSION",
                        color = Color(0xFFFFF3B0),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 2.sp
                    )
                }
                Spacer(Modifier.height(10.dp))
                if (badgeBmp != null) {
                    Box(
                        modifier = Modifier
                            .size(94.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF0B0B0B))
                            .border(
                                3.dp,
                                Brush.linearGradient(listOf(Color(0xFFFFF3B0), Color(0xFFD4A853), Color(0xFF8A6218))),
                                CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            bitmap = badgeBmp,
                            contentDescription = camp,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape)
                                .graphicsLayer { scaleX = 1.24f; scaleY = 1.24f }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = state.winnerTitle ?: "FIN DE MISSION",
                    color = Color(0xFFFFF4D6),
                    fontSize = 26.sp,
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Black,
                    textAlign = TextAlign.Center
                )
                if (state.statusBanner.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = state.statusBanner,
                        color = Color(0xFFD6CBB8),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center
                    )
                }
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    WordRevealBox(label = "MOT DES CIVILS", word = state.civilWordReveal ?: "—", accent = Color(0xFF4CAF50))
                    WordRevealBox(label = "MOT DE L'UNDERCOVER", word = state.undercoverWordReveal ?: "—", accent = Color(0xFFE5534B))
                }
                Spacer(Modifier.height(14.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    state.players.forEach { p ->
                        val r = p.revealedRole ?: UndercoverRole.CIVIL
                        val avatarKey = if (p.avatar.startsWith("avatar_")) p.avatar else "avatar_1"
                        val avBmp = rememberSelfieImage(p.selfieBase64) ?: rememberAssetImage("tv/tex/$avatarKey.jpg", 96, 96)
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(Brush.verticalGradient(listOf(Color(0xFF28221B), Color(0xFF17130F))))
                                .border(1.2.dp, roleColor(r), RoundedCornerShape(10.dp))
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (avBmp != null) {
                                Image(
                                    bitmap = avBmp,
                                    contentDescription = p.name,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(24.dp)
                                        .clip(CircleShape)
                                        .border(1.dp, roleColor(r), CircleShape)
                                )
                            }
                            Text(
                                text = "${p.name} • ${roleLabel(r)}",
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WordRevealBox(label: String, word: String, accent: Color) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFF221C16), Color(0xFF110E0B))))
            .border(1.5.dp, accent, RoundedCornerShape(14.dp))
            .padding(horizontal = 22.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(text = label, color = accent, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp)
        Spacer(Modifier.height(4.dp))
        Text(text = word, color = Color(0xFFFFF8E8), fontSize = 21.sp, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Black)
    }
}

private fun roleLabel(role: UndercoverRole): String = when (role) {
    UndercoverRole.UNDERCOVER -> "UNDERCOVER"
    UndercoverRole.MR_WHITE -> "MR. WHITE"
    UndercoverRole.CIVIL -> "CIVIL"
}

private fun roleColor(role: UndercoverRole): Color = when (role) {
    UndercoverRole.UNDERCOVER -> Color(0xFFE5534B)
    UndercoverRole.MR_WHITE -> Color(0xFFE5C47A)
    UndercoverRole.CIVIL -> Color(0xFF4CAF50)
}

private fun roleBadgeAsset(role: UndercoverRole): String = when (role) {
    UndercoverRole.UNDERCOVER -> "tv/tex/uc_badge_undercover.png"
    UndercoverRole.MR_WHITE -> "tv/tex/uc_badge_mrwhite.png"
    UndercoverRole.CIVIL -> "tv/tex/uc_badge_civil.png"
}
