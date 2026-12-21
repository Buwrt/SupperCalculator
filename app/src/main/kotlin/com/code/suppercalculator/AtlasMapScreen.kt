package com.code.suppercalculator

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
 * 江山时序 · 离线舆图页（v2.7.4）。
 *
 * v2.7.3 用「构建期烤图 + 原生 Image」根治了三次 WebView 白屏，但只剩一张图和时间轴，
 * 回答不了「这个时期发生了什么」，也搜不了时间。本版补上两层离线数据能力：
 *  - AtlasFrames：224 帧各带 caption 解析出的真实起止年份，支持按年份/朝代/事件搜图
 *  - AtlasEvents：1427 条编年大事/定点史事 + 73 条教材时间线，按年份区间列出同期史事
 *
 * 仍然零 WebView、零 JS 引擎、零 INTERNET 权限，全部数据取自 APK 内置 assets。
 * 上游：https://github.com/DeanChensj/jiangshan-map （GPL-3.0），署名见 ATTRIBUTION.md。
 */
private fun loadFiles(ctx: android.content.Context): List<String> = try {
    val txt = ctx.assets.open("atlas_img/index.json").bufferedReader().use { it.readText() }
    val arr = JSONObject(txt).getJSONArray("items")
    (0 until arr.length()).map { arr.getJSONObject(it).getString("file") }
} catch (_: Exception) {
    emptyList()
}

private fun yearLabel(y: Int): String = if (y < 0) "前 ${-y}" else "$y"

@Composable
fun AtlasMapScreen() {
    val ctx = LocalContext.current
    // 帧索引与解题器/事件库共用同一套纯 Kotlin 数据，避免两份索引对不上
    val frames = AtlasFrames.frames
    val files = remember { loadFiles(ctx) }
    var index by remember { mutableStateOf(0) }
    var zoom by remember { mutableStateOf(1f) }
    var bitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    var query by remember { mutableStateOf("") }
    var showEvents by remember { mutableStateOf(true) }
    val last = (frames.size - 1).coerceAtLeast(0)

    LaunchedEffect(index) {
        val file = files.getOrNull(index)
        zoom = 1f
        bitmap = if (file == null) null else try {
            ctx.assets.open("atlas_img/$file").use { s -> BitmapFactory.decodeStream(s)?.asImageBitmap() }
        } catch (_: Exception) {
            null
        }
    }

    val cur = frames.getOrNull(index)
    val frameHits = remember(query) { if (query.isBlank()) emptyList() else AtlasFrames.search(query, 12) }
    val eventHits = remember(query) { if (query.isBlank()) emptyList() else AtlasEvents.search(query, 12) }
    val curEvents = remember(index, showEvents) { if (cur == null) emptyList() else AtlasEvents.forFrame(cur) }

    fun jumpTo(i: Int) {
        index = i.coerceIn(0, last)
        query = ""
    }

    Column(Modifier.fillMaxSize().background(PageBg)) {
        // 状态条
        Row(
            Modifier.fillMaxWidth().background(CardBg).padding(horizontal = 14.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ScienceText("● 离线舆图", color = Brand, fontSize = 13.sp)
            Spacer(Modifier.width(10.dp))
            ScienceText(
                "内置 ${frames.size} 幅图 · ${AtlasEvents.count} 条史事 · 零网络 · 无浏览器",
                color = InkSoft, fontSize = 11.sp
            )
        }

        // 时间 / 朝代 / 事件搜索
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { ScienceText("搜时间或事件：1840 / 前221 / 安史之乱 / 唐", fontSize = 12.sp) },
            singleLine = true,
            textStyle = LocalTextStyle.current.copy(fontSize = 14.sp),
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Brand, unfocusedBorderColor = Hairline
            ),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)
        )

        if (query.isNotBlank()) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = 168.dp)
                    .padding(horizontal = 12.dp)
                    .background(CardBg, RoundedCornerShape(12.dp))
                    .verticalScroll(rememberScrollState())
                    .padding(10.dp)
            ) {
                ScienceText(
                    "匹配 ${frameHits.size} 幅疆域 · ${eventHits.size} 条史事（点一下跳转）",
                    color = Brand, fontSize = 12.sp
                )
                frameHits.forEach { f ->
                    ScienceText(
                        "〔图 ${f.index + 1}〕${yearLabel(f.yearStart)}—${yearLabel(f.yearEnd)} · ${f.caption}",
                        color = Ink, fontSize = 12.sp, maxLines = 2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .clickable { jumpTo(f.index) }
                    )
                }
                eventHits.forEach { e ->
                    ScienceText(
                        "〔${yearLabel(e.year)}〕${e.title} · ${e.site}",
                        color = InkSoft, fontSize = 12.sp, maxLines = 2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .clickable { AtlasFrames.frameForYear(e.year)?.let { jumpTo(it.index) } }
                    )
                }
                if (frameHits.isEmpty() && eventHits.isEmpty()) {
                    ScienceText("没有匹配，试试年份（如 755）、朝代（如 北宋）或事件名", color = InkSoft, fontSize = 12.sp)
                }
            }
        }

        // 当前帧标题
        Row(
            Modifier.fillMaxWidth().background(CardBg).padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ScienceText(
                if (cur == null) "未找到内置地图"
                else "${yearLabel(cur.yearStart)}—${yearLabel(cur.yearEnd)} · ${cur.caption}",
                color = Ink, fontSize = 12.sp, maxLines = 2,
                modifier = Modifier.weight(1f)
            )
            ScienceText("${index + 1}/${frames.size}", color = InkSoft, fontSize = 11.sp)
        }

        // 图片区：始终是一张本地位图
        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(CardBg)
                .pointerInput(Unit) {
                    detectTransformGestures { _, _, z, _ -> zoom = (zoom * z).coerceIn(1f, 6f) }
                },
            contentAlignment = Alignment.Center
        ) {
            val bmp = bitmap
            if (bmp != null) {
                Image(
                    bitmap = bmp,
                    contentDescription = cur?.caption ?: "历史疆域图",
                    modifier = Modifier.fillMaxSize().graphicsLayer(scaleX = zoom, scaleY = zoom),
                    contentScale = ContentScale.Fit
                )
            } else {
                ScienceText("正在读取本地地图…", color = InkSoft, fontSize = 12.sp)
            }
        }

        // 本时期发生了什么
        Row(
            Modifier.fillMaxWidth().background(CardBg).padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ScienceText(
                "本时期发生了什么（${curEvents.size} 条）${if (showEvents) " ▾" else " ▸"}",
                color = Brand, fontSize = 12.sp,
                modifier = Modifier.clickable { showEvents = !showEvents }
            )
            Spacer(Modifier.width(8.dp))
            ScienceText(
                "同期编年 / 定点史事 / 教材时间线", color = InkSoft, fontSize = 11.sp
            )
        }
        if (showEvents) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = 168.dp)
                    .background(CardBg)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 4.dp)
            ) {
                if (curEvents.isEmpty()) {
                    ScienceText("这一区间暂无收录史事，可在上方搜索其他年份", color = InkSoft, fontSize = 12.sp)
                } else {
                    curEvents.take(60).forEach { e ->
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clickable { AtlasFrames.frameForYear(e.year)?.let { jumpTo(it.index) } }
                        ) {
                            ScienceText(
                                "${yearLabel(e.year)} · ${e.title}",
                                color = Ink, fontSize = 12.sp, maxLines = 2
                            )
                            ScienceText(
                                "${e.kind}${if (e.site.isEmpty()) "" else " · ${e.site}"} · ${e.detail.take(70)}",
                                color = InkSoft, fontSize = 11.sp, maxLines = 2
                            )
                        }
                    }
                }
            }
        }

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
