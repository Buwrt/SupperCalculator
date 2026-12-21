package com.code.suppercalculator

import org.junit.Assert.*
import org.junit.Test

/**
 * v2.7.4「舆图能查时间、能看这个时期发生了什么」回归测试。
 *
 * 用户反馈：图片能看了，但「什么时期发生了什么检查不了，也搜索不了时间」。
 * 本测试锁死年份区间解析、按年份/朝代/事件搜索、以及同期史事列表。
 */
class AtlasQueryTest {

    @Test fun `事件库含编年大事定点史事与教材时间线且按年份有序`() {
        val all = AtlasEvents.all
        assertTrue("事件总数应 ≥1500，实际 ${all.size}", all.size >= 1500)
        assertTrue("应含编年大事", all.any { it.kind == "编年大事" })
        assertTrue("应含定点史事", all.any { it.kind == "定点史事" })
        assertTrue("应含教材时间线", all.any { it.kind == "教材时间线" })
        val years = all.map { it.year }
        assertEquals("年份应有序", years.sorted(), years)
        assertTrue("最早应到战国", years.first() <= -403)
        assertTrue("应含近现代", years.last() >= 2000)
        assertEquals("前 403", AtlasEvents.yearLabel(-403))
        assertEquals("1840", AtlasEvents.yearLabel(1840))
    }

    @Test fun `每帧年份区间合法且能覆盖关键年份`() {
        val fs = AtlasFrames.frames
        assertEquals(224, fs.size)
        assertTrue("每帧起年不大于止年", fs.all { it.yearStart <= it.yearEnd })
        assertTrue("每帧 caption 非空", fs.all { it.caption.isNotBlank() })
        val cases = listOf(-403, -221, 618, 755, 1368, 1840, 1911, 1945)
        cases.forEach { y ->
            val f = AtlasFrames.frameForYear(y)
            assertNotNull("$y 年应能定位到舆图帧", f)
            assertTrue("$y 年应落在帧区间内（${f!!.yearStart}~${f.yearEnd}）",
                y >= (f.yearStart - 3) && y <= (f.yearEnd + 3))
        }
        assertEquals("qin", AtlasFrames.frameForYear(-221)!!.dynasty)
    }

    @Test fun `按年份搜索能落到对应疆域图`() {
        val qin = AtlasFrames.search("前221")
        assertTrue("搜前221 应有结果", qin.isNotEmpty())
        assertEquals("应落到秦代帧", "qin", qin.first().dynasty)

        val opium = AtlasFrames.search("1840")
        assertTrue("搜 1840 应有结果", opium.isNotEmpty())
        assertTrue("1840 应落在清晚期帧", opium.first().dynasty == "qing")

        val tang = AtlasFrames.search("755")
        assertTrue("搜 755 应有结果", tang.isNotEmpty())
        assertEquals("755 应落到唐代帧", "tang", tang.first().dynasty)
    }

    @Test fun `按朝代与事件关键词搜索`() {
        val song = AtlasFrames.search("北宋")
        assertTrue("搜北宋应有结果", song.isNotEmpty())
        assertTrue("应全部是北宋帧", song.all { it.dynasty == "beisong" })

        val war = AtlasFrames.search("安史之乱")
        assertTrue("按事件关键词也应命中 caption，实际 ${war.size}", war.isNotEmpty())
        assertTrue("命中帧应在唐代", war.all { it.dynasty == "tang" })
    }

    @Test fun `当前帧能列出这个时期发生了什么`() {
        val qin = AtlasFrames.frameForYear(-221)!!
        val ev = AtlasEvents.forFrame(qin)
        assertTrue("秦统一那一幅应能列出同期史事，实际 ${ev.size}", ev.isNotEmpty())
        assertTrue("应含秦统一/郡县/咸阳，实际：${ev.take(5).map { it.title }}",
            ev.any { it.title.contains("统一") || it.title.contains("郡县") || it.site.contains("咸阳") })
        assertTrue("同期史事年份应落在扩展区间内", ev.all { it.year >= qin.yearStart - 12 && it.year <= qin.yearEnd + 12 })

        val tang = AtlasFrames.frameForYear(755)!!
        val tev = AtlasEvents.forFrame(tang)
        assertTrue("755 年那幅应能查到安史之乱", tev.any { it.title.contains("安史") || it.detail.contains("安史") })
    }

    @Test fun `事件搜索结果与舆图帧可互相跳转`() {
        val hits = AtlasEvents.search("1840")
        assertTrue("搜 1840 应命中史事", hits.isNotEmpty())
        val f = AtlasFrames.frameForYear(hits.first().year)
        assertNotNull("史事年份应能定位到舆图帧", f)

        val byName = AtlasEvents.search("安史之乱")
        assertTrue("按事件名应能搜到史事", byName.isNotEmpty())
        assertTrue("搜到的应是安史相关条目", byName.any { it.title.contains("安史") || it.detail.contains("安史") })

        val byEvent = AtlasFrames.frameForYear(byName.first { it.title.contains("安史") }.year)
        assertNotNull(byEvent)
        assertEquals("安史之乱应落在唐代帧", "tang", byEvent!!.dynasty)
    }

    @Test fun `解题台对年份题与舆图题仍能作答`() {
        val y = GeneralSolver.solve("公元前221年发生了什么？")
        assertNotNull(y)
        assertTrue("年份题应归人文学科", y!!.family.startsWith("人文·"))
        val a = GeneralSolver.solve("安史之乱发生在哪一年？当时的疆域在舆图里看哪一幅？")
        assertNotNull(a)
        assertTrue("应给出结论", a!!.conclusion.isNotBlank())
        assertTrue("应带舆图定位提示",
            (a.conclusion + a.tip + a.steps.joinToString { it.title + it.result + it.explain }).contains("舆图"))
    }
}
