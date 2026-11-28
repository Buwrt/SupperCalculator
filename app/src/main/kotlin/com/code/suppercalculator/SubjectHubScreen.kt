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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs

// ================= 通用组件 =================
@Composable
private fun LabCard(
    title: String,
    subtitle: String = "",
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = SurfaceDark),
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(title, color = NeonCyan, fontFamily = FontFamily.Monospace,
                fontSize = 14.sp, fontWeight = FontWeight.Bold)
            if (subtitle.isNotEmpty()) {
                Text(subtitle, color = TextPrimary.copy(alpha = 0.6f),
                    fontFamily = FontFamily.Monospace, fontSize = 11.sp,
                    modifier = Modifier.padding(top = 4.dp))
            }
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun ResultBox(text: String) {
    Box(
        Modifier.fillMaxWidth()
            .background(BgDark, RoundedCornerShape(8.dp))
            .padding(12.dp)
    ) {
        Text(text, color = NeonPink, fontFamily = FontFamily.Monospace, fontSize = 12.sp, lineHeight = 18.sp)
    }
}

@Composable
private fun labFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = NeonCyan, unfocusedBorderColor = GridGray,
    focusedLabelColor = NeonCyan, unfocusedLabelColor = TextPrimary.copy(alpha = 0.6f)
)

/** 多输入框工具：把「输入 -> 文本结果」压缩成一个 lambda */
@Composable
private fun MultiFieldTool(
    title: String,
    subtitle: String,
    labels: List<String>,
    defaults: List<String> = emptyList(),
    onRun: (List<String>) -> String
) {
    var values by remember {
        mutableStateOf(List(labels.size) { i -> defaults.getOrElse(i) { "" } })
    }
    var result by remember { mutableStateOf("等待计算…") }

    LabCard(title, subtitle) {
        labels.forEachIndexed { i, label ->
            OutlinedTextField(
                value = values[i],
                onValueChange = { v -> values = values.toMutableList().also { it[i] = v } },
                label = { Text(label, fontSize = 11.sp, fontFamily = FontFamily.Monospace) },
                textStyle = LocalTextStyle.current.copy(fontFamily = FontFamily.Monospace, fontSize = 13.sp),
                singleLine = true, colors = labFieldColors(),
                modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)
            )
        }
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = {
                result = try { onRun(values) } catch (e: Exception) { "输入有误：${e.message ?: "格式不正确"}" }
            },
            colors = ButtonDefaults.buttonColors(containerColor = NeonCyan.copy(alpha = 0.2f)),
            shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()
        ) { Text("计算", color = NeonCyan, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace) }
        Spacer(Modifier.height(8.dp))
        ResultBox(result)
    }
}

// ================= 入口 =================
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubjectHubScreen() {
    var tab by remember { mutableStateOf(0) }
    val titles = listOf("数学", "化学", "物理")

    Column(Modifier.fillMaxSize()) {
        TabRow(
            selectedTabIndex = tab,
            containerColor = SurfaceDark,
            contentColor = NeonCyan
        ) {
            titles.forEachIndexed { i, t ->
                Tab(
                    selected = tab == i,
                    onClick = { tab = i },
                    text = {
                        Text(t, fontFamily = FontFamily.Monospace,
                            fontWeight = if (tab == i) FontWeight.Bold else FontWeight.Normal,
                            color = if (tab == i) NeonCyan else TextPrimary.copy(alpha = 0.6f))
                    }
                )
            }
        }
        when (tab) {
            0 -> MathLabScreen()
            1 -> ChemLabScreen()
            2 -> PhysicsLabScreen()
        }
    }
}

// ================= 数学 =================
@Composable
private fun MathLabScreen() {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp)
    ) {
        Text("MATH LAB / 数学实验室", color = NeonCyan, fontFamily = FontFamily.Monospace,
            fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 6.dp))

        MultiFieldTool(
            title = "复数运算", subtitle = "分别填实部与虚部，运算符填 + - * /",
            labels = listOf("z₁ 实部", "z₁ 虚部", "z₂ 实部", "z₂ 虚部", "运算符 (+ - * /)"),
            defaults = listOf("3", "4", "1", "-2", "+"),
            onRun = run@ { v ->
            fun d(i: Int) = v[i].trim().toDouble()
            val a = Complex(d(0), d(1)); val b = Complex(d(2), d(3))
            val r = when (v[4].trim()) {
                "+" -> a + b; "-" -> a - b; "*" -> a * b; "/" -> a / b
                else -> return@run "运算符仅支持 + - * /"
            }
            "z₁ = $a\nz₂ = $b\n\n结果 = $r\n|结果| = ${fmtNum(r.modulus())}\n" +
                "辐角 = ${fmtNum(r.argument())} rad\n共轭 = ${r.conjugate()}"
            }
        )

        MultiFieldTool(
            title = "矩阵 / 线性方程组", subtitle = "矩阵用 1,2;3,4 格式；右端向量 b 用逗号分隔",
            labels = listOf("矩阵 A", "向量 b（可留空）"),
            defaults = listOf("2,1;1,3", "5,10"),
            onRun = run@ { v ->
            val A = Matrix.parse(v[0]) ?: return@run "矩阵解析失败，示例：1,2;3,4"
            val sb = StringBuilder()
            sb.append("A =\n$A\n\n")
            if (A.isSquare()) sb.append("det(A) = ${fmtNum(A.determinant())}\n")
            sb.append("rank(A) = ${A.rank()}\n")
            if (A.isSquare()) {
                sb.append("tr(A) = ${fmtNum(A.trace())}\n")
                sb.append("A⁻¹ =\n${A.inverse()?.toString() ?: "奇异矩阵，不可逆"}\n")
            }
            sb.append("Aᵀ =\n${A.transpose()}\n")
            val bTxt = v[1].trim()
            if (bTxt.isNotEmpty()) {
                val b = bTxt.split(Regex("[\\s,]+")).filter { it.isNotEmpty() }.map { it.toDouble() }.toDoubleArray()
                val x = A.solve(b)
                sb.append("\nAx = b 解：\n")
                sb.append(if (x == null) "无解或奇异矩阵" else x.joinToString("\n") { fmtNum(it) })
            }
            sb.toString()
            }
        )

        MultiFieldTool(
            title = "微积分数值工具", subtitle = "复用表达式引擎（支持 x、sin、ln、^、隐式乘如 2x）",
            labels = listOf("表达式 f(x)", "求导点 x", "积分下限 a", "积分上限 b", "求根区间 [l,r]"),
            defaults = listOf("x^2", "3", "0", "3.141592653589793", "0,2"),
            onRun = run@ { v ->
            val expr = v[0].trim()
            val x = v[1].trim().toDouble()
            val a = v[2].trim().toDouble(); val b = v[3].trim().toDouble()
            val lr = v[4].split(",").map { it.trim().toDouble() }
            require(lr.size == 2) { "求根区间格式应为 l,r" }
            val sb = StringBuilder()
            sb.append("f(x) = $expr\n\n")
            sb.append("f(${fmtNum(x)}) = ${fmtNum(MathEvaluator(expr).evaluateAt(x))}\n")
            sb.append("f′(x) = ${fmtNum(Calculus.derivative(expr, x))}\n")
            sb.append("f″(x) = ${fmtNum(Calculus.secondDerivative(expr, x))}\n")
            val (k, c) = Calculus.tangent(expr, x)
            sb.append("切线：y = ${fmtNum(k)}x ${if (c >= 0) "+" else "-"} ${fmtNum(abs(c))}\n")
            sb.append("∫[$a,$b] f(x)dx = ${fmtNum(Calculus.integral(expr, a, b))}\n")
            val root = Calculus.bisect(expr, lr[0], lr[1])
            sb.append("二分法零点：${root?.let { fmtNum(it) } ?: "区间端点未异号"}\n")
            val ex = Calculus.extrema(expr, a, b)
            sb.append("极值粗扫：${if (ex.isEmpty()) "无" else ex.joinToString("; ") { "(${fmtNum(it.first)}, ${fmtNum(it.second)})" }}")
            sb.toString()
            }
        )

        MultiFieldTool(
            title = "数论与组合", subtitle = "填整数 n、k、模 m；质因数分解与组合数自动给出",
            labels = listOf("整数 n", "整数 k", "模 m"),
            defaults = listOf("360", "3", "1000"),
            onRun = run@ { v ->
            val n = v[0].trim().toLong(); val k = v[1].trim().toInt(); val m = v[2].trim().toLong()
            "n = $n\n质因数分解：${NumberTheory.factorText(n)}\n" +
                "是否素数：${NumberTheory.isPrime(n)}\n" +
                "gcd(n, k) = ${NumberTheory.gcd(n, k.toLong())}\n" +
                "lcm(n, k) = ${NumberTheory.lcm(n, k.toLong())}\n" +
                "C(n,k) = ${NumberTheory.comb(n.toInt(), k)}\n" +
                "P(n,k) = ${NumberTheory.perm(n.toInt(), k)}\n" +
                "n^k mod m = ${NumberTheory.modPow(n, k.toLong(), m)}"
            }
        )

        MultiFieldTool(
            title = "统计与线性回归", subtitle = "点集格式：1,2 3,4 5,6 或 1,2;3,4;5,6",
            labels = listOf("点集 (x,y 空格/分号分隔)"),
            defaults = listOf("0,1 1,3 2,5 3,7"),
            onRun = run@ { v ->
            val pts = Statistics.parsePoints(v[0]) ?: return@run "点集解析失败，示例：0,1 1,3 2,5"
            val xs = pts.map { it.first }; val ys = pts.map { it.second }
            val (slope, intercept) = Statistics.linearRegression(pts)
            "点数：${pts.size}\n" +
                "x̄ = ${fmtNum(Statistics.mean(xs))}    ȳ = ${fmtNum(Statistics.mean(ys))}\n" +
                "σ²(x) = ${fmtNum(Statistics.variance(xs))}    σ(x) = ${fmtNum(Statistics.stdDev(xs))}\n" +
                "回归：y = ${fmtNum(slope)}x ${if (intercept >= 0) "+" else "-"} ${fmtNum(abs(intercept))}\n" +
                "相关系数 r = ${fmtNum(Statistics.correlation(pts))}"
            }
        )
    }
}

// ================= 化学 =================
@Composable
private fun ChemLabScreen() {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp)
    ) {
        Text("CHEM LAB / 化学实验室", color = NeonCyan, fontFamily = FontFamily.Monospace,
            fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 6.dp))

        MultiFieldTool(
            title = "摩尔质量与定量", subtitle = "复用配平器解析器，支持 Ca(OH)2 等嵌套括号",
            labels = listOf("化学式", "样品质量 m (g，可留空)"),
            defaults = listOf("Ca(OH)2", "74.092"),
            onRun = run@ { v ->
            val f = v[0].trim()
            val M = ChemQuant.molarMass(f)
            val sb = StringBuilder()
            sb.append("$f  摩尔质量 M = ${fmtNum(M, 6)} g/mol\n\n")
            sb.append("元素组成 / 质量分数：\n")
            ChemQuant.massPercent(f).forEach {
                sb.append("  ${it.element} ×${it.count}   ${fmtNum(it.massFraction, 5)}%\n")
            }
            val m = v[1].trim().toDoubleOrNull()
            if (m != null) {
                val n = ChemQuant.massToMoles(m, f)
                sb.append("\n质量 m = ${fmtNum(m)} g\n")
                sb.append("物质的量 n = ${fmtNum(n)} mol\n")
                sb.append("粒子数 N = ${fmtNum(ChemQuant.molesToParticles(n))}\n")
                sb.append("标况气体体积 = ${fmtNum(ChemQuant.molesToGasVolumeSTP(n))} L\n")
                sb.append("反算质量 = ${fmtNum(ChemQuant.molesToMass(n, f))} g")
            }
            sb.toString()
            }
        )

        MultiFieldTool(
            title = "限量试剂与产率", subtitle = "示例 2H2+O2→2H2O：系数 2,1；投料 4,3；产物系数 2",
            labels = listOf("反应物系数 (逗号)", "各反应物投料 mol (逗号)", "反应物化学式 (逗号)",
                "产物系数", "产物化学式", "产率 %"),
            defaults = listOf("2,1", "4,3", "H2,O2", "2", "H2O", "85"),
            onRun = run@ { v ->
            fun nums(s: String) = s.split(",").map { it.trim() }
            val coefs = nums(v[0]).map { it.toInt() }
            val feeds = nums(v[1]).map { it.toDouble() }
            val formulas = nums(v[2])
            val pc = v[3].trim().toInt()
            val pf = v[4].trim()
            val y = v[5].trim().toDoubleOrNull() ?: 100.0
            val r = ChemQuant.limiting(coefs, feeds, formulas, pc, pf, y)
                ?: return@run "系数与投料数量需一致"
            "反应进度 ξ = ${fmtNum(r.extent)} mol\n" +
                "限量试剂：${r.limitingFormula}（第 ${r.limitingIndex + 1} 种）\n" +
                "理论产量：${fmtNum(r.theoreticalMoles)} mol = ${fmtNum(r.theoreticalMassG)} g\n" +
                "实际产量 @${fmtNum(y)}% = ${fmtNum(r.actualMassG)} g\n" +
                "产物摩尔质量 M($pf) = ${fmtNum(ChemQuant.molarMass(pf), 6)} g/mol"
            }
        )

        MultiFieldTool(
            title = "溶液 · 浓度 · pH", subtitle = "稀释 C₁V₁=C₂V₂；弱酸近似 √(Ka·C)；pH↔[H⁺]",
            labels = listOf("C₁ (mol/L)", "V₁", "V₂（求 C₂）", "质量分数 w (0~1，可留空)",
                "密度 g/mL", "弱酸 Ka", "弱酸浓度 C", "pH 或 [H⁺]"),
            defaults = listOf("0.5", "0.25", "1", "", "1.0", "1.8e-5", "0.1", "3"),
            onRun = run@ { v ->
            fun d(i: Int) = v[i].trim().toDoubleOrNull()
            val sb = StringBuilder()
            val c1 = d(0); val v1 = d(1); val v2 = d(2)
            if (c1 != null && v1 != null && v2 != null)
                sb.append("稀释 C₂ = ${fmtNum(ChemQuant.dilute(c1, v1, v2))} mol/L\n")
            val w = d(3); val rho = d(4)
            if (w != null && rho != null)
                sb.append("质量分数 → c = ${fmtNum(ChemQuant.molarityFromMassFraction(w, rho, "H2O"))} mol/L (示例溶质按 H2O 计)\n")
            val ka = d(5); val ca = d(6)
            if (ka != null && ca != null) {
                sb.append("弱酸 [H⁺] ≈ ${fmtNum(ChemQuant.weakAcidH(ka, ca))} mol/L，pH ≈ ${fmtNum(ChemQuant.weakAcidPh(ka, ca), 5)}\n")
                sb.append("近似适用条件 C/Ka≥400：${ChemQuant.weakAcidValid(ka, ca)}\n")
            }
            val raw = v[7].trim().toDoubleOrNull()
            if (raw != null) {
                val h = if (raw <= 14 && raw >= 0) ChemQuant.hFromPh(raw) else raw
                sb.append("pH = ${fmtNum(ChemQuant.pH(h), 5)}   pOH = ${fmtNum(ChemQuant.pOH(ChemQuant.pH(h)), 5)}\n")
                sb.append("[H⁺] = ${fmtNum(h)} mol/L   [OH⁻] = ${fmtNum(ChemConstants.KW / h)} mol/L")
            }
            sb.toString()
            }
        )

        MultiFieldTool(
            title = "理想气体 PV = nRT", subtitle = "恰好留空一项作为未知量；P 用 Pa、V 用 L、T 用 K",
            labels = listOf("P (Pa)", "V (L)", "n (mol)", "T (K)"),
            defaults = listOf("101325", "22.414", "1", ""),
            onRun = run@ { v ->
            val keys = listOf("P", "V", "n", "T")
            val known = mutableMapOf<String, Double>()
            val blanks = mutableListOf<String>()
            keys.forEachIndexed { i, key ->
                val t = v[i].trim()
                if (t.isEmpty()) blanks += key
                else t.toDoubleOrNull()?.let { known[key] = it }
                    ?: return@run "第 ${i + 1} 项不是数字"
            }
            if (blanks.size != 1) return@run "请恰好留空 1 项作为未知量"
            val x = ChemQuant.idealGas(known, blanks[0])
            if (x == null) return@run "无解或缺少必要量"
            "PV = nRT  (R = ${ChemConstants.R})\n\n${blanks[0]} = ${fmtNum(x)}\n\n" +
                "校验：P·V(m³) = ${fmtNum((known["P"] ?: x) * (known["V"] ?: x) / 1000.0)}  " +
                "nRT = ${fmtNum((known["n"] ?: x) * ChemConstants.R * (known["T"] ?: x))}"
            }
        )

        MultiFieldTool(
            title = "元素查询与氧化数", subtitle = "输入元素符号（如 Fe）或化学式（如 KMnO4）",
            labels = listOf("元素符号或化学式"),
            defaults = listOf("KMnO4"),
            onRun = run@ { v ->
            val s = v[0].trim()
            val info = AtomicData.info(s)
            if (info != null) {
                "元素：$s  ${info.nameCn}\n原子序数 Z = ${info.number}\n" +
                    "相对原子质量 = ${info.weight}\n\n" +
                    "离线周期表已收录 ${AtomicData.all.size} 种元素（1~92）"
            } else {
                "化学式：$s\n氧化数（简化规则）：\n${Oxidation.describe(s)}\n\n" +
                    "摩尔质量 M = ${fmtNum(ChemQuant.molarMass(s), 6)} g/mol"
            }
            }
        )
    }
}

// ================= 物理 =================
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PhysicsLabScreen() {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp)
    ) {
        Text("PHYSICS LAB / 物理实验室", color = NeonCyan, fontFamily = FontFamily.Monospace,
            fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 6.dp))
        Text("共 ${PhysicsFormulas.all.size} 个公式，任意留空一项即可反解",
            color = TextPrimary.copy(alpha = 0.6f), fontFamily = FontFamily.Monospace,
            fontSize = 11.sp, modifier = Modifier.padding(bottom = 8.dp))

        FormulaSolverCard()
        UnitConverterCard()
        ConstantsCard()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FormulaSolverCard() {
    var group by remember { mutableStateOf(PhysicsFormulas.groupOrder.first()) }
    var spec by remember { mutableStateOf(PhysicsFormulas.byGroup(group).first()) }
    var specMenu by remember { mutableStateOf(false) }
    var values by remember(spec.id) { mutableStateOf(List(spec.fields.size) { "" }) }
    var result by remember { mutableStateOf("选择公式，填好其余量，留空一项 → 计算") }

    LabCard("公式求解器", "先选分类与公式，每个量都可作未知") {
        Row(Modifier.horizontalScroll(rememberScrollState())) {
            PhysicsFormulas.groupOrder.forEach { g ->
                Box(
                    Modifier
                        .padding(end = 6.dp)
                        .background(
                            if (g == group) NeonCyan.copy(alpha = 0.25f) else BgDark,
                            RoundedCornerShape(6.dp)
                        )
                        .clickable {
                            group = g
                            spec = PhysicsFormulas.byGroup(g).first()
                            specMenu = false
                        }
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                ) { Text(g, color = if (g == group) NeonCyan else TextPrimary, fontFamily = FontFamily.Monospace, fontSize = 12.sp) }
            }
        }
        Spacer(Modifier.height(10.dp))

        Box(Modifier.fillMaxWidth().background(BgDark, RoundedCornerShape(8.dp)).clickable { specMenu = true }.padding(12.dp)) {
            Text("▾  ${spec.title}", color = NeonCyan, fontFamily = FontFamily.Monospace, fontSize = 13.sp)
            DropdownMenu(expanded = specMenu, onDismissRequest = { specMenu = false }) {
                PhysicsFormulas.byGroup(group).forEach { s ->
                    DropdownMenuItem(
                        text = { Text(s.title, fontFamily = FontFamily.Monospace, fontSize = 12.sp) },
                        onClick = { spec = s; specMenu = false; result = "已切换：${s.expr}" }
                    )
                }
            }
        }
        Text(spec.expr, color = TextPrimary, fontFamily = FontFamily.Monospace,
            fontSize = 13.sp, modifier = Modifier.padding(vertical = 8.dp))
        if (spec.note.isNotEmpty())
            Text(spec.note, color = TextPrimary.copy(alpha = 0.55f), fontFamily = FontFamily.Monospace,
                fontSize = 11.sp, modifier = Modifier.padding(bottom = 6.dp))

        spec.fields.forEachIndexed { i, f ->
            OutlinedTextField(
                value = values[i],
                onValueChange = { v -> values = values.toMutableList().also { it[i] = v } },
                label = { Text("${f.label}  ${if (f.unit.isEmpty()) "" else "(${f.unit})"}", fontSize = 11.sp, fontFamily = FontFamily.Monospace) },
                placeholder = { Text("留空 = 求这个量", fontSize = 11.sp) },
                textStyle = LocalTextStyle.current.copy(fontFamily = FontFamily.Monospace, fontSize = 13.sp),
                singleLine = true, colors = labFieldColors(),
                modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)
            )
        }
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = {
                val known = mutableMapOf<String, Double>()
                val blanks = mutableListOf<String>()
                var bad = false
                spec.fields.forEachIndexed { i, f ->
                    val t = values[i].trim()
                    if (t.isEmpty()) blanks += f.key
                    else {
                        val d = t.toDoubleOrNull()
                        if (d == null) bad = true else known[f.key] = d
                    }
                }
                result = when {
                    bad -> "存在非数字输入，请检查"
                    blanks.size != 1 -> "请恰好留空 1 项作为未知量（当前留空 ${blanks.size} 项）"
                    else -> {
                        val x = PhysicsFormulas.solve(spec, known, blanks[0])
                        if (x == null) "无解 / 超出定义域（检查输入是否为负或触发奇点）"
                        else {
                            val f = spec.fields.first { it.key == blanks[0] }
                            "${spec.expr}\n\n${f.label} = ${fmtNum(x)} ${f.unit}\n\n" +
                                known.entries.joinToString("\n") { (k, v) ->
                                    "${spec.fields.first { it.key == k }.label} = ${fmtNum(v)}"
                                }
                        }
                    }
                }
            },
            colors = ButtonDefaults.buttonColors(containerColor = NeonPink.copy(alpha = 0.25f)),
            shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()
        ) { Text("求解", color = NeonPink, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace) }
        Spacer(Modifier.height(8.dp))
        ResultBox(result)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun UnitConverterCard() {
    val groupNames = UnitConverter.groups.keys.toList() + "温度"
    var group by remember { mutableStateOf("长度") }
    var from by remember { mutableStateOf("m") }
    var to by remember { mutableStateOf("km") }
    var value by remember { mutableStateOf("1") }
    var result by remember { mutableStateOf("等待计算…") }
    var menuFrom by remember { mutableStateOf(false) }
    var menuTo by remember { mutableStateOf(false) }
    var menuGroup by remember { mutableStateOf(false) }

    LaunchedEffect(group) {
        val units = if (group == "温度") listOf("℃", "℉", "K") else UnitConverter.unitsOf(group)
        from = units.first(); to = units.getOrElse(1) { units.first() }
    }
    val units = if (group == "温度") listOf("℃", "℉", "K") else UnitConverter.unitsOf(group)

    LabCard("单位换算", "选择物理量、源单位与目标单位") {
        Box(Modifier.fillMaxWidth().background(BgDark, RoundedCornerShape(8.dp)).clickable { menuGroup = true }.padding(12.dp)) {
            Text("▾  类别：$group", color = NeonCyan, fontFamily = FontFamily.Monospace, fontSize = 13.sp)
            DropdownMenu(expanded = menuGroup, onDismissRequest = { menuGroup = false }) {
                groupNames.forEach { g ->
                    DropdownMenuItem(text = { Text(g, fontFamily = FontFamily.Monospace, fontSize = 12.sp) },
                        onClick = { group = g; menuGroup = false })
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = value, onValueChange = { value = it },
            label = { Text("数值", fontSize = 11.sp) }, singleLine = true, colors = labFieldColors(),
            textStyle = LocalTextStyle.current.copy(fontFamily = FontFamily.Monospace, fontSize = 13.sp),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(true, false).forEach { isFrom ->
                Box(
                    Modifier.weight(1f).background(BgDark, RoundedCornerShape(8.dp))
                        .clickable { if (isFrom) menuFrom = true else menuTo = true }
                        .padding(12.dp), contentAlignment = Alignment.Center
                ) {
                    Text(if (isFrom) "从 $from" else "到 $to", color = TextPrimary,
                        fontFamily = FontFamily.Monospace, fontSize = 13.sp)
                    DropdownMenu(expanded = if (isFrom) menuFrom else menuTo,
                        onDismissRequest = { if (isFrom) menuFrom = false else menuTo = false }) {
                        units.forEach { u ->
                            DropdownMenuItem(text = { Text(u, fontFamily = FontFamily.Monospace, fontSize = 12.sp) },
                                onClick = { if (isFrom) { from = u; menuFrom = false } else { to = u; menuTo = false } })
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = {
                val v = value.trim().toDoubleOrNull()
                if (v == null) result = "请输入数字"
                else {
                    val r = if (group == "温度") UnitConverter.convertTemperature(v, from, to)
                    else UnitConverter.convert(v, group, from, to)
                    result = if (r == null) "单位组合无效" else "${fmtNum(v)} $from = ${fmtNum(r)} $to"
                }
            },
            colors = ButtonDefaults.buttonColors(containerColor = NeonCyan.copy(alpha = 0.2f)),
            shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()
        ) { Text("换算", color = NeonCyan, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold) }
        Spacer(Modifier.height(8.dp))
        ResultBox(result)
    }
}

@Composable
private fun ConstantsCard() {
    LabCard("物理常量表（离线）", "SI 单位，全部内置，无网络请求") {
        PhysConstants.table.forEach { (name, value, unit) ->
            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(name, color = TextPrimary, fontFamily = FontFamily.Monospace, fontSize = 11.sp, modifier = Modifier.weight(1f))
                Text("$value $unit", color = NeonCyan, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
            }
        }
    }
}
