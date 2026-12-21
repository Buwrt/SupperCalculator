package com.code.suppercalculator

/**
 * v2.7.4「综合解题台 · 全学科」：让历史 / 政治 / 历史地理（舆图）也能在综合解题台里解题。
 *
 * 此前综合解题台只覆盖数学、化学、物理：GeneralSolver 走表达式引擎、方程组、48 公式、
 * 配平与量纲；人文是纯检索、舆图是纯图片，两者都不能「贴一道题进去给答案」。
 * 本引擎把人文已有的离线数据变成可求解的知识源：
 *   - HumanitiesCatalog.entries 4072 条教材逐节考点（初中/高中/大学 × 历史/政治）
 *   - HumanitiesData 的 73 条时间线、33 条知识点、30 道题库与解析、46 张概念卡
 *   - AtlasFrames 224 幅舆图帧，供历史地理题给出「看第几幅」的定位
 *
 * 纯 Kotlin、不依赖 Android，可在 JVM 单测直接跑。所有内容是 App 内置离线数据，
 * 不联网、不上传。答案给的是「要点级速查 + 教材定位」，不能替代教材与课堂。
 */

/** 提问角度：一道题里出现多个角度时逐问作答 */
private val HUM_INTENTS = listOf(
    "背景", "原因", "经过", "结果", "意义", "影响", "特点", "内容", "措施",
    "区别", "评价", "标志", "实质", "目的", "作用", "是什么", "为什么",
    "哪一年", "发生于", "属于", "简述", "比较"
)

/** 人文题的兜底识别词（锚点找不到时，至少要有这些才认作人文学科） */
private val HUM_HINT_WORDS = listOf(
    "历史", "政治", "朝代", "皇帝", "秦始皇", "汉武帝", "唐", "宋", "明", "清", "战国", "秦汉",
    "变法", "革命", "战争", "起义", "条约", "会议", "制度", "宪法", "人民代表大会",
    "社会主义", "马克思主义", "改革开放", "新时代", "主要矛盾", "市场经济", "依法治国",
    "科举", "郡县", "行省", "分封", "宗法", "百家争鸣", "罢黜百家", "丝绸之路",
    "鸦片战争", "辛亥革命", "五四运动", "遵义会议", "十一届三中全会", "三大改造",
    "道德与法治", "思想政治", "马原", "毛概", "思修", "纲要", "选必", "必修",
    "疆域", "版图", "都城", "郡", "州", "府", "关", "地名", "沿革", "政权", "年号"
)

/** 明显的数理化题，不允许被人文引擎抢走 */
private val SCI_SHAPES = listOf(
    "配平", "摩尔质量", "动能", "势能", "换算成", "解方程", "求值", "计算", "求斜边",
    "km/h", "m/s", "mol", " kg", " kPa", " Hz", "x^", "sin(", "cos(", "log("
)

private val QUESTION_NOISE = listOf(
    "请简述", "简述", "试述", "请说明", "说明", "分析", "概括", "回答", "请问", "请回答",
    "是什么", "为什么", "怎么样", "有哪些", "哪一年", "发生于", "属于", "比较", "区别",
    "背景", "原因", "经过", "结果", "意义", "影响", "特点", "内容", "措施", "作用",
    "评价", "标志", "实质", "目的", "下列说法", "正确的是", "错误的是", "判断题",
    "单选题", "选择题", "？", "?", "、", "，", "。", "：", ":", "；", ";", "（", "）", "(", ")",
    "的", "了", "在", "和", "与", "对", "中", "有", "是", "各", "及", "并"
)

object HumanitiesSolver {

    // ==================== 数据池（与「人文」页同一套来源） ====================

    /** 全学科统一条目池：教材考点 + 时间线 + 知识点 + 题库 + 概念卡 */
    val pool: List<HumanitiesIndex.Item> by lazy { buildPool() }

    /** 预归一化的「条目 → 可命中名称」，避免每次解题都重复 normalize */
    private val nameIndex: List<Pair<HumanitiesIndex.Item, List<String>>> by lazy {
        pool.map { itm ->
            val names = LinkedHashSet<String>()
            if (itm.title.length >= 2) names += HumanitiesIndex.normalize(itm.title)
            itm.aliases.forEach { a ->
                val n = HumanitiesIndex.normalize(a)
                if (n.length >= 2) names += n
            }
            itm to names.toList()
        }
    }

    private fun buildPool(): List<HumanitiesIndex.Item> {
        val out = ArrayList<HumanitiesIndex.Item>(4600)
        HumanitiesCatalog.entries.forEach { e ->
            out += HumanitiesIndex.Item(
                id = e.id, title = e.name,
                meta = "${e.subject.label} · ${e.stage?.label ?: "通用"} · ${e.book} · ${e.chapter}" +
                    if (e.isGuide) " · 章节导览" else " · 考点",
                body = e.point, detail = e.extra,
                subject = e.subject, stage = e.stage,
                kind = if (e.isGuide) "导览" else "考点",
                aliases = e.aliases, py = e.pyAll, pyFull = e.pyFullAll
            )
        }
        HumanitiesData.timeline.forEach { t ->
            out += HumanitiesIndex.Item(
                id = t.id, title = t.title,
                meta = "历史 · ${t.stage.label} · ${t.yearLabel} · ${t.era} · 时间线",
                body = t.summary, detail = "意义：${t.significance}" +
                    if (t.keywords.isNotEmpty()) "\n关键词：${t.keywords.joinToString("、")}" else "",
                subject = t.subject, stage = t.stage, kind = "时间线",
                aliases = t.keywords + t.yearLabel + t.era,
                py = HumanitiesIndex.pinyinKey(t.title), pyFull = ""
            )
        }
        HumanitiesData.knowledge.forEach { k ->
            out += HumanitiesIndex.Item(
                id = k.id, title = k.title,
                meta = "${k.subject.label} · ${k.stage.label} · ${k.chapter} · 知识点",
                body = k.points.joinToString("\n"),
                detail = if (k.trap.isNotEmpty()) "易错点：${k.trap}" else "",
                subject = k.subject, stage = k.stage, kind = "知识点",
                aliases = listOf(k.chapter), py = HumanitiesIndex.pinyinKey(k.title), pyFull = ""
            )
        }
        HumanitiesData.quiz.forEach { q ->
            out += HumanitiesIndex.Item(
                id = q.id, title = q.stem,
                meta = "${q.subject.label} · ${q.stage.label} · ${q.type.label} · 题库",
                body = q.options.joinToString("\n"),
                detail = "答案：${q.options[q.answerIndex]}\n解析：${q.explanation}",
                subject = q.subject, stage = q.stage, kind = "题目",
                aliases = q.options, py = HumanitiesIndex.pinyinKey(q.stem), pyFull = ""
            )
        }
        HumanitiesData.cards.forEach { c ->
            out += HumanitiesIndex.Item(
                id = c.id, title = c.name,
                meta = "${c.subject.label} · ${c.stage.label} · ${c.kind.label} · 概念卡",
                body = c.brief,
                detail = c.detail + if (c.tags.isNotEmpty()) "\n标签：${c.tags.joinToString("、")}" else "",
                subject = c.subject, stage = c.stage, kind = c.kind.label,
                aliases = c.aliases + c.tags, py = HumanitiesIndex.pinyinKey(c.name), pyFull = ""
            )
        }
        return out
    }

    // ==================== 主入口 ====================

    /** 由 GeneralSolver 在所有数理化路径都未命中后调用 */
    fun solve(raw: String): GeneralOutcome? {
        val text = normalizeSubscripts(raw.trim())
        if (text.length < 2) return null
        if (!looksHuman(text)) return null

        solveQuiz(text)?.let { return it }
        solveYear(text)?.let { return it }
        return solveTopic(text)
    }

    /** 历史地理专题册（其余「专题·易混辨析」等属教材增补，不算历史地理） */
    private val GEO_BOOKS = listOf("专题·编年大事", "专题·定点史事", "专题·历代疆域",
        "专题·天下名关", "专题·人物行迹", "专题·古今地名", "专题·帝王年号",
        "专题·政权小传", "专题·史源卷次", "专题·交通走廊")

    private fun looksHuman(text: String): Boolean {
        if (SCI_SHAPES.any { text.contains(it) }) return false
        // 「公元前221年发生了什么」这类年份问法，题干里没有任何朝代/制度词，
        // 必须单独放行，否则会被下面的锚点与提示词门槛全部挡掉。
        if (Regex("""(?:公元前|前)?\d{1,4}\s*年""").containsMatchIn(text) &&
            listOf("发生了", "哪一年", "哪年", "何时", "什么年份", "这一年", "年代")
                .any { text.contains(it) }) return true
        if (anchors(text).isNotEmpty()) return true
        if (AtlasFrames.hint(text) != null && HUM_HINT_WORDS.any { text.contains(it) }) return true
        return HUM_HINT_WORDS.count { text.contains(it) } >= 2
    }

    // ==================== 一、客观题（选择题 / 判断题） ====================

    private val OPTION_MARK = Regex("""(?:^|[\s\n；;，,])([A-Da-d])[.、):：]""")

    private fun looksLikeQuiz(t: String): Boolean {
        val marks = OPTION_MARK.findAll(t).count()
        return marks >= 2 || listOf(
            "下列说法正确的是", "下列说法错误的是", "判断", "是否正确", "对吗",
            "单选题", "选择题", "选一选", "选出来"
        ).any { t.contains(it) }
    }

    /** 构造解题步骤（GeneralSolver 里的同名辅助是文件私有，这里独立一份） */
private fun gs(subject: String, title: String, formula: String,
               substitution: String, result: String, explain: String) =
    SolveStep(subject, title, formula, substitution, result, explain)

private fun bigrams(s: String): Set<String> {
        val n = HumanitiesIndex.normalize(s)
        if (n.length < 2) return setOf(n)
        return (0 until n.length - 1).map { n.substring(it, it + 2) }.toHashSet()
    }

    private fun solveQuiz(t: String): GeneralOutcome? {
        if (!looksLikeQuiz(t)) return null
        val qb = bigrams(t)
        var best: QuizItem? = null
        var bestScore = 0.0
        for (q in HumanitiesData.quiz) {
            val sb = bigrams(q.stem)
            if (sb.isEmpty()) continue
            val overlap = sb.count { it in qb }.toDouble() / sb.size
            val boosted = overlap + if (t.contains(q.stem.take(8))) 0.25 else 0.0
            if (boosted > bestScore) { bestScore = boosted; best = q }
        }
        val q = best ?: return null
        if (bestScore < 0.30) return null

        val subject = q.subject.label
        val answer = q.options[q.answerIndex]
        val chosen = Regex("""(?:我选|答案选?|应选|选)\s*[:：]?\s*([A-Da-d])""")
            .find(t)?.groupValues?.get(1)?.uppercase()
        val chosenIdx = chosen?.let { it[0] - 'A' }
        val judge = if (chosenIdx != null && chosenIdx in q.options.indices) {
            val ok = chosenIdx == q.answerIndex
            "\n你选的是 ${q.options[chosenIdx]}，${if (ok) "正确 ✓" else "不对，正确答案应为 $answer"}。"
        } else ""

        val steps = listOf(
            gs(subject, "识别题型", "离线题库 → 题干与选项匹配",
                "检索「${q.stem.take(24)}」等 ${HumanitiesData.quiz.size} 道内置题",
                "${q.type.label} · ${q.subject.label} · ${q.stage.label}",
                "按题干字符重合度在 App 内置题库中定位，全部离线、不联网。"),
            gs(subject, "逐项核对", "选项 → 结论",
                q.options.mapIndexed { i, o -> "${('A' + i)}. $o" }.joinToString("  "),
                "正确答案：${chosen ?: ""}$answer",
                q.explanation),
            gs(subject, "易错辨析", "高频失分点",
                q.trap.ifEmpty { "本题未单列易错点" },
                "注意与题干限定词对应", "先在教材里定位该考点，再排除偷换概念、以偏概全的干扰项。")
        )
        val questions = if (chosenIdx != null && chosenIdx in q.options.indices) {
            listOf(SubAnswer("你选的选项", "${q.options[chosenIdx]}（${if (chosenIdx == q.answerIndex) "正确" else "错误"}）",
                "正确答案是 $answer；${q.explanation}"))
        } else emptyList()

        // 题库题也去考点库找佐证
        val support = anchors(q.stem).firstOrNull { it.kind == "考点" || it.kind == "知识点" }
        val tip = buildString {
            append("教材定位：${q.subject.label} · ${q.stage.label}")
            if (support != null) append(" · ${support.meta}")
            append("；可在「人文 → 题库与解析」里核对，全部离线。")
        }
        return GeneralOutcome(
            family = "人文·${q.subject.label}",
            title = "${q.type.label} · ${q.stem.take(18)}",
            steps = steps,
            conclusion = "答案：$answer。${q.explanation}$judge",
            tip = tip,
            questions = questions
        )
    }

    // ==================== 二、年份 / 时间线题 ====================

    private fun solveYear(t: String): GeneralOutcome? {
        val asksYear = listOf("哪一年", "发生于", "发生在", "发生了什么", "发生了", "这一年",
            "什么年份", "何时", "年代", "哪年", "什么事").any { t.contains(it) }
        if (!asksYear) return null
        val mm = Regex("""(?:公元前|前)?(\d{1,4})\s*年""").find(t) ?: return null
        val y0 = mm.groupValues[1].toIntOrNull() ?: return null
        val y = if (t.contains("公元前") || mm.value.startsWith("前")) -y0 else y0

        val exact = HumanitiesData.timeline.filter { it.yearOrder == y }
        val near = if (exact.isEmpty()) HumanitiesData.timeline
            .sortedBy { kotlin.math.abs(it.yearOrder - y) }.take(3) else emptyList()
        val list = (exact + near).take(6)
        if (list.isEmpty()) return null

        val steps = mutableListOf<SolveStep>()
        steps += gs("历史", "读取年份", "公元/公元前 → 时间线坐标",
            mm.value, if (y < 0) "公元前 ${-y} 年" else "公元 $y 年",
            "公元前用负数表示，时间线严格按年份排序。")
        list.forEachIndexed { i, it ->
            steps += gs(it.subject.label, "第 ${i + 1} 条：${it.title}", "${it.yearLabel} · ${it.era}",
                it.summary, it.significance,
                if (it.keywords.isNotEmpty()) "关键词：${it.keywords.joinToString("、")}" else "据内置大事年表。")
        }
        // v2.7.4：把「这个年份发生了什么」也用内置编年/定点史事答出来
        val yearEvents = AtlasEvents.inRange(y - 1, y + 1).take(8)
        if (yearEvents.isNotEmpty()) {
            steps += gs("历史", "当年史事", "年份 → 编年大事 / 定点史事", "$y 年",
                yearEvents.joinToString("；") { "${it.title}（${it.site}）" }.take(240),
                "据 App 内置 ${AtlasEvents.count} 条离线史事，可在『舆图』Tab 搜该年份核对。")
        }
        val frame = AtlasFrames.hintLine(t)
        if (frame.isNotEmpty()) steps += gs("历史地理", "舆图对照", "年份 → 疆域快照", "$y 年", frame, "可拖时间轴到对应年代查看。")

        val names = list.joinToString("、") { "${it.title}（${it.yearLabel}）" }
        return GeneralOutcome(
            family = "人文·历史",
            title = "时间线 · ${if (y < 0) "前${-y}" else y} 年",
            steps = steps,
            conclusion = if (exact.isNotEmpty())
                "${if (y < 0) "公元前 ${-y}" else y} 年：$names。${exact.first().significance}" +
                    if (yearEvents.isNotEmpty()) "\n当年史事：${yearEvents.take(3).joinToString("；") { it.title }}" else ""
            else "内置年表中没有恰好 $y 年，最接近的是：$names。" +
                    if (yearEvents.isNotEmpty()) "\n当年史事：${yearEvents.take(3).joinToString("；") { it.title }}" else "",
            tip = "时间线来自 App 内置 73 条大事年表 + 4072 条教材考点，全部离线。" +
                if (frame.isNotEmpty()) " $frame" else "",
            questions = list.map { SubAnswer(it.title, "${it.yearLabel} · ${it.summary}",
                "意义：${it.significance}") }
        )
    }

    // ==================== 三、简答题 / 名词解释 / 历史地理题 ====================

    /** 找被题干原文包含的考点名（最长优先），比纯关键词检索更准 */
    private fun anchors(t: String): List<HumanitiesIndex.Item> {
        val q = HumanitiesIndex.normalize(t)
        val found = ArrayList<Pair<HumanitiesIndex.Item, Int>>()
        for ((itm, names) in nameIndex) {
            var len = 0
            for (n in names) if (n.length > len && q.contains(n)) len = n.length
            if (len >= 2) found += itm to len
        }
        return found.asSequence()
            .sortedWith(compareByDescending<Pair<HumanitiesIndex.Item, Int>> { it.second }
                .thenByDescending { kindWeight(it.first.kind) })
            .map { it.first }.take(10).toList()
    }

    private fun kindWeight(kind: String) = when (kind) {
        "考点" -> 5; "知识点" -> 5; "时间线" -> 4; "概念" -> 3; "制度" -> 3
        "理论" -> 3; "人物" -> 3; "事件" -> 3; "导览" -> 1; "题目" -> 0
        else -> 2
    }

    private fun coreQuery(t: String): String {
        var s = t
        QUESTION_NOISE.forEach { s = s.replace(it, " ") }
        return HumanitiesIndex.normalize(s).trim().take(20)
    }

    private fun related(t: String, anchors: List<HumanitiesIndex.Item>): List<HumanitiesIndex.Item> {
        val cq = coreQuery(t)
        val bySearch = if (cq.length >= 2) HumanitiesIndex.search(pool, cq).map { it.item } else emptyList()
        val out = LinkedHashSet<HumanitiesIndex.Item>()
        out.addAll(anchors)
        bySearch.take(8).forEach { if (out.size < 12) out += it }
        return out.toList()
    }

    private fun isGeo(it: HumanitiesIndex.Item?): Boolean =
        it != null && (GEO_BOOKS.any { b -> it.meta.contains(b) } || it.kind == "疆域阶段" ||
            it.meta.contains("舆图"))

    private fun familyOf(items: List<HumanitiesIndex.Item>, t: String): String {
        // 题干里有明确地理词，或主命中条目本身就是历史地理专题，才归历史地理。
        // 早期用 items.any { isGeo(it) }：商鞅变法因关联条目里混进一条
        // 「专题·定点史事」的咸阳记录，整题被误判成 人文·历史地理。
        if (listOf("疆域", "版图", "都城", "沿革", "政权", "年号", "郡", "关隘", "舆图")
                .any { t.contains(it) }) return "人文·历史地理"
        if (items.firstOrNull()?.let { isGeo(it) } == true) return "人文·历史地理"
        val sub = items.firstOrNull()?.subject
        return if (sub == HumSubject.POLITICS) "人文·政治" else "人文·历史"
    }

    private fun sentences(it: HumanitiesIndex.Item): List<String> =
        ("${it.body}\n${it.detail}").split(Regex("""[\n。；;]+"""))
            .map { it.trim() }.filter { it.length >= 6 }

    /** 按提问角度从命中条目里挑最贴切的一句 */
    private fun answerForIntent(intent: String, items: List<HumanitiesIndex.Item>): Pair<String, String> {
        val clue = when (intent) {
            "背景", "原因", "目的" -> listOf("背景", "原因", "由于", "为", "根源", "导火索")
            "经过", "内容", "措施" -> listOf("过程", "经过", "内容", "措施", "推行", "实行", "规定")
            "结果", "影响", "意义", "作用", "评价" -> listOf("意义", "影响", "标志", "奠定", "促进", "结果", "使")
            "特点", "实质", "标志" -> listOf("特点", "核心", "标志", "实质", "是", "为")
            "区别", "比较" -> listOf("区别", "不同", "≠", "不是", "与", "对照")
            else -> emptyList()
        }
        for (it in items) {
            for (s in sentences(it)) {
                if (clue.isEmpty() || clue.any { s.contains(it) }) {
                    return s.take(180) to "「${it.title}」(${it.meta})"
                }
            }
        }
        val main = items.firstOrNull() ?: return "内置条目未收录该角度的逐字表述。" to ""
        val s = sentences(main).firstOrNull() ?: main.body.take(160)
        return s.take(180) to "「${main.title}」要点综合（${main.meta}）"
    }

    private fun solveTopic(t: String): GeneralOutcome? {
        val a = anchors(t)
        val items = related(t, a)
        if (items.isEmpty()) return null
        // 主条目：优先正文最实、类型最有信息量的
        val main = items.firstOrNull { it.kind != "导览" && it.kind != "题目" && it.body.length >= 12 }
            ?: items.first()
        val family = familyOf(items, t)
        val subject = when {
            family == "人文·政治" -> "政治"
            family == "人文·历史地理" -> "历史地理"
            else -> "历史"
        }
        val intents = HUM_INTENTS.filter { t.contains(it) }.distinct()
        val intentLabel = intents.firstOrNull() ?: "要点速查"
        val frameLine = AtlasFrames.hintLine(t)

        val steps = mutableListOf<SolveStep>()
        steps += gs(subject, "识别学科与题型", "全学科离线考点库 → 题干锚点",
            t.take(40), "$family · $intentLabel",
            "综合解题台现在同时覆盖数学、化学、物理、历史、政治与历史地理；本题命中 App 内置人文数据。")
        steps += gs(subject, "定位考点", "学段 → 册 → 章 → 条目",
            main.meta, main.title,
            "来源：${pool.size} 条统一条目（教材考点 / 时间线 / 知识点 / 题库 / 概念卡）。")
        steps += gs(subject, "核心要点", "要点 / 背景 / 内容",
            main.body.take(120), sentences(main).firstOrNull()?.take(120) ?: main.body.take(120),
            "按教材通行口径的要点级速查，不是课本原文。")
        if (main.detail.isNotBlank()) {
            steps += gs(subject, "补充与易错", "辨析 / 意义 / 易错提示",
                main.detail.take(120), main.detail.take(120), "答题时把易错边界一并写清更稳。")
        }
        val others = items.filter { it != main && it.kind != "导览" && it.kind != "题目" }.take(4)
        if (others.isNotEmpty()) {
            steps += gs(subject, "关联条目", "同主题 / 同章节互证",
                others.joinToString("；") { it.title },
                others.first().body.take(120),
                others.joinToString("；") { "${it.title}：${it.body.take(45)}" }.take(240))
        }
        val tl = items.firstOrNull { it.kind == "时间线" }
        if (tl != null) {
            steps += gs("历史", "时间线佐证", "年份 → 事件 → 意义",
                tl.meta, tl.body.take(120), tl.detail.take(160))
        }
        if (frameLine.isNotEmpty()) {
            steps += gs("历史地理", "舆图对照", "考点 → 疆域快照", t.take(40),
                frameLine, "舆图 Tab 内置 ${AtlasFrames.count} 幅离线图片，无网络也能看。")
        }

        val questions = if (intents.size >= 2 || (t.contains("、") && intents.isNotEmpty())) {
            (if (intents.size >= 2) intents else (intents + listOf("意义", "要点")).distinct())
                .take(6).map { intent ->
                    val (ans, basis) = answerForIntent(intent, items)
                    SubAnswer("$intent？", ans, basis)
                }
        } else if (intents.size == 1) {
            val (ans, basis) = answerForIntent(intents[0], items)
            listOf(SubAnswer("${intents[0]}？", ans, basis))
        } else emptyList()

        val conclusion = buildString {
            append("【${main.title}】")
            val first = sentences(main).firstOrNull() ?: main.body
            append(first.take(160))
            if (questions.size == 1) append("\n${intents[0]}：${questions[0].answer}")
            if (frameLine.isNotEmpty()) append("\n$frameLine")
        }
        val tip = buildString {
            append("教材定位：${main.meta}。")
            append("答案是离线要点级速查，不能替代教材与课堂；可在「人文」Tab 按册逐章复核")
            if (family == "人文·历史地理") append("，并在「舆图」Tab 拖时间轴对照疆域")
            append("。")
        }

        return GeneralOutcome(
            family = family,
            title = "$intentLabel · ${main.title.take(16)}",
            steps = steps,
            conclusion = conclusion,
            tip = tip,
            questions = questions
        )
    }

    /** 供界面/测试直接看覆盖情况 */
    fun statsLine(): String =
        "人文解题数据：${pool.size} 条（教材 ${HumanitiesCatalog.entries.size} · 时间线 ${HumanitiesData.timeline.size}" +
            " · 知识点 ${HumanitiesData.knowledge.size} · 题库 ${HumanitiesData.quiz.size}" +
            " · 概念卡 ${HumanitiesData.cards.size}）· 舆图 ${AtlasFrames.count} 幅"
}
