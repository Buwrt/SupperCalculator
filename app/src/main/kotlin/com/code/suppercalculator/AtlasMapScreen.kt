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
 * 江山时序 · 离线舆图页（v2.7.5 界面修订，版本号不变）。
 *
 * 上一版把「本时期发生了什么」和搜索结果各自塞进 heightIn(130/140dp) + verticalScroll
 * 的小框里，用户反馈「滑动只有这一部分」：手指只能在那个小框里滚，一次只看到两三条，
 * 事件文字还被从中间截断。这版改为**整页一条滚动轴**：
 *  - 常规模式整页 verticalScroll，图片按 720:960 原始比例固定高度（fillMaxWidth + aspectRatio），
 *    不再被 weight(1f) 与面板互相挤压
 *  - 搜索结果与事件列表都不再自带滚动框，完整展开在整页里，能一路滑到底
 *  - 事件面板默认收起，展开后末尾给「收起 ▲」方便回到地图
 *  - 全屏看图模式保持独立，只留图片与极简控制条，吃满整屏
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
    var showEvents by remember { mutableStateOf(false) }
    var fullscreen by remember { mutableStateOf(false) }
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
    val curEvents = remember(index) { if (cur == null) emptyList() else AtlasEvents.forFrame(cur) }

    fun jumpTo(i: Int) {
        index = i.coerceIn(0, last)
        query = ""
    }

    // 图片区：唯一的渲染路径，永远是一张 APK 内置位图
    val imageBox: @Composable (Modifier) -> Unit = { mod ->
        Box(
            mod.background(CardBg).pointerInput(Unit) {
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
    }

    // ==================== 全屏看图 / 常规模式 ====================
    if (fullscreen) {
        Column(Modifier.fillMaxSize().background(CardBg)) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ScienceText("◀", color = Brand, fontSize = 16.sp,
                    modifier = Modifier.clickable { if (index > 0) index-- })
                Spacer(Modifier.width(16.dp))
                ScienceText(
                    if (cur == null) "离线舆图" else "${yearLabel(cur.yearStart)}—${yearLabel(cur.yearEnd)} · ${index + 1}/${frames.size}",
                    color = Ink, fontSize = 12.sp, maxLines = 1,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(10.dp))
                ScienceText("✕ 退出", color = Brand, fontSize = 12.sp,
                    modifier = Modifier.clickable { fullscreen = false; zoom = 1f })
                Spacer(Modifier.width(16.dp))
                ScienceText("▶", color = Brand, fontSize = 16.sp,
                    modifier = Modifier.clickable { if (index < last) index++ })
            }
            imageBox(Modifier.weight(1f).fillMaxWidth())
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                ScienceText(
                    if (zoom > 1.01f) "双指缩放 ${zoom}x · 点此复原" else "双指可放大看细节",
                    color = InkSoft, fontSize = 11.sp,
                    modifier = Modifier.clickable { zoom = 1f }
                )
            }
        }
    } else {
        // ==================== 常规模式：整页一条滚动轴 ====================
        Column(
            Modifier
                .fillMaxSize()
                .background(PageBg)
                .verticalScroll(rememberScrollState())
        ) {
            // 状态条：单行，不折行占高度
            Row(
                Modifier.fillMaxWidth().background(CardBg).padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ScienceText("● 离线舆图", color = Brand, fontSize = 13.sp)
                Spacer(Modifier.width(8.dp))
                ScienceText("${frames.size} 幅 · 零网络", color = InkSoft, fontSize = 11.sp, maxLines = 1,
                    modifier = Modifier.weight(1f))
                ScienceText("⛶ 全屏看图", color = Brand, fontSize = 12.sp,
                    modifier = Modifier.clickable { fullscreen = true; zoom = 1f })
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
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 3.dp)
            )

            // 搜索结果：整页内完整展开，不再自己开一个小滚动框
            if (query.isNotBlank()) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .background(CardBg, RoundedCornerShape(12.dp))
                        .padding(10.dp)
                ) {
                    ScienceText(
                        "匹配 ${frameHits.size} 幅疆域 · ${eventHits.size} 条史事（点一下跳转）",
                        color = Brand, fontSize = 12.sp
                    )
                    frameHits.forEach { f ->
                        ScienceText(
                            "〔图 ${f.index + 1}〕${yearLabel(f.yearStart)}—${yearLabel(f.yearEnd)} · ${f.caption}",
                            color = Ink, fontSize = 12.sp,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                                .clickable { jumpTo(f.index) }
                        )
                    }
                    eventHits.forEach { e ->
                        ScienceText(
                            "〔${yearLabel(e.year)}〕${e.title} · ${e.site}",
                            color = InkSoft, fontSize = 12.sp,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                                .clickable { AtlasFrames.frameForYear(e.year)?.let { jumpTo(it.index) } }
                        )
                    }
                    if (frameHits.isEmpty() && eventHits.isEmpty()) {
                        ScienceText("没有匹配，试试年份（如 755）、朝代（如 北宋）或事件名", color = InkSoft, fontSize = 12.sp)
                    }
                    ScienceText("✕ 关闭结果，回到地图", color = Brand, fontSize = 12.sp,
                        modifier = Modifier.padding(top = 6.dp).clickable { query = "" })
                }
            }

            // 当前帧标题（单行）
            Row(
                Modifier.fillMaxWidth().background(CardBg).padding(horizontal = 14.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ScienceText(
                    if (cur == null) "未找到内置地图"
                    else "${yearLabel(cur.yearStart)}—${yearLabel(cur.yearEnd)} · ${cur.caption}",
                    color = Ink, fontSize = 12.sp, maxLines = 1,
                    modifier = Modifier.weight(1f)
                )
                ScienceText("${index + 1}/${frames.size}", color = InkSoft, fontSize = 11.sp)
            }

            // 地图主体：按烤图原始比例 720:960 固定高度，完整铺满宽度
            imageBox(Modifier.fillMaxWidth().aspectRatio(0.75f))

            // 本时期发生了什么（默认收起；展开后完整列出，随整页滚动）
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
                ScienceText("同期编年 / 定点史事 / 教材时间线", color = InkSoft, fontSize = 11.sp, maxLines = 1)
            }
            if (showEvents) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .background(CardBg)
                        .padding(horizontal = 14.dp, vertical = 4.dp)
                ) {
                    if (curEvents.isEmpty()) {
                        ScienceText("这一区间暂无收录史事，可在上方搜索其他年份", color = InkSoft, fontSize = 12.sp)
                    } else {
                        curEvents.take(60).forEach { e ->
                            Column(
                                Modifier.fillMaxWidth().padding(vertical = 4.dp)
                                    .clickable { AtlasFrames.frameForYear(e.year)?.let { jumpTo(it.index) } }
                            ) {
                                ScienceText("${yearLabel(e.year)} · ${e.title}",
                                    color = Ink, fontSize = 12.sp)
                                ScienceText(
                                    "${e.kind}${if (e.site.isEmpty()) "" else " · ${e.site}"} · ${e.detail.take(70)}",
                                    color = InkSoft, fontSize = 11.sp
                                )
                            }
                        }
                        if (curEvents.size > 60) {
                            ScienceText("以上为前 60 条，共 ${curEvents.size} 条；可搜年份看其他条目",
                                color = InkSoft, fontSize = 11.sp)
                        }
                    }
                    ScienceText("收起 ▲ 回到地图", color = Brand, fontSize = 12.sp,
                        modifier = Modifier.padding(top = 8.dp).clickable { showEvents = false })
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
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                ScienceText("◀ 上一幅", color = Brand, fontSize = 12.sp,
                    modifier = Modifier.clickable { if (index > 0) index-- })
                ScienceText(
                    if (zoom > 1.01f) "双指缩放 ${zoom}x · 点此复原" else "双指可放大 · 点⛶看大图",
                    color = InkSoft, fontSize = 11.sp,
                    modifier = Modifier.clickable { zoom = 1f }
                )
                ScienceText("下一幅 ▶", color = Brand, fontSize = 12.sp,
                    modifier = Modifier.clickable { if (index < last) index++ })
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}
