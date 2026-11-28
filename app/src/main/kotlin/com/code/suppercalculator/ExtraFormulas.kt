package com.code.suppercalculator

import kotlin.math.*

/**
 * v2.2 物理补充子领域：转动、流体、振动与波、交流电、近代物理。
 * 复用 PhysicsLab.kt 里的 FormulaSpec / Field，UI 与单元测试按同一套「留空一项即反解」规则处理。
 */
object ExtraFormulas {
    val groupOrder = listOf("转动", "流体", "振动与波", "交流电", "近代物理")

    val all: List<FormulaSpec> = listOf(
        // ---- 转动 ----
        FormulaSpec("转动", "rot_tau", "转动定律", "τ = I·α",
            listOf(Field("tau", "力矩 τ", "N·m"), Field("I", "转动惯量 I", "kg·m²"), Field("alpha", "角加速度 α", "rad/s²")),
            note = "类比 F=ma：力矩 = 转动惯量 × 角加速度",
            solve = { k, m ->
                fun d(s: String) = k.getValue(s)
                when (m) {
                    "tau" -> d("I") * d("alpha")
                    "I" -> d("tau") / d("alpha")
                    "alpha" -> d("tau") / d("I")
                    else -> null
                }
            }),

        // ---- 转动 ----
        FormulaSpec("转动", "rot_point", "质点转动惯量", "I = m·r²",
            listOf(Field("I", "转动惯量 I", "kg·m²"), Field("m", "质量 m", "kg"), Field("r", "距离 r", "m")),
            note = "质点距转轴 r",
            solve = { k, m ->
                fun d(s: String) = k.getValue(s)
                when (m) {
                    "I" -> d("m") * d("r") * d("r")
                    "m" -> d("I") / (d("r") * d("r"))
                    "r" -> sqrt(d("I") / d("m"))
                    else -> null
                }
            }),

        // ---- 转动 ----
        FormulaSpec("转动", "rot_disk", "圆盘转动惯量", "I = ½m·R²",
            listOf(Field("I", "转动惯量 I", "kg·m²"), Field("m", "质量 m", "kg"), Field("R", "半径 R", "m")),
            note = "绕中心轴；实心球为 2/5 mR²、细杆为 1/12 mL²",
            solve = { k, m ->
                fun d(s: String) = k.getValue(s)
                when (m) {
                    "I" -> 0.5 * d("m") * d("R") * d("R")
                    "m" -> 2 * d("I") / (d("R") * d("R"))
                    "R" -> sqrt(2 * d("I") / d("m"))
                    else -> null
                }
            }),

        // ---- 转动 ----
        FormulaSpec("转动", "rot_L", "角动量", "L = I·ω",
            listOf(Field("L", "角动量 L", "kg·m²/s"), Field("I", "转动惯量 I", "kg·m²"), Field("omega", "角速度 ω", "rad/s")),
            note = "角动量守恒是碰撞与天体问题的常用入口",
            solve = { k, m ->
                fun d(s: String) = k.getValue(s)
                when (m) {
                    "L" -> d("I") * d("omega")
                    "I" -> d("L") / d("omega")
                    "omega" -> d("L") / d("I")
                    else -> null
                }
            }),

        // ---- 转动 ----
        FormulaSpec("转动", "rot_Ek", "转动动能", "E = ½I·ω²",
            listOf(Field("E", "转动动能 E", "J"), Field("I", "转动惯量 I", "kg·m²"), Field("omega", "角速度 ω", "rad/s")),
            note = "与平动动能 ½mv² 形式对应",
            solve = { k, m ->
                fun d(s: String) = k.getValue(s)
                when (m) {
                    "E" -> 0.5 * d("I") * d("omega") * d("omega")
                    "I" -> 2 * d("E") / (d("omega") * d("omega"))
                    "omega" -> sqrt(2 * d("E") / d("I"))
                    else -> null
                }
            }),

        // ---- 流体 ----
        FormulaSpec("流体", "fluid_hydro", "液体静压强", "p = ρ·g·h",
            listOf(Field("p", "静压强 p", "Pa"), Field("rho", "液体密度 ρ", "kg/m³"), Field("h", "深度 h", "m")),
            note = "g 取 9.80665 m/s²；不含大气压",
            solve = { k, m ->
                fun d(s: String) = k.getValue(s)
                when (m) {
                    "p" -> d("rho") * PhysConstants.g * d("h")
                    "rho" -> d("p") / (PhysConstants.g * d("h"))
                    "h" -> d("p") / (PhysConstants.g * d("rho"))
                    else -> null
                }
            }),

        // ---- 流体 ----
        FormulaSpec("流体", "fluid_buoy", "浮力", "F = ρ·g·V",
            listOf(Field("F", "浮力 F", "N"), Field("rho", "液体密度 ρ", "kg/m³"), Field("V", "排液体积 V", "m³")),
            note = "V 为排开液体的体积",
            solve = { k, m ->
                fun d(s: String) = k.getValue(s)
                when (m) {
                    "F" -> d("rho") * PhysConstants.g * d("V")
                    "rho" -> d("F") / (PhysConstants.g * d("V"))
                    "V" -> d("F") / (PhysConstants.g * d("rho"))
                    else -> null
                }
            }),

        // ---- 流体 ----
        FormulaSpec("流体", "fluid_cont", "连续性方程", "A₁v₁ = A₂v₂",
            listOf(Field("A1", "截面 A₁", "m²"), Field("v1", "流速 v₁", "m/s"), Field("A2", "截面 A₂", "m²"), Field("v2", "流速 v₂", "m/s")),
            note = "理想流体定常流动，管道变细则流速变大",
            solve = { k, m ->
                fun d(s: String) = k.getValue(s)
                when (m) {
                    "A1" -> d("A2") * d("v2") / d("v1")
                    "v1" -> d("A2") * d("v2") / d("A1")
                    "A2" -> d("A1") * d("v1") / d("v2")
                    "v2" -> d("A1") * d("v1") / d("A2")
                    else -> null
                }
            }),

        // ---- 流体 ----
        FormulaSpec("流体", "fluid_bernoulli", "伯努利方程", "p₁ + ½ρv₁² = p₂ + ½ρv₂²",
            listOf(Field("p1", "压强 p₁", "Pa"), Field("v1", "流速 v₁", "m/s"), Field("p2", "压强 p₂", "Pa"), Field("v2", "流速 v₂", "m/s"), Field("rho", "密度 ρ", "kg/m³")),
            note = "同一水平流线，忽略黏滞损失",
            solve = { k, m ->
                fun d(s: String) = k.getValue(s)
                when (m) {
                    "p1" -> d("p2") + 0.5 * d("rho") * (d("v2") * d("v2") - d("v1") * d("v1"))
                    "v1" -> sqrt(d("v2") * d("v2") - 2 * (d("p1") - d("p2")) / d("rho"))
                    "p2" -> d("p1") - 0.5 * d("rho") * (d("v2") * d("v2") - d("v1") * d("v1"))
                    "v2" -> sqrt(d("v1") * d("v1") + 2 * (d("p1") - d("p2")) / d("rho"))
                    "rho" -> 2 * (d("p1") - d("p2")) / (d("v2") * d("v2") - d("v1") * d("v1"))
                    else -> null
                }
            }),

        // ---- 振动与波 ----
        FormulaSpec("振动与波", "osc_spring", "弹簧振子周期", "T = 2π√(m/k)",
            listOf(Field("T", "周期 T", "s"), Field("m", "质量 m", "kg"), Field("k", "劲度系数 k", "N/m")),
            note = "与振幅无关，k 为劲度系数",
            solve = { k, m ->
                fun d(s: String) = k.getValue(s)
                when (m) {
                    "T" -> 2 * PI * sqrt(d("m") / d("k"))
                    "m" -> d("k") * (d("T") / (2 * PI)).let { q -> q * q }
                    "k" -> 4 * PI * PI * d("m") / (d("T") * d("T"))
                    else -> null
                }
            }),

        // ---- 振动与波 ----
        FormulaSpec("振动与波", "osc_f", "频率与周期", "f = 1/T",
            listOf(Field("f", "频率 f", "Hz"), Field("T", "周期 T", "s")),
            note = "Hz 与 s 互为倒数",
            solve = { k, m ->
                fun d(s: String) = k.getValue(s)
                when (m) {
                    "f" -> 1.0 / d("T")
                    "T" -> 1.0 / d("f")
                    else -> null
                }
            }),

        // ---- 振动与波 ----
        FormulaSpec("振动与波", "wave_string", "弦上驻波", "fₙ = n·v/(2L)",
            listOf(Field("f", "频率 f", "Hz"), Field("n", "谐波次数 n", ""), Field("v", "波速 v", "m/s"), Field("L", "弦长 L", "m")),
            note = "两端固定，n 为谐波次数",
            solve = { k, m ->
                fun d(s: String) = k.getValue(s)
                when (m) {
                    "f" -> d("n") * d("v") / (2 * d("L"))
                    "n" -> 2 * d("L") * d("f") / d("v")
                    "v" -> 2 * d("L") * d("f") / d("n")
                    "L" -> d("n") * d("v") / (2 * d("f"))
                    else -> null
                }
            }),

        // ---- 振动与波 ----
        FormulaSpec("振动与波", "wave_doppler", "多普勒效应", "f′ = f·v/(v−vₛ)",
            listOf(Field("fp", "观测频率 f′", "Hz"), Field("f", "声源频率 f", "Hz"), Field("v", "声速 v", "m/s"), Field("vs", "声源速度 vₛ", "m/s")),
            note = "声源靠近静止观察者，v 取 340 m/s",
            solve = { k, m ->
                fun d(s: String) = k.getValue(s)
                when (m) {
                    "fp" -> d("f") * d("v") / (d("v") - d("vs"))
                    "f" -> d("fp") * (d("v") - d("vs")) / d("v")
                    "v" -> d("fp") * d("vs") / (d("fp") - d("f"))
                    "vs" -> d("v") * (1 - d("f") / d("fp"))
                    else -> null
                }
            }),

        // ---- 交流电 ----
        FormulaSpec("交流电", "ac_xl", "感抗", "X_L = 2πfL",
            listOf(Field("XL", "感抗 X_L", "Ω"), Field("f", "频率 f", "Hz"), Field("L", "电感 L", "H")),
            note = "频率越高，线圈阻碍越大",
            solve = { k, m ->
                fun d(s: String) = k.getValue(s)
                when (m) {
                    "XL" -> 2 * PI * d("f") * d("L")
                    "f" -> d("XL") / (2 * PI * d("L"))
                    "L" -> d("XL") / (2 * PI * d("f"))
                    else -> null
                }
            }),

        // ---- 交流电 ----
        FormulaSpec("交流电", "ac_xc", "容抗", "X_C = 1/(2πfC)",
            listOf(Field("XC", "容抗 X_C", "Ω"), Field("f", "频率 f", "Hz"), Field("C", "电容 C", "F")),
            note = "频率越高，电容阻碍越小",
            solve = { k, m ->
                fun d(s: String) = k.getValue(s)
                when (m) {
                    "XC" -> 1.0 / (2 * PI * d("f") * d("C"))
                    "f" -> 1.0 / (2 * PI * d("C") * d("XC"))
                    "C" -> 1.0 / (2 * PI * d("f") * d("XC"))
                    else -> null
                }
            }),

        // ---- 交流电 ----
        FormulaSpec("交流电", "ac_z", "串联 RLC 阻抗", "Z = √(R² + (X_L−X_C)²)",
            listOf(Field("Z", "阻抗 Z", "Ω"), Field("R", "电阻 R", "Ω"), Field("XL", "感抗 X_L", "Ω"), Field("XC", "容抗 X_C", "Ω")),
            note = "谐振时 X_L = X_C，阻抗最小且等于 R",
            solve = { k, m ->
                fun d(s: String) = k.getValue(s)
                when (m) {
                    "Z" -> sqrt(d("R") * d("R") + (d("XL") - d("XC")).let { q -> q * q })
                    "R" -> sqrt(d("Z") * d("Z") - (d("XL") - d("XC")).let { q -> q * q })
                    "XL" -> d("XC") + sqrt(d("Z") * d("Z") - d("R") * d("R"))
                    "XC" -> d("XL") - sqrt(d("Z") * d("Z") - d("R") * d("R"))
                    else -> null
                }
            }),

        // ---- 交流电 ----
        FormulaSpec("交流电", "ac_res", "RLC 谐振频率", "f₀ = 1/(2π√(LC))",
            listOf(Field("f0", "谐振频率 f₀", "Hz"), Field("L", "电感 L", "H"), Field("C", "电容 C", "F")),
            note = "此时电路呈纯电阻性",
            solve = { k, m ->
                fun d(s: String) = k.getValue(s)
                when (m) {
                    "f0" -> 1.0 / (2 * PI * sqrt(d("L") * d("C")))
                    "L" -> 1.0 / (4 * PI * PI * d("C") * d("f0") * d("f0"))
                    "C" -> 1.0 / (4 * PI * PI * d("L") * d("f0") * d("f0"))
                    else -> null
                }
            }),

        // ---- 交流电 ----
        FormulaSpec("交流电", "ac_power", "交流有功功率", "P = V·I·cosφ",
            listOf(Field("P", "有功功率 P", "W"), Field("V", "电压有效值 V", "V"), Field("I", "电流有效值 I", "A"), Field("phi", "相位差 φ", "°")),
            note = "φ 为电压与电流相位差，单位为度",
            solve = { k, m ->
                fun d(s: String) = k.getValue(s)
                when (m) {
                    "P" -> d("V") * d("I") * cos(Math.toRadians(d("phi")))
                    "V" -> d("P") / (d("I") * cos(Math.toRadians(d("phi"))))
                    "I" -> d("P") / (d("V") * cos(Math.toRadians(d("phi"))))
                    "phi" -> Math.toDegrees(acos(d("P") / (d("V") * d("I"))))
                    else -> null
                }
            }),

        // ---- 近代物理 ----
        FormulaSpec("近代物理", "mod_photon", "光子能量", "E = h·c/λ",
            listOf(Field("E", "光子能量 E", "J"), Field("lambda", "波长 λ", "m")),
            note = "λ 用米；也可用 E(eV)=1240/λ(nm)",
            solve = { k, m ->
                fun d(s: String) = k.getValue(s)
                when (m) {
                    "E" -> PhysConstants.h * PhysConstants.c / d("lambda")
                    "lambda" -> PhysConstants.h * PhysConstants.c / d("E")
                    else -> null
                }
            }),

        // ---- 近代物理 ----
        FormulaSpec("近代物理", "mod_debroglie", "德布罗意波长", "λ = h/(m·v)",
            listOf(Field("lambda", "波长 λ", "m"), Field("m", "质量 m", "kg"), Field("v", "速度 v", "m/s")),
            note = "微观粒子的波动性",
            solve = { k, m ->
                fun d(s: String) = k.getValue(s)
                when (m) {
                    "lambda" -> PhysConstants.h / (d("m") * d("v"))
                    "m" -> PhysConstants.h / (d("lambda") * d("v"))
                    "v" -> PhysConstants.h / (d("lambda") * d("m"))
                    else -> null
                }
            }),

        // ---- 近代物理 ----
        FormulaSpec("近代物理", "mod_photoeffect", "光电效应", "K = h·f − W",
            listOf(Field("K", "最大初动能 K", "J"), Field("f", "入射光频率 f", "Hz"), Field("W", "逸出功 W", "J")),
            note = "K 为光电子最大初动能，W 为逸出功",
            solve = { k, m ->
                fun d(s: String) = k.getValue(s)
                when (m) {
                    "K" -> PhysConstants.h * d("f") - d("W")
                    "f" -> (d("K") + d("W")) / PhysConstants.h
                    "W" -> PhysConstants.h * d("f") - d("K")
                    else -> null
                }
            }),

        // ---- 近代物理 ----
        FormulaSpec("近代物理", "mod_massenergy", "质能方程", "E = m·c²",
            listOf(Field("E", "能量 E", "J"), Field("m", "质量 m", "kg")),
            note = "c 取 299792458 m/s",
            solve = { k, m ->
                fun d(s: String) = k.getValue(s)
                when (m) {
                    "E" -> d("m") * PhysConstants.c * PhysConstants.c
                    "m" -> d("E") / (PhysConstants.c * PhysConstants.c)
                    else -> null
                }
            }),

        // ---- 近代物理 ----
        FormulaSpec("近代物理", "mod_decay", "放射性衰变", "N = N₀·(½)^(t/T)",
            listOf(Field("N", "剩余核数 N", ""), Field("N0", "初始核数 N₀", ""), Field("t", "经过时间 t", ""), Field("T", "半衰期 T", "")),
            note = "T 为半衰期，t 与 T 单位需一致",
            solve = { k, m ->
                fun d(s: String) = k.getValue(s)
                when (m) {
                    "N" -> d("N0") * 0.5.pow(d("t") / d("T"))
                    "N0" -> d("N") / 0.5.pow(d("t") / d("T"))
                    "t" -> d("T") * log2(d("N0") / d("N"))
                    "T" -> d("t") / log2(d("N0") / d("N"))
                    else -> null
                }
            }),

        // ---- 近代物理 ----
        FormulaSpec("近代物理", "mod_ev", "焦耳转电子伏", "E(eV) = E(J)/e",
            listOf(Field("eV", "能量 E", "eV"), Field("EJ", "能量 E", "J")),
            note = "1 eV = 1.602176634×10⁻¹⁹ J",
            solve = { k, m ->
                fun d(s: String) = k.getValue(s)
                when (m) {
                    "eV" -> d("EJ") / PhysConstants.e
                    "EJ" -> d("eV") * PhysConstants.e
                    else -> null
                }
            }),
    )

    fun byGroup(group: String): List<FormulaSpec> = all.filter { it.group == group }
}
