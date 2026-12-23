package com.partytv.app.ui

import android.annotation.SuppressLint
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.partytv.app.games.soifdepouvoir.SoifDePouvoirBoard
import com.partytv.app.games.soifdepouvoir.SoifStatePayload
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun SoifDePouvoirTvScreen(state: SoifStatePayload?) {
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var pageLoaded by remember { mutableStateOf(false) }

    LaunchedEffect(state, pageLoaded) {
        if (pageLoaded && state != null) {
            val json = Json.encodeToString(state)
            webViewRef?.evaluateJavascript("window.updateSoifState && window.updateSoifState($json);", null)
        }
    }

    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { context ->
            WebView(context).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.mediaPlaybackRequiresUserGesture = false
                webViewClient = object : WebViewClient() {
                    override fun onPageFinished(view: WebView?, url: String?) {
                        pageLoaded = true
                        val boardJson = Json.encodeToString(SoifDePouvoirBoard.tiles)
                        view?.evaluateJavascript("window.initSoifBoard && window.initSoifBoard($boardJson);", null)
                        state?.let {
                            val json = Json.encodeToString(it)
                            view?.evaluateJavascript("window.updateSoifState && window.updateSoifState($json);", null)
                        }
                    }
                }
                loadUrl("file:///android_asset/tv/soif_de_pouvoir.html")
                webViewRef = this
            }
        }
    )
}
