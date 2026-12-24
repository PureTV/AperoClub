package com.partytv.app.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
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
import com.partytv.app.games.mieuxavant.MieuxAvantPhase
import com.partytv.app.games.mieuxavant.MieuxAvantPlayerView
import com.partytv.app.games.mieuxavant.MieuxAvantStatePayload
import com.partytv.app.games.mieuxavant.MieuxAvantTrackView
import com.partytv.app.games.mieuxavant.SavedHitView
import kotlin.math.PI
import kotlin.math.sin

private val MaPetrol = Color(0xFF0A2433)
private val MaPetrolDark = Color(0xFF061620)
private val MaWood = Color(0xFF4A2C18)
private val MaWoodDark = Color(0xFF2B180C)
private val MaGold = Color(0xFFF3D27A)
private val MaGoldDeep = Color(0xFFD4AF37)
private val MaCream = Color(0xFFF6EED9)
private val MaTeal = Color(0xFF2DD4BF)
private val MaGreen = Color(0xFF22C55E)
private val MaAmber = Color(0xFFF59E0B)
private val MaRed = Color(0xFFE11D48)

@Composable
fun MieuxAvantTvScreen(state: MieuxAvantStatePayload?) {
    val stageBg = rememberAssetImage("tv/tex/mieux_avant_stage_bg.jpg", 1920, 1080)
    val turntableBmp = rememberAssetImage("tv/tex/mieux_avant_turntable.jpg", 600, 600)
    val vinylBmp = rememberAssetImage("tv/tex/mieux_avant_vinyl_disc.png", 600, 600)
    val mysteryBmp = rememberAssetImage("tv/tex/mieux_avant_mystery_cover.jpg", 512, 512)

    val inf = rememberInfiniteTransition(label = "maInf")
    val spinAngle by inf.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(3800, easing = LinearEasing), RepeatMode.Restart),
        label = "maSpin"
    )
    val eqPhase by inf.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(1200, easing = LinearEasing), RepeatMode.Restart),
        label = "maEq"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaPetrolDark)
    ) {
        if (stageBg != null) {
            Image(
                bitmap = stageBg,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0x55061620))
        )

        if (state == null || state.phase == MieuxAvantPhase.LOADING) {
            MaLoadingView(state, vinylBmp, spinAngle)
        } else if (state.phase == MieuxAvantPhase.ERROR) {
            MaErrorView(state.errorMessage ?: "Erreur lors du chargement des extraits.")
        } else if (state.phase == MieuxAvantPhase.GAME_OVER) {
            MaGameOverView(state, mysteryBmp)
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                MaTopHeaderBar(state)

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    when (state.phase) {
                        MieuxAvantPhase.LISTENING, MieuxAvantPhase.VOTING -> {
                            MaCenterStageListening(
                                state = state,
                                turntableBmp = turntableBmp,
                                vinylBmp = vinylBmp,
                                mysteryBmp = mysteryBmp,
                                spinAngle = if (state.isAudioPlaying) spinAngle else 0f,
                                eqPhase = eqPhase
                            )
                        }
                        MieuxAvantPhase.YEAR_REVEAL -> {
                            MaCenterStageReveal(state = state, mysteryBmp = mysteryBmp)
                        }
                        MieuxAvantPhase.FINALE_VOTE -> {
                            MaCenterStageFinale(state = state, mysteryBmp = mysteryBmp)
                        }
                        else -> Unit
                    }
                }

                if (state.phase == MieuxAvantPhase.LISTENING || state.phase == MieuxAvantPhase.VOTING || state.phase == MieuxAvantPhase.YEAR_REVEAL) {
                    MaTrackGrid2x5(
                        tracks = state.tracks,
                        winnerIndex = if (state.phase == MieuxAvantPhase.YEAR_REVEAL) state.yearWinnerTrackIndex else null,
                        mysteryBmp = mysteryBmp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }

                MaBottomPlayersBar(state)
            }
        }
    }
}

@Composable
private fun MaTopHeaderBar(state: MieuxAvantStatePayload) {
    val secLeft = ((state.remainingMs + 999L) / 1000L).toInt().coerceAtLeast(0)
    val secTotal = ((state.totalMs + 999L) / 1000L).toInt().coerceAtLeast(1)
    val elapsedSec = (secTotal - secLeft).coerceIn(0, secTotal)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(MaWood, MaWoodDark)))
            .border(1.5.dp, MaGoldDeep)
            .padding(horizontal = 24.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        // Left: Decade + Year progress
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFF162C3A))
                    .border(1.5.dp, MaGoldDeep, RoundedCornerShape(8.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text(
                    text = state.decadeLabel,
                    color = MaGold,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
            Column {
                Text(
                    text = if (state.phase == MieuxAvantPhase.FINALE_VOTE) {
                        "GRANDE FINALE • ${state.savedPlaylist.size} HITS"
                    } else {
                        "ANNÉE : ${state.currentYear} (${state.yearIndex + 1} / ${state.totalYears})"
                    },
                    color = MaCream,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .width(210.dp)
                        .height(7.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF1A120B))
                ) {
                    val frac = ((state.yearIndex + 1).toFloat() / state.totalYears.coerceAtLeast(1)).coerceIn(0f, 1f)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(frac)
                            .fillMaxHeight()
                            .background(Brush.horizontalGradient(listOf(MaAmber, MaGold)))
                    )
                }
            }
        }

        // Center Marquee
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFF7A1C1C), Color(0xFF4A0E0E))))
                .border(2.dp, MaGold, RoundedCornerShape(12.dp))
                .padding(horizontal = 24.dp, vertical = 6.dp)
        ) {
            Text(
                text = "C'ÉTAIT MIEUX AVANT !",
                color = MaGold,
                fontSize = 24.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 1.2.sp
            )
        }

        // Right: Timer & Track counter
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            Column(horizontalAlignment = Alignment.End) {
                val label = when (state.phase) {
                    MieuxAvantPhase.VOTING -> "VOTE FINAL"
                    MieuxAvantPhase.YEAR_REVEAL -> "RÉVÉLATION"
                    MieuxAvantPhase.FINALE_VOTE -> "GRANDE FINALE"
                    else -> "ÉCOUTE EN COURS"
                }
                Text(text = label, color = MaGold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text(
                    text = String.format("0:%02d / 0:%02d", elapsedSec, secTotal),
                    color = MaCream,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF162C3A))
                    .border(1.5.dp, MaGoldDeep, RoundedCornerShape(10.dp))
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (state.phase == MieuxAvantPhase.FINALE_VOTE) "FINALE" else "TITRE ${state.currentTrackIndex + 1} / 10",
                    color = MaGold,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
private fun MaCenterStageListening(
    state: MieuxAvantStatePayload,
    turntableBmp: androidx.compose.ui.graphics.ImageBitmap?,
    vinylBmp: androidx.compose.ui.graphics.ImageBitmap?,
    mysteryBmp: androidx.compose.ui.graphics.ImageBitmap?,
    spinAngle: Float,
    eqPhase: Float
) {
    val activeTrack = state.tracks.getOrNull(state.currentTrackIndex)
    val coverBmp = rememberNetworkImage(activeTrack?.coverUrl, 512)

    Box(
        modifier = Modifier
            .fillMaxWidth(0.76f)
            .fillMaxHeight()
            .shadow(16.dp, RoundedCornerShape(22.dp))
            .clip(RoundedCornerShape(22.dp))
            .background(Brush.verticalGradient(listOf(Color(0xB80E2B3D), Color(0xCC071A26))))
            .border(3.dp, MaGoldDeep, RoundedCornerShape(22.dp))
            .padding(16.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = if (state.phase == MieuxAvantPhase.VOTING) {
                    "DERNIERS INSTANTS POUR VOTER (${state.currentYear})"
                } else {
                    "TITRE #${state.currentTrackIndex + 1} (${state.currentYear}) • EN COURS D'ÉCOUTE"
                },
                color = MaGold,
                fontSize = 20.sp,
                fontWeight = FontWeight.ExtraBold
            )

            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                // Left Equalizer
                MaEqualizerBars(eqPhase = eqPhase, active = state.isAudioPlaying, mirrored = false)

                // Turntable + Spinning Vinyl
                Box(
                    modifier = Modifier
                        .size(154.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .border(2.dp, MaGoldDeep, RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    if (turntableBmp != null) {
                        Image(
                            bitmap = turntableBmp,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    if (vinylBmp != null) {
                        Image(
                            bitmap = vinylBmp,
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .size(108.dp)
                                .graphicsLayer { rotationZ = spinAngle }
                                .clip(CircleShape)
                        )
                    }
                }

                // Album Cover + Title below (never overlapping cover)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(154.dp)
                            .shadow(12.dp, RoundedCornerShape(14.dp))
                            .clip(RoundedCornerShape(14.dp))
                            .border(2.5.dp, MaGold, RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        val img = coverBmp ?: mysteryBmp
                        if (img != null) {
                            Image(
                                bitmap = img,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = activeTrack?.title ?: "",
                        color = MaGold,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = activeTrack?.artist ?: "",
                        color = MaCream,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Right Equalizer (mirrored)
                MaEqualizerBars(eqPhase = eqPhase + 2.1f, active = state.isAudioPlaying, mirrored = true)
            }

            Text(
                text = if (state.phase == MieuxAvantPhase.VOTING) {
                    "Tous les extraits sont passés — valide ton vote avant la fin du chrono !"
                } else {
                    "Écoute bien… Les 10 hits défilent, prépare ton vote sur ton téléphone !"
                },
                color = MaCream.copy(alpha = 0.9f),
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun MaEqualizerBars(eqPhase: Float, active: Boolean, mirrored: Boolean = false) {
    Canvas(
        modifier = Modifier
            .width(74.dp)
            .height(120.dp)
    ) {
        val barCount = 7
        val gap = 4.dp.toPx()
        val barW = (size.width - gap * (barCount - 1)) / barCount
        for (i in 0 until barCount) {
            val idx = if (mirrored) (barCount - 1 - i) else i
            val hFrac = if (active) {
                (0.28f + 0.65f * ((sin(eqPhase + idx * 0.9f) + 1f) / 2f)).coerceIn(0.15f, 0.95f)
            } else {
                0.18f
            }
            val barH = size.height * hFrac
            val top = (size.height - barH) / 2f
            drawRoundRect(
                brush = Brush.verticalGradient(listOf(MaGold, MaAmber, Color(0xFF7A1C1C))),
                topLeft = Offset(i * (barW + gap), top),
                size = Size(barW, barH),
                cornerRadius = CornerRadius(4f, 4f)
            )
        }
    }
}

@Composable
private fun MaCenterStageReveal(
    state: MieuxAvantStatePayload,
    mysteryBmp: androidx.compose.ui.graphics.ImageBitmap?
) {
    val winIdx = state.yearWinnerTrackIndex ?: 0
    val winTrack = state.tracks.getOrNull(winIdx)
    val coverBmp = rememberNetworkImage(winTrack?.coverUrl, 512) ?: mysteryBmp

    Row(
        modifier = Modifier
            .fillMaxWidth(0.78f)
            .fillMaxHeight()
            .clip(RoundedCornerShape(22.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFF103142), Color(0xFF071A26))))
            .border(3.dp, MaGold, RoundedCornerShape(22.dp))
            .padding(22.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        if (coverBmp != null) {
            Image(
                bitmap = coverBmp,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxHeight(0.88f)
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .border(3.dp, MaGold, RoundedCornerShape(16.dp))
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
            Text(
                text = "HIT SAUVÉ DE ${state.currentYear} !",
                color = MaGreen,
                fontSize = 18.sp,
                fontWeight = FontWeight.Black
            )
            Text(
                text = winTrack?.title ?: "",
                color = MaGold,
                fontSize = 30.sp,
                fontWeight = FontWeight.Black,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = winTrack?.artist ?: "",
                color = MaCream,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold
            )
            if (state.yearWinnerTieBreak) {
                Text(
                    text = "Égalité départagée au sort !",
                    color = MaAmber,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            val winners = state.players.filter { it.votedTrackIndex == winIdx }.joinToString(", ") { it.name }
            if (winners.isNotBlank()) {
                Text(
                    text = "+100 pts : $winners",
                    color = MaTeal,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun MaCenterStageFinale(
    state: MieuxAvantStatePayload,
    mysteryBmp: androidx.compose.ui.graphics.ImageBitmap?
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight()
            .clip(RoundedCornerShape(22.dp))
            .background(Color(0xCC071A26))
            .border(3.dp, MaGold, RoundedCornerShape(22.dp))
            .padding(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "GRANDE FINALE : ÉLISEZ LE TUBE DE LA DÉCENNIE !",
            color = MaGold,
            fontSize = 24.sp,
            fontWeight = FontWeight.Black
        )
        Spacer(modifier = Modifier.height(12.dp))
        val rows = state.savedPlaylist.chunked(5)
        Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
            rows.forEachIndexed { rIdx, rowItems ->
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    rowItems.forEachIndexed { cIdx, hit ->
                        val idx = rIdx * 5 + cIdx
                        MaSavedHitCard(idx, hit, mysteryBmp, Modifier.weight(1f).fillMaxHeight())
                    }
                }
            }
        }
    }
}

@Composable
private fun MaSavedHitCard(
    idx: Int,
    hit: SavedHitView,
    mysteryBmp: androidx.compose.ui.graphics.ImageBitmap?,
    modifier: Modifier
) {
    val cover = rememberNetworkImage(hit.coverUrl, 256) ?: mysteryBmp
    Column(
        modifier = modifier
            .shadow(6.dp, RoundedCornerShape(12.dp))
            .clip(RoundedCornerShape(12.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFF17384D), Color(0xFF0A1D2A))))
            .border(1.5.dp, MaGoldDeep, RoundedCornerShape(12.dp))
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        if (cover != null) {
            Image(
                bitmap = cover,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(8.dp))
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(text = "${hit.year}", color = MaGold, fontSize = 12.sp, fontWeight = FontWeight.Black)
        Text(
            text = "${idx + 1}. ${hit.title}",
            color = MaCream,
            fontSize = 12.sp,
            lineHeight = 14.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
        Text(
            text = hit.artist,
            color = MaCream.copy(alpha = 0.75f),
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun MaTrackGrid2x5(
    tracks: List<MieuxAvantTrackView>,
    winnerIndex: Int?,
    mysteryBmp: androidx.compose.ui.graphics.ImageBitmap?,
    modifier: Modifier = Modifier
) {
    val rows = tracks.chunked(5)
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        rows.forEach { rowTracks ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                rowTracks.forEach { track ->
                    MaTrackTile(
                        track = track,
                        isWinner = winnerIndex == track.index,
                        mysteryBmp = mysteryBmp,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun MaTrackTile(
    track: MieuxAvantTrackView,
    isWinner: Boolean,
    mysteryBmp: androidx.compose.ui.graphics.ImageBitmap?,
    modifier: Modifier = Modifier
) {
    val isPlaying = track.status == "PLAYING"
    val isPlayed = track.status == "PLAYED"
    val borderCol = when {
        isWinner -> MaGreen
        isPlaying -> MaGold
        isPlayed -> MaTeal.copy(alpha = 0.7f)
        else -> Color(0xFF1F4054)
    }
    val bgCol = when {
        isWinner -> Color(0xFF123B2D)
        isPlaying -> Color(0xFF2E2412)
        isPlayed -> Color(0xFF0D2D3B)
        else -> Color(0xFF081B26)
    }
    val cover = if (track.coverUrl.isNotBlank()) rememberNetworkImage(track.coverUrl, 200) else null

    Row(
        modifier = modifier
            .height(70.dp)
            .shadow(4.dp, RoundedCornerShape(10.dp))
            .clip(RoundedCornerShape(10.dp))
            .background(bgCol)
            .border(if (isPlaying || isWinner) 2.5.dp else 1.dp, borderCol, RoundedCornerShape(10.dp))
            .padding(6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (cover != null) {
            Image(
                bitmap = cover,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(6.dp))
            )
        } else {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(Brush.radialGradient(listOf(Color(0xFF1A3A4F), Color(0xFF0A1D29))))
                    .border(1.5.dp, MaGoldDeep.copy(alpha = 0.7f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "${track.index + 1}",
                    color = MaGold,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Black
                )
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "${track.index + 1}. ${track.title}",
                color = if (isPlaying || isWinner) MaGold else MaCream,
                fontSize = 12.sp,
                lineHeight = 14.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = track.artist,
                color = MaCream.copy(alpha = 0.75f),
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val statusTxt = when {
                isWinner -> "SAUVÉ (${track.voteCount} vote${if (track.voteCount > 1) "s" else ""})"
                isPlaying -> "EN COURS..."
                isPlayed -> "ÉCOUTÉ"
                else -> "#${track.index + 1} À VENIR"
            }
            Text(
                text = statusTxt,
                color = when {
                    isWinner -> MaGreen
                    isPlaying -> MaAmber
                    isPlayed -> MaTeal
                    else -> Color(0xFF64748B)
                },
                fontSize = 10.sp,
                fontWeight = FontWeight.ExtraBold
            )
        }
    }
}

@Composable
private fun MaBottomPlayersBar(state: MieuxAvantStatePayload) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(MaWood, MaWoodDark)))
            .border(1.dp, MaGoldDeep)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = if (state.phase == MieuxAvantPhase.YEAR_REVEAL) "BILAN DE L'ANNÉE :" else "VOTES EN COURS :",
                color = MaGold,
                fontSize = 13.sp,
                fontWeight = FontWeight.Black
            )
            state.players.take(8).forEach { p ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color(0xFF0A2433))
                        .border(1.dp, if (p.hasVoted) MaGreen else MaGoldDeep.copy(alpha = 0.5f), RoundedCornerShape(20.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    PlayerToken(
                        player = Player(p.id, p.name, p.color, p.avatar, p.selfieBase64, isHost = p.isHost, isBot = p.isBot, connected = p.connected),
                        size = 28.dp
                    )
                    Column {
                        Text(text = p.name, color = MaCream, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text(
                            text = if (state.phase == MieuxAvantPhase.YEAR_REVEAL) "${p.score} pts" else if (p.hasVoted) "A voté" else "En réflexion...",
                            color = if (state.phase == MieuxAvantPhase.YEAR_REVEAL) MaTeal else if (p.hasVoted) MaGreen else MaAmber,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.horizontalGradient(listOf(MaGoldDeep, MaGold, MaGoldDeep)))
                .padding(vertical = 5.dp),
            contentAlignment = Alignment.Center
        ) {
            val footerText = when (state.phase) {
                MieuxAvantPhase.FINALE_VOTE -> "VOTE SUR TON TÉLÉPHONE POUR ÉLIRE LE TUBE DE LA DÉCENNIE !"
                MieuxAvantPhase.YEAR_REVEAL -> "PROCHAINE ANNÉE DANS QUELQUES INSTANTS..."
                else -> "VOTE SUR TON TÉLÉPHONE POUR SAUVER TON HIT PRÉFÉRÉ DE ${state.currentYear} !"
            }
            Text(
                text = footerText,
                color = MaWoodDark,
                fontSize = 13.sp,
                fontWeight = FontWeight.Black
            )
        }
    }
}

@Composable
private fun MaLoadingView(
    state: MieuxAvantStatePayload?,
    vinylBmp: androidx.compose.ui.graphics.ImageBitmap?,
    spinAngle: Float
) {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        if (vinylBmp != null) {
            Image(
                bitmap = vinylBmp,
                contentDescription = null,
                modifier = Modifier
                    .size(160.dp)
                    .graphicsLayer { rotationZ = spinAngle }
                    .clip(CircleShape)
            )
        }
        Spacer(modifier = Modifier.height(20.dp))
        Text(
            text = "PRÉPARATION DES VINYLES (${state?.currentYear ?: 1980})...",
            color = MaGold,
            fontSize = 26.sp,
            fontWeight = FontWeight.Black
        )
        Text(
            text = "Chargement des 10 hits sur Deezer",
            color = MaCream,
            fontSize = 16.sp
        )
    }
}

@Composable
private fun MaErrorView(message: String) {
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(text = "OUPS !", color = MaRed, fontSize = 36.sp, fontWeight = FontWeight.Black)
        Spacer(modifier = Modifier.height(12.dp))
        Text(text = message, color = MaCream, fontSize = 20.sp, textAlign = TextAlign.Center)
    }
}

@Composable
private fun MaGameOverView(
    state: MieuxAvantStatePayload,
    mysteryBmp: androidx.compose.ui.graphics.ImageBitmap?
) {
    val winHit = state.finaleWinnerIndex?.let { state.savedPlaylist.getOrNull(it) }
    val winCover = rememberNetworkImage(winHit?.coverUrl, 512) ?: mysteryBmp
    val sortedPlayers = state.players.sortedByDescending { it.score }

    Column(
        modifier = Modifier.fillMaxSize().padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Text(
            text = "TUBE DE LA DÉCENNIE (${state.decadeLabel}) !",
            color = MaGold,
            fontSize = 32.sp,
            fontWeight = FontWeight.Black
        )
        if (winHit != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth(0.72f)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0xDD0A2433))
                    .border(3.dp, MaGold, RoundedCornerShape(20.dp))
                    .padding(18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                if (winCover != null) {
                    Image(
                        bitmap = winCover,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(130.dp).clip(RoundedCornerShape(14.dp))
                    )
                }
                Column {
                    Text(text = "ANNÉE ${winHit.year}", color = MaTeal, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Text(text = winHit.title, color = MaGold, fontSize = 28.sp, fontWeight = FontWeight.Black)
                    Text(text = winHit.artist, color = MaCream, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        Text(text = "PODIUM DES JOUEURS", color = MaGold, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        val compRanks = IntArray(sortedPlayers.size) { 1 }
        for (i in 1 until sortedPlayers.size) {
            compRanks[i] = if (sortedPlayers[i].score == sortedPlayers[i - 1].score) compRanks[i - 1] else (i + 1)
        }
        val top3Indices = listOfNotNull(
            if (sortedPlayers.size > 1) 1 else null,
            if (sortedPlayers.isNotEmpty()) 0 else null,
            if (sortedPlayers.size > 2) 2 else null
        )
        Row(
            modifier = Modifier.fillMaxWidth(0.76f),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            top3Indices.forEach { idx ->
                val p = sortedPlayers[idx]
                val r = compRanks[idx]
                val isTied = compRanks.count { it == r } > 1
                val rankLabel = if (r == 1) "1er" else "${r}e"
                val stepHeight = when (idx) {
                    0 -> 186.dp
                    1 -> 156.dp
                    else -> 144.dp
                }
                val stepGradient = when (idx) {
                    0 -> Brush.verticalGradient(listOf(Color(0xFF3E2D0F), Color(0xFF1A1205)))
                    1 -> Brush.verticalGradient(listOf(Color(0xFF283747), Color(0xFF101923)))
                    else -> Brush.verticalGradient(listOf(Color(0xFF382316), Color(0xFF170E08)))
                }
                val borderColor = when (idx) {
                    0 -> MaGold
                    1 -> Color(0xFFCBD5E1)
                    else -> Color(0xFFD97706)
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .height(stepHeight)
                        .shadow(10.dp, RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 10.dp, bottomEnd = 10.dp))
                        .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 10.dp, bottomEnd = 10.dp))
                        .background(stepGradient)
                        .border(2.dp, borderColor, RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 10.dp, bottomEnd = 10.dp))
                        .padding(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = if (isTied) "$rankLabel EX-ÆQUO" else rankLabel,
                        color = borderColor,
                        fontSize = if (isTied) 13.sp else 20.sp,
                        fontWeight = FontWeight.Black
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    PlayerToken(
                        player = Player(p.id, p.name, p.color, p.avatar, p.selfieBase64, isHost = p.isHost, isBot = p.isBot, connected = p.connected),
                        size = if (idx == 0) 54.dp else 44.dp
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(text = p.name, color = MaCream, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    p.badgeTitle?.let { badge ->
                        Text(text = badge, color = MaAmber, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Text(text = "${p.score} pts", color = MaTeal, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
                }
            }
        }
        if (sortedPlayers.size > 3) {
            Row(
                modifier = Modifier.fillMaxWidth(0.76f),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                sortedPlayers.drop(3).take(5).forEachIndexed { offset, p ->
                    val idx = offset + 3
                    val r = compRanks[idx]
                    val isTied = compRanks.count { it == r } > 1
                    val rankLabel = "${r}e"
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Brush.verticalGradient(listOf(Color(0xFF122E40), Color(0xFF081822))))
                            .border(1.dp, MaGoldDeep.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(text = if (isTied) "$rankLabel=" else rankLabel, color = MaGold, fontSize = 13.sp, fontWeight = FontWeight.Black)
                        PlayerToken(
                            player = Player(p.id, p.name, p.color, p.avatar, p.selfieBase64, isHost = p.isHost, isBot = p.isBot, connected = p.connected),
                            size = 28.dp
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = p.name, color = MaCream, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(text = "${p.score} pts", color = MaTeal, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                        }
                    }
                }
            }
        }
        Text(
            text = "L'hôte peut relancer une partie ou retourner au salon",
            color = MaCream.copy(alpha = 0.78f),
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium
        )
    }
}
