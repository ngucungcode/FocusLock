package com.focuslock.fl.browser

import android.annotation.SuppressLint
import android.net.Uri
import android.os.Bundle
import android.view.ViewGroup
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.focuslock.fl.FocusLockApp
import com.focuslock.fl.ui.theme.AlertCrimson
import com.focuslock.fl.ui.theme.FocusLockTheme
import com.focuslock.fl.ui.theme.OledBlack
import com.focuslock.fl.ui.theme.SurfaceDark
import com.focuslock.fl.ui.theme.TextSecondary
import java.io.ByteArrayInputStream

class StudyBrowserActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            FocusLockTheme {
                val state by FocusLockApp.instance.sessionStore.state.collectAsState()
                val allowedDomains = remember(state.allowedDomains) {
                    state.allowedDomains.ifEmpty {
                        setOf("vi.wikipedia.org", "en.wikipedia.org", "dictionary.cambridge.org")
                    }
                }
                StudyBrowserScreen(
                    allowedDomains = allowedDomains,
                    onClose = { finish() }
                )
            }
        }
    }
}

private val ALWAYS_BLOCKED_SOCIAL_HOSTS = listOf(
    "youtube.com",
    "youtu.be",
    "tiktok.com",
    "facebook.com",
    "fb.com",
    "instagram.com",
    "threads.net",
    "reddit.com",
    "x.com",
    "twitter.com",
    "twitch.tv",
    "netflix.com",
    "shopee.vn",
    "lazada.vn"
)

private fun isHostAllowedForStudy(hostRaw: String?, allowedDomains: Set<String>): Boolean {
    val host = hostRaw?.trim()?.lowercase()?.removePrefix("www.") ?: return false
    if (host.isEmpty()) return false
    if (ALWAYS_BLOCKED_SOCIAL_HOSTS.any { host == it || host.endsWith(".$it") }) {
        return false
    }
    return allowedDomains.any { rawAllowed ->
        val cleanAllowed = rawAllowed.trim().lowercase().removePrefix("https://").removePrefix("http://").substringBefore("/").removePrefix("www.")
        cleanAllowed.isNotEmpty() && (
            host == cleanAllowed ||
                host.endsWith(".$cleanAllowed") ||
                // Cho phép tài nguyên tĩnh của Wikipedia / Wikimedia khi Wikipedia được bật
                (cleanAllowed.contains("wikipedia.org") && (host.endsWith("wikimedia.org") || host.endsWith("wikipedia.org"))) ||
                (cleanAllowed.contains("google.com") && host.endsWith("gstatic.com"))
            )
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun StudyBrowserScreen(
    allowedDomains: Set<String>,
    onClose: () -> Unit
) {
    val initialDomain = allowedDomains.firstOrNull() ?: "vi.wikipedia.org"
    var addressInput by remember { mutableStateOf("https://$initialDomain") }
    var blockedBanner by remember { mutableStateOf<String?>(null) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(OledBlack)
            .statusBarsPadding()
    ) {
        // Thanh điều hướng trên cùng
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(SurfaceDark)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = {
                val wv = webViewRef
                if (wv?.canGoBack() == true) wv.goBack() else onClose()
            }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Quay lại")
            }

            OutlinedTextField(
                value = addressInput,
                onValueChange = { addressInput = it },
                modifier = Modifier.weight(1f),
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium,
                placeholder = { Text("Nhập địa chỉ thuộc Whitelist học tập...") },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(
                    onGo = {
                        val normalized = if (addressInput.startsWith("http://") || addressInput.startsWith("https://")) {
                            addressInput.trim()
                        } else {
                            "https://${addressInput.trim()}"
                        }
                        val host = Uri.parse(normalized).host
                        if (isHostAllowedForStudy(host, allowedDomains)) {
                            blockedBanner = null
                            webViewRef?.loadUrl(normalized)
                        } else {
                            blockedBanner = "Đã chặn \"$host\" — chỉ cho phép các trang trong Whitelist Học tập."
                        }
                    }
                )
            )

            IconButton(onClick = { webViewRef?.reload() }) {
                Icon(Icons.Default.Refresh, contentDescription = "Tải lại")
            }

            IconButton(onClick = onClose) {
                Icon(Icons.Default.Close, contentDescription = "Đóng trình duyệt")
            }
        }

        // Hàng phím tắt chọn nhanh tên miền được phép
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(SurfaceDark)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            allowedDomains.forEach { domain ->
                FilterChip(
                    selected = addressInput.contains(domain, ignoreCase = true),
                    onClick = {
                        val target = "https://${domain.removePrefix("https://").removePrefix("http://")}"
                        addressInput = target
                        blockedBanner = null
                        webViewRef?.loadUrl(target)
                    },
                    label = { Text(domain, style = MaterialTheme.typography.labelMedium) }
                )
            }
        }

        blockedBanner?.let { msg ->
            Surface(
                color = AlertCrimson.copy(alpha = 0.16f),
                shape = RoundedCornerShape(0.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = msg,
                    color = AlertCrimson,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                )
            }
        }

        Box(modifier = Modifier.weight(1f)) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    WebView(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.allowFileAccess = false
                        settings.allowContentAccess = false
                        settings.setSupportMultipleWindows(false)
                        settings.mediaPlaybackRequiresUserGesture = true
                        settings.cacheMode = WebSettings.LOAD_DEFAULT

                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): Boolean {
                                val uri = request?.url ?: return true
                                val scheme = uri.scheme?.lowercase()
                                if (scheme != "https" && scheme != "http") {
                                    blockedBanner = "Đã chặn liên kết mở ứng dụng ngoài."
                                    return true
                                }
                                val allowed = isHostAllowedForStudy(uri.host, allowedDomains)
                                if (!allowed) {
                                    blockedBanner = "Đã chặn truy cập \"${uri.host}\" (ngoài danh sách học tập)."
                                    return true
                                }
                                blockedBanner = null
                                addressInput = uri.toString()
                                return false
                            }

                            override fun shouldInterceptRequest(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): WebResourceResponse? {
                                val uri = request?.url ?: return emptyBlockedResponse()
                                val scheme = uri.scheme?.lowercase()
                                if (scheme != "https" && scheme != "http") {
                                    return emptyBlockedResponse()
                                }
                                if (request.isForMainFrame && !isHostAllowedForStudy(uri.host, allowedDomains)) {
                                    return emptyBlockedResponse()
                                }
                                // Chặn nhúng iframe video giải trí/mạng xã hội ngay cả trên trang hợp lệ
                                val host = uri.host?.lowercase().orEmpty()
                                if (ALWAYS_BLOCKED_SOCIAL_HOSTS.any { host == it || host.endsWith(".$it") }) {
                                    return emptyBlockedResponse()
                                }
                                return super.shouldInterceptRequest(view, request)
                            }
                        }

                        loadUrl("https://$initialDomain")
                        webViewRef = this
                    }
                }
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(SurfaceDark)
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "FL Trình duyệt Học tập • Chỉ cho phép ${allowedDomains.size} tên miền đã duyệt",
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondary,
                modifier = Modifier.clickable { blockedBanner = null }
            )
            Spacer(modifier = Modifier.width(8.dp))
            Spacer(modifier = Modifier.height(1.dp))
        }
    }
}

private fun emptyBlockedResponse(): WebResourceResponse {
    return WebResourceResponse(
        "text/plain",
        "UTF-8",
        403,
        "Blocked by FocusLock",
        emptyMap(),
        ByteArrayInputStream("Trang web này bị khoá trong giờ học.".toByteArray())
    )
}
