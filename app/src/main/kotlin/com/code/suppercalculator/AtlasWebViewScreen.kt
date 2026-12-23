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
import androidx.compose.foundation.clickable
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
 * 江山时序 · 交互舆图（恢复上游网页版的点城池 / 拖时间轴 / Ghost Boundary 等交互）。
 *
 * 依据仓库议题 #1（DOM 已建好却看不见）与 #2（根因是动态视口单位被旧内核算成 0px，
 * 令 #atlas-shell 与 <svg> 高度塌陷）：
 *  - css/style.css 固定 100vh，新增 --atlas-vh 由 js/atlas_layout_fix.js 写成真实像素值
 *  - 补丁脚本在 DOMContentLoaded / load / resize / 4 秒内多次自愈，并解除 is-awaiting-snapshot
 *  - 容器沿用 v2.7.2 的 WebViewAssetLoader 标准虚拟源，避免 file:// opaque origin 怪癖
 *
 * 「确确实实离线」三层不变：
 *  1) 系统层：Manifest 零 uses-permission（无 INTERNET），App 无法建立网络套接字
 *  2) 应用层：shouldInterceptRequest 严格白名单，只有 appassets 虚拟域名交给 AssetLoader，
 *     其余一律替换为空响应并计数（页顶实时显示）
 *  3) 资源层：白名单请求全部映射 APK 内置 assets/atlas，外部字体/统计/反馈/深链已剔除，
 *     地形索引内联进 JS（运行时零 fetch），CI 门禁逐文件复检
 *
 * 上游：https://github.com/DeanChensj/jiangshan-map （GPL-3.0）
 * 已剔除 CHGIS V6 / Hartwell 派生的郡州府边界（其条款禁止再分发）。
 */
private const val ATLAS_HOST = "appassets.androidplatform.net"
private const val ATLAS_URL = "https://appassets.androidplatform.net/assets/atlas/index.html"
private val NO_HOST_SCHEMES = setOf("data", "blob", "about")

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun AtlasWebViewScreen(onBack: () -> Unit) {
    val blockedRef = remember { AtomicInteger(0) }
    var blockedCount by remember { mutableStateOf(0) }
    var pageReady by remember { mutableStateOf(false) }
    var jsError by remember { mutableStateOf<String?>(null) }
    var renderInfo by remember { mutableStateOf<String?>(null) }
    val mainHandler = remember { Handler(Looper.getMainLooper()) }

    Column(Modifier.fillMaxSize().background(PageBg)) {
        // 状态条：离线、拦截次数、布局补丁自检、脚本异常，全部直接摆给用户看
        Row(
            Modifier.fillMaxWidth().background(CardBg).padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ScienceText("● 交互舆图", color = Brand, fontSize = 13.sp)
            Spacer(Modifier.width(8.dp))
            ScienceText(
                when {
                    jsError != null -> "脚本异常：$jsError"
                    renderInfo != null -> renderInfo!!
                    pageReady -> "本地资源 · 已拦截外部请求 $blockedCount 次 · 正在渲染…"
                    else -> "正在加载本地舆图资源…"
                },
                color = InkSoft, fontSize = 11.sp, maxLines = 1,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            ScienceText("✕ 图片版", color = Brand, fontSize = 12.sp,
                modifier = Modifier.clickable { onBack() })
        }

        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                val assetLoader = WebViewAssetLoader.Builder()
                    .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(ctx))
                    .build()

                WebView(ctx).apply {
                    setBackgroundColor(AndroidColor.WHITE)
                    settings.apply {
                        javaScriptEnabled = true          // 交互必需
                        domStorageEnabled = true          // 标准源下 localStorage 可用
                        setAllowFileAccess(false)
                        setAllowContentAccess(false)
                        setAllowFileAccessFromFileURLs(false)
                        setAllowUniversalAccessFromFileURLs(false)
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
                            if (scheme in NO_HOST_SCHEMES) return null
                            if (scheme == "https" && uri.host == ATLAS_HOST) {
                                val local = assetLoader.shouldInterceptRequest(uri)
                                if (local != null) return local
                                // 映射未命中也不放它去网络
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
                            return !(scheme == "https" && uri.host == ATLAS_HOST)
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            pageReady = true
                            val wv = view ?: return
                            // 议题 #2 自检：不仅看快照/形状，还要看 #atlas-shell 与 <svg>
                            // 的真实像素高度，确认布局补丁确实生效（不再白屏）。
                            wv.postDelayed({
                                wv.evaluateJavascript(
                                    "(function(){" +
                                        "var s=window.ATLAS_SNAPSHOTS||{};" +
                                        "var g=document.getElementById('grp-polities');" +
                                        "var n=g?g.querySelectorAll('path,polygon').length:0;" +
                                        "var sh=document.getElementById('atlas-shell');" +
                                        "var sv=document.getElementById('atlas-svg');" +
                                        "var rh=sh?Math.round(sh.getBoundingClientRect().height):0;" +
                                        "var vh=sv?Math.round(sv.getBoundingClientRect().height):0;" +
                                        "return 'app='+(window.atlasApp?1:0)+'|snap='+" +
                                        "Object.keys(s).length+'|shape='+n+'|shell='+rh+" +
                                        "'|svg='+vh+'|fix='+(window.__ATLAS_LAYOUT_FIX__||0);" +
                                        "})()",
                                    ValueCallback<String> { raw ->
                                        val txt = raw.orEmpty().trim().trim('"')
                                        val parts = txt.split('|').associate {
                                            val kv = it.split('=', limit = 2)
                                            kv[0] to kv.getOrElse(1) { "" }
                                        }
                                        val shape = parts["shape"]?.toIntOrNull() ?: 0
                                        val shell = parts["shell"]?.toIntOrNull() ?: 0
                                        val svg = parts["svg"]?.toIntOrNull() ?: 0
                                        val fix = parts["fix"] ?: "0"
                                        val info = if (shape > 0 && shell > 100 && svg > 100) {
                                            "已渲染 ${parts["snap"]} 幅快照 · 政权 $shape · " +
                                                "容器 ${shell}px · 补丁 $fix · 拦截 $blockedCount 次"
                                        } else {
                                            "⚠ 布局异常（形状=$shape 容器=${shell}px svg=${svg}px 补丁=$fix）"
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
