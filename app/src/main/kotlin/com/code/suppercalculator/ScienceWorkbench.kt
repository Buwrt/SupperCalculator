package com.code.suppercalculator

import kotlin.math.*

/**
 * v2.2 跨学科综合解题台
 * 不按「数学一页 / 化学一页 / 物理一页」切开，而是把一道题拆成
 * 「单位与量纲 → 化学计量 → 物理定律 → 数学计算 → 中文解读」的联动步骤。
 *
 * 说明：题目识别采用「关键词 + 题型模板」驱动（不是任意自然语言理解），
 * 每个模板自带完整参数与中文例题，命中后按步骤链求解；未命中时列出全部题型供选择。
 */

data class WorkbenchParam(val key: String, val label: String, val unit: String, val defaultValue: String)

data class SolveStep(
    val subject: String,        // 单位 / 化学 / 物理 / 数学
    val title: String,
    val formula: String,
    val substitution: String,   // 中文代入说明
    val result: String,
    val explain: String
)

data class WorkbenchCase(
    val id: String,
    val title: String,
    val chain: String,                       // 学科链，例如「化学 → 物理 → 数学」
    val keywords: List<String>,
    val example: String,                     // 中文例题原文
    val params: List<WorkbenchParam>,
    val solve: (Map<String, Double>) -> List<SolveStep>,
    val conclusion: (Map<String, Double>, List<SolveStep>) -> String,
    val formulaIds: List<String> = emptyList(),   // 关联公式，用于「公式速查」
    val plotHint: String = ""                    // 建议送进绘图的表达式
)

object ScienceWorkbench {

    private fun d(m: Map<String, Double>, k: String): Double = m.getValue(k)

    private fun step(subject: String, title: String, formula: String,
                     substitution: String, result: String, explain: String) =
        SolveStep(subject, title, formula, substitution, result, explain)

    val cases: List<WorkbenchCase> = listOf(
        // 1) 单位 → 化学量 → 物理定律 → 数学
        WorkbenchCase(
            id = "gas_state",
            title = "理想气体状态求解",
            chain = "单位换算 → 化学计量 → 物理定律 → 数学计算",
            keywords = listOf("气体", "压强", "理想气体", "摩尔", "升", "体积", "状态方程", "pV", "nRT"),
            example = "2 mol 理想气体在 300 K 下占 10 L，求压强是多少 kPa",
            params = listOf(
                WorkbenchParam("n", "物质的量 n", "mol", "2"),
                WorkbenchParam("T", "热力学温度 T", "K", "300"),
                WorkbenchParam("V", "体积 V", "L", "10")
            ),
            solve = { m ->
                val n = d(m, "n"); val t = d(m, "T"); val vL = d(m, "V")
                val vM3 = UnitEngine.q(vL, "L").siValue
                val pPa = PhysFormulasHelper.idealGasP(n, t, vL)
                val q = UnitEngine.q(pPa / 1000.0, "kPa")
                listOf(
                    step("单位", "统一单位", "1 L = 0.001 m³",
                        "体积 ${fmtNum(vL)} L 换算为 ${fmtNum(vM3)} m³",
                        "${fmtNum(vM3)} m³",
                        "公式里的 R 用 SI 单位 J/(mol·K)，体积必须以 m³ 代入，否则压强会差 1000 倍。"),
                    step("化学", "确认物质的量", "n = m / M",
                        "题目已给出 n = ${fmtNum(n)} mol（若给的是质量，可先用摩尔质量换算）",
                        "n = ${fmtNum(n)} mol",
                        "物质的量把「微粒数」和「可测量的质量、体积」连起来。"),
                    step("物理", "代入理想气体状态方程", "P·V = n·R·T",
                        "P = ${fmtNum(n)} × ${fmtNum(PhysConstants.R, 8)} × ${fmtNum(t)} / ${fmtNum(vM3)}",
                        "${fmtNum(pPa)} Pa",
                        "R 为摩尔气体常数 8.314462618 J/(mol·K)，T 必须用开尔文。"),
                    step("数学", "换算到易读单位", "1 kPa = 1000 Pa",
                        "${fmtNum(pPa)} Pa ÷ 1000",
                        "${fmtNum(q.inUnit(UnitEngine.find("kPa")!!))} kPa",
                        "自动选择量级合适的单位：${UnitEngine.autoText(UnitEngine.q(pPa, "Pa"))}。")
                )
            },
            conclusion = { m, steps ->
                val n = d(m, "n"); val t = d(m, "T"); val v = d(m, "V")
                val p = PhysFormulasHelper.idealGasP(n, t, v)
                "在 ${fmtNum(t)} K、${fmtNum(v)} L 的条件下，${fmtNum(n)} mol 理想气体的压强约为 ${fmtNum(p / 1000.0)} kPa（即 ${fmtNum(p)} Pa）。"
            },
            formulaIds = listOf("ideal_gas"),
            plotHint = "P = nRT/V （固定 n、T，把 V 当 x 可画反比例曲线）"
        ),

        // 2) 化学配平 → 化学计量 → 热化学 → 物理热量 → 数学
        WorkbenchCase(
            id = "combustion_heat",
            title = "燃烧放热与升温",
            chain = "化学配平 → 化学计量 → 热化学 → 物理热量 → 数学计算",
            keywords = listOf("燃烧", "放热", "焓变", "升温", "热量", "乙烷", "甲烷", "ΔH", "比热"),
            example = "2 mol 乙烷完全燃烧，放出的热量能把 5 kg 水升温多少度",
            params = listOf(
                WorkbenchParam("n", "燃料物质的量 n", "mol", "2"),
                WorkbenchParam("mWater", "水的质量", "kg", "5")
            ),
            solve = { m ->
                val n = d(m, "n"); val mw = d(m, "mWater")
                val balanced = ChemBalancer.balance("C2H6 + O2 = CO2 + H2O")
                val dh = ThermoChem.reactionEnthalpy(
                    mapOf("C2H6" to 2, "O2" to 7),
                    mapOf("CO2" to 4, "H2O" to 6)
                ) ?: Double.NaN
                val dhPerMol = dh / 2.0
                val qJ = ScienceBridge.molarEnergyToJoules(abs(dhPerMol), n)
                val dt = ScienceBridge.heatToTemperatureRise(qJ, PhysConstants.cWater, mw)
                listOf(
                    step("化学", "配平方程式", "2C₂H₆ + 7O₂ → 4CO₂ + 6H₂O",
                        "调用化学配平器：$balanced",
                        "系数 2 : 7 : 4 : 6",
                        "先配平才能确定各物质的化学计量数，否则反应热会算错倍数。"),
                    step("化学", "由生成焓求反应焓", "ΔH = ΣνΔHf°(生成物) − ΣνΔHf°(反应物)",
                        "用离线生成焓表按配平系数加权求和",
                        "该方程 ΔH ≈ ${fmtNum(dh)} kJ，即每摩尔乙烷 ${fmtNum(dhPerMol)} kJ",
                        "负值表示放热；单质 O₂ 的标准生成焓为 0。"),
                    step("物理", "把摩尔反应热换成总热量", "Q = |ΔH| × n",
                        "${fmtNum(abs(dhPerMol))} kJ/mol × 1000 × ${fmtNum(n)} mol",
                        "Q ≈ ${fmtNum(qJ)} J",
                        "kJ 转 J 是量纲引擎处理的典型跨科单位换算。"),
                    step("物理", "由热量求水温升", "Q = c·m·ΔT",
                        "ΔT = ${fmtNum(qJ)} / (${fmtNum(PhysConstants.cWater)} × ${fmtNum(mw)})",
                        "ΔT ≈ ${fmtNum(dt)} K",
                        "水的比热容取 4186 J/(kg·K)；温差的 K 与 ℃ 数值相同。"),
                    step("数学", "结果量级检查", "ΔT = Q/(c·m)",
                        "分子分母单位核对：J ÷ (J/(kg·K) × kg) = K",
                        "量纲自洽，结果单位为 K（温差与 ℃ 等价）",
                        "量纲引擎可校验同类量：例如 ${UnitEngine.dimensionCheck("1 J", "1 kJ")}；这里约简后只剩温度量纲。")
                )
            },
            conclusion = { m, steps ->
                val n = d(m, "n"); val mw = d(m, "mWater")
                val dh = ThermoChem.reactionEnthalpy(
                    mapOf("C2H6" to 2, "O2" to 7), mapOf("CO2" to 4, "H2O" to 6)) ?: 0.0
                val qJ = ScienceBridge.molarEnergyToJoules(abs(dh / 2.0), n)
                val dt = qJ / (PhysConstants.cWater * mw)
                "${fmtNum(n)} mol 乙烷完全燃烧约放出 ${fmtNum(qJ / 1000.0)} kJ 热量，可让 ${fmtNum(mw)} kg 水升温约 ${fmtNum(dt)} ℃（不计热损失）。"
            },
            formulaIds = listOf("heat"),
            plotHint = "ΔT(n) = |ΔH|·n·1000/(c·m) （画燃料用量与温升的直线）"
        ),

        // 3) 物理电路 → 化学法拉第 → 数学
        WorkbenchCase(
            id = "electrolysis",
            title = "电解镀层质量",
            chain = "物理电路 → 化学电化学 → 数学换算",
            keywords = listOf("电解", "电镀", "法拉第", "电流", "库仑", "析出", "镀铜", "通电"),
            example = "用 2 A 电流电解硫酸铜溶液 30 分钟，理论上析出多少克铜",
            params = listOf(
                WorkbenchParam("I", "电流 I", "A", "2"),
                WorkbenchParam("t", "通电时间 t", "min", "30"),
                WorkbenchParam("M", "金属摩尔质量 M", "g/mol", "63.546"),
                WorkbenchParam("z", "每离子转移电子数 z", "", "2")
            ),
            solve = { m ->
                val cur = d(m, "I"); val minutes = d(m, "t")
                val molar = d(m, "M"); val z = d(m, "z").toInt()
                val tS = UnitEngine.q(minutes, "min").siValue
                val chargeC = cur * tS
                val eMol = Electrochem.electronMoles(cur, tS)
                val massG = Electrochem.electrolysisMass(molar, cur, tS, z)
                listOf(
                    step("单位", "时间换算", "1 min = 60 s",
                        "${fmtNum(minutes)} min 换算为 ${fmtNum(tS)} s",
                        "${fmtNum(tS)} s",
                        "电荷量的 SI 单位是库仑（A·s），时间必须先换成秒。"),
                    step("物理", "求通过的总电荷", "Q = I·t",
                        "${fmtNum(cur)} A × ${fmtNum(tS)} s",
                        "Q = ${fmtNum(chargeC)} C",
                        "电流是单位时间通过的电荷量，属于电路基本量。"),
                    step("化学", "电荷换算成电子的物质的量", "n(e⁻) = Q / F",
                        "${fmtNum(chargeC)} / ${fmtNum(ChemConstants.FARADAY, 6)}",
                        "n(e⁻) ≈ ${fmtNum(eMol)} mol",
                        "F 为法拉第常数 96485.33212 C/mol，是连接电量与化学计量的桥梁。"),
                    step("化学", "法拉第电解定律求析出质量", "m = M·I·t / (z·F)",
                        "${fmtNum(molar)} × ${fmtNum(chargeC)} / (${z} × ${fmtNum(ChemConstants.FARADAY, 6)})",
                        "m ≈ ${fmtNum(massG)} g",
                        "Cu²⁺ 需 2 个电子，z=2；若是一价银离子则 z=1。"),
                    step("数学", "结果解读", "m ∝ I·t",
                        "电流或时间加倍，析出质量也加倍",
                        "正比关系",
                        "这也是电镀工艺控制镀层厚度的依据。")
                )
            },
            conclusion = { m, steps ->
                val cur = d(m, "I"); val minutes = d(m, "t")
                val massG = Electrochem.electrolysisMass(d(m, "M"), cur,
                    UnitEngine.q(minutes, "min").siValue, d(m, "z").toInt())
                "以 ${fmtNum(cur)} A 通电 ${fmtNum(minutes)} 分钟，理论上可析出约 ${fmtNum(massG)} g 金属（设电流效率 100%）。"
            },
            formulaIds = listOf("ohm", "ac_power"),
            plotHint = "m(t) = M·I·t/(z·F) （镀层质量随时间的直线）"
        ),

        // 4) 化学平衡 → 数学对数
        WorkbenchCase(
            id = "buffer_ph",
            title = "缓冲溶液酸碱度",
            chain = "化学电离平衡 → 数学对数 → 中文解读",
            keywords = listOf("缓冲", "pH", "pKa", "醋酸", "电离", "酸碱", " Henderson"),
            example = "0.1 mol/L 醋酸与 0.1 mol/L 醋酸钠组成的缓冲液，pKa=4.76，求 pH",
            params = listOf(
                WorkbenchParam("pka", "弱酸 pKa", "", "4.76"),
                WorkbenchParam("cb", "共轭碱浓度", "mol/L", "0.1"),
                WorkbenchParam("ca", "弱酸浓度", "mol/L", "0.1")
            ),
            solve = { m ->
                val pka = d(m, "pka"); val cb = d(m, "cb"); val ca = d(m, "ca")
                val ph = Equilibrium.bufferPh(pka, cb, ca)
                val h = ChemQuant.hFromPh(ph)
                listOf(
                    step("化学", "识别缓冲体系", "HA ⇌ H⁺ + A⁻",
                        "同时存在弱酸 ${fmtNum(ca)} mol/L 与其共轭碱 ${fmtNum(cb)} mol/L",
                        "构成缓冲对",
                        "缓冲液能抵抗少量酸碱加入引起的 pH 剧变。"),
                    step("数学", "代入 Henderson–Hasselbalch 方程", "pH = pKa + lg([A⁻]/[HA])",
                        "${fmtNum(pka)} + lg(${fmtNum(cb)} / ${fmtNum(ca)})",
                        "pH ≈ ${fmtNum(ph, 5)}",
                        "lg 是以 10 为底的常用对数；酸碱浓度相等时 pH 恰等于 pKa。"),
                    step("化学", "换算氢离子浓度", "[H⁺] = 10^(−pH)",
                        "10^(−${fmtNum(ph, 5)})",
                        "[H⁺] ≈ ${fmtNum(h)} mol/L",
                        "pH 每降 1，氢离子浓度增大 10 倍。"),
                    step("数学", "适用条件检查", "0.1 < [A⁻]/[HA] < 10",
                        "浓度比 = ${fmtNum(cb / ca)}",
                        if (cb / ca in 0.1..10.0) "在有效缓冲范围内" else "超出常用缓冲范围",
                        "超出范围时近似误差变大，需用精确平衡方程求解。")
                )
            },
            conclusion = { m, steps ->
                val pka = d(m, "pka"); val cb = d(m, "cb"); val ca = d(m, "ca")
                "pKa 为 ${fmtNum(pka)}、共轭碱与弱酸浓度分别为 ${fmtNum(cb)} 与 ${fmtNum(ca)} mol/L 时，溶液 pH 约为 ${fmtNum(Equilibrium.bufferPh(pka, cb, ca), 4)}。"
            },
            formulaIds = listOf("ideal_gas"),
            plotHint = "pH = pKa + lg(x/(1−x)) （画配比与 pH 曲线）"
        ),

        // 5) 物理运动学 → 数学 → 单位
        WorkbenchCase(
            id = "projectile_energy",
            title = "抛体运动与能量",
            chain = "物理运动学 → 物理能量 → 数学计算 → 单位换算",
            keywords = listOf("抛体", "射程", "抛射", "动能", "最高点", "初速度", "落地"),
            example = "质量 2 kg 的物体以 20 m/s、45° 抛出，求射程、最高点和初动能",
            params = listOf(
                WorkbenchParam("v0", "初速度 v₀", "m/s", "20"),
                WorkbenchParam("theta", "抛射角 θ", "°", "45"),
                WorkbenchParam("m", "质量 m", "kg", "2")
            ),
            solve = { m ->
                val v0 = d(m, "v0"); val th = d(m, "theta"); val mass = d(m, "m")
                val rad = Math.toRadians(th)
                val range = v0 * v0 * sin(2 * rad) / PhysConstants.g
                val hMax = (v0 * sin(rad)).let { q -> q * q } / (2 * PhysConstants.g)
                val tFlight = 2 * v0 * sin(rad) / PhysConstants.g
                val ek = 0.5 * mass * v0 * v0
                listOf(
                    step("物理", "分解初速度", "v₀ₓ = v₀cosθ，v₀ᵧ = v₀sinθ",
                        "${fmtNum(v0)} × cos(${fmtNum(th)}°) 与 ${fmtNum(v0)} × sin(${fmtNum(th)}°)",
                        "水平 ${fmtNum(v0 * cos(rad))}、竖直 ${fmtNum(v0 * sin(rad))} m/s",
                        "把二维运动拆成两个一维运动，是解抛体问题的关键。"),
                    step("物理", "射程与最高点", "R = v₀²sin2θ/g，H = (v₀sinθ)²/(2g)",
                        "g 取 ${fmtNum(PhysConstants.g, 6)} m/s²",
                        "R ≈ ${fmtNum(range)} m，H ≈ ${fmtNum(hMax)} m，飞行 ${fmtNum(tFlight)} s",
                        "45° 时射程最大；忽略空气阻力且落点与抛出点等高。"),
                    step("物理", "初动能", "Eₖ = ½m·v²",
                        "0.5 × ${fmtNum(mass)} × ${fmtNum(v0)}²",
                        "Eₖ = ${fmtNum(ek)} J",
                        "动能与质量成正比、与速度平方成正比。"),
                    step("单位", "跨单位对照", "1 kJ = 1000 J，1 kWh = 3.6×10⁶ J",
                        "${fmtNum(ek)} J 换算",
                        "${fmtNum(ek / 1000.0)} kJ；${UnitEngine.autoText(UnitEngine.q(ek, "J"))}",
                        "同一个能量可以写成 J、kJ、eV、kWh，量纲引擎负责自动挑量级。")
                )
            },
            conclusion = { m, steps ->
                val v0 = d(m, "v0"); val th = d(m, "theta"); val mass = d(m, "m")
                val rad = Math.toRadians(th)
                val range = v0 * v0 * sin(2 * rad) / PhysConstants.g
                "以 ${fmtNum(v0)} m/s、${fmtNum(th)}° 抛出 ${fmtNum(mass)} kg 物体，射程约 ${fmtNum(range)} m，初动能 ${fmtNum(0.5 * mass * v0 * v0)} J。"
            },
            formulaIds = listOf("proj_R", "proj_T", "ek"),
            plotHint = "y = x·tanθ − g·x²/(2v₀²cos²θ) （抛物线轨迹）"
        ),

        // 6) 化学浓度 → 物理气体 → 单位
        WorkbenchCase(
            id = "concentration_pressure",
            title = "溶液浓度与气体压强",
            chain = "化学浓度 → 量纲换算 → 物理气体定律 → 数学计算",
            keywords = listOf("浓度", "渗透", "mol/L", "气体压强", "换算浓度", "摩尔每升"),
            example = "0.5 mol/L 的气体在 300 K 下相当于多大压强",
            params = listOf(
                WorkbenchParam("c", "浓度 c", "mol/L", "0.5"),
                WorkbenchParam("T", "温度 T", "K", "300")
            ),
            solve = { m ->
                val c = d(m, "c"); val t = d(m, "T")
                val pPa = ScienceBridge.concentrationToPressure(c, t)
                val q = UnitEngine.q(pPa, "Pa")
                listOf(
                    step("化学", "读出浓度", "c = n/V",
                        "c = ${fmtNum(c)} mol/L",
                        "每升含 ${fmtNum(c)} mol 气体粒子",
                        "浓度是化学里最常用的强度量之一。"),
                    step("单位", "升转立方米", "1 mol/L = 1000 mol/m³",
                        "${fmtNum(c)} mol/L = ${fmtNum(c * 1000.0)} mol/m³",
                        "${fmtNum(c * 1000.0)} mol/m³",
                        "只有换成 SI 浓度，才能和 R 的单位 J/(mol·K) 对齐。"),
                    step("物理", "由浓度反推压强", "P = c·R·T",
                        "${fmtNum(c * 1000.0)} × ${fmtNum(PhysConstants.R, 8)} × ${fmtNum(t)}",
                        "P ≈ ${fmtNum(pPa)} Pa",
                        "这是 PV=nRT 两边同除以 V 后的形式，体现化理连通。"),
                    step("数学", "自动挑单位", "量纲引擎自动选 kPa / atm",
                        "候选：Pa、kPa、atm",
                        UnitEngine.autoText(q),
                        "也可用 atm 表示为 ${fmtNum(q.inUnit(UnitEngine.find("atm")!!))} atm。")
                )
            },
            conclusion = { m, steps ->
                val c = d(m, "c"); val t = d(m, "T")
                val p = ScienceBridge.concentrationToPressure(c, t)
                "${fmtNum(c)} mol/L 的气体在 ${fmtNum(t)} K 下对应约 ${fmtNum(p / 1000.0)} kPa（${fmtNum(p / PhysConstants.atm)} atm）。"
            },
            formulaIds = listOf("ideal_gas"),
            plotHint = "P(T) = c·R·T （压强随温度线性变化）"
        ),

        // 7) 近代物理 → 单位 → 化学键能对照
        WorkbenchCase(
            id = "photon_energy",
            title = "光子能量与化学键能",
            chain = "近代物理 → 单位换算 → 化学能量对照 → 数学计算",
            keywords = listOf("光子", "波长", "电子伏", "紫外", "键能", "光电", "能量换算", "nm"),
            example = "波长 200 nm 的紫外光子能量是多少 eV，能否打断一般化学键",
            params = listOf(
                WorkbenchParam("lambda", "波长 λ", "nm", "200")
            ),
            solve = { m ->
                val nm = d(m, "lambda")
                val lambdaM = nm * 1e-9
                val eJ = ScienceBridge.photonEnergyFromWavelength(lambdaM)
                val eEv = ScienceBridge.joulesToElectronVolt(eJ)
                val kJPerMol = eJ * ChemConstants.NA / 1000.0
                listOf(
                    step("单位", "纳米转米", "1 nm = 10⁻⁹ m",
                        "${fmtNum(nm)} nm = ${fmtNum(lambdaM)} m",
                        "${fmtNum(lambdaM)} m",
                        "普朗克公式要求波长用米。"),
                    step("物理", "光子能量", "E = h·c/λ",
                        "h = ${fmtNum(PhysConstants.h, 6)}，c = ${fmtNum(PhysConstants.c, 9)}",
                        "E ≈ ${fmtNum(eJ)} J",
                        "波长越短，单个光子能量越高。"),
                    step("单位", "焦耳转电子伏", "1 eV = 1.602176634×10⁻¹⁹ J",
                        "${fmtNum(eJ)} / ${fmtNum(PhysConstants.e, 6)}",
                        "E ≈ ${fmtNum(eEv, 5)} eV",
                        "eV 是微观尺度最顺手的能量单位。"),
                    step("化学", "折算成每摩尔能量", "E_mol = E·N_A",
                        "${fmtNum(eJ)} × ${fmtNum(ChemConstants.NA, 6)} / 1000",
                        "≈ ${fmtNum(kJPerMol)} kJ/mol",
                        "一般共价键键能约 150~800 kJ/mol，可据此判断是否足以断键。"),
                    step("数学", "结论判断", "比较 E_mol 与典型键能",
                        "${fmtNum(kJPerMol)} 与 400 kJ/mol 比较",
                        if (kJPerMol > 400.0) "足以打断多数化学键" else "低于多数化学键键能",
                        "这也是紫外线能引发光化学反应、可见光一般不行的原因。")
                )
            },
            conclusion = { m, steps ->
                val nm = d(m, "lambda")
                val eJ = ScienceBridge.photonEnergyFromWavelength(nm * 1e-9)
                "波长 ${fmtNum(nm)} nm 的光子能量约 ${fmtNum(ScienceBridge.joulesToElectronVolt(eJ), 4)} eV（约 ${fmtNum(eJ * ChemConstants.NA / 1000.0)} kJ/mol）。"
            },
            formulaIds = listOf("mod_photon", "mod_ev"),
            plotHint = "E(λ) = h·c/λ （能量随波长的反比例曲线）"
        )
    )

    /** 关键词匹配；返回最匹配的题型，未命中返回 null */
    /**
     * 每个题型必须命中的核心词。
     * 旧版只要命中「气体」「升」这类泛词就认，结果把「石灰石制取 CO₂、收集多少升气体」
     * 错套成「理想气体状态求解」，把 25 / 80 / 2.0 硬塞进 n / T / V 算出 8314 kPa。
     * 这里要求：命中至少一个核心词，且总命中数 ≥ 2，否则宁可返回 null 让界面提示未识别。
     */
    private val coreKeywords: Map<String, List<String>> = mapOf(
        "gas_state" to listOf("理想气体", "状态方程", "pV", "nRT", "PV="),
        "combustion_heat" to listOf("燃烧", "焓变", "ΔH", "放热"),
        "electrolysis" to listOf("电解", "电镀", "法拉第", "镀铜"),
        "buffer_ph" to listOf("缓冲", "pKa", "Henderson", "电离平衡"),
        "projectile_energy" to listOf("抛体", "抛射", "射程", "初速度"),
        "concentration_pressure" to listOf("渗透压", "mol/L", "摩尔每升", "换算浓度"),
        "photon_energy" to listOf("光子", "波长", "电子伏", "键能")
    )

    fun recognize(text: String): WorkbenchCase? {
        val t = text.lowercase()
        val score: (WorkbenchCase) -> Int = { c ->
            c.keywords.count { k: String -> t.contains(k.lowercase()) }
        }
        val best = cases.maxByOrNull(score) ?: return null
        val core = coreKeywords[best.id].orEmpty()
        val coreHit = core.any { k: String -> t.contains(k.lowercase()) }
        return best.takeIf { coreHit && score(best) >= 2 }
    }

    /** 从文本里抽数字并按参数顺序预填（仅辅助，最终以输入框为准） */
    fun prefill(case: WorkbenchCase, text: String): Map<String, String> {
        val nums = Regex("""\d+(?:\.\d+)?""").findAll(text).map { it.value }.toList()
        return case.params.mapIndexed { i, p -> p.key to nums.getOrElse(i) { p.defaultValue } }.toMap()
    }

    /** 公式速查：按关键词在 48 个公式里搜（标题、公式串、注解） */
    fun searchFormulas(query: String, limit: Int = 8): List<FormulaSpec> {
        val q = query.trim()
        if (q.isEmpty()) return listOf(
            PhysicsFormulas.all.first { it.id == "ideal_gas" },
            PhysicsFormulas.all.first { it.id == "proj_R" },
            PhysicsFormulas.all.first { it.id == "ohm" }
        )
        val all = PhysicsFormulas.all + ExtraFormulas.all
        return all.filter {
            it.title.contains(q) || it.expr.contains(q) || it.group.contains(q) ||
                it.note.contains(q) || it.fields.any { f -> f.label.contains(q) }
        }.take(limit)
    }
}

/** 把常用气体公式单独抽出来，供解题台调用（避免重复写一遍 PV=nRT） */
object PhysFormulasHelper {
    /** V 以 L 输入，返回 Pa */
    fun idealGasP(n: Double, tK: Double, vL: Double): Double =
        n * PhysConstants.R * tK / (UnitEngine.q(vL, "L").siValue)
}
