package com.partytv.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.partytv.app.R
import com.partytv.app.core.RulesBundlePayload
import com.partytv.app.core.RulesPagePayload
import com.partytv.app.core.RulesStatePayload
import com.partytv.app.core.RulesVisualAsset

private data class RulesThemePalette(
    val bgTop: Color,
    val bgBottom: Color,
    val panelTop: Color,
    val panelBottom: Color,
    val accent: Color,
    val accentSecondary: Color,
    val useSerifHeading: Boolean = false
)

private fun paletteForTheme(style: String, accentHex: String): RulesThemePalette {
    val parsedAccent = runCatching { Color(android.graphics.Color.parseColor(accentHex)) }.getOrDefault(Color(0xFFFFD600))
    return when (style) {
        "casse" -> RulesThemePalette(
            bgTop = Color(0xFF07111A),
            bgBottom = Color(0xFF03060A),
            panelTop = Color(0xFF10202E),
            panelBottom = Color(0xFF081119),
            accent = Color(0xFFFFD54F),
            accentSecondary = Color(0xFF00E676)
        )
        "solo" -> RulesThemePalette(
            bgTop = Color(0xFF090E26),
            bgBottom = Color(0xFF040611),
            panelTop = Color(0xFF161E46),
            panelBottom = Color(0xFF0B1028),
            accent = Color(0xFF00E5FF),
            accentSecondary = Color(0xFFFF2E93)
        )
        "undercover" -> RulesThemePalette(
            bgTop = Color(0xFF180A11),
            bgBottom = Color(0xFF080406),
            panelTop = Color(0xFF25121B),
            panelBottom = Color(0xFF12090E),
            accent = Color(0xFFFF4D6D),
            accentSecondary = Color(0xFFD4AF37),
            useSerifHeading = true
        )
        "sansgene" -> RulesThemePalette(
            bgTop = Color(0xFF1B0912),
            bgBottom = Color(0xFF080408),
            panelTop = Color(0xFF27131D),
            panelBottom = Color(0xFF13090E),
            accent = Color(0xFFF6DC86),
            accentSecondary = Color(0xFFD4AF37),
            useSerifHeading = true
        )
        "soif" -> RulesThemePalette(
            bgTop = Color(0xFF081429),
            bgBottom = Color(0xFF040914),
            panelTop = Color(0xFF122342),
            panelBottom = Color(0xFF091326),
            accent = Color(0xFFE5B84B),
            accentSecondary = Color(0xFF38BDF8),
            useSerifHeading = true
        )
        "picasso" -> RulesThemePalette(
            bgTop = Color(0xFF0A0F28),
            bgBottom = Color(0xFF050714),
            panelTop = Color(0xFF16204A),
            panelBottom = Color(0xFF0A102A),
            accent = Color(0xFF38BDF8),
            accentSecondary = Color(0xFFEC4899)
        )
        "dix_cord" -> RulesThemePalette(
            bgTop = Color(0xFF0B0E2A),
            bgBottom = Color(0xFF050714),
            panelTop = Color(0xFF181442),
            panelBottom = Color(0xFF0B0C24),
            accent = Color(0xFFFACC15),
            accentSecondary = Color(0xFFFF2E6E)
        )
        "bancal" -> RulesThemePalette(
            bgTop = Color(0xFF4B768F),
            bgBottom = Color(0xFF6B421E),
            panelTop = Color(0xFFF6EBD4),
            panelBottom = Color(0xFFE5CFA6),
            accent = Color(0xFFD97706),
            accentSecondary = Color(0xFF0284C7)
        )
        "blindtest" -> RulesThemePalette(
            bgTop = Color(0xFF130928),
            bgBottom = Color(0xFF060410),
            panelTop = Color(0xFF20123E),
            panelBottom = Color(0xFF0F0821),
            accent = Color(0xFFFF2E93),
            accentSecondary = Color(0xFF00E5FF)
        )
        else -> RulesThemePalette(
            bgTop = Color(0xFF140F09),
            bgBottom = Color(0xFF050403),
            panelTop = Color(0xFF221A10),
            panelBottom = Color(0xFF100C07),
            accent = parsedAccent,
            accentSecondary = Color(0xFFFFD54F),
            useSerifHeading = true
        )
    }
}

@Composable
fun GameRulesTvOverlay(
    rulesState: RulesStatePayload,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onSkipOrClose: () -> Unit
) {
    val bundle: RulesBundlePayload = rulesState.bundle ?: return
    val pages = bundle.pages
    if (pages.isEmpty()) return
    val safeIdx = rulesState.pageIndex.coerceIn(0, pages.lastIndex)
    val page = pages[safeIdx]
    val isLastPage = safeIdx >= pages.lastIndex
    val palette = paletteForTheme(bundle.themeStyle, bundle.accentHex)
    val isParchment = bundle.themeStyle == "bancal"
    val primaryFocus = remember { FocusRequester() }

    LaunchedEffect(rulesState.gameId, safeIdx) {
        runCatching { primaryFocus.requestFocus() }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(palette.bgTop, palette.bgBottom)))
            .drawBehind {
                // Multi-point studio radial ambience
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(palette.accent.copy(alpha = 0.22f), Color.Transparent),
                        center = Offset(size.width * 0.14f, size.height * 0.16f),
                        radius = size.width * 0.45f
                    ),
                    center = Offset(size.width * 0.14f, size.height * 0.16f),
                    radius = size.width * 0.45f
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(palette.accentSecondary.copy(alpha = 0.20f), Color.Transparent),
                        center = Offset(size.width * 0.86f, size.height * 0.80f),
                        radius = size.width * 0.48f
                    ),
                    center = Offset(size.width * 0.86f, size.height * 0.80f),
                    radius = size.width * 0.48f
                )
            }
            .onPreviewKeyEvent { ev ->
                if (ev.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (ev.key) {
                    Key.DirectionLeft -> {
                        if (safeIdx > 0) onPrev()
                        true
                    }
                    Key.DirectionRight -> {
                        if (!isLastPage) onNext()
                        true
                    }
                    Key.Back, Key.Escape -> {
                        onSkipOrClose()
                        true
                    }
                    else -> false
                }
            }
            .padding(horizontal = 34.dp, vertical = 18.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Header: Authentic In-Game Stylized Plaque + Clean Kicker + Page Tabs
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    RulesGameBrandLogo(gameId = bundle.gameId, gameTitle = bundle.gameTitle, palette = palette)
                    Text(
                        text = page.kicker,
                        color = if (isParchment) Color(0xFFFEF3C7) else Color(0xFFCBD5E1),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.1.sp
                    )
                }

                if (pages.size > 1) {
                    Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        pages.forEachIndexed { idx, p ->
                            val active = idx == safeIdx
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(
                                        if (isParchment) {
                                            if (active) Color(0xFFFDE047) else Color(0xFF4A2E17)
                                        } else {
                                            if (active) palette.accent.copy(alpha = 0.22f)
                                            else Color.White.copy(alpha = 0.06f)
                                        }
                                    )
                                    .border(
                                        width = if (active || isParchment) 1.6.dp else 1.dp,
                                        color = if (isParchment) Color(0xFF2B190D) else if (active) palette.accent else Color.White.copy(alpha = 0.14f),
                                        shape = RoundedCornerShape(999.dp)
                                    )
                                    .padding(horizontal = 12.dp, vertical = 5.dp)
                            ) {
                                Text(
                                    text = "${idx + 1}. ${p.pageTitle}",
                                    color = if (isParchment) {
                                        if (active) Color(0xFF2B190D) else Color(0xFFF8EED9)
                                    } else {
                                        if (active) palette.accent else Color(0xFF94A3B8)
                                    },
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 0.5.sp
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Main Split Showcase Card with layered spotlight + corner filigree
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .shadow(24.dp, RoundedCornerShape(24.dp), ambientColor = palette.accent.copy(alpha = 0.35f))
                    .clip(RoundedCornerShape(24.dp))
                    .background(Brush.verticalGradient(listOf(palette.panelTop, palette.panelBottom)))
                    .drawBehind {
                        drawRect(
                            brush = Brush.linearGradient(
                                colors = listOf(Color.White.copy(alpha = 0.05f), Color.Transparent, palette.accent.copy(alpha = 0.06f)),
                                start = Offset.Zero,
                                end = Offset(size.width, size.height)
                            )
                        )
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(palette.accentSecondary.copy(alpha = 0.15f), Color.Transparent),
                                center = Offset(size.width * 0.78f, size.height * 0.5f),
                                radius = size.width * 0.42f
                            ),
                            center = Offset(size.width * 0.78f, size.height * 0.5f),
                            radius = size.width * 0.42f
                        )
                    }
                    .border(
                        width = if (isParchment) 3.dp else 1.6.dp,
                        brush = if (isParchment) {
                            Brush.linearGradient(listOf(Color(0xFF4D311A), Color(0xFF2B190D)))
                        } else {
                            Brush.linearGradient(listOf(palette.accent, palette.accentSecondary.copy(alpha = 0.65f)))
                        },
                        shape = RoundedCornerShape(24.dp)
                    )
                    .padding(horizontal = 24.dp, vertical = 16.dp)
            ) {
                key(bundle.gameId, safeIdx) {
                    RulesPageBody(page = page, palette = palette, isParchment = isParchment)
                }
            }

            Spacer(Modifier.height(10.dp))

            // Bottom Footer: Tip + Controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 16.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Brush.horizontalGradient(listOf(palette.panelTop.copy(alpha = 0.96f), palette.panelBottom.copy(alpha = 0.96f))))
                        .border(if (isParchment) 2.dp else 1.1.dp, if (isParchment) Color(0xFF3A2515) else palette.accent.copy(alpha = 0.32f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(palette.accent)
                    )
                    Text(
                        text = page.footerTip.ifBlank { "Contrôlez les pages depuis le téléphone de l'hôte ou avec la télécommande." },
                        color = if (isParchment) Color(0xFF2B190D) else Color(0xFFE2E8F0),
                        fontSize = 12.sp,
                        lineHeight = 15.sp,
                        fontWeight = if (isParchment) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 2
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (rulesState.blockingStart) {
                        OutlinedButton(
                            onClick = onSkipOrClose,
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = if (isParchment) Color(0xFFF6EBD4) else Color.Transparent
                            ),
                            border = BorderStroke(if (isParchment) 2.dp else 1.3.dp, if (isParchment) Color(0xFF3A2515) else Color(0x66CBD5E1)),
                            shape = RoundedCornerShape(11.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = "Passer les règles",
                                color = if (isParchment) Color(0xFF2B190D) else Color(0xFFCBD5E1),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    if (safeIdx > 0) {
                        OutlinedButton(
                            onClick = onPrev,
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = if (isParchment) Color(0xFFF6EBD4) else Color.Transparent
                            ),
                            border = BorderStroke(if (isParchment) 2.dp else 1.5.dp, if (isParchment) Color(0xFF3A2515) else palette.accent.copy(alpha = 0.7f)),
                            shape = RoundedCornerShape(11.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = "Précédent",
                                color = if (isParchment) Color(0xFF2B190D) else palette.accent,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }

                    val isDixCord = bundle.gameId == "dix_cord"
                    val isBancalGold = isParchment
                    val primaryBtnModifier = Modifier
                        .focusRequester(primaryFocus)
                        .focusable()
                        .shadow(14.dp, RoundedCornerShape(11.dp), ambientColor = if (isDixCord) Color(0xFFFF2E6E) else palette.accent)
                        .then(
                            if (isDixCord) {
                                Modifier
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(Color(0xFF2563EB), Color(0xFF7C3AED), Color(0xFFFF2E6E))
                                        )
                                    )
                                    .border(1.8.dp, Color(0xFFFACC15), RoundedCornerShape(11.dp))
                            } else if (isBancalGold) {
                                Modifier
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(Color(0xFFFDE047), Color(0xFFD97706))
                                        )
                                    )
                                    .border(2.dp, Color(0xFF3A2515), RoundedCornerShape(11.dp))
                            } else {
                                Modifier
                            }
                        )
                    Button(
                        onClick = if (isLastPage) onSkipOrClose else onNext,
                        modifier = primaryBtnModifier,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isDixCord || isBancalGold) Color.Transparent else palette.accent,
                            contentColor = if (isDixCord) Color.White else if (isBancalGold) Color(0xFF2B190D) else Color(0xFF0A0D16)
                        ),
                        shape = RoundedCornerShape(11.dp),
                        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 9.dp)
                    ) {
                        Text(
                            text = when {
                                isLastPage && rulesState.blockingStart -> "Commencer\u00A0!"
                                isLastPage -> "Fermer"
                                else -> "Suivant"
                            },
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 0.5.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RulesGameBrandLogo(
    gameId: String,
    gameTitle: String,
    palette: RulesThemePalette
) {
    when (gameId) {
        "solo" -> {
            Box(
                modifier = Modifier
                    .graphicsLayer { rotationZ = -3f }
                    .shadow(12.dp, RoundedCornerShape(10.dp), ambientColor = Color(0xFF00E5FF), spotColor = Color(0xFFFF2E55))
                    .clip(RoundedCornerShape(10.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF1F1238), Color(0xFF0E1630))))
                    .border(2.dp, Brush.linearGradient(listOf(Color(0xFF00E5FF), Color(0xFFFF2E55))), RoundedCornerShape(10.dp))
                    .padding(horizontal = 14.dp, vertical = 4.dp)
            ) {
                Text(
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(color = Color.White)) { append("SO") }
                        withStyle(SpanStyle(color = Color(0xFFFF2E55))) { append("LO") }
                    },
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.5.sp
                )
            }
        }
        "sans_gene" -> {
            Box(
                modifier = Modifier
                    .shadow(14.dp, RoundedCornerShape(12.dp), spotColor = Color(0xFF8B1E3F), ambientColor = Color(0xFFF6DC86))
                    .clip(RoundedCornerShape(12.dp))
                    .background(Brush.verticalGradient(listOf(Color(0xE622192A), Color(0xE6100C18))))
                    .border(
                        width = 1.4.dp,
                        brush = Brush.horizontalGradient(listOf(Color(0x66D4AF37), Color(0xFF8B1E3F), Color(0xFFF6DC86), Color(0xFF8B1E3F), Color(0x66D4AF37))),
                        shape = RoundedCornerShape(12.dp)
                    )
                    .padding(horizontal = 16.dp, vertical = 5.dp)
            ) {
                Text(
                    text = "SANS GÊNE",
                    style = TextStyle(
                        brush = Brush.verticalGradient(listOf(Color(0xFFFFF3C4), Color(0xFFF6DC86), Color(0xFF9C7622))),
                        fontSize = 20.sp,
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.6.sp,
                        shadow = Shadow(color = Color(0xB88B1E3F), offset = Offset(0f, 2f), blurRadius = 10f)
                    )
                )
            }
        }
        "casse_royal" -> {
            Box(
                modifier = Modifier
                    .shadow(12.dp, RoundedCornerShape(11.dp), ambientColor = Color(0xFF00E676))
                    .clip(RoundedCornerShape(11.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF0F242D), Color(0xFF09141C))))
                    .border(1.6.dp, Brush.horizontalGradient(listOf(Color(0xFF00E676), Color(0xFFFFD54F))), RoundedCornerShape(11.dp))
                    .padding(horizontal = 14.dp, vertical = 5.dp)
            ) {
                Text(
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(color = Color.White)) { append("CASSE ") }
                        withStyle(SpanStyle(color = Color(0xFFFFD54F))) { append("ROYAL") }
                    },
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.4.sp
                )
            }
        }
        "undercover" -> {
            Box(
                modifier = Modifier
                    .shadow(12.dp, RoundedCornerShape(11.dp), ambientColor = Color(0xFFFF4D6D))
                    .clip(RoundedCornerShape(11.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF281119), Color(0xFF13090D))))
                    .border(1.6.dp, Brush.horizontalGradient(listOf(Color(0xFFFF4D6D), Color(0xFFD4AF37))), RoundedCornerShape(11.dp))
                    .padding(horizontal = 14.dp, vertical = 5.dp)
            ) {
                Text(
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(color = Color.White)) { append("UNDER") }
                        withStyle(SpanStyle(color = Color(0xFFFF4D6D))) { append("COVER") }
                    },
                    fontSize = 18.sp,
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.4.sp
                )
            }
        }
        "dix_cord" -> {
            Image(
                painter = painterResource(id = R.drawable.logo_dix_cord_cutout),
                contentDescription = "Dix-Cord",
                contentScale = ContentScale.Fit,
                modifier = Modifier.height(34.dp)
            )
        }
        "bancal" -> {
            Image(
                painter = painterResource(id = R.drawable.logo_bancal_cutout),
                contentDescription = "Bancal !",
                contentScale = ContentScale.Fit,
                modifier = Modifier.height(42.dp)
            )
        }
        else -> {
            Box(
                modifier = Modifier
                    .shadow(12.dp, RoundedCornerShape(11.dp), ambientColor = palette.accent)
                    .clip(RoundedCornerShape(11.dp))
                    .background(Brush.verticalGradient(listOf(palette.panelTop, palette.panelBottom)))
                    .border(1.6.dp, Brush.horizontalGradient(listOf(palette.accent, palette.accentSecondary)), RoundedCornerShape(11.dp))
                    .padding(horizontal = 14.dp, vertical = 5.dp)
            ) {
                Text(
                    text = gameTitle,
                    style = TextStyle(
                        brush = Brush.horizontalGradient(listOf(Color.White, palette.accent)),
                        fontSize = 17.sp,
                        fontFamily = if (palette.useSerifHeading) FontFamily.Serif else FontFamily.SansSerif,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.2.sp
                    )
                )
            }
        }
    }
}

@Composable
private fun RulesPageBody(
    page: RulesPagePayload,
    palette: RulesThemePalette,
    isParchment: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(22.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1.12f)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = page.headline,
                color = if (isParchment) Color(0xFF2B190D) else Color.White,
                fontSize = 22.sp,
                lineHeight = 27.sp,
                fontWeight = FontWeight.Black,
                fontFamily = if (palette.useSerifHeading) FontFamily.Serif else FontFamily.SansSerif,
                letterSpacing = 0.3.sp
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = page.summary,
                color = if (isParchment) Color(0xFF4B341E) else Color(0xFFCBD5E1),
                fontSize = 13.5.sp,
                lineHeight = 18.sp
            )
            Spacer(Modifier.height(12.dp))

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                page.steps.forEach { step ->
                    val stepAccent = runCatching {
                        Color(android.graphics.Color.parseColor(step.accentHex))
                    }.getOrDefault(palette.accent)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(13.dp))
                            .background(
                                if (isParchment) {
                                    Brush.verticalGradient(listOf(Color(0xFFFFFAF0), Color(0xFFEED9B2)))
                                } else {
                                    Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.08f), Color.White.copy(alpha = 0.03f)))
                                }
                            )
                            .border(
                                width = if (isParchment) 2.dp else 1.2.dp,
                                brush = if (isParchment) {
                                    Brush.verticalGradient(listOf(Color(0xFF5C391C), Color(0xFF3A2515)))
                                } else {
                                    Brush.verticalGradient(listOf(stepAccent.copy(alpha = 0.72f), stepAccent.copy(alpha = 0.28f)))
                                },
                                shape = RoundedCornerShape(13.dp)
                            )
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(7.dp))
                                .background(
                                    if (isParchment) {
                                        Brush.verticalGradient(listOf(Color(0xFF6B4222), Color(0xFF4A2C14)))
                                    } else {
                                        Brush.verticalGradient(listOf(stepAccent.copy(alpha = 0.28f), stepAccent.copy(alpha = 0.14f)))
                                    }
                                )
                                .border(1.4.dp, if (isParchment) Color(0xFF2B190D) else stepAccent.copy(alpha = 0.75f), RoundedCornerShape(7.dp))
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = step.badge,
                                color = if (isParchment) Color(0xFFFEF08A) else stepAccent,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 0.5.sp
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = step.title,
                                color = if (isParchment) Color(0xFF2B190D) else Color.White,
                                fontSize = 14.sp,
                                lineHeight = 17.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = step.body,
                                color = if (isParchment) Color(0xFF5C3A1E) else Color(0xFFCBD5E1),
                                fontSize = 12.sp,
                                lineHeight = 15.5.sp
                            )
                        }
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .weight(0.88f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val assets = page.assets.take(4)
            if (assets.size <= 2) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    assets.forEachIndexed { i, asset ->
                        Box(modifier = Modifier.weight(1f)) {
                            RulesAssetTile(
                                asset = asset,
                                tileSurface = palette.panelBottom,
                                tiltDeg = if (assets.size == 2) (if (i == 0) -1.8f else 1.8f) else 0f,
                                compact = false,
                                isParchment = isParchment
                            )
                        }
                    }
                }
            } else {
                val topRow = assets.take(2)
                val bottomRow = assets.drop(2)
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        topRow.forEachIndexed { i, asset ->
                            Box(modifier = Modifier.weight(1f)) {
                                RulesAssetTile(asset = asset, tileSurface = palette.panelBottom, tiltDeg = if (i == 0) -1.2f else 1.2f, compact = true)
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (bottomRow.size == 1) {
                            Spacer(modifier = Modifier.weight(0.5f))
                            Box(modifier = Modifier.weight(1f)) {
                                RulesAssetTile(asset = bottomRow.first(), tileSurface = palette.panelBottom, tiltDeg = 0f, compact = true)
                            }
                            Spacer(modifier = Modifier.weight(0.5f))
                        } else {
                            bottomRow.forEachIndexed { i, asset ->
                                Box(modifier = Modifier.weight(1f)) {
                                    RulesAssetTile(asset = asset, tileSurface = palette.panelBottom, tiltDeg = if (i == 0) 1.2f else -1.2f, compact = true)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RulesAssetTile(
    asset: RulesVisualAsset,
    tileSurface: Color,
    tiltDeg: Float,
    compact: Boolean,
    isParchment: Boolean = false
) {
    val badgeColor = runCatching {
        Color(android.graphics.Color.parseColor(asset.badgeColor))
    }.getOrDefault(Color(0xFFFFD600))
    val isBespoke = asset.kind in listOf(
        "uc_dossier", "sg_black", "sg_white", "sg_patron", "bt_buzzer",
        "dc_secret_plate", "dc_scale_range", "dc_reveal_order", "dc_lives_card"
    )
    val isIconKind = asset.kind in listOf("die", "double_die", "coin", "token", "badge")
    val isDoubleDie = asset.kind == "double_die"
    val imgW = when {
        asset.kind == "board" || asset.kind == "wide_art" -> if (compact) 152.dp else 192.dp
        isBespoke -> if (compact) 146.dp else 168.dp
        isDoubleDie -> if (compact) 114.dp else 140.dp
        asset.kind == "token" || asset.kind == "square_art" -> if (compact) 104.dp else 132.dp
        isIconKind -> if (compact) 82.dp else 118.dp
        asset.kind == "vinyl" || asset.kind == "dossier" -> if (compact) 82.dp else 124.dp
        else -> if (compact) 72.dp else 108.dp
    }
    val imgH = when {
        asset.kind == "board" || asset.kind == "wide_art" -> if (compact) 92.dp else 122.dp
        isBespoke -> if (compact) 104.dp else 144.dp
        isDoubleDie -> if (compact) 68.dp else 92.dp
        isIconKind || asset.kind == "vinyl" || asset.kind == "dossier" || asset.kind == "square_art" -> imgW
        else -> if (compact) 98.dp else 152.dp
    }

    val bmp = if (!isBespoke) rememberAssetImage(asset.path, 360, 360) else null
    val bmp2 = if (!isBespoke && isDoubleDie && !asset.secondaryPath.isNullOrBlank()) {
        rememberAssetImage(asset.secondaryPath, 360, 360)
    } else bmp

    val isWide = asset.kind == "board" || asset.kind == "wide_art"
    val imgModifier = if (isWide) {
        Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
    } else {
        Modifier.size(width = imgW, height = imgH)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer { rotationZ = tiltDeg }
            .shadow(14.dp, RoundedCornerShape(16.dp), ambientColor = badgeColor.copy(alpha = 0.42f))
            .clip(RoundedCornerShape(16.dp))
            .background(
                if (isParchment) Brush.verticalGradient(listOf(Color(0xFFFFFAF0), Color(0xFFE5CFA6)))
                else Brush.verticalGradient(listOf(tileSurface.copy(alpha = 0.96f), Color(0xFF070910)))
            )
            .border(
                width = if (isParchment) 2.5.dp else 1.6.dp,
                brush = if (isParchment) Brush.verticalGradient(listOf(Color(0xFF4D311A), Color(0xFF2B190D)))
                else Brush.verticalGradient(listOf(badgeColor.copy(alpha = 0.85f), badgeColor.copy(alpha = 0.35f))),
                shape = RoundedCornerShape(16.dp)
            )
            .padding(horizontal = 10.dp, vertical = if (compact) 8.dp else 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = imgModifier
                .clip(
                    if (asset.kind == "vinyl" || asset.kind == "dossier") CircleShape
                    else RoundedCornerShape(11.dp)
                )
                .drawBehind {
                    if (isIconKind) {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(badgeColor.copy(alpha = 0.22f), Color.Transparent)
                            ),
                            radius = size.minDimension * 0.6f
                        )
                    }
                }
                .background(if (isIconKind || isBespoke) Color.Transparent else tileSurface),
            contentAlignment = Alignment.Center
        ) {
            when (asset.kind) {
                "uc_dossier" -> BespokeUndercoverDossier(code = asset.path, hint = asset.sublabel, accent = badgeColor)
                "sg_black" -> BespokeSansGenePlayingCard(text = asset.path, isBlack = true)
                "sg_white" -> BespokeSansGenePlayingCard(text = asset.path, isBlack = false)
                "sg_patron" -> BespokeSansGenePatronBadge()
                "bt_buzzer" -> BespokeBlindTestBuzzerBadge()
                "dc_secret_plate" -> BespokeDixCordSecretPlate(numberText = asset.path)
                "dc_scale_range" -> BespokeDixCordScaleRange()
                "dc_reveal_order" -> BespokeDixCordRevealOrder()
                "dc_lives_card" -> BespokeDixCordLivesCard(livesLabel = asset.path)
                else -> {
                    if (isDoubleDie && bmp != null) {
                        val singleSize = if (compact) 54.dp else 72.dp
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Image(
                                bitmap = bmp,
                                contentDescription = asset.label,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .size(singleSize)
                                    .offset(x = if (compact) (-16).dp else (-21).dp)
                                    .graphicsLayer { rotationZ = -4f }
                            )
                            if (bmp2 != null) {
                                Image(
                                    bitmap = bmp2,
                                    contentDescription = null,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .size(singleSize)
                                        .offset(x = if (compact) 16.dp else 21.dp, y = 2.dp)
                                        .graphicsLayer { rotationZ = 4f }
                                )
                            }
                        }
                    } else if (bmp != null) {
                        Image(
                            bitmap = bmp,
                            contentDescription = asset.label,
                            contentScale = if (isIconKind) ContentScale.Fit else ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    if (asset.path.contains("board_cam_")) {
                                        scaleX = 1.24f
                                        scaleY = 1.24f
                                    }
                                }
                                .padding(if (isIconKind) 2.dp else 0.dp)
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(if (compact) 6.dp else 9.dp))
        Text(
            text = asset.label,
            color = if (isParchment) Color(0xFF9A3412) else badgeColor,
            fontSize = if (compact) 11.sp else 12.5.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 0.5.sp,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (asset.sublabel.isNotBlank() && !isBespoke) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = asset.sublabel,
                color = if (isParchment) Color(0xFF4B341E) else Color(0xFFCBD5E1),
                fontSize = if (compact) 10.sp else 11.sp,
                lineHeight = if (compact) 13.sp else 14.sp,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun BespokeUndercoverDossier(code: String, hint: String, accent: Color) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(12.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFF281920), Color(0xFF140C10))))
            .border(1.4.dp, Color(0xFFD4AF37).copy(alpha = 0.55f), RoundedCornerShape(12.dp))
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(5.dp))
                .background(Color(0xFFD4AF37).copy(alpha = 0.16f))
                .border(1.dp, Color(0xFFD4AF37).copy(alpha = 0.65f), RoundedCornerShape(5.dp))
                .padding(horizontal = 8.dp, vertical = 2.dp)
        ) {
            Text(
                text = "CONFIDENTIEL",
                color = Color(0xFFF6DC86),
                fontSize = 8.5.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 1.2.sp
            )
        }
        Text(
            text = code,
            color = accent,
            fontSize = 15.sp,
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.Black,
            letterSpacing = 1.sp,
            textAlign = TextAlign.Center
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(7.dp))
                .background(Color.Black.copy(alpha = 0.35f))
                .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(7.dp))
                .padding(horizontal = 8.dp, vertical = 5.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = hint,
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = 2
            )
        }
    }
}

@Composable
private fun BespokeSansGenePlayingCard(text: String, isBlack: Boolean) {
    val bgTop = if (isBlack) Color(0xFF1F1624) else Color(0xFFFFF8EC)
    val bgBot = if (isBlack) Color(0xFF0E0A12) else Color(0xFFEEDDC0)
    val textCol = if (isBlack) Color.White else Color(0xFF17131A)
    val gold = Color(0xFFD4AF37)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(12.dp))
            .background(Brush.verticalGradient(listOf(bgTop, bgBot)))
            .border(1.8.dp, gold, RoundedCornerShape(12.dp))
            .padding(11.dp),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = if (isBlack) "CARTE NOIRE" else "CARTE BLANCHE",
            color = if (isBlack) Color(0xFFF6DC86) else Color(0xFF8B6914),
            fontSize = 8.5.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 1.1.sp
        )
        Text(
            text = text,
            color = textCol,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Box(
            modifier = Modifier
                .fillMaxWidth(0.55f)
                .height(2.dp)
                .background(Brush.horizontalGradient(listOf(Color.Transparent, gold, Color.Transparent)))
        )
    }
}

@Composable
private fun BespokeSansGenePatronBadge() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(12.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFF281B18), Color(0xFF110A0C))))
            .border(1.6.dp, Color(0xFFF6DC86).copy(alpha = 0.7f), RoundedCornerShape(12.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Canvas(modifier = Modifier.size(56.dp)) {
            val w = size.width
            val h = size.height
            val path = Path().apply {
                moveTo(w * 0.14f, h * 0.74f)
                lineTo(w * 0.08f, h * 0.28f)
                lineTo(w * 0.34f, h * 0.50f)
                lineTo(w * 0.50f, h * 0.18f)
                lineTo(w * 0.66f, h * 0.50f)
                lineTo(w * 0.92f, h * 0.28f)
                lineTo(w * 0.86f, h * 0.74f)
                close()
            }
            drawPath(path, brush = Brush.verticalGradient(listOf(Color(0xFFFFF3C4), Color(0xFFD4AF37))))
            drawRoundRect(
                color = Color(0xFFF6DC86),
                topLeft = Offset(w * 0.14f, h * 0.79f),
                size = androidx.compose.ui.geometry.Size(w * 0.72f, h * 0.10f)
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = "TIRÉ AU SORT",
            color = Color(0xFFF6DC86),
            fontSize = 11.5.sp,
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.Black,
            letterSpacing = 0.8.sp
        )
        Text(
            text = "Élu au hasard dès la manche 1",
            color = Color(0xFFCBD5E1),
            fontSize = 10.sp,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun BespokeBlindTestBuzzerBadge() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(12.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFF281242), Color(0xFF100821))))
            .border(1.5.dp, Color(0xFF00E5FF).copy(alpha = 0.7f), RoundedCornerShape(12.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(54.dp)
                .shadow(10.dp, CircleShape, ambientColor = Color(0xFFFF2E93))
                .clip(CircleShape)
                .background(Brush.radialGradient(listOf(Color(0xFFFF4FA3), Color(0xFFB31263))))
                .border(2.5.dp, Color(0xFF00E5FF), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(text = "BUZZ", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Black, letterSpacing = 0.8.sp)
        }
        Spacer(Modifier.height(7.dp))
        Text(
            text = "À TOUR DE RÔLE",
            color = Color(0xFF00E5FF),
            fontSize = 11.sp,
            fontWeight = FontWeight.Black,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun BespokeDixCordSecretPlate(numberText: String) {
    val dcFont = remember { FontFamily(Font(R.font.picasso_display, FontWeight.Bold)) }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .shadow(10.dp, RoundedCornerShape(12.dp), ambientColor = Color(0xFFFACC15))
            .clip(RoundedCornerShape(12.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFF222763), Color(0xFF0D1030))))
            .border(1.8.dp, Brush.verticalGradient(listOf(Color(0xFFFEF08A), Color(0xFFD97706))), RoundedCornerShape(12.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.SpaceEvenly,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "CHIFFRE SECRET",
            color = Color(0xFFE2E8F0),
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 1.1.sp
        )
        Box(
            modifier = Modifier
                .size(width = 104.dp, height = 58.dp)
                .shadow(12.dp, RoundedCornerShape(11.dp), ambientColor = Color(0xFFFACC15))
                .clip(RoundedCornerShape(11.dp))
                .background(Brush.linearGradient(listOf(Color(0xFFFEF9C3), Color(0xFFFACC15), Color(0xFFB45309))))
                .border(2.2.dp, Color(0xFFFFFBEB), RoundedCornerShape(11.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = numberText,
                fontFamily = dcFont,
                color = Color(0xFF5C2806),
                fontSize = 34.sp,
                fontWeight = FontWeight.Black
            )
        }
        Text(
            text = "GARDE-LE CACHÉ !",
            color = Color(0xFF7DD3FC),
            fontSize = 9.5.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.6.sp
        )
    }
}

@Composable
private fun BespokeDixCordScaleRange() {
    val cols = listOf(
        Color(0xFFE11D48), Color(0xFFF43F5E), Color(0xFFC026D3), Color(0xFF7C3AED), Color(0xFF3B82F6),
        Color(0xFF06B6D4), Color(0xFF14B8A6), Color(0xFF84CC16), Color(0xFFF59E0B), Color(0xFFFACC15)
    )
    Column(
        modifier = Modifier
            .fillMaxSize()
            .shadow(10.dp, RoundedCornerShape(12.dp), ambientColor = Color(0xFF38BDF8))
            .clip(RoundedCornerShape(12.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFF1E2358), Color(0xFF0B0E28))))
            .border(1.8.dp, Brush.verticalGradient(listOf(Color(0xFF7DD3FC), Color(0xFF2563EB))), RoundedCornerShape(12.dp))
            .padding(9.dp),
        verticalArrangement = Arrangement.SpaceEvenly,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "GRADUATION 1 → 10",
            color = Color(0xFF7DD3FC),
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 0.9.sp
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
                .clip(RoundedCornerShape(7.dp))
                .border(1.4.dp, Color(0xFFFACC15), RoundedCornerShape(7.dp))
        ) {
            for (n in 1..10) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(
                            Brush.verticalGradient(
                                listOf(cols[n - 1], cols[n - 1].copy(alpha = 0.72f))
                            )
                        )
                        .border(0.4.dp, Color.White.copy(alpha = 0.3f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "$n",
                        color = if (n >= 9) Color(0xFF1E1B4B) else Color.White,
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.Black
                    )
                }
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(text = "1 = PIRE", color = Color(0xFFFCA5A5), fontSize = 9.5.sp, fontWeight = FontWeight.Black)
            Text(text = "10 = TOP", color = Color(0xFFFDE047), fontSize = 9.5.sp, fontWeight = FontWeight.Black)
        }
    }
}

@Composable
private fun BespokeDixCordRevealOrder() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .shadow(10.dp, RoundedCornerShape(12.dp), ambientColor = Color(0xFF22C55E))
            .clip(RoundedCornerShape(12.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFF16333D), Color(0xFF0A141E))))
            .border(1.8.dp, Brush.verticalGradient(listOf(Color(0xFF4ADE80), Color(0xFF15803D))), RoundedCornerShape(12.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.SpaceEvenly,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "DU + PETIT AU + GRAND",
            color = Color(0xFF86EFAC),
            fontSize = 9.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 0.7.sp
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf("1", "3", "7").forEach { n ->
                Column(
                    modifier = Modifier
                        .size(width = 38.dp, height = 52.dp)
                        .shadow(4.dp, RoundedCornerShape(7.dp))
                        .clip(RoundedCornerShape(7.dp))
                        .background(Brush.verticalGradient(listOf(Color(0xFFFFFDF7), Color(0xFFE2E8F0))))
                        .border(1.5.dp, Color(0xFF22C55E), RoundedCornerShape(7.dp)),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Brush.verticalGradient(listOf(Color(0xFF22C55E), Color(0xFF15803D))))
                            .padding(vertical = 2.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(text = n, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Black)
                    }
                    Text(text = "✓", color = Color(0xFF15803D), fontSize = 15.sp, fontWeight = FontWeight.Black)
                    Spacer(Modifier.height(2.dp))
                }
            }
        }
        Text(
            text = "CHAQUE CARTE ≥ PRÉCÉDENTE",
            color = Color(0xFFCBD5E1),
            fontSize = 8.5.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun BespokeDixCordLivesCard(livesLabel: String) {
    val count = livesLabel.filter { it.isDigit() }.toIntOrNull()?.coerceIn(1, 5) ?: 4
    Column(
        modifier = Modifier
            .fillMaxSize()
            .shadow(10.dp, RoundedCornerShape(12.dp), ambientColor = Color(0xFFFF2E6E))
            .clip(RoundedCornerShape(12.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFF3A1630), Color(0xFF150A18))))
            .border(1.8.dp, Brush.verticalGradient(listOf(Color(0xFFFF4D6D), Color(0xFF9F1239))), RoundedCornerShape(12.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.SpaceEvenly,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "FAUX ORDRE = -1 VIE",
            color = Color(0xFFFDA4AF),
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 0.7.sp
        )
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
            for (i in 0 until count) {
                val alive = i < count - 1
                Canvas(modifier = Modifier.size(18.dp)) {
                    val w = size.width; val h = size.height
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
                    } else {
                        drawPath(heart, color = Color(0x440F172A))
                        drawPath(heart, color = Color(0xFF94A3B8), style = Stroke(width = 1.4.dp.toPx()))
                        drawLine(Color(0xFFFCA5A5), Offset(w * 0.50f, h * 0.28f), Offset(w * 0.45f, h * 0.76f), strokeWidth = 1.4.dp.toPx(), cap = StrokeCap.Round)
                    }
                }
            }
        }
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(Brush.horizontalGradient(listOf(Color(0xFF991B1B), Color(0xFFDC2626))))
                .border(1.dp, Color(0xFFFCA5A5), RoundedCornerShape(8.dp))
                .padding(horizontal = 10.dp, vertical = 4.dp)
        ) {
            Text(text = "7 → 5  =  -1 CŒUR", color = Color.White, fontSize = 10.5.sp, fontWeight = FontWeight.Black)
        }
    }
}
