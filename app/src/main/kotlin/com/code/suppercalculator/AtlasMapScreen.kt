package com.code.suppercalculator

import android.annotation.SuppressLint
import android.graphics.Color as AndroidColor
import android.os.Handler
import android.os.Looper
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import java.io.ByteArrayInputStream
import java.util.concurrent.atomic.AtomicInteger

/**
 * 江山时序 · 离线舆图页（v2.7.0 / AB 融合）。
 *
 * 「确确实实离线」由四层同时保证：
 *  1) AndroidManifest 零 uses-permission，尤其没有 android.permission.INTERNET；
 *  2) WebView 显式 setBlockNetworkLoads(true)，并关闭 content / 通用 file 访问；
 *  3) shouldInterceptRequest 只放行 file: / data: / about: / blob:，
 *     任何 http(s) 请求一律返回空响应并计数（顶部状态条实时显示）；
 *  4) assets/atlas 里的外部字体、统计、反馈、深链已在构建期剔除，
 *     地形瓦片索引也内联进 JS（运行时零 fetch），CI 门禁逐文件复检。
 *
 * 只用 Android 平台类与已声明的 Compose 依赖，不引入任何新的三方库。
 * 上游：https://github.com/DeanChensj/jiangshan-map （GPL-3.0）
 * 已剔除 CHGIS V6 / Hartwell 派生的郡州府边界（其条款禁止再分发）。
 */
private const val ATLAS_URL = "file:///android_asset/atlas/index.html"
private val LOCAL_SCHEMES = setOf("file", "data", "about", "blob")

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun AtlasMapScreen() {
    val blockedRef = remember { AtomicInteger(0) }
    var blockedCount by remember { mutableStateOf(0) }
    var pageReady by remember { mutableStateOf(false) }
    val mainHandler = remember { Handler(Looper.getMainLooper()) }

    Column(Modifier.fillMaxSize().background(PageBg)) {
        // 离线状态条：把「有没有偷偷联网」直接摆给用户看
        Row(
            Modifier.fillMaxWidth().background(CardBg).padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ScienceText("● 离线舆图", color = Brand, fontSize = 13.sp)
            Spacer(Modifier.width(10.dp))
            ScienceText(
                if (pageReady) "零网络权限 · 已拦截外部请求 $blockedCount 次"
                else "正在加载本地舆图资源…",
                color = InkSoft, fontSize = 11.sp
            )
        }

        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                WebView(ctx).apply {
                    setBackgroundColor(AndroidColor.WHITE)
                    settings.apply {
                        javaScriptEnabled = true          // 舆图交互必需
                        domStorageEnabled = true          // 本地偏好，仅本机
                        setAllowFileAccess(true)          // 读 android_asset
                        setAllowContentAccess(false)      // 不读其他 App 的 content://
                        // 允许 file→file：上游通过 script 标签懒加载 js/snapshots/*.js，
                        // 这是本地文件之间的读取；外部 http(s) 由下面白名单挡住。
                        setAllowFileAccessFromFileURLs(true)
                        setAllowUniversalAccessFromFileURLs(false)
                        setBlockNetworkLoads(true)        // 显式禁止一切网络加载
                        cacheMode = WebSettings.LOAD_NO_CACHE
                        setGeolocationEnabled(false)
                        setSupportMultipleWindows(false)
                        javaScriptCanOpenWindowsAutomatically = false
                    }
                    webViewClient = object : WebViewClient() {
                        override fun shouldInterceptRequest(
                            view: WebView, request: WebResourceRequest
                        ): WebResourceResponse? {
                            val scheme = request.url.scheme?.lowercase() ?: ""
                            if (scheme in LOCAL_SCHEMES) return null   // 放行本地资源
                            val n = blockedRef.incrementAndGet()
                            mainHandler.post { blockedCount = n }
                            return WebResourceResponse(
                                "text/plain", "utf-8",
                                ByteArrayInputStream(ByteArray(0))
                            )
                        }

                        override fun shouldOverrideUrlLoading(
                            view: WebView, request: WebResourceRequest
                        ): Boolean {
                            val scheme = request.url.scheme?.lowercase() ?: ""
                            return scheme !in LOCAL_SCHEMES             // 外链一律不跳
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            pageReady = true
                        }
                    }
                    // 不设置 WebChromeClient / 下载监听 / JS 接口：不留任何对外通道
                    loadUrl(ATLAS_URL)
                }
            },
            update = { /* WebView 实例由 factory 持有，无需重绑 */ }
        )
    }
}
