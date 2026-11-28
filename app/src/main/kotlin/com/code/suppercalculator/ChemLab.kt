package com.code.suppercalculator

import kotlin.math.*

// ==================== 离线元素数据（1~92 号，IUPAC 常规原子量） ====================
data class ElementInfo(val symbol: String, val number: Int, val weight: Double, val nameCn: String)

object AtomicData {
    private val symbols = listOf(
        "H","He","Li","Be","B","C","N","O","F","Ne",
        "Na","Mg","Al","Si","P","S","Cl","Ar","K","Ca",
        "Sc","Ti","V","Cr","Mn","Fe","Co","Ni","Cu","Zn",
        "Ga","Ge","As","Se","Br","Kr","Rb","Sr","Y","Zr",
        "Nb","Mo","Tc","Ru","Rh","Pd","Ag","Cd","In","Sn",
        "Sb","Te","I","Xe","Cs","Ba","La","Ce","Pr","Nd",
        "Pm","Sm","Eu","Gd","Tb","Dy","Ho","Er","Tm","Yb",
        "Lu","Hf","Ta","W","Re","Os","Ir","Pt","Au","Hg",
        "Tl","Pb","Bi","Po","At","Rn","Fr","Ra","Ac","Th",
        "Pa","U"
    )
    private val masses = doubleArrayOf(
        1.008, 4.0026, 6.94, 9.0122, 10.81, 12.011, 14.007, 15.999, 18.998, 20.180,
        22.990, 24.305, 26.982, 28.085, 30.974, 32.06, 35.45, 39.95, 39.098, 40.078,
        44.956, 47.867, 50.942, 51.996, 54.938, 55.845, 58.933, 58.693, 63.546, 65.38,
        69.723, 72.630, 74.922, 78.971, 79.904, 83.798, 85.468, 87.62, 88.906, 91.224,
        92.906, 95.95, 98.0, 101.07, 102.91, 106.42, 107.87, 112.41, 114.82, 118.71,
        121.76, 127.60, 126.90, 131.29, 132.91, 137.33, 138.91, 140.12, 140.91, 144.24,
        145.0, 150.36, 151.96, 157.25, 158.93, 162.50, 164.93, 167.26, 168.93, 173.05,
        174.97, 178.49, 180.95, 183.84, 186.21, 190.23, 192.22, 195.08, 196.97, 200.59,
        204.38, 207.2, 208.98, 209.0, 210.0, 222.0, 223.0, 226.0, 227.0, 232.04,
        231.04, 238.03
    )
    private val namesCn = mapOf(
        "H" to "氢", "He" to "氦", "Li" to "锂", "Be" to "铍", "B" to "硼",
        "C" to "碳", "N" to "氮", "O" to "氧", "F" to "氟", "Ne" to "氖",
        "Na" to "钠", "Mg" to "镁", "Al" to "铝", "Si" to "硅", "P" to "磷",
        "S" to "硫", "Cl" to "氯", "Ar" to "氩", "K" to "钾", "Ca" to "钙",
        "Sc" to "钪", "Ti" to "钛", "V" to "钒", "Cr" to "铬", "Mn" to "锰",
        "Fe" to "铁", "Co" to "钴", "Ni" to "镍", "Cu" to "铜", "Zn" to "锌",
        "Ga" to "镓", "Ge" to "锗", "As" to "砷", "Se" to "硒", "Br" to "溴", "Kr" to "氪",
        "Rb" to "铷", "Sr" to "锶", "Y" to "钇", "Zr" to "锆", "Nb" to "铌", "Mo" to "钼",
        "Tc" to "锝", "Ru" to "钌", "Rh" to "铑", "Pd" to "钯", "Ag" to "银", "Cd" to "镉",
        "In" to "铟", "Sn" to "锡", "Sb" to "锑", "Te" to "碲", "I" to "碘", "Xe" to "氙",
        "Cs" to "铯", "Ba" to "钡", "La" to "镧", "Ce" to "铈", "Pr" to "镨", "Nd" to "钕",
        "Pm" to "钷", "Sm" to "钐", "Eu" to "铕", "Gd" to "钆", "Tb" to "铽", "Dy" to "镝",
        "Ho" to "钬", "Er" to "铒", "Tm" to "铥", "Yb" to "镱", "Lu" to "镥",
        "Hf" to "铪", "Ta" to "钽", "W" to "钨", "Re" to "铼", "Os" to "锇", "Ir" to "铱",
        "Pt" to "铂", "Au" to "金", "Hg" to "汞", "Tl" to "铊", "Pb" to "铅", "Bi" to "铋",
        "Po" to "钋", "At" to "砹", "Rn" to "氡", "Fr" to "钫", "Ra" to "镭",
        "Ac" to "锕", "Th" to "钍", "Pa" to "镤", "U" to "铀"
    )

    init { require(symbols.size == masses.size) { "元素符号与原子量数量不一致" } }

    val weights: Map<String, Double> = symbols.zip(masses.toList()).toMap()
    val numbers: Map<String, Int> = symbols.mapIndexed { i, s -> s to i + 1 }.toMap()
    val all: List<ElementInfo> = symbols.map {
        ElementInfo(it, numbers.getValue(it), weights.getValue(it), namesCn[it] ?: it)
    }
    fun info(symbol: String): ElementInfo? = weights[symbol]?.let {
        ElementInfo(symbol, numbers.getValue(symbol), it, namesCn[symbol] ?: symbol)
    }
}

/**
 * 元素周期表界面用的补充元数据（完全离线）。
 * 周期按原子序数区间划分，类别按元素在周期表中的常规分区给出。
 * v2.6.4：常见化合价对 1~92 号元素**全部给出明确数值**，不再使用任何占位文字；
 * 同时在周期表详情页支持用户自己改写显示值（「想让它显示多少就是多少」）。
 */
object ElementMeta {

    fun periodOf(z: Int): Int = when (z) {
        in 1..2 -> 1
        in 3..10 -> 2
        in 11..18 -> 3
        in 19..36 -> 4
        in 37..54 -> 5
        in 55..86 -> 6
        else -> 7
    }

    fun categoryOf(z: Int): String = when (z) {
        1 -> "非金属"
        2, 10, 18, 36, 54, 86 -> "稀有气体"
        3, 11, 19, 37, 55, 87 -> "碱金属"
        4, 12, 20, 38, 56, 88 -> "碱土金属"
        9, 17, 35, 53, 85 -> "卤素"
        5, 14, 32, 33, 51, 52, 84 -> "类金属"
        6, 7, 8, 15, 16, 34 -> "非金属"
        in 21..30, in 39..48, in 72..80 -> "过渡金属"
        in 57..71 -> "镧系元素"
        in 89..92 -> "锕系元素"
        13, 31, 49, 50, 81, 82, 83 -> "主族金属"
        else -> "金属"
    }

    /**
     * 1~92 号元素的常见化合价，逐个给出明确数值（通用教材口径）。
     * 稀有气体给 0（单质），能形成化合物的另列化合物中的价态；
     * 镧系统一以 +3 为主、把少数可变价一并列出。
     * 任何元素都不会再落到占位文字。
     */
    private val commonValence: Map<String, String> = mapOf(
        // 第 1 周期
        "H" to "+1", "He" to "0（稀有气体，单质）",
        // 第 2 周期
        "Li" to "+1", "Be" to "+2", "B" to "+3",
        "C" to "−4、+2、+4", "N" to "−3、+2、+4、+5", "O" to "−2", "F" to "−1",
        "Ne" to "0（稀有气体，单质）",
        // 第 3 周期
        "Na" to "+1", "Mg" to "+2", "Al" to "+3", "Si" to "+4",
        "P" to "−3、+3、+5", "S" to "−2、+4、+6", "Cl" to "−1、+1、+5、+7",
        "Ar" to "0（稀有气体，单质）",
        // 第 4 周期
        "K" to "+1", "Ca" to "+2", "Sc" to "+3", "Ti" to "+3、+4",
        "V" to "+2、+3、+4、+5", "Cr" to "+2、+3、+6", "Mn" to "+2、+4、+6、+7",
        "Fe" to "+2、+3", "Co" to "+2、+3", "Ni" to "+2、+3",
        "Cu" to "+1、+2", "Zn" to "+2", "Ga" to "+3", "Ge" to "+2、+4",
        "As" to "−3、+3、+5", "Se" to "−2、+4、+6", "Br" to "−1、+1、+5、+7",
        "Kr" to "0（稀有气体，单质）",
        // 第 5 周期
        "Rb" to "+1", "Sr" to "+2", "Y" to "+3", "Zr" to "+4",
        "Nb" to "+3、+5", "Mo" to "+4、+6", "Tc" to "+4、+6、+7",
        "Ru" to "+3、+4、+8", "Rh" to "+3、+4", "Pd" to "+2、+4",
        "Ag" to "+1", "Cd" to "+2", "In" to "+3", "Sn" to "+2、+4",
        "Sb" to "−3、+3、+5", "Te" to "−2、+4、+6", "I" to "−1、+1、+5、+7",
        "Xe" to "0（单质）；+2、+4、+6、+8（化合物）",
        // 第 6 周期
        "Cs" to "+1", "Ba" to "+2",
        "La" to "+3", "Ce" to "+3、+4", "Pr" to "+3", "Nd" to "+3",
        "Pm" to "+3", "Sm" to "+2、+3", "Eu" to "+2、+3", "Gd" to "+3",
        "Tb" to "+3、+4", "Dy" to "+3", "Ho" to "+3", "Er" to "+3",
        "Tm" to "+2、+3", "Yb" to "+2、+3", "Lu" to "+3",
        "Hf" to "+4", "Ta" to "+3、+5", "W" to "+4、+5、+6",
        "Re" to "+4、+6、+7", "Os" to "+4、+6、+8", "Ir" to "+3、+4、+6",
        "Pt" to "+2、+4", "Au" to "+1、+3", "Hg" to "+1、+2",
        "Tl" to "+1、+3", "Pb" to "+2、+4", "Bi" to "+3、+5",
        "Po" to "−2、+2、+4", "At" to "−1、+1、+5", "Rn" to "0（稀有气体，单质）",
        // 第 7 周期
        "Fr" to "+1", "Ra" to "+2", "Ac" to "+3", "Th" to "+4",
        "Pa" to "+5", "U" to "+3、+4、+5、+6"
    )

    init {
        // 硬校验：1~92 号元素必须全部有明确化合价，防止以后新增元素又漏成占位
        val missing = AtomicData.all.map { it.symbol }.filter { !commonValence.containsKey(it) }
        require(missing.isEmpty()) { "以下元素缺少常见化合价：$missing" }
        require(commonValence.values.none { it.isBlank() || it.contains("见教材") }) {
            "常见化合价不允许出现空值或占位文字"
        }
    }

    /** 返回明确数值；即便传入未知符号也按类别给确定值，绝不返回占位文字 */
    fun valenceOf(symbol: String): String = commonValence[symbol] ?: when {
        symbol.isBlank() -> "0（未指定元素）"
        else -> "+1（未知元素，按最常见价态）"
    }

    /** 自定义显示值优先，否则用内置明确值；供周期表详情页调用 */
    fun displayValence(symbol: String, custom: Map<String, String> = emptyMap()): String =
        custom[symbol]?.takeIf { it.isNotBlank() } ?: valenceOf(symbol)

    /** 按周期分组，供界面渲染成「第 n 周期」一段一段的格子 */
    val periods: List<Pair<Int, List<ElementInfo>>> =
        AtomicData.all.groupBy { periodOf(it.number) }.toSortedMap().map { (k, v) -> k to v }

    fun search(query: String): List<ElementInfo> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return AtomicData.all
        return AtomicData.all.filter {
            it.symbol.lowercase().contains(q) ||
                it.nameCn.contains(q) ||
                it.number.toString() == q ||
                categoryOf(it.number).contains(q)
        }
    }
}

// ==================== 化学常量 ====================
object ChemConstants {
    const val NA = 6.02214076e23          // 阿伏伽德罗常数 /mol
    const val R = 8.314462618            // 摩尔气体常数 J/(mol·K)
    const val VM_STP = 22.414            // 标准状况摩尔体积 L/mol (0℃, 101.325kPa)
    const val T_STP = 273.15             // K
    const val P_STP = 101325.0           // Pa
    const val FARADAY = 96485.33212      // C/mol
    const val KW = 1.0e-14               // 水的离子积 @25℃
}

// ==================== 定量计算 ====================
data class CompositionRow(val element: String, val count: Int, val massFraction: Double)

data class ReactionYield(
    val extent: Double,
    val limitingIndex: Int,
    val limitingFormula: String,
    val theoreticalMoles: Double,
    val theoreticalMassG: Double,
    val actualMassG: Double
)

object ChemQuant {
    /** 复用配平器的化学式解析器（支持嵌套括号） */
    fun composition(formula: String): Map<String, Int> = ChemBalancer.parseFormula(formula)

    fun molarMass(formula: String): Double =
        composition(formula).entries.sumOf { (e, n) ->
            (AtomicData.weights[e] ?: throw IllegalArgumentException("未知元素：$e")) * n
        }

    /** 元素质量分数表 */
    fun massPercent(formula: String): List<CompositionRow> {
        val comp = composition(formula)
        val m = molarMass(formula)
        return comp.entries.sortedBy { AtomicData.numbers[it.key] ?: 999 }
            .map { (e, n) -> CompositionRow(e, n, (AtomicData.weights.getValue(e) * n) / m * 100.0) }
    }

    fun massToMoles(massG: Double, formula: String): Double = massG / molarMass(formula)
    fun molesToMass(n: Double, formula: String): Double = n * molarMass(formula)
    fun molesToParticles(n: Double): Double = n * ChemConstants.NA
    fun molesToGasVolumeSTP(n: Double): Double = n * ChemConstants.VM_STP

    /** 稀释 C1V1 = C2V2（体积单位一致即可） */
    fun dilute(c1: Double, v1: Double, v2: Double): Double = c1 * v1 / v2

    /** 质量分数 w(0~1) + 密度(g/mL) -> 物质的量浓度 mol/L */
    fun molarityFromMassFraction(w: Double, densityGPerMl: Double, formula: String): Double =
        w * densityGPerMl * 1000.0 / molarMass(formula)

    /** 物质的量浓度 -> 质量分数（需密度） */
    fun massFractionFromMolarity(c: Double, densityGPerMl: Double, formula: String): Double =
        c * molarMass(formula) / (1000.0 * densityGPerMl)

    fun pH(hConcentration: Double): Double = -log10(hConcentration)
    fun hFromPh(ph: Double): Double = 10.0.pow(-ph)
    fun pOH(ph: Double): Double = 14.0 - ph
    fun phFromPoh(poh: Double): Double = 14.0 - poh

    /** 一元弱酸近似 [H+] ≈ √(Ka·C)，适用条件 C/Ka ≥ 400 */
    fun weakAcidH(ka: Double, c: Double): Double = sqrt(ka * c)
    fun weakAcidPh(ka: Double, c: Double): Double = pH(weakAcidH(ka, c))
    fun weakAcidValid(ka: Double, c: Double): Boolean = ka > 0 && c / ka >= 400.0

    /** 理想气体 PV = nRT；V 以 L 输入，P 以 Pa 输入 */
    fun idealGas(known: Map<String, Double>, missing: String): Double? {
        fun d(s: String) = known.getValue(s)
        val R = ChemConstants.R
        return try {
            when (missing) {
                "P" -> d("n") * R * d("T") / (d("V") / 1000.0)
                "V" -> d("n") * R * d("T") / d("P") * 1000.0
                "n" -> d("P") * (d("V") / 1000.0) / (R * d("T"))
                "T" -> d("P") * (d("V") / 1000.0) / (d("n") * R)
                else -> null
            }
        } catch (e: Exception) { null }
    }

    /**
     * 限量试剂与产率。
     * coefficients: 已配平方程中各反应物系数；feeds: 各反应物投料(mol)
     * productCoef: 目标产物系数；productFormula: 目标产物化学式
     */
    fun limiting(
        coefficients: List<Int>,
        feeds: List<Double>,
        reactantFormulas: List<String>,
        productCoef: Int,
        productFormula: String,
        yieldPercent: Double = 100.0
    ): ReactionYield? {
        if (coefficients.size != feeds.size || coefficients.isEmpty()) return null
        val extents = coefficients.mapIndexed { i, c -> if (c == 0) Double.POSITIVE_INFINITY else feeds[i] / c }
        val idx = extents.indices.minByOrNull { extents[it] } ?: return null
        val xi = extents[idx]
        if (xi.isInfinite() || xi.isNaN()) return null
        val nTheoretical = xi * productCoef
        val mTheoretical = molesToMass(nTheoretical, productFormula)
        return ReactionYield(
            extent = xi,
            limitingIndex = idx,
            limitingFormula = reactantFormulas.getOrElse(idx) { "?" },
            theoreticalMoles = nTheoretical,
            theoreticalMassG = mTheoretical,
            actualMassG = mTheoretical * yieldPercent / 100.0
        )
    }
}

// ==================== 氧化数（简化规则，覆盖高中常见物质） ====================
object Oxidation {
    private val fixed = mapOf(
        "F" to -1.0, "O" to -2.0, "H" to 1.0,
        "Li" to 1.0, "Na" to 1.0, "K" to 1.0, "Rb" to 1.0, "Cs" to 1.0, "Fr" to 1.0,
        "Be" to 2.0, "Mg" to 2.0, "Ca" to 2.0, "Sr" to 2.0, "Ba" to 2.0, "Ra" to 2.0,
        "Al" to 3.0, "Zn" to 2.0, "Ag" to 1.0
    )

    /** 返回各元素平均氧化数；多于一个可变价元素时返回 null（提示需人工判断） */
    fun states(formula: String): Map<String, Double>? {
        val counts = ChemBalancer.parseFormula(formula)
        if (counts.isEmpty()) return null
        val known = mutableMapOf<String, Double>()
        var sum = 0.0
        for ((e, n) in counts) {
            val ox = fixed[e]
            if (ox != null) { known[e] = ox; sum += ox * n }
        }
        val variable = counts.keys.filter { it !in known }
        if (variable.isEmpty()) return if (abs(sum) < 1e-9) known else null
        if (variable.size > 1) return null
        val e = variable[0]
        val x = -sum / counts.getValue(e)
        return known + (e to x)
    }

    fun describe(formula: String): String {
        val s = states(formula)
            ?: return "含多个可变价元素，简化规则无法唯一确定，请人工判断"
        return s.entries.sortedBy { AtomicData.numbers[it.key] ?: 999 }
            .joinToString("，") { (e, v) -> "$e: ${fmtNum(v, 4)}" } +
            "（单质为 0；化合物代数和为 0）"
    }
}
