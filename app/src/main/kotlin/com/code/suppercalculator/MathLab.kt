package com.code.suppercalculator

import java.math.BigInteger
import java.util.Locale
import kotlin.math.*

/** 统一数值格式化（纯 JVM / Android 通用） */
fun fmtNum(v: Double, digits: Int = 8): String {
    if (v.isNaN()) return "NaN"
    if (v.isInfinite()) return if (v > 0) "+∞" else "-∞"
    if (abs(v) < 1e-12) return "0"
    return String.format(Locale.US, "%.${digits}g", v)
}

// ==================== 复数 ====================
data class Complex(val re: Double, val im: Double) {
    operator fun plus(o: Complex) = Complex(re + o.re, im + o.im)
    operator fun minus(o: Complex) = Complex(re - o.re, im - o.im)
    operator fun times(o: Complex) = Complex(re * o.re - im * o.im, re * o.im + im * o.re)
    operator fun div(o: Complex): Complex {
        val d = o.re * o.re + o.im * o.im
        if (d == 0.0) return Complex(Double.NaN, Double.NaN)
        return Complex((re * o.re + im * o.im) / d, (im * o.re - re * o.im) / d)
    }
    fun modulus() = hypot(re, im)
    fun argument() = atan2(im, re)
    fun conjugate() = Complex(re, -im)
    fun pow(n: Int): Complex {
        var r = Complex(1.0, 0.0)
        repeat(n) { r = r * this }
        return r
    }
    override fun toString(): String {
        if (re.isNaN() || im.isNaN()) return "NaN"
        return "${fmtNum(re)}${if (im >= 0) "+" else "-"}${fmtNum(abs(im))}i"
    }
}

// ==================== 矩阵 / 线性代数 ====================
class Matrix(val a: Array<DoubleArray>) {
    val rows: Int = a.size
    val cols: Int = if (rows == 0) 0 else a[0].size

    init {
        require(rows > 0 && cols > 0) { "矩阵不能为空" }
        require(a.all { it.size == cols }) { "每行长度必须一致" }
    }

    fun copy() = Matrix(Array(rows) { r -> a[r].copyOf() })
    fun isSquare() = rows == cols
    fun transpose() = Matrix(Array(cols) { c -> DoubleArray(rows) { r -> a[r][c] } })
    fun trace(): Double {
        require(isSquare()) { "迹仅适用于方阵" }
        return (0 until rows).sumOf { a[it][it] }
    }

    operator fun plus(o: Matrix): Matrix {
        require(rows == o.rows && cols == o.cols) { "维度不匹配" }
        return Matrix(Array(rows) { r -> DoubleArray(cols) { c -> a[r][c] + o.a[r][c] } })
    }

    operator fun minus(o: Matrix): Matrix {
        require(rows == o.rows && cols == o.cols) { "维度不匹配" }
        return Matrix(Array(rows) { r -> DoubleArray(cols) { c -> a[r][c] - o.a[r][c] } })
    }

    operator fun times(o: Matrix): Matrix {
        require(cols == o.rows) { "维度不匹配：A.cols 必须等于 B.rows" }
        return Matrix(Array(rows) { r ->
            DoubleArray(o.cols) { c -> (0 until cols).sumOf { k -> a[r][k] * o.a[k][c] } }
        })
    }

    /** 高斯消元求行列式（部分主元，通用 n 阶） */
    fun determinant(): Double {
        require(isSquare()) { "行列式仅适用于方阵" }
        val m = copy()
        var d = 1.0
        for (c in 0 until rows) {
            var p = c
            for (r in c + 1 until rows) if (abs(m.a[r][c]) > abs(m.a[p][c])) p = r
            if (abs(m.a[p][c]) < 1e-12) return 0.0
            if (p != c) { val t = m.a[c]; m.a[c] = m.a[p]; m.a[p] = t; d = -d }
            val piv = m.a[c][c]
            d *= piv
            for (r in c + 1 until rows) {
                val f = m.a[r][c] / piv
                if (f == 0.0) continue
                for (k in c until rows) m.a[r][k] -= f * m.a[c][k]
            }
        }
        return d
    }

    /** 高斯-约当求逆；奇异矩阵返回 null */
    fun inverse(): Matrix? {
        require(isSquare()) { "求逆仅适用于方阵" }
        val n = rows
        val m = Array(n) { r -> DoubleArray(2 * n) { c -> if (c < n) a[r][c] else if (c - n == r) 1.0 else 0.0 } }
        for (c in 0 until n) {
            var p = c
            for (r in c + 1 until n) if (abs(m[r][c]) > abs(m[p][c])) p = r
            if (abs(m[p][c]) < 1e-12) return null
            if (p != c) { val t = m[c]; m[c] = m[p]; m[p] = t }
            val piv = m[c][c]
            for (k in 0 until 2 * n) m[c][k] /= piv
            for (r in 0 until n) {
                if (r == c) continue
                val f = m[r][c]
                if (f == 0.0) continue
                for (k in 0 until 2 * n) m[r][k] -= f * m[c][k]
            }
        }
        return Matrix(Array(n) { r -> DoubleArray(n) { c -> m[r][n + c] } })
    }

    /** 解 Ax = b（高斯-约当），奇异或无解返回 null */
    fun solve(b: DoubleArray): DoubleArray? {
        require(isSquare() && b.size == rows) { "维度不匹配" }
        val n = rows
        val m = Array(n) { r -> DoubleArray(n + 1) { c -> if (c < n) a[r][c] else b[r] } }
        for (c in 0 until n) {
            var p = c
            for (r in c + 1 until n) if (abs(m[r][c]) > abs(m[p][c])) p = r
            if (abs(m[p][c]) < 1e-12) return null
            if (p != c) { val t = m[c]; m[c] = m[p]; m[p] = t }
            val piv = m[c][c]
            for (k in c..n) m[c][k] /= piv
            for (r in 0 until n) {
                if (r == c) continue
                val f = m[r][c]
                if (f == 0.0) continue
                for (k in c..n) m[r][k] -= f * m[c][k]
            }
        }
        return DoubleArray(n) { m[it][n] }
    }

    fun rank(): Int {
        val m = copy()
        var r = 0
        for (c in 0 until cols) {
            if (r >= rows) break
            var p = r
            for (i in r + 1 until rows) if (abs(m.a[i][c]) > abs(m.a[p][c])) p = i
            if (abs(m.a[p][c]) < 1e-12) continue
            if (p != r) { val t = m.a[r]; m.a[r] = m.a[p]; m.a[p] = t }
            for (i in r + 1 until rows) {
                val f = m.a[i][c] / m.a[r][c]
                for (k in c until cols) m.a[i][k] -= f * m.a[r][k]
            }
            r++
        }
        return r
    }

    override fun toString(): String = a.joinToString("\n") { row ->
        row.joinToString("  ") { fmtNum(it, 6) }
    }

    companion object {
        /** 解析 "1,2;3,4" 或 "1 2; 3 4" */
        fun parse(text: String): Matrix? = try {
            val rowsTxt = text.trim().split(";").filter { it.isNotBlank() }
            if (rowsTxt.isEmpty()) null else {
                val data = rowsTxt.map { line ->
                    line.trim().split(Regex("[\\s,]+")).filter { it.isNotEmpty() }
                        .map { it.toDouble() }.toDoubleArray()
                }.toTypedArray()
                Matrix(data)
            }
        } catch (e: Exception) { null }
    }
}

// ==================== 数论 / 组合 ====================
object NumberTheory {
    fun gcd(a: Long, b: Long): Long {
        var x = abs(a); var y = abs(b)
        while (y != 0L) { val t = x % y; x = y; y = t }
        return x
    }
    fun lcm(a: Long, b: Long): Long = if (a == 0L || b == 0L) 0 else a / gcd(a, b) * b

    fun modPow(base: Long, exp: Long, mod: Long): Long {
        require(mod > 0) { "模必须为正" }
        val m = BigInteger.valueOf(mod)
        var r = BigInteger.ONE
        var b = BigInteger.valueOf(base).mod(m)
        var e = exp
        while (e > 0) {
            if (e and 1L == 1L) r = (r * b).mod(m)
            b = (b * b).mod(m)
            e = e shr 1
        }
        return r.toLong()
    }

    fun isPrime(n: Long): Boolean {
        if (n < 2) return false
        if (n % 2 == 0L) return n == 2L
        var d = 3L
        while (d * d <= n) { if (n % d == 0L) return false; d += 2 }
        return true
    }

    /** 质因数分解 -> {质因数: 指数} */
    fun factorize(n: Long): Map<Long, Int> {
        var v = abs(n)
        val out = mutableMapOf<Long, Int>()
        var d = 2L
        while (d * d <= v) {
            while (v % d == 0L) { out[d] = (out[d] ?: 0) + 1; v /= d }
            d += if (d == 2L) 1 else 2
        }
        if (v > 1) out[v] = (out[v] ?: 0) + 1
        return out
    }

    /** 组合数 C(n,k)，BigInteger 避免溢出 */
    fun comb(n: Int, k: Int): BigInteger {
        require(n >= 0 && k >= 0 && k <= n) { "要求 0 <= k <= n" }
        val kk = minOf(k, n - k)
        var r = BigInteger.ONE
        for (i in 1..kk) {
            r = r * BigInteger.valueOf((n - kk + i).toLong()) / BigInteger.valueOf(i.toLong())
        }
        return r
    }

    fun perm(n: Int, k: Int): BigInteger {
        require(n >= 0 && k >= 0 && k <= n) { "要求 0 <= k <= n" }
        var r = BigInteger.ONE
        for (i in 0 until k) r *= BigInteger.valueOf((n - i).toLong())
        return r
    }

    fun factorText(n: Long): String {
        val f = factorize(n)
        if (f.isEmpty()) return "1"
        return f.entries.joinToString(" × ") { (p, e) -> if (e == 1) "$p" else "$p^$e" }
    }
}

// ==================== 微积分数值工具（复用 MathEvaluator） ====================
object Calculus {
    private const val DEFAULT_H = 1e-5

    /** 中心差分求一阶导 */
    fun derivative(expr: String, x: Double, h: Double = DEFAULT_H): Double {
        val ev = MathEvaluator(expr)
        return (ev.evaluateAt(x + h) - ev.evaluateAt(x - h)) / (2 * h)
    }

    /** 二阶导 */
    fun secondDerivative(expr: String, x: Double, h: Double = 1e-4): Double {
        val ev = MathEvaluator(expr)
        return (ev.evaluateAt(x + h) - 2 * ev.evaluateAt(x) + ev.evaluateAt(x - h)) / (h * h)
    }

    /** 复合辛普森定积分；被积函数在区间内无定义时返回 NaN */
    fun integral(expr: String, a: Double, b: Double, n: Int = 1000): Double {
        var steps = n.coerceAtLeast(2)
        if (steps % 2 == 1) steps++
        val ev = MathEvaluator(expr)
        val h = (b - a) / steps
        var s = ev.evaluateAt(a) + ev.evaluateAt(b)
        for (i in 1 until steps) {
            val y = ev.evaluateAt(a + i * h)
            if (y.isNaN() || y.isInfinite()) return Double.NaN
            s += (if (i % 2 == 1) 4.0 else 2.0) * y
        }
        if (s.isNaN() || s.isInfinite()) return Double.NaN
        return s * h / 3.0
    }

    /** 二分法求根（要求端点异号） */
    fun bisect(expr: String, lo: Double, hi: Double, tol: Double = 1e-10): Double? {
        val ev = MathEvaluator(expr)
        var l = lo; var r = hi
        var fl = ev.evaluateAt(l)
        val fr = ev.evaluateAt(r)
        if (fl.isNaN() || fr.isNaN() || fl * fr > 0) return null
        for (i in 0 until 300) {
            val mid = (l + r) / 2
            val fm = ev.evaluateAt(mid)
            if (fm.isNaN()) return null
            if (abs(fm) < tol || (r - l) / 2 < tol) return mid
            if (fl * fm < 0) r = mid else { l = mid; fl = fm }
        }
        return (l + r) / 2
    }

    /** 牛顿法求根（需提供初值；导数中心差分） */
    fun newton(expr: String, x0: Double, tol: Double = 1e-10): Double? {
        val ev = MathEvaluator(expr)
        var x = x0
        for (i in 0 until 100) {
            val fx = ev.evaluateAt(x)
            if (fx.isNaN()) return null
            if (abs(fx) < tol) return x
            val d = derivative(expr, x)
            if (d.isNaN() || abs(d) < 1e-14) return null
            x -= fx / d
            if (abs(x) > 1e12) return null
        }
        return null
    }

    /** 切线 y = kx + b */
    fun tangent(expr: String, x: Double): Pair<Double, Double> {
        val k = derivative(expr, x)
        val y = MathEvaluator(expr).evaluateAt(x)
        return k to (y - k * x)
    }

    /** 区间内极值粗扫（导数变号），返回 (x, f(x)) 列表 */
    fun extrema(expr: String, from: Double, to: Double, steps: Int = 400): List<Pair<Double, Double>> {
        val ev = MathEvaluator(expr)
        val h = (to - from) / steps
        val out = mutableListOf<Pair<Double, Double>>()
        var prevD = derivative(expr, from)
        for (i in 1..steps) {
            val x = from + i * h
            val d = derivative(expr, x)
            if (prevD * d < 0) {
                val y = ev.evaluateAt(x)
                if (!y.isNaN() && !y.isInfinite()) out += x to y
            }
            prevD = d
        }
        return out
    }
}

// ==================== 统计 / 回归 ====================
object Statistics {
    fun mean(xs: List<Double>): Double = xs.average()
    fun variance(xs: List<Double>, population: Boolean = true): Double {
        if (xs.isEmpty()) return Double.NaN
        val m = mean(xs)
        val ss = xs.sumOf { (it - m) * (it - m) }
        return ss / (if (population) xs.size else xs.size - 1)
    }
    fun stdDev(xs: List<Double>, population: Boolean = true) = sqrt(variance(xs, population))

    /** 最小二乘线性回归，返回 (斜率, 截距) */
    fun linearRegression(points: List<Pair<Double, Double>>): Pair<Double, Double> {
        require(points.size >= 2) { "至少需要 2 个点" }
        val n = points.size
        val sx = points.sumOf { it.first }
        val sy = points.sumOf { it.second }
        val sxx = points.sumOf { it.first * it.first }
        val sxy = points.sumOf { it.first * it.second }
        val den = n * sxx - sx * sx
        require(abs(den) > 1e-12) { "x 全部相同，无法回归" }
        val slope = (n * sxy - sx * sy) / den
        return slope to (sy - slope * sx) / n
    }

    /** 皮尔逊相关系数 */
    fun correlation(points: List<Pair<Double, Double>>): Double {
        require(points.size >= 2) { "至少需要 2 个点" }
        val mx = points.map { it.first }.average()
        val my = points.map { it.second }.average()
        var sxy = 0.0; var sxx = 0.0; var syy = 0.0
        for ((x, y) in points) {
            sxy += (x - mx) * (y - my); sxx += (x - mx) * (x - mx); syy += (y - my) * (y - my)
        }
        return if (sxx == 0.0 || syy == 0.0) Double.NaN else sxy / sqrt(sxx * syy)
    }

    /** 解析 "1,2 3,4 5,6" 或 "1,2;3,4" 为点集 */
    fun parsePoints(text: String): List<Pair<Double, Double>>? = try {
        val tokens = text.trim().split(Regex("[;\\s]+")).filter { it.isNotBlank() }
        tokens.map {
            val p = it.split(",")
            require(p.size == 2)
            p[0].toDouble() to p[1].toDouble()
        }
    } catch (e: Exception) { null }
}
