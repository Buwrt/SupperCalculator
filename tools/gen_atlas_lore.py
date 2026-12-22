#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
由 HumanitiesCatalog.kt 已内置的江山时序专题数据生成 AtlasLore.kt。

上游 jiangshan-map（GPL-3.0）的核心卖点里有四层「信息」此前只进了人文库，
舆图页完全没用上；本脚本把它们抽成轻量、可在 JVM 单测里校验的纯 Kotlin 数据：

  1) 在位君主 / 年号（专题·帝王年号 351 条）→ Reigning Monarchs & regnal era
  2) 正史卷次史源（专题·史源卷次 59 条）→ Primary-source citations
  3) Ghost Boundary 疆域差分（专题·历代疆域 223 条，按 snap 精确对齐 224 帧）
  4) 点地溯源 / 点人溯事 / 政权小传 / 名关 / 交通走廊 → Lore 统一检索

不新增任何网络依赖、不改 224 幅 WebP，全部取自 APK 内已有离线数据。
用法：python3 tools/gen_atlas_lore.py
输出：app/src/main/kotlin/com/code/suppercalculator/AtlasLore.kt
"""
import json, re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
CAT = ROOT / "app/src/main/kotlin/com/code/suppercalculator/HumanitiesCatalog.kt"
IDX = ROOT / "app/src/main/assets/atlas_img/index.json"
OUT = ROOT / "app/src/main/kotlin/com/code/suppercalculator/AtlasLore.kt"

# 册名 → (检索分类标签, 是否需要年份)
BOOKS = {
    "专题·古今地名": ("点地溯源", True),
    "专题·人物行迹": ("点人溯事", True),
    "专题·政权小传": ("政权小传", True),
    "专题·天下名关": ("名关形胜", True),
    "专题·交通走廊": ("交通走廊", True),
    "专题·史源卷次": ("史源卷次", False),
}
LIMIT_BODY, LIMIT_TIP, LIMIT_KEYS = 300, 170, 150


def clean(s: str, lim: int = 0) -> str:
    """清掉会破坏 Kotlin 字符串字面量的字符，压缩空白。"""
    s = s.replace('\\"', '"').replace("\\t", " ").replace("\\n", " ")
    s = re.sub(r"[\t\r\n]", " ", s)
    s = s.replace("\\", "").replace('"', "").replace("$", "")
    s = re.sub(r"\s+", " ", s).strip()
    return s[:lim] if lim else s


def raw_rows():
    t = CAT.read_text(encoding="utf-8")
    rows = []
    for lit in re.findall(r'"((?:[^"\\]|\\.)*)"', t):
        s = lit.replace("\\n", "\n").replace("\\t", "\t")
        for ln in s.split("\n"):
            c = ln.split("\t")
            if len(c) >= 6 and c[0] == "ALL":
                rows.append(c)
    return rows


def year_from(*texts):
    """从若干文本里抽一个可用于跳帧的年份（公元前为负）。"""
    for s in texts:
        m = re.search(r"(公元前|前)?\s*(\d{1,4})\s*年", s)
        if m:
            v = int(m.group(2))
            return -v if m.group(1) else v
    return 0


def main():
    rows = raw_rows()
    items = json.loads(IDX.read_text(encoding="utf-8"))["items"]

    # ---- 1) 在位君主 / 年号 ----
    reigns = []
    for c in [x for x in rows if x[2] == "专题·帝王年号"]:
        alias = [a.strip() for a in c[7].split(",")]
        y = next((int(a) for a in alias if re.fullmatch(r"-?\d{1,4}", a)), 0)
        name = clean(c[4].split(" ")[-1], 40) or clean(alias[0], 40)
        # 标题形如「公元前403年 周威烈王 · 周威烈王」，第二段是年号/称谓
        parts = clean(c[4], 120).split(" · ")
        era = parts[-1] if len(parts) > 1 else name
        reigns.append(f"{y}\t{clean(name,40)}\t{clean(era,40)}\t{clean(c[5],260)}\t{clean(c[6],170)}")
    reigns.sort(key=lambda r: int(r.split("\t")[0]))

    # ---- 2) 疆域阶段（Ghost Boundary 差分），按 index.json 的 snap 精确对齐帧 ----
    phase_by_key = {}
    for c in [x for x in rows if x[2] == "专题·历代疆域"]:
        key = clean(c[7].split(",")[0], 60)
        if key:
            phase_by_key[key] = f"{clean(c[3],40)}\t{clean(c[4],80)}\t{clean(c[5],300)}"
    phases = []
    for it in items:
        snap = clean(str(it.get("snap", "")), 60)
        p = phase_by_key.get(snap)
        if p:
            phases.append(f"{snap}\t{p}")
        else:
            phases.append(f"{snap}\t{clean(it.get('dynasty',''),40)}\t本幅为现代/补充快照，上游未提供上一阶段虚线 Ghost Boundary 差分\t")
    assert len(phases) == len(items), (len(phases), len(items))

    # ---- 3) 统一 Lore 检索 ----
    lores = []
    for c in rows:
        book = c[2]
        if book not in BOOKS:
            continue
        kind, need_year = BOOKS[book]
        y = year_from(c[5], c[6], c[4]) if need_year else 0
        lores.append(
            f"{kind}\t{clean(c[4],90)}\t{clean(c[5],LIMIT_BODY)}\t{clean(c[6],LIMIT_TIP)}\t{clean(c[7],LIMIT_KEYS)}\t{y}"
        )

    # ---- 4) 史源卷次（供在位条展示「据某史书」）----
    sources = [clean(c[4], 90) for c in rows if c[2] == "专题·史源卷次"]

    # JVM CONSTANT_Utf8 上限 65535 字节：中文按 3 字节算，单个字符串字面量必须分块。
    # 与 AtlasEvents.kt 的 RAW_CHUNKS 同思路，运行时 joinToString 拼回来不受限。
    def chunks_of(rows_, max_bytes=50000):
        out, cur, size = [], [], 0
        for r in rows_:
            b = len(r.encode("utf-8")) + 1  # 换行在 class 里占 1 字节
            if cur and size + b > max_bytes:
                out.append("\\n".join(cur))
                cur, size = [], 0
            cur.append(r)
            size += b
        if cur:
            out.append("\\n".join(cur))
        return out

    def decl(name, rows_):
        cs = chunks_of(rows_)
        body = ",\n".join('        "%s"' % c for c in cs)
        return "    private val %s_CHUNKS = listOf(\n%s\n    )" % (name, body)

    def dump_chunks(name, rows_):
        return len(chunks_of(rows_))

    kt = '''package com.code.suppercalculator

/**
 * 舆图「信息层」（由 tools/gen_atlas_lore.py 从 HumanitiesCatalog 已内置的
 * 江山时序专题数据生成，请勿手改；上游 GPL-3.0 署名见 ATTRIBUTION.md）。
 *
 * 此前 224 幅疆域 WebP 只是图，上游 README 反复强调的四层信息只在人文库里躺着：
 *   - Reigning Monarchs / regnal era：在位君主与年号（%d 条）
 *   - Primary Sources：正史卷次与编年出处（%d 条）
 *   - Ghost Boundary Diff：逐阶段疆域损益说明，按 snap 与 %d 幅帧精确对齐
 *   - Trace Place / Person Chronicles / 政权小传 / 名关 / 交通走廊：%d 条可检索词条
 *
 * 全部为 APK 内置离线数据，零网络、零 WebView；不依赖 Android，可在 JVM 单测校验。
 */
object AtlasLore {

    /** 一条正统纪年：年份（公元前为负）、君主、年号/称谓、说明、易错提示 */
    data class Reign(val year: Int, val monarch: String, val era: String, val body: String, val tip: String)

    /** 一幅疆域帧对应的上游阶段：snap、朝代、阶段标题、含 Ghost Boundary 说明的正文 */
    data class Phase(val snap: String, val dynasty: String, val title: String, val body: String)

    /** 点地溯源 / 点人溯事等统一词条；year 为可跳帧的代表年份，0 表示无 */
    data class Lore(val kind: String, val title: String, val body: String,
                    val tip: String, val keys: String, val year: Int)

    // 分块常量池：每个字面量 UTF-8 远小于 65535 字节，运行时拼接不受 JVM 常量限制。
%s

    val reigns: List<Reign> by lazy {
        REIGNS_CHUNKS.joinToString("\\n").split("\\n").mapNotNull { line ->
            val c = line.split("\\t")
            if (c.size < 5) null else Reign(c[0].toIntOrNull() ?: 0, c[1], c[2], c[3], c[4])
        }
    }
    val phases: List<Phase> by lazy {
        PHASES_CHUNKS.joinToString("\\n").split("\\n").mapNotNull { line ->
            val c = line.split("\\t")
            if (c.size < 4) null else Phase(c[0], c[1], c[2], c[3])
        }
    }
    val all: List<Lore> by lazy {
        LORE_CHUNKS.joinToString("\\n").split("\\n").mapNotNull { line ->
            val c = line.split("\\t")
            if (c.size < 6) null else Lore(c[0], c[1], c[2], c[3], c[4], c[5].toIntOrNull() ?: 0)
        }
    }
    val sources: List<String> by lazy {
        SOURCES_CHUNKS.joinToString("\\n").split("\\n").filter { it.isNotEmpty() }
    }

    /** 与帧序号严格同序（生成时按 index.json items 对齐） */
    fun phaseFor(frameIndex: Int): Phase? = phases.getOrNull(frameIndex)

    /** 近邻纪年：取年份最接近且不超过该年的正统纪年；没有则取最接近的一条 */
    fun reignFor(year: Int): Reign? {
        if (reigns.isEmpty()) return null
        return reigns.filter { it.year <= year }.maxByOrNull { it.year }
            ?: reigns.minByOrNull { kotlin.math.abs(it.year - year) }
    }

    /** 该年附近可用作「据某史书」的史源（取前 n 条，纯展示用） */
    fun sourceHint(n: Int = 2): String =
        if (sources.isEmpty()) "" else sources.take(n).joinToString("；")

    /**
     * 跨类检索：先命中别名/标题（点地溯源、点人溯事），再命中正文。
     * 返回按「标题命中优先、分类稳定」排序的结果，供舆图页分区展示。
     */
    fun search(q: String, limit: Int = 24): List<Lore> {
        val s = q.trim()
        if (s.isEmpty()) return emptyList()
        val exact = all.filter { it.title.contains(s, true) || it.keys.split(",").any { k -> k.equals(s, true) } }
        val fuzzy = all.filter { it !in exact && (it.body.contains(s, true) || it.tip.contains(s, true)) }
        return (exact + fuzzy).take(limit)
    }

    fun byKind(kind: String): List<Lore> = all.filter { it.kind == kind }

    /** 把朝代 key 换成常用中文称呼，用于「较上一阶段」卡片标题 */
    fun dynastyLabel(key: String): String = when (key) {
        "zhanguo" -> "战国"; "qin" -> "秦"; "xihan" -> "西汉"; "donghan" -> "东汉"
        "sanguo" -> "三国"; "xijin" -> "西晋"; "dongjin" -> "东晋十六国"; "nanbei" -> "南北朝"
        "sui" -> "隋"; "tang" -> "唐"; "wudai" -> "五代十国"; "beisong" -> "北宋"
        "nansong" -> "南宋"; "yuan" -> "元"; "ming" -> "明"; "qing" -> "清"
        "roc" -> "中华民国"; "prc" -> "现代"; else -> key
    }
}
''' % (len(reigns), len(sources), len(phases), len(lores),
       "\n\n".join([
           decl("REIGNS", reigns), decl("PHASES", phases),
           decl("LORE", lores), decl("SOURCES", sources)
       ]))

    OUT.write_text(kt, encoding="utf-8")
    print(f"  ✓ 生成 {OUT.relative_to(ROOT)}：{len(kt)} 字符")
    print(f"    在位纪年 {len(reigns)} | 史源 {len(sources)} | 阶段 {len(phases)}（对齐 {len(items)} 帧）| 词条 {len(lores)}")
    from collections import Counter
    for k, v in Counter(l.split("\t")[0] for l in lores).items():
        print(f"      {k}: {v}")
    print("\n  === 阶段样例（首/末）===")
    for p in phases[:1] + phases[-1:]:
        print("   ", p.replace("\t", " | ")[:220])
    print("  === 纪年样例 ===")
    for r in reigns[:1] + reigns[100:101]:
        print("   ", r.replace("\t", " | ")[:220])


if __name__ == "__main__":
    main()
