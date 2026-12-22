package com.code.suppercalculator

import org.junit.Assert.*
import org.junit.Test

/**
 * 上游 jiangshan-map 信息层接入回归测试（纯 Kotlin，无需 Android）。
 *
 * 上游 README 的 Core Features 里，在位君主/年号、正史卷次史源、Ghost Boundary
 * 差分、点地溯源/点人溯事此前只在人文库里躺着，舆图页只有一张图。本测试锁死
 * 这四层数据被正确抽出、与 224 幅帧对齐、且能被检索到。
 */
class AtlasLoreTest {

    @Test fun `四层信息数据规模与帧对齐`() {
        assertEquals("在位纪年 351 条", 351, AtlasLore.reigns.size)
        assertEquals("正史卷次 59 条", 59, AtlasLore.sources.size)
        assertEquals("阶段说明与 224 幅帧严格同序", AtlasFrames.frames.size, AtlasLore.phases.size)
        assertEquals("可检索词条 701 条", 701, AtlasLore.all.size)
        assertTrue("每帧都能取到阶段", (0 until AtlasFrames.frames.size).all { AtlasLore.phaseFor(it) != null })
        assertTrue("阶段正文含 Ghost Boundary 差分",
            AtlasLore.phases.count { it.body.contains("Ghost Boundary") } >= 220)
    }

    @Test fun `近邻正统纪年覆盖关键年份`() {
        val cases = listOf(-403, -221, 618, 755, 1368, 1840, 1911, 1945)
        cases.forEach { y ->
            val r = AtlasLore.reignFor(y)
            assertNotNull("$y 应有近邻正统纪年", r)
            assertTrue("近邻纪年不晚于该年", r!!.year <= y)
            assertTrue("君主名非空", r.monarch.isNotBlank())
            assertTrue("纪年正文非空", r.body.isNotBlank())
        }
        assertEquals("周威烈王", AtlasLore.reignFor(-403)!!.monarch)
        assertEquals("秦始皇", AtlasLore.reignFor(-221)!!.monarch)
        assertEquals("唐高祖", AtlasLore.reignFor(618)!!.monarch)
        assertEquals("明太祖", AtlasLore.reignFor(1368)!!.monarch)
    }

    @Test fun `阶段按 snap 精确对齐帧且给出朝代`() {
        val p0 = AtlasLore.phaseFor(0)
        assertEquals("s_zhanguo_a", p0!!.snap)
        assertEquals("战国", p0.dynasty)
        assertTrue(p0.body.contains("三家分晋"))
        assertNotNull(AtlasLore.phaseFor(100))
        assertNotNull(AtlasLore.phaseFor(223))
        assertTrue("史源提示非空", AtlasLore.sourceHint(2).contains("《"))
        assertEquals("战国", AtlasLore.dynastyLabel("zhanguo"))
        assertEquals("清", AtlasLore.dynastyLabel("qing"))
    }

    @Test fun `点地溯源与名关形胜可检索`() {
        val hangu = AtlasLore.search("函谷关")
        assertTrue("函谷关应命中名关形胜", hangu.any { it.kind == "名关形胜" && it.title == "函谷关" })
        val place = AtlasLore.search("幽州")
        assertTrue("幽州应命中点地溯源", place.any { it.kind == "点地溯源" })
        assertTrue("地名沿革正文应给今地", place.any { it.body.contains("今") })
    }

    @Test fun `点人溯事可检索且带代表年份`() {
        val li = AtlasLore.search("李白")
        assertTrue("李白应命中点人溯事", li.any { it.kind == "点人溯事" })
        val zhuge = AtlasLore.search("诸葛亮")
        assertTrue("诸葛亮应命中点人溯事", zhuge.any { it.kind == "点人溯事" })
        assertTrue("人物行迹条目应能跳帧", AtlasLore.byKind("点人溯事").any { it.year != 0 })
    }

    @Test fun `六类词条齐备且按分类可浏览`() {
        val kinds = listOf("点地溯源", "点人溯事", "政权小传", "名关形胜", "交通走廊", "史源卷次")
        kinds.forEach { k ->
            assertTrue("$k 不应为空", AtlasLore.byKind(k).isNotEmpty())
        }
        assertEquals(291, AtlasLore.byKind("点地溯源").size)
        assertEquals(191, AtlasLore.byKind("点人溯事").size)
        assertEquals(124, AtlasLore.byKind("政权小传").size)
        assertEquals(20, AtlasLore.byKind("名关形胜").size)
        assertTrue("空查询不应返回全部词条", AtlasLore.search("").isEmpty())
    }
}
