package com.code.suppercalculator

import kotlin.math.*

// ============================================================
// 数学 · 补充子领域
// ============================================================

object VectorOps {
    fun dot(a: DoubleArray, b: DoubleArray): Double {
        require(a.size == b.size && a.size in 2..3) { "仅支持二维或三维向量，且维度一致" }
        return a.indices.sumOf { a[it] * b[it] }
    }

    /** 三维叉积（二维返回 z 分量） */
    fun cross(a: DoubleArray, b: DoubleArray): DoubleArray {
        require(a.size == 3 && b.size == 3) { "叉积需要三维向量" }
        return doubleArrayOf(
            a[1] * b[2] - a[2] * b[1],
            a[2] * b[0] - a[0] * b[2],
            a[0] * b[1] - a[1] * b[0]
        )
    }

    fun norm(a: DoubleArray) = sqrt(a.sumOf { it * it })

    fun unit(a: DoubleArray): DoubleArray {
        val n = norm(a)
        require(n > 1e-12) { "零向量没有单位向量" }
        return DoubleArray(a.size) { a[it] / n }
    }

    /** 夹角（度） */
    fun angleDeg(a: DoubleArray, b: DoubleArray): Double {
        val c = dot(a, b) / (norm(a) * norm(b))
        return Math.toDegrees(acos(c.coerceIn(-1.0, 1.0)))
    }

    /** a 在 b 方向上的投影长度 */
    fun projection(a: DoubleArray, b: DoubleArray): Double = dot(a, b) / norm(b)

    /** 二维/三维向量的紧凑中文描述 */
    fun describe(a: DoubleArray): String = a.joinToString(", ") { fmtNum(it, 6) }

    fun parse(text: String): DoubleArray? = try {
        val parts = text.trim().split(Regex("[\\s,;]+")).filter { it.isNotEmpty() }
        require(parts.size in 2..3)
        DoubleArray(parts.size) { parts[it].toDouble() }
    } catch (e: Exception) { null }
}

object Probability {
    /** 二项分布 P(X=k) = C(n,k) p^k (1-p)^(n-k) */
    fun binomialPmf(n: Int, k: Int, p: Double): Double {
        require(n >= 0 && k in 0..n && p in 0.0..1.0) { "要求 0≤k≤n，0≤p≤1" }
        return NumberTheory.comb(n, k).toDouble() * p.pow(k) * (1 - p).pow(n - k)
    }

    /** 二项分布累积 P(X≤k) */
    fun binomialCdf(n: Int, k: Int, p: Double): Double =
        (0..minOf(k, n)).sumOf { binomialPmf(n, it, p) }

    /** 泊松分布 P(X=k) = λ^k e^{-λ} / k! */
    fun poissonPmf(lambda: Double, k: Int): Double {
        require(lambda > 0 && k >= 0) { "要求 λ>0，k≥0" }
        var fact = 1.0
        for (i in 2..k) fact *= i
        return lambda.pow(k) * exp(-lambda) / fact
    }

    /** 正态分布概率密度 */
    fun normalPdf(x: Double, mu: Double, sigma: Double): Double {
        require(sigma > 0) { "标准差必须为正" }
        return exp(-0.5 * ((x - mu) / sigma).pow(2)) / (sigma * sqrt(2 * PI))
    }

    /** 正态分布累积分布（Abramowitz–Stegun 7.1.26 误差函数近似） */
    fun normalCdf(x: Double, mu: Double, sigma: Double): Double {
        require(sigma > 0) { "标准差必须为正" }
        return 0.5 * (1 + erfApprox((x - mu) / (sigma * sqrt(2.0))))
    }

    /** 区间概率 P(a≤X≤b) */
    fun normalBetween(a: Double, b: Double, mu: Double, sigma: Double): Double =
        abs(normalCdf(b, mu, sigma) - normalCdf(a, mu, sigma))

    private fun erfApprox(x: Double): Double {
        val sign = if (x < 0) -1.0 else 1.0
        val t = 1.0 / (1.0 + 0.3275911 * abs(x))
        val y = 1.0 - (((((1.061405429 * t - 1.453152027) * t) + 1.421413741) * t - 0.284496736) * t + 0.254829592) * t * exp(-x * x)
        return sign * y
    }

    /** 离散分布的期望与方差（values 为取值，probs 为概率） */
    fun expectation(values: List<Double>, probs: List<Double>): Double {
        require(values.size == probs.size && values.isNotEmpty()) { "取值与概率数量需一致" }
        return values.indices.sumOf { values[it] * probs[it] }
    }

    fun variance(values: List<Double>, probs: List<Double>): Double {
        val mu = expectation(values, probs)
        return values.indices.sumOf { probs[it] * (values[it] - mu).pow(2) }
    }
}

object Sequences {
    /** 等差通项 aₙ = a₁ + (n-1)d */
    fun arithmeticTerm(a1: Double, d: Double, n: Int): Double = a1 + (n - 1) * d

    /** 等差前 n 项和 */
    fun arithmeticSum(a1: Double, d: Double, n: Int): Double = n * (2 * a1 + (n - 1) * d) / 2.0

    /** 等比通项 aₙ = a₁ q^(n-1) */
    fun geometricTerm(a1: Double, q: Double, n: Int): Double = a1 * q.pow(n - 1)

    /** 等比前 n 项和（q=1 单独处理） */
    fun geometricSum(a1: Double, q: Double, n: Int): Double =
        if (abs(q - 1.0) < 1e-12) a1 * n else a1 * (1 - q.pow(n)) / (1 - q)

    /** 等比无穷级数和（|q|<1 才收敛） */
    fun geometricInfiniteSum(a1: Double, q: Double): Double? =
        if (abs(q) < 1.0) a1 / (1 - q) else null

    fun fibonacci(n: Int): Long {
        require(n >= 1) { "n 从 1 开始" }
        var a = 0L; var b = 1L
        repeat(n - 1) { val t = a + b; a = b; b = t }
        return if (n == 1) 1L else b
    }

    /** Σ 数值求和：表达式含 n，如 "1/n^2" */
    fun sigma(expr: String, from: Int, to: Int): Double {
        var s = 0.0
        // 把变量 n 替换为数值，复用表达式引擎（把 n 当作 x 传入）
        val ev = MathEvaluator(expr.replace(Regex("""\bn\b"""), "x"))
        for (i in from..to) {
            val v = ev.evaluateAt(i.toDouble())
            if (v.isNaN() || v.isInfinite()) return Double.NaN
            s += v
        }
        return s
    }

    /** 级数前 N 项部分和列表，用于观察收敛 */
    fun partialSums(expr: String, from: Int, count: Int): List<Double> {
        val out = mutableListOf<Double>()
        var s = 0.0
        val ev = MathEvaluator(expr.replace(Regex("""\bn\b"""), "x"))
        for (i in from until from + count) {
            s += ev.evaluateAt(i.toDouble())
            out += s
        }
        return out
    }
}

object Numerical {
    /** 线性插值 */
    fun interpolate(x1: Double, y1: Double, x2: Double, y2: Double, x: Double): Double {
        require(abs(x2 - x1) > 1e-12) { "两个插值点横坐标不能相同" }
        return y1 + (y2 - y1) * (x - x1) / (x2 - x1)
    }

    /** 复合梯形积分 */
    fun trapezoid(expr: String, a: Double, b: Double, n: Int = 1000): Double {
        val steps = n.coerceAtLeast(2)
        val ev = MathEvaluator(expr)
        val h = (b - a) / steps
        var s = 0.5 * (ev.evaluateAt(a) + ev.evaluateAt(b))
        for (i in 1 until steps) s += ev.evaluateAt(a + i * h)
        return s * h
    }

    /** 多项式求值（系数从常数项到最高次） */
    fun poly(coefficients: List<Double>, x: Double): Double {
        var r = 0.0
        for (i in coefficients.indices.reversed()) r = r * x + coefficients[i]
        return r
    }

    /** 用割线法求根（不需要导数） */
    fun secant(expr: String, x0: Double, x1: Double, tol: Double = 1e-10): Double? {
        val ev = MathEvaluator(expr)
        var a = x0; var b = x1
        var fa = ev.evaluateAt(a)
        for (i in 0 until 200) {
            val fb = ev.evaluateAt(b)
            if (fb.isNaN()) return null
            if (abs(fb) < tol) return b
            val den = fb - fa
            if (abs(den) < 1e-14) return null
            val c = b - fb * (b - a) / den
            a = b; fa = fb; b = c
            if (abs(b) > 1e12) return null
        }
        return null
    }

    /** 有限差分表：返回 1~maxOrder 阶差分 */
    fun differences(values: List<Double>, maxOrder: Int = 3): List<List<Double>> {
        val out = mutableListOf<List<Double>>()
        var cur = values
        repeat(maxOrder) {
            if (cur.size < 2) return@repeat
            cur = cur.zipWithNext { a, b -> b - a }
            out += cur
        }
        return out
    }
}

// ============================================================
// 化学 · 补充子领域
// ============================================================

object Electrochem {
    /** 能斯特方程 E = E° − (RT/nF)·lnQ；默认 25℃ 可简写为 E° − 0.05916/n·log10Q */
    fun nernst(e0: Double, n: Int, q: Double, tK: Double = 298.15): Double {
        require(n > 0 && q > 0) { "转移电子数需为正，反应商需大于 0" }
        return e0 - (ChemConstants.R * tK / (n * ChemConstants.FARADAY)) * ln(q)
    }

    fun nernst25(e0: Double, n: Int, q: Double): Double {
        require(n > 0 && q > 0) { "转移电子数需为正，反应商需大于 0" }
        return e0 - 0.05916 / n * log10(q)
    }

    /** 法拉第电解定律：析出质量 m = M·I·t/(n·F)，I 安培、t 秒、M 为 g/mol */
    fun electrolysisMass(molarMassG: Double, currentA: Double, timeS: Double, n: Int): Double {
        require(n > 0) { "每个离子转移电子数需为正" }
        return molarMassG * currentA * timeS / (n * ChemConstants.FARADAY)
    }

    /** 由电荷量求转移电子的物质的量 */
    fun electronMoles(currentA: Double, timeS: Double): Double =
        currentA * timeS / ChemConstants.FARADAY

    /** 原电池标准电动势 E°cell = E°cathode − E°anode */
    fun cellPotential(cathode: Double, anode: Double): Double = cathode - anode

    /** 标准电动势与平衡常数：ΔG° = −nFE° = −RT lnK */
    fun equilibriumConstant(e0: Double, n: Int, tK: Double = 298.15): Double =
        exp(n * ChemConstants.FARADAY * e0 / (ChemConstants.R * tK))
}

object ThermoChem {
    /** 常见物质标准生成焓 ΔHf°（kJ/mol，25℃），负值为放热 */
    val formationEnthalpy: Map<String, Double> = mapOf(
        "H2O" to -285.83, "H2O(g)" to -241.82, "CO2" to -393.51, "CO" to -110.53,
        "CH4" to -74.81, "C2H6" to -84.68, "C2H4" to 52.26, "C2H2" to 226.73,
        "NH3" to -46.11, "NO" to 90.25, "NO2" to 33.18, "SO2" to -296.84,
        "SO3" to -395.72, "CaO" to -635.09, "CaCO3" to -1206.92, "Ca(OH)2" to -986.09,
        "NaCl" to -411.15, "HCl" to -92.31, "NaOH" to -469.15,
        "H2" to 0.0, "O2" to 0.0, "N2" to 0.0, "Cl2" to 0.0, "C" to 0.0
    )

    /** 反应焓 ΔH = Σν(生成物)·ΔHf° − Σν(反应物)·ΔHf° */
    fun reactionEnthalpy(
        reactants: Map<String, Int>, products: Map<String, Int>
    ): Double? {
        var h = 0.0
        for ((f, c) in products) h += c * (formationEnthalpy[f] ?: return null)
        for ((f, c) in reactants) h -= c * (formationEnthalpy[f] ?: return null)
        return h
    }

    /** 反应热 → 溶液温升：Q = |ΔH|·n，ΔT = Q/(c·m) */
    fun temperatureRise(kJPerMol: Double, n: Double, c: Double, mKg: Double): Double {
        val q = abs(kJPerMol) * 1000.0 * n
        return q / (c * mKg)
    }

    /** 键能估算 ΔH ≈ Σ断键 − Σ成键（单位 kJ/mol） */
    fun fromBondEnergies(broken: List<Double>, formed: List<Double>): Double =
        broken.sum() - formed.sum()

    /** 盖斯定律：把若干步反应焓按倍数相加 */
    fun hess(steps: List<Pair<Double, Double>>): Double =
        steps.sumOf { (h, times) -> h * times }
}

object Equilibrium {
    /** 一元弱酸精确解：[H⁺] = (−Ka + √(Ka²+4KaC))/2 */
    fun weakAcidExactH(ka: Double, c: Double): Double = (-ka + sqrt(ka * ka + 4 * ka * c)) / 2.0

    fun weakAcidExactPh(ka: Double, c: Double): Double = -log10(weakAcidExactH(ka, c))

    /** 电离度 α = [H⁺]/C */
    fun dissociationDegree(ka: Double, c: Double): Double = weakAcidExactH(ka, c) / c

    /** 缓冲溶液 Henderson–Hasselbalch：pH = pKa + log([A⁻]/[HA]) */
    fun bufferPh(pka: Double, baseConc: Double, acidConc: Double): Double {
        require(baseConc > 0 && acidConc > 0) { "共轭碱与弱酸浓度需为正" }
        return pka + log10(baseConc / acidConc)
    }

    /** Kp 与 Kc 互换：Kp = Kc(RT)^Δn，Δn 为气体物质的量变化。
     *  口径：Kc 用 mol/L、Kp 用 kPa，此时 R = 8.314 L·kPa/(mol·K)（数值与 SI 相同）。 */
    fun kpFromKc(kc: Double, deltaN: Int, tK: Double = 298.15): Double =
        kc * (ChemConstants.R * tK).pow(deltaN)

    fun kcFromKp(kp: Double, deltaN: Int, tK: Double = 298.15): Double =
        kp / (ChemConstants.R * tK).pow(deltaN)

    /** 难溶盐 AB 型：Ksp = s² → 溶解度 s(mol/L) */
    fun solubilityAB(ksp: Double): Double = sqrt(ksp)

    /** AB₂ 型：Ksp = 4s³ */
    fun solubilityAB2(ksp: Double): Double = cbrt(ksp / 4.0)

    /** 离子积 Q 与 Ksp 比较，判断沉淀 */
    fun precipitation(q: Double, ksp: Double): String = when {
        q > ksp -> "Q > Ksp，会生成沉淀"
        abs(q - ksp) < 1e-12 -> "Q = Ksp，恰好饱和"
        else -> "Q < Ksp，不生成沉淀"
    }

    /** Ka 与 Kb 互换：Ka·Kb = Kw */
    fun kbFromKa(ka: Double): Double = ChemConstants.KW / ka
}
