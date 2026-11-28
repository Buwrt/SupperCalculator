package com.code.suppercalculator

import org.junit.Assert.*
import org.junit.Test

/**
 * 针对用户两张截图的回归测试：
 * 图1「CO 和 CO₂ 混合气…（C=12，O=16）」被误判成「方程格式有误」；
 * 图2「石灰石三问」被错套成理想气体模板，且三个子问题只给一个结果。
 */
class MultiQuestionTest {

    private val mixtureProblem =
        "CO 和 CO2 混合气共 10 mol，总质量 360 g，求两者各多少 mol？（C=12，O=16）"

    private val limestoneProblem =
        "实验室用足量稀盐酸与 25 g 石灰石反应制取 CO₂。已知石灰石中 CaCO₃ 含量为 80%，杂质既不反应也不溶解。\n" +
            "请计算：\n" +
            "生成 CO₂ 多少克？\n" +
            "同时生成 CaCl₂ 多少克？\n" +
            "若 CO₂ 密度按 2.0 g/L 计，约收集到多少升气体？"

    @Test fun `原子量标注不会被当成方程`() {
        assertFalse("中文题干含（C=12，O=16）不应判为方程", looksLikeEquationInput(mixtureProblem))
        assertTrue("真方程仍然要判为方程", looksLikeEquationInput("x+y=20\n2x+4y=56"))
        assertFalse("纯中文题不应判为方程", looksLikeEquationInput(limestoneProblem))
        assertEquals("CO2 和 CaCO3", normalizeSubscripts("CO₂ 和 CaCO₃"))
        assertEquals("CaCl2", normalizeSubscripts("CaCl₂"))
    }

    @Test fun `混合气组成题能解出两组分各 5 mol`() {
        val g = GeneralSolver.solve(mixtureProblem)
        assertNotNull("混合气题应能求解", g)
        assertEquals("应用题·混合物", g!!.family)
        assertTrue("应列出质量守恒方程，实际：${g.equations}", g.equations.any { it.contains("28") && it.contains("44") })
        assertTrue("结论应给出 CO 的量，实际：${g.conclusion}", g.conclusion.contains("5"))
        assertTrue("步骤应包含摩尔质量计算", g.steps.any { it.title.contains("摩尔质量") })
        assertTrue("不应出现格式有误", g.title.contains("格式有误").not())
    }

    @Test fun `石灰石题识别为三个子问题并逐问作答`() {
        val g = GeneralSolver.solve(limestoneProblem)
        assertNotNull("石灰石题应能求解", g)
        assertEquals("化学·计量", g!!.family)
        assertEquals("应识别出 3 个子问题，实际 ${g.questions.size}", 3, g.questions.size)
        g.questions.forEach { sa ->
            assertTrue("每一问都要有问句", sa.question.isNotBlank())
            assertTrue("每一问都要有答案，实际：${sa.answer}", sa.answer.isNotBlank())
            assertTrue("每一问都要有依据", sa.basis.isNotBlank())
        }
        // 三问分别是 CO2 质量、CaCl2 质量、CO2 体积
        assertTrue("第 1 问应为 CO₂ 质量，实际：${g.questions[0].answer}", g.questions[0].answer.contains("g CO₂"))
        assertTrue("第 2 问应为 CaCl₂ 质量，实际：${g.questions[1].answer}", g.questions[1].answer.contains("CaCl2"))
        assertTrue("第 3 问应为气体体积，实际：${g.questions[2].answer}", g.questions[2].answer.contains("L"))
    }

    @Test fun `石灰石题数值合理`() {
        val g = GeneralSolver.solve(limestoneProblem)!!
        val mCarbonate = ChemQuant.molarMass("CaCO3")
        val n = 20.0 / mCarbonate                  // 25 g × 80% = 20 g 纯 CaCO3
        val expectedCO2 = n * ChemQuant.molarMass("CO2")
        val expectedSalt = n * ChemQuant.molarMass("CaCl2")
        val expectedVolume = expectedCO2 / 2.0

        assertTrue("CO₂ 质量应在 8~9 g，实际 ${fmtNum(expectedCO2)}", expectedCO2 in 8.0..9.0)
        assertTrue("CaCl₂ 质量应在 21~23 g，实际 ${fmtNum(expectedSalt)}", expectedSalt in 21.0..23.0)
        assertTrue("体积应在 4~5 L，实际 ${fmtNum(expectedVolume)}", expectedVolume in 4.0..5.0)

        val all = g.questions.joinToString(" ") { it.answer } + g.conclusion
        assertTrue("答案里应出现 CO₂ 质量数值", all.contains(fmtNum(expectedCO2)) || all.contains("8.79"))
        assertTrue("答案里应出现体积数值", all.contains(fmtNum(expectedVolume)) || all.contains("4.39"))
        assertTrue("结论要写明共几问", g.conclusion.contains("3 个子问题"))
    }

    @Test fun `石灰石题不再被错套成理想气体模板`() {
        assertNull("不应再命中跨学科理想气体模板", ScienceWorkbench.recognize(limestoneProblem))
        // 但真正的理想气体题仍要能命中模板
        assertEquals(
            "gas_state",
            ScienceWorkbench.recognize("2 mol 理想气体在 300 K 下占 10 L，求压强是多少 kPa")?.id
        )
    }

    @Test fun `例题清单包含两道新题且都能求解`() {
        val labels = GeneralSolver.examples.map { it.first }
        assertTrue(labels.contains("混合气组成"))
        assertTrue(labels.contains("石灰石三问"))
        GeneralSolver.examples.forEach { (label, text) ->
            val g = GeneralSolver.solve(text)
            assertNotNull("例题「$label」未能求解", g)
            assertTrue("例题「$label」结论为空", g!!.conclusion.isNotBlank())
        }
    }
}
