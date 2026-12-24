package com.partytv.app.ui

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import com.partytv.app.games.drunkopoly.*
import com.partytv.app.ui.components.CardRank
import com.partytv.app.ui.components.CardSuit
import com.partytv.app.ui.components.PlayingCard
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.foundation.clickable
import androidx.compose.ui.graphics.TransformOrigin
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

private val GoldPrimary = Color(0xFFD4AF37)
private val GoldLight = Color(0xFFF3E5AB)
private val ObsidianBg = Color(0xFF09090B)
private val ObsidianCard = Color(0xCC09090B)
private val ArtDecoShape = CutCornerShape(8.dp)

@Composable
fun DrunkopolyTvScreen(state: DrunkopolyState) {
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        DrunkopolyAssets.preloadCardSprites(context)
    }
    val layouts = remember { DrunkopolyAssets.getBoardLayouts(context) }
    val pawnLayout = remember { DrunkopolyAssets.getPawnLayout(context) }

    val activeTileId = state.currentPlayer?.position ?: state.currentTile?.index ?: 0
    val activeCam = remember(activeTileId) {
        DrunkopolyAssets.bestCameraForTile(layouts, activeTileId)
    }

    val isZoomedIn = state.phase in setOf(
        DrunkopolyPhase.MOVING_PAWN,
        DrunkopolyPhase.CHOICE_REQUIRED,
        DrunkopolyPhase.AWAITING_VALIDATIONS
    )

    var containerSize by remember { mutableStateOf(IntSize(1920, 1080)) }

    val currentLayout = layouts.getOrNull(activeCam)
    val activeTileCoord = currentLayout?.tiles?.firstOrNull { it.id == activeTileId }

    val targetScale = if (isZoomedIn && activeTileCoord != null) 1.08f else 1.0f
    val animScale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "boardZoom"
    )

    val refW = (currentLayout?.resolution?.width ?: 1920).toFloat().coerceAtLeast(1f)
    val refH = (currentLayout?.resolution?.height ?: 1080).toFloat().coerceAtLeast(1f)
    val fitScale = min(containerSize.width / refW, containerSize.height / refH).coerceAtLeast(0.01f)
    val renderedW = refW * fitScale
    val renderedH = refH * fitScale
    val fitOffsetX = (containerSize.width - renderedW) / 2f
    val fitOffsetY = (containerSize.height - renderedH) / 2f

    val tileScreenX = fitOffsetX + (activeTileCoord?.x ?: (refW / 2f)) * fitScale
    val tileScreenY = fitOffsetY + (activeTileCoord?.y ?: (refH / 2f)) * fitScale
    val pivotX = (tileScreenX / containerSize.width.coerceAtLeast(1)).coerceIn(0f, 1f)
    val pivotY = (tileScreenY / containerSize.height.coerceAtLeast(1)).coerceIn(0f, 1f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF010D19))
    ) {
        // 1. 2.5D Board + Pawns Layer padded above bottom player plaques so Départ & corners never overlap
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 18.dp, bottom = 74.dp)
                .onSizeChanged { containerSize = it }
                .graphicsLayer {
                    scaleX = animScale
                    scaleY = animScale
                    transformOrigin = TransformOrigin(pivotX, pivotY)
                }
        ) {
            Crossfade(
                targetState = activeCam,
                animationSpec = tween(durationMillis = 450),
                label = "cameraCrossfade"
            ) { camIdx ->
                val boardBitmap = remember(camIdx) {
                    DrunkopolyAssets.loadBoardCameraBitmap(context, camIdx)
                }
                val camLayout = layouts.getOrNull(camIdx)
                val camRefW = (camLayout?.resolution?.width ?: 3840).toFloat().coerceAtLeast(1f)
                val camRefH = (camLayout?.resolution?.height ?: 2160).toFloat().coerceAtLeast(1f)
                val camFitScale = min(containerSize.width / camRefW, containerSize.height / camRefH).coerceAtLeast(0.01f)
                val camFitOffsetX = (containerSize.width - camRefW * camFitScale) / 2f
                val camFitOffsetY = (containerSize.height - camRefH * camFitScale) / 2f
                val pawnSizeDp = (46f * (camFitScale / 0.43f)).coerceIn(38f, 52f).dp

                Box(modifier = Modifier.fillMaxSize()) {
                    if (boardBitmap != null) {
                        Image(
                            bitmap = boardBitmap,
                            contentDescription = "Drunkopoly Board Cam $camIdx",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                        // Soft 4-edge vignette feathering so 16:9 board perimeter melts seamlessly into #010D19
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val left = camFitOffsetX
                            val top = camFitOffsetY
                            val bw = camRefW * camFitScale
                            val bh = camRefH * camFitScale
                            if (bw > 1f && bh > 1f) {
                                val edgeSize = androidx.compose.ui.geometry.Size(bw, bh)
                                val edgeTopLeft = Offset(left, top)
                                drawRect(
                                    brush = Brush.horizontalGradient(
                                        0f to Color(0xFF010D19),
                                        0.06f to Color.Transparent,
                                        0.94f to Color.Transparent,
                                        1f to Color(0xFF010D19),
                                        startX = left,
                                        endX = left + bw
                                    ),
                                    topLeft = edgeTopLeft,
                                    size = edgeSize
                                )
                                drawRect(
                                    brush = Brush.verticalGradient(
                                        0f to Color(0xFF010D19),
                                        0.06f to Color.Transparent,
                                        0.94f to Color.Transparent,
                                        1f to Color(0xFF010D19),
                                        startY = top,
                                        endY = top + bh
                                    ),
                                    topLeft = edgeTopLeft,
                                    size = edgeSize
                                )
                            }
                        }
                    }

                    // Pawns rendered strictly on their matching camera frame and sorted by z_order
                    if (camLayout != null) {
                        val tileMap = remember(camIdx) { camLayout.tiles.associateBy { it.id } }
                        val playersWithCoords = state.players.mapIndexedNotNull { idx, p ->
                            val coord = tileMap[p.position] ?: return@mapIndexedNotNull null
                            Triple(idx, p, coord)
                        }.sortedBy { it.third.z_order }

                        val groupedByTile = playersWithCoords.groupBy { it.third.id }

                        playersWithCoords.forEach { (idx, player, coord) ->
                            val siblings = groupedByTile[coord.id].orEmpty()
                            val siblingIdx = siblings.indexOfFirst { it.second.player.id == player.player.id }.coerceAtLeast(0)
                            val isCorner = coord.id in setOf(0, 16, 26, 42)
                            val effSizeDp = when {
                                isCorner && siblings.size >= 3 -> pawnSizeDp * 0.58f
                                siblings.size >= 3 -> pawnSizeDp * 0.60f
                                !isCorner && siblings.size == 2 -> pawnSizeDp * 0.68f
                                else -> pawnSizeDp * 0.76f
                            }
                            val (offsetStep, offsetStaggerY) = if (isCorner && siblings.size >= 2) {
                                // Éventail compact devant le diorama du coin (dégage le D de DÉPART)
                                val col = siblingIdx % 3
                                val row = siblingIdx / 3
                                val colsInRow = min(3, siblings.size - row * 3)
                                val totalRows = (siblings.size + 2) / 3
                                val stepX = if (coord.id == 0) 44f else 56f
                                val stepY = if (coord.id == 0) 36f else 42f
                                val ox = (col - (colsInRow - 1) / 2f) * stepX * camFitScale + (if (coord.id == 0) 14f * camFitScale else 0f)
                                val oy = (row - (totalRows - 1) / 2f) * stepY * camFitScale + (if (coord.id == 0) 4f * camFitScale else -4f * camFitScale)
                                ox to oy
                            } else if (siblings.size >= 2) {
                                // Alignement compact selon la tangente haute de la case (laisse le libellé lisible)
                                val prevC = tileMap[(coord.id + 51) % 52]
                                val nextC = tileMap[(coord.id + 1) % 52]
                                val dx = ((nextC?.x ?: coord.x) - (prevC?.x ?: coord.x)).toFloat()
                                val dy = ((nextC?.y ?: coord.y) - (prevC?.y ?: coord.y)).toFloat()
                                val len = kotlin.math.hypot(dx.toDouble(), dy.toDouble()).toFloat().coerceAtLeast(1f)
                                val spread = (siblingIdx - (siblings.size - 1) / 2f) * 22f * camFitScale
                                (dx / len) * spread to (dy / len) * spread + 14f * camFitScale
                            } else {
                                0f to 14f * camFitScale
                            }

                            val px = camFitOffsetX + coord.x * camFitScale + offsetStep
                            val py = camFitOffsetY + coord.y * camFitScale + offsetStaggerY

                            key(camIdx, player.player.id) {
                                AnimatedBoardPawn(
                                    player = player,
                                    activeCam = camIdx,
                                    targetX = px,
                                    targetY = py,
                                    pawnLayout = pawnLayout,
                                    pawnSizeDp = effSizeDp,
                                    isActive = state.phase != DrunkopolyPhase.ROUND_END && idx == state.currentTurnIndex
                                )
                            }
                        }
                    }
                }
            }
        }

        // 1b. Dark focus scrim behind central card / tile plaque / dice (below Top HUD!)
        val showCentralScrim = state.phase == DrunkopolyPhase.ROLLING_DICE ||
            (state.phase == DrunkopolyPhase.CARD_FLIP && state.drawnCard != null) ||
            (state.phase in setOf(DrunkopolyPhase.AWAITING_VALIDATIONS, DrunkopolyPhase.CHOICE_REQUIRED) &&
                state.currentTile != null && state.drawnCard == null)
        AnimatedVisibility(
            visible = showCentralScrim,
            enter = fadeIn(tween(300)),
            exit = fadeOut(tween(300)),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            listOf(
                                Color(0xF0060608),
                                Color(0xD8060608),
                                Color(0xA8060608)
                            )
                        )
                    )
            )
        }

        // 2. Top HUD Bar (Art Deco Club Privé Black Edition, masqué sur ROUND_END)
        if (state.phase != DrunkopolyPhase.ROUND_END) Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 14.dp)
                .align(Alignment.TopCenter)
        ) {
            val activePlayer = state.currentPlayer
            if (activePlayer != null || state.statusBanner.isNotBlank()) {
                val activeCol = activePlayer?.let { DrunkopolyAssets.pawnColorForPlayerColor(it.player.color) } ?: "red"
                val plaqueShape = CutCornerShape(7.dp)
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .shadow(18.dp, plaqueShape, ambientColor = GoldPrimary, spotColor = GoldPrimary)
                        .background(Color(0xE60A0A0D), plaqueShape)
                        .border(1.dp, GoldPrimary, plaqueShape)
                        .padding(3.dp)
                        .border(0.5.dp, GoldLight.copy(alpha = 0.5f), plaqueShape)
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.widthIn(max = 620.dp)
                    ) {
                        if (state.phase == DrunkopolyPhase.ROUND_END) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF1A1409))
                                    .border(1.5.dp, GoldPrimary, CircleShape)
                            ) {
                                ArtDecoTrophyCanvas(modifier = Modifier.size(18.dp), tint = GoldLight)
                            }
                        } else if (activePlayer != null) {
                            PlayerAvatarMedallion(
                                avatarBase64 = activePlayer.player.selfieBase64,
                                avatarName = activePlayer.player.avatar,
                                playerName = activePlayer.player.name,
                                ringColor = pawnColorToCompose(activeCol),
                                isActive = true,
                                size = 34.dp
                            )
                        }
                        val fallbackName = activePlayer?.player?.name ?: ""
                        val deFallback = if (fallbackName.firstOrNull()?.lowercaseChar()?.let { it in "aeiouyhàâéèêëîïôùûü" } == true) "d'$fallbackName" else "de $fallbackName"
                        Text(
                            text = state.statusBanner.ifBlank { "Tour $deFallback" },
                            color = Color(0xFFF5E6C8),
                            fontSize = 15.sp,
                            fontFamily = androidx.compose.ui.text.font.FontFamily.Serif,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.6.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // 3. Circular Art Deco Dice Medallion (ROLLING_DICE)
        var rollingFace by remember { mutableIntStateOf(state.lastDiceRoll.coerceIn(1, 6)) }
        var diceStopped by remember { mutableStateOf(false) }
        val serverLanded = state.statusBanner.contains(" fait ")
        LaunchedEffect(state.phase, state.lastDiceRoll, serverLanded) {
            if (state.phase == DrunkopolyPhase.ROLLING_DICE) {
                if (serverLanded) {
                    rollingFace = state.lastDiceRoll.coerceIn(1, 6)
                    diceStopped = true
                } else {
                    diceStopped = false
                    while (true) {
                        rollingFace = (1..6).random()
                        delay(80)
                    }
                }
            } else {
                rollingFace = state.lastDiceRoll.coerceIn(1, 6)
                diceStopped = false
            }
        }
        val diceBounceScale by animateFloatAsState(
            targetValue = if (diceStopped) 1.12f else 1.0f,
            animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
            label = "diceBounce"
        )

        AnimatedVisibility(
            visible = state.phase == DrunkopolyPhase.ROLLING_DICE,
            enter = fadeIn() + scaleIn(),
            exit = fadeOut() + scaleOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            val diceSpriteIdx = rollingFace.coerceIn(1, 6)
            val diceBitmap = remember(diceSpriteIdx) {
                DrunkopolyAssets.loadImageBitmap(context, "tv/tex/die_3d_$diceSpriteIdx.png")
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(250.dp)
                        .background(
                            Brush.radialGradient(
                                listOf(
                                    Color(0xD909090C),
                                    Color(0x8809090C),
                                    Color.Transparent
                                )
                            ),
                            CircleShape
                        )
                ) {
                    // Soft warm gold rim-halo behind the obsidian dice for crisp contrast
                    Box(
                        modifier = Modifier
                            .size(185.dp)
                            .background(
                                Brush.radialGradient(
                                    listOf(
                                        Color(0x4AF3E5AB),
                                        Color(0x1FD4AF37),
                                        Color.Transparent
                                    )
                                ),
                                CircleShape
                            )
                    )
                    if (diceBitmap != null) {
                        Image(
                            bitmap = diceBitmap,
                            contentDescription = "Dé $rollingFace",
                            modifier = Modifier
                                .size(176.dp)
                                .graphicsLayer {
                                    scaleX = diceBounceScale
                                    scaleY = diceBounceScale
                                }
                        )
                    }
                }
                if (diceStopped) {
                    val pillShape = CutCornerShape(6.dp)
                    Text(
                        text = "RÉSULTAT : $rollingFace",
                        color = GoldLight,
                        fontSize = 15.sp,
                        fontFamily = androidx.compose.ui.text.font.FontFamily.Serif,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 2.sp,
                        modifier = Modifier
                            .shadow(14.dp, pillShape)
                            .background(Color(0xF00B0B10), pillShape)
                            .border(1.dp, GoldPrimary, pillShape)
                            .padding(horizontal = 18.dp, vertical = 6.dp)
                    )
                }
            }
        }

        // 4. Central Action Plaque for normal tiles (masqué pendant les cartes et le dé)
        AnimatedVisibility(
            visible = state.phase in setOf(DrunkopolyPhase.AWAITING_VALIDATIONS, DrunkopolyPhase.CHOICE_REQUIRED) &&
                state.currentTile != null && state.drawnCard == null,
            enter = fadeIn() + scaleIn(initialScale = 0.9f),
            exit = fadeOut() + scaleOut(targetScale = 0.9f),
            modifier = Modifier.align(Alignment.Center)
        ) {
            state.currentTile?.let { tile ->
                TileCloseUpCard(tile = tile, state = state, pawnLayout = pawnLayout)
            }
        }

        // 5. Dynamic 3-Step PlayingCard Overlay (Dos -> Carte illustrée -> Règle)
        AnimatedVisibility(
            visible = state.phase == DrunkopolyPhase.CARD_FLIP && state.drawnCard != null,
            enter = fadeIn() + scaleIn(initialScale = 0.85f),
            exit = fadeOut() + scaleOut(targetScale = 0.85f),
            modifier = Modifier.align(Alignment.Center)
        ) {
            state.drawnCard?.let { card ->
                PlayingCardOverlay(card = card, cardStep = state.cardStep, state = state)
            }
        }

        // 6. Bottom Art Deco Club Privé Player Plaques (masqué sur ROUND_END)
        if (state.phase != DrunkopolyPhase.ROUND_END) {
            BottomPlayerPlaques(
                players = state.players,
                currentTurnIndex = state.currentTurnIndex,
                alcootestMode = state.alcootestMode,
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 8.dp, vertical = 10.dp)
            )
        }

        // 7. Round End Overlay + Dark Scrim + Fireworks celebration
        if (state.phase == DrunkopolyPhase.ROUND_END && !state.isPaused) {
            Box(Modifier.fillMaxSize().background(Color(0xDC030407)))
            PartyFireworksOverlay(modifier = Modifier.fillMaxSize(), luxuryGoldOnly = true)
            RoundEndOverlay(
                roundNumber = state.roundNumber,
                players = state.players,
                alcootestMode = state.alcootestMode,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        // 8. Pause Overlay (when a human player disconnects)
        if (state.isPaused) {
            PauseDisconnectOverlay(
                disconnectedPlayers = state.disconnectedPlayers,
                modifier = Modifier.align(Alignment.Center)
            )
        }
    }
}

@Composable
private fun ArtDecoTrophyCanvas(modifier: Modifier = Modifier, tint: Color = GoldLight) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val goldGrad = Brush.verticalGradient(
            listOf(Color(0xFFFFF7D6), Color(0xFFF0C961), Color(0xFFC08E23))
        )
        val stroke = Stroke(width = w * 0.08f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        // Handles
        drawArc(
            brush = goldGrad,
            startAngle = 110f,
            sweepAngle = 160f,
            useCenter = false,
            topLeft = Offset(w * 0.09f, h * 0.18f),
            size = androidx.compose.ui.geometry.Size(w * 0.24f, h * 0.30f),
            style = stroke
        )
        drawArc(
            brush = goldGrad,
            startAngle = -90f,
            sweepAngle = 160f,
            useCenter = false,
            topLeft = Offset(w * 0.67f, h * 0.18f),
            size = androidx.compose.ui.geometry.Size(w * 0.24f, h * 0.30f),
            style = stroke
        )
        // Sculpted solid chalice cup
        val cup = Path().apply {
            moveTo(w * 0.24f, h * 0.13f)
            lineTo(w * 0.76f, h * 0.13f)
            lineTo(w * 0.68f, h * 0.50f)
            quadraticTo(w * 0.50f, h * 0.66f, w * 0.32f, h * 0.50f)
            close()
        }
        drawPath(cup, brush = goldGrad)
        drawLine(Color(0xFFFFFFFF).copy(alpha = 0.65f), Offset(w * 0.33f, h * 0.18f), Offset(w * 0.38f, h * 0.44f), strokeWidth = w * 0.055f, cap = StrokeCap.Round)
        // Stem & faceted plinth
        drawRect(
            brush = goldGrad,
            topLeft = Offset(w * 0.44f, h * 0.57f),
            size = androidx.compose.ui.geometry.Size(w * 0.12f, h * 0.20f)
        )
        val plinth = Path().apply {
            moveTo(w * 0.31f, h * 0.76f)
            lineTo(w * 0.69f, h * 0.76f)
            lineTo(w * 0.76f, h * 0.89f)
            lineTo(w * 0.24f, h * 0.89f)
            close()
        }
        drawPath(plinth, brush = goldGrad)
    }
}

@Composable
private fun ArtDecoDivider(modifier: Modifier = Modifier) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .height(1.dp)
                .background(Brush.horizontalGradient(listOf(Color.Transparent, GoldPrimary.copy(alpha = 0.75f))))
        )
        Box(
            modifier = Modifier
                .size(6.dp)
                .graphicsLayer { rotationZ = 45f }
                .background(GoldLight)
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .height(1.dp)
                .background(Brush.horizontalGradient(listOf(GoldPrimary.copy(alpha = 0.75f), Color.Transparent)))
        )
    }
}

@Composable
private fun RoundEndOverlay(
    roundNumber: Int,
    players: List<DrunkopolyPlayerState>,
    alcootestMode: Boolean = false,
    modifier: Modifier = Modifier
) {
    val plaqueShape = CutCornerShape(12.dp)
    val rowShape = CutCornerShape(7.dp)
    val sorted = remember(players) { players.sortedByDescending { it.drinksCount } }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .width(560.dp)
            .shadow(36.dp, plaqueShape, ambientColor = GoldPrimary, spotColor = GoldPrimary)
            .background(
                Brush.verticalGradient(listOf(Color(0xFA141218), Color(0xFA09090D))),
                plaqueShape
            )
            .border(2.dp, GoldPrimary, plaqueShape)
            .padding(4.dp)
            .border(0.75.dp, GoldLight.copy(alpha = 0.55f), plaqueShape)
            .padding(horizontal = 28.dp, vertical = 20.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(54.dp)
                .background(
                    Brush.radialGradient(listOf(Color(0x45D4AF37), Color(0xFF14110B))),
                    CircleShape
                )
                .border(1.5.dp, GoldPrimary, CircleShape)
        ) {
            ArtDecoTrophyCanvas(modifier = Modifier.size(28.dp), tint = GoldLight)
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = "FIN DE MANCHE $roundNumber",
            color = GoldLight,
            fontSize = 25.sp,
            fontFamily = androidx.compose.ui.text.font.FontFamily.Serif,
            fontWeight = FontWeight.Black,
            letterSpacing = 2.5.sp
        )
        Spacer(Modifier.height(8.dp))
        ArtDecoDivider(modifier = Modifier.fillMaxWidth(0.7f))
        Spacer(Modifier.height(10.dp))

        sorted.take(6).forEachIndexed { idx, ps ->
            val pColor = DrunkopolyAssets.pawnColorForPlayerColor(ps.player.color)
            val rankCol = when (idx) {
                0 -> Color(0xFFF3D078)
                1 -> Color(0xFFD1D5DB)
                2 -> Color(0xFFCD8B52)
                else -> Color(0xFF6B7280)
            }
            val rowBg = if (idx == 0) {
                Brush.horizontalGradient(listOf(Color(0x36D4AF37), Color(0xFF14141B)))
            } else {
                Brush.horizontalGradient(listOf(Color(0xFF181822), Color(0xFF121218)))
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 3.5.dp)
                    .background(rowBg, rowShape)
                    .border(if (idx == 0) 1.2.dp else 0.7.dp, rankCol.copy(alpha = if (idx == 0) 0.85f else 0.4f), rowShape)
                    .padding(horizontal = 14.dp, vertical = 7.dp)
            ) {
                Text(
                    text = "#${idx + 1}",
                    color = rankCol,
                    fontSize = 15.sp,
                    fontFamily = androidx.compose.ui.text.font.FontFamily.Serif,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier.width(34.dp)
                )
                PlayerAvatarMedallion(
                    avatarBase64 = ps.player.selfieBase64,
                    avatarName = ps.player.avatar,
                    playerName = ps.player.name,
                    ringColor = pawnColorToCompose(pColor),
                    isActive = idx == 0,
                    size = 34.dp
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = ps.player.name.uppercase(),
                        color = if (idx == 0) GoldLight else Color.White,
                        fontSize = 15.sp,
                        fontFamily = androidx.compose.ui.text.font.FontFamily.Serif,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                    if (alcootestMode) {
                        Text(
                            text = String.format(Locale.FRANCE, "Alcootest %.2f g/L", ps.bacLevel),
                            color = Color(0xFFB6B8C4),
                            fontSize = 11.sp
                        )
                    }
                }
                val c = if (ps.drinksCount <= 1) "gorgée" else "gorgées"
                Text(
                    text = "${ps.drinksCount} $c",
                    color = rankCol,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Black
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = "L'hôte peut lancer la manche suivante ou retourner au salon.",
            color = Color(0xFFB8B8C4),
            fontSize = 12.5.sp,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
    }
}

@Composable
private fun PauseDisconnectOverlay(
    disconnectedPlayers: List<String>,
    modifier: Modifier = Modifier
) {
    val plaqueShape = CutCornerShape(10.dp)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .width(500.dp)
            .shadow(32.dp, plaqueShape)
            .background(Color(0xFA0A0A0D), plaqueShape)
            .border(2.dp, GoldPrimary, plaqueShape)
            .padding(4.dp)
            .border(0.5.dp, GoldLight.copy(alpha = 0.6f), plaqueShape)
            .padding(horizontal = 28.dp, vertical = 24.dp)
    ) {
        Text(
            text = "PARTIE EN PAUSE",
            color = GoldPrimary,
            fontSize = 22.sp,
            fontFamily = androidx.compose.ui.text.font.FontFamily.Serif,
            fontWeight = FontWeight.Black,
            letterSpacing = 2.sp
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = "Déconnexion : ${disconnectedPlayers.joinToString(", ")}",
            color = Color(0xFFF5E6C8),
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "En attente de reconnexion…\nL'hôte peut disqualifier le joueur depuis son téléphone.",
            color = Color(0xFFD6CFC2),
            fontSize = 14.sp,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            lineHeight = 20.sp
        )
    }
}

@Composable
private fun BottomPlayerPlaques(
    players: List<DrunkopolyPlayerState>,
    currentTurnIndex: Int,
    alcootestMode: Boolean,
    modifier: Modifier = Modifier
) {
    val compact = players.size >= 5
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 14.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        players.take(6).forEachIndexed { idx, p ->
            val isActive = idx == currentTurnIndex
            val outerBorder = if (isActive) Color(0xFFFFEE93) else Color(0xFF4A3D24)
            val innerBorder = if (isActive) GoldLight.copy(alpha = 0.85f) else Color(0x408C7340)
            val pColor = DrunkopolyAssets.pawnColorForPlayerColor(p.player.color)
            val plaqueShape = CutCornerShape(7.dp)

            var prevDrinks by remember(p.player.id) { mutableIntStateOf(p.drinksCount) }
            var deltaBadge by remember(p.player.id) { mutableIntStateOf(0) }
            LaunchedEffect(p.drinksCount) {
                val diff = p.drinksCount - prevDrinks
                if (diff > 0) {
                    deltaBadge = diff
                    prevDrinks = p.drinksCount
                    delay(2000)
                    deltaBadge = 0
                } else {
                    prevDrinks = p.drinksCount
                }
            }

            Box(
                contentAlignment = Alignment.CenterStart,
                modifier = Modifier
                    .then(
                        when {
                            compact -> Modifier.weight(1f).widthIn(min = 120.dp, max = 168.dp)
                            players.size >= 4 -> Modifier.weight(1f).widthIn(min = 152.dp, max = 232.dp)
                            else -> Modifier.widthIn(min = 152.dp, max = 248.dp)
                        }
                    )
                    .graphicsLayer {
                        scaleX = if (isActive) 1.05f else 1.0f
                        scaleY = if (isActive) 1.05f else 1.0f
                    }
            ) {
                // Beveled double-gold Art Deco plaque
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = if (compact) 11.dp else 18.dp)
                        .shadow(
                            elevation = if (isActive) 22.dp else 8.dp,
                            shape = plaqueShape,
                            ambientColor = if (isActive) Color(0xFFFFEE93) else Color.Black,
                            spotColor = if (isActive) Color(0xFFFFEE93) else Color.Black
                        )
                        .background(
                            Brush.horizontalGradient(
                                if (isActive) listOf(Color(0x52D4AF37), Color(0xF018130B))
                                else listOf(Color(0xE60A0A0D), Color(0xE60A0A0D))
                            ),
                            plaqueShape
                        )
                        .border(if (isActive) 2.2.dp else 0.9.dp, outerBorder, plaqueShape)
                        .padding(2.dp)
                        .border(0.5.dp, innerBorder, plaqueShape)
                        .padding(
                            start = if (compact) 21.dp else 28.dp,
                            end = if (compact) 4.dp else 10.dp,
                            top = if (compact) 4.dp else 5.dp,
                            bottom = if (compact) 4.dp else 5.dp
                        )
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = p.player.name,
                                color = if (isActive) Color(0xFFFFF6DC) else Color(0xFFD6CFC2),
                                fontSize = if (compact) 11.sp else 13.5.sp,
                                fontFamily = androidx.compose.ui.text.font.FontFamily.Serif,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = if (compact) 0.2.sp else 0.8.sp,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (isActive) {
                                Text(
                                    text = "TOUR",
                                    color = Color(0xFF14110A),
                                    fontSize = if (compact) 7.sp else 8.sp,
                                    fontWeight = FontWeight.Black,
                                    letterSpacing = 0.4.sp,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier
                                        .background(Color(0xFFFFEE93), RoundedCornerShape(3.dp))
                                        .padding(horizontal = 3.dp, vertical = 1.dp)
                                )
                            }
                        }
                        if (p.aaTurnsLeft > 0 || p.curseTurnsLeft > 0 || alcootestMode) {
                            Spacer(Modifier.height(2.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (p.aaTurnsLeft > 0) {
                                    Text(
                                        text = "AA",
                                        color = Color(0xFF09090B),
                                        fontSize = 8.5.sp,
                                        fontWeight = FontWeight.Black,
                                        modifier = Modifier
                                            .background(GoldPrimary, RoundedCornerShape(3.dp))
                                            .padding(horizontal = 4.dp, vertical = 1.dp)
                                    )
                                }
                                if (p.curseTurnsLeft > 0) {
                                    Text(
                                        text = "MALÉD. ${p.curseTurnsLeft}",
                                        color = GoldLight,
                                        fontSize = 8.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        modifier = Modifier
                                            .background(Color(0xFF3B2810), RoundedCornerShape(3.dp))
                                            .border(0.5.dp, GoldPrimary, RoundedCornerShape(3.dp))
                                            .padding(horizontal = 4.dp, vertical = 1.dp)
                                    )
                                }
                                if (alcootestMode) {
                                    val bacBg = when {
                                        p.bacLevel >= 1.2f -> Color(0xFF991B1B)
                                        p.bacLevel >= 0.6f -> Color(0xFF92400E)
                                        else -> Color(0xFF065F46)
                                    }
                                    val bacBorder = when {
                                        p.bacLevel >= 1.2f -> Color(0xFFFCA5A5)
                                        p.bacLevel >= 0.6f -> Color(0xFFFDE68A)
                                        else -> Color(0xFF6EE7B7)
                                    }
                                    Text(
                                        text = String.format(Locale.FRANCE, "%.2f g/L", p.bacLevel),
                                        color = Color(0xFFFFF8EB),
                                        fontSize = 8.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        maxLines = 1,
                                        modifier = Modifier
                                            .background(bacBg, RoundedCornerShape(4.dp))
                                            .border(0.7.dp, bacBorder, RoundedCornerShape(4.dp))
                                            .padding(horizontal = 5.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.width(if (compact) 4.dp else 10.dp))
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(if (compact) 22.dp else 26.dp)
                            .background(GoldPrimary.copy(alpha = if (isActive) 0.7f else 0.35f))
                    )
                    Spacer(Modifier.width(if (compact) 4.dp else 10.dp))

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "${p.drinksCount}",
                            color = GoldPrimary,
                            fontSize = if (compact) 15.sp else 18.sp,
                            fontWeight = FontWeight.Black,
                            lineHeight = if (compact) 15.sp else 18.sp
                        )
                        Text(
                            text = if (p.drinksCount <= 1) "gorgée" else "gorgées",
                            color = Color(0xFFD6CFC2).copy(alpha = 0.75f),
                            fontSize = if (compact) 8.sp else 9.sp,
                            letterSpacing = 0.3.sp,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                // Overlapping avatar medallion on the left
                PlayerAvatarMedallion(
                    avatarBase64 = p.player.selfieBase64,
                    avatarName = p.player.avatar,
                    playerName = p.player.name,
                    ringColor = pawnColorToCompose(pColor),
                    isActive = isActive,
                    size = if (compact) 30.dp else 44.dp
                )

                androidx.compose.animation.AnimatedVisibility(
                    visible = deltaBadge > 0,
                    enter = fadeIn() + scaleIn(),
                    exit = fadeOut() + scaleOut(),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 6.dp, y = (-12).dp)
                ) {
                    Box(
                        modifier = Modifier
                            .background(GoldPrimary, CircleShape)
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "+$deltaBadge",
                            color = Color.Black,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Black
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayerAvatarMedallion(
    avatarBase64: String? = null,
    avatarName: String,
    playerName: String,
    ringColor: Color,
    isActive: Boolean,
    size: androidx.compose.ui.unit.Dp
) {
    val context = LocalContext.current
    val bmp = remember(avatarBase64, avatarName) {
        decodeBase64Bitmap(avatarBase64)
            ?: DrunkopolyAssets.loadImageBitmap(context, "tv/tex/${avatarName}.jpg", opaque = true)
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(size)
            .shadow(
                elevation = if (isActive) 14.dp else 6.dp,
                shape = CircleShape,
                ambientColor = if (isActive) GoldPrimary else Color.Black,
                spotColor = if (isActive) GoldPrimary else Color.Black
            )
            .clip(CircleShape)
            .background(Color(0xFF0A0A0D))
            .border(2.5.dp, ringColor, CircleShape)
            .padding(if (isActive) 2.5.dp else 1.5.dp)
            .then(
                if (isActive) Modifier.border(1.dp, GoldPrimary, CircleShape) else Modifier
            )
    ) {
        if (bmp != null) {
            Image(
                bitmap = bmp,
                contentDescription = playerName,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
            )
        } else {
            Text(
                text = playerName.take(1).uppercase(),
                color = GoldLight,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun AnimatedBoardPawn(
    player: DrunkopolyPlayerState,
    activeCam: Int,
    targetX: Float,
    targetY: Float,
    pawnLayout: PawnLayout,
    pawnSizeDp: Dp = 56.dp,
    isActive: Boolean
) {
    val density = androidx.compose.ui.platform.LocalDensity.current
    val pawnWidthPx = with(density) { pawnSizeDp.toPx() }
    val pawnHeightPx = pawnWidthPx * (640f / 512f)
    val hopHeightPx = with(density) { 24.dp.toPx() }
    val shadowHeightPx = with(density) { 12.dp.toPx() }

    val animX = remember { Animatable(targetX) }
    val animY = remember { Animatable(targetY) }
    val hopProgress = remember { Animatable(0f) }
    var lastPos by remember { mutableIntStateOf(player.position) }

    LaunchedEffect(targetX, targetY, player.position) {
        val moved = player.position != lastPos
        lastPos = player.position
        launch {
            animX.animateTo(targetX, tween(durationMillis = 220, easing = FastOutSlowInEasing))
        }
        launch {
            animY.animateTo(targetY, tween(durationMillis = 220, easing = FastOutSlowInEasing))
        }
        if (moved) {
            launch {
                hopProgress.snapTo(0f)
                hopProgress.animateTo(1f, tween(durationMillis = 220, easing = LinearEasing))
                hopProgress.snapTo(0f)
            }
        }
    }

    val arc = sin(hopProgress.value * PI).toFloat().coerceIn(0f, 1f)
    val hopLiftPx = arc * hopHeightPx
    val pawnCam = activeCam % 4
    val colorName = DrunkopolyAssets.pawnColorForPlayerColor(player.player.color)

    // Anneau lumineux doré sous le socle du pion actif (zéro disque jaune plat au-dessus de la tête)
    if (isActive) {
        Box(
            modifier = Modifier
                .offset {
                    IntOffset(
                        (animX.value - pawnWidthPx * 0.44f).toInt(),
                        (animY.value - with(density) { 10.dp.toPx() }).toInt()
                    )
                }
                .size(width = pawnSizeDp * 0.88f, height = 20.dp)
                .background(
                    Brush.radialGradient(
                        listOf(Color(0x99F6DC86), Color(0x44D4AF37), Color.Transparent)
                    ),
                    CircleShape
                )
                .border(1.5.dp, Color(0xFFF3D078), CircleShape)
        )
    }

    // Perspective ground shadow beneath pedestal base anchors the pawn physically to the 3D tile
    Box(
        modifier = Modifier
            .offset {
                IntOffset(
                    (animX.value - pawnWidthPx * 0.34f).toInt(),
                    (animY.value - shadowHeightPx * 0.42f).toInt()
                )
            }
            .size(width = pawnSizeDp * 0.68f, height = 12.dp)
            .graphicsLayer {
                val s = 1f - 0.28f * arc
                scaleX = s
                scaleY = s
                alpha = 0.80f - 0.30f * arc
            }
            .background(
                Brush.radialGradient(
                    listOf(Color(0xEE000000), Color(0x88000000), Color.Transparent)
                ),
                CircleShape
            )
    )

    // Pawn pedestal inside the 512x640 sprite ends at y ~ 0.903*H (9.7% bottom pad), so 0.895f anchors the pedestal base onto (animX, animY)
    Box(
        modifier = Modifier
            .offset {
                IntOffset(
                    (animX.value - pawnWidthPx / 2f).toInt(),
                    (animY.value - pawnHeightPx * 0.895f - hopLiftPx).toInt()
                )
            }
            .size(width = pawnSizeDp, height = pawnSizeDp * (640f / 512f))
            .graphicsLayer {
                scaleY = 1f + 0.06f * arc
                scaleX = 1f - 0.03f * arc
            }
    ) {
        SelfiePawn(
            colorName = colorName,
            pawnCam = pawnCam,
            avatarBase64 = player.player.selfieBase64,
            avatarName = player.player.avatar,
            playerName = player.player.name,
            pawnLayout = pawnLayout,
            isActive = isActive
        )
    }
}

@Composable
private fun SelfiePawn(
    colorName: String,
    pawnCam: Int,
    avatarBase64: String?,
    avatarName: String,
    playerName: String,
    pawnLayout: PawnLayout,
    isActive: Boolean
) {
    val context = LocalContext.current
    val pawnBitmap = remember(colorName, pawnCam) {
        DrunkopolyAssets.loadImageBitmap(context, "pawns/pawn_${colorName}_cam_${pawnCam}.webp")
    }
    val selfieBitmap = remember(avatarBase64, avatarName) {
        decodeBase64Bitmap(avatarBase64)
            ?: DrunkopolyAssets.loadImageBitmap(context, "tv/tex/${avatarName}.jpg", opaque = true)
    }
    val camInfo = pawnLayout.cameras["cam_$pawnCam"] ?: pawnLayout.cameras["cam_0"]

    Box(modifier = Modifier.fillMaxSize()) {
        if (camInfo != null) {
            val cxNorm = camInfo.selfie_center.x / 512f
            val cyNorm = camInfo.selfie_center.y / 640f
            val rNorm = camInfo.selfie_radius_px / 512f

            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val diameter = maxWidth * (rNorm * 2f)
                val offsetX = maxWidth * cxNorm - diameter / 2f
                val offsetY = maxHeight * cyNorm - diameter / 2f

                Box(
                    modifier = Modifier
                        .offset(x = offsetX, y = offsetY)
                        .size(diameter)
                        .clip(CircleShape)
                        .background(Color(0xFF1A1A24)),
                    contentAlignment = Alignment.Center
                ) {
                    if (selfieBitmap != null) {
                        Image(
                            bitmap = selfieBitmap,
                            contentDescription = playerName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Text(
                            text = playerName.take(1).uppercase(),
                            color = GoldLight,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        if (pawnBitmap != null) {
            Image(
                bitmap = pawnBitmap,
                contentDescription = "$playerName pawn",
                contentScale = ContentScale.FillBounds,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TileCloseUpCard(tile: BoardTile, state: DrunkopolyState, pawnLayout: PawnLayout) {
    val context = LocalContext.current
    val plaqueShape = CutCornerShape(12.dp)
    val chipShape = CutCornerShape(6.dp)
    val categoryLabel = when (tile.type) {
        TileType.AA -> "ALCOOLIQUES ANONYMES"
        TileType.BONNE_DESCENTE, TileType.BISTRO -> "CASE SPÉCIALE"
        TileType.COLORS_DRINK, TileType.COLORS_EXEMPT -> "RÈGLE DE COULEUR"
        TileType.MOVE_BACK, TileType.RETURN_DEPART, TileType.RETURN_LAST_POS, TileType.SWAP_LAST, TileType.MOVE_FORWARD_CHOICE, TileType.DRINK_AND_ADVANCE -> "MOUVEMENT"
        TileType.NO_ONE_DRINKS, TileType.DEPART -> "SÉCURITÉ"
        TileType.DRINK_SELF -> "PÉNALITÉ GORGÉE"
        TileType.GIVE_DRINKS, TileType.CHOOSE_DRINKER_3 -> "DISTRIBUTION"
        TileType.ALL_DRINK, TileType.ALL_EXCEPT_SELF, TileType.NEIGHBOR_LEFT, TileType.NEIGHBOR_RIGHT, TileType.NEIGHBORS_BOTH -> "TORNADE APÉRO"
        else -> "ACTION DE CASE"
    }
    val hasAnyDrinker = state.validations.any { it.drinks > 0 }
    val drinkerCount = state.validations.count { it.drinks > 0 }
    val tileArtPath = when (tile.type) {
        TileType.DEPART -> "tv/tex/v2_corner_depart.jpg"
        TileType.AA -> "tv/tex/v2_corner_aa.jpg"
        TileType.BONNE_DESCENTE -> "tv/tex/v2_corner_bonne_descente.jpg"
        TileType.BISTRO -> "tv/tex/v2_corner_bistro.jpg"
        TileType.NO_ONE_DRINKS -> "tv/tex/v2_action_safe_water.jpg"
        TileType.COLORS_EXEMPT -> if (!hasAnyDrinker) {
            "tv/tex/v2_action_safe_water.jpg"
        } else if (drinkerCount >= 2) {
            "tv/tex/v2_drink_shots.jpg"
        } else {
            "tv/tex/v2_drink_whisky.jpg"
        }
        TileType.MOVE_BACK -> "tv/tex/v2_action_arrow_back.jpg"
        TileType.RETURN_DEPART -> "tv/tex/v2_action_home_lantern.jpg"
        TileType.RETURN_LAST_POS -> "tv/tex/v2_action_rewind_clock.jpg"
        TileType.SWAP_LAST -> "tv/tex/v2_tile_swap.jpg"
        TileType.MOVE_FORWARD_CHOICE, TileType.DRINK_AND_ADVANCE -> "tv/tex/v2_action_arrow_fwd.jpg"
        TileType.CARD -> "tv/tex/v2_tile_card.jpg"
        TileType.ALL_DRINK, TileType.ALL_EXCEPT_SELF, TileType.NEIGHBORS_BOTH -> "tv/tex/v2_drink_shots.jpg"
        TileType.GIVE_DRINKS, TileType.CHOOSE_DRINKER_3 -> "tv/tex/v2_drink_cocktail_duo.jpg"
        else -> "tv/tex/v2_drink_whisky.jpg"
    }
    val tileArtBmp = remember(tileArtPath) { DrunkopolyAssets.loadImageBitmap(context, tileArtPath) }
    val rawActionLine = state.validations.firstOrNull()?.message
        ?: tile.subtitle.ifBlank { state.statusBanner }
    val activeNm = state.currentPlayer?.player?.name ?: "Le joueur"
    val actionLine = rawActionLine
        .replace("→ Bois ", "\n$activeNm boit ")
        .replace(" → Bois ", "\n$activeNm boit ")
        .let { if (it.startsWith("Bois ")) "$activeNm boit " + it.removePrefix("Bois ") else it }
        .replace(Regex("(\\d+)\\s+(coup|coups|gorgée|gorgées|tour|tours|case|cases)"), "$1\u00A0$2")
    val titleUp = tile.title.uppercase()
    val avoidDupTitle = rawActionLine.contains(tile.title, ignoreCase = true) ||
        (tile.type == TileType.DRINK_SELF && rawActionLine.contains("coup", ignoreCase = true))

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .padding(bottom = 104.dp)
            .width(440.dp)
            .shadow(36.dp, plaqueShape, ambientColor = GoldPrimary, spotColor = GoldPrimary)
            .background(
                Brush.radialGradient(listOf(Color(0xFA1F1A12), Color(0xFA100E14), Color(0xFA09090C))),
                plaqueShape
            )
            .border(1.5.dp, GoldPrimary, plaqueShape)
            .padding(4.dp)
            .border(0.75.dp, GoldLight.copy(alpha = 0.55f), plaqueShape)
            .padding(horizontal = 24.dp, vertical = 14.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .background(Color(0xFF191510), RoundedCornerShape(999.dp))
                .border(0.8.dp, GoldPrimary.copy(alpha = 0.65f), RoundedCornerShape(999.dp))
                .padding(horizontal = 14.dp, vertical = 4.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .graphicsLayer { rotationZ = 45f }
                    .background(GoldLight)
            )
            Text(
                text = "CASE ${tile.index} • $categoryLabel",
                color = GoldLight,
                fontSize = 10.5.sp,
                fontFamily = androidx.compose.ui.text.font.FontFamily.Serif,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.6.sp
            )
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .graphicsLayer { rotationZ = 45f }
                    .background(GoldLight)
            )
        }

        if (tileArtBmp != null) {
            Spacer(Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .size(width = 128.dp, height = 74.dp)
                    .shadow(12.dp, CutCornerShape(8.dp))
                    .clip(CutCornerShape(8.dp))
                    .border(1.2.dp, GoldPrimary.copy(alpha = 0.85f), CutCornerShape(8.dp))
            ) {
                Image(
                    bitmap = tileArtBmp,
                    contentDescription = tile.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        if (!avoidDupTitle) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = titleUp,
                color = GoldPrimary,
                fontSize = 22.sp,
                fontFamily = androidx.compose.ui.text.font.FontFamily.Serif,
                fontWeight = FontWeight.Black,
                letterSpacing = 1.5.sp,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
        }
        Spacer(Modifier.height(10.dp))
        ArtDecoDivider(modifier = Modifier.fillMaxWidth(0.55f))
        Spacer(Modifier.height(10.dp))
        Text(
            text = actionLine,
            color = Color(0xFFFDF8EA),
            fontSize = if (avoidDupTitle) 22.sp else 19.sp,
            fontFamily = androidx.compose.ui.text.font.FontFamily.Serif,
            fontWeight = FontWeight.Bold,
            lineHeight = 26.sp,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
        val drinkerIds = state.validations.filter { it.drinks > 0 }.map { it.playerId }.toSet()
        val relevantIds = drinkerIds.ifEmpty {
            state.validations.map { it.playerId }.toSet().ifEmpty {
                listOfNotNull(state.choicePrompt?.playerId ?: state.currentPlayer?.player?.id).toSet()
            }
        }
        val shownPlayers = state.players.mapIndexedNotNull { idx, p ->
            if (p.player.id in relevantIds) idx to p else null
        }
        if (shownPlayers.isNotEmpty()) {
            Spacer(Modifier.height(14.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                shownPlayers.forEach { (_, p) ->
                    val isDrinker = p.player.id in drinkerIds || (drinkerIds.isEmpty() && p.player.id == state.currentPlayer?.player?.id)
                    val pCol = DrunkopolyAssets.pawnColorForPlayerColor(p.player.color)
                    val pColorCompose = pawnColorToCompose(pCol)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .background(
                                if (isDrinker) Color(0xFF231C11) else Color(0xFF14141B),
                                chipShape
                            )
                            .border(
                                width = if (isDrinker) 1.2.dp else 0.7.dp,
                                color = if (isDrinker) GoldPrimary else pColorCompose.copy(alpha = 0.6f),
                                shape = chipShape
                            )
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        PlayerAvatarMedallion(
                            avatarBase64 = p.player.selfieBase64,
                            avatarName = p.player.avatar,
                            playerName = p.player.name,
                            ringColor = pColorCompose,
                            isActive = isDrinker,
                            size = 24.dp
                        )
                        Spacer(Modifier.width(7.dp))
                        Text(
                            text = p.player.name,
                            color = if (isDrinker) GoldLight else Color(0xFFE6DFD2),
                            fontSize = 12.sp,
                            fontFamily = androidx.compose.ui.text.font.FontFamily.Serif,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.5.sp
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlayingCardOverlay(
    card: com.partytv.app.games.drunkopoly.PlayingCard,
    cardStep: Int,
    state: DrunkopolyState
) {
    val context = LocalContext.current
    val baseBmp = remember { DrunkopolyAssets.loadImageBitmap(context, "cards_kit/sprites/carte_base_vierge.png") }
    val backBmp = remember { DrunkopolyAssets.loadImageBitmap(context, "cards_kit/sprites/dos_de_carte.jpg") }

    val suit = when (card.suit) {
        com.partytv.app.games.drunkopoly.CardSuit.HEARTS -> CardSuit.COEUR
        com.partytv.app.games.drunkopoly.CardSuit.DIAMONDS -> CardSuit.CARREAU
        com.partytv.app.games.drunkopoly.CardSuit.CLUBS -> CardSuit.TREFLE
        com.partytv.app.games.drunkopoly.CardSuit.SPADES -> CardSuit.PIQUE
    }
    val rank = when (card.rank.uppercase()) {
        "2" -> CardRank.R2
        "3" -> CardRank.R3
        "4" -> CardRank.R4
        "5" -> CardRank.R5
        "6" -> CardRank.R6
        "7" -> CardRank.R7
        "8" -> CardRank.R8
        "9" -> CardRank.R9
        "10" -> CardRank.R10
        "J", "V" -> CardRank.V
        "Q", "D" -> CardRank.D
        "K", "R" -> CardRank.R
        "A" -> CardRank.A
        "JOKER" -> CardRank.J
        else -> CardRank.R1
    }
    val suitFile = when (suit) {
        CardSuit.PIQUE -> "suit_pique.png"
        CardSuit.COEUR -> "suit_coeur.png"
        CardSuit.CARREAU -> "suit_carreau.png"
        CardSuit.TREFLE -> "suit_trefle.png"
    }
    val rankFile = when (rank) {
        CardRank.R1 -> "rank_1.png"
        CardRank.R2 -> "rank_2.png"
        CardRank.R3 -> "rank_3.png"
        CardRank.R4 -> "rank_4.png"
        CardRank.R5 -> "rank_5.png"
        CardRank.R6 -> "rank_6.png"
        CardRank.R7 -> "rank_7.png"
        CardRank.R8 -> "rank_8.png"
        CardRank.R9 -> "rank_9.png"
        CardRank.R10 -> "rank_10.png"
        CardRank.V -> "rank_V.png"
        CardRank.D -> "rank_D.png"
        CardRank.R -> "rank_R.png"
        CardRank.A -> "rank_A.png"
        CardRank.J -> "rank_J.png"
    }
    val charFile = when (rank) {
        CardRank.V -> "char_valet.png"
        CardRank.D -> "char_dame.png"
        CardRank.R -> "char_roi.png"
        CardRank.J -> "char_joker.png"
        else -> null
    }

    val suitBmp = remember(suitFile) { DrunkopolyAssets.loadImageBitmap(context, "cards_kit/sprites/$suitFile") }
    val rankBmp = remember(rankFile) { DrunkopolyAssets.loadImageBitmap(context, "cards_kit/sprites/$rankFile") }
    val charBmp = remember(charFile) { charFile?.let { DrunkopolyAssets.loadImageBitmap(context, "cards_kit/sprites/$it") } }

    val targetRot = when (cardStep) {
        0 -> 0f
        1 -> 180f
        else -> 360f
    }
    val animRot by animateFloatAsState(
        targetValue = targetRot,
        animationSpec = tween(durationMillis = 600, easing = FastOutSlowInEasing),
        label = "card3StepFlip"
    )
    val density = androidx.compose.ui.platform.LocalDensity.current.density

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .height(356.dp)
            .aspectRatio(2f / 3f)
            .graphicsLayer {
                rotationY = animRot
                cameraDistance = 14f * density
            }
            .shadow(28.dp, RoundedCornerShape(18.dp))
    ) {
        when {
            animRot < 90f -> {
                // État 1 : Dos de carte officiel
                if (backBmp != null) {
                    Image(
                        bitmap = backBmp,
                        contentDescription = "Dos de carte",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(18.dp))
                            .border(2.dp, GoldPrimary, RoundedCornerShape(18.dp))
                    )
                }
            }
            animRot < 270f -> {
                // État 2 : Carte illustrée assemblée avec cards_kit/ + bordure or biseautée Art Déco
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { scaleX = -1f }
                        .clip(CutCornerShape(14.dp))
                        .background(Color(0xFF0A0A0D))
                        .border(2.dp, GoldPrimary, CutCornerShape(14.dp))
                ) {
                    if (baseBmp != null && rankBmp != null) {
                        PlayingCard(
                            suit = suit,
                            rank = rank,
                            basePainter = BitmapPainter(baseBmp),
                            rankPainter = BitmapPainter(rankBmp),
                            suitPainter = suitBmp?.let { BitmapPainter(it) },
                            characterPainter = charBmp?.let { BitmapPainter(it) },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
            else -> {
                // État 3 : Règle inscrite sur la carte vierge du kit + bordure or biseautée Art Déco
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CutCornerShape(14.dp))
                        .background(Color(0xFF0A0A0D))
                        .border(2.dp, GoldPrimary, CutCornerShape(14.dp))
                ) {
                    if (baseBmp != null) {
                        Image(
                            bitmap = baseBmp,
                            contentDescription = null,
                            contentScale = ContentScale.FillBounds,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceEvenly,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 26.dp, vertical = 20.dp)
                    ) {
                        // Rappel compact en haut : rang + sprite enseigne (jamais d'emoji Unicode)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .background(Color(0xDC0D0C10), RoundedCornerShape(999.dp))
                                .border(1.dp, GoldPrimary, RoundedCornerShape(999.dp))
                                .padding(horizontal = 14.dp, vertical = 5.dp)
                        ) {
                            if (rankBmp != null) {
                                Image(
                                    bitmap = rankBmp,
                                    contentDescription = card.rank,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            if (suitBmp != null) {
                                Image(
                                    bitmap = suitBmp,
                                    contentDescription = card.suit.name,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        // Règle centrale encadrée d'un cartouche sombre doré (sans vide noir)
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.radialGradient(listOf(Color(0xFF1C170F), Color(0xCC0D0C10))),
                                    CutCornerShape(8.dp)
                                )
                                .border(0.7.dp, GoldPrimary.copy(alpha = 0.45f), CutCornerShape(8.dp))
                                .padding(horizontal = 12.dp, vertical = 14.dp)
                        ) {
                            ArtDecoDivider(modifier = Modifier.fillMaxWidth(0.75f))
                            Text(
                                text = card.ruleText.replace(
                                    Regex("(\\d+)\\s+(coup|coups|gorgée|gorgées|tour|tours|case|cases)"),
                                    "$1\u00A0$2"
                                ),
                                color = Color(0xFFFDF5DC),
                                fontSize = 17.5.sp,
                                fontFamily = androidx.compose.ui.text.font.FontFamily.Serif,
                                fontWeight = FontWeight.Bold,
                                lineHeight = 23.sp,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                            ArtDecoDivider(modifier = Modifier.fillMaxWidth(0.75f))
                        }

                        // Mini médaillons ciblés des joueurs concernés (sans mettre en valeur un non-buveur)
                        val cardDrinkers = state.validations.filter { it.drinks > 0 }.map { it.playerId }.toSet()
                        val cardTargets = cardDrinkers.ifEmpty {
                            state.validations.map { it.playerId }.toSet().ifEmpty {
                                listOfNotNull(state.currentPlayer?.player?.id).toSet()
                            }
                        }
                        val cardShown = state.players.filter { it.player.id in cardTargets }
                        if (cardShown.isNotEmpty()) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                val pillShape = CutCornerShape(6.dp)
                                cardShown.forEach { p ->
                                    val isAffected = p.player.id in cardDrinkers || (cardDrinkers.isEmpty() && p.player.id == state.currentPlayer?.player?.id)
                                    val pCol = pawnColorToCompose(DrunkopolyAssets.pawnColorForPlayerColor(p.player.color))
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .background(if (isAffected) Color(0xFF281F0E) else Color(0xD9121218), pillShape)
                                            .border(1.dp, if (isAffected) GoldPrimary else pCol.copy(alpha = 0.7f), pillShape)
                                            .padding(horizontal = 9.dp, vertical = 4.dp)
                                    ) {
                                        PlayerAvatarMedallion(
                                            avatarBase64 = p.player.selfieBase64,
                                            avatarName = p.player.avatar,
                                            playerName = p.player.name,
                                            ringColor = pCol,
                                            isActive = isAffected,
                                            size = 24.dp
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = p.player.name,
                                            color = if (isAffected) GoldLight else Color(0xFFF1EDE2),
                                            fontSize = 12.sp,
                                            fontFamily = androidx.compose.ui.text.font.FontFamily.Serif,
                                            fontWeight = FontWeight.Bold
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
}

private fun pawnColorToCompose(colorName: String): Color = when (colorName) {
    "purple" -> Color(0xFF9B51E0)
    "yellow" -> Color(0xFFF2C94C)
    "red" -> Color(0xFFEB5757)
    "blue" -> Color(0xFF2F80ED)
    "green" -> Color(0xFF27AE60)
    else -> Color(0xFFE0E0E0)
}

private fun decodeBase64Bitmap(base64: String?): ImageBitmap? {
    if (base64.isNullOrBlank()) return null
    return try {
        val clean = base64.substringAfter("base64,", base64)
        val bytes = Base64.decode(clean, Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
    } catch (_: Exception) {
        null
    }
}
