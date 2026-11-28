package com.code.suppercalculator

import org.junit.Assert.*
import org.junit.Test

/**
 * v2.6.2「好多地方不能显示小数字」的回归测试。
 * parseSciSpans 是纯 Kotlin 逻辑，可在 JVM 单测里覆盖，不需要 Android 环境。
 */
class ScienceTextTest {

    private fun kinds(s: String) = parseSciSpans(s)
    private fun subText(s: String) = kinds(s).filter { it.kind == SciKind.SUB }.joinToString("") { it.text }
    private fun supText(s: String) = kinds(s).filter { it.kind == SciKind.SUP }.joinToString("") { it.text }
    private fun normalText(s: String) = kinds(s).filter { it.kind == SciKind.NORMAL }.joinToString("") { it.text }

    private val uniSub = setOf('₀','₁','₂','₃','₄','₅','₆','₇','₈','₉')
    private val uniSup = setOf('⁰','¹','²','³','⁴','⁵','⁶','⁷','⁸','⁹','⁻','⁺')

    @Test fun `ASCII 化学式里的数字自动变下标`() {
        assertEquals("2", subText("CO2"))
        assertEquals("26", subText("C2H6"))
        assertEquals("2", subText("Ca(OH)2"))
        assertEquals("24", subText("H2SO4"))
        assertEquals("23", subText("Fe2O3"))
        assertEquals("CaCO", normalText("CaCO3"))
        assertEquals("3", subText("CaCO3"))
        assertEquals("CO", normalText("CO2"))
    }

    @Test fun `系数保持正常大小不会被压成下标`() {
        val s = "2H2 + O2 → 2H2O"
        assertEquals("222", subText(s))
        assertTrue("系数 2 应为正常大小，实际：${kinds(s)}", normalText(s).contains("2"))
        assertTrue("系数 2 应出现在正常片段里", normalText(s).startsWith("2H"))
    }

    @Test fun `Unicode 下标字符还原成 ASCII 数字并保留下标语义`() {
        assertEquals("2", subText("CO₂"))
        assertEquals("3", subText("CaCO₃"))
        assertEquals("2", subText("CaCl₂"))
        assertEquals("12", subText("x₁ = x₂"))
        assertEquals("24263", subText("H₂SO₄ 与 C₂H₆ 和 O₃"))
        val joined = kinds("CO₂ 和 CaCO₃").joinToString("") { it.text }
        assertFalse("输出里不应残留 Unicode 下标字形", joined.any { it in uniSub })
        assertEquals("CO2 和 CaCO3", joined)
    }

    @Test fun `Unicode 上标字符还原成 ASCII 并保留上标语义`() {
        assertEquals("2", supText("m/s²"))
        assertEquals("3", supText("m³"))
        assertEquals("2", supText("x²"))
        assertEquals("-1", supText("A⁻¹"))
        assertEquals("23", supText("kg·m²/s³"))
        val joined = kinds("m/s² 与 m³").joinToString("") { it.text }
        assertFalse("输出里不应残留 Unicode 上标字形", joined.any { it in uniSup })
        assertEquals("m/s2 与 m3", joined)
    }

    @Test fun `普通数字不会被误伤成下标`() {
        val cases = listOf(
            "共 20 个头、56 只脚", "1 / 1", "36 km/h", "第 3 问",
            "x+y=20 换行 2x+4y=56", "2.5 mol/L", "300 K", "v=10 m/s"
        )
        cases.forEach { s ->
            assertTrue("「$s」不应出现下标，实际：${kinds(s)}", subText(s).isEmpty())
            assertEquals("「$s」长度应守恒", s.length, kinds(s).sumOf { it.text.length })
        }
    }

    @Test fun `片段拼接后长度与原串一致保障光标不错位`() {
        val cases = listOf(
            "C + O2 = CO2", "Ca(OH)2 + CO2 = CaCO3 + H2O",
            "2C2H6 + 7O2 → 4CO2 + 6H2O", "CO₂ 和 CaCO₃，m/s²",
            "x₁ = (-b + √Δ) / 2a", "n₁+n₂=n；M₁n₁+M₂n₂=m"
        )
        cases.forEach { s ->
            val joined = kinds(s).joinToString("") { it.text }
            assertEquals("「$s」拼接后长度不变", s.length, joined.length)
        }
    }

    @Test fun `配平结果方程式经渲染后仍保持系数与下标区分`() {
        val r = ChemBalancer.balanceDetailed("H2 + O2 = H2O")
        assertTrue(r.ok)
        assertEquals("2H2 + O2 → 2H2O", r.equation)
        assertEquals("222", subText(r.equation))
        assertTrue("系数 2 应在正常片段里", normalText(r.equation).contains("2"))
        assertEquals(r.equation.length, kinds(r.equation).sumOf { it.text.length })

        val lime = ChemBalancer.balanceDetailed("Ca(OH)2 + CO2 = CaCO3 + H2O")
        assertEquals("Ca(OH)2 + CO2 → CaCO3 + H2O", lime.equation)
        assertEquals("2232", subText(lime.equation))
        assertEquals("Ca(OH) + CO → CaCO + HO", normalText(lime.equation))
    }

    @Test fun `片段合并后同类相邻文本不碎片化`() {
        val spans = kinds("CO2")
        assertTrue("同类片段应合并，实际：$spans", spans.size <= 3)
        assertEquals("CO2", spans.joinToString("") { it.text })
    }
}
