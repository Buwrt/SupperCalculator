package com.code.suppercalculator

import kotlin.math.*

// 🔥 全局设置中心，用于控制 DEG/RAD
object GlobalSettings {
    var isDEG = true // 默认使用角度制
}

// ================= 表达式解析引擎 =================
// v2.0 改造：
//  1) 内部由 Float 升级为 Double，保留 evaluate(Float) 兼容原有 5 个页面
//  2) 新增 evaluateAt(Double)，供微积分 / 物理数值工具复用
//  3) 预处理支持隐式乘（2x、3(1+2)、(a)(b)）与常见符号归一化
//  4) 扩充反三角、双曲、指数、取整等函数与常量
class MathEvaluator(private val expression: String) {
    private val src: String = preprocess(expression)
    private var pos = -1
    private var ch = 0

    /** 兼容 v1.0：绘图页 / 基础计算页调用 */
    fun evaluate(xValue: Float): Float = evaluateAt(xValue.toDouble()).toFloat()

    /** v2.0：双精度求值 */
    fun evaluateAt(xValue: Double): Double {
        pos = -1
        nextChar()
        val result = parseExpression(xValue)
        return if (pos < src.length) Double.NaN else result
    }

    private fun nextChar() { ch = if (++pos < src.length) src[pos].code else -1 }

    private fun eat(charToEat: Int): Boolean {
        while (ch == ' '.code) nextChar()
        if (ch == charToEat) { nextChar(); return true }
        return false
    }

    private fun parseExpression(x: Double): Double {
        var result = parseTerm(x)
        while (true) {
            if (eat('+'.code)) result += parseTerm(x)
            else if (eat('-'.code)) result -= parseTerm(x)
            else return result
        }
    }

    private fun parseTerm(x: Double): Double {
        var result = parseFactor(x)
        while (true) {
            if (eat('*'.code)) result *= parseFactor(x)
            else if (eat('/'.code)) {
                val divisor = parseFactor(x)
                result = if (divisor == 0.0) Double.NaN else result / divisor
            } else return result
        }
    }

    private fun parseFactor(x: Double): Double {
        if (eat('+'.code)) return parseFactor(x)
        if (eat('-'.code)) return -parseFactor(x)
        var result = parsePrimary(x)
        if (eat('^'.code)) result = result.pow(parseFactor(x))
        return result
    }

    private fun parsePrimary(x: Double): Double {
        if (eat('('.code)) {
            val result = parseExpression(x)
            eat(')'.code)
            return result
        }
        val startPos = pos
        while (Character.isLetterOrDigit(ch) || ch == '.'.code) nextChar()
        val token = src.substring(startPos, pos)

        fun arg(): Double = parsePrimary(x)
        fun angleIn(v: Double) = if (GlobalSettings.isDEG) Math.toRadians(v) else v
        fun angleOut(rad: Double) = if (GlobalSettings.isDEG) Math.toDegrees(rad) else rad

        return when {
            token.equals("x", ignoreCase = true) -> x
            token.equals("pi", ignoreCase = true) -> PI
            token.equals("e", ignoreCase = true) -> E
            token.equals("tau", ignoreCase = true) -> 2 * PI
            token.equals("phi", ignoreCase = true) -> (1.0 + sqrt(5.0)) / 2.0

            token.equals("sin", ignoreCase = true) -> sin(angleIn(arg()))
            token.equals("cos", ignoreCase = true) -> cos(angleIn(arg()))
            token.equals("tan", ignoreCase = true) -> tan(angleIn(arg()))
            token.equals("asin", ignoreCase = true) -> angleOut(asin(arg()))
            token.equals("acos", ignoreCase = true) -> angleOut(acos(arg()))
            token.equals("atan", ignoreCase = true) -> angleOut(atan(arg()))
            token.equals("sinh", ignoreCase = true) -> sinh(arg())
            token.equals("cosh", ignoreCase = true) -> cosh(arg())
            token.equals("tanh", ignoreCase = true) -> tanh(arg())

            token.equals("ln", ignoreCase = true) -> ln(arg())
            token.equals("log", ignoreCase = true) -> log10(arg())   // 常用对数
            token.equals("lb", ignoreCase = true) -> log2(arg())     // 以 2 为底
            token.equals("exp", ignoreCase = true) -> exp(arg())
            token.equals("sqrt", ignoreCase = true) -> sqrt(arg())
            token.equals("cbrt", ignoreCase = true) -> cbrt(arg())
            token.equals("abs", ignoreCase = true) -> abs(arg())
            token.equals("floor", ignoreCase = true) -> floor(arg())
            token.equals("ceil", ignoreCase = true) -> ceil(arg())
            token.equals("round", ignoreCase = true) -> round(arg())
            token.equals("sign", ignoreCase = true) -> { val v = arg(); if (v > 0) 1.0 else if (v < 0) -1.0 else 0.0 }

            token.isNotEmpty() && token.all { it.isDigit() || it == '.' } -> token.toDoubleOrNull() ?: Double.NaN
            else -> Double.NaN
        }
    }

    companion object {
        /** 符号归一化 + 插入隐式乘号（不改递归下降结构，零侵入） */
        fun preprocess(raw: String): String {
            var s = raw.trim()
                .replace("×", "*").replace("÷", "/")
                .replace("−", "-").replace("–", "-")
                .replace("[", "(").replace("]", ")")
                .replace("{", "(").replace("}", ")")
                .replace("π", "pi")
            s = Regex("""(?<=[0-9)])(?=[a-zA-Z(])""").replace(s, "*")
            s = Regex("""(?<=\))(?=[0-9])""").replace(s, "*")
            return s
        }
    }
}

// ================= 分数运算核心 =================
data class Fraction(val num: Int, val den: Int) {
    init { require(den != 0) }

    fun simplify(): Fraction {
        val g = gcd(abs(num), abs(den))
        return if (den < 0) Fraction(-num / g, -den / g) else Fraction(num / g, den / g)
    }

    fun pow(exp: Int): Fraction {
        var n = 1; var d = 1
        repeat(exp) { n *= num; d *= den }
        return Fraction(n, d).simplify()
    }

    override fun toString(): String = if (den == 1) "$num" else "$num/$den"

    operator fun plus(other: Fraction) = Fraction(num * other.den + other.num * den, den * other.den).simplify()
    operator fun minus(other: Fraction) = Fraction(num * other.den - other.num * den, den * other.den).simplify()
    operator fun times(other: Fraction) = Fraction(num * other.num, den * other.den).simplify()
    operator fun div(other: Fraction) = Fraction(num * other.den, den * other.num).simplify()

    companion object {
        fun gcd(a: Int, b: Int): Int = if (b == 0) a else gcd(b, a % b)
    }
}

// 连分数逼近算法（将小数转为最接近的分数）
fun approximateFraction(x: Double, maxDenominator: Int = 1000): Fraction {
    var h1 = 1; var h0 = 0; var k1 = 0; var k0 = 1; var b = x
    do {
        val a = b.toInt(); val h2 = a * h1 + h0; val k2 = a * k1 + k0
        if (k2 > maxDenominator) break
        h0 = h1; h1 = h2; k0 = k1; k1 = k2
        if (b - a < 1e-6) break
        b = 1.0 / (b - a)
    } while (true)
    return Fraction(h1, k1).simplify()
}

// 根式化简算法（如 8 -> 2√2）
fun simplifySqrt(n: Int): String {
    if (n <= 0) return "0"; if (n == 1) return "1"
    var target = n; var outside = 1; var i = 2
    while (i * i <= target) {
        if (target % (i * i) == 0) { outside *= i; target /= (i * i) } else i++
    }
    return when {
        target == 1 -> "$outside"
        outside == 1 -> "√$target"
        else -> "${outside}√$target"
    }
}
