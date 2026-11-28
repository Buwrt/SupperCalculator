package com.code.suppercalculator

// v2.0：元素白名单统一改为引用 AtomicData（离线周期表 1~92），避免两处数据不一致
val validElements: Set<String> get() = AtomicData.weights.keys

// 常见气体集合（生成物包含这些则单独标注 ↑，不再插进化学方程式里）
val commonGases = setOf("H2", "O2", "N2", "Cl2", "CO2", "SO2", "NH3", "CH4", "NO", "NO2", "H2S")

// 常见沉淀集合（生成物包含这些则单独标注 ↓）
val commonPrecipitates = setOf("AgCl", "BaSO4", "CaCO3", "BaCO3", "Cu(OH)2", "Fe(OH)3", "Mg(OH)2", "Al(OH)3", "Ag2CO3", "BaSO3")

/** 常见物质中文名，用于把配平结果讲成人话 */
val SUBSTANCE_CN: Map<String, String> = mapOf(
    "H2" to "氢气",
    "O2" to "氧气",
    "N2" to "氮气",
    "Cl2" to "氯气",
    "O3" to "臭氧",
    "CO" to "一氧化碳",
    "CO2" to "二氧化碳",
    "SO2" to "二氧化硫",
    "SO3" to "三氧化硫",
    "NO" to "一氧化氮",
    "NO2" to "二氧化氮",
    "NH3" to "氨气",
    "CH4" to "甲烷",
    "C2H6" to "乙烷",
    "C2H4" to "乙烯",
    "C2H2" to "乙炔",
    "C2H5OH" to "乙醇",
    "H2O" to "水",
    "H2O2" to "过氧化氢",
    "H2S" to "硫化氢",
    "HCl" to "氯化氢（盐酸）",
    "H2SO4" to "硫酸",
    "HNO3" to "硝酸",
    "H2CO3" to "碳酸",
    "H3PO4" to "磷酸",
    "NaOH" to "氢氧化钠",
    "KOH" to "氢氧化钾",
    "Ca(OH)2" to "氢氧化钙（熟石灰）",
    "Cu(OH)2" to "氢氧化铜",
    "Fe(OH)3" to "氢氧化铁",
    "Mg(OH)2" to "氢氧化镁",
    "Al(OH)3" to "氢氧化铝",
    "Ba(OH)2" to "氢氧化钡",
    "NaCl" to "氯化钠",
    "KCl" to "氯化钾",
    "CaCl2" to "氯化钙",
    "MgCl2" to "氯化镁",
    "BaCl2" to "氯化钡",
    "FeCl2" to "氯化亚铁",
    "FeCl3" to "氯化铁",
    "ZnCl2" to "氯化锌",
    "AgCl" to "氯化银",
    "CuCl2" to "氯化铜",
    "NH4Cl" to "氯化铵",
    "CaCO3" to "碳酸钙",
    "Na2CO3" to "碳酸钠",
    "NaHCO3" to "碳酸氢钠",
    "K2CO3" to "碳酸钾",
    "BaCO3" to "碳酸钡",
    "Ag2CO3" to "碳酸银",
    "MgCO3" to "碳酸镁",
    "Na2SO4" to "硫酸钠",
    "BaSO4" to "硫酸钡",
    "CuSO4" to "硫酸铜",
    "FeSO4" to "硫酸亚铁",
    "ZnSO4" to "硫酸锌",
    "K2SO4" to "硫酸钾",
    "CaSO4" to "硫酸钙",
    "Ag2SO4" to "硫酸银",
    "AgNO3" to "硝酸银",
    "NaNO3" to "硝酸钠",
    "KNO3" to "硝酸钾",
    "Cu(NO3)2" to "硝酸铜",
    "KMnO4" to "高锰酸钾",
    "K2MnO4" to "锰酸钾",
    "KClO3" to "氯酸钾",
    "MnO2" to "二氧化锰",
    "CaO" to "氧化钙（生石灰）",
    "MgO" to "氧化镁",
    "CuO" to "氧化铜",
    "Fe2O3" to "氧化铁",
    "Fe3O4" to "四氧化三铁",
    "Al2O3" to "氧化铝",
    "SiO2" to "二氧化硅",
    "ZnO" to "氧化锌",
    "P2O5" to "五氧化二磷",
    "Fe" to "铁",
    "Cu" to "铜",
    "Zn" to "锌",
    "Mg" to "镁",
    "Al" to "铝",
    "Na" to "钠",
    "K" to "钾",
    "Ca" to "钙",
    "Ag" to "银",
    "Ba" to "钡",
    "C" to "碳",
    "S" to "硫",
    "P" to "磷",
    "NaClO" to "次氯酸钠",
    "Fe2(SO4)3" to "硫酸铁"
)

/** 配平后的一种物质：系数 + 化学式 + 状态标注（均为结构化数据，界面自己排版） */
data class BalancedSubstance(
    val coefficient: Int,
    val formula: String,
    /** "↑" 气体逸出 / "↓" 沉淀析出 / "" 不标注 */
    val mark: String = ""
)

/**
 * 一条状态标注的中文解释，供结果区的「气体与沉淀标注」卡片逐条展示。
 * 用户问过「↑↓ 这两个符号呢」，光在说明里提一句不够，要列清楚谁标了、为什么标。
 */
data class SubstanceMark(
    val formula: String,
    val nameCn: String,
    val symbol: String,
    val reason: String
)

/**
 * 逐元素守恒校验行：让用户不用自己数原子，就能看见「为什么配平是对的」。
 * 例：Ca(OH)2 + CO2 → CaCO3 + H2O 里，O 左边 4 个、右边 4 个。
 */
data class ElementCheck(
    val symbol: String,
    val nameCn: String,
    val left: Int,
    val right: Int,
    val ok: Boolean = left == right
)

/**
 * 结构化配平结果。
 * 旧版直接返回 "Ca(OH)2 + CO2 ==> CaCO3↓ + H2O" 这种串，
 * 界面用 22sp 洋红粗体把每个数字都压成下标，结果系数、↓、==> 全挤在一起，用户看不懂。
 * 现在把系数/化学式/标注拆开，由界面清晰排版。
 */
data class BalanceOutcome(
    val ok: Boolean,
    val equation: String = "",                 // 纯计量式，不含 ↑↓（供求解器 / 测试 / 兼容调用）
    val annotatedEquation: String = "",        // 带 ↑↓ 的教材写法，界面主方程式显示这一条
    val left: List<BalancedSubstance> = emptyList(),
    val right: List<BalancedSubstance> = emptyList(),
    val notes: List<String> = emptyList(),     // 中文说明
    val marks: List<String> = emptyList(),     // 气体/沉淀标注的文字说明
    val markDetails: List<SubstanceMark> = emptyList(), // 逐条标注（化学式 / 中文名 / 符号 / 依据）
    val gasSuppressed: Boolean = false,       // 反应物已有气体，生成物气体按规范不标 ↑
    val substances: List<String> = emptyList(),// 物质中文对照行
    val checks: List<ElementCheck> = emptyList(), // 逐元素左右原子数校验
    val message: String = ""                   // 失败时的中文原因
)

object ChemBalancer {

    /** 兼容旧调用：返回教材写法（↑↓ 直接跟在化学式后面）+ 中文标注，不再出现 ==> */
    fun balance(input: String): String {
        val r = balanceDetailed(input)
        if (!r.ok) return r.message
        val mark = r.marks.joinToString("；")
        return if (mark.isEmpty()) r.annotatedEquation else "${r.annotatedEquation}（$mark）"
    }

    /** 主入口：结构化结果 */
    fun balanceDetailed(input: String): BalanceOutcome {
        try {
            val cleanStr = input.replace(" ", "")
                .replace("->", "=")
                .replace("→", "=")
                .replace("====", "=")
                .replace("==", "=")
                // 用户常直接粘贴教材写法（如 CO2↑、CaCO3↓）；先清掉，再由配平器按规范重新标注
                .replace("↑", "").replace("↓", "")

            if (!cleanStr.contains("=")) return BalanceOutcome(false, message = "缺少等号：请用 = 或 → 把反应物与生成物分开，例如 C2H6 + O2 = CO2 + H2O")
            val parts = cleanStr.split("=")
            if (parts.size != 2) return BalanceOutcome(false, message = "只能包含一个等号，且两边都要有物质")

            val reactants = parts[0].split("+").filter { it.isNotEmpty() }
            val products = parts[1].split("+").filter { it.isNotEmpty() }
            if (reactants.isEmpty() || products.isEmpty())
                return BalanceOutcome(false, message = "反应物或生成物为空，请检查输入")

            val totalMolecules = reactants.size + products.size
            // 穷举试凑的复杂度随物质数指数增长，6 种是本地体验上限
            if (totalMolecules > 6) return BalanceOutcome(false, message = "物质过多，超出本地计算极限（最多 6 种）")

            val rComps = reactants.map { parseFormula(it) }
            val pComps = products.map { parseFormula(it) }

            val maxCoef = 20
            val coefs = IntArray(totalMolecules) { 1 }
            if (!solve(0, totalMolecules, maxCoef, coefs, rComps, pComps))
                return BalanceOutcome(false, message = "配平失败：该反应无解，或所需系数超过 20（请检查化学式是否写对）")

            val left = reactants.mapIndexed { i, s -> BalancedSubstance(coefs[i], s) }
            // 化学书写规范：反应物里已有气体时，生成的气体不再标 ↑（如燃烧反应）
            val reactantHasGas = reactants.any { commonGases.contains(it) }
            val right = products.mapIndexed { i, s ->
                val mark = when {
                    commonGases.contains(s) && !reactantHasGas -> "↑"
                    commonPrecipitates.contains(s) -> "↓"
                    else -> ""
                }
                BalancedSubstance(coefs[reactants.size + i], s, mark)
            }

            // equation 保持纯计量式（不带状态符号），annotatedEquation 才是教材写法
            val equation = formatSide(left) + " → " + formatSide(right)
            val annotatedEquation = formatSide(left) + " → " + formatSide(right, withMarks = true)
            val notes = mutableListOf<String>()
            val marks = mutableListOf<String>()
            val markDetails = mutableListOf<SubstanceMark>()
            right.filter { it.mark.isNotEmpty() }.forEach { sub ->
                val f = sub.formula
                val cn = SUBSTANCE_CN[f] ?: f
                if (sub.mark == "↑") {
                    marks += "$cn（$f）是气体，用 ↑ 表示"
                    markDetails += SubstanceMark(f, cn, "↑", "生成物以气体形式逸出反应体系，用 ↑ 标注。")
                } else {
                    marks += "$cn（$f）是沉淀，用 ↓ 表示"
                    markDetails += SubstanceMark(f, cn, "↓", "生成物难溶于反应体系、以固体析出，用 ↓ 标注。")
                }
            }
            val gasSuppressed = reactantHasGas && right.any { commonGases.contains(it.formula) && it.mark.isEmpty() }
            if (marks.isNotEmpty()) notes += "标注：" + marks.joinToString("；")
            if (gasSuppressed)
                notes += "反应物中已有气体，按化学书写习惯，生成物里的气体不再标注 ↑。"
            notes += "系数已化为最简整数比；等号两边每种元素的原子总数相等。"
            notes += reactionTypeNote(reactants, products, rComps, pComps)
            notes += "系数为 1 时按习惯省略不写，例如式子里的 1 × 物质只写化学式。"

            val substances = (left + right).map { sub ->
                val cn = SUBSTANCE_CN[sub.formula] ?: sub.formula
                "${sub.coefficient} × $cn（${sub.formula}）"
            }

            // 逐元素守恒校验：把「两边原子数相等」变成看得见的数字，而不是一句空话
            val allElements = (rComps.flatMap { it.keys } + pComps.flatMap { it.keys })
                .distinct()
                .sortedBy { AtomicData.numbers[it] ?: 999 }
            val checks = allElements.map { elem ->
                var l = 0
                var r = 0
                rComps.forEachIndexed { i, m -> l += (m[elem] ?: 0) * coefs[i] }
                pComps.forEachIndexed { i, m -> r += (m[elem] ?: 0) * coefs[reactants.size + i] }
                ElementCheck(elem, AtomicData.info(elem)?.nameCn ?: elem, l, r)
            }

            return BalanceOutcome(
                ok = true, equation = equation, annotatedEquation = annotatedEquation,
                left = left, right = right, notes = notes, marks = marks,
                markDetails = markDetails, gasSuppressed = gasSuppressed,
                substances = substances, checks = checks
            )
        } catch (e: Exception) {
            return BalanceOutcome(false, message = e.message ?: "解析异常：请检查化学式大小写与括号，例如 Ca 不能写成 CA")
        }
    }

    private fun formatSide(side: List<BalancedSubstance>, withMarks: Boolean = false): String =
        side.joinToString(" + ") {
            "${if (it.coefficient == 1) "" else it.coefficient}${it.formula}${if (withMarks) it.mark else ""}"
        }

    /** 用中文讲清这是哪一类反应，帮用户读懂方程式 */
    private fun reactionTypeNote(
        reactants: List<String>, products: List<String>,
        rComps: List<Map<String, Int>>, pComps: List<Map<String, Int>>
    ): String {
        val hasO2 = reactants.contains("O2")
        val makesCO2orH2O = products.contains("CO2") || products.contains("H2O")
        val rSingle = rComps.count { it.size == 1 }
        val pSingle = pComps.count { it.size == 1 }
        return when {
            hasO2 && makesCO2orH2O && reactants.size >= 2 -> "反应类型：燃烧 / 氧化反应（与氧气反应生成氧化物）。"
            reactants.size == 1 && products.size >= 2 -> "反应类型：分解反应（一种物质生成两种或两种以上物质）。"
            reactants.size >= 2 && products.size == 1 -> "反应类型：化合反应（多种物质生成一种物质）。"
            rSingle > 0 && pSingle > 0 && rComps.size >= 2 && pComps.size >= 2 ->
                "反应类型：置换反应（单质 + 化合物 → 新单质 + 新化合物）。"
            rSingle == 0 && pSingle == 0 && reactants.size >= 2 && products.size >= 2 ->
                "反应类型：复分解反应（两种化合物互相交换成分）。"
            else -> "反应类型：按原子守恒配平的普通化学反应。"
        }
    }

    // 穷举递归试凑系数
    private fun solve(index: Int, total: Int, max: Int, coefs: IntArray, rComps: List<Map<String, Int>>, pComps: List<Map<String, Int>>): Boolean {
        if (index == total - 1) {
            for (i in 1..max) {
                coefs[index] = i
                if (checkBalance(coefs, rComps, pComps)) return true
            }
            return false
        }
        for (i in 1..max) {
            coefs[index] = i
            if (solve(index + 1, total, max, coefs, rComps, pComps)) return true
        }
        return false
    }

    // 检查原子是否守恒
    private fun checkBalance(coefs: IntArray, rComps: List<Map<String, Int>>, pComps: List<Map<String, Int>>): Boolean {
        val allElements = (rComps.flatMap { it.keys } + pComps.flatMap { it.keys }).toSet()
        for (elem in allElements) {
            var leftCount = 0
            var rightCount = 0
            rComps.forEachIndexed { i, map -> leftCount += (map[elem] ?: 0) * coefs[i] }
            pComps.forEachIndexed { i, map -> rightCount += (map[elem] ?: 0) * coefs[rComps.size + i] }
            if (leftCount != rightCount) return false
        }
        return true
    }

    /**
     * 解析单个化学式（支持括号嵌套，含大小写防呆校验）。
     * v2.0：由 private 改为 public，供 ChemLab 的摩尔质量 / 定量 / 氧化数复用，
     * 保证「配平」与「算料」用同一套解析规则。
     */
    fun parseFormula(formula: String): Map<String, Int> {
        val counts = mutableMapOf<String, Int>()
        var i = 0
        val stack = mutableListOf<MutableMap<String, Int>>()
        stack.add(counts)

        while (i < formula.length) {
            val c = formula[i]
            if (c.isUpperCase()) {
                var elem = c.toString()
                i++
                // 检查后面是否跟小写字母（如 Ca、Fe）
                if (i < formula.length && formula[i].isLowerCase()) {
                    elem += formula[i]
                    i++
                }
                // 防呆校验：元素是否存在（统一以离线周期表为准）
                if (!AtomicData.weights.containsKey(elem)) {
                    throw IllegalArgumentException("未知元素 $elem：请检查大小写（例如 Ca 不能写成 CA）")
                }

                var numStr = ""
                while (i < formula.length && formula[i].isDigit()) {
                    numStr += formula[i]; i++
                }
                val count = if (numStr.isEmpty()) 1 else numStr.toInt()
                stack.last()[elem] = (stack.last()[elem] ?: 0) + count
            } else if (c == '(') {
                i++
                stack.add(mutableMapOf())
            } else if (c == ')') {
                i++
                var numStr = ""
                while (i < formula.length && formula[i].isDigit()) {
                    numStr += formula[i]; i++
                }
                val multiplier = if (numStr.isEmpty()) 1 else numStr.toInt()
                val group = stack.removeAt(stack.size - 1)
                group.forEach { (k, v) -> stack.last()[k] = (stack.last()[k] ?: 0) + v * multiplier }
            } else {
                i++
            }
        }
        return counts
    }
}
