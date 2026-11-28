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
        colors = CardDefaults.cardColors(containerColor = CardBg),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth().padding(vertical = 7.dp)
    ) {
        Column(Modifier.padding(16.dp)) {
            ScienceText(title, color = Brand, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            if (subtitle.isNotEmpty()) {
                ScienceText(subtitle, color = InkSoft, fontSize = 12.sp,
                    lineHeight = 17.sp, modifier = Modifier.padding(top = 5.dp))
            }
            Spacer(Modifier.height(14.dp))
            content()
        }
    }
}

@Composable
private fun ResultBox(text: String) {
    Box(
        Modifier.fillMaxWidth()
            .background(PageBg, RoundedCornerShape(10.dp))
            .padding(14.dp)
    ) {
        ScienceText(text, color = Accent, fontSize = 13.sp, lineHeight = 20.sp)
    }
}

@Composable
private fun labFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = Brand, unfocusedBorderColor = Hairline,
    focusedLabelColor = Brand, unfocusedLabelColor = InkSoft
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
            visualTransformation = ChemicalVisualTransformation,
                value = values[i],
                onValueChange = { v -> values = values.toMutableList().also { it[i] = v } },
                label = { ScienceText(label, fontSize = 11.sp, fontFamily = FontFamily.Default) },
                textStyle = LocalTextStyle.current.copy(fontFamily = FontFamily.Default, fontSize = 13.sp),
                singleLine = true, colors = labFieldColors(),
                modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)
            )
        }
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = {
                result = try { onRun(values) } catch (e: Exception) { "输入有误：${e.message ?: "格式不正确"}" }
            },
            colors = ButtonDefaults.buttonColors(containerColor = Brand.copy(alpha = 0.12f)),
            shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()
        ) { ScienceText("计算", color = Brand, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Default) }
        Spacer(Modifier.height(8.dp))
        ResultBox(result)
    }
}

// ================= 数学 =================
@Composable
fun MathLabScreen() {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp)
    ) {
        ScienceText("数学实验室", color = Brand, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        ScienceText("复数 · 矩阵与方程组 · 微积分 · 数论 · 统计回归",
            color = InkSoft, fontSize = 12.sp,
            modifier = Modifier.padding(top = 4.dp, bottom = 12.dp))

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

        MultiFieldTool(
            title = "向量运算", subtitle = "二维或三维，逗号分隔；支持点积、叉积、夹角与投影",
            labels = listOf("向量 a（如 1,2,3）", "向量 b（如 4,5,6）"),
            defaults = listOf("1,2,3", "4,5,6"),
            onRun = { v ->
                val a = VectorOps.parse(v[0]); val b = VectorOps.parse(v[1])
                if (a == null || b == null || a.size != b.size) "解析失败：请填 2 或 3 个数，且两向量维度一致"
                else {
                    val sb = StringBuilder()
                    sb.append("a = (${VectorOps.describe(a)})   b = (${VectorOps.describe(b)})\n")
                    sb.append("模 |a| = ${fmtNum(VectorOps.norm(a))}，|b| = ${fmtNum(VectorOps.norm(b))}\n")
                    sb.append("点积 a·b = ${fmtNum(VectorOps.dot(a, b))}\n")
                    sb.append("夹角 = ${fmtNum(VectorOps.angleDeg(a, b), 5)}°\n")
                    sb.append("a 在 b 方向的投影 = ${fmtNum(VectorOps.projection(a, b))}\n")
                    sb.append("a 的单位向量 = (${VectorOps.describe(VectorOps.unit(a))})\n")
                    if (a.size == 3) sb.append("叉积 a×b = (${VectorOps.describe(VectorOps.cross(a, b))})")
                    else sb.append("（二维向量无三维叉积，可补一个 0 变成三维）")
                    sb.toString()
                }
            }
        )

        MultiFieldTool(
            title = "概率分布", subtitle = "二项 / 泊松 / 正态；含累积概率与区间概率",
            labels = listOf("试验次数 n", "成功次数 k", "成功概率 p", "泊松 λ", "正态 μ", "正态 σ", "区间 [a,b]"),
            defaults = listOf("10", "3", "0.5", "2", "0", "1", "-1,1"),
            onRun = { v ->
                val n = v[0].trim().toInt(); val k = v[1].trim().toInt(); val p = v[2].trim().toDouble()
                val lam = v[3].trim().toDouble(); val mu = v[4].trim().toDouble(); val sg = v[5].trim().toDouble()
                val ab = v[6].split(",").map { it.trim().toDouble() }
                "二项 P(X=$k) = ${fmtNum(Probability.binomialPmf(n, k, p), 6)}\n" +
                    "二项 P(X≤$k) = ${fmtNum(Probability.binomialCdf(n, k, p), 6)}\n" +
                    "泊松 P(X=$k) = ${fmtNum(Probability.poissonPmf(lam, k), 6)}\n" +
                    "正态密度 f($k) = ${fmtNum(Probability.normalPdf(k.toDouble(), mu, sg), 6)}\n" +
                    "正态 P(X≤$k) = ${fmtNum(Probability.normalCdf(k.toDouble(), mu, sg), 6)}\n" +
                    "正态 P(${fmtNum(ab[0])}≤X≤${fmtNum(ab[1])}) = ${fmtNum(Probability.normalBetween(ab[0], ab[1], mu, sg), 6)}"
            }
        )

        MultiFieldTool(
            title = "数列与级数", subtitle = "等差 / 等比 / 斐波那契 / Σ 数值求和 / 部分和收敛观察",
            labels = listOf("首项 a₁", "公差 d / 公比 q", "项数 n", "求和表达式（含 n）"),
            defaults = listOf("1", "2", "10", "1/n^2"),
            onRun = { v ->
                val a1 = v[0].trim().toDouble(); val dq = v[1].trim().toDouble(); val n = v[2].trim().toInt()
                val expr = v[3].trim()
                val sb = StringBuilder()
                sb.append("等差第 n 项 = ${fmtNum(Sequences.arithmeticTerm(a1, dq, n))}\n")
                sb.append("等差前 n 项和 = ${fmtNum(Sequences.arithmeticSum(a1, dq, n))}\n")
                sb.append("等比第 n 项 = ${fmtNum(Sequences.geometricTerm(a1, dq, n))}\n")
                sb.append("等比前 n 项和 = ${fmtNum(Sequences.geometricSum(a1, dq, n))}\n")
                sb.append("等比无穷和 = ${Sequences.geometricInfiniteSum(a1, dq)?.let { fmtNum(it) } ?: "不收敛（|q|≥1）"}\n")
                sb.append("斐波那契第 n 项 = ${Sequences.fibonacci(n)}\n")
                sb.append("Σ $expr (1..n) = ${fmtNum(Sequences.sigma(expr, 1, n), 8)}\n")
                sb.append("部分和前 5 项：${Sequences.partialSums(expr, 1, 5).joinToString(", ") { fmtNum(it, 5) }}")
                sb.toString()
            }
        )

        MultiFieldTool(
            title = "数值方法", subtitle = "梯形 / 辛普森积分对比、插值、割线法求根、差分表",
            labels = listOf("表达式 f(x)", "积分下限 a", "积分上限 b", "插值两点 x1,y1,x2,y2", "求根初值 x0,x1"),
            defaults = listOf("sin(x)", "0", "3.141592653589793", "0,0,1,1", "0,2"),
            onRun = { v ->
                val expr = v[0].trim(); val a = v[1].trim().toDouble(); val b = v[2].trim().toDouble()
                val ip = v[3].split(",").map { it.trim().toDouble() }
                val rt = v[4].split(",").map { it.trim().toDouble() }
                val sb = StringBuilder()
                sb.append("梯形法 ∫ = ${fmtNum(Numerical.trapezoid(expr, a, b), 8)}\n")
                sb.append("辛普森 ∫ = ${fmtNum(Calculus.integral(expr, a, b), 8)}\n")
                sb.append("插值 f(0.5) = ${fmtNum(Numerical.interpolate(ip[0], ip[1], ip[2], ip[3], 0.5))}\n")
                sb.append("割线法零点 = ${Numerical.secant("x^2-2", rt[0], rt[1])?.let { fmtNum(it, 8) } ?: "未收敛"}\n")
                sb.append("多项式 1+2x+3x² @2 = ${fmtNum(Numerical.poly(listOf(1.0, 2.0, 3.0), 2.0))}\n")
                sb.append("差分表(1,4,9,16)：${Numerical.differences(listOf(1.0,4.0,9.0,16.0), 2).joinToString(" | ") { it.joinToString(",") { x -> fmtNum(x) } }}")
                sb.toString()
            }
        )

        LabCard("本页符号注解", "国际通用符号保留，附中文名与含义") {
            SymbolNotes.keyboard.take(5).forEach { n ->
                ScienceText("· ${SymbolNotes.oneLine(n)}", color = Ink, fontSize = 11.sp, lineHeight = 17.sp,
                    modifier = Modifier.padding(vertical = 2.dp))
            }
            ScienceText("· ${SymbolNotes.oneLine(SymbolNotes.common.first { it.symbol == "Σ" })}",
                color = Ink, fontSize = 11.sp, lineHeight = 17.sp, modifier = Modifier.padding(vertical = 2.dp))
            ScienceText("· ${SymbolNotes.oneLine(SymbolNotes.common.first { it.symbol == "σ" })}",
                color = Ink, fontSize = 11.sp, lineHeight = 17.sp, modifier = Modifier.padding(vertical = 2.dp))
        }

    }
}

// ================= 化学 =================
@Composable
fun ChemLabScreen() {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp)
    ) {
        ScienceText("化学实验室", color = Brand, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        ScienceText("离线周期表 · 摩尔质量 · 限量试剂 · 溶液酸碱 · 氧化数",
            color = InkSoft, fontSize = 12.sp,
            modifier = Modifier.padding(top = 4.dp, bottom = 12.dp))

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

        MultiFieldTool(
            title = "电化学 · 能斯特与电解", subtitle = "电池电动势、反应商修正、法拉第析出质量、平衡常数",
            labels = listOf("标准电动势 E° (V)", "转移电子数 n", "反应商 Q", "电流 I (A)", "通电时间 (s)", "摩尔质量 M (g/mol)", "价数 z"),
            defaults = listOf("1.10", "2", "0.01", "2", "1800", "63.546", "2"),
            onRun = { v ->
                val e0 = v[0].trim().toDouble(); val n = v[1].trim().toInt(); val q = v[2].trim().toDouble()
                val cur = v[3].trim().toDouble(); val ts = v[4].trim().toDouble()
                val M = v[5].trim().toDouble(); val z = v[6].trim().toInt()
                "能斯特 E = ${fmtNum(Electrochem.nernst(e0, n, q), 6)} V\n" +
                    "25℃ 简式 E = ${fmtNum(Electrochem.nernst25(e0, n, q), 6)} V\n" +
                    "通过电荷 Q = ${fmtNum(cur * ts)} C\n" +
                    "电子物质的量 n(e⁻) = ${fmtNum(Electrochem.electronMoles(cur, ts))} mol\n" +
                    "析出质量 m = ${fmtNum(Electrochem.electrolysisMass(M, cur, ts, z))} g\n" +
                    "由 E° 反推平衡常数 K = ${fmtNum(Electrochem.equilibriumConstant(e0, n), 6)}"
            }
        )

        MultiFieldTool(
            title = "热化学 · 反应焓与盖斯定律", subtitle = "内置常见物质标准生成焓表（kJ/mol），离线可用",
            labels = listOf("反应物（化学式:系数，逗号分隔）", "生成物（化学式:系数，逗号分隔）", "反应进度 mol", "水的质量 kg"),
            defaults = listOf("CH4:1,O2:2", "CO2:1,H2O:2", "1", "5"),
            onRun = { v ->
                fun parseSide(s: String): Map<String, Int> =
                    s.split(",").mapNotNull { it.trim().split(":").takeIf { p -> p.size == 2 }?.let { p -> p[0].trim() to p[1].trim().toInt() } }.toMap()
                val r = parseSide(v[0]); val pp = parseSide(v[1])
                val dh = ThermoChem.reactionEnthalpy(r, pp)
                if (dh == null) "生成焓表里缺少某个物质；已收录：${ThermoChem.formationEnthalpy.keys.joinToString("、")}"
                else {
                    val n = v[2].trim().toDouble(); val mw = v[3].trim().toDouble()
                    val q = ScienceBridge.molarEnergyToJoules(abs(dh), n)
                    "反应焓 ΔH = ${fmtNum(dh)} kJ（负值放热）\n" +
                        "${fmtNum(n)} mol 反应放热 Q = ${fmtNum(q)} J = ${fmtNum(q / 1000.0)} kJ\n" +
                        "可令 ${fmtNum(mw)} kg 水升温 ${fmtNum(ThermoChem.temperatureRise(dh, n, PhysConstants.cWater, mw))} ℃\n" +
                        "盖斯定律示例：两步焓相加 = ${fmtNum(ThermoChem.hess(listOf(dh to 1.0, -100.0 to 2.0)))} kJ"
                }
            }
        )

        MultiFieldTool(
            title = "电离平衡 · 缓冲与溶度积", subtitle = "精确弱酸解、缓冲 pH、电离度、Kp/Kc、Ksp 与沉淀判断",
            labels = listOf("Ka", "弱酸浓度 C (mol/L)", "pKa", "共轭碱浓度 (mol/L)", "Ksp", "离子积 Q"),
            defaults = listOf("1.8e-5", "0.1", "4.76", "0.1", "1.8e-10", "1e-8"),
            onRun = { v ->
                val ka = v[0].trim().toDouble(); val c = v[1].trim().toDouble()
                val pka = v[2].trim().toDouble(); val cb = v[3].trim().toDouble()
                val ksp = v[4].trim().toDouble(); val q = v[5].trim().toDouble()
                "一元弱酸精确 [H⁺] = ${fmtNum(Equilibrium.weakAcidExactH(ka, c))} mol/L\n" +
                    "精确 pH = ${fmtNum(Equilibrium.weakAcidExactPh(ka, c), 5)}（近似 ${fmtNum(ChemQuant.weakAcidPh(ka, c), 5)}）\n" +
                    "电离度 α = ${fmtNum(Equilibrium.dissociationDegree(ka, c), 6)}\n" +
                    "缓冲液 pH = ${fmtNum(Equilibrium.bufferPh(pka, cb, c), 5)}\n" +
                    "Kb = Ka 的共轭 = ${fmtNum(Equilibrium.kbFromKa(ka))}\n" +
                    "Kp(Δn=1) = ${fmtNum(Equilibrium.kpFromKc(ka, 1), 6)}\n" +
                    "AB 型溶解度 s = ${fmtNum(Equilibrium.solubilityAB(ksp))} mol/L；AB₂ 型 s = ${fmtNum(Equilibrium.solubilityAB2(ksp))} mol/L\n" +
                    "${Equilibrium.precipitation(q, ksp)}"
            }
        )

        LabCard("本页符号注解", "化学通用符号的中文释义") {
            listOf("pH", "Ka / Kb", "Ksp", "ΔH", "M", "n", "α").forEach { sym ->
                val note = SymbolNotes.common.firstOrNull { it.symbol == sym }
                if (note != null) ScienceText("· ${SymbolNotes.oneLine(note)}", color = Ink, fontSize = 11.sp,
                    lineHeight = 17.sp, modifier = Modifier.padding(vertical = 2.dp))
            }
        }

    }
}

// ================= 物理 =================
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhysicsLabScreen() {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp)
    ) {
        ScienceText("物理实验室", color = Brand, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        ScienceText("48 个公式任意留空一项即可反解 · 补充转动/流体/交流/近代物理 · 单位换算 · 常量表",
            color = InkSoft, fontSize = 12.sp,
            modifier = Modifier.padding(top = 4.dp, bottom = 12.dp))

        FormulaSolverCard()
        UnitConverterCard()
        ConstantsCard()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FormulaSolverCard() {
    val allGroups = PhysicsFormulas.groupOrder + ExtraFormulas.groupOrder
    var group by remember { mutableStateOf(allGroups.first()) }
    var spec by remember { mutableStateOf((PhysicsFormulas.byGroup(group) + ExtraFormulas.byGroup(group)).first()) }
    var specMenu by remember { mutableStateOf(false) }
    var values by remember(spec.id) { mutableStateOf(List(spec.fields.size) { "" }) }
    var result by remember { mutableStateOf("选择公式，填好其余量，留空一项 → 计算") }

    LabCard("公式求解器", "10 个分类共 48 个公式，每个量都可作未知；下方附符号中文注解") {
        Row(Modifier.horizontalScroll(rememberScrollState())) {
            allGroups.forEach { g ->
                Box(
                    Modifier
                        .padding(end = 6.dp)
                        .background(
                            if (g == group) Brand.copy(alpha = 0.12f) else PageBg,
                            RoundedCornerShape(6.dp)
                        )
                        .clickable {
                            group = g
                            spec = (PhysicsFormulas.byGroup(g) + ExtraFormulas.byGroup(g)).first()
                            specMenu = false
                        }
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                ) { ScienceText(g, color = if (g == group) Brand else Ink, fontFamily = FontFamily.Default, fontSize = 12.sp) }
            }
        }
        Spacer(Modifier.height(10.dp))

        Box(Modifier.fillMaxWidth().background(PageBg, RoundedCornerShape(8.dp)).clickable { specMenu = true }.padding(12.dp)) {
            ScienceText("▾  ${spec.title}", color = Brand, fontFamily = FontFamily.Default, fontSize = 13.sp)
            DropdownMenu(expanded = specMenu, onDismissRequest = { specMenu = false }) {
                (PhysicsFormulas.byGroup(group) + ExtraFormulas.byGroup(group)).forEach { s ->
                    DropdownMenuItem(
                        text = { ScienceText(s.title, fontFamily = FontFamily.Default, fontSize = 12.sp) },
                        onClick = { spec = s; specMenu = false; result = "已切换：${s.expr}" }
                    )
                }
            }
        }
        ScienceText(spec.expr, color = Ink, fontFamily = FontFamily.Default,
            fontSize = 13.sp, modifier = Modifier.padding(vertical = 8.dp))
        if (spec.note.isNotEmpty())
            ScienceText(spec.note, color = InkSoft, fontFamily = FontFamily.Default,
                fontSize = 11.sp, modifier = Modifier.padding(bottom = 6.dp))

        var showNotes by remember(spec.id) { mutableStateOf(false) }
        Box(Modifier.fillMaxWidth().background(PageBg, RoundedCornerShape(8.dp))
            .clickable { showNotes = !showNotes }.padding(10.dp)) {
            ScienceText(if (showNotes) "收起符号注解" else "展开 ${spec.fields.size} 个符号的中文注解",
                color = Brand, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
        if (showNotes) {
            val remark = SymbolNotes.formulaRemark(spec.id)
            if (remark.isNotEmpty()) ScienceText("适用条件：$remark", color = InkSoft, fontSize = 11.sp,
                lineHeight = 16.sp, modifier = Modifier.padding(top = 6.dp))
            spec.fields.forEach { f ->
                ScienceText("· ${SymbolNotes.oneLine(SymbolNotes.noteForField(spec, f))}",
                    color = Ink, fontSize = 11.sp, lineHeight = 16.sp,
                    modifier = Modifier.padding(top = 4.dp))
            }
        }

        spec.fields.forEachIndexed { i, f ->
            OutlinedTextField(
            visualTransformation = ChemicalVisualTransformation,
                value = values[i],
                onValueChange = { v -> values = values.toMutableList().also { it[i] = v } },
                label = { ScienceText("${f.label}  ${if (f.unit.isEmpty()) "" else "(${f.unit})"}", fontSize = 11.sp, fontFamily = FontFamily.Default) },
                placeholder = { ScienceText("留空 = 求这个量", fontSize = 11.sp) },
                textStyle = LocalTextStyle.current.copy(fontFamily = FontFamily.Default, fontSize = 13.sp),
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
                            "在其余量取下列值时，${f.label}约为 ${fmtNum(x)} ${f.unit}。\n\n" +
                                "${spec.expr}\n\n" +
                                known.entries.joinToString("\n") { (k, v) ->
                                    "${spec.fields.first { it.key == k }.label} = ${fmtNum(v)}"
                                }
                        }
                    }
                }
            },
            colors = ButtonDefaults.buttonColors(containerColor = Accent.copy(alpha = 0.12f)),
            shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()
        ) { ScienceText("求解", color = Accent, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Default) }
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
        Box(Modifier.fillMaxWidth().background(PageBg, RoundedCornerShape(8.dp)).clickable { menuGroup = true }.padding(12.dp)) {
            ScienceText("▾  类别：$group", color = Brand, fontFamily = FontFamily.Default, fontSize = 13.sp)
            DropdownMenu(expanded = menuGroup, onDismissRequest = { menuGroup = false }) {
                groupNames.forEach { g ->
                    DropdownMenuItem(text = { ScienceText(g, fontFamily = FontFamily.Default, fontSize = 12.sp) },
                        onClick = { group = g; menuGroup = false })
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            visualTransformation = ChemicalVisualTransformation,
            value = value, onValueChange = { value = it },
            label = { ScienceText("数值", fontSize = 11.sp) }, singleLine = true, colors = labFieldColors(),
            textStyle = LocalTextStyle.current.copy(fontFamily = FontFamily.Default, fontSize = 13.sp),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(true, false).forEach { isFrom ->
                Box(
                    Modifier.weight(1f).background(PageBg, RoundedCornerShape(8.dp))
                        .clickable { if (isFrom) menuFrom = true else menuTo = true }
                        .padding(12.dp), contentAlignment = Alignment.Center
                ) {
                    ScienceText(if (isFrom) "从 $from" else "到 $to", color = Ink,
                        fontFamily = FontFamily.Default, fontSize = 13.sp)
                    DropdownMenu(expanded = if (isFrom) menuFrom else menuTo,
                        onDismissRequest = { if (isFrom) menuFrom = false else menuTo = false }) {
                        units.forEach { u ->
                            DropdownMenuItem(text = { ScienceText(u, fontFamily = FontFamily.Default, fontSize = 12.sp) },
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
            colors = ButtonDefaults.buttonColors(containerColor = Brand.copy(alpha = 0.12f)),
            shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()
        ) { ScienceText("换算", color = Brand, fontFamily = FontFamily.Default, fontWeight = FontWeight.Bold) }
        Spacer(Modifier.height(8.dp))
        ResultBox(result)
    }
}

@Composable
private fun ConstantsCard() {
    LabCard("物理常量表（离线）", "SI 单位，全部内置，无网络请求") {
        PhysConstants.table.forEach { (name, value, unit) ->
            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                ScienceText(name, color = Ink, fontFamily = FontFamily.Default, fontSize = 11.sp, modifier = Modifier.weight(1f))
                ScienceText("$value $unit", color = Brand, fontFamily = FontFamily.Default, fontSize = 11.sp)
            }
        }
    }
}
