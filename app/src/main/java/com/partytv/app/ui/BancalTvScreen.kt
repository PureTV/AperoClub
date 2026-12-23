package com.partytv.app.ui

import android.annotation.SuppressLint
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.partytv.app.games.bancal.BancalStatePayload

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun BancalTvScreen(state: BancalStatePayload?) {
    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { context ->
            WebView(context).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.mediaPlaybackRequiresUserGesture = false
                setBackgroundColor(0xFF4E7B96.toInt())
                webViewClient = object : WebViewClient() {}
                loadUrl("http://127.0.0.1:8080/tv/bancal_tv.html")
            }
        }
    )
}
