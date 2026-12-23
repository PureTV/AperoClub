package com.partytv.app.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.os.Build
import android.util.Base64
import android.util.Log
import android.util.LruCache
import java.nio.ByteBuffer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.security.MessageDigest

/**
 * Memory-bounded LRU cache for decoded asset bitmaps and player selfies.
 * Sized to ~24 MB to stay comfortably within 1 GB RAM Android TV / Fire Stick limits.
 */
object AssetBitmapCache {
    private const val MAX_CACHE_BYTES = 24 * 1024 * 1024

    private val cache = object : LruCache<String, ImageBitmap>(MAX_CACHE_BYTES) {
        override fun sizeOf(key: String, value: ImageBitmap): Int {
            val bytesPerPixel = if (value.config == androidx.compose.ui.graphics.ImageBitmapConfig.Rgb565) 2 else 4
            return value.width * value.height * bytesPerPixel
        }
    }

    fun get(key: String): ImageBitmap? = cache.get(key)

    fun put(key: String, bitmap: ImageBitmap) {
        cache.put(key, bitmap)
    }

    suspend fun loadAssetBitmap(
        context: Context,
        assetPath: String,
        maxWidth: Int,
        maxHeight: Int
    ): ImageBitmap? {
        val key = "$assetPath@${maxWidth}x$maxHeight"
        cache.get(key)?.let { return it }

        return withContext(Dispatchers.IO) {
            cache.get(key)?.let { return@withContext it }
            runCatching {
                val bytes = context.assets.open(assetPath).use { it.readBytes() }
                val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, boundsOpts)

                var sampleSize = 1
                val srcW = boundsOpts.outWidth
                val srcH = boundsOpts.outHeight
                if (srcW > 0 && srcH > 0) {
                    while ((srcW / sampleSize) > maxWidth * 2 || (srcH / sampleSize) > maxHeight * 2) {
                        sampleSize *= 2
                    }
                }

                val isOpaqueJpg = assetPath.endsWith(".jpg", ignoreCase = true) ||
                    assetPath.endsWith(".jpeg", ignoreCase = true)
                val decodeOpts = BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                    inPreferredConfig = if (isOpaqueJpg) Bitmap.Config.RGB_565 else Bitmap.Config.ARGB_8888
                }

                var decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
                if (decoded == null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    decoded = ImageDecoder.decodeBitmap(ImageDecoder.createSource(ByteBuffer.wrap(bytes))) { decoder, _, _ ->
                        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                        if (sampleSize > 1) decoder.setTargetSampleSize(sampleSize)
                    }
                }
                if (decoded == null) return@withContext null

                val img = decoded.asImageBitmap()
                cache.put(key, img)
                img
            }.onFailure { err ->
                Log.w("AssetBitmapCache", "Failed loading asset $assetPath: ${err.message}")
            }.getOrNull()
        }
    }

    suspend fun loadSelfieBitmap(base64: String): ImageBitmap? {
        val hash = sha256Short(base64)
        val key = "selfie:$hash"
        cache.get(key)?.let { return it }

        return withContext(Dispatchers.IO) {
            cache.get(key)?.let { return@withContext it }
            runCatching {
                val clean = base64.substringAfter("base64,", base64)
                val bytes = Base64.decode(clean, Base64.DEFAULT)
                val opts = BitmapFactory.Options().apply {
                    inPreferredConfig = Bitmap.Config.RGB_565
                }
                val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts) ?: return@withContext null
                val img = bmp.asImageBitmap()
                cache.put(key, img)
                img
            }.getOrNull()
        }
    }

    suspend fun loadNetworkBitmap(url: String, maxSize: Int = 600): ImageBitmap? {
        if (url.isBlank()) return null
        val key = "net:$url@$maxSize"
        cache.get(key)?.let { return it }

        return withContext(Dispatchers.IO) {
            cache.get(key)?.let { return@withContext it }
            runCatching {
                val conn = (java.net.URL(url).openConnection() as java.net.HttpURLConnection).apply {
                    connectTimeout = 5000
                    readTimeout = 6000
                }
                try {
                    val bytes = conn.inputStream.use { it.readBytes() }
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                    var sample = 1
                    while ((bounds.outWidth / sample) > maxSize * 2 || (bounds.outHeight / sample) > maxSize * 2) {
                        sample *= 2
                    }
                    val opts = BitmapFactory.Options().apply {
                        inSampleSize = sample
                        inPreferredConfig = Bitmap.Config.RGB_565
                    }
                    val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts) ?: return@withContext null
                    val img = bmp.asImageBitmap()
                    cache.put(key, img)
                    img
                } finally {
                    conn.disconnect()
                }
            }.getOrNull()
        }
    }

    private fun sha256Short(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
        return digest.take(8).joinToString("") { "%02x".format(it) }
    }
}

@Composable
fun rememberAssetImage(
    assetPath: String,
    maxWidth: Int = 512,
    maxHeight: Int = 512
): ImageBitmap? {
    val context = LocalContext.current
    val key = "$assetPath@${maxWidth}x$maxHeight"
    val state by produceState<ImageBitmap?>(initialValue = AssetBitmapCache.get(key), key1 = key) {
        val cached = AssetBitmapCache.get(key)
        value = cached ?: AssetBitmapCache.loadAssetBitmap(context, assetPath, maxWidth, maxHeight)
    }
    return state
}

@Composable
fun rememberSelfieImage(selfieBase64: String?): ImageBitmap? {
    val state by produceState<ImageBitmap?>(initialValue = null, key1 = selfieBase64) {
        value = if (!selfieBase64.isNullOrBlank()) {
            AssetBitmapCache.loadSelfieBitmap(selfieBase64)
        } else {
            null
        }
    }
    return state
}

@Composable
fun rememberNetworkImage(url: String?, maxSize: Int = 600): ImageBitmap? {
    val key = url ?: ""
    val state by produceState<ImageBitmap?>(initialValue = if (key.isNotBlank()) AssetBitmapCache.get("net:$key@$maxSize") else null, key1 = key) {
        value = if (!url.isNullOrBlank()) {
            AssetBitmapCache.loadNetworkBitmap(url, maxSize)
        } else {
            null
        }
    }
    return state
}
