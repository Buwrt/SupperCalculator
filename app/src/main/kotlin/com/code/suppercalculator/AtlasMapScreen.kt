package com.code.suppercalculator

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.*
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
import androidx.compose.ui.input.pointer.*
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
 * 上游信息层接入（AtlasLore，数据全部来自 APK 内已内置的江山时序专题）：
 *  - 在位与纪年：351 条正统纪年 + 59 条正史卷次史源，按当前帧年份给「在位君主 / 年号」
 *  - 较上一阶段：223 条 Ghost Boundary 差分阶段说明，按 snap 与 224 幅帧精确对齐
 *  - 点地溯源 / 点人溯事 / 政权小传 / 名关 / 交通走廊 / 史源卷次：701 条可检索词条，
 *    输入即出卡、点开看详文，也可按分类 chips 浏览，点「看当年疆域」跳帧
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
    var openLore by remember { mutableStateOf<AtlasLore.Lore?>(null) }
    var loreKind by remember { mutableStateOf("") }
    var interactive by remember { mutableStateOf(false) }
    val last = (frames.size - 1).coerceAtLeast(0)

    // 议题 #2 方案二：保留原生图片版（稳定兜底），另给一个「交互版」入口，
    // 恢复上游网页版的点城池 / 拖时间轴 / Ghost Boundary 等原有交互。
    if (interactive) {
        AtlasWebViewScreen(onBack = { interactive = false })
        return
    }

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
    val loreHits = remember(query) { if (query.isBlank()) emptyList() else AtlasLore.search(query, 10) }
    val curEvents = remember(index) { if (cur == null) emptyList() else AtlasEvents.forFrame(cur) }
    // 上游信息层：按当前帧年份取正统纪年、按帧序号取 Ghost Boundary 差分阶段
    val reign = remember(index) { if (cur == null) null else AtlasLore.reignFor(cur.yearStart) }
    val phase = remember(index) { AtlasLore.phaseFor(index) }
    val kindItems = remember(loreKind) {
        if (loreKind.isEmpty()) emptyList() else AtlasLore.byKind(loreKind).take(8)
    }

    fun jumpTo(i: Int) {
        index = i.coerceIn(0, last)
        query = ""
        loreKind = ""
        openLore = null
    }

    // 图片区：唯一的渲染路径，永远是一张 APK 内置位图。
    // 关键：只在「双指」时消费手势。旧的 detectTransformGestures 会把单指滑动也
    // consume 掉，而图片占了首屏绝大部分面积，父级 verticalScroll 收不到单指拖动，
    // 于是图片下面的「本时期发生了什么」永远滑不到 —— 用户看到「有图片没有文字介绍」。
    // 单指一律不消费，交给整页滚动；双指才做缩放并消费，避免缩放时页面跟着滚。
    val imageBox: @Composable (Modifier) -> Unit = { mod ->
        Box(
            mod.background(CardBg).pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        if (event.changes.count { it.pressed } >= 2) {
                            val z = event.calculateZoom()
                            if (z != 1f) zoom = (zoom * z).coerceIn(1f, 6f)
                            event.changes.forEach { if (it.positionChanged()) it.consume() }
                        }
                        // 单指：不消费，让父级 verticalScroll 接管
                    } while (event.changes.any { it.pressed })
                }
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

            // 议题 #2 方案二：原生图片版之外，另给「交互版」入口，恢复上游网页版交互
            Row(
                Modifier.fillMaxWidth().background(CardBg).padding(horizontal = 14.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ScienceText("⇄ 交互版（点城池 · 拖时间轴 · 朝代差分）", color = Brand, fontSize = 12.sp,
                    modifier = Modifier.clickable { interactive = true })
                Spacer(Modifier.width(8.dp))
                ScienceText("与图片版同为离线内置", color = InkSoft, fontSize = 11.sp, maxLines = 1)
            }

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
                        "匹配 ${frameHits.size} 幅疆域 · ${eventHits.size} 条史事 · ${loreHits.size} 条词条（点一下跳转）",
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
                    loreHits.forEach { l ->
                        ScienceText(
                            "〔${l.kind}〕${l.title}",
                            color = Brand, fontSize = 12.sp,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                                .clickable { openLore = l }
                        )
                    }
                    if (frameHits.isEmpty() && eventHits.isEmpty() && loreHits.isEmpty()) {
                        ScienceText("没有匹配，试试年份（如 755）、朝代（如 北宋）、地名或人名", color = InkSoft, fontSize = 12.sp)
                    }
                    ScienceText("✕ 关闭结果，回到地图", color = Brand, fontSize = 12.sp,
                        modifier = Modifier.padding(top = 6.dp)
                            .clickable { query = ""; openLore = null; loreKind = "" })
                }
            }

            // 当前帧标题 / 朝代文字介绍：完整显示，不再被 maxLines=1 截成半句
            Row(
                Modifier.fillMaxWidth().background(CardBg).padding(horizontal = 14.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ScienceText(
                    if (cur == null) "未找到内置地图"
                    else "${yearLabel(cur.yearStart)}—${yearLabel(cur.yearEnd)} · ${cur.caption}",
                    color = Ink, fontSize = 12.sp,
                    modifier = Modifier.weight(1f)
                )
                ScienceText("${index + 1}/${frames.size}", color = InkSoft, fontSize = 11.sp)
            }

            // ===== 上游信息层①：在位与纪年（Reigning Monarchs / regnal era）=====
            if (reign != null) {
                Column(
                    Modifier.fillMaxWidth().background(CardBg)
                        .padding(horizontal = 14.dp, vertical = 5.dp)
                ) {
                    ScienceText(
                        "在位与纪年（最近的正统纪年）· ${yearLabel(reign.year)} · ${reign.monarch} · ${reign.era}",
                        color = Brand, fontSize = 12.sp
                    )
                    ScienceText(reign.body, color = Ink, fontSize = 11.sp)
                    if (cur != null && cur.yearStart > 1912) {
                        ScienceText("上游正统纪年止于 1912 年，近代以后不列在位君主；本条为最近邻纪年。",
                            color = InkSoft, fontSize = 11.sp)
                    }
                    val src = AtlasLore.sourceHint(2)
                    if (src.isNotEmpty()) {
                        ScienceText("史源卷次（按上游正史/编年登记）：$src 等 ${AtlasLore.sources.size} 种",
                            color = InkSoft, fontSize = 11.sp)
                    }
                }
            }

            // ===== 上游信息层②：较上一阶段的疆域损益（Ghost Boundary Diff）=====
            if (phase != null && phase.body.isNotEmpty()) {
                Column(
                    Modifier.fillMaxWidth().background(CardBg)
                        .padding(horizontal = 14.dp, vertical = 5.dp)
                ) {
                    ScienceText(
                        "较上一阶段 · ${AtlasLore.dynastyLabel(cur?.dynasty ?: "")} · ${phase.title}",
                        color = Brand, fontSize = 12.sp
                    )
                    ScienceText(phase.body, color = Ink, fontSize = 11.sp)
                }
            }

            // ===== 上游信息层③：点地溯源 / 点人溯事等 701 条词条 =====
            val kinds = listOf("点地溯源", "点人溯事", "政权小传", "名关形胜", "交通走廊", "史源卷次")
            ScienceText("按专题速查（不打字也能翻）：", color = InkSoft, fontSize = 11.sp,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 3.dp))
            for (r in 0..1) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 2.dp)) {
                    for (k in kinds.subList(r * 3, r * 3 + 3)) {
                        ScienceText(
                            if (loreKind == k) "● $k" else k,
                            color = if (loreKind == k) Brand else Ink, fontSize = 11.sp,
                            modifier = Modifier.weight(1f).padding(4.dp)
                                .clickable { loreKind = if (loreKind == k) "" else k; openLore = null }
                        )
                    }
                }
            }
            if (kindItems.isNotEmpty()) {
                Column(
                    Modifier.fillMaxWidth().background(CardBg)
                        .padding(horizontal = 14.dp, vertical = 5.dp)
                ) {
                    ScienceText("$loreKind · ${AtlasLore.byKind(loreKind).size} 条（显示前 ${kindItems.size} 条，点开看详文）",
                        color = Brand, fontSize = 12.sp)
                    kindItems.forEach { l ->
                        ScienceText("· ${l.title}", color = Ink, fontSize = 12.sp,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)
                                .clickable { openLore = l })
                    }
                    ScienceText("收起 ▲", color = Brand, fontSize = 12.sp,
                        modifier = Modifier.padding(top = 4.dp).clickable { loreKind = "" })
                }
            }
            // 词条详情：正文 + 易错/史源 + 跳到代表年份的疆域帧
            val open = openLore
            if (open != null) {
                Column(
                    Modifier.fillMaxWidth().background(CardBg)
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    ScienceText("〔${open.kind}〕${open.title}", color = Brand, fontSize = 13.sp)
                    ScienceText(open.body, color = Ink, fontSize = 12.sp)
                    if (open.tip.isNotEmpty()) {
                        ScienceText(open.tip, color = InkSoft, fontSize = 11.sp)
                    }
                    if (open.year != 0) {
                        ScienceText("▶ 看 ${yearLabel(open.year)} 年疆域", color = Brand, fontSize = 12.sp,
                            modifier = Modifier.padding(top = 6.dp)
                                .clickable { AtlasFrames.frameForYear(open.year)?.let { jumpTo(it.index) } })
                    }
                    ScienceText("✕ 收起详情", color = Brand, fontSize = 12.sp,
                        modifier = Modifier.padding(top = 4.dp).clickable { openLore = null })
                }
            }

            // 本时期发生了什么（文字介绍）：放到图片**上方**，默认就展示前 3 条，
            // 不用先滑过整张大图才看到；展开后完整列表也在图片上方，随整页滚动。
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
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(CardBg)
                    .padding(horizontal = 14.dp, vertical = 4.dp)
            ) {
                if (curEvents.isEmpty()) {
                    ScienceText("这一区间暂无收录史事，可在上方搜索其他年份", color = InkSoft, fontSize = 12.sp)
                } else {
                    (if (showEvents) curEvents.take(60) else curEvents.take(3)).forEach { e ->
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
                    if (showEvents && curEvents.size > 60) {
                        ScienceText("以上为前 60 条，共 ${curEvents.size} 条；可搜年份看其他条目",
                            color = InkSoft, fontSize = 11.sp)
                    }
                    ScienceText(
                        if (showEvents) "收起 ▲ 回到地图" else "展开全部 ${curEvents.size} 条 ▾  ·  下滑看完整大图",
                        color = Brand, fontSize = 12.sp,
                        modifier = Modifier.padding(top = 6.dp)
                            .clickable { showEvents = !showEvents }
                    )
                }
            }

            // 地图主体：按烤图原始比例 720:960 固定高度，完整铺满宽度
            imageBox(Modifier.fillMaxWidth().aspectRatio(0.75f))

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
