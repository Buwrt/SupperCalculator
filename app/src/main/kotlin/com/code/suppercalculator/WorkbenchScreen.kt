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
    "化学", "化学·计量", "化学·方程式" -> Brand
    "物理" -> Accent
    "数学", "单位" -> Ink
    else -> Brand
}

@Composable
fun WorkbenchScreen() {
    var question by remember { mutableStateOf("") }
    var pickedCase by remember { mutableStateOf<WorkbenchCase?>(null) }
    var general by remember { mutableStateOf<GeneralOutcome?>(null) }
    var params by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var steps by remember { mutableStateOf<List<SolveStep>>(emptyList()) }
    var conclusion by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("在上方输入任意数理化题目，或点中文例题；也可以直接在「自由列式」里写方程组。") }
    var favorites by remember { mutableStateOf<List<String>>(emptyList()) }
    var freeEq by remember { mutableStateOf("x+y=20\n2x+4y=56") }

    fun clearAll() {
        pickedCase = null; general = null; params = emptyMap()
        steps = emptyList(); conclusion = ""
    }

    /** 统一入口：先通用求解引擎，再回退到跨学科例题模板 */
    fun analyze(text: String) {
        val g = GeneralSolver.solve(text)
        if (g != null) {
            clearAll()
            general = g
            message = "已识别：**${g.family} · ${g.title}**，共拆成 ${g.steps.size} 步。"
            return
        }
        val c = ScienceWorkbench.recognize(text)
        if (c == null) {
            clearAll()
            message = "没能自动识别这道题。可以直接在下面「自由列式」写方程（任意个未知量都行），或点中文例题。能列成代数方程、能套 48 个内置公式、能做数值计算的题都可以解。"
        } else {
            clearAll()
            pickedCase = c
            params = c.params.associate { it.key to it.defaultValue }
            message = "已识别题型：**${c.title}**（${c.chain}）。确认参数后点「按此参数求解」。"
        }
    }

    fun loadAndRunExample(c: WorkbenchCase) {
        clearAll()
        question = c.example
        pickedCase = c
        params = ScienceWorkbench.prefill(c, c.example)
        val numeric = mutableMapOf<String, Double>()
        var bad = false
        c.params.forEach { p ->
            val v = params[p.key]?.trim()?.toDoubleOrNull()
            if (v == null) bad = true else numeric[p.key] = v
        }
        if (!bad) {
            steps = c.solve(numeric)
            conclusion = c.conclusion(numeric, steps)
            message = "例题「${c.title}」已求解，共 ${steps.size} 步：${steps.joinToString(" → ") { it.subject }}。"
        } else {
            message = "例题参数读取失败，请手动确认参数。"
        }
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
        general = null
        steps = resultSteps
        conclusion = try { c.conclusion(numeric, resultSteps) } catch (e: Exception) { "结果已给出，见上方各步骤。" }
        message = "共拆解为 ${resultSteps.size} 步：${resultSteps.joinToString(" → ") { it.subject }}。"
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp)) {
        Text("综合解题台", color = Brand, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text("数理化题目不用找页面：自动列方程、套公式、算单位，一步步用中文讲清楚",
            color = InkSoft, fontSize = 12.sp, lineHeight = 18.sp,
            modifier = Modifier.padding(top = 5.dp, bottom = 6.dp))
        Text("能解：可列成代数方程的题、可套 48 个内置公式的题、可数值计算的算式与函数。纯证明题、需要课外专用数据的题建议改用自由列式。",
            color = InkSoft, fontSize = 11.sp, lineHeight = 16.sp,
            modifier = Modifier.padding(bottom = 14.dp))

        // ---------- 题目输入 ----------
        SectionCard("第一步 · 描述题目", "中文题目、算式、方程都能直接贴进来；不再只认固定模板") {
            OutlinedTextField(
                value = question, onValueChange = { question = it },
                label = { Text("例如：笼子里有鸡和兔，共 20 个头、56 只脚，各几只？", fontSize = 11.sp) },
                textStyle = LocalTextStyle.current.copy(fontSize = 14.sp),
                colors = labFieldColorsLocal(), shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(), minLines = 2
            )
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = { analyze(question) },
                colors = ButtonDefaults.buttonColors(containerColor = Brand.copy(alpha = 0.12f)),
                shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()
            ) { Text("分析并求解", color = Brand, fontWeight = FontWeight.Bold, fontSize = 15.sp) }
        }

        // ---------- 自由列式 ----------
        SectionCard("自由列式 · 任意方程组", "每行一个方程；变量自动识别（x、y、z、v0、theta 都行），线性用高斯消元，非线性求数值根") {
            OutlinedTextField(
                value = freeEq, onValueChange = { freeEq = it },
                label = { Text("例如：x+y=20 换行 2x+4y=56", fontSize = 11.sp) },
                textStyle = LocalTextStyle.current.copy(fontSize = 14.sp, lineHeight = 21.sp),
                colors = labFieldColorsLocal(), shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(), minLines = 3
            )
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = {
                    val g = GeneralSolver.solveEquations(freeEq)
                    clearAll()
                    general = g
                    message = "自由列式：${g.family} · ${g.title}（${g.steps.size} 步）。"
                },
                colors = ButtonDefaults.buttonColors(containerColor = Accent.copy(alpha = 0.10f)),
                shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()
            ) { Text("解方程组 / 求根", color = Accent, fontWeight = FontWeight.Bold, fontSize = 15.sp) }
            Text("支持 + − × ÷ ^、括号、隐式乘（2x、3(x+1)）、sin/sqrt/ln 等函数；也支持一行一个方程或分号分隔。",
                color = InkSoft, fontSize = 11.sp, lineHeight = 16.sp,
                modifier = Modifier.padding(top = 9.dp))
        }

        // ---------- 中文例题：通用 ----------
        SectionCard("中文例题 · 点一下直接解", "覆盖应用题、方程、算式、单位、物理公式、化学计量与配平；可左右滑动查看全部") {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GeneralSolver.examples.forEach { (label, text) ->
                    Box(
                        Modifier
                            .background(PageBg, RoundedCornerShape(10.dp))
                            .clickable { question = text; analyze(text) }
                            .padding(horizontal = 12.dp, vertical = 9.dp)
                    ) { Text(label, color = Brand, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                }
            }
        }

        // ---------- 中文例题：跨学科长链 ----------
        SectionCard("跨学科长链例题", "一道题串起单位换算、化学计量、物理定律与数学计算；可左右滑动查看全部") {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ScienceWorkbench.cases.forEach { c ->
                    Box(
                        Modifier
                            .background(PageBg, RoundedCornerShape(10.dp))
                            .clickable { loadAndRunExample(c) }
                            .padding(horizontal = 12.dp, vertical = 9.dp)
                    ) { Text(c.title, color = Accent, fontSize = 12.sp) }
                }
            }
        }

        Text(message, color = Ink, fontSize = 12.sp, lineHeight = 18.sp,
            modifier = Modifier.padding(vertical = 10.dp))

        // ---------- 通用求解结果 ----------
        val g = general
        if (g != null) {
            SectionCard("求解结果 · ${g.family}", g.title) {
                if (g.equations.isNotEmpty()) {
                    Box(Modifier.fillMaxWidth().background(PageBg, RoundedCornerShape(10.dp)).padding(12.dp)) {
                        Column {
                            Text("自动列出的方程 / 算式", color = Brand, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            g.equations.forEach { eq ->
                                Text(eq, color = Ink, fontSize = 13.sp, lineHeight = 20.sp,
                                    modifier = Modifier.padding(top = 4.dp))
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                }
                g.steps.forEachIndexed { i, s -> StepCard(s, i) }
                Spacer(Modifier.height(10.dp))
                Box(Modifier.fillMaxWidth().background(Brand.copy(alpha = 0.08f), RoundedCornerShape(12.dp)).padding(14.dp)) {
                    Column {
                        Text("结果解读", color = Brand, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text(g.conclusion, color = Ink, fontSize = 14.sp, lineHeight = 21.sp,
                            modifier = Modifier.padding(top = 6.dp))
                    }
                }
                if (g.tip.isNotEmpty()) {
                    Text(g.tip, color = InkSoft, fontSize = 11.sp, lineHeight = 17.sp,
                        modifier = Modifier.padding(top = 9.dp))
                }
            }
        }

        // ---------- 模板参数与求解 ----------
        val c = pickedCase
        if (c != null) {
            SectionCard("确认参数（${c.chain}）", "每个量都带单位；修改后重新求解即可看到步骤变化") {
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

        // ---------- 长链步骤结果 ----------
        if (steps.isNotEmpty()) {
            SectionCard("求解步骤", "每一步都标明所属学科、公式、代入过程与中文解释") {
                steps.forEachIndexed { i, s -> StepCard(s, i) }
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
                    Text("画图建议：把「${c.plotHint}」送进「首页 → 函数绘图」即可看到曲线。",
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
private fun StepCard(s: SolveStep, index: Int) {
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
                Text("${index + 1}. ${s.title}", color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(7.dp))
            Text("公式：${s.formula}", color = Brand, fontSize = 13.sp, lineHeight = 19.sp)
            Text("代入：${s.substitution}", color = Ink, fontSize = 12.sp, lineHeight = 18.sp,
                modifier = Modifier.padding(top = 4.dp))
            Text("得到：${s.result}", color = Accent, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                lineHeight = 19.sp, modifier = Modifier.padding(top = 4.dp))
            Text(s.explain, color = InkSoft, fontSize = 11.sp, lineHeight = 17.sp,
                modifier = Modifier.padding(top = 5.dp))
        }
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

    SectionCard("公式速查 · 带符号注解", "48 个公式，点公式展开每个符号的中文说明") {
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
        Text("跨学科桥梁：mol/L ↔ Pa 需借助 PV=nRT；J ↔ eV 用元电荷换算；kJ/mol ↔ J 用物质的量连接。",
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
