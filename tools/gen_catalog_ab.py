#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
A 层：把江山时序的历史地理事实融合进 2.6.6 的 HumanitiesCatalog。

只做两处改动（界面代码一行不动）：
1. RAW_CHUNKS 末尾追加新 chunk（12 列，与现有条目同 schema）
2. BOOK_RAW 末尾追加 10 个「专题·历史地理」册，使「教材目录」能按册 → 章浏览

两边均为 GPL-3.0；署名写进条目 extra 与 ATTRIBUTION.md。
"""
from pathlib import Path
import json, re, sys
from pypinyin import lazy_pinyin, Style

ROOT = Path("/data/workspace")
DATA = json.loads(Path("/tmp/jiangshan_data.json").read_text(encoding="utf-8"))
SRC = ROOT / "current_repo/app/src/main/kotlin/com/code/suppercalculator/HumanitiesCatalog.kt"
DST = ROOT / "ab_build/HumanitiesCatalog.kt"

NEW_BOOKS = {
    "编年大事": "专题·编年大事",
    "定点史事": "专题·定点史事",
    "历代疆域": "专题·历代疆域",
    "天下名关": "专题·天下名关",
    "人物行迹": "专题·人物行迹",
    "古今地名": "专题·古今地名",
    "帝王年号": "专题·帝王年号",
    "政权小传": "专题·政权小传",
    "史源卷次": "专题·史源卷次",
    "交通走廊": "专题·交通走廊",
}


def clean(s) -> str:
    """Kotlin 字符串字面量安全内容：禁真实 tab/换行/双引号/反斜杠/美元符。"""
    if s is None:
        return ""
    s = str(s)
    s = (s.replace("\\", "／").replace('"', "「").replace("$", "")
          .replace("\t", " ").replace("\n", " ").replace("\r", " "))
    return re.sub(r"\s+", " ", s).strip()


def py_key(t: str, full=False) -> str:
    st = Style.NORMAL if full else Style.FIRST_LETTER
    return "".join(re.sub(r"[^a-z0-9]", "", x).lower()
                   for x in lazy_pinyin(t, style=st))


def year_cn(y) -> str:
    try:
        y = int(y)
    except Exception:
        return str(y)
    return f"公元前{-y}年" if y < 0 else f"{y}年"


def src_text(key: str) -> str:
    """从 data/sources 拼出「据《X》卷Y」短语。"""
    recs = DATA["sources"].get(key) or []
    parts = []
    for r in recs[:3]:
        w = DATA["works"].get(r.get("w"), {})
        zh = w.get("zh", r.get("w", ""))
        loc = r.get("loc", "")
        parts.append(f"{zh} {loc}".strip())
    return "；".join(parts)


def make_row(book: str, chapter: str, name: str, point: str,
             extra: str, aliases: list) -> str:
    aliases = [clean(a) for a in aliases if clean(a)]
    aliases = list(dict.fromkeys(aliases))[:6]
    rest = "".join(aliases)
    cols = ["ALL", "HISTORY", clean(book), clean(chapter), clean(name),
            clean(point), clean(extra), ",".join(aliases),
            py_key(clean(name)), py_key(clean(name), True),
            py_key(clean(name) + rest), py_key(clean(name) + rest, True)]
    return "\t".join(cols)


def main():
    src = SRC.read_text(encoding="utf-8")
    rows, chapters = [], {}

    def add(kind, chapter, name, point, extra, aliases=()):
        book = NEW_BOOKS[kind]
        rows.append(make_row(book, chapter, name, point, extra, list(aliases)))
        chapters.setdefault(book, {}).setdefault(chapter, 0)
        chapters[book][chapter] += 1

    # ---- 1. 编年大事 549 条 ----
    for d in DATA["dynasty"]:
        title = d.get("title") or d.get("badge") or d.get("key")
        for m in d.get("milestones", []) or []:
            y = m.get("year")
            head = m.get("headline") or ""
            site = m.get("site") or ""
            s = src_text(f"event:{d.get('key')}:{y}")
            point = (f"{year_cn(y)} · {title}：{head}。"
                     f"发生地：{site or '未标注'}。"
                     f"定位：江山时序「{title}」编年大事，可拖动时间轴对齐当年疆域与在位君主。")
            extra = ("答题要点：先据年份定朝代与阶段，再区分「背景—经过—结果—影响」；"
                     "同一年可能有并立政权，注意纪年所属政权。"
                     + (f" 史源：{s}。" if s else "")
                     + " 数据来源：江山时序 jiangshan-map（GPL-3.0）。")
            add("编年大事", title, f"{year_cn(y)} {head}", point, extra,
                [head, str(y), title, site])

    # ---- 2. 定点史事 880 条 ----
    dk2title = {d.get("key"): (d.get("title") or d.get("badge") or d.get("key"))
                for d in DATA["dynasty"]}
    for e in DATA["landmarks"]:
        dk = e.get("dynastyKey", "")
        title = dk2title.get(dk, dk)
        y, site, zh = e.get("year"), e.get("site", ""), e.get("zh", "")
        coord = e.get("coord") or []
        s = src_text(f"event:{dk}:{y}")
        point = (f"{year_cn(y)} · {site}：{zh}。"
                 f"地图坐标（经度,纬度）：{coord[0] if coord else ''},"
                 f"{coord[1] if len(coord) > 1 else ''}；"
                 f"属「{title}」定点地标事件，点城池可在舆图上定位并联动当年疆域。")
        extra = ("易错：同名异地要按朝代消歧（如秦汉巴郡江州=今重庆、唐宋江州=今江西九江）；"
                 + (f" 史源：{s}。" if s else "")
                 + " 数据来源：江山时序 jiangshan-map（GPL-3.0）。")
        add("定点史事", title, f"{year_cn(y)} · {site} · {zh[:18]}", point, extra,
            [site, zh[:14], e.get("siteEn", ""), str(y)])

    # ---- 3. 历代疆域 223 个阶段 ----
    for d in DATA["dynasty"]:
        title = d.get("title") or d.get("badge") or d.get("key")
        for ph in d.get("phases", []) or []:
            until, snap = ph.get("until"), ph.get("snap", "")
            ov = ph.get("overview", "")
            point = (f"{title} · 阶段「{snap}」（至 {year_cn(until)}）：{ov}。"
                     f"在舆图中切换该阶段可显示上一阶段的虚线「Ghost Boundary」差分，"
                     f"直观看到疆域损益。")
            extra = ("易错：历史疆域为示意性近似边界，不是测绘成果；草原政权与羁縻都护府"
                     "多为动态过渡带。数据来源：江山时序 jiangshan-map（GPL-3.0，"
                     "已剔除 CHGIS 郡州府图层）。")
            add("历代疆域", title, f"{title} · {snap}", point, extra,
                [snap, title, str(until)])

    # ---- 4. 天下名关 20 条 ----
    for p in DATA["passes"]:
        name = p.get("ancientZh", "")
        point = (f"{name}（{p.get('ancientEn','')}）：今{p.get('modernZh','')}。"
                 f"方位：{p.get('rangeZh','')}。形势：{p.get('chokepointZh','')}")
        extra = (f"存续：{year_cn(p.get('appear'))} 前后至 {year_cn(p.get('vanish'))}；"
                 f"代表年份 {year_cn(p.get('focusYear'))}。"
                 "数据来源：江山时序 jiangshan-map（GPL-3.0）。")
        add("天下名关", "雄关形胜", name, point, extra,
            [name, p.get("modernZh", ""), p.get("ancientEn", ""), p.get("key", "")])

    # ---- 5. 人物行迹 184 + 7 ----
    for p in DATA["persons"]:
        name = p.get("zh", "")
        span = p.get("span") or []
        s = src_text(f"person:{p.get('key')}")
        point = (f"{name}（{p.get('en','')}），字/号：{p.get('courtesyZh','')}；"
                 f"活动年代 {year_cn(span[0]) if span else '不详'}—"
                 f"{year_cn(span[1]) if len(span)>1 else '不详'}。"
                 f"{p.get('descZh','')}")
        extra = ("在舆图搜索框输入姓名可展开「点人溯事」，按编号图钉重走生平路线；"
                 + (f" 史源：{s}。" if s else "")
                 + " 数据来源：江山时序 jiangshan-map（GPL-3.0）。")
        add("人物行迹", dk2title.get(p.get("dynastyKey"), "历代人物"), name,
            point, extra, [name] + (p.get("aliases") or [])[:4] + [p.get("en", "")])
    for j in DATA["journeys"]:
        t = j.get("titleZh", "")
        stops = j.get("stops") or []
        point = (f"{t}（{j.get('spanZh','')}）：共 {len(stops)} 个站点，"
                 f"从{stops[0].get('ancientZh','') if stops else ''}到"
                 f"{stops[-1].get('ancientZh','') if stops else ''}。"
                 f"{j.get('shortZh','')}。")
        extra = "在舆图搜索框输入人物名可播放该行迹；数据来源：江山时序 jiangshan-map（GPL-3.0）。"
        add("人物行迹", "青史行迹", t, point, extra,
            [j.get("shortZh", ""), j.get("key", "")])

    # ---- 6. 古今地名 200 + 91 ----
    for g in DATA["gazetteer"]:
        name = g.get("name", "")
        c = g.get("coord") or []
        point = (f"{name} → 今{g.get('modern','')}。"
                 f"别名/别称：{'、'.join((g.get('aliases') or [])[:8])}。"
                 f"坐标 {c[0] if c else ''},{c[1] if len(c)>1 else ''}；"
                 "在舆图点该城可展开 2400 年政区沿革。")
        extra = ("易错：历代同名异地、同地异名极多，答题先按朝代确认治所。"
                 "数据来源：江山时序 jiangshan-map（GPL-3.0）。")
        add("古今地名", "地名沿革", name, point, extra,
            [name, g.get("modern", "")] + (g.get("aliases") or [])[:3])
    for c in DATA["cityLore"]:
        name = c.get("modern", "")
        point = f"{name} · {c.get('tagZh','')}。{c.get('descZh','')}"
        extra = ("名城题记用于建立空间直觉，具体建制沿革请对照教材与正史。"
                 "数据来源：江山时序 jiangshan-map（GPL-3.0）。")
        add("古今地名", "名城题记", f"{name} · {c.get('tagZh','')}", point, extra,
            [name, c.get("tagZh", ""), c.get("tagEn", "")])

    # ---- 7. 帝王年号 351 + 14 ----
    for e in DATA["era"]:
        y, sovereign, yr, era, en = (list(e) + [""] * 5)[:5]
        point = (f"{year_cn(y)} · {sovereign} · {era}"
                 f"（{yr} 年）。英文作 {en}。时间轴按《资治通鉴》惯例取正统纪年。")
        extra = ("易错：并立政权各有年号（蜀汉、孙吴、北朝、辽金西夏等），"
                 "事件按事发地所属政权取年号；同一年号在不同朝代可能重复使用。"
                 "数据来源：江山时序 jiangshan-map（GPL-3.0）。")
        add("帝王年号", "正统纪年", f"{year_cn(y)} {sovereign} · {era}", point, extra,
            [str(era), str(sovereign), str(y), str(en)])

    # ---- 8. 政权小传 124 条 ----
    for p in DATA["polities"]:
        name = p.get("zh", "")
        point = (f"{name}（{p.get('en','')}）：{year_cn(p.get('from'))}—"
                 f"{year_cn(p.get('to'))}，都{p.get('seatZh','')}。"
                 f"{p.get('summaryZh','')}")
        extra = (f"君主/称谓：{p.get('rulersZh','')}。"
                 "在舆图图例悬停可高亮其疆域、点击看政权小传。"
                 "数据来源：江山时序 jiangshan-map（GPL-3.0）。")
        add("政权小传", "割据与并立政权", name, point, extra,
            [name] + (p.get("titles") or [])[:3] + (p.get("aliases") or [])[:2])

    # ---- 9. 史源卷次 59 条 ----
    for k, w in DATA["works"].items():
        point = (f"{w.get('zh','')}（{w.get('en','')}）。"
                 f"性质：{'正史/一手' if w.get('kind')=='primary' else '编年/二手'}。"
                 "编年大事下方会按需显示该书的卷次与篇目。")
        extra = ("引用格式只写书名与卷次/页码，不摘抄原文；每条出处应由人对照原书核实。"
                 "数据来源：江山时序 data/sources（GPL-3.0）。")
        add("史源卷次", "正史与编年", w.get("zh", k), point, extra,
            [k, w.get("en", "")])

    # ---- 10. 交通走廊 16 条 ----
    for c in DATA["corridors"]:
        name = (c.get("zh") or c.get("name") or c.get("title") or
                c.get("key") or "交通走廊")
        desc = c.get("descZh") or c.get("note") or json.dumps(c, ensure_ascii=False)[:180]
        point = f"{name}：{desc}"
        extra = "舆图中可叠加丝绸之路、大运河、长城、郑和航线等随年代演化的图层。数据来源：江山时序（GPL-3.0）。"
        add("交通走廊", "水陆通道", str(name), point, extra,
            [c.get("en", ""), c.get("key", "")])

    print(f"生成 A 层事实条目: {len(rows)} 条")
    for b, ch in chapters.items():
        print(f"  {b:<18} {len(ch):>2} 章 / {sum(ch.values()):>4} 条")

    # ---------- 追加 RAW_CHUNKS ----------
    m = re.search(r"private val RAW_CHUNKS = listOf\((.*?)\n    \)", src, re.S)
    assert m, "RAW_CHUNKS 未找到"
    existing = set()
    for chunk in re.findall(r'"((?:\\.|[^"\\])*)"', m.group(1), re.S):
        for ln in chunk.replace("\\n", "\n").replace("\\t", "\t").split("\n"):
            c = ln.split("\t")
            if len(c) >= 5:
                existing.add((c[2], c[3], c[4]))
    uniq, seen = [], set()
    for r in rows:
        c = r.split("\t")
        key = (c[2], c[3], c[4])
        if key in existing or key in seen:
            continue
        seen.add(key)
        uniq.append(r)
    print(f"去重后新增: {len(uniq)} 条（原 {len(rows)}）")

    chunks, cur, size = [], [], 0
    for r in uniq:
        b = len(r.encode("utf-8")) + 1
        if cur and size + b > 6500:
            chunks.append("\n".join(cur)); cur, size = [], 0
        cur.append(r); size += b
    if cur:
        chunks.append("\n".join(cur))
    print("新 chunk:", len(chunks))

    idx = src.find("    )", src.find("private val RAW_CHUNKS"))
    before, after = src[:idx], src[idx:]
    assert before.rstrip().endswith('"') and after.startswith("    )")
    add_str = "".join(',\n        "' + c.replace("\\", "／").replace('"', "「")
                      .replace("\t", "\\t").replace("\n", "\\n") + '"' for c in chunks)
    out = before.rstrip() + add_str + "\n" + after

    # ---------- 追加 BOOK_RAW ----------
    mb = re.search(r'private const val BOOK_RAW = "((?:\\.|[^"\\])*)"', out, re.S)
    assert mb, "BOOK_RAW 未找到"
    raw = mb.group(1)
    lines = [l for l in raw.replace("\\n", "\n").split("\n") if l.strip()]
    print("原有册数:", len(lines))
    new_lines = []
    for book, ch in chapters.items():
        chs = list(ch.keys())
        new_lines.append("\t".join(["HISTORY", "ALL", book, str(len(chs)), "|".join(chs)]))
    # Kotlin 的 String.split(Char) 会保留尾随空串，BOOK_RAW 末尾绝不能带 \n：
    # 否则 books 的 lazy 初始化会对空行做 c[3].toInt() 而抛 IndexOutOfBoundsException。
    base = raw
    while base.endswith("\\n"):
        base = base[:-2]
    raw_new = base + "\\n" + "\\n".join(l.replace("\t", "\\t") for l in new_lines)
    out = out[:mb.start(1)] + raw_new + out[mb.end(1):]
    print("新增册:", len(new_lines))

    DST.parent.mkdir(parents=True, exist_ok=True)
    DST.write_text(out, encoding="utf-8")
    print("输出:", DST, len(out.encode()), "字节")
    json.dump({"rows": len(uniq), "chunks": len(chunks), "books": list(chapters)},
              open("/tmp/ab_catalog_state.json", "w"), ensure_ascii=False)


if __name__ == "__main__":
    main()
