package com.code.suppercalculator

/**
 * v2.6.6 人文检索引擎：纯 Kotlin、无 Android 依赖，可被 JVM 单测直接验证。
 *
 * 目标：「用户想查找什么就能查找到」。四条兜底：
 *  1) 同义词 / 简称 / 常见错字：先做替换再匹配（人大 → 人民代表大会制度、辛亥革明 → 辛亥革命）
 *  2) 拼音首字母与全拼：xhg / xinhai / rmdbdhzd 都能命中（键由生成脚本离线预置）
 *  3) 多字段加权：标题 > 别名 > 拼音 > 要点 > 补充 > 册章，按分排序
 *  4) 零结果给相近推荐（共同汉字 + 拼音前缀 + 编辑距离），并引导按教材目录浏览
 */
object HumanitiesIndex {

    /** 一条统一检索结果：把考点、时间线、知识点、题库、概念卡、自建条目拉平 */
    data class Item(
        val id: String,
        val title: String,
        val meta: String,
        val body: String,
        val detail: String = "",
        val subject: HumSubject,
        val stage: HumStage? = null,
        val kind: String = "考点",
        val aliases: List<String> = emptyList(),
        val py: String = "",
        val pyFull: String = ""
    )

    data class Hit(val item: Item, val score: Int)

    // 常见后缀：输入「科举」「辛亥」「商鞅」也能命中「科举制」「辛亥革命」「商鞅变法」
    private val SUFFIXES = listOf("制度", "运动", "会议", "战争", "条约", "革命", "变法",
        "起义", "改革", "战役", "事件", "政策", "思想", "理论", "体系", "制", "法", "学", "观")

    /** 全角转半角、去空白、拉丁小写；中文与数字原样保留 */
    fun normalize(s: String): String {
        val sb = StringBuilder()
        for (ch in s.trim()) {
            when {
                ch == ' ' || ch == '\u3000' || ch == '\t' || ch == '\n' -> Unit
                ch.code in 0xFF01..0xFF5E -> {
                    val ascii = (ch.code - 0xFEE0).toChar()
                    sb.append(if (ascii in 'A'..'Z') ascii.lowercaseChar() else ascii)
                }
                ch in 'A'..'Z' -> sb.append(ch.lowercaseChar())
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    /**
     * 把用户输入展开成一组检索键：原词、同义/错字替换后的词、去后缀词根、
     * 以及这些词对应的拼音键。返回已去重、已归一化的非空列表。
     */
    fun keys(raw: String): List<String> {
        val q = normalize(raw)
        if (q.isEmpty()) return emptyList()
        val out = LinkedHashSet<String>()
        val syn = HumanitiesCatalog.synonyms

        fun add(s: String) {
            val n = normalize(s)
            if (n.length >= 1) out.add(n)
        }

        add(q)
        // 1) 完全命中同义词表
        syn[q]?.let { add(it) }
        // 2) 输入里包含某个别名/错字（长度 ≥ 2，避免「法」「制」这类单字乱替换）
        for ((k, v) in syn) {
            if (k.length >= 2 && q.contains(k) && k != q) {
                add(q.replace(k, v))
                if (q == k) add(v)
            }
        }
        // 3) 去后缀词根与「加后缀」互补：科举 ↔ 科举制
        val roots = LinkedHashSet<String>()
        for (s in out.toList()) {
            for (suf in SUFFIXES) {
                if (s.length > suf.length && s.endsWith(suf)) roots.add(s.removeSuffix(suf))
            }
        }
        roots.forEach { r ->
            if (r.length >= 2) {
                add(r)
                SUFFIXES.forEach { suf -> if (suf.length <= 3) add(r + suf) }
            }
        }
        // 4) 拉丁输入当作拼音键用；中文输入也补上拼音键
        for (s in out.toList()) {
            if (s.all { it in 'a'..'z' || it in '0'..'9' }) continue
            val py = pinyinKey(s)
            if (py.isNotEmpty()) add(py)
        }
        return out.toList()
    }

    /** 用预置的「字→首字母」表给自建条目等运行时文本算拼音键 */
    private val PINYIN_FIRST: Map<Char, Char> by lazy {
        // 覆盖人文词条高频字；未收录的字保留原字（不影响中文匹配）
        val groups = mapOf(
            'a' to "阿啊哀埃爱碍安案按暗岸昂敖奥澳",
            'b' to "八巴把百摆败班般颁版半邦帮包保报暴北备背被本比必毕闭辟边编变标表别兵并波播博伯不部布步",
            'c' to "才材采参残仓草策层查察产长常场朝尘陈成承城程驰赤充冲崇抽出初除楚处触传船创垂春纯词慈此次从存措错",
            'd' to "达大代带单担但党当刀导到道德得的地第典点电定东动都督独度端短断对多夺朵",
            'e' to "俄额恶恩儿而二",
            'f' to "发法伐反范方防访放非分份风封锋奉夫服福府父付复富负妇改",
            'g' to "改盖干甘感刚高革格个各给根更工公功共宫恭巩固古谷骨故顾固关观官管光广归规贵国果过",
            'h' to "海含汉好和合何河核红后胡湖虎户护化划华怀欢还环换皇黄回会婚混活火或获",
            'j' to "击机积基及级即几己记纪技济继家加嘉甲价坚间监减见建将江讲交骄教接阶结解界今金津近进禁京经精井警敬静境究九久就居局举据具决绝军君均",
            'k' to "开凯看康考科可克客空孔控口苦库宽况矿亏葵困扩",
            'l' to "拉来莱兰览劳老乐雷类离理里礼李力历立利例连联粮两量了列烈林临邻灵领令刘流留六龙隆卢鲁路露旅律绿论罗洛落",
            'm' to "马麦满慢毛矛贸没美门蒙盟猛弥米密棉免面苗民名明命摸模莫墨谋母木目幕慕",
            'n' to "拿纳乃南难内能尼年念宁牛农努女暖",
            'p' to "排派盘判庞培朋批皮匹平评凭普朴",
            'q' to "七期齐其奇骑启起气弃契千前钱强桥且亲侵秦青清轻倾情请庆穷秋求区曲取去全权劝缺却确群",
            'r' to "然燃让热人才认任日荣容柔如入若弱",
            's' to "三散桑色森沙山上少绍社设申身深甚生声胜绳省圣十石时识实使世市式事势试视收手守首受授书叔殊输熟署术束述数司私思斯四寺松宋送苏俗诉素速塑算随孙损所索",
            't' to "他台太泰谈坦汤唐堂讨特提题体天田条调贴铁停通同统痛投透突图土团推退托脱",
            'w' to "外完玩晚万汪王网望危威为唯维伟委卫未位文闻问无五武务物误悟",
            'x' to "西吸希息习席系细下夏先现县限线相想向象像消小晓孝协邪写谢新心信兴星行形性幸修须许序宣选学雪寻讯迅",
            'y' to "压牙亚言严研盐延沿演验央羊阳洋杨仰养样要也业叶一依夷宜移遗已以义议亦异役抑译易益意因音银引印英应迎影永用优尤由有右于予余鱼与语玉育预欲元原圆援远院约月越云运",
            'z' to "杂再在早造则择泽增曾战张章长招找照折哲者这真阵争征整正证政之支知织直执值职只指志制治质秩中终钟种众重舟周州洲朱诸逐主助注著专转庄壮追准桌资子自宗综总纵走足组祖最作坐"
        )
        val m = HashMap<Char, Char>()
        for ((k, chars) in groups) for (c in chars) if (c in '一'..'鿿') m[c] = k
        m
    }

    fun pinyinKey(text: String): String = buildString {
        for (c in normalize(text)) {
            if (c in 'a'..'z' || c in '0'..'9') append(c)
            else if (c in '一'..'鿿') append(PINYIN_FIRST[c] ?: c)
        }
    }

    /**
     * 多字段加权打分。title 权重最高，别名其次，拼音键支持首字母与全拼两位以上。
     * 返回 0 表示不匹配。
     */
    fun score(
        queryKeys: List<String>,
        title: String,
        aliases: List<String> = emptyList(),
        body: String = "",
        meta: String = "",
        py: String = "",
        pyFull: String = ""
    ): Int {
        if (queryKeys.isEmpty()) return 0
        val t = normalize(title)
        val b = normalize(body)
        val m = normalize(meta)
        val a = aliases.map { normalize(it) }
        val p = py.lowercase()
        val pf = pyFull.lowercase()
        var best = 0
        for (k in queryKeys) {
            if (k.isEmpty()) continue
            val latin = k.all { it in 'a'..'z' || it in '0'..'9' }
            var s = when {
                t == k -> 120
                t.contains(k) -> 90 + k.length * 2
                a.any { it == k } -> 80
                a.any { it.contains(k) } -> 62
                else -> 0
            }
            if (s == 0 && latin && k.length >= 2) {
                s = when {
                    p == k -> 85
                    p.startsWith(k) -> 72
                    p.contains(k) -> 58
                    pf.startsWith(k) -> 55
                    pf.contains(k) -> 44
                    else -> 0
                }
            }
            if (s == 0 && !latin) {
                s = when {
                    b.contains(k) -> 34
                    m.contains(k) -> 20
                    else -> 0
                }
            }
            if (s > best) best = s
        }
        return best
    }

    /** 统一检索：把任意来源的 Item 拉平后按相关度排序 */
    fun search(items: List<Item>, rawQuery: String): List<Hit> {
        val ks = keys(rawQuery)
        if (ks.isEmpty()) return items.map { Hit(it, 1) }
        return items.mapNotNull { itm ->
            val s = score(ks, itm.title, itm.aliases, itm.body, itm.meta, itm.py, itm.pyFull)
            if (s > 0) Hit(itm, s) else null
        }.sortedWith(compareByDescending<Hit> { it.score }.thenBy { it.item.title })
    }

    /** 零结果时的相近推荐：共同汉字数 + 拼音前缀 + 编辑距离 */
    fun suggest(items: List<Item>, rawQuery: String, limit: Int = 8): List<Item> {
        val q = normalize(rawQuery)
        if (q.isEmpty()) return emptyList()
        val qp = pinyinKey(q)
        fun sim(it: Item): Int {
            val t = normalize(it.title)
            var v = 0
            for (c in q) if (c in '一'..'鿿' && t.contains(c)) v += 12
            val tp = it.py.ifEmpty { pinyinKey(t) }
            if (qp.length >= 2 && tp.startsWith(qp.take(2))) v += 30
            if (qp.length >= 3 && tp.contains(qp.take(3))) v += 18
            if (t.isNotEmpty() && q.isNotEmpty()) {
                val d = editDistance(t.take(12), q.take(12))
                v += (12 - d).coerceAtLeast(0)
            }
            return v
        }
        return items.map { it to sim(it) }
            .filter { it.second > 0 }
            .sortedByDescending { it.second }
            .take(limit)
            .map { it.first }
    }

    private fun editDistance(a: String, b: String): Int {
        val dp = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            var prev = dp[0]; dp[0] = i
            for (j in 1..b.length) {
                val tmp = dp[j]
                dp[j] = minOf(dp[j] + 1, dp[j - 1] + 1, prev + if (a[i - 1] == b[j - 1]) 0 else 1)
                prev = tmp
            }
        }
        return dp[b.length]
    }

    /** 目录树：按学段筛选（ALL 册始终可见） */
    fun books(subject: HumSubject, stage: HumStage?): List<HumanitiesCatalog.Book> =
        HumanitiesCatalog.books.filter { it.subject == subject && (stage == null || it.stage == null || it.stage == stage) }
}
