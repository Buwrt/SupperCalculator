#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
由 HumanitiesCatalog.kt 的 RAW_CHUNKS 生成 AtlasEvents.kt。

用途（v2.7.4）：让「舆图」Tab 能回答「这个时期发生了什么」，并支持按年份/事件搜索。
数据源都是 App 已内置的离线条目：
  - 专题·编年大事 549 条（year / headline / site / dynasty / 要点）
  - 专题·定点史事 880 条（year / 地点 / 事件）
  - 教材时间线 73 条在 Kotlin 侧由 HumanitiesData.timeline 运行时并入，无需在此解析

输出：app/src/main/kotlin/com/code/suppercalculator/AtlasEvents.kt
用法：python3 tools/gen_atlas_events.py
"""
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
CAT = ROOT / "app/src/main/kotlin/com/code/suppercalculator/HumanitiesCatalog.kt"
OUT = ROOT / "app/src/main/kotlin/com/code/suppercalculator/AtlasEvents.kt"

# JVM class 常量池限制是 UTF-8 字节数 65535，中文 3 字节/字。
# 与 HumanitiesCatalog 的既有做法一致，保守取 15000 字节/块。
MAX_CHUNK_BYTES = 15000


def clean(s: str) -> str:
    """Kotlin 字符串字面量安全：禁 tab/换行/双引号/反斜杠/美元符。"""
    if s is None:
        return ""
    s = str(s)
    s = (s.replace("\\", "／").replace('"', "「").replace("$", "")
          .replace("\t", " ").replace("\n", " ").replace("\r", " "))
    return re.sub(r"\s+", " ", s).strip()


def catalog_rows() -> list:
    t = CAT.read_text(encoding="utf-8")
    i = t.find("private val RAW_CHUNKS")
    j = t.find("\n    )", i)
    if i < 0 or j < 0:
        raise SystemExit("未找到 RAW_CHUNKS")
    lits = re.findall(r'"((?:[^"\\]|\\.)*)"', t[i:j])
    rows = []
    for lit in lits:
        s = lit.replace("\\n", "\n").replace("\\t", "\t")
        rows += [r for r in s.split("\n") if r.strip()]
    return [r.split("\t") for r in rows if len(r.split("\t")) >= 12]


def parse_year(name: str, aliases: list) -> int | None:
    # 优先用别名里的纯年份数字（-403 / 1840）
    for a in aliases:
        a = a.strip()
        if re.fullmatch(r"-?\d{1,4}", a):
            return int(a)
    m = re.match(r"公元前(\d{1,4})年", name)
    if m:
        return -int(m.group(1))
    m = re.match(r"(\d{1,4})年", name)
    if m:
        return int(m.group(1))
    return None


def main():
    rows = catalog_rows()
    events = []
    seen = set()

    for c in rows:
        book, chapter, name, point, extra, aliases_s = c[2], c[3], c[4], c[5], c[6], c[7]
        aliases = [a for a in aliases_s.split(",") if a]
        y = parse_year(name, aliases)
        if y is None:
            continue

        if book == "专题·编年大事":
            title = aliases[0] if aliases else name
            site = aliases[3] if len(aliases) > 3 else ""
            dynasty = chapter
            kind = "编年大事"
        elif book == "专题·定点史事":
            # name 里的事件描述被上游截到 18 字，改用 point 里的完整句
            parts = [p.strip() for p in name.split("·")]
            site = parts[1] if len(parts) > 1 else ""
            m = re.search(r"：([^。]+)。", point)
            title = m.group(1).strip() if m else (" · ".join(parts[2:]) if len(parts) > 2 else name)
            dynasty = chapter
            kind = "定点史事"
        else:
            continue

        # detail：取 point 里「定位：」之前的内容，已含年份/朝代/事件/发生地
        detail = point.split("定位：")[0].strip()
        rec = (y, clean(dynasty), clean(title)[:90], clean(site)[:40], kind, clean(detail)[:170])
        key = (y, rec[2])
        if key in seen or not rec[2]:
            continue
        seen.add(key)
        events.append(rec)

    events.sort(key=lambda x: (x[0], x[2]))
    lines = ["\t".join(str(v) for v in e) for e in events]
    print(f"  提取事件 {len(lines)} 条（编年 {sum(1 for e in events if e[4]=='编年大事')}"
          f" / 定点 {sum(1 for e in events if e[4]=='定点史事')}）")
    ys = [e[0] for e in events]
    print(f"  年份范围 {min(ys)} ~ {max(ys)}")

    # 分块（按 UTF-8 字节，避免 Kotlin "constant string too long"）
    chunks, cur, size = [], [], 0
    for ln in lines:
        b = len(ln.encode("utf-8")) + 2  # "\\n" 转义占 2 字节
        if cur and size + b > MAX_CHUNK_BYTES:
            chunks.append("\\n".join(cur)); cur, size = [], 0
        cur.append(ln); size += b
    if cur:
        chunks.append("\\n".join(cur))
    mx = max(len(c.encode("utf-8")) for c in chunks)
    print(f"  分 {len(chunks)} 块，最大 {mx} 字节")
    assert mx < 60000, "块仍超 JVM 常量池上限"

    body = ",\n        ".join('"' + c + '"' for c in chunks)
    kt = '''package com.code.suppercalculator

/**
 * 「这个时期发生了什么」离线事件索引（由 tools/gen_atlas_events.py 生成，请勿手改）。
 *
 * 数据源：HumanitiesCatalog 里已内置的「专题·编年大事」与「专题·定点史事」，
 * 构造期按年份抽出，运行时再并入 HumanitiesData.timeline 的教材时间线。
 * 与 AtlasFrames 的年份区间配合，让「舆图」Tab 既能按年份/朝代/事件搜索，
 * 也能在每幅疆域图下直接列出同期史事。全部为 APK 内置离线数据，零网络。
 *
 * 上游：江山时序 jiangshan-map（GPL-3.0），署名见 ATTRIBUTION.md。
 */
object AtlasEvents {

    data class Event(
        val year: Int,
        val dynasty: String,
        val title: String,
        val site: String,
        val kind: String,
        val detail: String
    )

    private val RAW_CHUNKS = listOf(
        %s
    )

    private val parsed: List<Event> by lazy {
        RAW_CHUNKS.flatMap { it.split("\\n") }.mapNotNull { line ->
            if (line.isEmpty()) return@mapNotNull null
            val c = line.split("\\t")
            if (c.size < 6) return@mapNotNull null
            Event(c[0].toIntOrNull() ?: return@mapNotNull null,
                c[1], c[2], c[3], c[4], c[5])
        }
    }

    /** 教材时间线也并进来，保证政治/制度类节点可被年份搜到 */
    val all: List<Event> by lazy {
        (parsed + HumanitiesData.timeline.map {
            Event(it.yearOrder, it.era, it.title, "", "教材时间线",
                (it.summary + " 意义：" + it.significance).take(170))
        }).sortedBy { it.year }
    }

    val count: Int get() = all.size

    fun yearLabel(y: Int): String = if (y < 0) "前 ${-y}" else "$y"

    /** 某年份区间里发生了什么（含端点） */
    fun inRange(from: Int, to: Int): List<Event> =
        all.filter { it.year >= from && it.year <= to }

    /**
     * 当前舆图帧对应的史事。帧的 caption 自带起止年份；若该区间太窄（单点年份），
     * 向两侧各扩 12 年，避免「这一时期只有一条」。
     */
    fun forFrame(f: AtlasFrames.Frame): List<Event> {
        var a = f.yearStart
        var b = f.yearEnd
        if (b - a < 24) { a -= 12; b += 12 }
        return inRange(a, b)
    }

    /** 搜事件：年份 / 朝代 / 事件名 / 发生地 / 要点 */
    fun search(q: String, limit: Int = 40): List<Event> {
        val s = q.trim().replace("公元前", "前").replace("公元", "")
        if (s.isEmpty()) return emptyList()
        val ym = Regex("""(前)?\\s*(\\d{1,4})""").find(s)
        if (ym != null && (ym.groupValues[0].length >= 3 || s.length <= 6)) {
            var y = ym.groupValues[2].toInt()
            if (ym.groupValues[1].isNotEmpty()) y = -y
            return all.sortedBy { kotlin.math.abs(it.year - y) }
                .filter { kotlin.math.abs(it.year - y) <= 20 }.take(limit)
        }
        val k = s.lowercase()
        return all.filter {
            it.title.contains(s, true) || it.dynasty.contains(s, true) ||
                it.site.contains(s, true) || it.detail.contains(s, true) ||
                it.kind.contains(s, true)
        }.take(limit)
    }
}
''' % body
    OUT.write_text(kt, encoding="utf-8")
    print(f"  ✓ 生成 {OUT.relative_to(ROOT)}：{OUT.stat().st_size // 1024} KB")


if __name__ == "__main__":
    main()
