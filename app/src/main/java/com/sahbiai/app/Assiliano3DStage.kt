package com.sahbiai.app

import android.annotation.SuppressLint
import android.os.Handler
import android.os.Looper
import android.view.View
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView

/**
 * 3D digital-human stage rendered with WebGL/Three.js.
 * HumanForge supplies the rigged CC0 human mesh and facial blendshapes.
 * The web stage is local HTML; model/runtime assets are cached by WebView after first load.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun Assiliano3DStage(
    isSpeaking: Boolean,
    onAvatarTap: () -> Unit,
    onAvatarReady: () -> Unit,
    onAvatarError: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val latestTap = rememberUpdatedState(onAvatarTap)
    val latestReady = rememberUpdatedState(onAvatarReady)
    val latestError = rememberUpdatedState(onAvatarError)
    val ready = remember { mutableStateOf(false) }

    val bridge = remember {
        object {
            private val mainHandler = Handler(Looper.getMainLooper())

            @JavascriptInterface
            fun onAvatarTap() {
                mainHandler.post { latestTap.value.invoke() }
            }

            @JavascriptInterface
            fun onAvatarReady() {
                mainHandler.post {
                    ready.value = true
                    latestReady.value.invoke()
                }
            }

            @JavascriptInterface
            fun onAvatarError(message: String) {
                mainHandler.post {
                    latestError.value(message.take(160))
                }
            }
        }
    }

    val webView = remember {
        WebView(context).apply {
            setLayerType(View.LAYER_TYPE_HARDWARE, null)
            setBackgroundColor(android.graphics.Color.TRANSPARENT)
            isVerticalScrollBarEnabled = false
            isHorizontalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                databaseEnabled = true
                mediaPlaybackRequiresUserGesture = false
                cacheMode = WebSettings.LOAD_DEFAULT
                mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                allowFileAccess = false
                allowContentAccess = false
                setSupportZoom(false)
            }
            addJavascriptInterface(bridge, "AssilianoNative")
            webChromeClient = WebChromeClient()
            webViewClient = WebViewClient()

            val page = context.assets.open("assiliano3d/index.html")
                .bufferedReader(Charsets.UTF_8).use { it.readText() }
            loadDataWithBaseURL(
                "https://appassets.androidplatform.net/assets/assiliano3d/",
                page,
                "text/html",
                "UTF-8",
                null
            )
        }
    }

    LaunchedEffect(isSpeaking, ready.value) {
        if (ready.value) {
            webView.evaluateJavascript(
                "window.Assiliano3D && window.Assiliano3D.setSpeaking(" + isSpeaking.toString() + ");",
                null
            )
        }
    }

    AndroidView(
        factory = { webView },
        modifier = modifier
    )

    DisposableEffect(webView) {
        onDispose {
            webView.stopLoading()
            webView.removeJavascriptInterface("AssilianoNative")
            webView.destroy()
        }
    }
}
