package com.code.suppercalculator

import kotlin.math.*

// ==================== 物理常量（SI） ====================
object PhysConstants {
    const val g = 9.80665                 // 标准重力加速度 m/s²
    const val G = 6.67430e-11             // 万有引力常量 N·m²/kg²
    const val c = 299792458.0             // 真空光速 m/s
    const val h = 6.62607015e-34          // 普朗克常量 J·s
    const val e = 1.602176634e-19         // 元电荷 C
    const val kCoulomb = 8.9875517923e9   // 静电力常量 N·m²/C²
    const val kB = 1.380649e-23           // 玻尔兹曼常量 J/K
    const val NA = 6.02214076e23          // 阿伏伽德罗常数 /mol
    const val R = 8.314462618             // 摩尔气体常数 J/(mol·K)
    const val eps0 = 8.8541878128e-12     // 真空介电常数 F/m
    const val mu0 = 1.25663706212e-6      // 真空磁导率 N/A²
    const val atm = 101325.0              // 标准大气压 Pa
    const val sound = 340.0               // 空气中声速(常温) m/s
    const val cWater = 4186.0             // 水的比热容 J/(kg·K)
    const val mEarth = 5.9722e24          // 地球质量 kg
    const val rEarth = 6.371e6            // 地球半径 m

    val table: List<Triple<String, String, String>> = listOf(
        Triple("标准重力 g", fmtNum(g), "m/s²"),
        Triple("万有引力常量 G", fmtNum(G), "N·m²/kg²"),
        Triple("真空光速 c", fmtNum(c), "m/s"),
        Triple("普朗克常量 h", fmtNum(h), "J·s"),
        Triple("元电荷 e", fmtNum(e), "C"),
        Triple("静电力常量 k", fmtNum(kCoulomb), "N·m²/C²"),
        Triple("玻尔兹曼常量 k_B", fmtNum(kB), "J/K"),
        Triple("阿伏伽德罗常数 N_A", fmtNum(NA), "/mol"),
        Triple("摩尔气体常数 R", fmtNum(R), "J/(mol·K)"),
        Triple("真空介电常数 ε₀", fmtNum(eps0), "F/m"),
        Triple("标准大气压", fmtNum(atm), "Pa"),
        Triple("空气声速(常温)", fmtNum(sound), "m/s"),
        Triple("水的比热容", fmtNum(cWater), "J/(kg·K)"),
        Triple("地球质量", fmtNum(mEarth), "kg"),
        Triple("地球半径", fmtNum(rEarth), "m")
    )
}

// ==================== 单位换算 ====================
object UnitConverter {
    /** 各物理量 -> (单位名 -> 换算到基准 SI 单位的系数) */
    val groups: Map<String, Map<String, Double>> = linkedMapOf(
        "长度" to linkedMapOf(
            "m" to 1.0, "km" to 1000.0, "cm" to 0.01, "mm" to 0.001,
            "μm" to 1e-6, "nm" to 1e-9, "inch" to 0.0254, "ft" to 0.3048,
            "mile" to 1609.344, "AU" to 1.495978707e11, "ly" to 9.4607e15
        ),
        "质量" to linkedMapOf(
            "kg" to 1.0, "g" to 0.001, "mg" to 1e-6, "t" to 1000.0,
            "lb" to 0.45359237, "oz" to 0.0283495231, "u" to 1.66053906660e-27
        ),
        "时间" to linkedMapOf(
            "s" to 1.0, "ms" to 0.001, "min" to 60.0, "h" to 3600.0,
            "day" to 86400.0, "year" to 31557600.0
        ),
        "速度" to linkedMapOf(
            "m/s" to 1.0, "km/h" to 1.0 / 3.6, "mph" to 0.44704,
            "knot" to 0.514444, "c" to PhysConstants.c
        ),
        "能量" to linkedMapOf(
            "J" to 1.0, "kJ" to 1000.0, "cal" to 4.184, "kcal" to 4184.0,
            "eV" to PhysConstants.e, "Wh" to 3600.0, "kWh" to 3.6e6
        ),
        "压强" to linkedMapOf(
            "Pa" to 1.0, "kPa" to 1000.0, "atm" to PhysConstants.atm,
            "bar" to 1e5, "mmHg" to 133.322, "psi" to 6894.757
        ),
        "频率" to linkedMapOf(
            "Hz" to 1.0, "kHz" to 1000.0, "MHz" to 1e6, "GHz" to 1e9
        ),
        "角度" to linkedMapOf("rad" to 1.0, "deg" to PI / 180.0, "grad" to PI / 200.0),
        "电荷" to linkedMapOf("C" to 1.0, "mC" to 0.001, "μC" to 1e-6, "e" to PhysConstants.e)
    )

    fun unitsOf(group: String): List<String> = groups[group]?.keys?.toList() ?: emptyList()

    fun convert(value: Double, group: String, from: String, to: String): Double? {
        val table = groups[group] ?: return null
        val f = table[from] ?: return null
        val t = table[to] ?: return null
        return value * f / t
    }

    /** 温度单独处理（存在零点偏移，非纯比例） */
    fun convertTemperature(value: Double, from: String, to: String): Double? {
        val k = when (from) {
            "℃" -> value + 273.15
            "℉" -> (value - 32) * 5.0 / 9.0 + 273.15
            "K" -> value
            else -> return null
        }
        return when (to) {
            "℃" -> k - 273.15
            "℉" -> (k - 273.15) * 9.0 / 5.0 + 32
            "K" -> k
            else -> null
        }
    }
}

// ==================== 公式求解器 ====================
data class Field(val key: String, val label: String, val unit: String)

/**
 * 每个公式给出「任意字段作未知量」的显式反解。
 * solve(known, missing) -> 未知量数值；无解/越界返回 null 或 NaN。
 */
data class FormulaSpec(
    val group: String,
    val id: String,
    val title: String,
    val expr: String,
    val fields: List<Field>,
    val note: String = "",
    val solve: (Map<String, Double>, String) -> Double?
)

object PhysicsFormulas {
    val groupOrder = listOf("运动学", "力学", "电磁", "热学", "波与光")

    val all: List<FormulaSpec> = listOf(
        // ---------------- 运动学 ----------------
        FormulaSpec("运动学", "kin_v", "匀变速 · 末速度", "v = v₀ + a·t",
            listOf(Field("v", "末速度 v", "m/s"), Field("v0", "初速度 v₀", "m/s"),
                Field("a", "加速度 a", "m/s²"), Field("t", "时间 t", "s")),
            solve = { k, m ->
                fun d(s: String) = k.getValue(s)
                when (m) {
                "v" -> d("v0") + d("a") * d("t")
                "v0" -> d("v") - d("a") * d("t")
                "a" -> (d("v") - d("v0")) / d("t")
                "t" -> (d("v") - d("v0")) / d("a")
                else -> null } }),

        FormulaSpec("运动学", "kin_s", "匀变速 · 位移", "s = v₀t + ½a·t²",
            listOf(Field("s", "位移 s", "m"), Field("v0", "初速度 v₀", "m/s"),
                Field("a", "加速度 a", "m/s²"), Field("t", "时间 t", "s")),
            note = "求 t 取正根（二次方程）",
            solve = { k, m ->
                fun d(s: String) = k.getValue(s)
                when (m) {
                "s" -> d("v0") * d("t") + 0.5 * d("a") * d("t") * d("t")
                "v0" -> (d("s") - 0.5 * d("a") * d("t") * d("t")) / d("t")
                "a" -> 2 * (d("s") - d("v0") * d("t")) / (d("t") * d("t"))
                "t" -> { val a = d("a"); val v0 = d("v0"); val s = d("s")
                    if (abs(a) < 1e-12) s / v0 else (-v0 + sqrt(v0 * v0 + 2 * a * s)) / a }
                else -> null } }),

        FormulaSpec("运动学", "kin_v2", "速度位移关系", "v² = v₀² + 2a·s",
            listOf(Field("v", "末速度 v", "m/s"), Field("v0", "初速度 v₀", "m/s"),
                Field("a", "加速度 a", "m/s²"), Field("s", "位移 s", "m")),
            solve = { k, m ->
                fun d(s: String) = k.getValue(s)
                when (m) {
                "v" -> sqrt(d("v0") * d("v0") + 2 * d("a") * d("s"))
                "v0" -> sqrt(d("v") * d("v") - 2 * d("a") * d("s"))
                "a" -> (d("v") * d("v") - d("v0") * d("v0")) / (2 * d("s"))
                "s" -> (d("v") * d("v") - d("v0") * d("v0")) / (2 * d("a"))
                else -> null } }),

        FormulaSpec("运动学", "free_fall", "自由落体", "h = ½g·t²",
            listOf(Field("h", "下落高度 h", "m"), Field("t", "时间 t", "s")),
            note = "g 取标准值 9.80665 m/s²，忽略空气阻力",
            solve = { k, m ->
                fun d(s: String) = k.getValue(s)
                when (m) {
                "h" -> 0.5 * PhysConstants.g * d("t") * d("t")
                "t" -> sqrt(2 * d("h") / PhysConstants.g)
                else -> null } }),

        FormulaSpec("运动学", "proj_R", "抛体 · 射程", "R = v₀²·sin(2θ) / g",
            listOf(Field("R", "射程 R", "m"), Field("v0", "初速 v₀", "m/s"),
                Field("theta", "抛射角 θ", "°")),
            note = "角度用度；落点与起点等高",
            solve = { k, m ->
                fun d(s: String) = k.getValue(s)
                when (m) {
                "R" -> d("v0") * d("v0") * sin(2 * Math.toRadians(d("theta"))) / PhysConstants.g
                "v0" -> sqrt(d("R") * PhysConstants.g / sin(2 * Math.toRadians(d("theta"))))
                "theta" -> { val q = d("R") * PhysConstants.g / (d("v0") * d("v0"))
                    if (abs(q) > 1.0) Double.NaN else Math.toDegrees(0.5 * asin(q)) }
                else -> null } }),

        FormulaSpec("运动学", "proj_T", "抛体 · 飞行时间", "T = 2v₀·sinθ / g",
            listOf(Field("T", "飞行时间 T", "s"), Field("v0", "初速 v₀", "m/s"),
                Field("theta", "抛射角 θ", "°")),
            solve = { k, m ->
                fun d(s: String) = k.getValue(s)
                when (m) {
                "T" -> 2 * d("v0") * sin(Math.toRadians(d("theta"))) / PhysConstants.g
                "v0" -> d("T") * PhysConstants.g / (2 * sin(Math.toRadians(d("theta"))))
                "theta" -> { val q = d("T") * PhysConstants.g / (2 * d("v0"))
                    if (abs(q) > 1.0) Double.NaN else Math.toDegrees(asin(q)) }
                else -> null } }),

        // ---------------- 力学 ----------------
        FormulaSpec("力学", "newton2", "牛顿第二定律", "F = m·a",
            listOf(Field("F", "合力 F", "N"), Field("m", "质量 m", "kg"), Field("a", "加速度 a", "m/s²")),
            solve = { k, m ->
                fun d(s: String) = k.getValue(s)
                when (m) {
                "F" -> d("m") * d("a"); "m" -> d("F") / d("a"); "a" -> d("F") / d("m"); else -> null } }),

        FormulaSpec("力学", "ek", "动能", "Eₖ = ½m·v²",
            listOf(Field("Ek", "动能 Eₖ", "J"), Field("m", "质量 m", "kg"), Field("v", "速度 v", "m/s")),
            solve = { k, m ->
                fun d(s: String) = k.getValue(s)
                when (m) {
                "Ek" -> 0.5 * d("m") * d("v") * d("v")
                "m" -> 2 * d("Ek") / (d("v") * d("v"))
                "v" -> sqrt(2 * d("Ek") / d("m")); else -> null } }),

        FormulaSpec("力学", "ep", "重力势能", "Eₚ = m·g·h",
            listOf(Field("Ep", "势能 Eₚ", "J"), Field("m", "质量 m", "kg"), Field("h", "高度 h", "m")),
            solve = { k, m ->
                fun d(s: String) = k.getValue(s)
                when (m) {
                "Ep" -> d("m") * PhysConstants.g * d("h")
                "m" -> d("Ep") / (PhysConstants.g * d("h"))
                "h" -> d("Ep") / (PhysConstants.g * d("m")); else -> null } }),

        FormulaSpec("力学", "momentum", "动量", "p = m·v",
            listOf(Field("p", "动量 p", "kg·m/s"), Field("m", "质量 m", "kg"), Field("v", "速度 v", "m/s")),
            solve = { k, m ->
                fun d(s: String) = k.getValue(s)
                when (m) {
                "p" -> d("m") * d("v"); "m" -> d("p") / d("v"); "v" -> d("p") / d("m"); else -> null } }),

        FormulaSpec("力学", "work", "恒力做功", "W = F·s·cosθ",
            listOf(Field("W", "功 W", "J"), Field("F", "力 F", "N"),
                Field("s", "位移 s", "m"), Field("theta", "夹角 θ", "°")),
            solve = { k, m ->
                fun d(s: String) = k.getValue(s)
                when (m) {
                "W" -> d("F") * d("s") * cos(Math.toRadians(d("theta")))
                "F" -> d("W") / (d("s") * cos(Math.toRadians(d("theta"))))
                "s" -> d("W") / (d("F") * cos(Math.toRadians(d("theta"))))
                "theta" -> { val q = d("W") / (d("F") * d("s"))
                    if (abs(q) > 1.0) Double.NaN else Math.toDegrees(acos(q)) }
                else -> null } }),

        FormulaSpec("力学", "pendulum", "单摆周期", "T = 2π√(L/g)",
            listOf(Field("T", "周期 T", "s"), Field("L", "摆长 L", "m"), Field("g", "重力 g", "m/s²")),
            note = "小角度近似；也可留空 g 反测当地重力加速度",
            solve = { k, m ->
                fun d(s: String) = k.getValue(s)
                when (m) {
                "T" -> 2 * PI * sqrt(d("L") / d("g"))
                "L" -> { val q = d("T") / (2 * PI); d("g") * q * q }
                "g" -> 4 * PI * PI * d("L") / (d("T") * d("T")); else -> null } }),

        FormulaSpec("力学", "gravity", "万有引力", "F = G·m₁m₂ / r²",
            listOf(Field("F", "引力 F", "N"), Field("m1", "质量 m₁", "kg"),
                Field("m2", "质量 m₂", "kg"), Field("r", "距离 r", "m")),
            solve = { k, m ->
                fun d(s: String) = k.getValue(s)
                when (m) {
                "F" -> PhysConstants.G * d("m1") * d("m2") / (d("r") * d("r"))
                "m1" -> d("F") * d("r") * d("r") / (PhysConstants.G * d("m2"))
                "m2" -> d("F") * d("r") * d("r") / (PhysConstants.G * d("m1"))
                "r" -> sqrt(PhysConstants.G * d("m1") * d("m2") / d("F")); else -> null } }),

        FormulaSpec("力学", "collision", "一维完全弹性碰撞", "v₁ = [(m₁−m₂)u₁ + 2m₂u₂]/(m₁+m₂)",
            listOf(Field("m1", "质量 m₁", "kg"), Field("m2", "质量 m₂", "kg"),
                Field("u1", "初速 u₁", "m/s"), Field("u2", "初速 u₂", "m/s"),
                Field("v1", "末速 v₁", "m/s"), Field("v2", "末速 v₂", "m/s")),
            note = "通常留空 v₁ 或 v₂；v₂=[(m₂−m₁)u₂+2m₁u₁]/(m₁+m₂)",
            solve = { k, m ->
                fun d(s: String) = k.getValue(s)
                when (m) {
                "v1" -> ((d("m1") - d("m2")) * d("u1") + 2 * d("m2") * d("u2")) / (d("m1") + d("m2"))
                "v2" -> ((d("m2") - d("m1")) * d("u2") + 2 * d("m1") * d("u1")) / (d("m1") + d("m2"))
                "u1" -> { val den = d("m1") - d("m2")
                    if (abs(den) < 1e-12) Double.NaN
                    else ((d("m1") + d("m2")) * d("v1") - 2 * d("m2") * d("u2")) / den }
                "u2" -> { val den = d("m2") - d("m1")
                    if (abs(den) < 1e-12) Double.NaN
                    else ((d("m1") + d("m2")) * d("v2") - 2 * d("m1") * d("u1")) / den }
                else -> null } }),

        // ---------------- 电磁 ----------------
        FormulaSpec("电磁", "ohm", "欧姆定律", "V = I·R",
            listOf(Field("V", "电压 V", "V"), Field("I", "电流 I", "A"), Field("R", "电阻 R", "Ω")),
            solve = { k, m ->
                fun d(s: String) = k.getValue(s)
                when (m) {
                "V" -> d("I") * d("R"); "I" -> d("V") / d("R"); "R" -> d("V") / d("I"); else -> null } }),

        FormulaSpec("电磁", "r_series", "电阻串联", "R = R₁ + R₂ + R₃",
            listOf(Field("R", "总电阻 R", "Ω"), Field("R1", "R₁", "Ω"),
                Field("R2", "R₂", "Ω"), Field("R3", "R₃", "Ω")),
            solve = { k, m ->
                fun d(s: String) = k.getValue(s)
                when (m) {
                "R" -> d("R1") + d("R2") + d("R3")
                "R1" -> d("R") - d("R2") - d("R3")
                "R2" -> d("R") - d("R1") - d("R3")
                "R3" -> d("R") - d("R1") - d("R2"); else -> null } }),

        FormulaSpec("电磁", "r_parallel", "电阻并联(两支路)", "1/R = 1/R₁ + 1/R₂",
            listOf(Field("R", "总电阻 R", "Ω"), Field("R1", "R₁", "Ω"), Field("R2", "R₂", "Ω")),
            solve = { k, m ->
                fun d(s: String) = k.getValue(s)
                when (m) {
                "R" -> d("R1") * d("R2") / (d("R1") + d("R2"))
                "R1" -> d("R") * d("R2") / (d("R2") - d("R"))
                "R2" -> d("R") * d("R1") / (d("R1") - d("R")); else -> null } }),

        FormulaSpec("电磁", "power", "电功率", "P = V·I",
            listOf(Field("P", "功率 P", "W"), Field("V", "电压 V", "V"), Field("I", "电流 I", "A")),
            solve = { k, m ->
                fun d(s: String) = k.getValue(s)
                when (m) {
                "P" -> d("V") * d("I"); "V" -> d("P") / d("I"); "I" -> d("P") / d("V"); else -> null } }),

        FormulaSpec("电磁", "coulomb", "库仑定律", "F = k·q₁q₂ / r²",
            listOf(Field("F", "静电力 F", "N"), Field("q1", "电荷 q₁", "C"),
                Field("q2", "电荷 q₂", "C"), Field("r", "距离 r", "m")),
            note = "这里 F 取大小；方向由电荷符号判断",
            solve = { k, m ->
                fun d(s: String) = k.getValue(s)
                when (m) {
                "F" -> abs(PhysConstants.kCoulomb * d("q1") * d("q2") / (d("r") * d("r")))
                "q1" -> d("F") * d("r") * d("r") / (PhysConstants.kCoulomb * d("q2"))
                "q2" -> d("F") * d("r") * d("r") / (PhysConstants.kCoulomb * d("q1"))
                "r" -> sqrt(abs(PhysConstants.kCoulomb * d("q1") * d("q2") / d("F"))); else -> null } }),

        // ---------------- 热学 ----------------
        FormulaSpec("热学", "heat", "比热容吸热", "Q = c·m·ΔT",
            listOf(Field("Q", "热量 Q", "J"), Field("c", "比热容 c", "J/(kg·K)"),
                Field("m", "质量 m", "kg"), Field("dT", "温差 ΔT", "K")),
            solve = { k, m ->
                fun d(s: String) = k.getValue(s)
                when (m) {
                "Q" -> d("c") * d("m") * d("dT")
                "c" -> d("Q") / (d("m") * d("dT"))
                "m" -> d("Q") / (d("c") * d("dT"))
                "dT" -> d("Q") / (d("c") * d("m")); else -> null } }),

        FormulaSpec("热学", "ideal_gas", "理想气体状态方程", "P·V = n·R·T",
            listOf(Field("P", "压强 P", "Pa"), Field("V", "体积 V", "L"),
                Field("n", "物质的量 n", "mol"), Field("T", "温度 T", "K")),
            note = "V 以 L 输入，内部换算为 m³；R 取 8.314462618",
            solve = { k, m ->
                fun d(s: String) = k.getValue(s)
                val R = PhysConstants.R
                when (m) {
                "P" -> d("n") * R * d("T") / (d("V") / 1000.0)
                "V" -> d("n") * R * d("T") / d("P") * 1000.0
                "n" -> d("P") * (d("V") / 1000.0) / (R * d("T"))
                "T" -> d("P") * (d("V") / 1000.0) / (d("n") * R); else -> null } }),

        // ---------------- 波与光 ----------------
        FormulaSpec("波与光", "wave", "波速公式", "v = λ·f",
            listOf(Field("v", "波速 v", "m/s"), Field("lambda", "波长 λ", "m"), Field("f", "频率 f", "Hz")),
            solve = { k, m ->
                fun d(s: String) = k.getValue(s)
                when (m) {
                "v" -> d("lambda") * d("f")
                "lambda" -> d("v") / d("f")
                "f" -> d("v") / d("lambda"); else -> null } }),

        FormulaSpec("波与光", "refraction", "折射定律(斯涅尔)", "n₁·sinθ₁ = n₂·sinθ₂",
            listOf(Field("n1", "折射率 n₁", ""), Field("theta1", "入射角 θ₁", "°"),
                Field("n2", "折射率 n₂", ""), Field("theta2", "折射角 θ₂", "°")),
            note = "角度均从法线起算，单位为度",
            solve = { k, m ->
                fun d(s: String) = k.getValue(s)
                when (m) {
                "n1" -> d("n2") * sin(Math.toRadians(d("theta2"))) / sin(Math.toRadians(d("theta1")))
                "n2" -> d("n1") * sin(Math.toRadians(d("theta1"))) / sin(Math.toRadians(d("theta2")))
                "theta1" -> { val q = d("n2") * sin(Math.toRadians(d("theta2"))) / d("n1")
                    if (abs(q) > 1.0) Double.NaN else Math.toDegrees(asin(q)) }
                "theta2" -> { val q = d("n1") * sin(Math.toRadians(d("theta1"))) / d("n2")
                    if (abs(q) > 1.0) Double.NaN else Math.toDegrees(asin(q)) }
                else -> null } }),

        FormulaSpec("波与光", "lens", "薄透镜成像", "1/f = 1/u + 1/v",
            listOf(Field("f", "焦距 f", "cm"), Field("u", "物距 u", "cm"), Field("v", "像距 v", "cm")),
            note = "实物实像取正值；虚像 v 为负",
            solve = { k, m ->
                fun d(s: String) = k.getValue(s)
                when (m) {
                "f" -> 1.0 / (1.0 / d("u") + 1.0 / d("v"))
                "u" -> 1.0 / (1.0 / d("f") - 1.0 / d("v"))
                "v" -> 1.0 / (1.0 / d("f") - 1.0 / d("u")); else -> null } })
    )

    fun byGroup(group: String): List<FormulaSpec> = all.filter { it.group == group }

    /** 统一入口：过滤非法结果，捕获异常 */
    fun solve(spec: FormulaSpec, known: Map<String, Double>, missing: String): Double? = try {
        spec.solve(known, missing)?.takeIf { !it.isNaN() && !it.isInfinite() }
    } catch (e: Exception) { null }
}
