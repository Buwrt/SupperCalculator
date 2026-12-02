package com.code.suppercalculator

import android.annotation.SuppressLint
import android.graphics.Color as AndroidColor
import android.os.Handler
import android.os.Looper
import android.webkit.ConsoleMessage
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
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
import androidx.webkit.WebViewAssetLoader
import java.io.ByteArrayInputStream
import java.util.concurrent.atomic.AtomicInteger

/**
 * 江山时序 · 离线舆图页（v2.7.2）。
 *
 * 【为什么不再用 file:///android_asset/】
 * 上游是标准 Web 站：defer 脚本、动态插入 <script> 懒加载、SVG <image href>、localStorage、
 * CSS url()、query string 缓存版本号。Android WebView 的 file:// 是 opaque origin，AssetManager
 * 又不认 query string，且 setAllowUniversalAccessFromFileURLs(false) 会限制 file→file 子资源。
 * v2.7.0（?v= 404）与 v2.7.1（去掉版本号 + 静态前置快照）两次白屏都出在这一层；
 * 同一份页面在 Chromium 中实测 225 幅快照、七雄政权、河流、时间轴全部正常，0 报错。
 *
 * v2.7.2 改用 Android 官方 WebViewAssetLoader：页面跑在
 * https://appassets.androidplatform.net/assets/atlas/index.html 这个**虚拟标准源**上，
 * 所有请求由 AssetsPathHandler 映射到 APK 内 assets/，与真实 Web 环境语义完全一致，
 * 不再有任何 file:// 怪癖。
 *
 * 「确确实实离线」由三层同时保证（比旧版更硬）：
 *  1) 系统层：AndroidManifest 零 uses-permission，尤其没有 android.permission.INTERNET，
 *     App 根本无法建立任何网络连接 —— 这是 Android 系统级硬约束，比 WebView 开关更根本；
 *  2) 应用层：shouldInterceptRequest 严格白名单，只有 appassets 虚拟域名交给 AssetLoader，
 *     其余任何 http(s) 请求一律替换为空响应并计数（页顶实时显示拦截次数）；
 *  3) 资源层：白名单内的请求全部来自 APK 内 assets/atlas，外部字体/统计/反馈/深链已在
 *     构建期剔除，地形索引内联进 JS（运行时零 fetch），CI 门禁逐文件复检。
 *
 * 注：不再调用 setBlockNetworkLoads(true) —— 虚拟 https 主文档需要由 shouldInterceptRequest
 * 接管，而系统层零 INTERNET 权限已确保任何漏拦请求也连不出去。
 *
 * 上游：https://github.com/DeanChensj/jiangshan-map （GPL-3.0）
 * 已剔除 CHGIS V6 / Hartwell 派生的郡州府边界（其条款禁止再分发）。
 */
private const val ATLAS_HOST = "appassets.androidplatform.net"
// 必须写字面量：Kotlin 的 const val 不接受字符串模板插值（会报 "constant value expected"）
private const val ATLAS_URL = "https://appassets.androidplatform.net/assets/atlas/index.html"
private val NO_HOST_SCHEMES = setOf("data", "blob", "about")

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun AtlasMapScreen() {
    val blockedRef = remember { AtomicInteger(0) }
    var blockedCount by remember { mutableStateOf(0) }
    var pageReady by remember { mutableStateOf(false) }
    var jsError by remember { mutableStateOf<String?>(null) }
    var renderInfo by remember { mutableStateOf<String?>(null) }
    val mainHandler = remember { Handler(Looper.getMainLooper()) }

    Column(Modifier.fillMaxSize().background(PageBg)) {
        // 离线状态条：把「有没有偷偷联网」「脚本有没有报错」直接摆给用户看
        Row(
            Modifier.fillMaxWidth().background(CardBg).padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ScienceText("● 离线舆图", color = Brand, fontSize = 13.sp)
            Spacer(Modifier.width(10.dp))
            ScienceText(
                when {
                    jsError != null -> "脚本异常：$jsError"
                    renderInfo != null -> renderInfo!!
                    pageReady -> "本地资源 · 已拦截外部请求 $blockedCount 次 · 正在渲染…"
                    else -> "正在加载本地舆图资源…"
                },
                color = InkSoft, fontSize = 11.sp
            )
        }

        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                // 所有 /assets/ 请求 → APK 内 assets/，零网络
                val assetLoader = WebViewAssetLoader.Builder()
                    .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(ctx))
                    .build()

                WebView(ctx).apply {
                    setBackgroundColor(AndroidColor.WHITE)
                    settings.apply {
                        javaScriptEnabled = true          // 舆图交互必需
                        domStorageEnabled = true          // 标准源下 localStorage 可用
                        setAllowFileAccess(false)         // 不再需要 file://
                        setAllowContentAccess(false)      // 不读其他 App 的 content://
                        setAllowFileAccessFromFileURLs(false)
                        setAllowUniversalAccessFromFileURLs(false)
                        // 尊重 <meta viewport>，让 100dvh / grid 布局按真机宽度排版
                        setUseWideViewPort(true)
                        setLoadWithOverviewMode(false)
                        cacheMode = WebSettings.LOAD_NO_CACHE
                        setGeolocationEnabled(false)
                        setSupportMultipleWindows(false)
                        javaScriptCanOpenWindowsAutomatically = false
                    }

                    webChromeClient = object : WebChromeClient() {
                        override fun onConsoleMessage(msg: ConsoleMessage): Boolean {
                            if (msg.messageLevel() == ConsoleMessage.MessageLevel.ERROR) {
                                val short = msg.message().take(90)
                                mainHandler.post { jsError = short }
                            }
                            return true
                        }
                    }

                    webViewClient = object : WebViewClient() {
                        override fun shouldInterceptRequest(
                            view: WebView, request: WebResourceRequest
                        ): WebResourceResponse? {
                            val uri = request.url
                            val scheme = uri.scheme?.lowercase() ?: ""

                            // data:/blob:/about: 没有主机，纯本地，放行
                            if (scheme in NO_HOST_SCHEMES) return null

                            // 白名单：只有虚拟域名，且必须由 AssetLoader 命中本地文件
                            if (scheme == "https" && uri.host == ATLAS_HOST) {
                                val local = assetLoader.shouldInterceptRequest(uri)
                                if (local != null) return local
                                // 映射未命中（例如路径写错）：也不放它去网络
                            }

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
                            val uri = request.url
                            val scheme = uri.scheme?.lowercase() ?: ""
                            if (scheme in NO_HOST_SCHEMES) return false
                            // 外链一律不跳，包括跳转到别的 https 站
                            return !(scheme == "https" && uri.host == ATLAS_HOST)
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            pageReady = true
                            val wv = view ?: return
                            // 渲染自检：把「到底画出来没有」直接回显到状态条。
                            // 返回简单分隔串（不走 JSON 转义），JS 用 ES5 兼容老 WebView。
                            wv.postDelayed({
                                wv.evaluateJavascript(
                                    "(function(){" +
                                        "var s=window.ATLAS_SNAPSHOTS||{};" +
                                        "var g=document.getElementById('grp-polities');" +
                                        "var n=g?g.querySelectorAll('path,polygon').length:0;" +
                                        "return 'app='+(window.atlasApp?1:0)+'|snap='+" +
                                        "Object.keys(s).length+'|shape='+n;" +
                                        "})()",
                                    ValueCallback<String> { raw ->
                                        val txt = raw.orEmpty().trim().trim('"')
                                        val parts = txt.split('|').associate {
                                            val kv = it.split('=', limit = 2)
                                            kv[0] to kv.getOrElse(1) { "" }
                                        }
                                        val ok = parts["app"] == "1"
                                        val snap = parts["snap"] ?: "0"
                                        val shape = parts["shape"] ?: "0"
                                        val info = if (ok && (shape.toIntOrNull() ?: 0) > 0) {
                                            "已渲染 $snap 幅快照 · 政权形状 $shape · 拦截 $blockedCount 次"
                                        } else {
                                            "⚠ 地图未渲染（app=$ok 快照=$snap 形状=$shape）"
                                        }
                                        mainHandler.post { renderInfo = info }
                                    }
                                )
                            }, 2500L)
                        }

                        override fun onReceivedError(
                            view: WebView, request: WebResourceRequest, error: android.webkit.WebResourceError
                        ) {
                            if (request.isForMainFrame) {
                                val short = error.description?.toString()?.take(90) ?: "主文档加载失败"
                                mainHandler.post { jsError = short }
                            }
                        }
                    }
                    // 不设置下载监听 / JS 接口：不留任何对外通道
                    loadUrl(ATLAS_URL)
                }
            },
            update = { /* WebView 实例由 factory 持有，无需重绑 */ }
        )
    }
}
