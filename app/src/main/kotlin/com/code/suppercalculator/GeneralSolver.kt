package com.code.suppercalculator

import kotlin.math.*

/**
 * v2.3 通用求解引擎
 *
 * 目标：解题台不再只认 7 个固定模板，而是把「任何能列成代数方程 / 能映射到内置公式 /
 * 能做数值计算的数理化题」都接住。分三层：
 *
 *  1) 自由列式：用户直接写方程组（每行一个，支持任意个未知量），自动高斯消元 / 数值求根；
 *  2) 自动列式：中文应用题按题型族自动列方程（鸡兔同笼、和差、相遇追及、工程、混合…）；
 *  3) 公式路由：关键词命中 48 个物理公式、化学计量、单位换算、算式与函数工具。
 *
 * 边界（界面里也写明）：能解的是「可列式 / 可套公式 / 可数值计算」的题；
 * 纯几何证明、需要教材以外专用数据、或需要长链条推理论证的竞赛题不在范围内。
 */

// ============================================================
// 一、多变量表达式求值器（供方程组使用）
// ============================================================

private val FUNCTION_NAMES = setOf(
    "sin", "cos", "tan", "asin", "acos", "atan", "sqrt", "abs", "ln", "log",
    "exp", "sinh", "cosh", "tanh", "cbrt", "floor", "ceil", "round", "sign"
)
private val BUILTIN_CONSTANTS = mapOf(
    "pi" to PI, "PI" to PI, "e" to E, "tau" to 2 * PI, "phi" to (1 + sqrt(5.0)) / 2
)

private sealed class Tok {
    data class Num(val v: Double) : Tok()
    data class Id(val s: String) : Tok()
    data class Op(val c: Char) : Tok()
}

private fun tokenize(raw: String): List<Tok> {
    val out = mutableListOf<Tok>()
    var i = 0
    // 中文等非 ASCII 字符统一忽略；.5 这类写法补成 0.5，避免解析器踩空
    val s = raw.trim().replace(" ", "").replace("×", "*").replace("÷", "/")
        .replace("−", "-").replace("（", "(").replace("）", ")").replace("，", ",")
        .replace(Regex("""(?<!\d)\.(\d)"""), "0.$1")
    while (i < s.length) {
        val c = s[i]
        when {
            c.isDigit() -> {
                val m = Regex("""\d+(?:\.\d+)?(?:[eE][+-]?\d+)?""").find(s.substring(i)) ?: break
                out += Tok.Num(m.value.toDouble())
                i += m.value.length
            }
            (c in 'a'..'z') || (c in 'A'..'Z') -> {
                val m = Regex("""[a-zA-Z][a-zA-Z0-9_]*""").find(s.substring(i)) ?: break
                out += Tok.Id(m.value)
                i += m.value.length
            }
            c in "+-*/^()," -> { out += Tok.Op(c); i++ }
            else -> i++   // 忽略中文、单位等无法识别的字符，交给上层处理
        }
    }
    // 插入隐式乘：prev ∈ {Num, Id(非函数), ')'} 且 next ∈ {Num, Id, '('}
    val withMul = mutableListOf<Tok>()
    for (idx in out.indices) {
        val cur = out[idx]
        if (idx > 0) {
            val prev = out[idx - 1]
            val prevStarts = when (prev) {
                is Tok.Num -> true
                is Tok.Id -> prev.s !in FUNCTION_NAMES && prev.s !in BUILTIN_CONSTANTS
                is Tok.Op -> prev.c == ')'
            }
            val curStarts = when (cur) {
                is Tok.Num -> true
                is Tok.Id -> true
                is Tok.Op -> cur.c == '('
            }
            if (prevStarts && curStarts) withMul += Tok.Op('*')
        }
        withMul += cur
    }
    return withMul
}

/** 支持 + - * / ^、括号、隐式乘、单/多字母变量、常用函数与常量 */
class MultiVarEvaluator(private val expression: String) {
    private val toks = tokenize(expression)
    private var p = 0

    fun eval(vars: Map<String, Double> = emptyMap()): Double {
        p = 0
        val v = parseAdd(vars)
        return v
    }

    private fun peek(): Tok? = if (p < toks.size) toks[p] else null
    private fun take(): Tok = toks[p++]
    private fun isOp(c: Char): Boolean = peek() is Tok.Op && (peek() as Tok.Op).c == c

    private fun parseAdd(vars: Map<String, Double>): Double {
        var acc = parseMul(vars)
        while (true) {
            when {
                isOp('+') -> { p++; acc += parseMul(vars) }
                isOp('-') -> { p++; acc -= parseMul(vars) }
                else -> return acc
            }
        }
    }

    private fun parseMul(vars: Map<String, Double>): Double {
        var acc = parseUnary(vars)
        while (true) {
            when {
                isOp('*') -> { p++; acc *= parseUnary(vars) }
                isOp('/') -> { p++; val d = parseUnary(vars); if (abs(d) < 1e-15) return Double.NaN; acc /= d }
                else -> return acc
            }
        }
    }

    private fun parseUnary(vars: Map<String, Double>): Double {
        if (isOp('-')) { p++; return -parseUnary(vars) }
        if (isOp('+')) { p++; return parseUnary(vars) }
        return parsePower(vars)
    }

    private fun parsePower(vars: Map<String, Double>): Double {
        val base = parsePrimary(vars)
        if (isOp('^')) { p++; return base.pow(parseUnary(vars)) }   // 右结合
        return base
    }

    private fun parsePrimary(vars: Map<String, Double>): Double {
        if (p >= toks.size) return Double.NaN
        val t = take()
        return when (t) {
            is Tok.Num -> t.v
            is Tok.Id -> {
                if (isOp('(')) {
                    p++
                    val arg = parseAdd(vars)
                    if (isOp(',')) p++   // 只取第一个参数
                    if (isOp(')')) p++
                    applyFunc(t.s, arg)
                } else {
                    vars[t.s] ?: BUILTIN_CONSTANTS[t.s] ?: Double.NaN
                }
            }
            is Tok.Op -> {
                if (t.c == '(') {
                    val v = parseAdd(vars)
                    if (isOp(')')) p++
                    v
                } else Double.NaN
            }
        }
    }

    private fun applyFunc(name: String, x: Double): Double = when (name.lowercase()) {
        "sin" -> sin(x); "cos" -> cos(x); "tan" -> tan(x)
        "asin" -> asin(x.coerceIn(-1.0, 1.0)); "acos" -> acos(x.coerceIn(-1.0, 1.0)); "atan" -> atan(x)
        "sqrt" -> if (x < 0) Double.NaN else sqrt(x)
        "cbrt" -> cbrt(x); "abs" -> abs(x)
        "ln" -> if (x <= 0) Double.NaN else ln(x)
        "log" -> if (x <= 0) Double.NaN else log10(x)
        "exp" -> exp(x)
        "sinh" -> sinh(x); "cosh" -> cosh(x); "tanh" -> tanh(x)
        "floor" -> floor(x); "ceil" -> ceil(x); "round" -> round(x); "sign" -> sign(x)
        else -> Double.NaN
    }

    companion object {
        /** 抽取表达式里出现的变量名（排除函数名与常量名） */
        fun variablesOf(expr: String): List<String> = tokenize(expr)
            .filterIsInstance<Tok.Id>()
            .map { it.s }
            .filter { it !in FUNCTION_NAMES && it !in BUILTIN_CONSTANTS }
            .distinct()
    }
}

// ============================================================
// 二、结果结构
// ============================================================

/** 一道题里的某一个子问题：题干问句 → 答案 → 简短依据 */
data class SubAnswer(val question: String, val answer: String, val basis: String = "")

data class GeneralOutcome(
    val family: String,
    val title: String,
    val steps: List<SolveStep>,
    val conclusion: String,
    val equations: List<String> = emptyList(),
    val tip: String = "",
    /** 多问题目（如「生成 CO2 多少克？同时生成 CaCl2 多少克？收集到多少升？」）逐问作答 */
    val questions: List<SubAnswer> = emptyList()
)

private fun gs(subject: String, title: String, formula: String,
               substitution: String, result: String, explain: String) =
    SolveStep(subject, title, formula, substitution, result, explain)

// ============================================================
// 三、方程组求解（自由列式核心）
// ============================================================

object EquationSystemSolver {

    /** 任意 m×n 线性系统，用正规方程 + 部分主元高斯消元求最小二乘解 */
    private fun leastSquares(A: Array<DoubleArray>, b: DoubleArray, n: Int): DoubleArray? {
        val ata = Array(n) { DoubleArray(n) }
        val atb = DoubleArray(n)
        for (r in A.indices) {
            for (i in 0 until n) {
                atb[i] += A[r][i] * b[r]
                for (j in 0 until n) ata[i][j] += A[r][i] * A[r][j]
            }
        }
        // 增广矩阵
        val m = Array(n) { DoubleArray(n + 1) { k -> if (k < n) ata[it][k] else atb[it] } }
        for (col in 0 until n) {
            var pivot = col
            for (r in col + 1 until n) if (abs(m[r][col]) > abs(m[pivot][col])) pivot = r
            if (abs(m[pivot][col]) < 1e-12) return null
            val tmp = m[col]; m[col] = m[pivot]; m[pivot] = tmp
            for (r in col + 1 until n) {
                val f = m[r][col] / m[col][col]
                if (f == 0.0) continue
                for (k in col until n + 1) m[r][k] -= f * m[col][k]
            }
        }
        val x = DoubleArray(n)
        for (r in n - 1 downTo 0) {
            var s = m[r][n]
            for (k in r + 1 until n) s -= m[r][k] * x[k]
            x[r] = s / m[r][r]
        }
        return x
    }

    /**
     * 解方程组。每行形如 "x+y=20"、"2x+4y=56"、"x^2-5x+6=0"。
     * 允许多行或分号分隔；自动收集变量，线性走高斯消元，非线性单变量走扫描+二分。
     */
    fun solve(raw: String): GeneralOutcome {
        val lines = raw.split(Regex("""[\n;；]+"""))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        if (lines.isEmpty()) return GeneralOutcome("方程组", "空输入", steps = listOf(
            gs("数学", "没有读到方程", "—", "请输入至少一行方程", "无方程", "每行一个方程，例如 x+y=20 与 2x+4y=56。")),
            conclusion = "没有读到可求解的方程。")

        val residuals = mutableListOf<String>()
        val c0 = mutableListOf<Double>()
        val varSet = linkedSetOf<String>()
        val evaluators = mutableListOf<MultiVarEvaluator>()

        for (line in lines) {
            val parts = line.split("=")
            if (parts.size != 2) {
                return GeneralOutcome("方程组", "格式有误", steps = listOf(
                    gs("数学", "方程格式有误", "每行需含一个 =", "「$line」无法拆成左右两边", "解析失败",
                        "请写成 x+y=20 这种形式；纯算式可直接输入不带等号的表达式。")),
                    conclusion = "方程「$line」格式不正确。")
            }
            val expr = "(${parts[0]})-(${parts[1]})"
            evaluators += MultiVarEvaluator(expr)
            varSet += MultiVarEvaluator.variablesOf(expr)
            residuals += line
        }

        val vars = varSet.toList()
        if (vars.isEmpty()) {
            // 纯数值恒等式校验
            val ok = evaluators.all { abs(it.eval(emptyMap())) < 1e-6 }
            return GeneralOutcome("算式", "数值等式校验", equations = lines,
                steps = listOf(gs("数学", "计算两边", "左边 − 右边", lines.joinToString("；"), "差值接近 0",
                    "没有未知量，直接比较等式两边数值。")),
                conclusion = if (ok) "等式成立。" else "等式不成立。")
        }

        // 构造每个方程的线性近似：f(v) ≈ c0 + Σ a_j v_j
        val n = vars.size
        val A = Array(evaluators.size) { DoubleArray(n) }
        val b = DoubleArray(evaluators.size)
        var allLinear = true

        for (i in evaluators.indices) {
            val ev = evaluators[i]
            val zero = ev.eval(vars.associateWith { 0.0 })
            if (zero.isNaN() || zero.isInfinite()) allLinear = false
            b[i] = -zero
            for (j in 0 until n) {
                val probe = vars.associateWith { k -> if (k == vars[j]) 1.0 else 0.0 }
                val v = ev.eval(probe)
                A[i][j] = v - zero
                if (v.isNaN() || v.isInfinite()) allLinear = false
            }
            // 随机点验证线性
            if (allLinear) {
                val test = vars.associateWith { 2.3 }
                val actual = ev.eval(test)
                val predicted = zero + (0 until n).sumOfCompat { j -> A[i][j] * 2.3 }
                if (actual.isNaN() || abs(actual - predicted) > 1e-6 * (1 + abs(actual))) allLinear = false
            }
        }

        val equationsBlock = lines.joinToString("\n")

        if (allLinear) {
            val x = leastSquares(A, b, n)
            if (x == null) {
                return GeneralOutcome("方程组", "方程组无唯一解", equations = lines, steps = listOf(
                    gs("数学", "识别未知量", "未知量：${vars.joinToString("、")}", "共 ${vars.size} 个未知量、${lines.size} 个方程", "系数矩阵奇异",
                        "方程之间可能线性相关或条件不足，请补充一个独立方程。")),
                    conclusion = "这组方程没有唯一解（可能条件不足或方程重复）。")
            }
            val sol = vars.indices.associate { vars[it] to x[it] }
            val checks = evaluators.mapIndexed { i, ev ->
                val r = ev.eval(sol)
                "方程${i + 1} 残差 = ${fmtNum(r, 10)}"
            }
            val maxResidual = evaluators.maxOfCompat { ev -> abs(ev.eval(sol)) }
            val solutionText = vars.indices.joinToString("，") { j -> "${vars[j]} = ${fmtNum(x[j])}" }
            val steps = mutableListOf<SolveStep>()
            steps += gs("数学", "列出方程", equationsBlock, "共 ${lines.size} 行", "${lines.size} 个方程",
                "每行一个方程，等号两边整体相减后作为 f(v)=0 处理。")
            steps += gs("数学", "识别未知量", "未知量：${vars.joinToString("、")}", "自动扫描所有变量字母", "共 ${vars.size} 个",
                "变量名可以是 x、y、z、a、b、v0、theta 等；函数名与 pi、e 不会误判。")
            steps += gs("数学", "构造线性系数", "f(v) ≈ c₀ + Σ aⱼvⱼ", "用单位向量探针求各列系数", "系数矩阵 ${lines.size}×${n}",
                "把每个未知量依次设为 1、其余为 0，差值即为该列系数；再用随机点验证确实是线性的。")
            steps += gs("数学", "高斯消元", "AᵀA·v = Aᵀb（正规方程）", "部分主元消元", solutionText,
                "超定或欠定方程也能给出最小二乘解，并代回原方程检查残差。")
            steps += gs("数学", "代回校验", "f(v) = 0", checks.joinToString("；"),
                if (maxResidual < 1e-6) "全部通过" else "存在残差（最小二乘近似）",
                "残差接近 0 说明解满足所有方程；残差较大时说明题目条件彼此矛盾。")
            return GeneralOutcome(
                family = "线性方程组", title = "解 ${vars.size} 元方程组",
                equations = lines, steps = steps,
                conclusion = buildConclusion(vars, x, maxResidual),
                tip = if (maxResidual >= 1e-6) "方程条件可能不完全自洽，上面是最小二乘近似解。" else ""
            )
        }

        // 非线性：仅单变量时扫描 + 二分求根
        if (n == 1) {
            val v = vars[0]
            val ev = evaluators.first()
            val roots = mutableListOf<Double>()
            var prevX = -50.0
            var prevF = ev.eval(mapOf(v to prevX))
            var k = 1
            while (k <= 2000 && roots.size < 8) {
                val curX = -50.0 + k * 0.05
                val curF = ev.eval(mapOf(v to curX))
                if (curF.isFinite() && abs(curF) < 1e-9) {
                    // 根恰好落在扫描网格点上（如 x=2、x=3），直接收录
                    if (roots.none { abs(it - curX) < 1e-6 }) roots += curX
                } else if (prevF.isFinite() && curF.isFinite() && prevF * curF < 0) {
                    var lo = prevX; var hi = curX; var flo = prevF
                    repeat(80) {
                        val mid = (lo + hi) / 2
                        val fm = ev.eval(mapOf(v to mid))
                        if (flo * fm <= 0) hi = mid else { lo = mid; flo = fm }
                    }
                    val root = (lo + hi) / 2
                    if (roots.none { abs(it - root) < 1e-6 }) roots += root
                }
                prevX = curX; prevF = curF; k++
            }
            if (roots.isEmpty()) {
                return GeneralOutcome("方程", "数值求根", equations = lines,
                    steps = listOf(gs("数学", "扫描变号区间", "f(x) = 左边 − 右边", "在 −50~50 上以 0.05 步长扫描", "未发现实根",
                        "可能无实数解、根在区间外，或式子在该区间有奇点。")),
                    conclusion = "在 −50 到 50 的范围内没有找到实数根，可缩小范围或改写方程。")
            }
            val rootText = roots.joinToString("、") { "$v = ${fmtNum(it)}" }
            return GeneralOutcome("非线性方程", "求 $v 的实根", equations = lines,
                steps = listOf(
                    gs("数学", "移项", "f($v) = 左边 − 右边", lines.first(), "化为 f($v)=0", "把等式两边整体相减，统一成求零点。"),
                    gs("数学", "扫描 + 二分", "变号区间内必有根", "步长 0.05 扫描 −50~50，再二分 80 次", rootText,
                        "这是数值解法，适用于无法因式分解的高次、指数、三角混合方程。")
                ),
                conclusion = "方程的实数解为 $rootText。")
        }

        return GeneralOutcome("方程组", "非线性多元方程组", equations = lines,
            steps = listOf(gs("数学", "识别题型", "非线性多元", "未知量：${vars.joinToString("、")}", "暂不能直接求解",
                "多元非线性方程组需要迭代初值；可改用「数学 → 数值方法」里的割线法，或把其中几个量当已知数代入。")),
            conclusion = "这是一组非线性多元方程，当前建议：固定部分变量后逐个求解。")
    }

    private fun buildConclusion(vars: List<String>, x: DoubleArray, residual: Double): String {
        val core = vars.indices.joinToString("，") { j -> "${vars[j]} = ${fmtNum(x[j])}" }
        return "解得 $core。" + if (residual >= 1e-6) "（方程间存在矛盾，为最小二乘近似）" else "（已代回全部方程校验）"
    }
}

// 避免 sumOf / maxOf 在不同 Kotlin 版本上的重载歧义
private inline fun <T> Iterable<T>.maxOfCompat(sel: (T) -> Double): Double {
    var best = Double.NEGATIVE_INFINITY
    for (e in this) { val v = sel(e); if (v > best) best = v }
    return if (best == Double.NEGATIVE_INFINITY) 0.0 else best
}
private inline fun IntRange.sumOfCompat(sel: (Int) -> Double): Double {
    var s = 0.0
    for (e in this) s += sel(e)
    return s
}

// ============================================================
// 三·补 数据标注剥离 + 二元混合物（化学计量）自动列式
// ============================================================

/**
 * 题目里常写「（C=12，O=16）」这类原子量标注，它们含 "=" 但并不是方程。
 * 旧版只要看见 "=" 就把整段中文交给方程组解析器，于是
 * 「CO 和 CO2 混合气…（C=12，O=16）」被判成「方程 / 等式 → 格式有误」。
 * 这里把标注先摘出来：既修复路由，也把题目给的原子量交给化学计量复用。
 */
/** 化学方程式（如 C2H6 + O2 = CO2 + H2O）判定 */
private fun looksLikeReaction(t: String): Boolean {
    if (!t.contains("=")) return false
    val sides = t.split("=")
    if (sides.size != 2) return false
    val chemToken = Regex("""[A-Z][a-z]?\d*""")
    return chemToken.containsMatchIn(sides[0]) && chemToken.containsMatchIn(sides[1]) &&
        (sides[0].contains("+") || sides[1].contains("+") || t.contains("反应"))
}

private val DATA_ANNOTATION = Regex(
    """(?<![A-Za-z0-9_])([A-Z][a-z]?|[a-zA-Z])\s*=\s*(\d+(?:\.\d+)?)(?![A-Za-z0-9_.])"""
)

private fun stripDataAnnotations(raw: String): Pair<String, Map<String, Double>> {
    // 只在「含中文叙述」时剥离，纯方程组/纯算式不受影响
    if (!Regex("""[一-龥]""").containsMatchIn(raw)) return raw to emptyMap()
    val ann = linkedMapOf<String, Double>()
    var cleaned = raw
    val listChars = listOf('(', '（', ',', '，', '、', ';', '；', ' ', ')', '）', '。', '?', '？')
    for (m in DATA_ANNOTATION.findAll(raw).toList().asReversed()) {
        val before = raw.getOrNull(m.range.first - 1)
        val after = raw.getOrNull(m.range.last + 1)
        // 只剥离位于括号/逗号列举里的数据标注，不碰 x=5 这种真方程
        if ((before != null && before in listChars) || (after != null && after in listChars)) {
            ann[m.groupValues[1]] = m.groupValues[2].toDouble()
            cleaned = cleaned.removeRange(m.range)
        }
    }
    return cleaned to ann
}

/**
 * 判断输入是否「真的像方程 / 方程组」：剥离数据标注后仍有等号，
 * 且每一行都恰好能拆成左右两段。供求解路由与界面「分析解析」共用同一套判据。
 */
fun looksLikeEquationInput(raw: String): Boolean {
    if (!raw.contains("=")) return false
    if (raw.contains("配平") || looksLikeReaction(raw)) return false
    val (clean, _) = stripDataAnnotations(raw)
    if (!clean.contains("=")) return false
    val lines = clean.split(Regex("""[\n;；]+""")).map { it.trim() }.filter { it.isNotEmpty() }
    if (lines.isEmpty()) return false
    return lines.all { line ->
        val parts = line.split("=")
        parts.size == 2 && parts[0].isNotBlank() && parts[1].isNotBlank()
    }
}

private val MIXTURE_KEYWORDS = listOf(
    "混合气", "混合物", "混合气体", "两种气体", "平均摩尔质量",
    "各多少 mol", "各多少摩尔", "各为多少", "两者各", "两气体"
)

private fun plainNum(v: Double): String =
    if (abs(v - v.toLong()) < 1e-9) v.toLong().toString()
    else v.toString().trimEnd('0').trimEnd('.')

/** 用题目给的原子量（缺省则取内置离线周期表）算摩尔质量 */
private fun molarWithAnnotations(formula: String, ann: Map<String, Double>): Double? {
    val comp = try { ChemQuant.composition(formula) } catch (e: Exception) { return null }
    if (comp.isEmpty()) return null
    var sum = 0.0
    for ((e, cnt) in comp) {
        val ar = ann[e] ?: AtomicData.weights[e] ?: return null
        sum += ar * cnt
    }
    return if (sum > 0) sum else null
}

/**
 * 二元混合物 / 混合气：已知总物质的量 n 与总质量 m，求两组分各多少 mol。
 * 列式：x + y = n（物质的量守恒）；M₁x + M₂y = m（质量守恒）。
 */
private fun solveMixture(t: String, ann: Map<String, Double>): GeneralOutcome? {
    val hit = MIXTURE_KEYWORDS.any { t.contains(it) } ||
        (t.contains("总质量") && t.contains("mol") && t.contains("求"))
    if (!hit) return null

    val nTotal = Regex("""(?:共|总量|合计|一共|共为)\s*(\d+(?:\.\d+)?)\s*mol""")
        .find(t)?.groupValues?.get(1)?.toDoubleOrNull()
        ?: Regex("""(\d+(?:\.\d+)?)\s*mol""").find(t)?.groupValues?.get(1)?.toDoubleOrNull()
        ?: return null
    val mTotal = Regex("""(?:总质量|质量为|合计质量)\s*(\d+(?:\.\d+)?)\s*g""")
        .find(t)?.groupValues?.get(1)?.toDoubleOrNull()
        ?: Regex("""(\d+(?:\.\d+)?)\s*g""").find(t)?.groupValues?.get(1)?.toDoubleOrNull()
        ?: return null
    if (nTotal <= 0 || mTotal <= 0) return null

    val formulas = Regex("""[A-Z][a-zA-Z0-9()]*""").findAll(t)
        .map { it.value }
        .filter { it.length >= 2 && it !in ann && it !in setOf("Mol", "mol") }
        .distinct().take(2).toList()
    if (formulas.size < 2) return null

    val m1 = molarWithAnnotations(formulas[0], ann) ?: return null
    val m2 = molarWithAnnotations(formulas[1], ann) ?: return null
    if (abs(m1 - m2) < 1e-9) return null

    val eqs = listOf("x+y=${plainNum(nTotal)}", "${plainNum(m1)}x+${plainNum(m2)}y=${plainNum(mTotal)}")

    // 解析解：x = (M₂·n − m)/(M₂ − M₁)，y = n − x
    val x = (m2 * nTotal - mTotal) / (m2 - m1)
    val y = nTotal - x
    val avg = mTotal / nTotal
    val feasible = x >= -1e-9 && y >= -1e-9 && avg >= minOf(m1, m2) - 1e-9 && avg <= maxOf(m1, m2) + 1e-9

    val arText = if (ann.isEmpty()) "内置离线周期表（1~92 号元素）"
    else "题目给出的 " + ann.entries.joinToString("、") { "Aᵣ(${it.key})=${plainNum(it.value)}" }

    val steps = listOf(
        gs("化学", "识别组分与题目数据", "混合气由两种物质组成",
            "总物质的量 ${plainNum(nTotal)} mol、总质量 ${plainNum(mTotal)} g；组分为 ${formulas[0]} 与 ${formulas[1]}",
            "求两者各自的物质的量", "括号里的「C=12，O=16」是题目给的原子量标注，不是方程，不参与方程组解析。"),
        gs("化学", "计算两组分摩尔质量", "M = Σ Aᵣ·原子个数",
            "按$arText 计算", "M(${formulas[0]}) = ${plainNum(m1)} g/mol，M(${formulas[1]}) = ${plainNum(m2)} g/mol",
            "题目给了原子量就优先用题目值，结果与教材一致；否则用内置元素表。"),
        gs("化学", "物质的量守恒", eqs[0],
            "设 ${formulas[0]} 为 x mol、${formulas[1]} 为 y mol，两者之和等于总量",
            "x + y = ${plainNum(nTotal)}", "第一条约束。"),
        gs("化学", "质量守恒", eqs[1],
            "质量 = 摩尔质量 × 物质的量，两者相加等于总质量",
            "${plainNum(m1)}x + ${plainNum(m2)}y = ${plainNum(mTotal)}", "第二条约束，与第一条联立。"),
        gs("数学", "解二元一次方程组", "代入消元：x = (M₂·n − m)/(M₂ − M₁)",
            "(${plainNum(m2)}×${plainNum(nTotal)} − ${plainNum(mTotal)}) / (${plainNum(m2)} − ${plainNum(m1)})",
            "x = ${fmtNum(x)}，y = ${fmtNum(y)}", "也可用十字交叉法：混合气平均摩尔质量 m/n = ${plainNum(avg)} g/mol。"),
        gs("数学", "代回校验", "n₁+n₂=n；M₁n₁+M₂n₂=m",
            "${fmtNum(x)} + ${fmtNum(y)} = ${plainNum(nTotal)}；${plainNum(m1)}×${fmtNum(x)} + ${plainNum(m2)}×${fmtNum(y)} = ${fmtNum(m1 * x + m2 * y)} g",
            if (feasible) "两条守恒都成立" else "数据不自洽",
            if (feasible) "平均摩尔质量 ${plainNum(avg)} g/mol 介于 ${plainNum(m1)} 与 ${plainNum(m2)} 之间，说明两种组分都存在。"
            else "解出负值或平均摩尔质量超出范围，说明题目给的总质量与总物质的量互相矛盾。")
    )

    val conclusion = if (feasible)
        "这 ${plainNum(nTotal)} mol 混合气中，${formulas[0]} 约为 ${fmtNum(x)} mol，${formulas[1]} 约为 ${fmtNum(y)} mol；平均摩尔质量为 ${plainNum(avg)} g/mol。"
    else
        "按题目数据解出 ${formulas[0]} ${fmtNum(x)} mol、${formulas[1]} ${fmtNum(y)} mol，出现不合理值：总质量应介于 ${fmtNum(minOf(m1, m2) * nTotal)} g 与 ${fmtNum(maxOf(m1, m2) * nTotal)} g 之间。"

    return GeneralOutcome("应用题·混合物", "二元混合物 / 混合气组成",
        equations = eqs, steps = steps, conclusion = conclusion,
        tip = "列式依据：物质的量守恒 + 质量守恒；题目给的原子量会覆盖内置周期表。")
}

// ============================================================
// 三·补 化学计量多问题（一道题里同时问几个量，逐个作答）
// ============================================================

private val SUBSCRIPTS = mapOf(
    '₀' to '0', '₁' to '1', '₂' to '2', '₃' to '3', '₄' to '4',
    '₅' to '5', '₆' to '6', '₇' to '7', '₈' to '8', '₉' to '9'
)

/** 题干里常写 CO₂ / CaCO₃ 这类下标字符，先归一化成 ASCII，化学式才能被解析 */
fun normalizeSubscripts(s: String): String {
    val sb = StringBuilder(s.length)
    for (c in s) sb.append(SUBSCRIPTS[c] ?: c)
    return sb.toString()
}

/** 按问号切出各个子问题；只保留真正在提问的分句 */
private fun splitQuestions(t: String): List<String> =
    t.split(Regex("""[？?\n；;]+"""))
        .map { it.trim() }
        .filter { it.length >= 4 && (it.contains("多少") || it.contains("几") || it.contains("求")) }

/**
 * 碳酸盐/石灰石与足量酸反应，题目一次问好几个量：
 * 「生成 CO2 多少克？同时生成 CaCl2 多少克？收集到多少升气体？」
 *
 * 旧版只有一条 conclusion，三个子问题只能出一个结果；这里按子问题逐条给答案，
 * 并由界面的「逐问解答」卡片分别展示。
 */
private fun solveReactionMulti(raw: String): GeneralOutcome? {
    val t = raw.trim()
    val qs = splitQuestions(t)
    if (qs.size < 2) return null
    val stoichHits = listOf(
        "石灰石", "大理石", "含量", "纯度", "杂质", "足量", "制取", "生成", "收集", "反应", "稀盐酸", "盐酸"
    ).count { t.contains(it) }
    if (stoichHits < 2) return null

    val sampleG = Regex("""(\d+(?:\.\d+)?)\s*g(?:\s*石灰石|\s*大理石|\s*样品)""")
        .find(t)?.groupValues?.get(1)?.toDoubleOrNull()
        ?: Regex("""(\d+(?:\.\d+)?)\s*g""").find(t)?.groupValues?.get(1)?.toDoubleOrNull()
        ?: return null
    val purity = Regex("""(\d+(?:\.\d+)?)\s*%""").find(t)?.groupValues?.get(1)?.toDoubleOrNull() ?: 100.0
    val density = Regex("""(\d+(?:\.\d+)?)\s*g\s*/\s*L""").find(t)?.groupValues?.get(1)?.toDoubleOrNull()
    if (sampleG <= 0 || purity <= 0) return null

    // 反应主体：碳酸盐；气体固定为 CO2；盐由题干里的化学式决定
    val chemTokens = Regex("""[A-Z][a-zA-Z0-9()]*""").findAll(t).map { it.value }.distinct().toList()
    val carbonate = chemTokens.firstOrNull {
        it.matches(Regex("""(Ca|Mg|Na2|K2|Ba|Zn)CO3"""))
    } ?: return null
    val cation = carbonate.removeSuffix("CO3")
    val saltRatio = if (cation.endsWith("2")) 2 else 1
    val salt = chemTokens.firstOrNull {
        it != carbonate && it != "CO2" && it.startsWith(cation.trimEnd('2')) && it.contains("Cl")
    } ?: when (cation) {
        "Ca" -> "CaCl2"; "Mg" -> "MgCl2"; "Ba" -> "BaCl2"; "Zn" -> "ZnCl2"
        "Na2" -> "NaCl"; "K2" -> "KCl"
        else -> return null
    }

    val mCarbonate = try { ChemQuant.molarMass(carbonate) } catch (e: Exception) { return null }
    val mCO2 = try { ChemQuant.molarMass("CO2") } catch (e: Exception) { return null }
    val mSalt = try { ChemQuant.molarMass(salt) } catch (e: Exception) { return null }
    if (mCarbonate <= 0 || mCO2 <= 0 || mSalt <= 0) return null

    val pureG = sampleG * purity / 100.0
    val nCarbonate = pureG / mCarbonate
    val nCO2 = nCarbonate
    val nSalt = nCarbonate * saltRatio
    val massCO2 = nCO2 * mCO2
    val massSalt = nSalt * mSalt
    val volumeCO2 = if (density != null && density > 0) massCO2 / density else null
    val densityText = density?.let { plainNum(it) } ?: "—"

    // 配平的反应式（系数 1 : 2 : 1 : 1 : 1，一价碳酸盐的盐系数为 2）
    val acidCoef = 2
    val saltCoef = saltRatio
    val equation = "$carbonate + ${acidCoef}HCl = ${if (saltCoef > 1) saltCoef else ""}$salt + H2O + CO2"

    // 逐问作答：按每个子问题里出现的化学式和「升 / 克」判定要哪个量
    fun answerFor(q: String): SubAnswer {
        val wantsVolume = q.contains("升") || q.contains(" L") || q.contains("体积") || q.contains("收集")
        val mentionsSalt = q.contains(salt) || q.contains(cation)
        return when {
            wantsVolume && volumeCO2 != null -> SubAnswer(
                q, "约 ${fmtNum(volumeCO2)} L CO₂",
                "V = m(CO₂) / ρ = ${fmtNum(massCO2)} g ÷ $densityText g/L；用题目给的实时密度，不用标况 22.4 L/mol。")
            mentionsSalt -> SubAnswer(
                q, "约 ${fmtNum(massSalt)} g $salt",
                "按方程式 n($salt) = $saltCoef × n($carbonate) = ${fmtNum(nSalt)} mol，乘 M($salt) = ${fmtNum(mSalt)} g/mol。")
            else -> SubAnswer(
                q, "约 ${fmtNum(massCO2)} g CO₂",
                "按方程式 n(CO₂) = n($carbonate) = ${fmtNum(nCO2)} mol，乘 M(CO₂) = ${fmtNum(mCO2)} g/mol。")
        }
    }
    val subAnswers = qs.map { answerFor(it) }

    val steps = listOf(
        gs("化学", "读懂题目并检查杂质", "只有能反应的部分参与计算",
            "样品 ${plainNum(sampleG)} g、$carbonate 含量 ${plainNum(purity)}%；杂质不反应也不溶解",
            "有效 $carbonate 质量 = ${fmtNum(pureG)} g",
            "题目明说杂质不参与反应，所以先按纯度折算，不能拿样品总质量直接算。"),
        gs("化学", "写出并配平方程式", equation,
            "碳酸盐 + 足量盐酸 → 盐 + 水 + 二氧化碳",
            "计量比 n($carbonate) : n(CO₂) : n($salt) = 1 : 1 : $saltCoef",
            "酸足量，碳酸盐是限量试剂；配平系数决定后面每一个产物的量。"),
        gs("化学", "由质量求物质的量", "n = m / M",
            "M($carbonate) = ${fmtNum(mCarbonate)} g/mol（内置离线周期表）",
            "n($carbonate) = ${fmtNum(nCarbonate)} mol",
            "摩尔质量把「可称量的克数」换成「可计量的 mol」，是化学计量的枢纽。"),
        gs("化学", "求 CO₂ 的质量", "m(CO₂) = n(CO₂)·M(CO₂)",
            "${fmtNum(nCO2)} × ${fmtNum(mCO2)}",
            "m(CO₂) = ${fmtNum(massCO2)} g", "这是第 1 问的答案。"),
        gs("化学", "求 $salt 的质量", "m($salt) = n($salt)·M($salt)",
            "${fmtNum(nSalt)} × ${fmtNum(mSalt)}",
            "m($salt) = ${fmtNum(massSalt)} g", "这是第 2 问的答案；注意盐的系数是 $saltCoef。"),
        gs("物理", "由密度换算气体体积", "V = m / ρ",
            if (density != null) "${fmtNum(massCO2)} g ÷ $densityText g/L" else "题目未给密度，跳过",
            if (volumeCO2 != null) "V(CO₂) = ${fmtNum(volumeCO2)} L" else "未计算",
            if (density != null) "用题目给定的密度 $densityText g/L；若改用标况摩尔体积会与题意不符。" else "未给密度时无法换算体积。")
    )

    val summary = buildString {
        append("共识别到 ${subAnswers.size} 个子问题，已逐问作答：")
        subAnswers.forEachIndexed { i, a -> append(" ${i + 1}. ${a.answer}；") }
    }.trimEnd('；') + "。"

    return GeneralOutcome(
        family = "化学·计量", title = "化学计量多问题（${subAnswers.size} 问）",
        equations = listOf(equation), steps = steps, conclusion = summary,
        questions = subAnswers,
        tip = "按题干问句逐条给答案；摩尔质量取自内置 1~92 号元素表，气体体积用题目给的密度换算。")
}

// ============================================================
// 四、中文应用题自动列式
// ============================================================

private data class WordRule(
    val family: String, val title: String, val keywords: List<String>,
    val build: (List<Double>) -> Pair<List<String>, String>   // 方程行 + 变量说明
)

private val WORD_RULES: List<WordRule> = listOf(
    WordRule("鸡兔同笼", "鸡兔同笼 / 头脚问题", listOf("鸡", "兔", "头", "脚", "笼")) { n ->
        val head = n.getOrElse(0) { 20.0 }; val feet = n.getOrElse(1) { 56.0 }
        listOf("x+y=$head", "2x+4y=$feet") to "x 为鸡的只数，y 为兔的只数；每只鸡 2 只脚、每只兔 4 只脚。"
    },
    WordRule("和差倍", "和差问题", listOf("和是", "和为", "相差", "差是", "两数", "两个数")) { n ->
        val sum = n.getOrElse(0) { 10.0 }; val diff = n.getOrElse(1) { 2.0 }
        listOf("x+y=$sum", "x-y=$diff") to "x 为较大的数，y 为较小的数。"
    },
    WordRule("行程", "相遇问题", listOf("相遇", "相向", "相距", "同时出发")) { n ->
        val s = n.getOrElse(0) { 100.0 }; val v1 = n.getOrElse(1) { 6.0 }; val v2 = n.getOrElse(2) { 4.0 }
        listOf("($v1+$v2)*t=$s") to "t 为相遇时间；相向而行时相对速度为两者速度之和。"
    },
    WordRule("行程", "追及问题", listOf("追上", "追及", "同向")) { n ->
        val s = n.getOrElse(0) { 100.0 }
        val v1 = n.getOrElse(1) { 8.0 }; val v2 = n.getOrElse(2) { 5.0 }
        val fast = max(v1, v2); val slow = min(v1, v2)
        listOf("($fast-$slow)*t=$s") to "t 为追及时间；同向时相对速度为两者速度之差，自动按大减小处理。"
    },
    WordRule("工程", "合作完工", listOf("合作", "一起做", "几天完成", "工程", "单独")) { n ->
        val a = n.getOrElse(0) { 10.0 }; val b = n.getOrElse(1) { 15.0 }
        listOf("(1/$a+1/$b)*t=1") to "t 为合作天数；把总工作量记为 1，效率分别为 1/a、1/b。"
    },
    WordRule("浓度", "溶液混合", listOf("混合", "兑", "配成", "浓度")) { n ->
        val c1 = n.getOrElse(0) { 10.0 }; val v1 = n.getOrElse(1) { 100.0 }
        val c2 = n.getOrElse(2) { 20.0 }; val v2 = n.getOrElse(3) { 200.0 }
        listOf("$c1*$v1+$c2*$v2=c*($v1+$v2)") to "c 为混合后的浓度（%）；按溶质守恒列式。"
    },
    WordRule("利润", "利润率", listOf("利润", "成本", "售价", "打折")) { n ->
        val cost = n.getOrElse(0) { 80.0 }; val price = n.getOrElse(1) { 100.0 }
        listOf("r=($price-$cost)/$cost") to "r 为利润率；也常用百分数表示。"
    },
    WordRule("几何", "勾股定理", listOf("勾股", "直角三角形", "斜边", "直角边")) { n ->
        val a = n.getOrElse(0) { 3.0 }; val b = n.getOrElse(1) { 4.0 }
        listOf("c=sqrt($a^2+$b^2)") to "c 为斜边（取正值）；a、b 为两条直角边。"
    },
    WordRule("几何", "圆面积", listOf("圆", "半径", "面积")) { n ->
        val r = n.getOrElse(0) { 5.0 }
        listOf("S=pi*$r^2") to "S 为圆面积，pi 为圆周率；半径用 r 表示。"
    },
    WordRule("几何", "三角形面积", listOf("三角形", "底", "高")) { n ->
        val b = n.getOrElse(0) { 6.0 }; val h = n.getOrElse(1) { 4.0 }
        listOf("S=0.5*$b*$h") to "S 为三角形面积；底为 b、高为 h。"
    }
)

// ============================================================
// 五、通用路由入口
// ============================================================

object GeneralSolver {

    /** 界面上的中文例题（点一下自动带入并求解） */
    val examples: List<Pair<String, String>> = listOf(
        "鸡兔同笼" to "笼子里关着鸡和兔，从上面数一共有 20 个头，从下面数一共有 56 只脚。求鸡和兔各有几只？",
        "和差问题" to "两个数的和是 48，差是 12，求这两个数。",
        "相遇问题" to "甲乙两地相距 240 km，两车同时相向出发，速度分别为 60 km/h 和 40 km/h，几小时相遇？",
        "追及问题" to "两人相距 100 m 同向前进，前面的人速度 3 m/s，后面的 5 m/s，几秒追上？",
        "合作工程" to "一项工程甲单独做 12 天完成，乙单独做 18 天完成，两人合作几天完成？",
        "溶液混合" to "把 10% 的盐水 200 g 与 25% 的盐水 300 g 混合，混合后浓度是多少？",
        "勾股定理" to "直角三角形两直角边分别为 5 和 12，求斜边。",
        "一元二次" to "解方程 x^2-5x+6=0",
        "非线性方程" to "解方程 x^3-2x-5=0",
        "纯算式" to "计算 (12+8)*3-2^5",
        "单位换算" to "把 36 km/h 换算成 m/s",
        "物理公式" to "一个 2 kg 的物体以 10 m/s 运动，求它的动能",
        "化学计量" to "求 Ca(OH)2 的摩尔质量",
        "化学配平" to "配平 C2H6 + O2 = CO2 + H2O",
        "混合气组成" to "CO 和 CO2 混合气共 10 mol，总质量 360 g，求两者各多少 mol？（C=12，O=16）",
        "石灰石三问" to "实验室用足量稀盐酸与 25 g 石灰石反应制取 CO₂。已知石灰石中 CaCO₃ 含量为 80%，杂质既不反应也不溶解。\n请计算：\n生成 CO₂ 多少克？\n同时生成 CaCl₂ 多少克？\n若 CO₂ 密度按 2.0 g/L 计，约收集到多少升气体？",
        "历史·简答" to "简述商鞅变法的背景、内容、结果与意义",
        "政治·简答" to "人民代表大会制度是什么？为什么要坚持和完善这一制度？",
        "历史·选择题" to "下列说法正确的是：A. 蔡伦发明了造纸术 B. 科举制创立于隋朝 C. 曹操建立魏国 D. 夏朝是第一个统一的多民族封建国家 我选 B",
        "历史·年份题" to "公元前221年发生了什么？",
        "历史地理·舆图" to "秦统一六国后推行了什么制度？当时的疆域可以在舆图里对照哪一幅？"
    )

    private fun numbers(text: String): List<Double> =
        Regex("""\d+(?:\.\d+)?""").findAll(text).map { it.value.toDouble() }.toList()

    private fun score(text: String, keywords: List<String>): Int {
        var s = 0
        for (k in keywords) if (text.contains(k)) s++
        return s
    }

    /** 主入口：任何中文题目 / 算式 / 方程都从这里进 */
    fun solve(text: String): GeneralOutcome? {
        // 先把 CO₂ / CaCO₃ 这类下标字符归一化，化学式与数字才能被后续解析
        val original = normalizeSubscripts(text.trim())
        if (original.isEmpty()) return null
        // 再摘掉「（C=12，O=16）」这类原子量标注，避免把中文题干误判成方程
        val (cleaned, annotations) = stripDataAnnotations(original)
        val t = cleaned.trim()
        val nums = numbers(t)

        // 0') 二元混合物 / 混合气：含数据标注的题目优先处理
        val mix = solveMixture(t, annotations)
        if (mix != null) return mix

        // 0'') 一道题同时问好几个量：逐问作答，不再只给一个结论
        val multi = solveReactionMulti(t)
        if (multi != null) return multi

        // 0) 显式方程组或方程：必须是真正的方程，而不是含等号的中文题干
        if (looksLikeEquationInput(original)) {
            return EquationSystemSolver.solve(t)
        }

        // 1) 配平 / 化学方程式
        if (t.contains("配平") || looksLikeReaction(t)) {
            val reaction = extractReaction(t)
            val out = ChemBalancer.balance(reaction)
            return GeneralOutcome("化学·方程式", "化学方程式配平", equations = listOf(reaction),
                steps = listOf(
                    gs("化学", "读取反应式", "反应物 → 生成物", reaction, out, "按元素守恒给每种物质配系数；大小写严格区分（如 Ca 与 CA 不同）。"),
                    gs("化学", "元素守恒求解", "每种元素左右原子数相等", "对每种元素列一个线性方程", "整数最简系数",
                        "支持嵌套括号，例如 Ca(OH)2；生成物中的气体与沉淀会自动标注 ↑ / ↓。")
                ),
                conclusion = "配平结果：$out。")
        }

        // 2) 单位换算
        if (containsUnitWord(t) && (t.contains("换算") || t.contains("换成") || t.contains("等于多少"))) {
            val q = parseFirstQuantity(t)
            val target = guessTargetUnit(t)
            if (q != null && target != null) {
                val res = UnitEngine.convert(q, target)
                val parsed = UnitEngine.parse(q)
                return GeneralOutcome("单位换算", "跨单位换算", equations = listOf("$q → $target"),
                    steps = listOf(
                        gs("单位", "解析带单位的量", "数值 × 换算因子 + 零点偏移", q, if (parsed != null) UnitEngine.autoText(parsed) else "解析失败",
                            "℃ 与 ℉ 有零点偏移，其余单位按倍率换算。"),
                        gs("单位", "量纲校验", "同一量纲才能换算", "检查目标单位与输入量纲是否一致", res,
                            "量纲不同的量（如 J 与 N）不能互换，系统会直接拒绝。")
                    ),
                    conclusion = res)
            }
        }

        // 3) 化学计量
        val chem = solveChem(t, nums)
        if (chem != null) return chem

        // 4) 中文应用题自动列式（确定的题型优先，避免被公式路由抢走）
        val bestRule = WORD_RULES.map { r -> r to score(t, r.keywords) }
            .filter { it.second >= 2 }
            .maxByOrNullCompat { it.second }
        if (bestRule != null) {
            val (rule, _) = bestRule
            val (eqs, varDesc) = rule.build(nums)
            val inner = EquationSystemSolver.solve(eqs.joinToString("\n"))
            val steps = mutableListOf<SolveStep>()
            steps += gs("数学", "识别题型：${rule.title}", "自动列式", "从题目中读出 ${nums.take(5).joinToString("、") { fmtNum(it) }}", eqs.joinToString("；"),
                varDesc)
            steps += inner.steps
            return GeneralOutcome("应用题·${rule.family}", rule.title,
                equations = eqs, steps = steps, conclusion = inner.conclusion,
                tip = "列式依据：$varDesc")
        }

        // 5) 物理公式路由（48 个）
        val phys = routePhysics(t, nums)
        if (phys != null) return phys

        // 5.5) 明确的历史年份问法优先给人文学科。
        // 「公元前221年发生了什么？」里的 221 会被下面的纯算式路径当成算式算出来，
        // 所以必须在 tryCalculate 之前拦下，交给 HumanitiesSolver.solveYear 查内置年表。
        if (Regex("""(?:公元前|前)?\d{1,4}\s*年""").containsMatchIn(original) &&
            listOf("发生了", "发生", "哪一年", "哪年", "何时", "什么年份", "这一年", "年代")
                .any { original.contains(it) }) {
            HumanitiesSolver.solve(original)?.let { return it }
        }

        // 6) 纯算式 / 单变量表达式（无等号）
        val arithmetic = tryCalculate(t)
        if (arithmetic != null) return arithmetic

        // 7) 人文学科（历史 / 政治 / 历史地理·舆图）
        // 放在所有数理化路径之后：只有确认不是数理化题，才让 HumanitiesSolver 用
        // 4072 条教材考点 + 时间线 / 知识点 / 题库 / 概念卡 + 224 幅舆图帧作答。
        // 至此综合解题台覆盖软件里全部学科：数学 / 化学 / 物理 / 历史 / 政治 / 历史地理。
        return HumanitiesSolver.solve(original)
    }

    /** 自由列式入口 */
    fun solveEquations(raw: String): GeneralOutcome = EquationSystemSolver.solve(raw)

    // ---------- 路由辅助 ----------

    private fun extractReaction(t: String): String {
        val line = t.split(Regex("""[\n；;]""")).firstOrNull { it.contains("=") } ?: t
        return line.replace(Regex("""[^A-Za-z0-9()=+→\-\s]"""), "").trim()
            .replace("→", "=").replace("==", "=")
    }

    private val UNIT_WORDS = listOf("km/h", "m/s", "mol/L", "kPa", "atm", "eV", "kJ", "kWh",
        "km", "cm", "mm", "kg", "mg", "mL", "m³", "Pa", " J", " L", " K", "℃", "℉", "Hz", "mol", "min", " h")

    private fun containsUnitWord(t: String) = UNIT_WORDS.any { t.contains(it) }

    private fun parseFirstQuantity(t: String): String? {
        val m = Regex("""(\d+(?:\.\d+)?)\s*(km/h|m/s²|m/s|mol/L|mol/m³|kPa|atm|eV|kJ|kWh|km|cm|mm|mg|kg|mL|m³|Pa|Hz|mol|min|K|℃|℉|J|L|h|m)""").find(t)
            ?: return null
        return "${m.groupValues[1]} ${m.groupValues[2]}"
    }

    private fun guessTargetUnit(t: String): String? {
        for (u in listOf("m/s", "km/h", "kPa", "Pa", "atm", "J", "kJ", "eV", "kWh", "mol/L",
            "m³", "L", "mL", "K", "℃", "℉", "kg", "g", "m", "cm", "km", "s", "min", "h", "Hz")) {
            if (t.contains("成 $u") || t.contains("为 $u") || t.contains("换成$u") ||
                t.contains("换算成$u") || t.contains("多少 $u") || t.contains("多少$u")) return u
        }
        return null
    }

    private fun solveChem(t: String, nums: List<Double>): GeneralOutcome? {
        // 允许括号里出现多个元素，例如 Ca(OH)2、Al2(SO4)3
        val formula = Regex("""[A-Z][a-zA-Z0-9()]*""").find(t)?.value ?: return null
        val M = try { ChemQuant.molarMass(formula) } catch (e: Exception) { return null }
        if (M <= 0) return null

        if (t.contains("摩尔质量") || t.contains("相对分子质量") || t.contains("式量")) {
            return GeneralOutcome("化学·计量", "$formula 的摩尔质量", equations = listOf("M = Σ(原子量 × 个数)"),
                steps = listOf(
                    gs("化学", "解析化学式", "大小写与括号", formula, ChemQuant.composition(formula).entries.joinToString("、") { "${it.key}×${it.value}" },
                        "支持嵌套括号；元素符号大小写敏感。"),
                    gs("化学", "查离线周期表求和", "M = Σ Aᵣ·n", "把各元素原子量按个数加权相加", "${fmtNum(M)} g/mol",
                        "数据来自应用内置的 1~92 号元素表，完全离线。")
                ),
                conclusion = "$formula 的摩尔质量约为 ${fmtNum(M)} g/mol。")
        }

        if ((t.contains("物质的量") || t.contains("多少 mol") || t.contains("多少摩尔")) && nums.isNotEmpty()) {
            val mass = nums.first()
            val n = ChemQuant.massToMoles(mass, formula)
            return GeneralOutcome("化学·计量", "质量换算成物质的量", equations = listOf("n = m / M"),
                steps = listOf(
                    gs("化学", "求摩尔质量", "M($formula)", "查周期表", "${fmtNum(M)} g/mol", "M 是连接质量与微粒数的桥梁。"),
                    gs("化学", "代入质量", "n = ${fmtNum(mass)} / ${fmtNum(M)}", "m 用 g、M 用 g/mol", "n = ${fmtNum(n)} mol",
                        "单位约简：g ÷ (g/mol) = mol。"),
                    gs("化学", "换算粒子数", "N = n·N_A", "${fmtNum(n)} × ${fmtNum(ChemConstants.NA, 6)}", "N = ${fmtNum(ChemQuant.molesToParticles(n))} 个",
                        "N_A 为阿伏伽德罗常数 6.02214076×10²³ 个/mol。")
                ),
                conclusion = "${fmtNum(mass)} g 的 $formula 约为 ${fmtNum(n)} mol，含约 ${fmtNum(ChemQuant.molesToParticles(n))} 个微粒。")
        }
        return null
    }

    private fun routePhysics(t: String, nums: List<Double>): GeneralOutcome? {
        val all = PhysicsFormulas.all + ExtraFormulas.all
        val best = all.map { spec ->
            val kw = mutableListOf<String>()
            kw += spec.title.split(Regex("""[·\s（）()]""")).filter { it.length >= 2 }
            kw += spec.fields.map { f -> f.label.replace(Regex("""[（(].*"""), "").trim() }.filter { it.length >= 2 }
            kw += spec.group
            spec to score(t, kw.distinct())
        }.filter { it.second >= 1 }.maxByOrNullCompat { it.second } ?: return null
        val spec = best.first
        if (nums.size < spec.fields.size - 1) return null

        // 判定未知量：优先匹配「求/多少」附近的字段中文名，否则取第一个字段
        var missing = spec.fields.first().key
        for (f in spec.fields) {
            val cn = f.label.replace(Regex("""[（(].*"""), "").trim()
            if (cn.length >= 2 && (t.contains("求${cn}") || t.contains("多少${cn}") || t.contains("${cn}是多少") || t.contains("多少 ${f.unit}"))) {
                missing = f.key; break
            }
        }
        val others = spec.fields.filter { it.key != missing }
        if (nums.size < others.size) return null
        val known = mutableMapOf<String, Double>()
        others.forEachIndexed { i, f -> known[f.key] = nums[i] }
        val x = PhysicsFormulas.solve(spec, known, missing) ?: return null
        if (x.isNaN() || x.isInfinite()) return null

        val f = spec.fields.first { it.key == missing }
        val knownText = others.mapIndexed { i, fd -> "${fd.label} = ${fmtNum(nums[i])} ${fd.unit}" }.joinToString("；")
        val remark = SymbolNotes.formulaRemark(spec.id)
        return GeneralOutcome("物理·${spec.group}", spec.title, equations = listOf(spec.expr),
            steps = listOf(
                gs("物理", "选用公式", spec.expr, "根据题目关键词匹配到「${spec.title}」", "${spec.group}类", "共 48 个内置公式，任意留空一项都能反解。"),
                gs("单位", "确认已知量", "留空的一项即未知量", knownText, "求 ${f.label}", "所有输入按字段标注的单位填写。"),
                gs("数学", "代入求解", spec.expr, "把已知量代入并解出 ${f.label}", "${f.label} = ${fmtNum(x)} ${f.unit}",
                    when {
                        remark.isNotEmpty() -> remark
                        spec.note.isNotEmpty() -> spec.note
                        else -> "把已知量按字段单位代入 ${spec.expr}，移项解出 ${f.label}；结果为 ${fmtNum(x)} ${f.unit}。"
                    })
            ),
            conclusion = "在 $knownText 的条件下，${f.label}约为 ${fmtNum(x)} ${f.unit}。",
            tip = if (remark.isNotEmpty()) "适用条件：$remark" else spec.note)
    }

    private fun tryCalculate(t: String): GeneralOutcome? {
        // 去掉中文，只保留算式部分
        val expr = t.replace(Regex("""[^\d\.\+\-\*/^\(\)a-zA-Z]"""), "").trim()
        if (expr.length < 2 || !expr.any { it.isDigit() }) return null
        val ev = MultiVarEvaluator(expr)
        val vars = MultiVarEvaluator.variablesOf(expr)
        if (vars.isNotEmpty()) return null   // 含未知量的交给方程/方程组件处理
        val v = ev.eval(emptyMap())
        if (v.isNaN() || v.isInfinite()) return null
        return GeneralOutcome("算式", "表达式求值", equations = listOf(expr),
            steps = listOf(
                gs("数学", "识别算式", expr, "只保留数字、运算符与括号", "1 个表达式", "支持 + − × ÷ ^、括号与隐式乘。"),
                gs("数学", "按优先级计算", "括号 → 乘方 → 乘除 → 加减", expr, "= ${fmtNum(v)}", "sin/cos/sqrt/ln 等函数也可直接写进算式。")
            ),
            conclusion = "$expr = ${fmtNum(v)}。")
    }
}

private inline fun <T, R : Comparable<R>> Iterable<T>.maxByOrNullCompat(sel: (T) -> R): T? {
    var best: T? = null; var bestV: R? = null
    for (e in this) {
        val v = sel(e)
        if (bestV == null || v > bestV!!) { best = e; bestV = v }
    }
    return best
}
