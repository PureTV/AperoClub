package com.partytv.app.games.picasso

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.util.Base64
import java.io.ByteArrayOutputStream
import kotlin.random.Random

/**
 * Generates charming, hand-drawn Wish-style cartoon doodles for virtual players (bots)
 * completely offline using Android Canvas, with a safe JVM fallback for unit tests.
 */
object PicassoBotArt {

    fun generateBotDrawingDataUrl(prompt: String, variantSeed: Int): String {
        return runCatching {
            val w = 480
            val h = 480
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            canvas.drawColor(Color.parseColor("#FAF9F5"))

            val lower = prompt.lowercase()
            val rng = Random(prompt.hashCode() + variantSeed * 31)

            when {
                lower.contains("dinosaure") || lower.contains("t-rex") -> drawDino(canvas, rng, lower.contains("roller") || lower.contains("patin"))
                lower.contains("lézard") || lower.contains("lezard") -> drawLizard(canvas, rng, lower.contains("roller") || lower.contains("patin"))
                lower.contains("chat") -> drawCat(canvas, rng)
                lower.contains("soleil") -> drawSun(canvas, rng)
                lower.contains("pizza") -> drawPizza(canvas, rng)
                lower.contains("robot") -> drawRobot(canvas, rng)
                lower.contains("fusée") || lower.contains("lune") || lower.contains("astronaute") -> drawRocket(canvas, rng)
                lower.contains("vampire") || lower.contains("fantôme") -> drawGhostOrVampire(canvas, rng, lower.contains("vampire"))
                lower.contains("poulpe") || lower.contains("pieuvre") -> drawOctopus(canvas, rng)
                lower.contains("poisson") || lower.contains("requin") || lower.contains("baleine") -> drawFish(canvas, rng)
                else -> drawFunnyCharacter(canvas, rng, variantSeed)
            }

            val baos = ByteArrayOutputStream()
            bmp.compress(Bitmap.CompressFormat.PNG, 90, baos)
            bmp.recycle()
            val b64 = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
            "data:image/png;base64,$b64"
        }.getOrElse {
            // Pure JVM unit-test fallback (1x1 valid transparent PNG)
            "data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII="
        }
    }

    fun generateBotGuess(originalPrompt: String, variantSeed: Int): String {
        val lower = originalPrompt.lowercase()
        val funnyGuesses = when {
            lower.contains("dinosaure") || lower.contains("t-rex") -> listOf(
                "Un gros lézard en patins à roulettes",
                "Un crocodile vert qui fait du disco",
                "Un dragon qui a oublié ses ailes"
            )
            lower.contains("chat") -> listOf(
                "Un chat pas très rassuré",
                "Un tigre de Wish qui dort",
                "Un coussin avec des moustaches"
            )
            lower.contains("soleil") -> listOf(
                "Un œuf au plat très cool",
                "Une étoile qui part en vacances",
                "Un citron avec des lunettes"
            )
            lower.contains("pizza") -> listOf(
                "Un camembert attaqué par des tomates",
                "Une roue de vélo au fromage",
                "Une pizza quatre saisons ratée"
            )
            lower.contains("robot") -> listOf(
                "Un grille-pain qui veut danser",
                "Une machine à laver en colère",
                "Un robot fabriqué chez Ikea"
            )
            lower.contains("fusée") -> listOf(
                "Une carotte qui décolle dans l'espace",
                "Un crayon supersonique",
                "Une fusée en carton"
            )
            lower.contains("vampire") -> listOf(
                "Un monsieur qui a besoin de dentifrice",
                "Un vampire allergique à l'ail",
                "Une chauve-souris en costume"
            )
            lower.contains("poulpe") || lower.contains("pieuvre") -> listOf(
                "Une araignée aquatique confuse",
                "Un poulpe qui cherche ses bras",
                "Des spaghettis avec des yeux"
            )
            else -> listOf(
                "Un truc bizarre dessiné les yeux fermés",
                "Une patate très motivée",
                "Un monstre gentil en week-end",
                "Un personnage louche mais joyeux"
            )
        }
        return funnyGuesses[(variantSeed.coerceAtLeast(0)) % funnyGuesses.size]
    }

    private fun inkPaint(width: Float = 8f, colorHex: String = "#18181B"): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = width
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        color = Color.parseColor(colorHex)
    }

    private fun fillPaint(colorHex: String): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.parseColor(colorHex)
    }

    private fun drawDino(c: Canvas, rng: Random, withRollers: Boolean) {
        c.save()
        c.translate(240f, 248f)
        c.scale(1.22f, 1.22f)
        c.translate(-240f, -248f)
        val ink = inkPaint(9f)
        val green = fillPaint("#34D399")
        val belly = fillPaint("#D9F99D")
        val red = fillPaint("#EF4444")
        val wobble = rng.nextInt(-14, 15).toFloat()

        // Ground shadow
        c.drawOval(RectF(120f, 385f, 360f, 415f), fillPaint("#E5E7EB"))

        // Body + tail + head silhouette
        val body = Path().apply {
            moveTo(155f, 175f + wobble * 0.3f)
            quadTo(115f, 140f, 175f, 100f)
            quadTo(250f, 85f, 265f, 150f)
            quadTo(255f, 200f, 285f, 240f)
            quadTo(355f, 255f, 405f, 210f)
            quadTo(380f, 290f, 315f, 315f)
            quadTo(235f, 345f, 185f, 310f)
            quadTo(165f, 245f, 155f, 175f + wobble * 0.3f)
            close()
        }
        c.drawPath(body, green)
        c.drawPath(body, ink)

        // Belly patch
        c.drawOval(RectF(195f, 215f, 275f, 315f), belly)

        // Spikes
        listOf(125f, 165f, 205f, 245f).forEachIndexed { idx, y ->
            val sx = 252f + idx * 14f
            val spike = Path().apply {
                moveTo(sx, y)
                lineTo(sx + 24f, y - 16f)
                lineTo(sx + 18f, y + 18f)
                close()
            }
            c.drawPath(spike, fillPaint("#10B981"))
            c.drawPath(spike, inkPaint(6f))
        }

        // Legs + rollers
        c.drawLine(210f, 325f, 200f, 370f, ink)
        c.drawLine(275f, 320f, 295f, 370f, ink)
        if (withRollers) {
            listOf(180f, 275f).forEach { rx ->
                c.drawRoundRect(RectF(rx, 355f, rx + 52f, 385f), 10f, 10f, red)
                c.drawRoundRect(RectF(rx, 355f, rx + 52f, 385f), 10f, 10f, inkPaint(6f))
                c.drawCircle(rx + 12f, 393f, 10f, fillPaint("#1F2937"))
                c.drawCircle(rx + 40f, 393f, 10f, fillPaint("#1F2937"))
            }
        }

        // Googly eyes & big toothy smile
        c.drawCircle(185f, 130f, 14f, fillPaint("#FFFFFF"))
        c.drawCircle(185f, 130f, 14f, inkPaint(5f))
        c.drawCircle(182f, 132f, 5f, fillPaint("#111827"))
        c.drawCircle(216f, 132f, 13f, fillPaint("#FFFFFF"))
        c.drawCircle(216f, 132f, 13f, inkPaint(5f))
        c.drawCircle(214f, 130f, 5f, fillPaint("#111827"))
        c.drawArc(RectF(145f, 145f, 215f, 185f), 10f, 150f, false, inkPaint(6f))
        c.restore()
    }

    private fun drawLizard(c: Canvas, rng: Random, withRollers: Boolean) {
        c.save()
        c.translate(240f, 260f)
        c.scale(1.24f, 1.24f)
        c.translate(-240f, -260f)
        val ink = inkPaint(8f)
        val lime = fillPaint("#84CC16")
        val spots = fillPaint("#4D7C0F")
        val purple = fillPaint("#8B5CF6")

        c.drawOval(RectF(110f, 386f, 365f, 410f), fillPaint("#E2E8F0"))

        // Chubby bumpy lizard leaning forward
        val body = Path().apply {
            moveTo(135f, 235f)
            cubicTo(115f, 175f, 195f, 130f, 245f, 165f)
            cubicTo(285f, 195f, 295f, 235f, 335f, 255f)
            cubicTo(385f, 275f, 405f, 230f, 385f, 200f)
            cubicTo(415f, 245f, 385f, 315f, 315f, 325f)
            cubicTo(255f, 345f, 145f, 340f, 135f, 235f)
            close()
        }
        c.drawPath(body, lime)
        c.drawPath(body, ink)

        listOf(185f to 245f, 235f to 270f, 275f to 255f).forEach { (sx, sy) ->
            c.drawCircle(sx + rng.nextInt(-6, 7), sy, 10f, spots)
        }

        // Arms flailing & funny motion lines
        c.drawLine(145f, 235f, 95f, 195f, ink)
        c.drawLine(275f, 225f, 325f, 185f, ink)
        c.drawArc(RectF(365f, 150f, 415f, 195f), -40f, 120f, false, inkPaint(4f, "#64748B"))

        // Legs + violet inline skates (distinct from dino's red quad rollers)
        c.drawLine(195f, 330f, 182f, 368f, ink)
        c.drawLine(275f, 328f, 295f, 368f, ink)
        if (withRollers) {
            listOf(155f, 270f).forEach { rx ->
                c.drawRoundRect(RectF(rx, 355f, rx + 56f, 380f), 12f, 12f, purple)
                c.drawRoundRect(RectF(rx, 355f, rx + 56f, 380f), 12f, 12f, inkPaint(5f))
                c.drawCircle(rx + 10f, 390f, 8f, fillPaint("#06B6D4"))
                c.drawCircle(rx + 28f, 390f, 8f, fillPaint("#06B6D4"))
                c.drawCircle(rx + 46f, 390f, 8f, fillPaint("#06B6D4"))
            }
        }
        // Huge derpy frog/lizard eyes on top
        c.drawCircle(175f, 145f, 18f, fillPaint("#FFFFFF")); c.drawCircle(175f, 145f, 18f, inkPaint(6f))
        c.drawCircle(170f, 145f, 6f, fillPaint("#111827"))
        c.drawCircle(216f, 142f, 17f, fillPaint("#FFFFFF")); c.drawCircle(216f, 142f, 17f, inkPaint(6f))
        c.drawCircle(222f, 142f, 6f, fillPaint("#111827"))
        // Wavy goofy smile + sticking tongue
        c.drawArc(RectF(150f, 168f, 225f, 204f), 15f, 150f, false, inkPaint(6f))
        c.drawLine(212f, 198f, 226f, 214f, inkPaint(7f, "#EC4899"))
        c.restore()
    }

    private fun drawCat(c: Canvas, rng: Random) {
        val ink = inkPaint(8f)
        val orange = fillPaint("#FB923C")
        val ears = Path().apply {
            moveTo(155f, 165f); lineTo(145f, 95f); lineTo(205f, 140f)
            moveTo(275f, 140f); lineTo(335f, 95f); lineTo(325f, 165f)
        }
        c.drawPath(ears, orange); c.drawPath(ears, ink)
        c.drawOval(RectF(140f, 135f, 340f, 315f), orange)
        c.drawOval(RectF(140f, 135f, 340f, 315f), ink)
        // Sleeping or wide eyes
        c.drawArc(RectF(180f, 195f, 220f, 225f), 0f, 180f, false, inkPaint(6f))
        c.drawArc(RectF(260f, 195f, 300f, 225f), 0f, 180f, false, inkPaint(6f))
        // Nose & whiskers
        c.drawCircle(240f, 232f, 8f, fillPaint("#F43F5E"))
        c.drawLine(115f, 225f, 175f, 232f, inkPaint(5f))
        c.drawLine(115f, 248f, 175f, 244f, inkPaint(5f))
        c.drawLine(305f, 232f, 365f, 225f, inkPaint(5f))
        c.drawLine(305f, 244f, 365f, 248f, inkPaint(5f))
        // Curled tail
        val tail = Path().apply {
            moveTo(325f, 285f)
            cubicTo(395f, 285f, 400f, 210f, 360f + rng.nextInt(-15, 15), 205f)
        }
        c.drawPath(tail, inkPaint(14f, "#FB923C"))
        c.drawPath(tail, inkPaint(7f))
    }

    private fun drawSun(c: Canvas, rng: Random) {
        val yellow = fillPaint("#FACC15")
        val ink = inkPaint(8f)
        for (i in 0 until 10) {
            val a = (i * 36.0) * Math.PI / 180.0
            val x1 = 240f + (108f * Math.cos(a)).toFloat()
            val y1 = 240f + (108f * Math.sin(a)).toFloat()
            val x2 = 240f + ((158f + rng.nextInt(-10, 14)) * Math.cos(a)).toFloat()
            val y2 = 240f + ((158f + rng.nextInt(-10, 14)) * Math.sin(a)).toFloat()
            c.drawLine(x1, y1, x2, y2, inkPaint(10f, "#F59E0B"))
        }
        c.drawCircle(240f, 240f, 92f, yellow)
        c.drawCircle(240f, 240f, 92f, ink)
        // Cool sunglasses
        val glass = fillPaint("#111827")
        c.drawRoundRect(RectF(175f, 205f, 232f, 242f), 8f, 8f, glass)
        c.drawRoundRect(RectF(248f, 205f, 305f, 242f), 8f, 8f, glass)
        c.drawLine(232f, 218f, 248f, 218f, inkPaint(6f))
        c.drawArc(RectF(205f, 252f, 275f, 290f), 10f, 160f, false, inkPaint(7f))
    }

    private fun drawPizza(c: Canvas, rng: Random) {
        val slice = Path().apply {
            moveTo(240f, 95f)
            lineTo(375f, 345f)
            quadTo(240f, 388f, 105f, 345f)
            close()
        }
        c.drawPath(slice, fillPaint("#FDE047"))
        c.drawPath(slice, inkPaint(8f))
        val crust = Path().apply {
            moveTo(105f, 345f)
            quadTo(240f, 388f, 375f, 345f)
        }
        c.drawPath(crust, inkPaint(22f, "#D97706"))
        listOf(240f to 195f, 205f to 275f, 278f to 285f, 245f to 322f).forEach { (px, py) ->
            c.drawCircle(px + rng.nextInt(-8, 9), py, 20f, fillPaint("#EF4444"))
            c.drawCircle(px + rng.nextInt(-8, 9), py, 20f, inkPaint(5f))
        }
    }

    private fun drawRobot(c: Canvas, rng: Random) {
        val ink = inkPaint(8f)
        c.drawLine(240f, 75f, 240f, 120f, ink)
        c.drawCircle(240f, 68f, 14f, fillPaint("#EF4444"))
        c.drawRoundRect(RectF(155f, 120f, 325f, 230f), 20f, 20f, fillPaint("#94A3B8"))
        c.drawRoundRect(RectF(155f, 120f, 325f, 230f), 20f, 20f, ink)
        c.drawCircle(205f, 165f, 16f, fillPaint("#38BDF8"))
        c.drawCircle(275f, 165f, 16f, fillPaint("#38BDF8"))
        c.drawRect(RectF(195f, 198f, 285f, 214f), fillPaint("#FACC15"))
        c.drawRoundRect(RectF(135f, 245f, 345f, 375f), 16f, 16f, fillPaint("#64748B"))
        c.drawRoundRect(RectF(135f, 245f, 345f, 375f), 16f, 16f, ink)
        c.drawLine(135f, 275f, 80f, 240f + rng.nextInt(-25, 25), ink)
        c.drawLine(345f, 275f, 400f, 240f + rng.nextInt(-25, 25), ink)
    }

    private fun drawRocket(c: Canvas, rng: Random) {
        val ink = inkPaint(8f)
        val flame = Path().apply {
            moveTo(210f, 335f); lineTo(240f, 415f + rng.nextInt(-10, 12)); lineTo(270f, 335f); close()
        }
        c.drawPath(flame, fillPaint("#F97316"))
        val body = Path().apply {
            moveTo(240f, 75f)
            quadTo(310f, 175f, 285f, 335f)
            lineTo(195f, 335f)
            quadTo(170f, 175f, 240f, 75f)
            close()
        }
        c.drawPath(body, fillPaint("#E2E8F0"))
        c.drawPath(body, ink)
        c.drawCircle(240f, 195f, 32f, fillPaint("#38BDF8"))
        c.drawCircle(240f, 195f, 32f, ink)
        // Stars
        listOf(95f to 130f, 375f to 145f, 110f to 310f).forEach { (sx, sy) ->
            c.drawCircle(sx, sy, 8f, fillPaint("#FACC15"))
        }
    }

    private fun drawGhostOrVampire(c: Canvas, rng: Random, vampire: Boolean) {
        val ink = inkPaint(8f)
        val shape = Path().apply {
            moveTo(155f, 355f)
            lineTo(155f, 195f)
            cubicTo(155f, 100f, 325f, 100f, 325f, 195f)
            lineTo(325f, 355f)
            lineTo(285f, 325f)
            lineTo(240f, 360f)
            lineTo(195f, 325f)
            close()
        }
        c.drawPath(shape, fillPaint(if (vampire) "#E9D5FF" else "#FFFFFF"))
        c.drawPath(shape, ink)
        c.drawCircle(210f, 195f, 14f, fillPaint("#111827"))
        c.drawCircle(270f, 195f, 14f, fillPaint("#111827"))
        c.drawOval(RectF(215f, 232f, 265f, 268f), fillPaint(if (vampire) "#EF4444" else "#111827"))
        if (vampire) {
            c.drawLine(225f, 235f, 228f, 255f, inkPaint(5f, "#FFFFFF"))
            c.drawLine(255f, 235f, 252f, 255f, inkPaint(5f, "#FFFFFF"))
        }
        rng.nextInt()
    }

    private fun drawOctopus(c: Canvas, rng: Random) {
        val pink = fillPaint("#EC4899")
        val ink = inkPaint(8f)
        for (i in 0 until 6) {
            val sx = 125f + i * 46f
            val tent = Path().apply {
                moveTo(240f, 240f)
                quadTo(sx, 320f, sx + rng.nextInt(-18, 19), 385f)
            }
            c.drawPath(tent, inkPaint(16f, "#EC4899"))
            c.drawPath(tent, inkPaint(6f))
        }
        c.drawCircle(240f, 185f, 82f, pink)
        c.drawCircle(240f, 185f, 82f, ink)
        c.drawCircle(210f, 175f, 15f, fillPaint("#FFFFFF"))
        c.drawCircle(270f, 175f, 15f, fillPaint("#FFFFFF"))
        c.drawCircle(212f, 175f, 6f, fillPaint("#111827"))
        c.drawCircle(268f, 175f, 6f, fillPaint("#111827"))
    }

    private fun drawFish(c: Canvas, rng: Random) {
        val blue = fillPaint("#38BDF8")
        val ink = inkPaint(8f)
        val tail = Path().apply {
            moveTo(315f, 240f); lineTo(395f, 175f); lineTo(395f, 305f); close()
        }
        c.drawPath(tail, fillPaint("#FACC15"))
        c.drawPath(tail, ink)
        c.drawOval(RectF(105f, 165f, 330f, 315f), blue)
        c.drawOval(RectF(105f, 165f, 330f, 315f), ink)
        c.drawCircle(165f, 222f, 16f, fillPaint("#FFFFFF"))
        c.drawCircle(162f, 222f, 7f, fillPaint("#111827"))
        c.drawCircle(85f, 155f + rng.nextInt(-10, 10), 10f, inkPaint(5f, "#38BDF8"))
        c.drawCircle(68f, 118f, 14f, inkPaint(5f, "#38BDF8"))
    }

    private fun drawFunnyCharacter(c: Canvas, rng: Random, seed: Int) {
        val ink = inkPaint(8f)
        val colors = listOf("#38BDF8", "#A855F7", "#FACC15", "#EC4899", "#22C55E")
        val fill = fillPaint(colors[Math.abs(seed) % colors.size])
        c.drawOval(RectF(145f, 130f, 335f, 320f), fill)
        c.drawOval(RectF(145f, 130f, 335f, 320f), ink)
        // Arms & legs
        c.drawLine(145f, 240f, 85f, 195f + rng.nextInt(-25, 25), ink)
        c.drawLine(335f, 240f, 395f, 195f + rng.nextInt(-25, 25), ink)
        c.drawLine(200f, 320f, 185f, 395f, ink)
        c.drawLine(280f, 320f, 295f, 395f, ink)
        // Derpy eyes
        c.drawCircle(205f, 200f, 20f, fillPaint("#FFFFFF"))
        c.drawCircle(205f, 200f, 20f, inkPaint(5f))
        c.drawCircle(210f, 204f, 7f, fillPaint("#111827"))
        c.drawCircle(275f, 195f, 16f, fillPaint("#FFFFFF"))
        c.drawCircle(275f, 195f, 16f, inkPaint(5f))
        c.drawCircle(270f, 192f, 6f, fillPaint("#111827"))
        c.drawArc(RectF(190f, 242f, 290f, 288f), 10f, 160f, false, ink)
    }
}
