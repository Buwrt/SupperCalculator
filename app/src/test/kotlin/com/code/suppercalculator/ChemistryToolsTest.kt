package com.code.suppercalculator

import org.junit.Assert.*
import org.junit.Test

/** v2.6：化学页三处改动（结果可读性、方程式查询、周期表）的回归测试 */
class ChemistryToolsTest {

    private val limewater = "Ca(OH)2 + CO2 = CaCO3 + H2O"

    @Test fun `澄清石灰水配平结果清晰可读`() {
        val r = ChemBalancer.balanceDetailed(limewater)
        assertTrue(r.ok)
        assertEquals("Ca(OH)2 + CO2 → CaCO3 + H2O", r.equation)
        assertFalse("不应再出现 ==> ", r.equation.contains("==>"))
        assertFalse("纯计量式 equation 保持不含状态符号（供求解器/测试用）",
            r.equation.contains("↓") || r.equation.contains("↑"))
        assertEquals(2, r.left.size)
        assertEquals(2, r.right.size)
        assertTrue("系数应为最简整数", r.left.all { it.coefficient == 1 } && r.right.all { it.coefficient == 1 })
        assertTrue("应说明碳酸钙是沉淀，实际：${r.notes}", r.notes.any { it.contains("碳酸钙") && it.contains("沉淀") })
        assertTrue("物质对照应含中文名，实际：${r.substances}",
            r.substances.any { it.contains("氢氧化钙") } && r.substances.any { it.contains("二氧化碳") })
        assertTrue("应给出反应类型说明", r.notes.any { it.contains("反应类型") })
    }

    @Test fun `兼容旧调用的 balance 也用中文箭头`() {
        val s = ChemBalancer.balance(limewater)
        assertTrue(s.contains("→"))
        assertFalse(s.contains("==>"))
        assertTrue(s.contains("沉淀"))
        assertEquals("2H2 + O2 → 2H2O", ChemBalancer.balance("H2 + O2 = H2O"))
        val d = ChemBalancer.balanceDetailed("H2 + O2 = H2O")
        assertEquals(2, d.left[0].coefficient)
        assertEquals(2, d.right[0].coefficient)
    }

    @Test fun `v2_6_1 逐元素守恒校验表可读且正确`() {
        val r = ChemBalancer.balanceDetailed(limewater)
        assertTrue(r.ok)
        assertEquals("石灰水反应应涉及 4 种元素，实际：${r.checks}", 4, r.checks.size)
        assertTrue("每一行都要守恒", r.checks.all { it.ok })
        assertTrue("校验行要有中文名", r.checks.all { it.nameCn.isNotBlank() && it.nameCn != it.symbol })
        val oxygen = r.checks.first { it.symbol == "O" }
        assertEquals("氧左边应为 4 个", 4, oxygen.left)
        assertEquals("氧右边应为 4 个", 4, oxygen.right)

        val burn = ChemBalancer.balanceDetailed("H2 + O2 = H2O")
        assertTrue(burn.ok)
        assertTrue("配平后各元素仍守恒", burn.checks.all { it.ok })
        val h = burn.checks.first { it.symbol == "H" }
        assertEquals(4, h.left)
        assertEquals(4, h.right)
    }

    @Test fun `错误输入给中文提示而不是崩溃`() {
        val noEq = ChemBalancer.balanceDetailed("Ca(OH)2 + CO2")
        assertFalse(noEq.ok)
        assertTrue(noEq.message.contains("等号"))

        val badCase = ChemBalancer.balanceDetailed("CA + O2 = CAO")
        assertFalse(badCase.ok)
        assertTrue("应提示大小写，实际：${badCase.message}",
            badCase.message.contains("大小写") || badCase.message.contains("未知元素"))

        val empty = ChemBalancer.balanceDetailed("")
        assertFalse(empty.ok)
        assertTrue(empty.message.isNotBlank())
    }

    @Test fun `反应物已有气体时生成气体不再标上升箭头`() {
        val r = ChemBalancer.balanceDetailed("C2H6 + O2 = CO2 + H2O")
        assertTrue(r.ok)
        assertTrue("应解释为什么 CO2 不标 ↑，实际：${r.notes}", r.notes.any { it.contains("不再标注") })
        assertFalse("燃烧反应不应给 CO2 标 ↑", r.notes.any { it.contains("二氧化碳（CO2）是气体，用 ↑ 表示") })
    }

    @Test fun `方程式库可搜索且条目完整`() {
        assertTrue("应内置不少于 40 条反应，实际 ${EquationLibrary.all.size}", EquationLibrary.all.size >= 40)
        assertTrue(EquationLibrary.search("石灰石").any { it.id == "caco3_hcl" })
        assertTrue(EquationLibrary.search("石灰石").any { it.id == "caco3_dec" })
        assertTrue(EquationLibrary.search("二氧化碳").isNotEmpty())
        assertTrue(EquationLibrary.search("CO2").isNotEmpty())
        val neutral = EquationLibrary.search("", "中和反应")
        assertTrue(neutral.isNotEmpty())
        assertTrue(neutral.all { it.category == "中和反应" })
        assertTrue(EquationLibrary.search("不存在的反应xyz").isEmpty())
        assertTrue(EquationLibrary.readingGuide.size >= 5)
    }

    @Test fun `库里每条反应的化学式都能被配平器解析`() {
        EquationLibrary.all.forEach { e ->
            val substances = e.raw.replace("=", "+").split("+").map { it.trim() }.filter { it.isNotEmpty() }
            substances.forEach { f ->
                try {
                    assertTrue("「${e.name}」里的 $f 解析后应非空", ChemBalancer.parseFormula(f).isNotEmpty())
                } catch (ex: Exception) {
                    fail("「${e.name}」里的化学式 $f 无法解析：${ex.message}")
                }
            }
        }
    }

    @Test fun `代表性反应都能配平成功`() {
        listOf("caco3_hcl", "limewater_co2", "h2_o2", "naoh_hcl", "fe_cuso4", "kmno4_dec", "ch4_burn")
            .forEach { id ->
                val e = EquationLibrary.all.first { it.id == id }
                val r = ChemBalancer.balanceDetailed(e.raw)
                assertTrue("「${e.name}」应能配平，实际：${r.message}", r.ok)
                assertTrue("「${e.name}」应给出可读方程式", r.equation.contains("→"))
            }
    }

    // ==================== v2.6.3：↑↓ 重新写回方程式本体 ====================

    @Test fun `生成气体时方程式里出现上箭头并给出逐条解释`() {
        // 用户截图那道题：碳酸钠与盐酸反应，反应物无气体，CO2 应标 ↑，且无沉淀
        val r = ChemBalancer.balanceDetailed("Na2CO3 + HCl = NaCl + H2O + CO2")
        assertTrue(r.ok)
        assertTrue("教材写法里应出现 CO2↑，实际：${r.annotatedEquation}",
            r.annotatedEquation.contains("CO2↑"))
        assertFalse("本题无沉淀，不应出现 ↓", r.annotatedEquation.contains("↓"))
        assertEquals(1, r.markDetails.size)
        assertEquals("↑", r.markDetails[0].symbol)
        assertEquals("CO2", r.markDetails[0].formula)
        assertTrue("标注解释要有中文名与依据",
            r.markDetails[0].nameCn.contains("二氧化碳") && r.markDetails[0].reason.isNotBlank())
        assertFalse(r.gasSuppressed)
        assertTrue("纯计量式仍保持干净", !r.equation.contains("↑"))
    }

    @Test fun `生成沉淀时方程式里出现下箭头`() {
        val r = ChemBalancer.balanceDetailed(limewater)
        assertTrue(r.ok)
        assertTrue("石灰水题应标出 CaCO3↓，实际：${r.annotatedEquation}",
            r.annotatedEquation.contains("CaCO3↓"))
        assertEquals(1, r.markDetails.size)
        assertEquals("↓", r.markDetails[0].symbol)
        assertTrue(r.markDetails[0].reason.contains("析出"))
        assertTrue("兼容调用也应带上 ↓，实际：${ChemBalancer.balance(limewater)}",
            ChemBalancer.balance(limewater).contains("CaCO3↓"))
    }

    @Test fun `反应物已有气体时生成气体不再标上箭头`() {
        val r = ChemBalancer.balanceDetailed("C2H6 + O2 = CO2 + H2O")
        assertTrue(r.ok)
        assertFalse("燃烧反应不应给 CO2 标 ↑，实际：${r.annotatedEquation}",
            r.annotatedEquation.contains("↑"))
        assertTrue("应标记「因反应物已有气体而未标注」供界面解释", r.gasSuppressed)
        assertTrue(r.notes.any { it.contains("不再标注") })
    }

    @Test fun `既无气体也无沉淀时两个符号都不出现但仍有说明`() {
        val r = ChemBalancer.balanceDetailed("H2 + O2 = H2O")
        assertTrue(r.ok)
        assertTrue(r.markDetails.isEmpty())
        assertFalse(r.annotatedEquation.contains("↑"))
        assertFalse(r.annotatedEquation.contains("↓"))
        assertEquals("2H2 + O2 → 2H2O", r.annotatedEquation)
        assertEquals("2H2 + O2 → 2H2O", ChemBalancer.balance("H2 + O2 = H2O"))
    }

    @Test fun `状态符号不参与配平系数计算`() {
        val a = ChemBalancer.balanceDetailed("Na2CO3 + HCl = NaCl + H2O + CO2")
        val b = ChemBalancer.balanceDetailed("Na2CO3 + HCl = NaCl + H2O + CO2↑")
        // 第二种输入会在解析时被清理掉 ↑（parseFormula 忽略非字母数字括号字符），结果应一致
        assertTrue(a.ok && b.ok)
        assertEquals(a.equation, b.equation)
        assertTrue(a.checks.all { it.ok })
    }

    // ==================== v2.6.4：化合价全部给确定值，可自定义 ====================

    @Test fun `92 种元素的常见化合价全部是明确数值且无占位文字`() {
        AtomicData.all.forEach { e ->
            val v = ElementMeta.valenceOf(e.symbol)
            assertTrue("${e.symbol} 的化合价不应为空", v.isNotBlank())
            assertFalse("${e.symbol} 不应再出现占位文字，实际：$v", v.contains("见教材"))
            assertTrue("${e.symbol} 应给出明确数字，实际：$v", v.any { it.isDigit() })
        }
        assertEquals("92 种元素都应返回明确值", 92,
            AtomicData.all.count { ElementMeta.valenceOf(it.symbol).isNotBlank() })
    }

    @Test fun `代表性元素化合价与教材口径一致`() {
        assertEquals("+1", ElementMeta.valenceOf("H"))
        assertEquals("−2", ElementMeta.valenceOf("O"))
        assertEquals("−4、+2、+4", ElementMeta.valenceOf("C"))
        assertEquals("+2、+3", ElementMeta.valenceOf("Fe"))
        assertEquals("+2、+4", ElementMeta.valenceOf("Pb"))
        assertEquals("+3", ElementMeta.valenceOf("La"))
        assertEquals("+3、+4、+5、+6", ElementMeta.valenceOf("U"))
        assertTrue("稀有气体也要给确定值", ElementMeta.valenceOf("He").contains("0"))
        assertTrue("氙在化合物中的价态也要列出", ElementMeta.valenceOf("Xe").contains("+8"))
    }

    @Test fun `自定义显示值优先于内置值且可恢复`() {
        val custom = mapOf("Fe" to "+6（我指定的）", "O" to "−1")
        assertEquals("+6（我指定的）", ElementMeta.displayValence("Fe", custom))
        assertEquals("−1", ElementMeta.displayValence("O", custom))
        assertEquals("+1", ElementMeta.displayValence("Na", custom))
        assertEquals("+2、+3", ElementMeta.displayValence("Fe", emptyMap()))
        assertFalse("空白自定义值不应生效",
            ElementMeta.displayValence("Fe", mapOf("Fe" to "  ")).contains("我指定的"))
    }

    @Test fun `未知符号也返回确定值而不是占位`() {
        val v = ElementMeta.valenceOf("Xx")
        assertTrue(v.isNotBlank())
        assertFalse(v.contains("见教材"))
        assertTrue(v.any { it.isDigit() })
    }

    @Test fun `元素周期表数据完整且中文名齐全`() {
        assertEquals(92, AtomicData.all.size)
        assertTrue("所有元素都要有中文名", AtomicData.all.all { it.nameCn != it.symbol && it.nameCn.isNotBlank() })
        assertEquals("铁", AtomicData.info("Fe")?.nameCn)
        assertEquals("钙", AtomicData.info("Ca")?.nameCn)
        assertEquals(20, AtomicData.info("Ca")?.number)
        assertEquals(7, ElementMeta.periods.size)
        assertEquals(1, ElementMeta.periodOf(1))
        assertEquals(3, ElementMeta.periodOf(11))
        assertEquals(6, ElementMeta.periodOf(57))
        assertEquals(7, ElementMeta.periodOf(89))
        assertEquals("卤素", ElementMeta.categoryOf(17))
        assertEquals("稀有气体", ElementMeta.categoryOf(10))
        assertTrue(ElementMeta.search("铁").any { it.symbol == "Fe" })
        assertTrue(ElementMeta.search("卤素").size >= 5)
    }
}
