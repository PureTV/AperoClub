package com.partytv.app.games.drunkopoly

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.util.concurrent.ConcurrentHashMap

@Serializable
data class BoardResolution(
    val width: Int = 1920,
    val height: Int = 1080
)

@Serializable
data class BoardTileCoord(
    val id: Int,
    val x: Float,
    val y: Float,
    val depth: Float = 0f,
    val in_frame: Boolean = true,
    val name: String = "",
    val type: String = "",
    val z_order: Int = 0
)

@Serializable
data class BoardLayoutCam(
    val resolution: BoardResolution = BoardResolution(),
    val tiles: List<BoardTileCoord> = emptyList()
)

@Serializable
data class SelfieCenter(
    val x: Float,
    val y: Float
)

@Serializable
data class PawnCamLayout(
    val selfie_center: SelfieCenter,
    val selfie_radius_px: Float
)

@Serializable
data class PawnLayout(
    val sprite_size: BoardResolution = BoardResolution(512, 640),
    val cameras: Map<String, PawnCamLayout> = emptyMap(),
    val colors: List<String> = emptyList()
)

object DrunkopolyAssets {
    private val json = Json { ignoreUnknownKeys = true }

    private var cachedLayouts: List<BoardLayoutCam>? = null
    private var cachedPawnLayout: PawnLayout? = null
    private val bitmapCache = ConcurrentHashMap<String, ImageBitmap>()

    fun getBoardLayouts(context: Context): List<BoardLayoutCam> {
        cachedLayouts?.let { return it }
        val list = (0..7).map { cam ->
            val text = context.assets.open("drunkopoly/board_layout_cam_$cam.json")
                .bufferedReader().use { it.readText() }
            json.decodeFromString<BoardLayoutCam>(text)
        }
        cachedLayouts = list
        return list
    }

    fun getPawnLayout(context: Context): PawnLayout {
        cachedPawnLayout?.let { return it }
        val text = context.assets.open("pawns/pawn_layout.json")
            .bufferedReader().use { it.readText() }
        val parsed = json.decodeFromString<PawnLayout>(text)
        cachedPawnLayout = parsed
        return parsed
    }

    /**
     * Loads a single board camera bitmap WITHOUT caching it in bitmapCache,
     * downsampling 4K (3840x2160) -> 1080p (inSampleSize = 2) for Fire TV Stick 1GB RAM.
     */
    fun loadBoardCameraBitmap(context: Context, camIdx: Int): ImageBitmap? {
        return try {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? android.app.ActivityManager
            val isLowRam = am?.isLowRamDevice == true
            val opts = BitmapFactory.Options().apply {
                inSampleSize = 2
                inPreferredConfig = if (isLowRam) Bitmap.Config.RGB_565 else Bitmap.Config.ARGB_8888
            }
            context.assets.open("drunkopoly/board_cam_$camIdx.webp").use { stream ->
                BitmapFactory.decodeStream(stream, null, opts)?.asImageBitmap()
            }
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Preloads all card_kit sprites and Black Edition 3D dice asynchronously off the UI thread.
     */
    suspend fun preloadCardSprites(context: Context) = withContext(Dispatchers.IO) {
        val files = listOf(
            "carte_base_vierge.png",
            "suit_pique.png", "suit_coeur.png", "suit_carreau.png", "suit_trefle.png",
            "rank_1.png", "rank_2.png", "rank_3.png", "rank_4.png", "rank_5.png",
            "rank_6.png", "rank_7.png", "rank_8.png", "rank_9.png", "rank_10.png",
            "rank_V.png", "rank_D.png", "rank_R.png", "rank_A.png", "rank_J.png",
            "char_valet.png", "char_dame.png", "char_roi.png", "char_joker.png"
        )
        files.forEach { loadImageBitmap(context, "cards_kit/sprites/$it") }
        (1..6).forEach { face -> loadImageBitmap(context, "dice/dice_$face.webp") }
    }

    fun loadImageBitmap(context: Context, assetPath: String, opaque: Boolean = false): ImageBitmap? {
        bitmapCache[assetPath]?.let { return it }
        return try {
            val opts = BitmapFactory.Options().apply {
                inPreferredConfig = if (opaque) Bitmap.Config.RGB_565 else Bitmap.Config.ARGB_8888
            }
            context.assets.open(assetPath).use { stream ->
                BitmapFactory.decodeStream(stream, null, opts)?.asImageBitmap()?.also {
                    bitmapCache[assetPath] = it
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Picks the best camera (0..7) for a given tileId based on in_frame and minimum depth.
     */
    fun bestCameraForTile(layouts: List<BoardLayoutCam>, tileId: Int): Int {
        var bestCam = 0
        var bestDepth = Float.MAX_VALUE
        layouts.forEachIndexed { camIdx, layout ->
            val tile = layout.tiles.firstOrNull { it.id == tileId }
            if (tile != null && tile.in_frame && tile.depth < bestDepth) {
                bestDepth = tile.depth
                bestCam = camIdx
            }
        }
        return bestCam
    }

    private val PAWN_COLORS = listOf("purple", "yellow", "red", "blue", "green", "white")

    fun pawnColorForIndex(index: Int): String = PAWN_COLORS[index % PAWN_COLORS.size]

    fun pawnColorForPlayerColor(color: com.partytv.app.core.PlayerColor?): String = when (color) {
        com.partytv.app.core.PlayerColor.PURPLE -> "purple"
        com.partytv.app.core.PlayerColor.YELLOW -> "yellow"
        com.partytv.app.core.PlayerColor.RED -> "red"
        com.partytv.app.core.PlayerColor.BLUE -> "blue"
        com.partytv.app.core.PlayerColor.GREEN -> "green"
        else -> "white"
    }
}
