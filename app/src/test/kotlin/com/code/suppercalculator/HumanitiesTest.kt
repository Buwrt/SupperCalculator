package com.code.suppercalculator

import org.junit.Assert.*
import org.junit.Test

/** v2.6.5「人文」离线数据层回归测试：纯 Kotlin，无需 Android 环境。 */
class HumanitiesTest {

    private val subjects = HumSubject.values().toList()
    private val stages = HumStage.values().toList()

    @Test fun `四个数据集都有内容且规模够覆盖三学段两学科`() {
        assertTrue(HumanitiesData.timeline.size >= 60)
        assertTrue(HumanitiesData.knowledge.size >= 25)
        assertTrue(HumanitiesData.quiz.size >= 25)
        assertTrue(HumanitiesData.cards.size >= 30)
    }

    @Test fun `每个学科与学段组合在四种形态里都不是空的`() {
        subjects.forEach { s -> stages.forEach { st ->
            assertTrue("${s.label}/${st.label} 缺时间线",
                HumanitiesData.searchTimeline("", s, st).isNotEmpty())
            assertTrue("${s.label}/${st.label} 缺知识点",
                HumanitiesData.searchKnowledge("", s, st).isNotEmpty())
            assertTrue("${s.label}/${st.label} 缺题库",
                HumanitiesData.searchQuiz("", s, st).isNotEmpty())
            assertTrue("${s.label}/${st.label} 缺概念卡",
                HumanitiesData.searchCards("", s, st).isNotEmpty())
        } }
    }

    @Test fun `所有条目 id 唯一且关键字段不为空`() {
        val ids = HumanitiesData.timeline.map { it.id } +
            HumanitiesData.knowledge.map { it.id } +
            HumanitiesData.quiz.map { it.id } +
            HumanitiesData.cards.map { it.id }
        assertEquals("id 不应重复", ids.size, ids.toSet().size)

        HumanitiesData.timeline.forEach {
            assertTrue(it.title.isNotBlank() && it.summary.isNotBlank() &&
                it.significance.isNotBlank() && it.yearLabel.isNotBlank() && it.era.isNotBlank())
        }
        HumanitiesData.knowledge.forEach {
            assertTrue(it.title.isNotBlank() && it.chapter.isNotBlank() && it.points.isNotEmpty())
            it.points.forEach { p -> assertTrue(p.isNotBlank()) }
        }
        HumanitiesData.quiz.forEach {
            assertTrue(it.stem.isNotBlank() && it.explanation.isNotBlank() && it.options.isNotEmpty())
        }
        HumanitiesData.cards.forEach {
            assertTrue(it.name.isNotBlank() && it.brief.isNotBlank() && it.detail.isNotBlank())
        }
    }

    @Test fun `时间线按年份严格有序且公元前用负数`() {
        val years = HumanitiesData.timeline.map { it.yearOrder }
        assertEquals("时间线应已排序", years.sorted(), years)
        assertTrue("应包含公元前条目", years.any { it < 0 })
        assertTrue("应包含 21 世纪条目", years.any { it >= 2000 })
        assertTrue("1840 年鸦片战争应在表里", HumanitiesData.timeline.any { it.yearOrder == 1840 })
        assertTrue("1978 年十一届三中全会应在表里",
            HumanitiesData.timeline.any { it.yearOrder == 1978 && it.title.contains("十一届三中全会") })
    }

    @Test fun `题库答案索引合法且选项不重复`() {
        HumanitiesData.quiz.forEach { q ->
            assertTrue("${q.id} 答案越界", q.answerIndex in q.options.indices)
            assertEquals("${q.id} 选项重复", q.options.size, q.options.toSet().size)
            when (q.type) {
                QuizType.SINGLE -> assertEquals("${q.id} 单选题应 4 项", 4, q.options.size)
                QuizType.JUDGE -> {
                    assertEquals("${q.id} 判断题应 2 项", 2, q.options.size)
                    assertEquals("${q.id} 判断题选项应为正确/错误",
                        listOf("正确", "错误"), q.options)
                }
            }
            assertTrue("${q.id} 应给解析", q.explanation.length >= 15)
        }
    }

    @Test fun `判分函数正确且返回正确答案文本`() {
        val q = HumanitiesData.quiz.first { it.type == QuizType.SINGLE }
        val right = HumanitiesData.checkAnswer(q, q.answerIndex)
        assertTrue(right.first)
        assertEquals(q.options[q.answerIndex], right.second)
        val wrongIndex = (0 until q.options.size).first { it != q.answerIndex }
        assertFalse(HumanitiesData.checkAnswer(q, wrongIndex).first)
    }

    @Test fun `学科筛选不串科`() {
        HumanitiesData.timeline.filter { it.subject == HumSubject.HISTORY }
            .forEach { assertNotEquals(HumSubject.POLITICS, it.subject) }
        assertTrue(HumanitiesData.searchKnowledge("", HumSubject.POLITICS, null)
            .all { it.subject == HumSubject.POLITICS })
        assertTrue(HumanitiesData.searchCards("", HumSubject.HISTORY, null)
            .all { it.subject == HumSubject.HISTORY })
    }

    @Test fun `学段筛选精确生效且全部学段为空 stage 时返回全部`() {
        assertEquals(HumanitiesData.timeline.size,
            HumanitiesData.searchTimeline("", null, null).size)
        assertTrue(HumanitiesData.searchQuiz("", HumSubject.POLITICS, HumStage.UNIVERSITY)
            .all { it.stage == HumStage.UNIVERSITY && it.subject == HumSubject.POLITICS })
        val junior = HumanitiesData.searchKnowledge("", HumSubject.HISTORY, HumStage.JUNIOR)
        assertTrue(junior.isNotEmpty() && junior.all { it.stage == HumStage.JUNIOR })
    }

    @Test fun `关键词搜索能命中标题别名与解析`() {
        assertTrue("搜『鸦片战争』应命中时间线",
            HumanitiesData.searchTimeline("鸦片战争", null, null).isNotEmpty())
        assertTrue("搜『科举』应命中知识点或概念卡",
            HumanitiesData.searchKnowledge("科举", null, null).isNotEmpty() ||
                HumanitiesData.searchCards("科举", null, null).isNotEmpty())
        assertTrue("搜『遵义会议』应命中时间线",
            HumanitiesData.searchTimeline("遵义会议", null, null).isNotEmpty())
        assertTrue("搜『剩余价值』应命中政治概念卡",
            HumanitiesData.searchCards("剩余价值", HumSubject.POLITICS, null).isNotEmpty())
        assertTrue("搜『孙中山』应命中人物卡",
            HumanitiesData.searchCards("孙中山", null, null).isNotEmpty())
        assertTrue("乱搜一气应为空",
            HumanitiesData.searchTimeline("不存在的关键词XYZ", null, null).isEmpty())
    }

    @Test fun `概念卡别名前缀已剥离且标签与别名互不污染`() {
        HumanitiesData.cards.forEach { c ->
            c.aliases.forEach { a ->
                assertFalse("别名不应带 @ 前缀", a.startsWith("@"))
                assertTrue("别名不应为空", a.isNotBlank())
            }
            c.tags.forEach { t ->
                assertFalse("标签不应带 @ 前缀", t.startsWith("@"))
                assertTrue("标签不应为空", t.isNotBlank())
            }
        }
        val confucius = HumanitiesData.cards.first { it.name == "孔子" }
        assertTrue(confucius.aliases.contains("孔丘"))
        assertTrue(HumanitiesData.searchCards("孔丘", null, null).any { it.name == "孔子" })
    }

    @Test fun `统计文案随筛选变化`() {
        val all = HumanitiesData.stats(null, null)
        val histJunior = HumanitiesData.stats(HumSubject.HISTORY, HumStage.JUNIOR)
        assertNotEquals(all, histJunior)
        assertTrue(all.contains("条时间线") && all.contains("个知识点") &&
            all.contains("道题") && all.contains("张卡"))
    }
}
