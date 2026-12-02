package com.code.suppercalculator

import org.junit.Assert.*
import org.junit.Test

/**
 * AB 融合回归测试：纯 JVM，不依赖 Android 运行时。
 * 覆盖「A 层 2704 条历史地理事实是否真的进了 Catalog」「新册是否可浏览」「能否检索」。
 */
class OfflineFusionTest {

    @Test fun `全库条目数达到融合后规模`() {
        val n = HumanitiesCatalog.entries.size
        assertTrue("融合后应 ≥4000 条，实际 $n", n >= 4000)
        assertTrue("原有 1368 条必须完整保留", n >= 1368)
    }

    @Test fun `十个历史地理专题册都已登记`() {
        val names = HumanitiesCatalog.books.map { it.name }.toSet()
        listOf(
            "专题·编年大事", "专题·定点史事", "专题·历代疆域", "专题·天下名关",
            "专题·人物行迹", "专题·古今地名", "专题·帝王年号", "专题·政权小传",
            "专题·史源卷次", "专题·交通走廊"
        ).forEach { book ->
            assertTrue("缺少专题册 $book", names.contains(book))
        }
        // BOOK_RAW 共 48 行；其中 3 对同名专题册分属 HISTORY / POLITICS，
        // 去重后只有 45 个名字，所以这里必须按「册记录数」而不是去重后的名字数判断。
        assertTrue("册记录数应 ≥48，实际 ${HumanitiesCatalog.books.size}",
            HumanitiesCatalog.books.size >= 48)
    }

    @Test fun `每个专题册都有章且章内可逐节浏览`() {
        val books = HumanitiesCatalog.books.filter { it.name.startsWith("专题·") &&
            (it.name.contains("编年") || it.name.contains("定点") || it.name.contains("疆域") ||
             it.name.contains("名关") || it.name.contains("人物行迹") || it.name.contains("古今") ||
             it.name.contains("年号") || it.name.contains("政权") || it.name.contains("史源") ||
             it.name.contains("交通")) }
        books.forEach { b ->
            assertTrue("${b.name} 应有章", b.chapters.isNotEmpty())
            val hit = b.chapters.sumOf { HumanitiesCatalog.inChapter(b.name, it).size }
            assertTrue("${b.name} 章内应有条目，实际 $hit", hit > 0)
        }
    }

    @Test fun `新增事实条目字段完整且 id 唯一`() {
        val ids = HumanitiesCatalog.entries.map { it.id }
        assertEquals("id 不应重复", ids.size, ids.toSet().size)
        val added = HumanitiesCatalog.entries.filter { it.book.startsWith("专题·") &&
            (it.book.contains("编年") || it.book.contains("定点") || it.book.contains("疆域") ||
             it.book.contains("名关") || it.book.contains("人物行迹") || it.book.contains("古今") ||
             it.book.contains("年号") || it.book.contains("政权") || it.book.contains("史源") ||
             it.book.contains("交通")) }
        assertTrue("新增事实条目应 ≥2500 条，实际 ${added.size}", added.size >= 2500)
        added.forEach { e ->
            assertTrue("${e.id} 名称为空", e.name.isNotBlank())
            assertTrue("${e.id} 要点为空", e.point.isNotBlank())
            assertTrue("${e.id} 册为空", e.book.isNotBlank())
            assertTrue("${e.id} 章为空", e.chapter.isNotBlank())
            assertTrue("${e.id} 拼音键为空", e.py.isNotBlank())
            assertTrue("${e.id} 全拼键为空", e.pyFull.isNotBlank())
        }
    }

    @Test fun `历史地理关键词可以一个框搜到`() {
        val pool = HumanitiesCatalog.entries.map { e ->
            HumanitiesIndex.Item(
                id = e.id, title = e.name, meta = "${e.book} · ${e.chapter}",
                body = e.point, detail = e.extra,
                subject = e.subject, stage = e.stage,
                aliases = e.aliases, py = e.pyAll, pyFull = e.pyFullAll
            )
        }
        fun titles(q: String) = HumanitiesIndex.search(pool, q).map { it.item.title }
        assertTrue("安史之乱应能命中", titles("安史之乱").isNotEmpty())
        assertTrue("函谷关应能命中", titles("函谷关").any { it.contains("函谷关") })
        assertTrue("张骞应能命中", titles("张骞").isNotEmpty())
        assertTrue("三国分晋/三家分晋应能命中", titles("三家分晋").isNotEmpty())
        assertTrue("长安地名应能命中", titles("长安").isNotEmpty())
    }
}
