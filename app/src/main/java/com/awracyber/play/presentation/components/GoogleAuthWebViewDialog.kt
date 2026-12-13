package com.awracyber.play.presentation.components

import androidx.compose.material3.MaterialTheme
import android.annotation.SuppressLint
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.awracyber.play.presentation.theme.CyberBackground
import com.awracyber.play.presentation.theme.CyberSurface
import com.awracyber.play.presentation.theme.NeonCyan
import com.awracyber.play.presentation.theme.TextPrimary

enum class AuthProvider(val title: String, val loginUrl: String, val targetDomain: String) {
    YOUTUBE(
        title = "Login YouTube dengan Google",
        loginUrl = "https://accounts.google.com/ServiceLogin?service=youtube&continue=https%3A%2F%2Fmusic.youtube.com%2F",
        targetDomain = "https://music.youtube.com"
    ),
    JOOX(
        title = "Login JOOX Indonesia",
        loginUrl = "https://www.joox.com/id",
        targetDomain = "https://www.joox.com"
    ),
    SPOTIFY(
        title = "Login Spotify",
        loginUrl = "https://accounts.spotify.com/id/login?continue=https%3A%2F%2Fopen.spotify.com%2F",
        targetDomain = "https://open.spotify.com"
    ),
    APPLE_MUSIC(
        title = "Login Apple Music",
        loginUrl = "https://music.apple.com/id/browse",
        targetDomain = "https://music.apple.com"
    )
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun GoogleAuthWebViewDialog(
    provider: AuthProvider,
    onAuthSuccess: (cookie: String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val webView = remember(provider) {
        WebView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            CookieManager.getInstance().setAcceptCookie(true)
            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.databaseEnabled = true
            settings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
            settings.userAgentString =
                "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
            webChromeClient = WebChromeClient()
            webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    val currentUrl = url.orEmpty()
                    val cookies = CookieManager.getInstance().getCookie(provider.targetDomain).orEmpty()
                    val isAuthed = when (provider) {
                        AuthProvider.YOUTUBE ->
                            currentUrl.contains("youtube.com") &&
                                (cookies.contains("SID=") || cookies.contains("SAPISID=") || cookies.contains("LOGIN_INFO="))
                        AuthProvider.JOOX ->
                            currentUrl.contains("joox.com") &&
                                (cookies.contains("wmid=") || cookies.contains("session_key=") || cookies.contains("joox"))
                        AuthProvider.SPOTIFY ->
                            currentUrl.contains("open.spotify.com") &&
                                (cookies.contains("sp_dc=") || cookies.contains("sp_t=") || cookies.contains("sp_key="))
                        AuthProvider.APPLE_MUSIC ->
                            currentUrl.contains("music.apple.com") &&
                                (cookies.contains("media-user-token=") || cookies.contains("itctx=") || cookies.contains("mz_at0-"))
                    }
                    if (isAuthed) {
                        CookieManager.getInstance().flush()
                        onAuthSuccess(cookies)
                    }
                }
            }
            loadUrl(provider.loginUrl)
        }
    }

    DisposableEffect(webView) {
        onDispose {
            webView.stopLoading()
            webView.destroy()
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(CyberBackground)
                .statusBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CyberSurface)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = provider.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = NeonCyan,
                    fontWeight = FontWeight.Bold
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Tutup", tint = TextPrimary)
                }
            }

            AndroidView(
                factory = { webView },
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}
