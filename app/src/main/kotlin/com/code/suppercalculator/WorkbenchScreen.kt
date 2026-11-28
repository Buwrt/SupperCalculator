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

/** 学科标签配色 */
private fun subjectColor(subject: String) = when (subject) {
    "化学" -> Brand
    "物理" -> Accent
    "数学" -> Ink
    else -> InkSoft
}

@Composable
fun WorkbenchScreen() {
    var question by remember { mutableStateOf("") }
    var pickedCase by remember { mutableStateOf<WorkbenchCase?>(null) }
    var params by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var steps by remember { mutableStateOf<List<SolveStep>>(emptyList()) }
    var conclusion by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("在上方输入一道题，或点下面的中文例题，我会把它拆成跨学科的求解步骤。") }
    var favorites by remember { mutableStateOf<List<String>>(emptyList()) }

    fun loadCase(c: WorkbenchCase, fromExample: Boolean) {
        pickedCase = c
        params = if (fromExample) ScienceWorkbench.prefill(c, c.example) else c.params.associate { it.key to it.defaultValue }
        steps = emptyList(); conclusion = ""
        message = "已识别题型：**${c.title}**（${c.chain}）。确认参数后点「按此参数求解」。"
    }

    fun runCase(c: WorkbenchCase, values: Map<String, String>) {
        val numeric = mutableMapOf<String, Double>()
        var bad = false
        c.params.forEach { p ->
            val v = values[p.key]?.trim()?.toDoubleOrNull()
            if (v == null) bad = true else numeric[p.key] = v
        }
        if (bad) {
            message = "参数里有非数字，请检查后重试。"
            steps = emptyList(); conclusion = ""
            return
        }
        val resultSteps = try { c.solve(numeric) } catch (e: Exception) {
            message = "计算出错：${e.message ?: "参数不合法"}"; steps = emptyList(); conclusion = ""; return
        }
        steps = resultSteps
        conclusion = try { c.conclusion(numeric, resultSteps) } catch (e: Exception) { "结果已给出，见上方各步骤。" }
        message = "共拆解为 ${resultSteps.size} 步：${resultSteps.joinToString(" → ") { it.subject }}。"
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp)) {
        Text("综合解题台", color = Brand, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text("不按学科切开：一道题自动串起单位换算、化学计量、物理定律与数学计算",
            color = InkSoft, fontSize = 12.sp, lineHeight = 18.sp,
            modifier = Modifier.padding(top = 5.dp, bottom = 14.dp))

        // ---------- 题目输入 ----------
        SectionCard("第一步 · 描述题目", "支持中文题目；识别采用关键词题型匹配，命中后自动带出所需参数") {
            OutlinedTextField(
                value = question, onValueChange = { question = it },
                label = { Text("例如：2 mol 理想气体在 300 K 下占 10 L，求压强", fontSize = 11.sp) },
                textStyle = LocalTextStyle.current.copy(fontSize = 14.sp),
                colors = labFieldColorsLocal(), shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(), minLines = 2
            )
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = {
                    val c = ScienceWorkbench.recognize(question)
                    if (c == null) message = "暂时没识别出题型，请直接点下方中文例题，或换一段更具体的题目描述。"
                    else loadCase(c, fromExample = false)
                },
                colors = ButtonDefaults.buttonColors(containerColor = Brand.copy(alpha = 0.12f)),
                shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()
            ) { Text("识别题型", color = Brand, fontWeight = FontWeight.Bold, fontSize = 15.sp) }
        }

        // ---------- 中文例题 ----------
        SectionCard("中文例题 · 点一下自动带入", "覆盖气体、燃烧、电解、缓冲液、抛体、浓度与光子能量") {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ScienceWorkbench.cases.forEach { c ->
                    Box(
                        Modifier
                            .background(CardBg, RoundedCornerShape(10.dp))
                            .clickable {
                                question = c.example
                                loadCase(c, fromExample = true)
                                runCase(c, ScienceWorkbench.prefill(c, c.example))
                            }
                            .padding(horizontal = 12.dp, vertical = 9.dp)
                    ) { Text(c.title, color = Brand, fontSize = 12.sp) }
                }
            }
        }

        Text(message, color = Ink, fontSize = 12.sp, lineHeight = 18.sp,
            modifier = Modifier.padding(vertical = 10.dp))

        // ---------- 参数与求解 ----------
        val c = pickedCase
        if (c != null) {
            SectionCard("第二步 · 确认参数（${c.chain}）", "每个量都带单位；修改后重新求解即可看到步骤变化") {
                c.params.forEach { p ->
                    OutlinedTextField(
                        value = params[p.key] ?: p.defaultValue,
                        onValueChange = { v -> params = params.toMutableMap().also { it[p.key] = v } },
                        label = { Text("${p.label}${if (p.unit.isEmpty()) "" else "（${p.unit}）"}", fontSize = 11.sp) },
                        textStyle = LocalTextStyle.current.copy(fontSize = 14.sp),
                        singleLine = true, colors = labFieldColorsLocal(),
                        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { runCase(c, params) },
                        colors = ButtonDefaults.buttonColors(containerColor = Brand.copy(alpha = 0.12f)),
                        shape = RoundedCornerShape(10.dp), modifier = Modifier.weight(1f)
                    ) { Text("按此参数求解", color = Brand, fontWeight = FontWeight.Bold, fontSize = 14.sp) }
                    Button(
                        onClick = {
                            favorites = if (favorites.contains(c.title)) favorites - c.title else favorites + c.title
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Accent.copy(alpha = 0.10f)),
                        shape = RoundedCornerShape(10.dp), modifier = Modifier.weight(1f)
                    ) {
                        Text(if (favorites.contains(c.title)) "取消收藏" else "收藏此题",
                            color = Accent, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                }
            }
        }

        // ---------- 联动步骤 ----------
        if (steps.isNotEmpty()) {
            SectionCard("第三步 · 求解步骤", "每一步都标明所属学科、公式、代入过程与中文解释") {
                steps.forEachIndexed { i, s ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = PageBg),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp)
                    ) {
                        Column(Modifier.padding(13.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.background(subjectColor(s.subject).copy(alpha = 0.12f), RoundedCornerShape(6.dp))
                                    .padding(horizontal = 8.dp, vertical = 3.dp)) {
                                    Text(s.subject, color = subjectColor(s.subject), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                                Spacer(Modifier.width(8.dp))
                                Text("${i + 1}. ${s.title}", color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            }
                            Spacer(Modifier.height(7.dp))
                            Text("公式：${s.formula}", color = Brand, fontSize = 13.sp)
                            Text("代入：${s.substitution}", color = Ink, fontSize = 12.sp, lineHeight = 18.sp,
                                modifier = Modifier.padding(top = 4.dp))
                            Text("得到：${s.result}", color = Accent, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(top = 4.dp))
                            Text(s.explain, color = InkSoft, fontSize = 11.sp, lineHeight = 17.sp,
                                modifier = Modifier.padding(top = 5.dp))
                        }
                    }
                }
                if (conclusion.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Box(Modifier.fillMaxWidth().background(Brand.copy(alpha = 0.08f), RoundedCornerShape(12.dp)).padding(14.dp)) {
                        Column {
                            Text("结果解读", color = Brand, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Text(conclusion, color = Ink, fontSize = 14.sp, lineHeight = 21.sp,
                                modifier = Modifier.padding(top = 6.dp))
                        }
                    }
                }
                if (c?.plotHint?.isNotEmpty() == true) {
                    Text("画图建议：把「${c.plotHint}」送进「首页 → 函数绘图」即可看到曲线；数学页的线性回归可做实验数据拟合。",
                        color = InkSoft, fontSize = 11.sp, lineHeight = 17.sp,
                        modifier = Modifier.padding(top = 10.dp))
                }
            }
        }

        // ---------- 公式速查（带符号注解） ----------
        FormulaLookupCard()

        // ---------- 量纲与单位引擎 ----------
        UnitEngineCard()

        // ---------- 符号注解 ----------
        SymbolNotesCard()

        // ---------- 收藏 ----------
        if (favorites.isNotEmpty()) {
            SectionCard("已收藏的常用题", "本次会话内保留；点例题即可重新载入") {
                favorites.forEach { Text("· $it", color = Ink, fontSize = 13.sp, modifier = Modifier.padding(vertical = 3.dp)) }
            }
        }

        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun SectionCard(title: String, subtitle: String, content: @Composable ColumnScope.() -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = CardBg),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth().padding(vertical = 7.dp)
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(title, color = Brand, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Text(subtitle, color = InkSoft, fontSize = 12.sp, lineHeight = 17.sp,
                modifier = Modifier.padding(top = 5.dp))
            Spacer(Modifier.height(14.dp))
            content()
        }
    }
}

@Composable
private fun labFieldColorsLocal() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = Brand, unfocusedBorderColor = Hairline,
    focusedLabelColor = Brand, unfocusedLabelColor = InkSoft
)

@Composable
private fun FormulaLookupCard() {
    var query by remember { mutableStateOf("") }
    var expandedId by remember { mutableStateOf<String?>(null) }
    val results = remember(query) { ScienceWorkbench.searchFormulas(query) }

    SectionCard("公式速查 · 带符号注解", "48 个公式（基础 24 + 补充 24），点公式展开每个符号的中文说明") {
        OutlinedTextField(
            value = query, onValueChange = { query = it },
            label = { Text("搜公式或符号，如 理想气体 / 谐振 / 压强", fontSize = 11.sp) },
            singleLine = true, textStyle = LocalTextStyle.current.copy(fontSize = 13.sp),
            colors = labFieldColorsLocal(), modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(10.dp))
        if (results.isEmpty()) Text("没有匹配的公式，换个词试试", color = InkSoft, fontSize = 12.sp)
        results.forEach { spec ->
            val open = expandedId == spec.id
            Column(Modifier.fillMaxWidth().background(PageBg, RoundedCornerShape(10.dp))
                .clickable { expandedId = if (open) null else spec.id }
                .padding(12.dp)) {
                Text("${spec.group} · ${spec.title}", color = Ink, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text(spec.expr, color = Brand, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
                if (open) {
                    Spacer(Modifier.height(8.dp))
                    val remark = SymbolNotes.formulaRemark(spec.id)
                    if (remark.isNotEmpty()) Text("适用条件：$remark", color = InkSoft, fontSize = 11.sp, lineHeight = 16.sp)
                    if (spec.note.isNotEmpty()) Text("说明：${spec.note}", color = InkSoft, fontSize = 11.sp, lineHeight = 16.sp)
                    spec.fields.forEach { f ->
                        val n = SymbolNotes.noteForField(spec, f)
                        Text("· ${SymbolNotes.oneLine(n)}", color = Ink, fontSize = 11.sp, lineHeight = 16.sp,
                            modifier = Modifier.padding(top = 4.dp))
                    }
                } else {
                    Text("点开查看 ${spec.fields.size} 个符号的中文注解", color = InkSoft, fontSize = 11.sp,
                        modifier = Modifier.padding(top = 4.dp))
                }
            }
            Spacer(Modifier.height(6.dp))
        }
    }
}

@Composable
private fun UnitEngineCard() {
    var input by remember { mutableStateOf("36 km/h") }
    var target by remember { mutableStateOf("m/s") }
    var output by remember { mutableStateOf("等待换算…") }
    var check by remember { mutableStateOf("") }

    SectionCard("量纲与单位引擎", "所有输入都带单位；自动换算、自动挑量级，还能校验公式两边量纲是否一致") {
        OutlinedTextField(
            value = input, onValueChange = { input = it },
            label = { Text("带单位的量，如 36 km/h、2.5 mol/L、300 K、5 L", fontSize = 11.sp) },
            singleLine = true, textStyle = LocalTextStyle.current.copy(fontSize = 13.sp),
            colors = labFieldColorsLocal(), modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = target, onValueChange = { target = it },
            label = { Text("目标单位，如 m/s、kPa、J、eV、m³", fontSize = 11.sp) },
            singleLine = true, textStyle = LocalTextStyle.current.copy(fontSize = 13.sp),
            colors = labFieldColorsLocal(), modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    output = UnitEngine.convert(input, target)
                    val q = UnitEngine.parse(input)
                    check = if (q == null) "无法解析，请写成「数值 + 空格 + 单位」" else "自动量级：" + UnitEngine.autoText(q)
                },
                colors = ButtonDefaults.buttonColors(containerColor = Brand.copy(alpha = 0.12f)),
                shape = RoundedCornerShape(10.dp), modifier = Modifier.weight(1f)
            ) { Text("换算", color = Brand, fontWeight = FontWeight.Bold, fontSize = 14.sp) }
            Button(
                onClick = { check = UnitEngine.dimensionCheck("1 J", "1 kJ") + "；" + UnitEngine.dimensionCheck("1 J", "1 N") },
                colors = ButtonDefaults.buttonColors(containerColor = Accent.copy(alpha = 0.10f)),
                shape = RoundedCornerShape(10.dp), modifier = Modifier.weight(1f)
            ) { Text("量纲校验", color = Accent, fontWeight = FontWeight.Bold, fontSize = 14.sp) }
        }
        Spacer(Modifier.height(10.dp))
        Box(Modifier.fillMaxWidth().background(PageBg, RoundedCornerShape(10.dp)).padding(12.dp)) {
            Column {
                Text(output, color = Accent, fontSize = 13.sp, lineHeight = 19.sp)
                if (check.isNotEmpty()) Text(check, color = InkSoft, fontSize = 11.sp, lineHeight = 17.sp,
                    modifier = Modifier.padding(top = 6.dp))
            }
        }
        Text("跨学科桥梁：mol/L ↔ Pa 需借助 PV=nRT（解题台「浓度与压强」题型）；J ↔ eV 用元电荷换算；kJ/mol ↔ J 用物质的量连接。",
            color = InkSoft, fontSize = 11.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 10.dp))
    }
}

@Composable
private fun SymbolNotesCard() {
    var open by remember { mutableStateOf(false) }
    SectionCard("符号注解表", "国际通用符号保留，但每一个都有中文名、含义与单位") {
        Box(Modifier.fillMaxWidth().background(PageBg, RoundedCornerShape(10.dp))
            .clickable { open = !open }.padding(12.dp)) {
            Text(if (open) "收起注解表" else "展开注解表（数学与统计 / 物理通用 / 化学通用 / 键盘符号）",
                color = Brand, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
        if (open) {
            Spacer(Modifier.height(10.dp))
            SymbolNotes.groups.forEach { (group, notes) ->
                Text(group, color = Brand, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 8.dp, bottom = 4.dp))
                notes.forEach { n ->
                    Text("· ${SymbolNotes.oneLine(n)}", color = Ink, fontSize = 11.sp,
                        lineHeight = 17.sp, modifier = Modifier.padding(vertical = 2.dp))
                }
            }
            Text("键盘符号", color = Brand, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 8.dp, bottom = 4.dp))
            SymbolNotes.keyboard.forEach { n ->
                Text("· ${SymbolNotes.oneLine(n)}", color = Ink, fontSize = 11.sp,
                    lineHeight = 17.sp, modifier = Modifier.padding(vertical = 2.dp))
            }
        }
    }
}
