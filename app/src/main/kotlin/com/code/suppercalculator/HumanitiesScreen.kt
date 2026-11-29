package com.code.suppercalculator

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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * v2.6.5「人文」入口：历史与政治，覆盖初中 → 高中 → 大学通识。
 *
 * 层级：底部第 5 个 Tab「人文」→ 两个二级页（历史 / 政治）→ 四种形态
 * （时间线 / 知识点速查 / 题库与解析 / 人物·事件·概念卡），再叠加学段筛选与搜索。
 * 样式完全沿用 v2.6.4：浅灰白底 + 白卡片 + 1dp 阴影 + 青蓝主色 + 洋红强调，
 * 不引入任何新的配色或卡片规格。
 */

private val MODE_LABELS = listOf("时间线", "知识点速查", "题库与解析", "人物·事件·概念卡")
private val STAGE_LABELS = listOf("全部学段", "初中", "高中", "大学")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HumanitiesSubjectScreen() {
    var subjectTab by remember { mutableStateOf(0) }
    var mode by remember { mutableStateOf(0) }
    var stageIdx by remember { mutableStateOf(0) }
    var query by remember { mutableStateOf("") }
    var expandedId by remember { mutableStateOf<String?>(null) }
    var answers by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }

    val subject = if (subjectTab == 0) HumSubject.HISTORY else HumSubject.POLITICS
    val stage = HumanitiesData.stages[stageIdx]

    Column(Modifier.fillMaxSize()) {
        // ===== 二级页：历史 / 政治 =====
        ScrollableTabRow(
            selectedTabIndex = subjectTab,
            containerColor = CardBg,
            contentColor = Brand,
            edgePadding = 16.dp
        ) {
            listOf("历史", "政治").forEachIndexed { i, label ->
                Tab(
                    selected = subjectTab == i,
                    onClick = { subjectTab = i; expandedId = null },
                    text = {
                        Text(
                            label,
                            fontSize = 14.sp,
                            fontWeight = if (subjectTab == i) FontWeight.Bold else FontWeight.Normal,
                            color = if (subjectTab == i) Brand else InkSoft
                        )
                    }
                )
            }
        }
        HorizontalDivider(color = Hairline)

        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
            ScienceText("人文 · ${subject.label}", color = Brand, fontSize = 21.sp,
                fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp, bottom = 5.dp))
            ScienceText("从初中到大学通识，按时间线、知识点、自测题与概念卡四种方式速查；全部离线内置。",
                color = InkSoft, fontSize = 12.sp, lineHeight = 18.sp,
                modifier = Modifier.padding(bottom = 14.dp))

            // ===== 四种形态 =====
            ChipRow(MODE_LABELS, mode) { mode = it; expandedId = null }

            Spacer(Modifier.height(12.dp))
            val searchHint = when (mode) {
                0 -> "搜事件、年份、朝代或关键词"
                1 -> "搜考点、章节或易错点"
                2 -> "搜题干、选项或解析"
                else -> "搜人名、事件、制度或概念"
            }
            OutlinedTextField(
                value = query,
                onValueChange = { query = it; expandedId = null },
                label = { ScienceText(searchHint, fontSize = 12.sp) },
                singleLine = true,
                textStyle = LocalTextStyle.current.copy(fontSize = 15.sp),
                visualTransformation = ChemicalVisualTransformation,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Brand, unfocusedBorderColor = Hairline,
                    focusedLabelColor = Brand, unfocusedLabelColor = InkSoft
                ),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(10.dp))
            // ===== 学段筛选 =====
            ChipRow(STAGE_LABELS, stageIdx) { stageIdx = it; expandedId = null }

            Spacer(Modifier.height(10.dp))
            ScienceText(HumanitiesData.stats(subject, stage), color = InkSoft, fontSize = 11.sp,
                modifier = Modifier.padding(start = 2.dp, end = 2.dp, bottom = 8.dp))

            // ===== 内容 =====
            when (mode) {
                0 -> TimelineView(query, subject, stage, expandedId) { expandedId = it }
                1 -> KnowledgeView(query, subject, stage, expandedId) { expandedId = it }
                2 -> QuizView(query, subject, stage, answers,
                    onChoose = { id, i -> answers = answers + (id to i) },
                    onReset = { id -> answers = answers - id })
                3 -> CardView(query, subject, stage, expandedId) { expandedId = it }
            }

            Spacer(Modifier.height(14.dp))
            ScienceText(
                "说明：内容是要点级速查，按中学课标与高校思政通识课的通行口径整理，不能替代教材与课堂；" +
                    "全部数据随 App 离线内置，不联网、不上传任何学习记录。",
                color = InkSoft, fontSize = 11.sp, lineHeight = 17.sp)
            Spacer(Modifier.height(20.dp))
        }
    }
}

/** 沿用 v2.6.4 的浅色 chip 写法：淡底圆角 + 青蓝选中文字 */
@Composable
private fun ChipRow(labels: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        labels.forEachIndexed { i, label ->
            val on = selected == i
            Box(
                Modifier
                    .background(
                        if (on) Brand.copy(alpha = 0.12f) else PageBg,
                        RoundedCornerShape(10.dp)
                    )
                    .clickable { onSelect(i) }
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                ScienceText(label, color = if (on) Brand else InkSoft, fontSize = 12.sp,
                    fontWeight = if (on) FontWeight.Bold else FontWeight.Normal)
            }
        }
    }
}

/** 统一的白卡片：白底 + 1dp 阴影 + 16dp 圆角，与化学页、三科实验室一致 */
@Composable
private fun HumCard(
    meta: String,
    title: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = CardBg),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp).clickable { onToggle() }
    ) {
        Column(Modifier.padding(16.dp)) {
            if (meta.isNotEmpty()) {
                ScienceText(meta, color = InkSoft, fontSize = 11.sp,
                    modifier = Modifier.padding(bottom = 4.dp))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                ScienceText(title, color = Brand, fontSize = 15.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f))
                ScienceText(if (expanded) "收起 ▾" else "展开 ▸", color = InkSoft, fontSize = 11.sp)
            }
            if (expanded) {
                Spacer(Modifier.height(10.dp))
                content()
            }
        }
    }
}

@Composable
private fun EmptyHint() {
    Card(
        colors = CardDefaults.cardColors(containerColor = CardBg),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(16.dp)) {
            ScienceText("没有匹配的条目", color = Brand, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            ScienceText("换个关键词，或把学段切回「全部学段」再试。",
                color = InkSoft, fontSize = 12.sp, lineHeight = 18.sp,
                modifier = Modifier.padding(top = 6.dp))
        }
    }
}

// ==================== ① 时间线 · 大事年表 ====================
@Composable
private fun TimelineView(
    query: String, subject: HumSubject, stage: HumStage?,
    expandedId: String?, onToggle: (String?) -> Unit
) {
    val list = remember(query, subject, stage) { HumanitiesData.searchTimeline(query, subject, stage) }
    if (list.isEmpty()) { EmptyHint(); return }
    list.forEach { e ->
        HumCard(
            meta = "${e.yearLabel} · ${e.era} · ${e.stage.label}",
            title = e.title,
            expanded = expandedId == e.id,
            onToggle = { onToggle(if (expandedId == e.id) null else e.id) }
        ) {
            ScienceText("背景　${e.summary}", color = Ink, fontSize = 12.sp, lineHeight = 19.sp)
            ScienceText("意义　${e.significance}", color = Accent, fontSize = 12.sp,
                lineHeight = 19.sp, modifier = Modifier.padding(top = 8.dp))
            if (e.keywords.isNotEmpty()) {
                ScienceText("关键词　${e.keywords.joinToString("、")}", color = InkSoft,
                    fontSize = 11.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 8.dp))
            }
        }
    }
}

// ==================== ② 知识点速查 ====================
@Composable
private fun KnowledgeView(
    query: String, subject: HumSubject, stage: HumStage?,
    expandedId: String?, onToggle: (String?) -> Unit
) {
    val list = remember(query, subject, stage) { HumanitiesData.searchKnowledge(query, subject, stage) }
    if (list.isEmpty()) { EmptyHint(); return }
    list.forEach { k ->
        HumCard(
            meta = "${k.stage.label} · ${k.chapter}",
            title = k.title,
            expanded = expandedId == k.id,
            onToggle = { onToggle(if (expandedId == k.id) null else k.id) }
        ) {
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

// ==================== ③ 题库与解析 ====================
@Composable
private fun QuizView(
    query: String, subject: HumSubject, stage: HumStage?,
    answers: Map<String, Int>, onChoose: (String, Int) -> Unit, onReset: (String) -> Unit
) {
    val list = remember(query, subject, stage) { HumanitiesData.searchQuiz(query, subject, stage) }
    if (list.isEmpty()) { EmptyHint(); return }
    list.forEachIndexed { idx, q ->
        val chosen = answers[q.id]
        Card(
            colors = CardDefaults.cardColors(containerColor = CardBg),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)
        ) {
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
                    Box(
                        Modifier.fillMaxWidth().padding(top = 8.dp)
                            .background(bg, RoundedCornerShape(10.dp))
                            .clickable(enabled = chosen == null) { onChoose(q.id, i) }
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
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
                                color = if (right) Brand else Accent,
                                fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            ScienceText("解析　${q.explanation}", color = Ink, fontSize = 12.sp,
                                lineHeight = 19.sp, modifier = Modifier.padding(top = 8.dp))
                            if (q.trap.isNotEmpty()) {
                                ScienceText("易错点　${q.trap}", color = InkSoft, fontSize = 11.sp,
                                    lineHeight = 17.sp, modifier = Modifier.padding(top = 6.dp))
                            }
                        }
                    }
                    ScienceText("重做本题", color = Brand, fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable { onReset(q.id) }.padding(top = 10.dp))
                } else {
                    ScienceText("点选项作答，提交后立即显示答案与解析", color = InkSoft,
                        fontSize = 11.sp, modifier = Modifier.padding(top = 10.dp))
                }
            }
        }
    }
}

// ==================== ④ 人物 · 事件 · 概念卡 ====================
@Composable
private fun CardView(
    query: String, subject: HumSubject, stage: HumStage?,
    expandedId: String?, onToggle: (String?) -> Unit
) {
    val list = remember(query, subject, stage) { HumanitiesData.searchCards(query, subject, stage) }
    if (list.isEmpty()) { EmptyHint(); return }
    list.forEach { c ->
        HumCard(
            meta = "${c.kind.label} · ${c.stage.label} · ${c.subject.label}",
            title = c.name,
            expanded = expandedId == c.id,
            onToggle = { onToggle(if (expandedId == c.id) null else c.id) }
        ) {
            ScienceText(c.brief, color = Ink, fontSize = 12.sp, lineHeight = 19.sp)
            ScienceText(c.detail, color = InkSoft, fontSize = 12.sp, lineHeight = 19.sp,
                modifier = Modifier.padding(top = 8.dp))
            if (c.aliases.isNotEmpty()) {
                ScienceText("别名　${c.aliases.joinToString("、")}", color = InkSoft,
                    fontSize = 11.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 8.dp))
            }
            if (c.tags.isNotEmpty()) {
                ScienceText("标签　${c.tags.joinToString("、")}", color = Brand,
                    fontSize = 11.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 6.dp))
            }
        }
    }
}
