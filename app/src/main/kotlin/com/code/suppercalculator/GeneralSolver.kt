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

data class GeneralOutcome(
    val family: String,
    val title: String,
    val steps: List<SolveStep>,
    val conclusion: String,
    val equations: List<String> = emptyList(),
    val tip: String = ""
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
        "化学配平" to "配平 C2H6 + O2 = CO2 + H2O"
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
        val t = text.trim()
        if (t.isEmpty()) return null
        val nums = numbers(t)

        // 0) 显式方程组或方程：含 = 且不像化学方程式
        if (t.contains("=") && !looksLikeReaction(t) && !t.contains("配平")) {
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

        // 6) 纯算式 / 单变量表达式（无等号）
        val arithmetic = tryCalculate(t)
        if (arithmetic != null) return arithmetic

        return null
    }

    /** 自由列式入口 */
    fun solveEquations(raw: String): GeneralOutcome = EquationSystemSolver.solve(raw)

    // ---------- 路由辅助 ----------

    private fun looksLikeReaction(t: String): Boolean {
        if (!t.contains("=")) return false
        val sides = t.split("=")
        if (sides.size != 2) return false
        val chemToken = Regex("""[A-Z][a-z]?\d*""")
        return chemToken.containsMatchIn(sides[0]) && chemToken.containsMatchIn(sides[1]) &&
            (sides[0].contains("+") || sides[1].contains("+") || t.contains("反应"))
    }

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
