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
    "化学", "化学·计量", "化学·方程式", "历史地理" -> Brand
    "物理", "政治" -> Accent
    "数学", "单位", "历史" -> Ink
    else -> Brand
}

/**
 * 「分析解析出来的」单独成一块：只放识别/解析信息，不掺任何求解步骤。
 * 与下面的「求解结果」严格分开，避免用户分不清哪个是输入框、哪个是结果。
 */
private data class AnalysisInfo(
    val inputType: String,        // 输入类型
    val route: String,            // 走哪条求解路径
    val family: String,           // 识别到的题型
    val chain: String,            // 学科链
    val numbers: List<String>,    // 从原文抽到的数值
    val variables: List<String>,  // 识别到的变量
    val equations: List<String>,  // 自动列出的方程 / 算式
    val tip: String,              // 适用条件 / 提示
    val questionCount: Int,       // 识别到的子问题数
    val recognized: Boolean
)

private fun buildAnalysis(text: String, g: GeneralOutcome?, c: WorkbenchCase?): AnalysisInfo {
    val raw = text.trim()
    // 下标归一化 + 剥离「（C=12，O=16）」这类数据标注后再判类型，避免把中文题干当成方程
    val t = normalizeSubscripts(raw)
    val nums = Regex("""\d+(?:\.\d+)?""").findAll(t).map { it.value }.toList().distinct()

    val inputType = when {
        t.isEmpty() -> "等待输入"
        g?.family?.startsWith("人文·") == true -> when {
            g.title.contains("选择题") || g.title.contains("判断题") || g.title.contains("单选") -> "人文·客观题"
            g.title.startsWith("时间线") -> "人文·年份/时间线题"
            g.family.contains("历史地理") -> "人文·历史地理题"
            else -> "人文·简答题"
        }
        t.contains("配平") || Regex("""[A-Z][a-z]?\d*\s*\+.*=""").containsMatchIn(t) -> "化学方程式"
        t.contains("换算") || t.contains("换成") || (t.contains("等于多少") && UnitEngine.parse(t) != null) -> "单位换算"
        looksLikeEquationInput(t) -> if (t.contains("\n") || t.contains(";") || t.contains("；")) "方程组（多行）" else "方程 / 等式"
        Regex("""[一-龥]{2,}""").containsMatchIn(t) -> "中文应用题"
        else -> "算式 / 表达式"
    }

    val fam = g?.family.orEmpty()
    val route = when {
        g == null && c == null -> "未匹配到求解路径"
        c != null -> "跨学科模板 → 联动步骤链"
        g != null && g.questions.isNotEmpty() -> "化学计量 → 识别 ${g.questions.size} 个子问题并逐问作答"
        fam.startsWith("物理·") -> "公式路由 → 48 个内置公式（${fam.removePrefix("物理·")}）"
        fam.startsWith("应用题·混合物") -> "混合气组成 → 物质的量守恒 + 质量守恒"
        fam.startsWith("应用题") -> "中文应用题自动列式 → 方程求解"
        fam.contains("单位") -> "量纲单位引擎"
        fam.contains("方程式") -> "化学配平器"
        fam.contains("化学·计量") -> "化学计量 → 摩尔质量 / 物质的量"
        fam.contains("方程组") || fam.contains("方程") -> "自由列式 → 高斯消元 / 数值求根"
        fam == "算式" -> "算式求值 → 表达式引擎"
        fam.startsWith("人文·历史地理") -> "人文解题引擎 → 教材考点 + 历史地理事实 + 舆图帧定位"
        fam.startsWith("人文·") && g?.title?.startsWith("时间线") == true -> "人文解题引擎 → 内置大事年表（含舆图对照）"
        fam.startsWith("人文·") && (g?.title?.contains("选择题") == true || g?.title?.contains("判断题") == true) ->
            "人文解题引擎 → 离线题库匹配 + 逐项核对"
        fam.startsWith("人文·") && (g?.questions?.size ?: 0) > 1 -> "人文解题引擎 → 按提问角度逐问作答"
        fam.startsWith("人文·") -> "人文解题引擎 → 4072 条教材考点 + 时间线/知识点/概念卡"
        else -> "通用求解引擎"
    }

    val eqs = g?.equations.orEmpty().ifEmpty {
        if (inputType.startsWith("方程组")) t.split(Regex("""[\n;；]+""")).map { it.trim() }.filter { it.isNotEmpty() }
        else emptyList()
    }

    val vars = LinkedHashSet<String>()
    Regex("""\b[a-zA-Z][a-zA-Z0-9_]*\b""").findAll(eqs.joinToString(" ")).forEach { m ->
        val w = m.value
        if (w !in setOf("sin", "cos", "tan", "sqrt", "abs", "ln", "log", "exp", "pi", "PI", "e")) vars += w
    }
    if (vars.isEmpty() && inputType.startsWith("方程组")) {
        Regex("""\b[a-zA-Z]\b""").findAll(t).forEach { vars += it.value }
    }

    val chain = when {
        c != null -> c.chain
        g != null -> g.steps.map { it.subject }.distinct().joinToString(" → ").ifEmpty { "数学计算" }
        else -> "—"
    }

    return AnalysisInfo(
        inputType = inputType,
        route = route,
        family = g?.title ?: c?.title ?: "暂未识别题型",
        chain = chain,
        numbers = nums,
        variables = vars.toList(),
        equations = eqs,
        tip = g?.tip.orEmpty().ifEmpty { c?.let { "跨学科模板：按默认/题目中的数值直接求解，可在「更多工具」里调整参数。" } ?: "" },
        questionCount = g?.questions?.size ?: 0,
        recognized = g != null || c != null
    )
}

@Composable
fun WorkbenchScreen() {
    // ===== 唯一输入 =====
    var question by remember { mutableStateOf("") }
    // ===== 分析解析结果（单独一块）=====
    var analysis by remember { mutableStateOf<AnalysisInfo?>(null) }
    // ===== 求解结果（单独一块）=====
    var resultTitle by remember { mutableStateOf("") }
    var resultSteps by remember { mutableStateOf<List<SolveStep>>(emptyList()) }
    var resultConclusion by remember { mutableStateOf("") }
    var resultTip by remember { mutableStateOf("") }
    var plotHint by remember { mutableStateOf("") }
    var resultQuestions by remember { mutableStateOf<List<SubAnswer>>(emptyList()) }
    // ===== 其余全部收进「更多工具」 =====
    var toolsOpen by remember { mutableStateOf(false) }
    var favorites by remember { mutableStateOf<List<String>>(emptyList()) }
    var notice by remember { mutableStateOf("把题目、方程组、算式或单位换算贴进上面这一个框，点「分析并求解」即可。") }

    var pickedCase by remember { mutableStateOf<WorkbenchCase?>(null) }
    var params by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    val freeEq = "x+y=20\n2x+4y=56"

    fun clearResult() {
        analysis = null
        resultTitle = ""; resultSteps = emptyList(); resultConclusion = ""; resultTip = ""; plotHint = ""
        resultQuestions = emptyList()
        pickedCase = null; params = emptyMap()
    }

    /** 统一渲染：无论是通用引擎还是跨学科模板，都塞进同一块「求解结果」 */
    fun showOutcome(
        title: String, steps: List<SolveStep>, conclusion: String, tip: String, hint: String,
        questions: List<SubAnswer> = emptyList()
    ) {
        resultTitle = title
        resultSteps = steps
        resultConclusion = conclusion
        resultTip = tip
        plotHint = hint
        resultQuestions = questions
    }

    /** 唯一的入口：一个输入框 → 先分析 → 再求解 */
    fun analyze(text: String) {
        clearResult()
        val t = text.trim()
        if (t.isEmpty()) {
            notice = "输入框还是空的，先贴一道题或一组方程。"
            return
        }

        val g = GeneralSolver.solve(t)
        if (g != null) {
            val info = buildAnalysis(t, g, null)
            analysis = info
            showOutcome("${g.family} · ${g.title}", g.steps, g.conclusion, g.tip, "", g.questions)
            notice = if (g.questions.isNotEmpty())
                "分析完成：识别到 ${g.questions.size} 个子问题，已逐问作答，共 ${g.steps.size} 步。"
            else "分析完成：已走「${info.route}」，共 ${g.steps.size} 步。"
            return
        }

        val c = ScienceWorkbench.recognize(t)
        if (c != null) {
            pickedCase = c
            params = ScienceWorkbench.prefill(c, t)
            val numeric = mutableMapOf<String, Double>()
            var bad = false
            c.params.forEach { p ->
                val v = params[p.key]?.trim()?.toDoubleOrNull()
                if (v == null) bad = true else numeric[p.key] = v
            }
            if (bad) {
                analysis = buildAnalysis(t, null, null)
                notice = "识别到「${c.title}」，但题目里的数值不够，已用默认参数。可在「更多工具 → 调整参数」里改。"
                c.params.forEach { p -> params = params.toMutableMap().also { it.putIfAbsent(p.key, p.defaultValue) } }
                c.params.forEach { p -> numeric[p.key] = params[p.key]?.toDoubleOrNull() ?: p.defaultValue.toDouble() }
            }
            val st = try { c.solve(numeric) } catch (e: Exception) { emptyList() }
            val conclusion = try { c.conclusion(numeric, st) } catch (e: Exception) { "结果已给出，见上方步骤。" }
            val info = buildAnalysis(t, null, c)
            analysis = info
            showOutcome(c.title, st, conclusion, info.tip, c.plotHint)
            notice = "分析完成：跨学科模板「${c.title}」，共 ${st.size} 步。"
            return
        }

        analysis = buildAnalysis(t, null, null)
        notice = "没能识别出题型。可以在「更多工具 → 自由列式」里写方程，或点例题填入输入框；数理化（方程、公式、配平、单位）与人文（历史、政治、时间线、历史地理）的题都可解，全部离线。"
    }

    /** 模板题改参数重算，结果仍回到同一块结果区 */
    fun runCase(c: WorkbenchCase, values: Map<String, String>) {
        val numeric = mutableMapOf<String, Double>()
        var bad = false
        c.params.forEach { p ->
            val v = values[p.key]?.trim()?.toDoubleOrNull()
            if (v == null) bad = true else numeric[p.key] = v
        }
        if (bad) { notice = "参数里有非数字，请检查后重试。"; return }
        val st = try { c.solve(numeric) } catch (e: Exception) {
            notice = "计算出错：${e.message ?: "参数不合法"}"; return
        }
        val conclusion = try { c.conclusion(numeric, st) } catch (e: Exception) { "结果已给出，见上方步骤。" }
        showOutcome(c.title, st, conclusion, analysis?.tip.orEmpty(), c.plotHint)
        notice = "已按新参数重算，共 ${st.size} 步。"
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp)) {
        ScienceText("综合解题台", color = Brand, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        ScienceText("一个输入框进去，分析归分析、结果归结果", color = InkSoft, fontSize = 12.sp,
            lineHeight = 18.sp, modifier = Modifier.padding(top = 5.dp, bottom = 14.dp))

        // ================= 唯一输入 =================
        Card(
            colors = CardDefaults.cardColors(containerColor = CardBg),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.background(Brand.copy(alpha = 0.12f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp)) {
                        ScienceText("输入", color = Brand, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.width(8.dp))
                    ScienceText("把任何学科的题目贴这里", color = Ink, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
            visualTransformation = ChemicalVisualTransformation,
                    value = question, onValueChange = { question = it },
                    placeholder = { ScienceText("例如：笼子里有鸡和兔，共 20 个头、56 只脚，各几只？\n也可贴方程组：x+y=20 换行 2x+4y=56\n或算式、36 km/h 换成 m/s、配平 C2H6+O2=CO2+H2O\n历史/政治：简述商鞅变法的背景、内容与意义\n年份/舆图：公元前221年发生了什么？", fontSize = 12.sp, lineHeight = 18.sp, color = InkSoft) },
                    textStyle = LocalTextStyle.current.copy(fontSize = 14.sp, lineHeight = 21.sp),
                    colors = labFieldColorsLocal(), shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(), minLines = 4
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { analyze(question) },
                        colors = ButtonDefaults.buttonColors(containerColor = Brand.copy(alpha = 0.14f)),
                        shape = RoundedCornerShape(10.dp), modifier = Modifier.weight(2f)
                    ) { ScienceText("分析并求解", color = Brand, fontWeight = FontWeight.Bold, fontSize = 15.sp) }
                    Button(
                        onClick = { question = ""; clearResult(); notice = "已清空，可以重新输入。" },
                        colors = ButtonDefaults.buttonColors(containerColor = PageBg),
                        shape = RoundedCornerShape(10.dp), modifier = Modifier.weight(1f)
                    ) { ScienceText("清空", color = InkSoft, fontSize = 14.sp) }
                }
                ScienceText("支持全学科：数学应用题 · 方程组 · 算式与函数 · 单位换算 · 化学配平与计量 · 物理公式 · 历史/政治简答与选择题 · 时间线 · 历史地理舆图",
                    color = InkSoft, fontSize = 11.sp, lineHeight = 16.sp,
                    modifier = Modifier.padding(top = 10.dp))
            }
        }

        Spacer(Modifier.height(8.dp))
        ScienceText(notice, color = Ink, fontSize = 12.sp, lineHeight = 18.sp,
            modifier = Modifier.padding(horizontal = 2.dp, vertical = 4.dp))

        // ================= ① 分析解析（单独一块）=================
        val a = analysis
        if (a != null) {
            SectionCard("① 分析解析", "这里只放「从输入里读出了什么」，不含任何计算步骤") {
                if (!a.recognized) {
                    ScienceText("输入类型：${a.inputType}", color = Ink, fontSize = 13.sp)
                    ScienceText("暂未匹配到题型。可点下方「更多工具」里的例题，或把题目写得更具体一些。",
                        color = InkSoft, fontSize = 12.sp, lineHeight = 18.sp,
                        modifier = Modifier.padding(top = 8.dp))
                } else {
                    AnalysisRow("输入类型", a.inputType)
                    AnalysisRow("求解路径", a.route)
                    AnalysisRow("识别题型", a.family)
                    AnalysisRow("学科链", a.chain)
                    if (a.questionCount > 0) AnalysisRow("子问题数", "共 ${a.questionCount} 问，逐问作答")
                    if (a.numbers.isNotEmpty()) AnalysisRow("读到的数值", a.numbers.joinToString("、"))
                    if (a.variables.isNotEmpty()) AnalysisRow("识别变量", a.variables.joinToString("、"))
                    if (a.equations.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        Box(Modifier.fillMaxWidth().background(PageBg, RoundedCornerShape(10.dp)).padding(12.dp)) {
                            Column {
                                ScienceText("自动列出的方程 / 算式", color = Brand, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                a.equations.forEach { eq ->
                                    ScienceText(eq, color = Ink, fontSize = 13.sp, lineHeight = 20.sp,
                                        modifier = Modifier.padding(top = 4.dp))
                                }
                            }
                        }
                    }
                    if (a.tip.isNotEmpty()) {
                        ScienceText("补充说明：${a.tip}", color = InkSoft, fontSize = 11.sp, lineHeight = 17.sp,
                            modifier = Modifier.padding(top = 10.dp))
                    }
                }
            }
        } else {
            SectionCard("① 分析解析", "还没开始分析") {
                ScienceText("在上面输入框写点内容并点「分析并求解」，识别结果会只出现在这里。",
                    color = InkSoft, fontSize = 12.sp, lineHeight = 18.sp)
            }
        }

        // ================= ② 求解结果（单独一块）=================
        if (resultSteps.isNotEmpty()) {
            SectionCard("② 求解结果", resultTitle.ifEmpty { "分步计算与中文解读" }) {
                // 多问题目：先把每一问单独列出来，避免「三个问题只给一个答案」
                if (resultQuestions.isNotEmpty()) {
                    Box(Modifier.fillMaxWidth().background(Accent.copy(alpha = 0.07f), RoundedCornerShape(12.dp)).padding(14.dp)) {
                        Column {
                            ScienceText("逐问解答（共 ${resultQuestions.size} 问）", color = Accent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            resultQuestions.forEachIndexed { i, sa ->
                                Column(Modifier.padding(top = 10.dp)) {
                                    ScienceText("第 ${i + 1} 问：${sa.question}", color = InkSoft, fontSize = 11.sp, lineHeight = 16.sp)
                                    ScienceText("答：${sa.answer}", color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold,
                                        lineHeight = 20.sp, modifier = Modifier.padding(top = 3.dp))
                                    if (sa.basis.isNotEmpty())
                                        ScienceText(sa.basis, color = InkSoft, fontSize = 11.sp, lineHeight = 16.sp,
                                            modifier = Modifier.padding(top = 3.dp))
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                }
                resultSteps.forEachIndexed { i, s -> StepCard(s, i) }
                if (resultConclusion.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Box(Modifier.fillMaxWidth().background(Brand.copy(alpha = 0.08f), RoundedCornerShape(12.dp)).padding(14.dp)) {
                        Column {
                            ScienceText("结果解读", color = Brand, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            ScienceText(resultConclusion, color = Ink, fontSize = 14.sp, lineHeight = 21.sp,
                                modifier = Modifier.padding(top = 6.dp))
                        }
                    }
                }
                if (resultTip.isNotEmpty()) {
                    ScienceText(resultTip, color = InkSoft, fontSize = 11.sp, lineHeight = 17.sp,
                        modifier = Modifier.padding(top = 9.dp))
                }
                if (plotHint.isNotEmpty()) {
                    ScienceText("画图建议：把「${plotHint}」送进「首页 → 函数绘图」即可看到曲线。",
                        color = InkSoft, fontSize = 11.sp, lineHeight = 17.sp,
                        modifier = Modifier.padding(top = 8.dp))
                }
            }
        } else {
            SectionCard("② 求解结果", "还没开始求解") {
                ScienceText("求解步骤和结论只会放在这一块，不会和上面的分析信息混在一起。",
                    color = InkSoft, fontSize = 12.sp, lineHeight = 18.sp)
            }
        }

        // ================= 更多工具（默认折叠）=================
        Card(
            colors = CardDefaults.cardColors(containerColor = CardBg),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().padding(vertical = 7.dp)
        ) {
            Column(Modifier.padding(16.dp)) {
                Box(Modifier.fillMaxWidth().background(PageBg, RoundedCornerShape(10.dp))
                    .clickable { toolsOpen = !toolsOpen }.padding(13.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ScienceText(if (toolsOpen) "▾" else "▸", color = Brand, fontSize = 14.sp)
                        Spacer(Modifier.width(8.dp))
                        Column {
                            ScienceText(if (toolsOpen) "收起更多工具" else "更多工具（点开）",
                                color = Brand, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            ScienceText("例题、自由列式、公式速查、单位换算、符号注解、参数调整都在这里，不占主界面",
                                color = InkSoft, fontSize = 11.sp, lineHeight = 16.sp,
                                modifier = Modifier.padding(top = 3.dp))
                        }
                    }
                }

                if (toolsOpen) {
                    Spacer(Modifier.height(14.dp))
                    ScienceText("例题 · 点一下填入上方输入框", color = Brand, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    ScienceText("不再各弹各的结果，统一走同一个输入框 → 分析 → 求解",
                        color = InkSoft, fontSize = 11.sp, modifier = Modifier.padding(top = 3.dp, bottom = 8.dp))
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GeneralSolver.examples.forEach { (label, text) ->
                            Box(Modifier.background(PageBg, RoundedCornerShape(10.dp))
                                .clickable { question = text; analyze(text) }
                                .padding(horizontal = 12.dp, vertical = 9.dp)) {
                                ScienceText(label, color = Brand, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    ScienceText("跨学科长链例题", color = Accent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ScienceWorkbench.cases.forEach { c ->
                            Box(Modifier.background(PageBg, RoundedCornerShape(10.dp))
                                .clickable {
                                    question = c.example
                                    favorites = if (favorites.contains(c.title)) favorites else favorites + c.title
                                    analyze(c.example)
                                }
                                .padding(horizontal = 12.dp, vertical = 9.dp)) {
                                ScienceText(c.title, color = Accent, fontSize = 12.sp)
                            }
                        }
                    }

                    Spacer(Modifier.height(16.dp))
                    ScienceText("自由列式 · 方程组", color = Brand, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    ScienceText("方程组其实可以直接贴进上方主输入框（换行或分号分隔）。这里只提供一个示例快捷填入，不再开第二个求解按钮。",
                        color = InkSoft, fontSize = 11.sp, lineHeight = 16.sp,
                        modifier = Modifier.padding(top = 3.dp, bottom = 8.dp))
                    Button(
                        onClick = { question = freeEq; analyze(freeEq) },
                        colors = ButtonDefaults.buttonColors(containerColor = Accent.copy(alpha = 0.10f)),
                        shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()
                    ) { ScienceText("把示例方程组填入主输入框并求解", color = Accent, fontWeight = FontWeight.Bold, fontSize = 13.sp) }

                    // 模板题的参数调整（仅命中跨学科模板时才出现）
                    val c = pickedCase
                    if (c != null) {
                        Spacer(Modifier.height(16.dp))
                        ScienceText("调整参数重算 · ${c.title}", color = Brand, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        ScienceText("改完点重算，结果仍回到上面的「② 求解结果」，不会新开一块。",
                            color = InkSoft, fontSize = 11.sp, lineHeight = 16.sp,
                            modifier = Modifier.padding(top = 3.dp, bottom = 8.dp))
                        c.params.forEach { p ->
                            OutlinedTextField(
            visualTransformation = ChemicalVisualTransformation,
                                value = params[p.key] ?: p.defaultValue,
                                onValueChange = { v -> params = params.toMutableMap().also { it[p.key] = v } },
                                label = { ScienceText("${p.label}${if (p.unit.isEmpty()) "" else "（${p.unit}）"}", fontSize = 11.sp) },
                                textStyle = LocalTextStyle.current.copy(fontSize = 13.sp),
                                singleLine = true, colors = labFieldColorsLocal(),
                                modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = { runCase(c, params) },
                            colors = ButtonDefaults.buttonColors(containerColor = Brand.copy(alpha = 0.12f)),
                            shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()
                        ) { ScienceText("按此参数重算", color = Brand, fontWeight = FontWeight.Bold, fontSize = 14.sp) }
                    }

                    Spacer(Modifier.height(16.dp))
                    ScienceText("独立工具（与上方解题输入框互不影响）", color = InkSoft, fontSize = 11.sp,
                        modifier = Modifier.padding(bottom = 8.dp))
                    FormulaLookupCard()
                    UnitEngineCard()
                    SymbolNotesCard()

                    if (favorites.isNotEmpty()) {
                        Spacer(Modifier.height(12.dp))
                        ScienceText("已收藏的常用题", color = Brand, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        favorites.forEach {
                            ScienceText("· $it", color = Ink, fontSize = 12.sp, modifier = Modifier.padding(vertical = 3.dp))
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun AnalysisRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        ScienceText(label, color = InkSoft, fontSize = 12.sp, modifier = Modifier.width(76.dp))
        ScienceText(value, color = Ink, fontSize = 12.sp, lineHeight = 18.sp, modifier = Modifier.weight(1f))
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
                    ScienceText(s.subject, color = subjectColor(s.subject), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.width(8.dp))
                ScienceText("${index + 1}. ${s.title}", color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(7.dp))
            ScienceText("公式：${s.formula}", color = Brand, fontSize = 13.sp)
            ScienceText("代入：${s.substitution}", color = Ink, fontSize = 12.sp, lineHeight = 18.sp,
                modifier = Modifier.padding(top = 4.dp))
            ScienceText("得到：${s.result}", color = Accent, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 4.dp))
            ScienceText(s.explain, color = InkSoft, fontSize = 11.sp, lineHeight = 17.sp,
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
            ScienceText(title, color = Brand, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            ScienceText(subtitle, color = InkSoft, fontSize = 12.sp, lineHeight = 17.sp,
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
            visualTransformation = ChemicalVisualTransformation,
            value = query, onValueChange = { query = it },
            label = { ScienceText("搜公式或符号，如 理想气体 / 谐振 / 压强", fontSize = 11.sp) },
            singleLine = true, textStyle = LocalTextStyle.current.copy(fontSize = 13.sp),
            colors = labFieldColorsLocal(), modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(10.dp))
        if (results.isEmpty()) ScienceText("没有匹配的公式，换个词试试", color = InkSoft, fontSize = 12.sp)
        results.forEach { spec ->
            val open = expandedId == spec.id
            Column(Modifier.fillMaxWidth().background(PageBg, RoundedCornerShape(10.dp))
                .clickable { expandedId = if (open) null else spec.id }
                .padding(12.dp)) {
                ScienceText("${spec.group} · ${spec.title}", color = Ink, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                ScienceText(spec.expr, color = Brand, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
                if (open) {
                    Spacer(Modifier.height(8.dp))
                    val remark = SymbolNotes.formulaRemark(spec.id)
                    if (remark.isNotEmpty()) ScienceText("适用条件：${remark}", color = InkSoft, fontSize = 11.sp, lineHeight = 16.sp)
                    if (spec.note.isNotEmpty()) ScienceText("说明：${spec.note}", color = InkSoft, fontSize = 11.sp, lineHeight = 16.sp)
                    spec.fields.forEach { f ->
                        val n = SymbolNotes.noteForField(spec, f)
                        ScienceText("· ${SymbolNotes.oneLine(n)}", color = Ink, fontSize = 11.sp, lineHeight = 16.sp,
                            modifier = Modifier.padding(top = 4.dp))
                    }
                } else {
                    ScienceText("点开查看 ${spec.fields.size} 个符号的中文注解", color = InkSoft, fontSize = 11.sp,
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
            visualTransformation = ChemicalVisualTransformation,
            value = input, onValueChange = { input = it },
            label = { ScienceText("带单位的量，如 36 km/h、2.5 mol/L、300 K、5 L", fontSize = 11.sp) },
            singleLine = true, textStyle = LocalTextStyle.current.copy(fontSize = 13.sp),
            colors = labFieldColorsLocal(), modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            visualTransformation = ChemicalVisualTransformation,
            value = target, onValueChange = { target = it },
            label = { ScienceText("目标单位，如 m/s、kPa、J、eV、m³", fontSize = 11.sp) },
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
            ) { ScienceText("换算", color = Brand, fontWeight = FontWeight.Bold, fontSize = 14.sp) }
            Button(
                onClick = { check = UnitEngine.dimensionCheck("1 J", "1 kJ") + "；" + UnitEngine.dimensionCheck("1 J", "1 N") },
                colors = ButtonDefaults.buttonColors(containerColor = Accent.copy(alpha = 0.10f)),
                shape = RoundedCornerShape(10.dp), modifier = Modifier.weight(1f)
            ) { ScienceText("量纲校验", color = Accent, fontWeight = FontWeight.Bold, fontSize = 14.sp) }
        }
        Spacer(Modifier.height(10.dp))
        Box(Modifier.fillMaxWidth().background(PageBg, RoundedCornerShape(10.dp)).padding(12.dp)) {
            Column {
                ScienceText(output, color = Accent, fontSize = 13.sp, lineHeight = 19.sp)
                if (check.isNotEmpty()) ScienceText(check, color = InkSoft, fontSize = 11.sp, lineHeight = 17.sp,
                    modifier = Modifier.padding(top = 6.dp))
            }
        }
        ScienceText("跨学科桥梁：mol/L ↔ Pa 需借助 PV=nRT（解题台「浓度与压强」题型）；J ↔ eV 用元电荷换算；kJ/mol ↔ J 用物质的量连接。",
            color = InkSoft, fontSize = 11.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 10.dp))
    }
}

@Composable
private fun SymbolNotesCard() {
    var open by remember { mutableStateOf(false) }
    SectionCard("符号注解表", "国际通用符号保留，但每一个都有中文名、含义与单位") {
        Box(Modifier.fillMaxWidth().background(PageBg, RoundedCornerShape(10.dp))
            .clickable { open = !open }.padding(12.dp)) {
            ScienceText(if (open) "收起注解表" else "展开注解表（数学与统计 / 物理通用 / 化学通用 / 键盘符号）",
                color = Brand, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
        if (open) {
            Spacer(Modifier.height(10.dp))
            SymbolNotes.groups.forEach { (group, notes) ->
                ScienceText(group, color = Brand, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 8.dp, bottom = 4.dp))
                notes.forEach { n ->
                    ScienceText("· ${SymbolNotes.oneLine(n)}", color = Ink, fontSize = 11.sp,
                        lineHeight = 17.sp, modifier = Modifier.padding(vertical = 2.dp))
                }
            }
            ScienceText("键盘符号", color = Brand, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 8.dp, bottom = 4.dp))
            SymbolNotes.keyboard.forEach { n ->
                ScienceText("· ${SymbolNotes.oneLine(n)}", color = Ink, fontSize = 11.sp,
                    lineHeight = 17.sp, modifier = Modifier.padding(vertical = 2.dp))
            }
        }
    }
}
