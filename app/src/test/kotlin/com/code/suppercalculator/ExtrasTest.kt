package com.code.suppercalculator

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*

class ExtrasTest {

    // ==================== 量纲与单位引擎 ====================
    @Test fun `unit parsing and conversion`() {
        val v = UnitEngine.parse("36 km/h")!!
        assertEquals(10.0, v.inUnit(UnitEngine.find("m/s")!!), 1e-9)
        assertEquals(36.0, v.inUnit(UnitEngine.find("km/h")!!), 1e-9)

        val c = UnitEngine.parse("2.5 mol/L")!!
        assertEquals(Dim.CONCENTRATION, c.dim)
        assertEquals(2500.0, c.siValue, 1e-9)

        val liter = UnitEngine.q(10.0, "L")
        assertEquals(0.01, liter.siValue, 1e-12)
        assertEquals(10.0, liter.inUnit(UnitEngine.find("L")!!), 1e-9)
    }

    @Test fun `temperature offsets are correct`() {
        val k0 = UnitEngine.q(0.0, "℃")
        assertEquals(273.15, k0.siValue, 1e-9)
        assertEquals(212.0, UnitEngine.q(100.0, "℃").inUnit(UnitEngine.find("℉")!!), 1e-6)
        assertEquals(273.15, UnitEngine.q(0.0, "℃").inUnit(UnitEngine.find("K")!!), 1e-9)
    }

    @Test fun `dimension arithmetic and checks`() {
        val force = UnitEngine.q(2.0, "kg") * UnitEngine.q(3.0, "m/s²")
        assertEquals(Dim.FORCE, force.dim)
        assertEquals(6.0, force.siValue, 1e-9)
        assertTrue(UnitEngine.dimensionCheck("1 J", "1 kJ").startsWith("量纲一致"))
        assertTrue(UnitEngine.dimensionCheck("1 J", "1 N").startsWith("量纲不一致"))
        assertNotNull(UnitEngine.bestUnit(UnitEngine.q(3600.0, "s")))
        assertTrue(UnitEngine.autoText(UnitEngine.q(1000.0, "J")).contains("千焦") ||
            UnitEngine.autoText(UnitEngine.q(1000.0, "J")).contains("kJ") ||
            UnitEngine.autoText(UnitEngine.q(1000.0, "J")).contains("焦"))
    }

    @Test fun `science bridges connect chemistry and physics`() {
        val p = ScienceBridge.concentrationToPressure(1.0, 273.15)
        assertEquals(1000.0 * PhysConstants.R * 273.15, p, 1.0)
        assertEquals(1.0, ScienceBridge.pressureToConcentration(p, 273.15), 1e-9)
        assertEquals(1.0, ScienceBridge.joulesToElectronVolt(PhysConstants.e), 1e-9)
        assertEquals(1800.0 * 1000.0, ScienceBridge.molarEnergyToJoules(1800.0, 1.0), 1e-6)
    }

    // ==================== 数学补充子领域 ====================
    @Test fun `vector operations`() {
        val a = doubleArrayOf(1.0, 2.0, 3.0)
        val b = doubleArrayOf(4.0, 5.0, 6.0)
        assertEquals(32.0, VectorOps.dot(a, b), 1e-9)
        assertArrayEquals(doubleArrayOf(-3.0, 6.0, -3.0), VectorOps.cross(a, b), 1e-9)
        assertEquals(90.0, VectorOps.angleDeg(doubleArrayOf(1.0, 0.0), doubleArrayOf(0.0, 1.0)), 1e-6)
        assertEquals(1.0, VectorOps.norm(VectorOps.unit(a)), 1e-9)
        assertNotNull(VectorOps.parse("1,2,3"))
        assertNull(VectorOps.parse("1,2,3,4"))
    }

    @Test fun `probability distributions`() {
        assertEquals(0.1171875, Probability.binomialPmf(10, 3, 0.5), 1e-12)
        assertEquals(1.0, Probability.binomialCdf(10, 10, 0.5), 1e-9)
        assertEquals(exp(-2.0), Probability.poissonPmf(2.0, 0), 1e-12)
        assertEquals(0.5, Probability.normalCdf(0.0, 0.0, 1.0), 1e-6)
        assertTrue(Probability.normalBetween(-1.0, 1.0, 0.0, 1.0) > 0.68)
    }

    @Test fun `sequences and numerical tools`() {
        assertEquals(25.0, Sequences.arithmeticSum(1.0, 2.0, 5), 1e-9)
        assertEquals(2.0, Sequences.geometricInfiniteSum(1.0, 0.5)!!, 1e-9)
        assertNull(Sequences.geometricInfiniteSum(1.0, 2.0))
        assertEquals(55L, Sequences.fibonacci(10))
        assertTrue(Sequences.sigma("1/n^2", 1, 200) > 1.6)
        assertEquals(1.0 / 3.0, Numerical.trapezoid("x^2", 0.0, 1.0, 2000), 1e-6)
        assertEquals(sqrt(2.0), Numerical.secant("x^2-2", 0.0, 2.0)!!, 1e-8)
        assertEquals(17.0, Numerical.poly(listOf(1.0, 2.0, 3.0), 2.0), 1e-9)
    }

    // ==================== 化学补充子领域 ====================
    @Test fun `electrochemistry`() {
        assertEquals(1.15916, Electrochem.nernst25(1.10, 2, 0.01), 1e-4)
        assertEquals(1.10, Electrochem.cellPotential(1.10, 0.0), 1e-9)
        val m = Electrochem.electrolysisMass(63.546, 2.0, 1800.0, 2)
        assertTrue(m > 1.0 && m < 2.0)
        assertTrue(Electrochem.equilibriumConstant(1.10, 2) > 1.0)
    }

    @Test fun `thermochemistry methane combustion`() {
        val dh = ThermoChem.reactionEnthalpy(
            mapOf("CH4" to 1, "O2" to 2),
            mapOf("CO2" to 1, "H2O" to 2)
        )!!
        assertEquals(-890.36, dh, 0.1)
        assertTrue(ThermoChem.reactionEnthalpy(mapOf("Xx" to 1), emptyMap()) == null)
        assertEquals(200.0, ThermoChem.fromBondEnergies(listOf(400.0, 300.0), listOf(500.0)), 1e-9)
    }

    @Test fun `equilibrium and buffers`() {
        assertEquals(4.76, Equilibrium.bufferPh(4.76, 0.1, 0.1), 1e-9)
        assertTrue(Equilibrium.weakAcidExactPh(1.8e-5, 0.1) in 2.8..3.0)
        val kc = 0.5
        assertEquals(kc, Equilibrium.kcFromKp(Equilibrium.kpFromKc(kc, 1), 1), 1e-9)
        assertEquals(ChemConstants.KW / 1.8e-5, Equilibrium.kbFromKa(1.8e-5), 1e-20)
        assertTrue(Equilibrium.precipitation(1e-8, 1e-10).contains("沉淀"))
        assertEquals(1e-5, Equilibrium.solubilityAB(1e-10), 1e-15)
    }

    // ==================== 物理补充公式：48 个里新增 24 个 ====================
    @Test fun `extra formula catalog`() {
        assertEquals(24, ExtraFormulas.all.size)
        assertEquals(48, PhysicsFormulas.all.size + ExtraFormulas.all.size)
        assertEquals(48, (PhysicsFormulas.all + ExtraFormulas.all).map { it.id }.toSet().size)
        ExtraFormulas.groupOrder.forEach { g ->
            assertTrue("$g 应有公式", ExtraFormulas.byGroup(g).isNotEmpty())
        }
    }

    /** 每个补充公式：先用正向求主变量，再逐字段反解校验自洽 */
    @Test fun `every extra formula can reverse-solve its fields`() {
        ExtraFormulas.all.forEach { spec ->
            val primary = spec.fields.first().key
            val seed = seedFor(spec.id)
            val forward = PhysicsFormulas.solve(spec, seed, primary)
            assertNotNull("${spec.id} 正向求 $primary 失败", forward)
            assertFalse("${spec.id} 正向结果非有限值", forward!!.isNaN() || forward.isInfinite())

            val full = seed.toMutableMap()
            full[primary] = forward

            var solvable = 0
            spec.fields.forEach { f ->
                val known = full.filterKeys { it != f.key }
                val got = PhysicsFormulas.solve(spec, known, f.key)
                if (got != null) {
                    solvable++
                    val expected = full.getValue(f.key)
                    val tol = abs(expected) * 1e-5 + 1e-6
                    assertEquals("${spec.id} 反解 ${f.key}", expected, got, tol)
                }
            }
            assertTrue("${spec.id} 没有任何可解字段", solvable > 0)
        }
    }

    private fun seedFor(id: String): Map<String, Double> = when (id) {
        "rot_tau" -> mapOf("I" to 2.0, "alpha" to 3.0)
        "rot_point" -> mapOf("m" to 2.0, "r" to 3.0)
        "rot_disk" -> mapOf("m" to 2.0, "R" to 3.0)
        "rot_L" -> mapOf("I" to 2.0, "omega" to 3.0)
        "rot_Ek" -> mapOf("I" to 2.0, "omega" to 3.0)
        "fluid_hydro" -> mapOf("rho" to 1000.0, "h" to 5.0)
        "fluid_buoy" -> mapOf("rho" to 1000.0, "V" to 0.01)
        "fluid_cont" -> mapOf("v1" to 2.0, "A2" to 3.0, "v2" to 4.0)
        "fluid_bernoulli" -> mapOf("v1" to 2.0, "p2" to 100000.0, "v2" to 4.0, "rho" to 1000.0)
        "osc_spring" -> mapOf("m" to 2.0, "k" to 8.0)
        "osc_f" -> mapOf("T" to 2.0)
        "wave_string" -> mapOf("n" to 2.0, "v" to 340.0, "L" to 1.0)
        "wave_doppler" -> mapOf("f" to 1000.0, "v" to 340.0, "vs" to 20.0)
        "ac_xl" -> mapOf("f" to 50.0, "L" to 0.1)
        "ac_xc" -> mapOf("f" to 50.0, "C" to 1e-4)
        "ac_z" -> mapOf("R" to 10.0, "XL" to 20.0, "XC" to 5.0)
        "ac_res" -> mapOf("L" to 0.1, "C" to 1e-4)
        "ac_power" -> mapOf("V" to 220.0, "I" to 2.0, "phi" to 30.0)
        "mod_photon" -> mapOf("lambda" to 5e-7)
        "mod_debroglie" -> mapOf("m" to 9.1e-31, "v" to 1e6)
        "mod_photoeffect" -> mapOf("f" to 1e15, "W" to 3e-19)
        "mod_massenergy" -> mapOf("m" to 1.0)
        "mod_decay" -> mapOf("N0" to 1000.0, "t" to 10.0, "T" to 5.0)
        "mod_ev" -> mapOf("EJ" to PhysConstants.e)
        else -> error("缺少 seed：$id")
    }

    // ==================== 综合解题台与符号注解 ====================
    @Test fun `workbench cases produce cross-subject steps`() {
        assertEquals(7, ScienceWorkbench.cases.size)
        ScienceWorkbench.cases.forEach { c ->
            val numeric = c.params.associate { it.key to it.defaultValue.toDouble() }
            val steps = c.solve(numeric)
            assertTrue("${c.id} 步骤太少", steps.size >= 3)
            val subjects = steps.map { it.subject }.toSet()
            assertTrue("${c.id} 应跨多个环节", subjects.size >= 2)
            assertTrue("${c.id} 结论为空", c.conclusion(numeric, steps).isNotBlank())
            steps.forEach { s ->
                assertTrue("${c.id} 步骤公式为空", s.formula.isNotBlank())
                assertTrue("${c.id} 步骤解释为空", s.explain.isNotBlank())
            }
        }
    }

    @Test fun `workbench recognition and formula lookup`() {
        assertEquals("gas_state", ScienceWorkbench.recognize("2 mol 理想气体在 300 K 下占 10 L，求压强")?.id)
        assertEquals("combustion_heat", ScienceWorkbench.recognize("甲烷燃烧放热能让水升温多少")?.id)
        assertNull(ScienceWorkbench.recognize("今天天气不错"))
        assertEquals(3, ScienceWorkbench.searchFormulas("").size)
        assertTrue(ScienceWorkbench.searchFormulas("谐振").isNotEmpty())
        assertTrue(ScienceWorkbench.searchFormulas("理想气体").isNotEmpty())
        assertTrue(ScienceWorkbench.prefill(
            ScienceWorkbench.cases.first { it.id == "gas_state" },
            "2 mol 气体 300 K 10 L"
        )["n"] == "2")
    }

    @Test fun `symbol notes cover all formulas and keyboard`() {
        assertTrue(SymbolNotes.keyboard.any { it.symbol == "sin" })
        assertTrue(SymbolNotes.common.any { it.symbol == "pH" })
        assertTrue(SymbolNotes.common.any { it.symbol == "λ" })
        (PhysicsFormulas.all + ExtraFormulas.all).forEach { spec ->
            spec.fields.forEach { f ->
                val n = SymbolNotes.noteForField(spec, f)
                assertTrue("${spec.id}/${f.key} 注解为空", n.meaning.isNotBlank())
                assertTrue("${spec.id}/${f.key} 中文名为空", n.cn.isNotBlank())
            }
        }
        assertTrue(SymbolNotes.formulaRemark("ideal_gas").contains("理想气体"))
        assertTrue(SymbolNotes.oneLine(SymbolNotes.keyboard.first()).contains("正弦"))
    }
}
