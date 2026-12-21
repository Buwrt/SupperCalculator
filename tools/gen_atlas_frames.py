#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
由 assets/atlas_img/index.json 生成 AtlasFrames.kt。

v2.7.4：除了给 HumanitiesSolver 提供「舆图第 N 幅」提示，还从每幅 caption 里
解析出真实起止年份（index.json 的 year 只是朝代代表年，不精确），支持：
  - 按年份搜索并定位到覆盖该年的疆域快照
  - 按朝代 / 事件关键词搜索快照
  - 与 AtlasEvents 配合回答「这个时期发生了什么」

用法：python3 tools/gen_atlas_frames.py
输出：app/src/main/kotlin/com/code/suppercalculator/AtlasFrames.kt
"""
import json, re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
IDX = ROOT / "app/src/main/assets/atlas_img/index.json"
OUT = ROOT / "app/src/main/kotlin/com/code/suppercalculator/AtlasFrames.kt"


def clean(s: str) -> str:
    return re.sub(r"[\t\r\n]", " ", s).strip()[:46]


def years_of(caption: str, fallback: int):
    """从 caption 开头抽 1~2 个年份，带「前」为负；返回 (起, 止)。"""
    head = caption[:70]
    ms = list(re.finditer(r"(前)?\s*(\d{1,4})", head))
    vals = []
    for m in ms[:2]:
        v = int(m.group(2))
        vals.append(-v if m.group(1) else v)
    if not vals:
        return fallback, fallback
    if len(vals) == 1:
        return vals[0], vals[0]
    a, b = vals
    if a > b and a > 0 and b > 0:
        a, b = b, a
    return a, b


def main():
    d = json.loads(IDX.read_text(encoding="utf-8"))
    rows, spans = [], 0
    for i, it in enumerate(d["items"]):
        cap = clean(it.get("caption", ""))
        a, b = years_of(it.get("caption", ""), it["year"])
        if a != it["year"] or b != it["year"]:
            spans += 1
        rows.append(f"{i}\t{it['year']}\t{it.get('dynasty','')}\t{cap}\t{a}\t{b}")
    raw = "\\n".join(rows)  # Kotlin 字符串里的换行转义

    kt = '''package com.code.suppercalculator

/**
 * 舆图帧索引（由 tools/gen_atlas_frames.py 从 assets/atlas_img/index.json 生成，请勿手改）。
 *
 * 每帧带 caption 解析出的真实起止年份 yearStart..yearEnd：index.json 的 year 只是
 * 朝代代表年（如唐代 30 幅都写 741），不能直接拿来按年份搜索。
 * 不依赖 Android，可在 JVM 单测里直接校验；纯离线数据。
 */
object AtlasFrames {

    data class Frame(
        val index: Int, val year: Int, val dynasty: String, val caption: String,
        val yearStart: Int, val yearEnd: Int
    )

    private const val RAW = "%s"

    val frames: List<Frame> by lazy {
        RAW.split("\\n").mapNotNull { line ->
            val c = line.split("\\t")
            if (c.size < 6) null
            else Frame(c[0].toIntOrNull() ?: 0, c[1].toIntOrNull() ?: 0, c[2], c[3],
                c[4].toIntOrNull() ?: 0, c[5].toIntOrNull() ?: 0)
        }
    }

    val count: Int get() = frames.size

    /** 朝代 key → 中文常用称呼，用于从题干里找对应帧 */
    private val DYNASTY_WORDS = listOf(
        "zhanguo" to listOf("战国", "七雄", "三家分晋"),
        "qin" to listOf("秦", "秦始皇", "郡县", "咸阳"),
        "xihan" to listOf("西汉", "汉武帝", "长安"),
        "donghan" to listOf("东汉", "光武", "洛阳"),
        "sanguo" to listOf("三国", "魏蜀吴", "赤壁"),
        "xijin" to listOf("西晋", "八王之乱"),
        "dongjin" to listOf("东晋", "十六国", "淝水"),
        "nanbei" to listOf("南北朝", "北魏", "孝文帝"),
        "sui" to listOf("隋", "大运河"),
        "tang" to listOf("唐", "贞观", "开元", "安史"),
        "wudai" to listOf("五代", "十国"),
        "beisong" to listOf("北宋", "汴京", "开封", "澶渊"),
        "nansong" to listOf("南宋", "临安", "岳飞"),
        "yuan" to listOf("元", "行省", "忽必烈"),
        "ming" to listOf("明", "朱元璋", "永乐", "应天"),
        "qing" to listOf("清", "康熙", "乾隆", "鸦片战争"),
        "roc" to listOf("民国", "辛亥", "北洋"),
        "prc" to listOf("现代", "共和国", "新中国")
    )

    /** 覆盖某年份的帧；没有区间覆盖时取区间端点最近的一幅 */
    fun frameForYear(y: Int): Frame? {
        val hit = frames.firstOrNull { y >= it.yearStart && y <= it.yearEnd }
        if (hit != null) return hit
        return frames.minByOrNull {
            kotlin.math.min(kotlin.math.abs(it.yearStart - y), kotlin.math.abs(it.yearEnd - y))
        }
    }

    /**
     * 舆图搜索：年份（1840 / 前221 / 公元前221年）→ 朝代词 → caption 事件关键词。
     * 返回按时间顺序的匹配帧，供界面列表点击跳转。
     */
    fun search(q: String, limit: Int = 40): List<Frame> {
        val s = q.trim().replace("公元前", "前").replace("公元", "")
        if (s.isEmpty()) return emptyList()
        val m = Regex("""(前)?\\s*(\\d{1,4})""").find(s)
        if (m != null && s.length <= 9) {
            var y = m.groupValues[2].toInt()
            if (m.groupValues[1].isNotEmpty()) y = -y
            val cover = frames.filter { y >= it.yearStart && y <= it.yearEnd }
            if (cover.isNotEmpty()) return cover.take(limit)
            return frames.sortedBy {
                kotlin.math.min(kotlin.math.abs(it.yearStart - y), kotlin.math.abs(it.yearEnd - y))
            }.take(limit)
        }
        val key = DYNASTY_WORDS.firstOrNull { (_, ws) -> ws.any { s.contains(it) } }?.first
        if (key != null) return frames.filter { it.dynasty == key }.take(limit)
        return frames.filter { it.caption.contains(s, true) }.take(limit)
    }

    /** 从题干里找最匹配的舆图帧：先按朝代/年号词，再按年份，最后按 caption 关键词。 */
    fun hint(text: String): Frame? {
        val t = text.replace("公元前", "前")
        var bestKey: String? = null
        var bestPos = Int.MAX_VALUE
        var bestLen = 0
        for ((key, words) in DYNASTY_WORDS) {
            for (w in words) {
                val pos = t.indexOf(w)
                if (pos >= 0 && (pos < bestPos || (pos == bestPos && w.length > bestLen))) {
                    bestKey = key; bestPos = pos; bestLen = w.length
                }
            }
        }
        if (bestKey != null) {
            val f = frames.firstOrNull { it.dynasty == bestKey }
            if (f != null) return f
        }
        val ys = Regex("""(?:前)?(\\d{3,4})""").findAll(t).map { it.groupValues[1].toInt() }.toList()
        if (ys.isNotEmpty()) return frameForYear(ys[0])
        for (f in frames) {
            for (w in f.caption.split(Regex("""[·（）()、，,：:\\s—-]""")).filter { it.length >= 3 }.take(4)) {
                if (t.contains(w)) return f
            }
        }
        return null
    }

    /** 给解题结论用的一句提示 */
    fun hintLine(text: String): String {
        val f = hint(text) ?: return ""
        return "可到『舆图』Tab 看第 ${f.index + 1}/$count 幅：${f.caption}。"
    }
}
''' % raw
    OUT.write_text(kt, encoding="utf-8")
    print(f"  ✓ 生成 {OUT.relative_to(ROOT)}：{len(rows)} 帧 / {len(raw)} 字符")
    print(f"    其中 {spans} 帧由 caption 解析出比代表年更精确的年份区间")
    for r in rows[:2] + rows[100:102] + rows[-2:]:
        print("    ", r.replace("\t", " | ")[:150])


if __name__ == "__main__":
    main()
