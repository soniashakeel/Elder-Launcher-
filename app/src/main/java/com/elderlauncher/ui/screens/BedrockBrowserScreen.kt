package com.elderlauncher.ui.screens

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.elderlauncher.data.storage.BedrockStorageManager
import com.elderlauncher.data.model.BedrockBrowserCategory
import com.elderlauncher.ui.components.GoldBlockTitle
import com.elderlauncher.ui.components.StatusPill
import com.elderlauncher.ui.components.StoneBorderStrip
import com.elderlauncher.ui.components.StoneEmeraldPanel
import com.elderlauncher.ui.theme.AmberGold
import com.elderlauncher.ui.theme.ForestBgDeep
import com.elderlauncher.ui.theme.ForestSurface
import com.elderlauncher.ui.theme.NeonEmerald
import com.elderlauncher.ui.theme.OnEmerald
import com.elderlauncher.ui.theme.StoneLight

/**
 * In-app CurseForge Bedrock browser with category tabs (Add-ons, Mods/Scripts, Shaders/Packs,
 * Worlds), safe HTTPS navigation guard, external browser fallback, and automatic download
 * interception routing `.mcpack`, `.mcaddon`, `.mcworld`, `.mctemplate`, and `.zip` files
 * directly into Elder Launcher's Storage -> Mods manager.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun BedrockBrowserScreen(
    downloadedCount: Int,
    activeDownloadLabel: String?,
    activeDownloadFraction: Float?,
    onBack: () -> Unit,
    onOpenStorageMods: () -> Unit,
    onInterceptDownload: (url: String, contentDisposition: String?, cookie: String?, userAgent: String?) -> Unit,
    onBrowserNotice: (String) -> Unit
) {
    val context = LocalContext.current
    var selectedCategory by remember { mutableStateOf(BedrockBrowserCategory.ADDONS) }
    var currentUrl by remember { mutableStateOf(BedrockBrowserCategory.ADDONS.url) }
    var loadProgress by remember { mutableIntStateOf(0) }
    var isLoading by remember { mutableStateOf(true) }
    var canGoBack by remember { mutableStateOf(false) }
    var canGoForward by remember { mutableStateOf(false) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    fun openExternally(url: String) {
        val safeUrl = if (url.startsWith("https://", ignoreCase = true) || url.startsWith("http://", ignoreCase = true)) {
            url
        } else {
            selectedCategory.url
        }
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            onBrowserNotice("No external browser app found on this device.")
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching {
                webViewRef?.stopLoading()
                webViewRef?.destroy()
            }
            webViewRef = null
        }
    }

    StoneEmeraldPanel(
        modifier = Modifier
            .fillMaxSize()
            .testTag("bedrock_browser_screen"),
        showCornerGems = true,
        showVineAccents = true,
        useWaterfallBackground = true,
        backdropScrimAlpha = 0.80f,
        contentPadding = 0.dp
    ) {
        // Header bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(ForestSurface.copy(alpha = 0.94f))
                .padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("br_browser_back_button")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = StoneLight)
            }
            Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                GoldBlockTitle(text = "CURSEFORGE", fontSize = 17.sp)
                Text(
                    text = currentUrl.removePrefix("https://").removePrefix("www.").take(36),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Surface(
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onOpenStorageMods)
                    .testTag("br_browser_open_storage_button"),
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, NeonEmerald.copy(alpha = 0.7f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Filled.FolderOpen, contentDescription = "Open Storage", tint = NeonEmerald, modifier = Modifier.size(18.dp))
                    Text(
                        text = "$downloadedCount",
                        style = MaterialTheme.typography.labelLarge,
                        color = NeonEmerald,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            IconButton(
                onClick = { openExternally(currentUrl) },
                modifier = Modifier.testTag("br_browser_external_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = "Open in external browser", tint = AmberGold)
            }
        }
        StoneBorderStrip()

        // Category pills
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(ForestBgDeep.copy(alpha = 0.94f))
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            BedrockBrowserCategory.entries.forEach { cat ->
                val selected = selectedCategory == cat
                Surface(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            selectedCategory = cat
                            currentUrl = cat.url
                            webViewRef?.loadUrl(cat.url)
                        }
                        .testTag("br_browser_cat_${cat.name.lowercase()}"),
                    color = if (selected) NeonEmerald else ForestSurface,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, if (selected) Color(0xFF9EFFC9) else MaterialTheme.colorScheme.outline)
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = cat.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) OnEmerald else StoneLight,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // Active download interception banner
        AnimatedVisibility(visible = activeDownloadLabel != null) {
            Surface(
                color = Color(0xE80A2D1E),
                border = BorderStroke(1.dp, NeonEmerald),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp)
                    .testTag("br_browser_download_banner"),
                shape = RoundedCornerShape(8.dp)
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.CloudDownload, contentDescription = null, tint = NeonEmerald, modifier = Modifier.size(18.dp))
                        Text(
                            text = activeDownloadLabel.orEmpty(),
                            style = MaterialTheme.typography.labelMedium,
                            color = NeonEmerald,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        StatusPill(text = "TO STORAGE", containerColor = NeonEmerald, contentColor = OnEmerald)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    if (activeDownloadFraction != null && activeDownloadFraction >= 0f) {
                        LinearProgressIndicator(
                            progress = { activeDownloadFraction.coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)),
                            color = NeonEmerald,
                            trackColor = ForestBgDeep
                        )
                    } else {
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)),
                            color = NeonEmerald,
                            trackColor = ForestBgDeep
                        )
                    }
                }
            }
        }

        if (isLoading && loadProgress in 1..99) {
            LinearProgressIndicator(
                progress = { loadProgress / 100f },
                modifier = Modifier.fillMaxWidth().height(3.dp),
                color = AmberGold,
                trackColor = ForestBgDeep
            )
        }

        // Embedded WebView with safe HTTPS navigation + Bedrock download interceptor
        AndroidView(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            factory = { ctx ->
                WebView(ctx).apply {
                    settings.apply {
                        javaScriptEnabled = true
                        domStorageEnabled = true
                        loadsImagesAutomatically = true
                        mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                        allowFileAccess = false
                        allowContentAccess = false
                        setSupportMultipleWindows(false)
                        userAgentString = "$userAgentString ElderLauncher/1.0"
                    }
                    webChromeClient = object : WebChromeClient() {
                        override fun onProgressChanged(view: WebView?, newProgress: Int) {
                            loadProgress = newProgress
                            isLoading = newProgress < 100
                        }
                    }
                    webViewClient = object : WebViewClient() {
                        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                            url?.let { currentUrl = it }
                            isLoading = true
                            canGoBack = view?.canGoBack() == true
                            canGoForward = view?.canGoForward() == true
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            url?.let { currentUrl = it }
                            isLoading = false
                            canGoBack = view?.canGoBack() == true
                            canGoForward = view?.canGoForward() == true
                        }

                        override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                            val uri = request?.url ?: return false
                            val scheme = uri.scheme?.lowercase().orEmpty()
                            val urlStr = uri.toString()
                            if (scheme != "https" && scheme != "http") {
                                onBrowserNotice("Blocked unsupported link scheme: $scheme")
                                return true
                            }
                            val pathExt = uri.lastPathSegment?.substringAfterLast('.', "")?.lowercase().orEmpty()
                            if (pathExt in BedrockStorageManager.SUPPORTED_EXTENSIONS) {
                                val cookie = runCatching { CookieManager.getInstance().getCookie(urlStr) }.getOrNull()
                                onInterceptDownload(urlStr, null, cookie, view?.settings?.userAgentString)
                                return true
                            }
                            return false
                        }
                    }
                    setDownloadListener { url, userAgent, contentDisposition, mimeType, _ ->
                        val cookie = runCatching { CookieManager.getInstance().getCookie(url) }.getOrNull()
                        if (BedrockStorageManager.isSupportedBedrockDownload(url, contentDisposition, mimeType)) {
                            onInterceptDownload(url, contentDisposition, cookie, userAgent)
                        } else {
                            val name = BedrockStorageManager.resolveDownloadFileName(url, contentDisposition)
                            onBrowserNotice("Unsupported file ($name). Elder Launcher routes .mcpack, .mcaddon, .mcworld, .mctemplate, and .zip.")
                        }
                    }
                    webViewRef = this
                    loadUrl(selectedCategory.url)
                }
            }
        )

        // Compact Web navigation footer
        StoneBorderStrip()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(ForestSurface.copy(alpha = 0.94f))
                .padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = { webViewRef?.goBack() },
                    enabled = canGoBack,
                    modifier = Modifier.testTag("br_browser_nav_back")
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Page back",
                        tint = if (canGoBack) StoneLight else StoneLight.copy(alpha = 0.35f)
                    )
                }
                IconButton(
                    onClick = { webViewRef?.goForward() },
                    enabled = canGoForward,
                    modifier = Modifier.testTag("br_browser_nav_forward")
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = "Page forward",
                        tint = if (canGoForward) StoneLight else StoneLight.copy(alpha = 0.35f)
                    )
                }
                IconButton(
                    onClick = { webViewRef?.reload() },
                    modifier = Modifier.testTag("br_browser_reload")
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Reload page", tint = NeonEmerald)
                }
            }
            Text(
                text = "Downloads auto-route to Storage → Mods",
                style = MaterialTheme.typography.labelSmall,
                color = NeonEmerald,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(end = 8.dp)
            )
        }
    }
}
