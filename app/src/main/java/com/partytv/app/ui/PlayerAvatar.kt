package com.partytv.app.ui

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.partytv.app.R
import com.partytv.app.core.Player

@Composable
fun PlayerToken(
    player: Player,
    size: Dp = 56.dp,
    borderWidth: Dp = 3.dp,
    overrideBorderColor: Color? = null
) {
    val borderColor = overrideBorderColor ?: Color(player.color.hex)
    val selfieBitmap = remember(player.selfieBase64) {
        player.selfieBase64?.let { b64 ->
            runCatching {
                val clean = b64.substringAfter("base64,", b64)
                val bytes = Base64.decode(clean, Base64.DEFAULT)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
            }.getOrNull()
        }
    }

    val avatarDrawable = when (player.avatar) {
        "avatar_2" -> R.drawable.avatar_2
        "avatar_3" -> R.drawable.avatar_3
        "avatar_4" -> R.drawable.avatar_4
        "avatar_5" -> R.drawable.avatar_5
        "avatar_6" -> R.drawable.avatar_6
        "avatar_7" -> R.drawable.avatar_7
        "avatar_8" -> R.drawable.avatar_8
        "avatar_9" -> R.drawable.avatar_9
        "avatar_10" -> R.drawable.avatar_10
        "avatar_11" -> R.drawable.avatar_11
        else -> R.drawable.avatar_1
    }

    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(Color(0xFF1E120B))
            .border(borderWidth, borderColor, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (selfieBitmap != null) {
            Image(
                bitmap = selfieBitmap,
                contentDescription = player.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(size)
                    .clip(CircleShape)
            )
        } else {
            Image(
                painter = painterResource(id = avatarDrawable),
                contentDescription = player.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(size)
                    .clip(CircleShape)
            )
        }
    }
}
