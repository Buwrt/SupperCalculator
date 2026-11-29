package com.code.suppercalculator

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * v2.6.6「人文」入口：历史与政治，初中 → 高中 → 大学通识。
 *
 * v2.6.6 的核心变化：默认页从「分形态浏览」改成**一个框搜全库**。
 * 池子里包含 893 条教材考点（含章节导览）+ 原有 73 条时间线 + 33 条知识点
 * + 30 道题 + 46 张概念卡 + 用户自建词条，统一按相关度排序。
 * 同义词/错字/拼音首字母/全拼、零结果相近推荐、教材目录浏览、自建词条四层兜底，
 * 目的就是「想查什么就能查找到」。
 *
 * 样式完全沿用 v2.6.4：浅灰白底 + 白卡片 + 1dp 阴影 + 青蓝主色 + 洋红强调，
 * 不引入任何新的配色或卡片规格。
 */

private val MODE_LABELS = listOf("全部检索", "时间线", "知识点速查", "题库与解析", "概念卡", "教材目录", "我的词条")
private val STAGE_LABELS = listOf("全部学段", "初中", "高中", "大学")

private const val USER_PREFS = "hum_user_items"
private const val USER_KEY = "items"
private const val USER_FIELD = "§"
private const val USER_ROW = "¶"

private fun parseUser(raw: String, subject: HumSubject): List<HumanitiesIndex.Item> {
    if (raw.isBlank()) return emptyList()
    return raw.split(USER_ROW).mapNotNull { row ->
        val c = row.split(USER_FIELD)
        if (c.size < 2 || c[0].isBlank()) null
        else HumanitiesIndex.Item(
            id = "U_" + c[0],
            title = c[0],
            meta = "我的词条 · ${subject.label}",
            body = c[1],
            detail = if (c.size > 2 && c[2].isNotBlank()) "别名：" + c[2] else "",
            subject = subject,
            stage = null,
            kind = "自建",
            aliases = if (c.size > 2) c[2].split(',').filter { it.isNotBlank() } else emptyList(),
            py = HumanitiesIndex.pinyinKey(c[0]),
            pyFull = ""
        )
    }
}

private fun buildPool(subject: HumSubject, user: List<HumanitiesIndex.Item>): List<HumanitiesIndex.Item> {
    val out = ArrayList<HumanitiesIndex.Item>(1200)
    HumanitiesCatalog.entries.forEach { e ->
        out.add(
            HumanitiesIndex.Item(
                id = e.id, title = e.name,
                meta = "${e.subject.label} · ${e.stage?.label ?: "通用"} · ${e.book} · ${e.chapter}" +
                    if (e.isGuide) " · 章节导览" else " · 考点",
                body = e.point, detail = e.extra,
                subject = e.subject, stage = e.stage,
                kind = if (e.isGuide) "导览" else "考点",
                aliases = e.aliases, py = e.pyAll, pyFull = e.pyFullAll
            )
        )
    }
    HumanitiesData.timeline.forEach { t ->
        out.add(HumanitiesIndex.Item(
            id = t.id, title = t.title,
            meta = "历史 · ${t.stage.label} · ${t.yearLabel} · ${t.era} · 时间线",
            body = t.summary, detail = "意义：${t.significance}" +
                if (t.keywords.isNotEmpty()) "\n关键词：${t.keywords.joinToString("、")}" else "",
            subject = t.subject, stage = t.stage, kind = "时间线",
            aliases = t.keywords + t.yearLabel + t.era,
            py = HumanitiesIndex.pinyinKey(t.title), pyFull = ""
        ))
    }
    HumanitiesData.knowledge.forEach { k ->
        out.add(HumanitiesIndex.Item(
            id = k.id, title = k.title,
            meta = "${k.subject.label} · ${k.stage.label} · ${k.chapter} · 知识点",
            body = k.points.joinToString("\n"), detail = if (k.trap.isNotEmpty()) "易错点：${k.trap}" else "",
            subject = k.subject, stage = k.stage, kind = "知识点",
            aliases = listOf(k.chapter), py = HumanitiesIndex.pinyinKey(k.title), pyFull = ""
        ))
    }
    HumanitiesData.quiz.forEach { q ->
        out.add(HumanitiesIndex.Item(
            id = q.id, title = q.stem,
            meta = "${q.subject.label} · ${q.stage.label} · ${q.type.label} · 题库",
            body = q.options.joinToString("\n"), detail = "答案：${q.options[q.answerIndex]}\n解析：${q.explanation}",
            subject = q.subject, stage = q.stage, kind = "题目",
            aliases = q.options, py = HumanitiesIndex.pinyinKey(q.stem), pyFull = ""
        ))
    }
    HumanitiesData.cards.forEach { c ->
        out.add(HumanitiesIndex.Item(
            id = c.id, title = c.name,
            meta = "${c.subject.label} · ${c.stage.label} · ${c.kind.label} · 概念卡",
            body = c.brief, detail = c.detail +
                if (c.tags.isNotEmpty()) "\n标签：${c.tags.joinToString("、")}" else "",
            subject = c.subject, stage = c.stage, kind = c.kind.label,
            aliases = c.aliases + c.tags, py = HumanitiesIndex.pinyinKey(c.name), pyFull = ""
        ))
    }
    out.addAll(user)
    return out
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HumanitiesSubjectScreen() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences(USER_PREFS, Context.MODE_PRIVATE) }
    var userRaw by remember { mutableStateOf(prefs.getString(USER_KEY, "") ?: "") }

    var subjectTab by remember { mutableStateOf(0) }
    var mode by remember { mutableStateOf(0) }              // 默认「全部检索」
    var stageIdx by remember { mutableStateOf(0) }
    var query by remember { mutableStateOf("") }
    var expandedId by remember { mutableStateOf<String?>(null) }
    var answers by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    var pickedBook by remember { mutableStateOf<String?>(null) }
    var pickedChapter by remember { mutableStateOf<String?>(null) }

    val subject = if (subjectTab == 0) HumSubject.HISTORY else HumSubject.POLITICS
    val stage = HumanitiesData.stages[stageIdx]
    val userItems = remember(userRaw, subject) { parseUser(userRaw, subject) }
    val pool = remember(userRaw, subject) { buildPool(subject, userItems) }

    Column(Modifier.fillMaxSize()) {
        ScrollableTabRow(
            selectedTabIndex = subjectTab,
            containerColor = CardBg, contentColor = Brand, edgePadding = 16.dp
        ) {
            listOf("历史", "政治").forEachIndexed { i, label ->
                Tab(
                    selected = subjectTab == i,
                    onClick = { subjectTab = i; expandedId = null; pickedBook = null },
                    text = {
                        Text(label, fontSize = 14.sp,
                            fontWeight = if (subjectTab == i) FontWeight.Bold else FontWeight.Normal,
                            color = if (subjectTab == i) Brand else InkSoft)
                    }
                )
            }
        }
        HorizontalDivider(color = Hairline)

        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
            ScienceText("人文 · ${subject.label}", color = Brand, fontSize = 21.sp,
                fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp, bottom = 5.dp))
            ScienceText(HumanitiesCatalog.statsLine(),
                color = InkSoft, fontSize = 12.sp, lineHeight = 18.sp,
                modifier = Modifier.padding(bottom = 12.dp))

            ChipRow(MODE_LABELS, mode) {
                mode = it; expandedId = null; pickedBook = null; pickedChapter = null
            }

            // ===== 全库检索：一个框，跨学段跨学科 =====
            if (mode == 0) {
                Spacer(Modifier.height(12.dp))
                ScienceText("一个框搜全库：考点、时间线、题目、概念卡、自建词条都在里面。" +
                    "支持简称、常见错字、拼音首字母（如 xhg / xinhai）与全拼。",
                    color = InkSoft, fontSize = 12.sp, lineHeight = 18.sp)
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it; expandedId = null },
                    label = { ScienceText("搜知识点、人物、事件、年份、制度、概念…", fontSize = 12.sp) },
                    singleLine = true,
                    textStyle = LocalTextStyle.current.copy(fontSize = 15.sp),
                    visualTransformation = ChemicalVisualTransformation,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Brand, unfocusedBorderColor = Hairline,
                        focusedLabelColor = Brand, unfocusedLabelColor = InkSoft),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                val hits = remember(query, userRaw, subject) {
                    if (query.isBlank()) emptyList() else HumanitiesIndex.search(pool, query)
                }
                if (query.trim().isEmpty()) {
                    EmptyHint("输入关键词开始检索；也可以切到「教材目录」按册 → 章逐节浏览。")
                } else if (hits.isEmpty()) {
                    ZeroResult(query, pool, onPick = { query = it })
                } else {
                    ScienceText("命中 ${hits.size} 条" + if (hits.size > 60) "（先列前 60 条，建议把关键词写得更具体）" else "",
                        color = InkSoft, fontSize = 11.sp,
                        modifier = Modifier.padding(start = 2.dp, bottom = 8.dp))
                    hits.take(60).forEach { h ->
                        UnifiedCard(h.item, expandedId == h.item.id) {
                            expandedId = if (expandedId == h.item.id) null else h.item.id
                        }
                    }
                }
            } else {
                // ===== 分形态模式：搜索 + 学段筛选沿用 v2.6.5 =====
                // 搜索框只给四种内容形态；学段 chips 对四种形态与教材目录都生效。
                if (mode in 1..4) {
                    Spacer(Modifier.height(12.dp))
                    val hint = when (mode) {
                        1 -> "搜事件、年份、朝代或关键词"
                        2 -> "搜考点、章节或易错点"
                        3 -> "搜题干、选项或解析"
                        else -> "搜人名、事件、制度或概念"
                    }
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it; expandedId = null },
                        label = { ScienceText(hint, fontSize = 12.sp) },
                        singleLine = true,
                        textStyle = LocalTextStyle.current.copy(fontSize = 15.sp),
                        visualTransformation = ChemicalVisualTransformation,
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Brand, unfocusedBorderColor = Hairline,
                            focusedLabelColor = Brand, unfocusedLabelColor = InkSoft),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (mode in 1..5) {
                    Spacer(Modifier.height(10.dp))
                    ChipRow(STAGE_LABELS, stageIdx) { stageIdx = it; expandedId = null }
                    Spacer(Modifier.height(10.dp))
                    if (mode in 1..4) {
                        ScienceText(HumanitiesData.stats(subject, stage), color = InkSoft, fontSize = 11.sp,
                            modifier = Modifier.padding(start = 2.dp, bottom = 8.dp))
                    }
                }

                when (mode) {
                    1 -> TimelineView(query, subject, stage, expandedId) { expandedId = it }
                    2 -> KnowledgeView(query, subject, stage, expandedId) { expandedId = it }
                    3 -> QuizView(query, subject, stage, answers,
                        onChoose = { id, i -> answers = answers + (id to i) },
                        onReset = { id -> answers = answers - id })
                    4 -> CardView(query, subject, stage, expandedId) { expandedId = it }
                    5 -> DirectoryView(subject, stage, pickedBook, pickedChapter,
                        onBook = { pickedBook = it; pickedChapter = null },
                        onChapter = { pickedChapter = it })
                    6 -> MyEntriesView(
                        userItems = userItems,
                        onAdd = { name, body, aliases ->
                            val row = listOf(name.trim(), body.trim(), aliases.trim()).joinToString(USER_FIELD)
                            userRaw = if (userRaw.isBlank()) row else userRaw + USER_ROW + row
                            prefs.edit().putString(USER_KEY, userRaw).apply()
                        },
                        onClear = {
                            userRaw = ""
                            prefs.edit().putString(USER_KEY, "").apply()
                        }
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            ScienceText(
                "说明：内容是按中学课标与高校思政通识课通行口径整理的要点级速查，" +
                    "不能替代教材与课堂；全部数据随 App 离线内置，不联网、不上传任何学习记录。" +
                    "自建词条只保存在本机，卸载 App 会一并清除。",
                color = InkSoft, fontSize = 11.sp, lineHeight = 17.sp)
            Spacer(Modifier.height(20.dp))
        }
    }
}

/** 沿用 v2.6.4 的浅色 chip 写法 */
@Composable
private fun ChipRow(labels: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        labels.forEachIndexed { i, label ->
            val on = selected == i
            Box(
                Modifier.background(if (on) Brand.copy(alpha = 0.12f) else PageBg, RoundedCornerShape(10.dp))
                    .clickable { onSelect(i) }
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                ScienceText(label, color = if (on) Brand else InkSoft, fontSize = 12.sp,
                    fontWeight = if (on) FontWeight.Bold else FontWeight.Normal)
            }
        }
    }
}

/** 统一检索结果卡：白底 + 1dp 阴影 + 16dp 圆角，展开后给要点与补充 */
@Composable
private fun UnifiedCard(item: HumanitiesIndex.Item, expanded: Boolean, onToggle: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = CardBg),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp).clickable { onToggle() }
    ) {
        Column(Modifier.padding(16.dp)) {
            ScienceText(item.meta, color = InkSoft, fontSize = 11.sp, lineHeight = 17.sp)
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
                ScienceText(item.title, color = Brand, fontSize = 15.sp,
                    fontWeight = FontWeight.Bold, lineHeight = 22.sp, modifier = Modifier.weight(1f))
                ScienceText(if (expanded) "收起 ▾" else "展开 ▸", color = InkSoft, fontSize = 11.sp)
            }
            if (expanded) {
                Spacer(Modifier.height(10.dp))
                ScienceText(item.body, color = Ink, fontSize = 12.sp, lineHeight = 19.sp)
                if (item.detail.isNotEmpty()) {
                    ScienceText(item.detail, color = InkSoft, fontSize = 12.sp, lineHeight = 19.sp,
                        modifier = Modifier.padding(top = 8.dp))
                }
                if (item.aliases.isNotEmpty()) {
                    ScienceText("可搜别名：" + item.aliases.take(8).joinToString("、"),
                        color = InkSoft, fontSize = 11.sp, lineHeight = 17.sp,
                        modifier = Modifier.padding(top = 8.dp))
                }
            }
        }
    }
}

@Composable
private fun EmptyHint(text: String) {
    Card(
        colors = CardDefaults.cardColors(containerColor = CardBg),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(16.dp)) {
            ScienceText("开始检索", color = Brand, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            ScienceText(text, color = InkSoft, fontSize = 12.sp, lineHeight = 18.sp,
                modifier = Modifier.padding(top = 6.dp))
        }
    }
}

/** 零结果：给相近推荐 + 引导按目录浏览，绝不留白 */
@Composable
private fun ZeroResult(query: String, pool: List<HumanitiesIndex.Item>, onPick: (String) -> Unit) {
    val guesses = remember(query, pool.size) { HumanitiesIndex.suggest(pool, query, 8) }
    Card(
        colors = CardDefaults.cardColors(containerColor = CardBg),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(16.dp)) {
            ScienceText("没有直接命中「$query」", color = Accent, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            ScienceText("可能是写法不同或字打错了。下面给出相近条目，点一下就替换成它的名称再搜；" +
                "也可以切到「教材目录」按册 → 章逐节翻。",
                color = InkSoft, fontSize = 12.sp, lineHeight = 18.sp,
                modifier = Modifier.padding(top = 6.dp))
            if (guesses.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                guesses.forEach { g ->
                    Box(Modifier.fillMaxWidth().padding(top = 6.dp)
                        .background(PageBg, RoundedCornerShape(10.dp))
                        .clickable { onPick(g.title) }
                        .padding(horizontal = 12.dp, vertical = 9.dp)) {
                        ScienceText("· ${g.title}　${g.meta}", color = Brand, fontSize = 12.sp,
                            lineHeight = 18.sp)
                    }
                }
            }
        }
    }
}

/** 教材目录：册 → 章 → 本章全部考点 */
@Composable
private fun DirectoryView(
    subject: HumSubject, stage: HumStage?,
    pickedBook: String?, pickedChapter: String?,
    onBook: (String?) -> Unit, onChapter: (String?) -> Unit
) {
    val books = remember(subject, stage) { HumanitiesIndex.books(subject, stage) }
    Spacer(Modifier.height(6.dp))
    ScienceText("共 ${books.size} 册教材（${stage?.label ?: "全部学段"}），按册 → 章浏览，章内条目按目录顺序排列。",
        color = InkSoft, fontSize = 12.sp, lineHeight = 18.sp,
        modifier = Modifier.padding(top = 10.dp, bottom = 8.dp))
    if (books.isEmpty()) {
        EmptyHint("该学段暂无对应册目，请切回「全部学段」。"); return
    }
    books.forEach { b ->
        val on = pickedBook == b.name
        Card(
            colors = CardDefaults.cardColors(containerColor = CardBg),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)
                .clickable { onBook(if (on) null else b.name); onChapter(null) }
        ) {
            Column(Modifier.padding(16.dp)) {
                ScienceText(b.name, color = Brand, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                ScienceText("${b.stage?.label ?: "通用"} · ${b.chapters.size} 章",
                    color = InkSoft, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
                if (on) {
                    Spacer(Modifier.height(10.dp))
                    b.chapters.forEach { ch ->
                        val con = pickedChapter == ch
                        Box(Modifier.fillMaxWidth().padding(vertical = 3.dp)
                            .background(if (con) Brand.copy(alpha = 0.10f) else PageBg,
                                RoundedCornerShape(10.dp))
                            .clickable { onChapter(if (con) null else ch) }
                            .padding(horizontal = 12.dp, vertical = 9.dp)) {
                            ScienceText(ch, color = if (con) Brand else Ink, fontSize = 12.sp,
                                fontWeight = if (con) FontWeight.Bold else FontWeight.Normal)
                        }
                        if (con) {
                            val list = remember(b.name, ch) { HumanitiesCatalog.inChapter(b.name, ch) }
                            list.forEach { e ->
                                ScienceText("· ${e.name}", color = Ink, fontSize = 12.sp,
                                    lineHeight = 18.sp,
                                    modifier = Modifier.padding(start = 10.dp, top = 4.dp))
                                ScienceText(e.point, color = InkSoft, fontSize = 11.sp,
                                    lineHeight = 17.sp,
                                    modifier = Modifier.padding(start = 20.dp, top = 2.dp, bottom = 6.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

/** 自建词条：保存在本机 SharedPreferences，参与统一检索 */
@Composable
private fun MyEntriesView(
    userItems: List<HumanitiesIndex.Item>,
    onAdd: (String, String, String) -> Unit,
    onClear: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var aliases by remember { mutableStateOf("") }
    Spacer(Modifier.height(10.dp))
    ScienceText("补上我没收录的冷门知识点；只存本机，不联网、不上传。",
        color = InkSoft, fontSize = 12.sp, lineHeight = 18.sp,
        modifier = Modifier.padding(bottom = 10.dp))
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = Brand, unfocusedBorderColor = Hairline,
        focusedLabelColor = Brand, unfocusedLabelColor = InkSoft)
    OutlinedTextField(value = name, onValueChange = { name = it },
        label = { ScienceText("词条名称", fontSize = 12.sp) }, singleLine = true,
        textStyle = LocalTextStyle.current.copy(fontSize = 15.sp),
        shape = RoundedCornerShape(12.dp), colors = fieldColors, modifier = Modifier.fillMaxWidth())
    Spacer(Modifier.height(8.dp))
    OutlinedTextField(value = body, onValueChange = { body = it },
        label = { ScienceText("要点 / 释义", fontSize = 12.sp) }, minLines = 2,
        textStyle = LocalTextStyle.current.copy(fontSize = 15.sp),
        shape = RoundedCornerShape(12.dp), colors = fieldColors, modifier = Modifier.fillMaxWidth())
    Spacer(Modifier.height(8.dp))
    OutlinedTextField(value = aliases, onValueChange = { aliases = it },
        label = { ScienceText("别名 / 简称（逗号分隔，可留空）", fontSize = 12.sp) }, singleLine = true,
        textStyle = LocalTextStyle.current.copy(fontSize = 15.sp),
        shape = RoundedCornerShape(12.dp), colors = fieldColors, modifier = Modifier.fillMaxWidth())
    Spacer(Modifier.height(10.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = {
            if (name.isNotBlank() && body.isNotBlank()) {
                onAdd(name, body, aliases); name = ""; body = ""; aliases = ""
            }
        }, colors = ButtonDefaults.buttonColors(containerColor = Brand.copy(alpha = 0.14f)),
            shape = RoundedCornerShape(10.dp), modifier = Modifier.weight(1f)) {
            ScienceText("保存词条", color = Brand, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        }
        Button(onClick = onClear, colors = ButtonDefaults.buttonColors(containerColor = PageBg),
            shape = RoundedCornerShape(10.dp), modifier = Modifier.weight(1f)) {
            ScienceText("清空我的词条", color = InkSoft, fontSize = 14.sp)
        }
    }
    Spacer(Modifier.height(12.dp))
    ScienceText("已保存 ${userItems.size} 条", color = Brand, fontSize = 13.sp,
        fontWeight = FontWeight.Bold)
    userItems.forEach { u ->
        Card(colors = CardDefaults.cardColors(containerColor = CardBg),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
            Column(Modifier.padding(14.dp)) {
                ScienceText(u.title, color = Brand, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                ScienceText(u.body, color = Ink, fontSize = 12.sp, lineHeight = 18.sp,
                    modifier = Modifier.padding(top = 6.dp))
                if (u.aliases.isNotEmpty())
                    ScienceText("别名：" + u.aliases.joinToString("、"), color = InkSoft,
                        fontSize = 11.sp, modifier = Modifier.padding(top = 6.dp))
            }
        }
    }
}

// ==================== 以下四个分形态视图沿用 v2.6.5 ====================

@Composable
private fun HumCard(meta: String, title: String, expanded: Boolean, onToggle: () -> Unit,
                    content: @Composable ColumnScope.() -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = CardBg),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp).clickable { onToggle() }) {
        Column(Modifier.padding(16.dp)) {
            if (meta.isNotEmpty()) ScienceText(meta, color = InkSoft, fontSize = 11.sp,
                modifier = Modifier.padding(bottom = 4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                ScienceText(title, color = Brand, fontSize = 15.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f))
                ScienceText(if (expanded) "收起 ▾" else "展开 ▸", color = InkSoft, fontSize = 11.sp)
            }
            if (expanded) { Spacer(Modifier.height(10.dp)); content() }
        }
    }
}

@Composable
private fun TimelineView(query: String, subject: HumSubject, stage: HumStage?,
                         expandedId: String?, onToggle: (String?) -> Unit) {
    val list = remember(query, subject, stage) { HumanitiesData.searchTimeline(query, subject, stage) }
    if (list.isEmpty()) { EmptyHint("换个关键词，或把学段切回「全部学段」再试。"); return }
    list.forEach { e ->
        HumCard("${e.yearLabel} · ${e.era} · ${e.stage.label}", e.title,
            expandedId == e.id, { onToggle(if (expandedId == e.id) null else e.id) }) {
            ScienceText("背景　${e.summary}", color = Ink, fontSize = 12.sp, lineHeight = 19.sp)
            ScienceText("意义　${e.significance}", color = Accent, fontSize = 12.sp,
                lineHeight = 19.sp, modifier = Modifier.padding(top = 8.dp))
            if (e.keywords.isNotEmpty()) ScienceText("关键词　${e.keywords.joinToString("、")}",
                color = InkSoft, fontSize = 11.sp, lineHeight = 17.sp,
                modifier = Modifier.padding(top = 8.dp))
        }
    }
}

@Composable
private fun KnowledgeView(query: String, subject: HumSubject, stage: HumStage?,
                          expandedId: String?, onToggle: (String?) -> Unit) {
    val list = remember(query, subject, stage) { HumanitiesData.searchKnowledge(query, subject, stage) }
    if (list.isEmpty()) { EmptyHint("换个关键词，或把学段切回「全部学段」再试。"); return }
    list.forEach { k ->
        HumCard("${k.stage.label} · ${k.chapter}", k.title,
            expandedId == k.id, { onToggle(if (expandedId == k.id) null else k.id) }) {
            k.points.forEachIndexed { i, p ->
                ScienceText("${i + 1}. $p", color = Ink, fontSize = 12.sp, lineHeight = 19.sp,
                    modifier = Modifier.padding(top = if (i == 0) 0.dp else 6.dp))
            }
            if (k.trap.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Box(Modifier.fillMaxWidth().background(Accent.copy(alpha = 0.07f),
                    RoundedCornerShape(10.dp)).padding(12.dp)) {
                    ScienceText("易错点　${k.trap}", color = Accent, fontSize = 12.sp, lineHeight = 19.sp)
                }
            }
        }
    }
}

@Composable
private fun QuizView(query: String, subject: HumSubject, stage: HumStage?,
                     answers: Map<String, Int>, onChoose: (String, Int) -> Unit, onReset: (String) -> Unit) {
    val list = remember(query, subject, stage) { HumanitiesData.searchQuiz(query, subject, stage) }
    if (list.isEmpty()) { EmptyHint("换个关键词，或把学段切回「全部学段」再试。"); return }
    list.forEachIndexed { idx, q ->
        val chosen = answers[q.id]
        Card(colors = CardDefaults.cardColors(containerColor = CardBg),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
            Column(Modifier.padding(16.dp)) {
                ScienceText("第 ${idx + 1} 题 · ${q.stage.label} · ${q.type.label}",
                    color = InkSoft, fontSize = 11.sp)
                ScienceText(q.stem, color = Ink, fontSize = 14.sp, lineHeight = 21.sp,
                    fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
                q.options.forEachIndexed { i, opt ->
                    val isCorrect = i == q.answerIndex
                    val isChosen = i == chosen
                    val tint = when {
                        chosen != null && isCorrect -> Brand
                        chosen != null && isChosen -> Accent
                        else -> Ink
                    }
                    val bg = when {
                        chosen != null && isCorrect -> Brand.copy(alpha = 0.08f)
                        chosen != null && isChosen -> Accent.copy(alpha = 0.07f)
                        else -> PageBg
                    }
                    Box(Modifier.fillMaxWidth().padding(top = 8.dp)
                        .background(bg, RoundedCornerShape(10.dp))
                        .clickable(enabled = chosen == null) { onChoose(q.id, i) }
                        .padding(horizontal = 12.dp, vertical = 10.dp)) {
                        ScienceText("${('A'.code + i).toChar()}. $opt", color = tint,
                            fontSize = 13.sp, lineHeight = 19.sp,
                            fontWeight = if (chosen != null && isCorrect) FontWeight.Bold else FontWeight.Normal)
                    }
                }
                if (chosen != null) {
                    val right = HumanitiesData.checkAnswer(q, chosen).first
                    Spacer(Modifier.height(12.dp))
                    Box(Modifier.fillMaxWidth().background(
                        (if (right) Brand else Accent).copy(alpha = 0.07f),
                        RoundedCornerShape(10.dp)).padding(12.dp)) {
                        Column {
                            ScienceText(if (right) "✓ 答对了" else "✗ 答错了，正确答案：${q.options[q.answerIndex]}",
                                color = if (right) Brand else Accent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            ScienceText("解析　${q.explanation}", color = Ink, fontSize = 12.sp,
                                lineHeight = 19.sp, modifier = Modifier.padding(top = 8.dp))
                            if (q.trap.isNotEmpty()) ScienceText("易错点　${q.trap}", color = InkSoft,
                                fontSize = 11.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 6.dp))
                        }
                    }
                    ScienceText("重做本题", color = Brand, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable { onReset(q.id) }.padding(top = 10.dp))
                } else {
                    ScienceText("点选项作答，提交后立即显示答案与解析", color = InkSoft,
                        fontSize = 11.sp, modifier = Modifier.padding(top = 10.dp))
                }
            }
        }
    }
}

@Composable
private fun CardView(query: String, subject: HumSubject, stage: HumStage?,
                     expandedId: String?, onToggle: (String?) -> Unit) {
    val list = remember(query, subject, stage) { HumanitiesData.searchCards(query, subject, stage) }
    if (list.isEmpty()) { EmptyHint("换个关键词，或把学段切回「全部学段」再试。"); return }
    list.forEach { c ->
        HumCard("${c.kind.label} · ${c.stage.label} · ${c.subject.label}", c.name,
            expandedId == c.id, { onToggle(if (expandedId == c.id) null else c.id) }) {
            ScienceText(c.brief, color = Ink, fontSize = 12.sp, lineHeight = 19.sp)
            ScienceText(c.detail, color = InkSoft, fontSize = 12.sp, lineHeight = 19.sp,
                modifier = Modifier.padding(top = 8.dp))
            if (c.aliases.isNotEmpty()) ScienceText("别名　${c.aliases.joinToString("、")}",
                color = InkSoft, fontSize = 11.sp, lineHeight = 17.sp,
                modifier = Modifier.padding(top = 8.dp))
            if (c.tags.isNotEmpty()) ScienceText("标签　${c.tags.joinToString("、")}",
                color = Brand, fontSize = 11.sp, lineHeight = 17.sp,
                modifier = Modifier.padding(top = 6.dp))
        }
    }
}
