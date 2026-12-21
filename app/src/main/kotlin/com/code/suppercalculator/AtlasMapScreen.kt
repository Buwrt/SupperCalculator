package com.code.suppercalculator

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Slider
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONObject
import kotlin.math.roundToInt

/**
 * 江山时序 · 离线舆图页（v2.7.3）。
 *
 * 【为什么彻底删掉 WebView】
 * v2.7.0 / 2.7.1 / 2.7.2 三次白屏，容器从 file:// 换到 WebViewAssetLoader 标准 https 虚拟源，
 * 日志仍显示 pageReady=true、jsError=无、已渲染 225 幅快照 · 政权形状 35 · 拦截 0 次 ——
 * 数据、脚本、DOM 全都对，就是屏幕上看不见。问题出在 WebView 的布局/尺寸/可视性层，
 * 继续调容器只会再赌一次。
 *
 * v2.7.3 改为「构建期烤图 + 原生 Image」：Chromium 在电脑上把 224 幅疆域逐朝画成 WebP，
 * 随 APK 放进 assets/atlas_img/，手机端用 Compose Image 直接显示本地位图。
 * 显示一张本地图片和显示 App 图标走同一条代码路径 —— 零 WebView、零 JS 引擎、
 * 零 origin 概念、零 INTERNET 权限，系统层面不再有白屏的可能。
 *
 * 交互保留：时间轴拖动切朝、上一幅/下一幅、双指缩放、每幅朝代与说明文字。
 * 上游：https://github.com/DeanChensj/jiangshan-map （GPL-3.0），署名见 ATTRIBUTION.md。
 * CHGIS V6 / Hartwell 派生的郡州府边界按其条款未收录。
 */
private data class AtlasFrame(
    val year: Int,
    val dynasty: String,
    val caption: String,
    val file: String
)

private fun loadFrames(ctx: android.content.Context): List<AtlasFrame> = try {
    val txt = ctx.assets.open("atlas_img/index.json").bufferedReader().use { it.readText() }
    val arr = JSONObject(txt).getJSONArray("items")
    (0 until arr.length()).map { i ->
        val o = arr.getJSONObject(i)
        AtlasFrame(
            year = o.optInt("year"),
            dynasty = o.optString("dynasty"),
            caption = o.optString("caption"),
            file = o.getString("file")
        )
    }
} catch (_: Exception) {
    emptyList()
}

private fun yearLabel(y: Int): String = if (y < 0) "前 ${-y} 年" else "$y 年"

@Composable
fun AtlasMapScreen() {
    val ctx = LocalContext.current
    val frames = remember { loadFrames(ctx) }
    var index by remember { mutableStateOf(0) }
    var zoom by remember { mutableStateOf(1f) }
    var bitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    val last = (frames.size - 1).coerceAtLeast(0)

    // 只从 APK 内置 assets 解码，无任何 IO 之外的依赖
    LaunchedEffect(index, frames) {
        val f = frames.getOrNull(index)
        zoom = 1f
        bitmap = if (f == null) null else try {
            ctx.assets.open("atlas_img/${f.file}").use { s ->
                BitmapFactory.decodeStream(s)?.asImageBitmap()
            }
        } catch (_: Exception) {
            null
        }
    }

    Column(Modifier.fillMaxSize().background(PageBg)) {
        // 状态条：把「离线 + 图片化」直接摆给用户看
        Row(
            Modifier.fillMaxWidth().background(CardBg).padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ScienceText("● 离线舆图", color = Brand, fontSize = 13.sp)
            Spacer(Modifier.width(10.dp))
            ScienceText(
                "内置图片 ${frames.size} 幅 · 零网络权限 · 无浏览器",
                color = InkSoft, fontSize = 11.sp
            )
        }

        val cur = frames.getOrNull(index)
        Row(
            Modifier.fillMaxWidth().background(CardBg).padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ScienceText(
                if (cur == null) "未找到内置地图" else "${yearLabel(cur.year)} · ${cur.caption}",
                color = Ink, fontSize = 12.sp,
                modifier = Modifier.weight(1f)
            )
            ScienceText("${index + 1}/${frames.size}", color = InkSoft, fontSize = 11.sp)
        }

        // 图片区：双指缩放，单击不变；内容始终是本地位图
        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(CardBg)
                .pointerInput(Unit) {
                    detectTransformGestures { _, _, z, _ ->
                        zoom = (zoom * z).coerceIn(1f, 6f)
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            val bmp = bitmap
            if (bmp != null) {
                Image(
                    bitmap = bmp,
                    contentDescription = cur?.caption ?: "历史疆域图",
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer(scaleX = zoom, scaleY = zoom),
                    contentScale = ContentScale.Fit
                )
            } else {
                ScienceText("正在读取本地地图…", color = InkSoft, fontSize = 12.sp)
            }
        }

        // 时间轴：拖动切朝
        if (last > 0) {
            Slider(
                value = index.toFloat(),
                onValueChange = { index = it.roundToInt().coerceIn(0, last) },
                valueRange = 0f..last.toFloat(),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)
            )
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            ScienceText("◀ 上一幅", color = Brand, fontSize = 12.sp,
                modifier = Modifier.clickable { if (index > 0) index-- })
            ScienceText(
                if (zoom > 1.01f) "双指缩放 ${zoom}x · 点此复原" else "双指可放大",
                color = InkSoft, fontSize = 11.sp,
                modifier = Modifier.clickable { zoom = 1f }
            )
            ScienceText("下一幅 ▶", color = Brand, fontSize = 12.sp,
                modifier = Modifier.clickable { if (index < last) index++ })
        }
    }
}
