#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
把 4 份「教材考点」TSV 编译成纯 Kotlin 离线数据 HumanitiesCatalog.kt。

为什么用生成脚本：
  - 1000+ 条条目若写成 listOf(...) 字面量，Kotlin 编译会生成巨量字节码；
    这里压成一个大字符串常量，运行时按行解析，编译快、dex 小。
  - 拼音首字母/全拼键在**本机离线预计算**后写进数据，App 与 JVM 单测都不需要
    任何拼音库，也不用依赖 Android ICU，检索完全一致。

用法：python3 tools/gen_humanities.py
依赖：pypinyin（仅生成时需要，不进 App）
"""
from pathlib import Path
from pypinyin import lazy_pinyin, Style
import re

HERE = Path(__file__).resolve().parent
OUT = HERE.parent / 'app/src/main/kotlin/com/code/suppercalculator/HumanitiesCatalog.kt'
SOURCES = ['humanities_junior.tsv', 'humanities_senior.tsv',
           'humanities_university.tsv', 'humanities_extras.tsv']

STAGE = {'初中': 'JUNIOR', '高中': 'SENIOR', '大学': 'UNIVERSITY', '通用': 'ALL'}
SUBJECT = {'历史': 'HISTORY', '政治': 'POLITICS', '道法': 'POLITICS'}

# 常见简称 / 俗称 / 高频错字 → 规范词。检索时先做替换再匹配。
SYNONYMS = {
    '人大': '人民代表大会制度', '人民代表大会': '人民代表大会制度',
    '辛亥革明': '辛亥革命', '辛亥格命': '辛亥革命', '辛核革命': '辛亥革命',
    '五四运到': '五四运动', '五四运功': '五四运动',
    '鸦片战征': '鸦片战争', '雅片战争': '鸦片战争',
    '南京条越': '南京条约', '马关条越': '马关条约', '辛丑条越': '辛丑条约',
    '马关条约': '马关条约', '辛丑条约': '辛丑条约',
    '十一界三中全会': '十一届三中全会', '十一届三中全回': '十一届三中全会',
    '十一届三中全会': '十一届三中全会',
    '三大改告': '三大改造', '三大改早': '三大改造',
    '一国两至': '一国两制', '一国量制': '一国两制', '一国两治': '一国两制',
    '共同钢领': '共同纲领', '共合纲领': '共同纲领',
    '遵义会义': '遵义会议', '尊义会议': '遵义会议',
    '改革开方': '改革开放', '改革开改': '改革开放',
    '科举致': '科举制', '科举治': '科举制',
    '郡县致': '郡县制', '郡县治': '郡县制',
    '分封致': '分封制', '分封治': '分封制',
    '三省六步制': '三省六部制', '三省六部致': '三省六部制',
    '军机处': '军机处', '军机出': '军机处',
    '鸦片': '鸦片战争', '辛亥': '辛亥革命', '五四': '五四运动',
    '遵义': '遵义会议', '长征': '红军长征',
    '七七': '七七事变', '九一八': '九一八事变', '双十二': '西安事变',
    '一二九': '一二九运动', '八一': '南昌起义',
    '八国连军': '八国联军侵华', '义和团': '义和团运动',
    '洋务': '洋务运动', '戊戌': '戊戌变法', '百日唯新': '百日维新',
    '明治唯新': '明治维新', '大化改心': '大化改新',
    '文艺复新': '文艺复兴', '启蒙运到': '启蒙运动',
    '共产挡宣言': '共产党宣言', '共产党宣严': '共产党宣言',
    '十月革明': '十月革命', '苏联解提': '苏联解体',
    '冷战': '冷战', '北月': '北约', '华月': '华约',
    '世贸': '世界贸易组织', 'wto': '世界贸易组织', 'WTO': '世界贸易组织',
    '联合国': '联合国', '联和国': '联合国',
    '宪法': '宪法', '现法': '宪法',
    '依宪治国': '依宪治国', '依法治过': '依法治国',
    '全过程人民民注': '全过程人民民主', '人民民注': '人民民主专政',
    '共同富欲': '共同富裕', '共同福裕': '共同富裕',
    '主要茅盾': '社会主要矛盾', '茅盾': '矛盾',
    '对立统意': '对立统一规律', '对立统一': '对立统一规律',
    '剩于价值': '剩余价值', '剩余架值': '剩余价值',
    '唯物史观': '唯物史观', '唯务史观': '唯物史观',
    '实践是检验真理的唯一标准': '真理标准问题大讨论',
    '四个自心': '四个自信', '两个确力': '两个确立',
    '人类命运共通体': '人类命运共同体', '命运共通体': '人类命运共同体',
    '新法展理念': '新发展理念', '新发张理念': '新发展理念',
    '中国式现带化': '中国式现代化', '中国式现代话': '中国式现代化',
    '全过程民主': '全过程人民民主', '协商民注': '协商民主',
    '三个代表': '三个代表重要思想', '科学发张观': '科学发展观',
    '社会主义初及阶段': '社会主义初级阶段',
    '市场惊济': '社会主义市场经济体制', '市场经济体制': '社会主义市场经济体制',
    '权利利义务': '权利与义务', '权力利义务': '权利与义务',
    '根本政治治度': '根本政治制度', '基本政治治度': '基本政治制度',
    '民族区域自制': '民族区域自治制度', '民族自制': '民族区域自治制度',
    '政协': '中国人民政治协商会议', '人民政协': '中国人民政治协商会议',
    '政邪': '中国人民政治协商会议',
    '两半社会': '半殖民地半封建社会', '半封建半殖民地': '半殖民地半封建社会',
    '新民主主义革明': '新民主主义革命',
    '三民主义意': '三民主义', '新三民主义意': '新三民主义',
    '农村包围成市': '农村包围城市', '工农武装割剧': '工农武装割据',
    '论持久战': '论持久战', '论持九战': '论持久战',
    '三大法保': '三大法宝', '三大发宝': '三大法宝',
    '两大历史任务': '近代中国两大历史任务',
    '双百方针': '双百方针', '两个务比': '两个务必',
    '一条边法': '一条鞭法', '一条鞭': '一条鞭法',
    '摊丁入母': '摊丁入亩', '两税发': '两税法',
    '交子': '交子', '较子': '交子',
    '经济重心南移': '经济重心南移', '男移': '南移',
    '文艺复兴': '文艺复兴', '宗教改哥': '宗教改革',
    '新行路': '新航路开辟', '新航陆': '新航路开辟',
    '哥伦布': '哥伦布', '哥仑布': '哥伦布', '麦哲伦': '麦哲伦',
    '权利法安': '权利法案', '权利法案': '权利法案',
    '独立宣严': '独立宣言', '人权宣严': '人权宣言',
    '蒸汽时代': '蒸汽时代', '争汽时代': '蒸汽时代',
    '电气时代': '电气时代', '店气时代': '电气时代',
    '巴黎公设': '巴黎公社', '巴黎公舍': '巴黎公社',
    '罗斯福新正': '罗斯福新政', '螺斯福新政': '罗斯福新政',
    '凡尔登': '凡尔登战役', '萨拉热窝': '萨拉热窝事件',
    '雅尔塔': '雅尔塔会议', '斯大林格勒': '斯大林格勒战役',
    '杜鲁门主义': '杜鲁门主义', '马歇尔计划': '马歇尔计划',
    '欧盟': '欧洲联盟', '欧共体': '欧洲共同体',
    '纳米比亚': '纳米比亚', '非洲年': '非洲年',
    '万隆': '万隆会议', '不结盟': '不结盟运动',
    '史记': '史记', '资治通鉴': '资治通鉴', '汉书': '汉书',
    '本草纲目': '本草纲目', '天工开物': '天工开物',
    '齐民要术': '齐民要术', '兰亭集序': '兰亭集序',
    '伤寒杂病论': '伤寒杂病论', '物种起源': '物种起源',
    '九二共时': '九二共识', '九二共实': '九二共识',
    '和平共处五项原则': '和平共处五项原则', '五项原责': '和平共处五项原则',
    '求同存意': '求同存异', '求同存易': '求同存异',
    '袁隆平': '袁隆平', '屠呦呦': '屠呦呦', '涂呦呦': '屠呦呦',
    '邓稼先': '邓稼先', '钱学森': '钱学森',
    '一国两制': '一国两制', '香港回归': '香港回归祖国',
    '九一八事变': '九一八事变', '七七事变': '七七事变',
    '西安事变': '西安事变', '南昌起义': '南昌起义',
    '中共一大': '中国共产党成立', '红船精神': '红船精神',
    '井冈山': '井冈山革命根据地', '遵义会议': '遵义会议',
    '三大战役': '三大战役', '渡江战役': '渡江战役',
    '中国土地法大纲': '中国土地法大纲', '耕者有其田': '耕者有其田',
    '论十大关系': '论十大关系', '中共八大': '中共八大',
    '两弹一星': '两弹一星', '东方红一号': '东方红一号',
    '恢复联合国合法席位': '恢复联合国合法席位',
    '尼克松': '尼克松访华', '田中角荣': '田中角荣访华',
    '人类命运共同体': '人类命运共同体', '一带一路': '一带一路',
    '亚投行': '亚投行', '上合组织': '上海合作组织',
    '金砖国家': '金砖国家', 'G20': '二十国集团', 'APEC': '亚太经合组织',
}


def pinyin_keys(text: str):
    """返回 (首字母串, 全拼无声调串)，只保留汉字与字母数字用于检索。"""
    clean = re.sub(r'[^一-龥A-Za-z0-9]', '', text)
    if not clean:
        return '', ''
    first = ''.join(x[0] for x in lazy_pinyin(clean, style=Style.FIRST_LETTER))
    full = ''.join(lazy_pinyin(clean, style=Style.NORMAL))
    return first.lower(), full.lower()


def esc(s: str) -> str:
    """转义成 Kotlin 字符串字面量内容。"""
    return (s.replace('\\', '\\\\')
             .replace('"', '\\"')
             .replace('$', '\\$')
             .replace('\t', ' ')
             .replace('\r', ' '))


def main():
    rows = []
    for fn in SOURCES:
        p = HERE / fn
        lines = p.read_text(encoding='utf-8').split('\n')
        assert lines[0].startswith('学段\t学科'), f'{fn} 表头异常'
        for i, line in enumerate(lines[1:], 2):
            if not line.strip():
                continue
            parts = line.split('\t')
            if len(parts) != 8:
                raise ValueError(f'{fn}:{i} 列数 {len(parts)} != 8 -> {line[:80]}')
            stage, subject, book, chapter, name, point, extra, aliases = [x.strip() for x in parts]
            assert stage in STAGE, f'{fn}:{i} 学段 {stage}'
            assert subject in SUBJECT, f'{fn}:{i} 学科 {subject}'
            assert name and point, f'{fn}:{i} 名称或要点为空'
            alias_list = [a.strip() for a in re.split(r'[,，、;；]', aliases) if a.strip()]
            for a in list(alias_list):
                if a not in SYNONYMS:
                    SYNONYMS[a] = name
            pk, pf = pinyin_keys(name)
            pk2, pf2 = pinyin_keys(name + ''.join(alias_list))
            rows.append({
                'stage': STAGE[stage], 'subject': SUBJECT[subject],
                'book': book, 'chapter': chapter, 'name': name,
                'point': point, 'extra': extra,
                'aliases': alias_list, 'py': pk, 'pyfull': pf,
                'py2': pk2, 'pyfull2': pf2,
            })

    # 章节导览：按 (学科,册,章) 生成一条「本章有哪些考点」，既是目录也是可搜条目
    groups = {}
    for r in rows:
        key = (r['subject'], r['book'], r['chapter'])
        groups.setdefault(key, []).append(r)
    for (subject, book, chapter), items in groups.items():
        stage = items[0]['stage']
        names = '、'.join(x['name'] for x in items)
        pk, pf = pinyin_keys(chapter)
        rows.append({
            'stage': stage, 'subject': subject, 'book': book, 'chapter': chapter,
            'name': '【本章导览】' + chapter,
            'point': f'本章共 {len(items)} 个考点：{names}。点开可按目录浏览，也可直接搜其中任一考点名称。',
            'extra': '这是按教材章节自动生成的导览条目，内容与本章各条目一致。',
            'aliases': [chapter, book], 'py': pk, 'pyfull': pf,
            'py2': pk, 'pyfull2': pf,
        })

    # 序列化：字段用 \t，行用 \n，全部压进一个 Kotlin 字符串常量
    field_sep = '\\t'
    row_sep = '\\n'
    raw_lines = []
    for r in rows:
        cols = [
            r['stage'], r['subject'], esc(r['book']), esc(r['chapter']),
            esc(r['name']), esc(r['point']), esc(r['extra']),
            ','.join(esc(a) for a in r['aliases']), r['py'], r['pyfull'],
            r['py2'], r['pyfull2'],
        ]
        raw_lines.append(field_sep.join(cols))
    raw = row_sep.join(raw_lines)

    def chunks(lines, max_chars=7000):
        """按字符数切块：JVM class 常量池单条 Utf8 上限 64KB，
        中文 3 字节/字，7000 字符约 20KB，留足余量。"""
        out, cur, size = [], [], 0
        for l in lines:
            if cur and size + len(l) > max_chars:
                out.append(row_sep.join(cur)); cur, size = [], 0
            cur.append(l); size += len(l) + 1
        if cur:
            out.append(row_sep.join(cur))
        return out

    raw_chunks = chunks(raw_lines)
    syn_lines = [f'{esc(k)}\\t{esc(v)}' for k, v in SYNONYMS.items()]
    syn_chunks = chunks(syn_lines)
    print(f'  分块: RAW {len(raw_chunks)} 块 / 同义词 {len(syn_chunks)} 块')

    # 目录树
    books = {}
    for r in rows:
        key = (r['subject'], r['stage'], r['book'])
        books.setdefault(key, []).append(r['chapter'])
    book_lines = []
    for (subject, stage, book), chapters in sorted(books.items()):
        uniq = list(dict.fromkeys(chapters))
        book_lines.append(f'{subject}\\t{stage}\\t{esc(book)}\\t{len(uniq)}\\t{esc("|".join(uniq))}')
    books_raw = row_sep.join(book_lines)

    kt = f'''package com.code.suppercalculator

/**
 * v2.6.6 人文「考点全覆盖」离线数据（由 tools/gen_humanities.py 生成，请勿手改）。
 *
 * 数据组织：初中 / 高中 / 大学 三学段 × 历史 / 政治 两学科，按教材册 → 章 → 考点
 * 逐条录入；另有「专题·易混辨析 / 人物称号 / 年份速记 / 制度对比 / 核心术语」
 * 增补包与每个章节的自动导览条目。每条含：名称、要点、易错/补充、别名、
 * 预计算的拼音首字母键与全拼键（生成期离线算好，App 与单测都不需要拼音库）。
 *
 * 为什么压成一个大字符串：1000+ 条若写成 listOf(...) 字面量会让 Kotlin 编译
 * 产生巨量字节码；运行时按行 split 解析，编译快、dex 小、行为完全一致。
 */
object HumanitiesCatalog {{

    /** 一条可检索的考点条目 */
    data class Entry(
        val id: String,
        val stage: HumStage?,
        val subject: HumSubject,
        val book: String,
        val chapter: String,
        val name: String,
        val point: String,
        val extra: String,
        val aliases: List<String>,
        val py: String,
        val pyFull: String,
        val pyAll: String,
        val pyFullAll: String,
        val isGuide: Boolean
    )

    /** 目录树里的一册 */
    data class Book(
        val subject: HumSubject,
        val stage: HumStage?,
        val name: String,
        val chapters: List<String>,
        val count: Int
    )

    // 单条字符串常量不能超过 JVM class 常量池 64KB，故按块存放、运行时拼接。
    private val RAW_CHUNKS = listOf(
{chr(10).join('        "' + c + '"' + (',' if i < len(raw_chunks) - 1 else '') for i, c in enumerate(raw_chunks))}
    )
    private val SYNONYM_CHUNKS = listOf(
{chr(10).join('        "' + c + '"' + (',' if i < len(syn_chunks) - 1 else '') for i, c in enumerate(syn_chunks))}
    )
    private val RAW by lazy {{ RAW_CHUNKS.joinToString("\\n") }}
    private val SYNONYM_RAW by lazy {{ SYNONYM_CHUNKS.joinToString("\\n") }}
    private const val BOOK_RAW = "{books_raw}"

    val entries: List<Entry> by lazy {{
        RAW.split('\\n').mapIndexed {{ i, line ->
            val c = line.split('\\t')
            Entry(
                id = "H${{i + 1}}",
                stage = when (c[0]) {{
                    "JUNIOR" -> HumStage.JUNIOR
                    "SENIOR" -> HumStage.SENIOR
                    "UNIVERSITY" -> HumStage.UNIVERSITY
                    else -> null
                }},
                subject = if (c[1] == "HISTORY") HumSubject.HISTORY else HumSubject.POLITICS,
                book = c[2], chapter = c[3], name = c[4], point = c[5], extra = c[6],
                aliases = if (c[7].isEmpty()) emptyList() else c[7].split(','),
                py = c[8], pyFull = c[9], pyAll = c[10], pyFullAll = c[11],
                isGuide = c[4].startsWith("【本章导览】")
            )
        }}
    }}

    /** 简称 / 俗称 / 常见错字 → 规范词，检索前先做替换 */
    val synonyms: Map<String, String> by lazy {{
        SYNONYM_RAW.split('\\n').associate {{
            val c = it.split('\\t')
            c[0] to c[1]
        }}
    }}

    val books: List<Book> by lazy {{
        BOOK_RAW.split('\\n').map {{
            val c = it.split('\\t')
            Book(
                subject = if (c[0] == "HISTORY") HumSubject.HISTORY else HumSubject.POLITICS,
                stage = when (c[1]) {{
                    "JUNIOR" -> HumStage.JUNIOR
                    "SENIOR" -> HumStage.SENIOR
                    "UNIVERSITY" -> HumStage.UNIVERSITY
                    else -> null
                }},
                name = c[2], count = c[3].toInt(),
                chapters = c[4].split('|')
            )
        }}
    }}

    /** 目录浏览：某册某章下的全部条目（导览条目排最前） */
    fun inChapter(book: String, chapter: String): List<Entry> =
        entries.filter {{ it.book == book && it.chapter == chapter }}
            .sortedWith(compareByDescending<Entry> {{ it.isGuide }}.thenBy {{ it.id }})

    fun statsLine(): String {{
        val real = entries.count {{ !it.isGuide }}
        val guide = entries.size - real
        val hist = entries.count {{ !it.isGuide && it.subject == HumSubject.HISTORY }}
        val pol = entries.count {{ !it.isGuide && it.subject == HumSubject.POLITICS }}
        return "共 ${{entries.size}} 条可检索条目（考点 ${{real}} 条 · 章节导览 ${{guide}} 条 · 历史 ${{hist}} · 政治 ${{pol}}）"
    }}
}}
'''
    OUT.write_text(kt, encoding='utf-8')
    print(f'生成 {OUT}')
    print(f'  条目总数 {len(rows)} | 真实考点 {len(rows) - len(groups)} | 章节导览 {len(groups)}')
    print(f'  册数 {len(books)} | 同义词/错字 {len(SYNONYMS)} 条')
    print(f'  Kotlin 文件 {len(kt) / 1024:.1f} KB')
    from collections import Counter
    print('  学段分布:', dict(Counter(r['stage'] for r in rows)))
    print('  学科分布:', dict(Counter(r['subject'] for r in rows)))


if __name__ == '__main__':
    main()
