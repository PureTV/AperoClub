package com.partytv.app.ui

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.delay
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.partytv.app.R
import com.partytv.app.core.Player
import com.partytv.app.core.QrCodeGenerator
import com.partytv.app.core.UpdateStatus
import com.partytv.app.core.UpdateUiState

private data class LobbyGameItem(
    val id: String,
    val titleLeft: String,
    val titleRight: String,
    val tileTitle: String,
    val coverRes: Int = 0,
    val backdropRes: Int = 0,
    val badges: List<String> = emptyList(),
    val tagline: String = "",
    val locked: Boolean = false
)

@Composable
fun LobbyScreen(
    serverUrl: String,
    players: List<Player>,
    selectedGameId: String = "drunkopoly",
    pokerFormat: String = "normal",
    onSelectGame: (String) -> Unit = {},
    updateState: UpdateUiState = UpdateUiState(),
    onOpenUpdateModal: () -> Unit = {},
    onCheckUpdate: () -> Unit = {},
    onInstallUpdate: () -> Unit = {},
    onDismissUpdateModal: () -> Unit = {}
) {
    val qrBitmap = remember(serverUrl) { QrCodeGenerator.generateQrBitmap(serverUrl, 512) }
    val shortHost = remember(serverUrl) { serverUrl.removePrefix("http://") }
    val maxPlayers = when (selectedGameId) {
        "poker", "undercover", "blindtest", "sans_gene", "picasso", "mieux_avant" -> 12
        "dix_cord" -> 11
        "solo", "casse_royal", "bancal" -> 8
        else -> 6
    }
    val fmtLabel = when (pokerFormat) {
        "flash" -> "FLASH"
        "cash" -> "CASH GAME"
        else -> "NORMAL"
    }

    val games = remember(fmtLabel) {
        listOf(
            LobbyGameItem(
                id = "drunkopoly",
                titleLeft = "DRUNK",
                titleRight = "OPOLY",
                tileTitle = "Drunkopoly",
                coverRes = R.drawable.sign_drunkopoly,
                backdropRes = R.drawable.bg_hero_drunkopoly,
                badges = listOf("2–6 JOUEURS", "PLATEAU 4K & DÉ 3D", "CARTES & GAGES"),
                tagline = "Plateau 4K, dé 3D et cartes piégées : avance case par case et relève les défis jusqu'au Départ."
            ),
            LobbyGameItem(
                id = "poker",
                titleLeft = "POKER",
                titleRight = "",
                tileTitle = "Poker Royale",
                coverRes = R.drawable.cover_poker,
                backdropRes = R.drawable.bg_hero_poker,
                badges = listOf("2–12 JOUEURS", "TABLES 4K", "MODE $fmtLabel"),
                tagline = "Affrontez vos amis autour de tables de casino 4K avec jetons, blindes et aide débutant."
            ),
            LobbyGameItem(
                id = "undercover",
                titleLeft = "UNDER",
                titleRight = "COVER",
                tileTitle = "Undercover",
                coverRes = R.drawable.cover_undercover,
                backdropRes = R.drawable.bg_hero_undercover,
                badges = listOf("3–12 JOUEURS", "BLUFF & DÉDUCTION", "540+ MOTS INÉDITS"),
                tagline = "Démasquez l'intrus parmi vos agents grâce à des indices subtils et des votes sous tension."
            ),
            LobbyGameItem(
                id = "solo",
                titleLeft = "SO",
                titleRight = "LO",
                tileTitle = "Solo",
                coverRes = R.drawable.cover_solo,
                backdropRes = R.drawable.bg_hero_solo,
                badges = listOf("2–8 JOUEURS", "NÉON CLUB", "CUMUL AU CHOIX"),
                tagline = "Posez vos cartes par couleur ou symbole, enchaînez les +2/+4 et criez SOLO avant vos amis !"
            ),
            LobbyGameItem(
                id = "casse_royal",
                titleLeft = "CASSE ",
                titleRight = "ROYAL",
                tileTitle = "Casse Royal",
                coverRes = R.drawable.cover_casse_royal,
                backdropRes = R.drawable.bg_hero_casse_royal,
                badges = listOf("4–8 JOUEURS", "BLUFF & BRAQUAGE", "MODE APÉRO"),
                tagline = "Infiltre la salle des coffres, débloque les Verrous Verts et démasque les Taupes avant l'alarme !"
            ),
            LobbyGameItem(
                id = "soif_de_pouvoir",
                titleLeft = "SOIF DE ",
                titleRight = "POUVOIR",
                tileTitle = "Soif de Pouvoir",
                coverRes = R.drawable.cover_soif_de_pouvoir,
                backdropRes = R.drawable.backdrop_soif_de_pouvoir,
                badges = listOf("2–6 JOUEURS", "PLATEAU 4K", "DÉ DE RAPIDITÉ"),
                tagline = "Achetez les bars de la Rue de la Soif, lancez les enchères éclair et devenez le Roi de la Soirée !"
            ),
            LobbyGameItem(
                id = "blindtest",
                titleLeft = "BLIND ",
                titleRight = "TEST",
                tileTitle = "Blind Test",
                coverRes = R.drawable.cover_blindtest,
                backdropRes = R.drawable.backdrop_blindtest,
                badges = listOf("2–12 JOUEURS", "QCM • CLAVIER • BUZZER", "100% MUSIQUE LIVE"),
                tagline = "Reconnaissez les hits, buzzez avant vos amis et enflammez le salon en QCM, clavier ou duel oral !"
            ),
            LobbyGameItem(
                id = "sans_gene",
                titleLeft = "SANS ",
                titleRight = "GÊNE",
                tileTitle = "Sans Gêne",
                coverRes = R.drawable.cover_sans_gene,
                backdropRes = R.drawable.backdrop_sans_gene,
                badges = listOf("3–12 JOUEURS", "FAMILLE • ADULTE +18", "CARTE LIBRE"),
                tagline = "Complétez les phrases pièges avec vos pires cartes blanches et faites craquer le Patron de la manche !"
            ),
            LobbyGameItem(
                id = "picasso",
                titleLeft = "PICASSO ",
                titleRight = "DE WISH",
                tileTitle = "Picasso de Wish",
                coverRes = R.drawable.cover_picasso,
                backdropRes = R.drawable.backdrop_picasso,
                badges = listOf("2–12 JOUEURS", "TÉLÉPHONE ARABE VISUEL", "4 MODES"),
                tagline = "Dessinez au doigt, devinez les chefs-d'œuvre ratés de vos amis et éclatez de rire à la révélation !"
            ),
            LobbyGameItem(
                id = "dix_cord",
                titleLeft = "DIX-",
                titleRight = "CORD",
                tileTitle = "Dix-Cord",
                coverRes = R.drawable.cover_dix_cord,
                backdropRes = R.drawable.backdrop_dix_cord,
                badges = listOf("3–11 JOUEURS", "AMBIANCE COOPÉRATIVE", "72 THÈMES"),
                tagline = "Dosez votre réponse selon votre numéro secret de 1 à 10 et aidez le Cap'Ten à éviter les pièges !"
            ),
            LobbyGameItem(
                id = "bancal",
                titleLeft = "BAN",
                titleRight = "CAL !",
                tileTitle = "Bancal !",
                coverRes = R.drawable.cover_bancal,
                backdropRes = R.drawable.backdrop_bancal,
                badges = listOf("2–8 JOUEURS", "PHYSIQUE TEMPS RÉEL", "ATTAQUES RAPIDES"),
                tagline = "Bâtis ta tour en bric & broc jusqu'à 30 mètres et sabote tes rivaux sans tout faire tomber !"
            ),
            LobbyGameItem(
                id = "mieux_avant",
                titleLeft = "C'ÉTAIT MIEUX ",
                titleRight = "AVANT !",
                tileTitle = "C'était Mieux Avant !",
                coverRes = R.drawable.cover_mieux_avant,
                backdropRes = R.drawable.backdrop_mieux_avant,
                badges = listOf("2–12 JOUEURS", "600 HITS VARIÉTÉ FR", "1960–2019"),
                tagline = "10 hits par année, 1 seul survit ! Écoutez, votez et élisez le tube ultime de la décennie."
            ),
            LobbyGameItem(id = "soon_1", titleLeft = "", titleRight = "", tileTitle = "Prochainement", locked = true)
        )
    }

    val activeGame = games.firstOrNull { it.id == selectedGameId && !it.locked } ?: games.first()
    val shelfState = rememberLazyListState()
    LaunchedEffect(selectedGameId) {
        val idx = games.indexOfFirst { it.id == selectedGameId }
        if (idx >= 0) shelfState.animateScrollToItem(idx)
    }

    Box(modifier = Modifier.fillMaxSize().background(Color(0xFF050814))) {
        // Full-bleed Neon Club TV Hub backdrop
        Image(
            painter = painterResource(id = R.drawable.bg_lobby),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        if (activeGame.id == "sans_gene" || activeGame.id == "picasso" || activeGame.id == "dix_cord" || activeGame.id == "bancal" || activeGame.id == "mieux_avant") {
            val bgRes = when (activeGame.id) {
                "picasso" -> R.drawable.backdrop_picasso
                "dix_cord" -> R.drawable.backdrop_dix_cord
                "bancal" -> R.drawable.backdrop_bancal
                "mieux_avant" -> R.drawable.backdrop_mieux_avant
                else -> R.drawable.backdrop_sans_gene
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x5508040C))
            ) {
                Image(
                    painter = painterResource(id = bgRes),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            compositingStrategy = CompositingStrategy.Offscreen
                            scaleX = when (activeGame.id) {
                                "sans_gene" -> 0.84f
                                "dix_cord", "bancal" -> 1.0f
                                else -> 0.88f
                            }
                            scaleY = when (activeGame.id) {
                                "sans_gene" -> 0.84f
                                "dix_cord", "bancal" -> 1.0f
                                else -> 0.88f
                            }
                            translationX = when (activeGame.id) {
                                "sans_gene" -> -155f
                                "dix_cord", "bancal" -> 0f
                                else -> -230f
                            }
                            translationY = if (activeGame.id == "sans_gene") 34f else if (activeGame.id == "dix_cord" || activeGame.id == "bancal") 0f else 18f
                        }
                        .drawWithContent {
                            drawContent()
                            // Feather all 4 edges so zero rectangular seam ever appears against bg_lobby
                            drawRect(
                                brush = Brush.horizontalGradient(
                                    0.0f to Color.Transparent,
                                    0.18f to Color.Black,
                                    0.82f to Color.Black,
                                    1.0f to Color.Transparent
                                ),
                                blendMode = BlendMode.DstIn
                            )
                            drawRect(
                                brush = Brush.verticalGradient(
                                    0.0f to Color.Transparent,
                                    0.16f to Color.Black,
                                    0.84f to Color.Black,
                                    1.0f to Color.Transparent
                                ),
                                blendMode = BlendMode.DstIn
                            )
                        }
                )
            }
        }
        // Gentle left readability scrim while keeping Neon Club spotlights vibrant
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        0.0f to Color(0xCC050814),
                        0.45f to Color(0x88060A18),
                        0.75f to Color(0x30060A18),
                        1.0f to Color(0x14050814)
                    )
                )
        )
        // Bottom dark scrim for the game shelf
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.55f to Color.Transparent,
                        0.80f to Color(0xBA050814),
                        1.0f to Color(0xEB050814)
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 28.dp, bottom = 10.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // UPPER SECTION: Left (Brand + Players + Hero Spotlight) | Right (Compact QR Card)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 44.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    // Top Brand & Players Row
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            painter = painterResource(id = R.drawable.logo_apero_club),
                            contentDescription = "Apéro Club",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.height(48.dp)
                        )
                        Spacer(Modifier.width(18.dp))
                        // Smoked-glass Players Pill
                        Row(
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .clip(RoundedCornerShape(50))
                                .background(Color(0xC80B1228))
                                .border(1.dp, Color(0x6638BDF8), RoundedCornerShape(50))
                                .padding(horizontal = 14.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (players.isNotEmpty()) {
                                val shown = players.take(4)
                                Box(modifier = Modifier.width((20 + (shown.size - 1) * 14).dp).height(24.dp)) {
                                    shown.forEachIndexed { idx, p ->
                                        Box(modifier = Modifier.offset(x = (idx * 14).dp)) {
                                            PlayerToken(player = p, size = 24.dp, borderWidth = 1.5.dp)
                                        }
                                    }
                                }
                                Spacer(Modifier.width(8.dp))
                            }
                            val namesSuffix = if (players.isNotEmpty()) {
                                " · " + players.take(3).joinToString(", ") { it.name }
                            } else ""
                            val overLimit = players.size > maxPlayers
                            Text(
                                text = when {
                                    overLimit -> "${players.size} joueurs (max $maxPlayers pour ce jeu)"
                                    selectedGameId == "drunkopoly" -> {
                                        val label = if (players.size <= 1) "joueur connecté" else "joueurs connectés"
                                        "${players.size} $label$namesSuffix"
                                    }
                                    else -> "${players.size} / $maxPlayers joueurs$namesSuffix"
                                },
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (overLimit) Color(0xFFFFB74D) else Color(0xFFF3E7D2),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        OtaUpdatePillButton(
                            updateState = updateState,
                            onClick = onOpenUpdateModal
                        )
                    }

                    // Hero Spotlight Block
                    Column(modifier = Modifier.padding(vertical = 8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            if (activeGame.id == "poker") {
                                Box(
                                    modifier = Modifier
                                        .size(46.dp)
                                        .shadow(10.dp, RoundedCornerShape(14.dp), ambientColor = Color(0xFFF7CF73), spotColor = Color(0xFFF7CF73))
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Brush.verticalGradient(listOf(Color(0xFF4E2918), Color(0xFF1A0C06))))
                                        .border(1.8.dp, Color(0xFFF7CF73), RoundedCornerShape(14.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    androidx.compose.foundation.Canvas(modifier = Modifier.size(24.dp)) {
                                        val w = size.width
                                        val h = size.height
                                        val spade = androidx.compose.ui.graphics.Path().apply {
                                            moveTo(w * 0.50f, h * 0.06f)
                                            cubicTo(w * 0.14f, h * 0.34f, w * 0.04f, h * 0.58f, w * 0.24f, h * 0.72f)
                                            cubicTo(w * 0.36f, h * 0.79f, w * 0.46f, h * 0.74f, w * 0.48f, h * 0.67f)
                                            lineTo(w * 0.42f, h * 0.92f)
                                            lineTo(w * 0.58f, h * 0.92f)
                                            lineTo(w * 0.52f, h * 0.67f)
                                            cubicTo(w * 0.54f, h * 0.74f, w * 0.64f, h * 0.79f, w * 0.76f, h * 0.72f)
                                            cubicTo(w * 0.96f, h * 0.58f, w * 0.86f, h * 0.34f, w * 0.50f, h * 0.06f)
                                            close()
                                        }
                                        drawPath(spade, color = Color(0xFFF7CF73))
                                    }
                                }
                            }
                            if (activeGame.id == "picasso") {
                                Image(
                                    painter = painterResource(id = R.drawable.logo_picasso_cutout),
                                    contentDescription = "Picasso de Wish",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.height(108.dp)
                                )
                            } else if (activeGame.id == "dix_cord") {
                                Image(
                                    painter = painterResource(id = R.drawable.logo_dix_cord_cutout),
                                    contentDescription = "Dix-Cord",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.height(102.dp)
                                )
                            } else if (activeGame.id == "bancal") {
                                Image(
                                    painter = painterResource(id = R.drawable.logo_bancal_cutout),
                                    contentDescription = "Bancal !",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.height(104.dp)
                                )
                            } else {
                            Text(
                                text = buildAnnotatedString {
                                    if (activeGame.id == "poker") {
                                        withStyle(SpanStyle(color = Color(0xFFF7CF73))) {
                                            append("POKER")
                                        }
                                        withStyle(SpanStyle(color = Color(0xFFDFD2BE), fontSize = 28.sp)) {
                                            append(" ROYALE")
                                        }
                                    } else {
                                        withStyle(SpanStyle(color = Color(0xFFFFFBF2))) {
                                            append(activeGame.titleLeft)
                                        }
                                        withStyle(SpanStyle(color = Color(0xFFE5C47A))) {
                                            append(activeGame.titleRight)
                                        }
                                    }
                                },
                                fontSize = 44.sp,
                                fontFamily = FontFamily.Serif,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 2.sp,
                                style = TextStyle(
                                    shadow = Shadow(
                                        color = if (activeGame.id == "sans_gene") Color(0xCCD31B3A) else Color(0x99000000),
                                        offset = Offset(0f, 3f),
                                        blurRadius = 16f
                                    )
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            activeGame.badges.forEach { badge ->
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(Color(0xC80B1228))
                                        .border(1.dp, Color(0x6638BDF8), RoundedCornerShape(50))
                                        .padding(horizontal = 12.dp, vertical = 5.dp)
                                ) {
                                    Text(
                                        text = badge,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        letterSpacing = 1.sp,
                                        color = Color(0xFFE0F2FE)
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = activeGame.tagline,
                            fontSize = 15.sp,
                            color = Color(0xFFF3ECE0),
                            lineHeight = 22.sp,
                            style = TextStyle(
                                shadow = Shadow(
                                    color = Color(0xEB050814),
                                    offset = Offset(0f, 2f),
                                    blurRadius = 10f
                                )
                            ),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(
                                max = when (activeGame.id) {
                                    "sans_gene" -> 370.dp
                                    "bancal" -> 455.dp
                                    else -> 520.dp
                                }
                            )
                        )
                    }

                    Spacer(Modifier.height(4.dp))
                }

                Spacer(Modifier.width(24.dp))

                // Top-Right Compact QR Join Card
                Column(
                    modifier = Modifier
                        .width(184.dp)
                        .shadow(20.dp, RoundedCornerShape(20.dp), ambientColor = Color(0xFF00B4FF), spotColor = Color(0xFFE5B84B))
                        .clip(RoundedCornerShape(20.dp))
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color(0xEB101A32), Color(0xF5070B16))
                            )
                        )
                        .border(
                            1.5.dp,
                            Brush.linearGradient(
                                listOf(Color(0xFF38BDF8), Color(0xFFE5B84B), Color(0xFFFF2E6E))
                            ),
                            RoundedCornerShape(20.dp)
                        )
                        .padding(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(144.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFFFFFBF4))
                            .border(1.5.dp, Color(0xFF38BDF8), RoundedCornerShape(14.dp))
                            .padding(8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            bitmap = qrBitmap,
                            contentDescription = "QR Code",
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Scannez pour rejoindre",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFFFFF8EE),
                        maxLines = 1
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = shortHost,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color(0xFF7DD3FC),
                        maxLines = 1
                    )
                }
            }

            // BOTTOM FULL-WIDTH HORIZONTAL GAME SHELF (Fits all 6 playable games cleanly on screen)
            LazyRow(
                state = shelfState,
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 44.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items(games, key = { it.id }) { item ->
                    val isSelected = !item.locked && item.id == selectedGameId
                    if (item.locked) {
                        Box(
                            modifier = Modifier
                                .size(width = 136.dp, height = 91.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    Brush.radialGradient(
                                        colors = listOf(Color(0xDE1B2945), Color(0xF0090E1B))
                                    )
                                )
                                .border(1.2.dp, Color(0x5538BDF8), RoundedCornerShape(14.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                GoldPadlockIcon(modifier = Modifier.size(24.dp))
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = item.tileTitle,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = Color(0xFFB5A999)
                                )
                            }
                        }
                    } else {
                        val tileBorderBrush = if (isSelected) {
                            Brush.linearGradient(
                                listOf(Color(0xFF38BDF8), Color(0xFF818CF8), Color(0xFFFF2E6E))
                            )
                        } else {
                            Brush.linearGradient(
                                listOf(Color(0x4D38BDF8), Color(0x38FF2E6E))
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(width = 136.dp, height = 91.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .border(
                                    width = if (isSelected) 2.5.dp else 1.2.dp,
                                    brush = tileBorderBrush,
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .focusable()
                                .onFocusChanged { if (it.isFocused) onSelectGame(item.id) }
                                .clickable { onSelectGame(item.id) }
                        ) {
                            Image(
                                painter = painterResource(id = item.coverRes),
                                contentDescription = item.tileTitle,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            if (item.id != "soif_de_pouvoir" && item.id != "sans_gene" && item.id != "picasso" && item.id != "dix_cord" && item.id != "bancal") {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .align(Alignment.BottomCenter)
                                        .background(
                                            Brush.verticalGradient(
                                                colors = listOf(Color.Transparent, Color(0xE0050814))
                                            )
                                        )
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = item.tileTitle,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isSelected) Color(0xFF7DD3FC) else Color(0xFFF5F8FF),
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

        if (updateState.modalVisible) {
            OtaUpdateModal(
                updateState = updateState,
                onCheckUpdate = onCheckUpdate,
                onInstallUpdate = onInstallUpdate,
                onDismiss = onDismissUpdateModal
            )
        }
    }
}

@Composable
private fun OtaUpdatePillButton(
    updateState: UpdateUiState,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val hasUpdate = updateState.status == UpdateStatus.AVAILABLE ||
        updateState.status == UpdateStatus.READY_TO_INSTALL ||
        updateState.status == UpdateStatus.PERMISSION_REQUIRED
    val borderBrush = when {
        focused -> Brush.linearGradient(listOf(Color(0xFF38BDF8), Color(0xFFFF2E6E)))
        hasUpdate -> Brush.linearGradient(listOf(Color(0xFF38BDF8), Color(0xFF818CF8)))
        else -> Brush.linearGradient(listOf(Color(0x6638BDF8), Color(0x44818CF8)))
    }
    val label = when {
        hasUpdate && !updateState.remoteVersion.isNullOrBlank() -> "MAJ ${updateState.remoteVersion}"
        updateState.status == UpdateStatus.DOWNLOADING -> "MAJ ${updateState.downloadProgress}%"
        updateState.status == UpdateStatus.CHECKING -> "Vérif..."
        else -> "Mises à jour · v${updateState.currentVersion}"
    }
    Row(
        modifier = Modifier
            .scale(if (focused) 1.05f else 1f)
            .clip(RoundedCornerShape(50))
            .background(if (focused) Color(0xE8132248) else Color(0xC80B1228))
            .border(if (focused) 2.2.dp else if (hasUpdate) 1.5.dp else 1.dp, borderBrush, RoundedCornerShape(50))
            .onFocusChanged { focused = it.isFocused }
            .clickable { onClick() }
            .padding(horizontal = 13.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (hasUpdate) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xFFFF2E6E))
            )
            Spacer(Modifier.width(7.dp))
        }
        Text(
            text = label,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (hasUpdate || focused) Color(0xFF7DD3FC) else Color(0xFFCBD5E1),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun OtaUpdateModal(
    updateState: UpdateUiState,
    onCheckUpdate: () -> Unit,
    onInstallUpdate: () -> Unit,
    onDismiss: () -> Unit
) {
    val primaryFocusRequester = remember { FocusRequester() }
    LaunchedEffect(updateState.modalVisible, updateState.status) {
        delay(100)
        runCatching { primaryFocusRequester.requestFocus() }
    }

    val canInstall = updateState.status == UpdateStatus.AVAILABLE ||
        updateState.status == UpdateStatus.READY_TO_INSTALL ||
        updateState.status == UpdateStatus.PERMISSION_REQUIRED
    val isBusy = updateState.status == UpdateStatus.CHECKING ||
        updateState.status == UpdateStatus.DOWNLOADING

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xDC040712)),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(min = 500.dp, max = 580.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xFA101936), Color(0xFA070B19))
                        )
                    )
                    .border(
                        width = 1.8.dp,
                        brush = Brush.linearGradient(listOf(Color(0xFF38BDF8), Color(0xFF818CF8), Color(0xFFFF2E6E))),
                        shape = RoundedCornerShape(24.dp)
                    )
                    .padding(26.dp)
            ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "MISE À JOUR APÉRO CLUB",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.2.sp,
                    color = Color(0xFFF5F8FF)
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color(0x3338BDF8))
                        .border(1.dp, Color(0x8838BDF8), RoundedCornerShape(50))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = if (!updateState.remoteVersion.isNullOrBlank()) {
                            "v${updateState.currentVersion} → ${updateState.remoteVersion}"
                        } else {
                            "v${updateState.currentVersion}"
                        },
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF7DD3FC)
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            Text(
                text = updateState.message ?: "Prêt à vérifier les mises à jour sur GitHub.",
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = when (updateState.status) {
                    UpdateStatus.ERROR -> Color(0xFFFCA5A5)
                    UpdateStatus.AVAILABLE, UpdateStatus.READY_TO_INSTALL -> Color(0xFF7DD3FC)
                    else -> Color(0xFFE2E8F0)
                }
            )

            if (!updateState.changelog.isNullOrBlank()) {
                Spacer(Modifier.height(12.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xAA050914))
                        .border(1.dp, Color(0x3338BDF8), RoundedCornerShape(14.dp))
                        .padding(14.dp)
                ) {
                    Text(
                        text = "NOUVEAUTÉS",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                        color = Color(0xFF38BDF8)
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = updateState.changelog.take(650),
                        fontSize = 12.5.sp,
                        lineHeight = 18.sp,
                        color = Color(0xFFCBD5E1)
                    )
                }
            }

            if (updateState.status == UpdateStatus.DOWNLOADING) {
                Spacer(Modifier.height(14.dp))
                val pctFraction = (updateState.downloadProgress.coerceIn(0, 100) / 100f)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color(0xFF0F172A))
                        .border(1.dp, Color(0x4438BDF8), RoundedCornerShape(50))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(pctFraction)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(50))
                            .background(Brush.horizontalGradient(listOf(Color(0xFF38BDF8), Color(0xFFFF2E6E))))
                    )
                }
            }

            Spacer(Modifier.height(20.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (canInstall) {
                    val primaryText = when (updateState.status) {
                        UpdateStatus.PERMISSION_REQUIRED -> "Réessayer l'installation"
                        UpdateStatus.READY_TO_INSTALL -> "Installer maintenant"
                        else -> "Télécharger et installer"
                    }
                    OtaModalActionButton(
                        text = primaryText,
                        isPrimary = true,
                        modifier = Modifier
                            .weight(1f)
                            .focusRequester(primaryFocusRequester),
                        onClick = onInstallUpdate
                    )
                    OtaModalActionButton(
                        text = "Plus tard",
                        isPrimary = false,
                        modifier = Modifier.weight(0.6f),
                        onClick = onDismiss
                    )
                } else {
                    if (!isBusy) {
                        OtaModalActionButton(
                            text = "Revérifier",
                            isPrimary = true,
                            modifier = Modifier
                                .weight(1f)
                                .focusRequester(primaryFocusRequester),
                            onClick = onCheckUpdate
                        )
                    }
                    OtaModalActionButton(
                        text = "Fermer",
                        isPrimary = isBusy,
                        modifier = if (isBusy) {
                            Modifier.weight(1f).focusRequester(primaryFocusRequester)
                        } else {
                            Modifier.weight(0.75f)
                        },
                        onClick = onDismiss
                    )
                }
            }
        }
        }
    }
}

@Composable
private fun OtaModalActionButton(
    text: String,
    isPrimary: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val bgBrush = if (isPrimary) {
        Brush.horizontalGradient(listOf(Color(0xFF0284C7), Color(0xFF6366F1), Color(0xFFE11D48)))
    } else {
        Brush.horizontalGradient(listOf(Color(0xCC0F172A), Color(0xCC1E293B)))
    }
    val borderBrush = if (focused) {
        Brush.linearGradient(listOf(Color(0xFFFFFFFF), Color(0xFFFFFFFF)))
    } else if (isPrimary) {
        Brush.linearGradient(listOf(Color(0xFF38BDF8), Color(0xFFFF2E6E)))
    } else {
        Brush.linearGradient(listOf(Color(0x5538BDF8), Color(0x33818CF8)))
    }

    Box(
        modifier = modifier
            .scale(if (focused) 1.03f else 1f)
            .clip(RoundedCornerShape(14.dp))
            .background(bgBrush)
            .border(if (focused) 3.dp else 1.2.dp, borderBrush, RoundedCornerShape(14.dp))
            .onFocusChanged { focused = it.isFocused }
            .clickable { onClick() }
            .padding(vertical = 12.dp, horizontal = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFFFFFFFF),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ClinkingGlassesEmblem(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val gold = Color(0xFFE5C47A)
        val stroke = Stroke(width = w * 0.075f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        // Left tilted glass
        val left = Path().apply {
            moveTo(w * 0.14f, h * 0.22f)
            lineTo(w * 0.40f, h * 0.16f)
            lineTo(w * 0.34f, h * 0.50f)
            lineTo(w * 0.20f, h * 0.54f)
            close()
        }
        drawPath(left, gold, style = stroke)
        drawLine(gold, Offset(w * 0.27f, h * 0.52f), Offset(w * 0.24f, h * 0.84f), strokeWidth = w * 0.07f, cap = StrokeCap.Round)
        drawLine(gold, Offset(w * 0.14f, h * 0.84f), Offset(w * 0.34f, h * 0.84f), strokeWidth = w * 0.07f, cap = StrokeCap.Round)
        // Right tilted glass
        val right = Path().apply {
            moveTo(w * 0.60f, h * 0.16f)
            lineTo(w * 0.86f, h * 0.22f)
            lineTo(w * 0.80f, h * 0.54f)
            lineTo(w * 0.66f, h * 0.50f)
            close()
        }
        drawPath(right, gold, style = stroke)
        drawLine(gold, Offset(w * 0.73f, h * 0.52f), Offset(w * 0.76f, h * 0.84f), strokeWidth = w * 0.07f, cap = StrokeCap.Round)
        drawLine(gold, Offset(w * 0.66f, h * 0.84f), Offset(w * 0.86f, h * 0.84f), strokeWidth = w * 0.07f, cap = StrokeCap.Round)
        // Sparkle rays
        drawLine(gold, Offset(w * 0.50f, h * 0.06f), Offset(w * 0.50f, h * 0.14f), strokeWidth = w * 0.06f, cap = StrokeCap.Round)
    }
}

@Composable
private fun GoldPadlockIcon(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val gold = Color(0xFFD6B46C)
        val stroke = Stroke(width = w * 0.09f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawArc(
            color = gold,
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(w * 0.28f, h * 0.12f),
            size = Size(w * 0.44f, h * 0.42f),
            style = stroke
        )
        drawRoundRect(
            color = gold,
            topLeft = Offset(w * 0.18f, h * 0.42f),
            size = Size(w * 0.64f, h * 0.46f),
            cornerRadius = CornerRadius(w * 0.10f, w * 0.10f),
            style = stroke
        )
        drawCircle(color = gold, radius = w * 0.07f, center = Offset(w * 0.50f, h * 0.63f))
    }
}
