package com.code.suppercalculator

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*

class GeneralSolverTest {

    private fun must(text: String): GeneralOutcome {
        val g = GeneralSolver.solve(text)
        assertNotNull("未能求解：$text", g)
        assertTrue("步骤为空：$text", g!!.steps.isNotEmpty())
        g.steps.forEach { s ->
            assertTrue("步骤标题为空（$text）", s.title.isNotBlank())
            assertTrue("步骤解释为空（$text）", s.explain.isNotBlank())
        }
        return g
    }

    // ==================== 中文应用题 ====================
    @Test fun `鸡兔同笼 20 头 56 脚`() {
        val g = must("笼子里关着鸡和兔，从上面数一共有 20 个头，从下面数一共有 56 只脚。求鸡和兔各有几只？")
        assertTrue(g.family.contains("应用题") || g.family.contains("方程组"))
        assertEquals(2, g.equations.size)
        val all = g.equations.joinToString(" ") + " " + g.conclusion
        assertTrue("应含鸡 12 只的解，实际：$all", all.contains("12"))
        assertTrue("应含兔 8 只的解，实际：$all", all.contains("8"))
    }

    @Test fun `和差问题`() {
        val g = must("两个数的和是 48，差是 12，求这两个数。")
        assertTrue(g.conclusion.contains("30"))
        assertTrue(g.conclusion.contains("18"))
    }

    @Test fun `相遇与追及`() {
        val a = must("甲乙两地相距 240 km，两车同时相向出发，速度分别为 60 km/h 和 40 km/h，几小时相遇？")
        assertTrue(a.conclusion.contains("2.4"))
        val b = must("两人相距 100 m 同向前进，前面的人速度 3 m/s，后面的 5 m/s，几秒追上？")
        assertTrue(b.conclusion.contains("50"))
    }

    @Test fun `合作工程与溶液混合`() {
        val a = must("一项工程甲单独做 12 天完成，乙单独做 18 天完成，两人合作几天完成？")
        assertTrue(a.conclusion.contains("7.2"))
        val b = must("把 10% 的盐水 200 g 与 25% 的盐水 300 g 混合，混合后浓度是多少？")
        assertTrue(b.conclusion.contains("19"))
    }

    @Test fun `几何自动列式`() {
        val a = must("直角三角形两直角边分别为 5 和 12，求斜边。")
        assertTrue(a.conclusion.contains("13"))
        val b = must("圆的半径是 5，求面积")
        assertTrue(b.conclusion.contains("78.5"))
    }

    // ==================== 方程与算式 ====================
    @Test fun `一元二次方程求两个根`() {
        val g = must("解方程 x^2-5x+6=0")
        assertTrue(g.conclusion.contains("2") || g.conclusion.contains("3"))
        assertTrue(g.steps.any { it.title.contains("扫描") || it.title.contains("移项") })
    }

    @Test fun `非线性方程数值求根`() {
        val g = must("解方程 x^3-2x-5=0")
        assertTrue(g.conclusion.contains("2.09"))
    }

    @Test fun `纯算式求值`() {
        val g = must("计算 (12+8)*3-2^5")
        assertTrue(g.conclusion.contains("28"))
    }

    // ==================== 单位 / 物理 / 化学 ====================
    @Test fun `单位换算`() {
        val g = must("把 36 km/h 换算成 m/s")
        assertTrue(g.conclusion.contains("10"))
    }

    @Test fun `物理公式路由到动能`() {
        val g = must("一个 2 kg 的物体以 10 m/s 运动，求它的动能")
        assertTrue(g.family.contains("物理"))
        assertTrue(g.conclusion.contains("100"))
    }

    @Test fun `化学摩尔质量与配平`() {
        val a = must("求 Ca(OH)2 的摩尔质量")
        assertTrue(a.conclusion.contains("74.0"))
        val b = must("配平 C2H6 + O2 = CO2 + H2O")
        assertTrue(b.conclusion.contains("CO2") || b.conclusion.contains("H2O"))
        assertTrue(b.equations.first().contains("C2H6"))
    }

    // ==================== 自由列式 ====================
    @Test fun `自由列式三元线性方程组`() {
        val raw = "x+y+z=6\n2x-y+z=3\nx+2y-z=2"
        val g = GeneralSolver.solveEquations(raw)
        assertEquals(3, g.equations.size)
        assertTrue(g.conclusion.contains("x = 1"))
        assertTrue(g.conclusion.contains("y = 2"))
        assertTrue(g.conclusion.contains("z = 3"))
        assertTrue(g.steps.any { it.title.contains("高斯") })
    }

    @Test fun `自由列式隐式乘与小数`() {
        val g = GeneralSolver.solveEquations("2x+4y=56\nx+y=20")
        assertTrue(g.conclusion.contains("x = 12"))
        assertTrue(g.conclusion.contains("y = 8"))
    }

    @Test fun `自由列式超定方程给出最小二乘提示`() {
        val g = GeneralSolver.solveEquations("x=1\nx=3")
        assertTrue(g.conclusion.contains("1") || g.conclusion.contains("3") || g.conclusion.contains("2"))
        assertTrue(g.steps.isNotEmpty())
    }

    @Test fun `自由列式无唯一解不崩溃`() {
        val g = GeneralSolver.solveEquations("x+y=1\n2x+2y=2")
        assertNotNull(g)
        assertTrue(g.steps.isNotEmpty())
        assertTrue(g.conclusion.isNotBlank())
    }

    @Test fun `自由列式多元非线性给出引导`() {
        val g = GeneralSolver.solveEquations("x*y=6\nx+y=5")
        assertNotNull(g)
        assertTrue(g.conclusion.isNotBlank())
        assertTrue(g.steps.isNotEmpty())
    }

    // ==================== 多变量表达式解析器 ====================
    @Test fun `多变量表达式解析`() {
        assertEquals(28.0, MultiVarEvaluator("(12+8)*3-2^5").eval(emptyMap()), 1e-9)
        assertEquals(20.0, MultiVarEvaluator("2x+4y").eval(mapOf("x" to 2.0, "y" to 4.0)), 1e-9)
        assertEquals(25.0, MultiVarEvaluator("3(x+1)+4").eval(mapOf("x" to 6.0)), 1e-9)
        assertEquals(9.0, MultiVarEvaluator("x^2").eval(mapOf("x" to 3.0)), 1e-9)
        assertEquals(1.0, MultiVarEvaluator("sin(pi/2)").eval(emptyMap()), 1e-9)
        assertEquals(5.0, MultiVarEvaluator("sqrt(25)").eval(emptyMap()), 1e-9)
        assertEquals(2.0, MultiVarEvaluator("v0*t").eval(mapOf("v0" to 2.0, "t" to 1.0)), 1e-9)
        val vars = MultiVarEvaluator.variablesOf("2x+4y+sqrt(z)")
        assertEquals(listOf("x", "y", "z"), vars)
    }

    @Test fun `中文题目不会让解析器崩溃`() {
        val g = GeneralSolver.solveEquations("解方程 x+y=20 和 2x+4y=56")
        assertNotNull(g)
        assertTrue(g.steps.isNotEmpty())
    }

    @Test fun `例题清单完整且都能求解`() {
        assertEquals(14, GeneralSolver.examples.size)
        GeneralSolver.examples.forEach { (label, text) ->
            val g = GeneralSolver.solve(text)
            assertNotNull("例题「$label」未能求解：$text", g)
            assertTrue("例题「$label」结论为空", g!!.conclusion.isNotBlank())
        }
    }
}
