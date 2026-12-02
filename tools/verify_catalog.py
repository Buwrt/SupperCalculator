#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
在纯 Python 环境精确模拟 HumanitiesCatalog.kt 的 lazy 解析，
提前抓住 JVM 单测才会暴露的数据格式错误（无需 JDK / Android SDK）。

重点：Kotlin 的 String.split(Char) limit=0 会**保留尾随空串**，
BOOK_RAW 末尾若多一个 \\n，books 的 c[3].toInt() 就会越界抛异常，
导致所有访问 books 的测试一起 FAILED。
"""
from pathlib import Path
import re, sys

ROOT = Path(__file__).resolve().parents[1]
CAT = ROOT / "app/src/main/kotlin/com/code/suppercalculator/HumanitiesCatalog.kt"
PASS, FAIL = [], []


def check(name, ok, detail=""):
    (PASS if ok else FAIL).append(name)
    print(f"  {'PASS' if ok else 'FAIL'}  {name}" + (f"  [{detail}]" if detail else ""))


def kotlin_literal(lit: str) -> str:
    """把 Kotlin 字符串字面量内容还原成运行时字符串（只处理本文件用到的转义）。"""
    return (lit.replace("\\t", "\t").replace("\\n", "\n")
            .replace('\\"', '"').replace("\\\\", "\\"))


def main():
    print("=== HumanitiesCatalog 运行时解析校验 ===\n")
    t = CAT.read_text(encoding="utf-8")

    # ---- BOOK_RAW ----
    mb = re.search(r'private const val BOOK_RAW = "((?:\\.|[^"\\])*)"', t, re.S)
    check("找到 BOOK_RAW", mb is not None)
    if not mb:
        sys.exit(1)
    runtime = kotlin_literal(mb.group(1))
    parts = runtime.split("\n")          # 与 Kotlin split('\n') 一致：保留尾随空串
    check("BOOK_RAW 无尾随换行/空段", parts[-1].strip() != "",
          f"末段={repr(parts[-1][:30])}")
    bad_rows = []
    books = []
    for i, line in enumerate(parts):
        c = line.split("\t")
        if len(c) < 5:
            bad_rows.append((i, f"只有 {len(c)} 列")); continue
        try:
            int(c[3])
        except ValueError:
            bad_rows.append((i, f"c[3]='{c[3]}' 不能 toInt()")); continue
        # 同名册可能同时属于 HISTORY / POLITICS（如「专题·易混辨析」），
        # 必须用 (subject, stage, name) 做键，否则会互相覆盖。
        # BOOK_RAW 列序 = subject \t stage \t name \t count \t chapters
        books.append(((c[0], c[1], c[2]), c[4].split("|")))
    check("BOOK_RAW 每行都是 5 列且 count 可转 Int", not bad_rows, str(bad_rows[:3]))
    check("册数 ≥ 48", len(books) >= 48, f"实际 {len(books)}")

    # ---- RAW_CHUNKS ----
    mc = re.search(r"private val RAW_CHUNKS = listOf\((.*?)\n    \)", t, re.S)
    check("找到 RAW_CHUNKS", mc is not None)
    if not mc:
        sys.exit(1)
    chunks = re.findall(r'"((?:\\.|[^"\\])*)"', mc.group(1), re.S)
    raw = "\n".join(kotlin_literal(c) for c in chunks)
    rows = raw.split("\n")
    bad = [(i, len(l.split("\t"))) for i, l in enumerate(rows) if len(l.split("\t")) != 12]
    check("RAW 每行严格 12 列", not bad, str(bad[:3]))
    check("RAW 条目数 ≥ 4000", len(rows) >= 4000, f"实际 {len(rows)}")
    check("单个 chunk < 65535 字节",
          all(len(c.encode()) < 65535 for c in chunks),
          f"最大 {max(len(c.encode()) for c in chunks)} B")

    # ---- 引用完整性：每条的 (册, 章) 必须在目录里 ----
    book_map = {key: set(chs) for key, chs in books}
    missing = []
    for l in rows:
        c = l.split("\t")
        if len(c) != 12: continue
        # RAW 条目列序 = stage \t subject \t book \t chapter \t name \t ...
        # 与 BOOK_RAW 的 (subject, stage, name) 顺序相反，这里显式换回来。
        k = (c[1], c[0], c[2])
        if k not in book_map:
            missing.append((c[2], c[3], "册缺失"))
        elif c[3] not in book_map[k]:
            missing.append((c[2], c[3], "章缺失"))
    check("所有条目的 (册, 章) 都在目录中", not missing, str(missing[:3]))

    # ---- 新增专题册齐全 ----
    need = ["专题·编年大事", "专题·定点史事", "专题·历代疆域", "专题·天下名关",
            "专题·人物行迹", "专题·古今地名", "专题·帝王年号", "专题·政权小传",
            "专题·史源卷次", "专题·交通走廊"]
    names = {k[2] for k in book_map}
    absent = [n for n in need if n not in names]
    check("10 个历史地理专题册齐全", not absent, str(absent))
    guides = [l for l in rows if l.split("\t")[4].startswith("【本章导览】")]
    check("原有章节导览条目仍在", len(guides) >= 150, f"{len(guides)} 条")

    print(f"\n结果: {len(PASS)} PASS / {len(FAIL)} FAIL")
    if FAIL:
        print("失败项:", ", ".join(FAIL))
        sys.exit(1)
    sys.exit(0)


if __name__ == "__main__":
    main()
