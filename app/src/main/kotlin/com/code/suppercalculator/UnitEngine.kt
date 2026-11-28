package com.code.suppercalculator

import java.util.Locale
import kotlin.math.*

/**
 * v2.2 量纲与单位引擎
 * 把「物理量的量」和「单位的写法」分开：所有 Quantity 内部一律存 SI 值，
 * 显示时再换回最合适的单位。这样 mol/L、Pa、J、eV、km/h 才能跨科打通。
 */

/** 7 个 SI 基本量纲的指数：长度、质量、时间、电流、温度、物质的量、发光强度 */
data class Dim(
    val L: Int = 0, val M: Int = 0, val T: Int = 0,
    val I: Int = 0, val Th: Int = 0, val N: Int = 0, val J: Int = 0
) {
    operator fun plus(o: Dim) = Dim(L + o.L, M + o.M, T + o.T, I + o.I, Th + o.Th, N + o.N, J + o.J)
    operator fun minus(o: Dim) = Dim(L - o.L, M - o.M, T - o.T, I - o.I, Th - o.Th, N - o.N, J - o.J)
    operator fun times(k: Int) = Dim(L * k, M * k, T * k, I * k, Th * k, N * k, J * k)

    override fun toString(): String {
        val parts = mutableListOf<String>()
        fun add(exp: Int, name: String, neg: String) {
            if (exp > 0) parts += if (exp == 1) name else "$name^$exp"
            else if (exp < 0) parts += if (exp == -1) neg else "$neg^${-exp}"
        }
        add(L, "长度", "1/长度"); add(M, "质量", "1/质量"); add(T, "时间", "1/时间")
        add(I, "电流", "1/电流"); add(Th, "温度", "1/温度"); add(N, "物质的量", "1/物质的量")
        add(J, "光强", "1/光强")
        return if (parts.isEmpty()) "无量纲" else parts.joinToString("·")
    }

    companion object {
        val NONE = Dim()
        val LENGTH = Dim(L = 1)
        val MASS = Dim(M = 1)
        val TIME = Dim(T = 1)
        val TEMPERATURE = Dim(Th = 1)
        val AMOUNT = Dim(N = 1)
        val CURRENT = Dim(I = 1)
        val VELOCITY = Dim(L = 1, T = -1)
        val ACCELERATION = Dim(L = 1, T = -2)
        val FORCE = Dim(L = 1, M = 1, T = -2)
        val ENERGY = Dim(L = 2, M = 1, T = -2)
        val POWER = Dim(L = 2, M = 1, T = -3)
        val PRESSURE = Dim(L = -1, M = 1, T = -2)
        val VOLUME = Dim(L = 3)
        val CONCENTRATION = Dim(L = -3, N = 1)
        val FREQUENCY = Dim(T = -1)
        val CHARGE = Dim(T = 1, I = 1)
    }
}

/**
 * 单位定义。
 * 「读入」：SI值 = 数值 × factor + offset；「输出」：数值 = (SI值 − offset) / factor。
 * offset 只给 ℃ / ℉ 这类有零点偏移的温度单位使用。
 */
data class UnitDef(
    val key: String, val cn: String, val factor: Double,
    val dim: Dim, val group: String, val offset: Double = 0.0
)

/** 内部一律以 SI 基准单位存储 */
data class Quantity(val siValue: Double, val dim: Dim) {
    operator fun plus(o: Quantity): Quantity {
        require(dim == o.dim) { "量纲不同，不能相加：${dim} 与 ${o.dim}" }
        return Quantity(siValue + o.siValue, dim)
    }
    operator fun minus(o: Quantity): Quantity {
        require(dim == o.dim) { "量纲不同，不能相减" }
        return Quantity(siValue - o.siValue, dim)
    }
    operator fun times(o: Quantity) = Quantity(siValue * o.siValue, dim + o.dim)
    operator fun div(o: Quantity) = Quantity(siValue / o.siValue, dim - o.dim)
    operator fun times(k: Double) = Quantity(siValue * k, dim)
    operator fun div(k: Double) = Quantity(siValue / k, dim)

    /** 换算到指定单位的数值 */
    fun inUnit(u: UnitDef): Double {
        require(u.dim == dim) { "量纲不匹配：${dim} 无法换成 ${u.cn}" }
        return (siValue - u.offset) / u.factor
    }

    fun textIn(u: UnitDef, digits: Int = 6): String =
        "${fmtNum(inUnit(u), digits)} ${u.cn}"

    /** 量纲是否一致（用于校验公式两边） */
    fun sameDim(o: Quantity) = dim == o.dim
}

object UnitEngine {
    val units: List<UnitDef> = listOf(
        // 长度
        UnitDef("m", "米", 1.0, Dim.LENGTH, "长度"),
        UnitDef("km", "千米", 1000.0, Dim.LENGTH, "长度"),
        UnitDef("cm", "厘米", 0.01, Dim.LENGTH, "长度"),
        UnitDef("mm", "毫米", 0.001, Dim.LENGTH, "长度"),
        UnitDef("nm", "纳米", 1e-9, Dim.LENGTH, "长度"),
        // 质量
        UnitDef("kg", "千克", 1.0, Dim.MASS, "质量"),
        UnitDef("g", "克", 0.001, Dim.MASS, "质量"),
        UnitDef("mg", "毫克", 1e-6, Dim.MASS, "质量"),
        UnitDef("t", "吨", 1000.0, Dim.MASS, "质量"),
        // 时间
        UnitDef("s", "秒", 1.0, Dim.TIME, "时间"),
        UnitDef("min", "分钟", 60.0, Dim.TIME, "时间"),
        UnitDef("h", "小时", 3600.0, Dim.TIME, "时间"),
        // 速度 / 加速度
        UnitDef("m/s", "米每秒", 1.0, Dim.VELOCITY, "速度"),
        UnitDef("km/h", "千米每小时", 1.0 / 3.6, Dim.VELOCITY, "速度"),
        UnitDef("m/s²", "米每二次方秒", 1.0, Dim.ACCELERATION, "加速度"),
        // 力 / 能量 / 功率 / 压强
        UnitDef("N", "牛", 1.0, Dim.FORCE, "力"),
        UnitDef("J", "焦", 1.0, Dim.ENERGY, "能量"),
        UnitDef("kJ", "千焦", 1000.0, Dim.ENERGY, "能量"),
        UnitDef("eV", "电子伏", PhysConstants.e, Dim.ENERGY, "能量"),
        UnitDef("kWh", "千瓦时", 3.6e6, Dim.ENERGY, "能量"),
        UnitDef("W", "瓦", 1.0, Dim.POWER, "功率"),
        UnitDef("kW", "千瓦", 1000.0, Dim.POWER, "功率"),
        UnitDef("Pa", "帕", 1.0, Dim.PRESSURE, "压强"),
        UnitDef("kPa", "千帕", 1000.0, Dim.PRESSURE, "压强"),
        UnitDef("atm", "标准大气压", PhysConstants.atm, Dim.PRESSURE, "压强"),
        // 体积 / 浓度 / 物质的量
        UnitDef("L", "升", 0.001, Dim.VOLUME, "体积"),
        UnitDef("mL", "毫升", 1e-6, Dim.VOLUME, "体积"),
        UnitDef("m³", "立方米", 1.0, Dim.VOLUME, "体积"),
        UnitDef("mol/L", "摩尔每升", 1000.0, Dim.CONCENTRATION, "浓度"),
        UnitDef("mol/m³", "摩尔每立方米", 1.0, Dim.CONCENTRATION, "浓度"),
        UnitDef("mol", "摩尔", 1.0, Dim.AMOUNT, "物质的量"),
        UnitDef("mmol", "毫摩尔", 0.001, Dim.AMOUNT, "物质的量"),
        // 温度 / 电荷 / 频率
        UnitDef("K", "开尔文", 1.0, Dim.TEMPERATURE, "温度"),
        UnitDef("℃", "摄氏度", 1.0, Dim.TEMPERATURE, "温度", offset = 273.15),
        UnitDef("℉", "华氏度", 5.0 / 9.0, Dim.TEMPERATURE, "温度", offset = 273.15 - 32 * 5.0 / 9.0),
        UnitDef("C", "库仑", 1.0, Dim.CHARGE, "电荷"),
        UnitDef("Hz", "赫兹", 1.0, Dim.FREQUENCY, "频率"),
        UnitDef("kHz", "千赫", 1000.0, Dim.FREQUENCY, "频率")
    )

    private val byKey = units.associateBy { it.key }

    fun find(key: String): UnitDef? = byKey[key.trim()]

    fun unitsOf(group: String): List<UnitDef> = units.filter { it.group == group }

    val groups: List<String> = units.map { it.group }.distinct()

    /** 由「数值 + 单位名」构造 Quantity */
    fun q(value: Double, unitKey: String): Quantity {
        val u = find(unitKey) ?: throw IllegalArgumentException("未知单位：$unitKey")
        return Quantity(value * u.factor + u.offset, u.dim)
    }

    /**
     * 解析带单位的输入，如 "36 km/h"、"2.5 mol/L"、"300 K"、"5 L"。
     * 支持复合写法 A/B（量纲相除）；解析不了返回 null。
     */
    fun parse(text: String): Quantity? {
        val t = text.trim()
        if (t.isEmpty()) return null
        val m = Regex("""^([+-]?\d+(?:\.\d+)?(?:[eE][+-]?\d+)?)\s*(.+)$""").find(t) ?: return null
        val value = m.groupValues[1].toDoubleOrNull() ?: return null
        val unitStr = m.groupValues[2].trim().replace(" ", "")
        if (unitStr.isEmpty()) return Quantity(value, Dim.NONE)

        val whole = find(unitStr)
        if (whole != null) return q(value, whole.key)

        if (unitStr.contains("/")) {
            val parts = unitStr.split("/")
            if (parts.size == 2) {
                val num = find(parts[0]); val den = find(parts[1])
                if (num != null && den != null) {
                    return Quantity(value * num.factor / den.factor, num.dim - den.dim)
                }
            }
        }
        return null
    }

    /** 同量纲内自动挑一个让数字落在 1~1000 的单位 */
    fun bestUnit(q: Quantity): UnitDef? {
        val candidates = units.filter { it.dim == q.dim && it.factor > 0 && it.offset == 0.0 }
        return candidates.minByOrNull { u ->
            val v = abs(q.inUnit(u))
            if (v == 0.0) 0.0 else abs(Math.log10(v) - 2.0)   // 目标量级 ~100
        }
    }

    /** 自动换算并生成中文句子 */
    fun autoText(q: Quantity, digits: Int = 6): String {
        val u = bestUnit(q) ?: return "${fmtNum(q.siValue, digits)}（SI 基准单位）"
        return "${fmtNum(q.inUnit(u), digits)} ${u.cn}（${q.dim}）"
    }

    /** 直接换算：convert("36 km/h", "m/s") */
    fun convert(text: String, toKey: String): String {
        val q = parse(text) ?: return "无法解析输入，请写成「36 km/h」这种带单位的形式"
        val to = find(toKey) ?: return "未知目标单位：$toKey"
        if (q.dim != to.dim) return "量纲不同，不能换算：${q.dim} → ${to.dim}"
        return "${text.trim()} = ${fmtNum(q.inUnit(to), 8)} ${to.cn}"
    }

    /** 量纲校验：判断两个带单位表达式是否同类量 */
    fun dimensionCheck(a: String, b: String): String {
        val qa = parse(a) ?: return "左侧无法解析"
        val qb = parse(b) ?: return "右侧无法解析"
        return if (qa.dim == qb.dim) "量纲一致：${qa.dim}" else "量纲不一致：左侧 ${qa.dim}，右侧 ${qb.dim}"
    }
}

/** 跨学科桥梁：把化学的量接到物理的公式上（不是纯单位换算，需要物理定律） */
object ScienceBridge {
    /** 物质的量浓度 → 理想气体压强（Pa），c 单位 mol/L，T 单位 K */
    fun concentrationToPressure(cMolPerL: Double, tK: Double): Double =
        cMolPerL * 1000.0 * PhysConstants.R * tK

    /** 压强 → 物质的量浓度（mol/L） */
    fun pressureToConcentration(pPa: Double, tK: Double): Double =
        pPa / (PhysConstants.R * tK) / 1000.0

    /** 摩尔能量(kJ/mol) × 物质的量(mol) → 总能量(J) */
    fun molarEnergyToJoules(kJPerMol: Double, n: Double): Double = kJPerMol * 1000.0 * n

    /** 焦耳 → 电子伏 */
    fun joulesToElectronVolt(j: Double): Double = j / PhysConstants.e

    /** 热量(J) → 水温升(K)，c 单位 J/(kg·K)，m 单位 kg */
    fun heatToTemperatureRise(qJ: Double, c: Double, mKg: Double): Double = qJ / (c * mKg)

    /** 电荷(C) → 转移电子的物质的量(mol) */
    fun chargeToElectronMoles(coulomb: Double): Double = coulomb / ChemConstants.FARADAY

    /** 光子波长(m) → 单个光子能量(J) */
    fun photonEnergyFromWavelength(lambdaM: Double): Double = PhysConstants.h * PhysConstants.c / lambdaM
}
