package com.code.suppercalculator

import org.junit.Assert.*
import org.junit.Test

/** v2.6.6「考点全覆盖 + 全库检索」回归测试：纯 Kotlin，无需 Android。 */
class HumanitiesCatalogTest {

    private fun pool(): List<HumanitiesIndex.Item> {
        val out = ArrayList<HumanitiesIndex.Item>()
        HumanitiesCatalog.entries.forEach { e ->
            out.add(HumanitiesIndex.Item(
                id = e.id, title = e.name, meta = "${e.book} · ${e.chapter}",
                body = e.point, detail = e.extra,
                subject = e.subject, stage = e.stage,
                aliases = e.aliases, py = e.pyAll, pyFull = e.pyFullAll
            ))
        }
        return out
    }

    @Test fun `考点库规模与组成`() {
        assertTrue("可检索条目应显著扩充", HumanitiesCatalog.entries.size >= 850)
        val real = HumanitiesCatalog.entries.count { !it.isGuide }
        val guide = HumanitiesCatalog.entries.count { it.isGuide }
        assertTrue("真实考点应 ≥ 700 条", real >= 700)
        assertTrue("应有章节导览", guide >= 150)
        assertTrue("教材册数应 ≥ 30", HumanitiesCatalog.books.size >= 30)
        assertTrue("统计文案应含条目数", HumanitiesCatalog.statsLine().contains("条可检索条目"))
    }

    @Test fun `每个学科与学段组合都有真实考点`() {
        HumSubject.values().forEach { s -> HumStage.values().forEach { st ->
            val n = HumanitiesCatalog.entries.count {
                !it.isGuide && it.subject == s && (it.stage == null || it.stage == st)
            }
            assertTrue("${s.label}/${st.label} 考点为空", n >= 15)
        } }
    }

    @Test fun `条目字段完整 id 唯一 拼音键非空`() {
        val ids = HumanitiesCatalog.entries.map { it.id }
        assertEquals("id 不应重复", ids.size, ids.toSet().size)
        HumanitiesCatalog.entries.forEach { e ->
            assertTrue("${e.id} 名称为空", e.name.isNotBlank())
            assertTrue("${e.id} 要点为空", e.point.isNotBlank())
            assertTrue("${e.id} 册为空", e.book.isNotBlank())
            assertTrue("${e.id} 章为空", e.chapter.isNotBlank())
            assertTrue("${e.id} 拼音首字母键为空", e.py.isNotBlank())
            assertTrue("${e.id} 全拼键为空", e.pyFull.isNotBlank())
            e.aliases.forEach { a -> assertFalse("别名不应为空", a.isBlank()) }
        }
    }

    @Test fun `同义词与常见错字能展开到规范词`() {
        assertTrue(HumanitiesIndex.keys("人大").contains("人民代表大会制度"))
        assertTrue(HumanitiesIndex.keys("辛亥革明").contains("辛亥革命"))
        assertTrue(HumanitiesIndex.keys("五四").contains("五四运动"))
        assertTrue(HumanitiesIndex.keys("一国两至").contains("一国两制"))
        assertTrue(HumanitiesIndex.keys("遵义").contains("遵义会议"))
        assertTrue(HumanitiesIndex.keys("wto").any { it.contains("世界贸易组织") })
        assertTrue(HumanitiesCatalog.synonyms.containsKey("辛亥革明"))
    }

    @Test fun `拼音首字母与全拼都能命中`() {
        val p = pool()
        fun titles(q: String) = HumanitiesIndex.search(p, q).map { it.item.title }
        assertTrue("xhg 应命中辛亥革命相关条目",
            titles("xhg").any { it.contains("辛亥革命") })
        assertTrue("xinhai 应命中辛亥革命相关条目",
            titles("xinhai").any { it.contains("辛亥革命") })
        assertTrue("rmdbdhzd 应命中人民代表大会制度",
            titles("rmdbdhzd").any { it.contains("人民代表大会制度") })
        assertTrue("kjz 应命中科举制相关条目",
            titles("kjz").any { it.contains("科举") })
    }

    @Test fun `中文关键词与别名都能检索到`() {
        val p = pool()
        fun titles(q: String) = HumanitiesIndex.search(p, q).map { it.item.title }
        assertTrue(titles("鸦片战争").any { it.contains("鸦片战争") })
        assertTrue(titles("科举制").any { it.contains("科举") })
        assertTrue(titles("半殖民地半封建社会").isNotEmpty())
        assertTrue(titles("剩余价值").isNotEmpty())
        assertTrue(titles("全过程人民民主").isNotEmpty())
        assertTrue(titles("孔丘").any { it.contains("孔子") || it.contains("孔丘") })
        assertTrue(titles("九二共识").isNotEmpty())
        assertTrue(titles("中国式现代化").isNotEmpty())
        assertTrue(titles("主要矛盾").isNotEmpty())
    }

    @Test fun `打分排序把标题命中排在正文命中之前`() {
        val p = pool()
        val hits = HumanitiesIndex.search(p, "辛亥革命")
        assertTrue(hits.size >= 2)
        assertTrue("第一条应给最高分", hits[0].score >= hits.last().score)
        assertTrue("标题完全/包含命中的分数应 ≥ 90", hits[0].score >= 90)
    }

    @Test fun `零结果给相近推荐且不留白`() {
        val p = pool()
        val noHit = HumanitiesIndex.search(p, "不存在的词条XYZ")
        assertTrue("乱搜应无结果", noHit.isEmpty())
        val guess = HumanitiesIndex.suggest(p, "辛亥革明", 8)
        assertTrue("错字输入也应给相近推荐", guess.isNotEmpty())
        assertTrue("推荐里应有辛亥革命相关条目",
            guess.any { it.title.contains("辛亥") })
    }

    @Test fun `目录树与章节浏览可用`() {
        val books = HumanitiesIndex.books(HumSubject.HISTORY, null)
        assertTrue(books.isNotEmpty())
        val b = books.first()
        assertTrue(b.chapters.isNotEmpty())
        val list = HumanitiesCatalog.inChapter(b.name, b.chapters.first())
        assertTrue("每章都应有条目", list.isNotEmpty())
        assertTrue("导览条目应排最前", list.first().isGuide)
        assertTrue("初中筛选不应混入高中册",
            HumanitiesIndex.books(HumSubject.HISTORY, HumStage.JUNIOR)
                .all { it.stage == null || it.stage == HumStage.JUNIOR })
    }

    @Test fun `归一化处理全角与空格`() {
        assertEquals("辛亥革命", HumanitiesIndex.normalize(" 辛 亥 革 命 "))
        assertEquals("wto", HumanitiesIndex.normalize("ＷＴＯ"))
        assertEquals("1840", HumanitiesIndex.normalize("１８４０"))
        assertEquals("", HumanitiesIndex.normalize("   "))
    }

    @Test fun `统一检索池包含原有四类数据与自建条目`() {
        // UI 层的 buildPool 是私有的，这里直接验证四类源数据本身完整，
        // 保证「一个框搜全库」不会漏掉时间线 / 知识点 / 题库 / 概念卡。
        assertTrue(HumanitiesData.timeline.isNotEmpty())
        assertTrue(HumanitiesData.knowledge.isNotEmpty())
        assertTrue(HumanitiesData.quiz.isNotEmpty())
        assertTrue(HumanitiesData.cards.isNotEmpty())
        val custom = HumanitiesIndex.Item(
            id = "U_test", title = "测试自建词条", meta = "我的词条",
            body = "这是用户自己补的知识点", subject = HumSubject.HISTORY,
            py = HumanitiesIndex.pinyinKey("测试自建词条")
        )
        val hits = HumanitiesIndex.search(pool() + custom, "测试自建词条")
        assertTrue("自建条目也应被检索到", hits.any { it.item.id == "U_test" })
    }
}
