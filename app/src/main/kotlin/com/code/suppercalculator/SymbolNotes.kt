package com.code.suppercalculator

/** 一条符号注解：符号、中文名、含义、常见单位 */
data class SymbolNote(
    val symbol: String, val cn: String, val meaning: String, val unit: String = ""
)

/**
 * v2.2 符号注解系统。
 * 用户要求「保留国际通用符号，但每个符号都要有中文注解」：
 * 公式详情页、单位换算页、键盘说明卡都从这里取文案，避免各处硬编码。
 */
object SymbolNotes {

    val keyboard: List<SymbolNote> = listOf(
        SymbolNote("sin", "正弦", "直角三角形中对边与斜边之比；输入角度受 DEG/RAD 设置影响"),
        SymbolNote("cos", "余弦", "邻边与斜边之比；常用于力的分解与波动"),
        SymbolNote("tan", "正切", "对边与邻边之比；斜面上常用"),
        SymbolNote("√ / sqrt", "平方根", "求非负平方根，例如 √8 可化成 2√2"),
        SymbolNote("π / pi", "圆周率", "约 3.14159，圆周、周期与波动公式中出现"),
        SymbolNote("^", "乘方", "例如 x^2 表示 x 的平方，2^10 表示 2 的 10 次方"),
        SymbolNote("ln", "自然对数", "以 e 为底的对数，常用于衰变与能斯特方程"),
        SymbolNote("log", "常用对数", "以 10 为底，pH 与 pKa 都是它的负值"),
        SymbolNote("e", "自然常数", "约 2.71828，指数增长与正态分布的底数")
    )

    /** 跨科通用符号表（数学 / 化学 / 物理混排，按学科分组展示） */
    val common: List<SymbolNote> = listOf(
        SymbolNote("x, y", "未知量 / 因变量", "方程里要求解的量；绘图时 y 随 x 变化"),
        SymbolNote("v₀", "初速度", "运动开始时刻的速度", "m/s"),
        SymbolNote("v", "速度 / 末速度", "单位时间内位移变化量", "m/s"),
        SymbolNote("a", "加速度", "速度的变化率", "m/s²"),
        SymbolNote("t", "时间", "过程持续时长", "s"),
        SymbolNote("s", "位移", "位置变化量，有方向", "m"),
        SymbolNote("θ", "角度", "抛射角、入射角或相位角", "° 或 rad"),
        SymbolNote("F", "力", "改变物体运动状态的作用", "N"),
        SymbolNote("m", "质量", "物体所含物质的多少", "kg"),
        SymbolNote("g", "重力加速度", "标准值 9.80665", "m/s²"),
        SymbolNote("E", "能量 / 电动势", "做功能力；在电化学里也表示电池电动势", "J 或 V"),
        SymbolNote("Eₖ, Eₚ", "动能 / 势能", "运动具有的能量 / 位置具有的能量", "J"),
        SymbolNote("p", "压强 / 动量", "单位面积受力；小写 p 在力学里也可能指动量", "Pa 或 kg·m/s"),
        SymbolNote("P", "功率 / 压强", "单位时间做功；大写 P 在气体公式里也指压强", "W 或 Pa"),
        SymbolNote("V", "体积 / 电压", "气体所占空间；电路里指电势差", "L、m³ 或 V"),
        SymbolNote("n", "物质的量 / 谐波次数", "化学里单位 mol；波动里表示第几谐波", "mol"),
        SymbolNote("R", "摩尔气体常数 / 电阻", "8.314462618 J/(mol·K)；电路里是阻碍电流的元件参数", "J/(mol·K) 或 Ω"),
        SymbolNote("T", "温度 / 周期", "热力学温度用 K；振动里表示完成一次所需时间", "K 或 s"),
        SymbolNote("λ", "波长", "相邻同相位点之间的距离，也是德布罗意波长", "m"),
        SymbolNote("f", "频率", "单位时间振动次数", "Hz"),
        SymbolNote("ρ", "密度", "单位体积的质量", "kg/m³"),
        SymbolNote("I", "电流 / 转动惯量", "电路里单位时间通过电荷；转动里表示绕轴转动的惯性", "A 或 kg·m²"),
        SymbolNote("ω", "角速度", "单位时间转过的弧度", "rad/s"),
        SymbolNote("τ", "力矩", "使物体绕轴转动的作用", "N·m"),
        SymbolNote("α", "角加速度 / 电离度", "转动里是角速度变化率；化学里是弱电解质电离比例", "rad/s² 或 %"),
        SymbolNote("Δ", "变化量", "末态减初态，例如 ΔT 是温差、ΔH 是焓变"),
        SymbolNote("Σ", "求和", "把若干项依次加起来，例如 Σ1/n²"),
        SymbolNote("σ", "标准差", "数据离散程度，也用于正态分布", "与数据同单位"),
        SymbolNote("μ", "平均值 / 摩擦系数", "统计里的期望；力学里也表示接触面摩擦系数"),
        SymbolNote("pH", "酸碱度", "氢离子浓度的负对数：pH = −lg[H⁺]"),
        SymbolNote("pOH", "碱度", "pOH = 14 − pH（25℃）"),
        SymbolNote("Ka / Kb", "酸 / 碱电离常数", "衡量弱酸弱碱电离能力，越小越弱"),
        SymbolNote("Ksp", "溶度积", "难溶盐饱和溶液中离子浓度幂的乘积"),
        SymbolNote("Kw", "水的离子积", "25℃ 时为 1.0×10⁻¹⁴"),
        SymbolNote("ΔH", "焓变", "反应热；负值放热、正值吸热", "kJ/mol"),
        SymbolNote("M", "摩尔质量", "每摩尔物质的质量", "g/mol"),
        SymbolNote("c", "浓度 / 比热容 / 光速", "化学里 mol/L；热学里 J/(kg·K)；物理里 299792458 m/s"),
        SymbolNote("N_A", "阿伏伽德罗常数", "6.02214076×10²³ 个/mol"),
        SymbolNote("e", "元电荷", "1.602176634×10⁻¹⁹ C"),
        SymbolNote("h", "普朗克常量", "6.62607015×10⁻³⁴ J·s"),
        SymbolNote("eV", "电子伏", "一个电子经过 1 V 电势差获得的能量", "1.602×10⁻¹⁹ J"),
        SymbolNote("DEG / RAD", "角度制 / 弧度制", "三角函数输入输出的单位，可在右上角设置里切换")
    )

    /** 学科分组，供 UI 折叠展示 */
    val groups: Map<String, List<SymbolNote>> = linkedMapOf(
        "数学与统计" to common.filter {
            it.symbol in setOf("x, y", "Σ", "σ", "μ", "π / pi", "Δ", "e")
        } + keyboard,
        "物理通用" to common.filter {
            it.symbol in setOf("v₀", "v", "a", "t", "s", "θ", "F", "m", "g", "E", "Eₖ, Eₚ",
                "p", "P", "V", "T", "λ", "f", "ρ", "I", "ω", "τ", "α", "c", "h", "eV", "R", "DEG / RAD")
        },
        "化学通用" to common.filter {
            it.symbol in setOf("n", "M", "pH", "pOH", "Ka / Kb", "Ksp", "Kw", "ΔH", "N_A", "c", "α")
        }
    )

    /** 公式字段 -> 中文注解（含符号、名称、单位、量纲） */
    fun noteForField(spec: FormulaSpec, f: Field): SymbolNote {
        val extra = fieldMeanings[spec.id]?.get(f.key)
        val meaning = extra ?: "「${f.label}」在本公式中作为${if (f.unit.isEmpty()) "无量纲量" else "以 ${f.unit} 计的物理量"}"
        return SymbolNote(f.key, f.label, meaning, f.unit)
    }

    /** 重点公式的逐字段解释（其余字段自动按上面的规则生成） */
    private val fieldMeanings: Map<String, Map<String, String>> = mapOf(
        "ideal_gas" to mapOf(
            "P" to "气体对容器壁的压强，单位 Pa；注意体积用升输入时内部会换算成 m³",
            "V" to "气体体积，界面以 L 输入（1 L = 0.001 m³）",
            "n" to "气体的物质的量，单位 mol，可由质量除以摩尔质量得到",
            "T" to "热力学温度，单位 K（摄氏度 + 273.15）"
        ),
        "kin_s" to mapOf(
            "s" to "匀变速直线运动的位移，不是路程",
            "v0" to "初始时刻的速度，单位 m/s",
            "a" to "恒定加速度，与速度同向取正、反向取负",
            "t" to "运动时间；求 t 时只取二次方程的正根"
        ),
        "proj_R" to mapOf(
            "R" to "抛体落回出发高度时的水平距离",
            "v0" to "抛出初速度，单位 m/s",
            "theta" to "抛射角，单位为度；45° 时射程最大"
        ),
        "ohm" to mapOf(
            "V" to "导体两端电压，单位 V",
            "I" to "通过导体的电流，单位 A",
            "R" to "电阻，单位 Ω"
        ),
        "refraction" to mapOf(
            "n1" to "入射介质折射率，空气近似 1.0",
            "n2" to "折射介质折射率，玻璃约 1.5",
            "theta1" to "入射角，从法线起算，单位为度",
            "theta2" to "折射角；当计算超出定义域时表示发生全反射"
        ),
        "heat" to mapOf(
            "Q" to "吸收或放出的热量，单位 J",
            "c" to "比热容，水约 4186 J/(kg·K)",
            "m" to "物体质量，单位 kg",
            "dT" to "温度变化量，单位 K 或 ℃（差值二者相同）"
        ),
        "mod_decay" to mapOf(
            "N" to "经过 t 后剩余的放射性原子核数（或质量、活度，比例一致）",
            "N0" to "初始时刻的核数",
            "t" to "经过的时间，与半衰期 T 用同一单位",
            "T" to "半衰期：数量衰减到一半所需时间"
        )
    )

    /** 公式整体说明（补充 expr 之外的适用条件） */
    fun formulaRemark(id: String): String = when (id) {
        "free_fall" -> "忽略空气阻力，初速度为零；g 取标准值 9.80665 m/s²。"
        "proj_R", "proj_T" -> "假设落点与抛出点等高、无空气阻力；角度用度。"
        "pendulum" -> "小摆角近似（一般小于 5°）；也可留空 g 反测当地重力加速度。"
        "collision" -> "一维完全弹性碰撞，同时满足动量守恒与动能守恒。"
        "ideal_gas" -> "理想气体模型：分子体积与分子间作用力忽略，高温低压时更准。"
        "refraction" -> "角度从法线起算；若算不出折射角，说明发生了全反射。"
        "lens" -> "薄透镜近轴近似；实物实像取正，虚像为负。"
        "ac_z" -> "串联 RLC：谐振时感抗等于容抗，阻抗最小且等于电阻 R。"
        "mod_decay" -> "指数衰变的统计规律，适用于大量原子核。"
        else -> ""
    }

    /** 把一条注解压成一行中文，UI 直接显示 */
    fun oneLine(n: SymbolNote): String =
        "「${n.symbol}」${n.cn} —— ${n.meaning}" + if (n.unit.isEmpty()) "" else "（单位：${n.unit}）"
}
