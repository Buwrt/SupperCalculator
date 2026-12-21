package com.code.suppercalculator

import org.junit.Assert.*
import org.junit.Test

/**
 * v2.7.4「综合解题台 · 全学科」回归测试。
 *
 * 用户反馈：软件里有的学科（首页数学 / 数学 / 化学 / 物理 / 人文历史 / 人文政治 /
 * 舆图历史地理）都要能在综合解题台里贴一道题解出来。
 * 此前人文与舆图只能检索/看图，GeneralSolver 只覆盖数理化。
 */
class HumanitiesSolverTest {

    private fun solve(q: String) = GeneralSolver.solve(q)

    // ==================== 1. 数据规模 ====================

    @Test fun `人文解题数据池覆盖教材考点与时间线题库概念卡`() {
        val pool = HumanitiesSolver.pool
        assertTrue("统一条目池应 ≥4200 条，实际 ${pool.size}", pool.size >= 4200)
        assertTrue("应含教材考点", pool.any { it.kind == "考点" })
        assertTrue("应含时间线", pool.any { it.kind == "时间线" })
        assertTrue("应含知识点", pool.any { it.kind == "知识点" })
        assertTrue("应含题库", pool.any { it.kind == "题目" })
        assertTrue("应含概念卡", pool.any { it.kind in listOf("人物", "事件", "概念", "制度", "理论") })
        assertTrue("应含历史地理专题", pool.any { it.meta.contains("专题·历史地理") })
        assertTrue(HumanitiesSolver.statsLine().contains("舆图 224"))
        assertEquals(224, AtlasFrames.frames.size)
        assertNotNull("秦朝应能定位舆图帧", AtlasFrames.hint("秦朝的郡县制"))
        assertTrue(AtlasFrames.hintLine("战国七雄").contains("舆图"))
    }

    // ==================== 2. 历史 / 政治简答题 ====================

    @Test fun `历史简答题能解并逐问作答`() {
        val g = solve("简述商鞅变法的背景、内容、结果与意义")
        assertNotNull("历史简答题应能求解", g)
        assertEquals("人文·历史", g!!.family)
        assertTrue("结论应提到商鞅变法，实际：${g.conclusion}",
            g.conclusion.contains("商鞅") || g.title.contains("商鞅"))
        assertTrue("多个提问角度应逐问作答，实际 ${g.questions.size}", g.questions.size >= 2)
        assertTrue("步骤应含定位考点", g.steps.any { it.title.contains("定位考点") })
        assertTrue("步骤应含核心要点", g.steps.any { it.title.contains("核心要点") })
        assertTrue("学科链应含历史", g.steps.any { it.subject == "历史" })
        assertTrue("提示应含教材定位", g.tip.contains("教材定位"))
    }

    @Test fun `政治简答题归到政治学科`() {
        val g = solve("人民代表大会制度是什么？为什么要坚持和完善这一制度？")
        assertNotNull("政治简答题应能求解", g)
        assertEquals("人文·政治", g!!.family)
        assertTrue("应给出答案要点", g.conclusion.length >= 20)
        assertTrue(g.steps.any { it.subject == "政治" })
        assertTrue("多个角度应逐问作答", g.questions.size >= 2)
    }

    @Test fun `四段式时间线考法也能逐问作答`() {
        val g = solve("鸦片战争的背景、原因、经过、结果分别是什么？")
        assertNotNull(g)
        assertTrue(g!!.family.startsWith("人文·"))
        assertTrue("四个角度应逐问作答，实际 ${g.questions.size}", g.questions.size >= 3)
        assertTrue("逐问答案不应全为空", g.questions.all { it.answer.isNotBlank() })
    }

    // ==================== 3. 客观题 / 年份题 ====================

    @Test fun `选择题能匹配题库并判分`() {
        val q = HumanitiesData.quiz.first { it.type == QuizType.SINGLE }
        val stem = q.stem + " " + q.options.mapIndexed { i, o -> "${('A' + i)}. $o" }.joinToString(" ") + " 我选 A"
        val g = solve(stem)
        assertNotNull("选择题应能求解", g)
        assertEquals("人文·${q.subject.label}", g!!.family)
        assertTrue("结论应给答案，实际：${g.conclusion}", g.conclusion.contains("答案"))
        assertTrue("应给出解析", g.steps.any { it.title.contains("逐项核对") })
        assertTrue("应判分", g.questions.isNotEmpty())
        assertTrue("判分结果应含正确/错误", g.questions.first().answer.contains("正确") || g.questions.first().answer.contains("错误"))
    }

    @Test fun `年份题能查内置大事年表`() {
        val g = solve("公元前221年发生了什么？")
        assertNotNull("年份题应能求解", g)
        assertEquals("人文·历史", g!!.family)
        assertTrue("标题应含时间线", g.title.contains("时间线"))
        assertTrue("结论应提到秦统一，实际：${g.conclusion}", g.conclusion.contains("秦") || g.conclusion.contains("统一"))
        assertTrue("应有逐条作答", g.questions.isNotEmpty())
    }

    // ==================== 4. 历史地理（舆图） ====================

    @Test fun `历史地理题给出舆图帧定位`() {
        val g = solve("秦统一六国后推行了什么制度？当时的疆域可以在舆图里对照哪一幅？")
        assertNotNull("历史地理题应能求解", g)
        assertTrue("应归到人文或历史地理，实际 ${g!!.family}", g.family.startsWith("人文·"))
        assertTrue("应提到郡县制或舆图", g.conclusion.contains("郡县") || g.tip.contains("舆图") || g.steps.any { it.subject == "历史地理" })
        assertTrue("结论或提示应给舆图定位，实际：${g.conclusion} / ${g.tip}",
            (g.conclusion + g.tip).contains("舆图"))
    }

    @Test fun `地名沿革类题目能解`() {
        val g = solve("长安在唐代属于什么行政区划？古今地名沿革怎么查？")
        assertNotNull("地名沿革题应能求解", g)
        assertTrue(g!!.family.startsWith("人文·"))
        assertTrue("应给出要点", g.conclusion.length >= 15)
    }

    // ==================== 5. 六个学科组合 × 三学段覆盖 ====================

    @Test fun `六个学科与学段组合都有题可解`() {
        val cases = listOf(
            "初中历史：商鞅变法的内容是什么？",
            "初中政治：什么是人民代表大会制度？",
            "高中历史：三省六部制的特点和意义是什么？",
            "高中政治：社会主义基本经济制度的内容是什么？",
            "大学历史：中国近现代史纲要里新民主主义革命的意义是什么？",
            "大学政治：马克思主义的唯物史观是什么？"
        )
        cases.forEach { q ->
            val g = solve(q)
            assertNotNull("「$q」应能求解", g)
            assertTrue("「$q」应归人文学科，实际 ${g!!.family}", g.family.startsWith("人文·"))
            assertTrue("「$q」应有求解步骤", g.steps.isNotEmpty())
            assertTrue("「$q」应有结论", g.conclusion.isNotBlank())
        }
    }

    // ==================== 6. 数理化题不被抢走 ====================

    @Test fun `原有数理化路由一条都不被抢走`() {
        val balance = solve("配平 C2H6 + O2 = CO2 + H2O")
        assertNotNull(balance)
        assertEquals("化学·方程式", balance!!.family)

        val energy = solve("一个 2 kg 的物体以 10 m/s 运动，求它的动能")
        assertNotNull(energy)
        assertTrue("动能题仍应走物理，实际 ${energy!!.family}", energy.family.startsWith("物理"))

        val rabbit = solve("笼子里关着鸡和兔，从上面数一共有 20 个头，从下面数一共有 56 只脚。求鸡和兔各有几只？")
        assertNotNull(rabbit)
        assertTrue("鸡兔同笼仍应走应用题，实际 ${rabbit!!.family}", rabbit.family.startsWith("应用题"))

        val eq = solve("x+y=20\n2x+4y=56")
        assertNotNull(eq)
        assertFalse("方程组不应被判成人文", eq!!.family.startsWith("人文·"))

        val unit = solve("把 36 km/h 换算成 m/s")
        assertNotNull(unit)
        assertFalse("单位换算不应被判成人文", unit!!.family.startsWith("人文·"))
    }

    @Test fun `软件里全部学科各一题都能在综合解题台解出`() {
        val matrix = listOf(
            "数学" to "解方程 x^2-5x+6=0",
            "化学" to "求 Ca(OH)2 的摩尔质量",
            "物理" to "一个 2 kg 的物体以 10 m/s 运动，求它的动能",
            "历史" to "简述商鞅变法的背景、内容、结果与意义",
            "政治" to "人民代表大会制度是什么？为什么要坚持和完善这一制度？",
            "历史地理" to "秦统一六国后推行了什么制度？当时的疆域可以在舆图里对照哪一幅？"
        )
        matrix.forEach { (subject, q) ->
            val g = solve(q)
            assertNotNull("$subject 的题「$q」应能在综合解题台解出", g)
            assertTrue("$subject 应有求解步骤", g!!.steps.isNotEmpty())
            assertTrue("$subject 应有结论文案", g.conclusion.isNotBlank())
        }
        assertTrue("例题清单应含人文例题", GeneralSolver.examples.any { it.first.contains("历史") })
        assertTrue("例题清单应含政治例题", GeneralSolver.examples.any { it.first.contains("政治") })
        assertTrue("例题清单应含舆图例题", GeneralSolver.examples.any { it.first.contains("舆图") })
    }
}
