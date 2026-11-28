package com.code.suppercalculator

/**
 * v2.6 常见化学方程式库（完全离线，随 App 内置）。
 *
 * 用户反馈「化学这一页不能查找化学方程式」：之前只有配平和定量两个工具，
 * 想查一个反应必须自己记得式子。这里按中学常见反应建库，支持中文名、
 * 俗称、化学式、反应类别搜索，并且可以一键带入「方程式配平」。
 *
 * raw     = 未配平式子，只含化学式与 + / =，可直接交给 ChemBalancer
 * balanced= 已配平的可读式，供查询页直接阅读（↑↓ 只在说明里出现）
 */
data class EquationEntry(
    val id: String,
    val name: String,
    val category: String,
    val raw: String,
    val balanced: String,
    val condition: String,
    val phenomenon: String,
    val keywords: List<String>
)

object EquationLibrary {

    val categories = listOf("全部", "化合反应", "分解反应", "置换反应", "复分解反应", "燃烧与氧化", "中和反应", "气体与沉淀", "其他")

    val all: List<EquationEntry> = listOf(
        EquationEntry("c_o2", "碳在氧气中燃烧", "燃烧与氧化",
            "C + O2 = CO2", "C + O2 → CO2", "点燃",
            "发出白光，生成能使澄清石灰水变浑浊的气体。",
            listOf("碳", "氧气", "二氧化碳", "燃烧", "C", "O2", "CO2")),
        EquationEntry("h2_o2", "氢气燃烧", "燃烧与氧化",
            "H2 + O2 = H2O", "2H2 + O2 → 2H2O", "点燃",
            "淡蓝色火焰，罩在火焰上方的干冷烧杯内壁出现水珠。",
            listOf("氢气", "燃烧", "水", "H2", "O2", "H2O")),
        EquationEntry("co_o2", "一氧化碳燃烧", "燃烧与氧化",
            "CO + O2 = CO2", "2CO + O2 → 2CO2", "点燃",
            "蓝色火焰；CO 有毒，是煤气中毒的主要成分。",
            listOf("一氧化碳", "燃烧", "煤气", "CO", "CO2")),
        EquationEntry("s_o2", "硫在氧气中燃烧", "燃烧与氧化",
            "S + O2 = SO2", "S + O2 → SO2", "点燃",
            "明亮的蓝紫色火焰，生成有刺激性气味的气体。",
            listOf("硫", "二氧化硫", "S", "SO2", "燃烧")),
        EquationEntry("p_o2", "红磷燃烧", "燃烧与氧化",
            "P + O2 = P2O5", "4P + 5O2 → 2P2O5", "点燃",
            "产生大量白烟，常用于测定空气中氧气含量。",
            listOf("磷", "五氧化二磷", "白烟", "P", "P2O5")),
        EquationEntry("ch4_burn", "甲烷燃烧", "燃烧与氧化",
            "CH4 + O2 = CO2 + H2O", "CH4 + 2O2 → CO2 + 2H2O", "点燃",
            "天然气的主要成分，火焰呈明亮的蓝色。",
            listOf("甲烷", "天然气", "燃烧", "CH4", "CO2", "H2O")),
        EquationEntry("c2h6_burn", "乙烷燃烧", "燃烧与氧化",
            "C2H6 + O2 = CO2 + H2O", "2C2H6 + 7O2 → 4CO2 + 6H2O", "点燃",
            "烷烃完全燃烧的通式：CxHy + (x + y/4)O2 → xCO2 + (y/2)H2O。",
            listOf("乙烷", "烷烃", "燃烧", "C2H6", "CO2")),
        EquationEntry("ethanol_burn", "乙醇燃烧", "燃烧与氧化",
            "C2H5OH + O2 = CO2 + H2O", "C2H5OH + 3O2 → 2CO2 + 3H2O", "点燃",
            "酒精燃烧，放热明显，产物是二氧化碳和水。",
            listOf("乙醇", "酒精", "燃烧", "C2H5OH")),
        EquationEntry("al_o2", "铝与氧气反应", "化合反应",
            "Al + O2 = Al2O3", "4Al + 3O2 → 2Al2O3", "常温 / 点燃",
            "铝表面生成致密氧化膜，因此铝制品耐腐蚀。",
            listOf("铝", "氧化铝", "氧化膜", "Al", "Al2O3")),
        EquationEntry("fe_o2", "铁在氧气中燃烧", "化合反应",
            "Fe + O2 = Fe3O4", "3Fe + 2O2 → Fe3O4", "点燃",
            "火星四射，生成黑色固体四氧化三铁。",
            listOf("铁", "四氧化三铁", "Fe", "Fe3O4", "燃烧")),
        EquationEntry("cao_h2o", "生石灰与水", "化合反应",
            "CaO + H2O = Ca(OH)2", "CaO + H2O → Ca(OH)2", "常温，放热",
            "放出大量热，生成熟石灰，常用作干燥剂与建筑材料。",
            listOf("生石灰", "熟石灰", "氢氧化钙", "CaO", "Ca(OH)2", "放热")),
        EquationEntry("co2_h2o", "二氧化碳溶于水", "化合反应",
            "CO2 + H2O = H2CO3", "CO2 + H2O → H2CO3", "常温",
            "生成的碳酸能使紫色石蕊试液变红，碳酸不稳定易分解。",
            listOf("二氧化碳", "碳酸", "石蕊", "CO2", "H2CO3")),
        EquationEntry("h2o2_dec", "过氧化氢分解制氧气", "分解反应",
            "H2O2 = H2O + O2", "2H2O2 → 2H2O + O2", "MnO2 催化",
            "实验室制氧气常用方法，产生大量气泡。",
            listOf("过氧化氢", "双氧水", "制氧气", "催化剂", "H2O2", "MnO2")),
        EquationEntry("kclo3_dec", "氯酸钾分解制氧气", "分解反应",
            "KClO3 = KCl + O2", "2KClO3 → 2KCl + 3O2", "加热，MnO2 催化",
            "固体加热制氧气，二氧化锰作催化剂。",
            listOf("氯酸钾", "制氧气", "KClO3", "KCl", "催化剂")),
        EquationEntry("kmno4_dec", "高锰酸钾受热分解", "分解反应",
            "KMnO4 = K2MnO4 + MnO2 + O2", "2KMnO4 → K2MnO4 + MnO2 + O2", "加热",
            "紫黑色固体变黑，试管口要塞一团棉花。",
            listOf("高锰酸钾", "制氧气", "KMnO4", "K2MnO4")),
        EquationEntry("caco3_dec", "石灰石高温分解", "分解反应",
            "CaCO3 = CaO + CO2", "CaCO3 → CaO + CO2", "高温煅烧",
            "工业制生石灰与二氧化碳，石灰石、大理石的主要成分都是 CaCO3。",
            listOf("石灰石", "大理石", "碳酸钙", "煅烧", "CaCO3", "CaO", "CO2")),
        EquationEntry("h2o_elec", "电解水", "分解反应",
            "H2O = H2 + O2", "2H2O → 2H2 + O2", "通电",
            "正极产生氧气、负极产生氢气，体积比约 1:2。",
            listOf("电解水", "氢气", "氧气", "H2O", "H2", "O2")),
        EquationEntry("nahco3_dec", "小苏打受热分解", "分解反应",
            "NaHCO3 = Na2CO3 + H2O + CO2", "2NaHCO3 → Na2CO3 + H2O + CO2", "加热",
            "碳酸氢钠（小苏打）做膨松剂的原理。",
            listOf("小苏打", "碳酸氢钠", "膨松剂", "NaHCO3", "Na2CO3")),
        EquationEntry("fe_cuso4", "铁钉放入硫酸铜溶液", "置换反应",
            "Fe + CuSO4 = FeSO4 + Cu", "Fe + CuSO4 → FeSO4 + Cu", "常温",
            "铁钉表面覆盖红色铜，蓝色溶液逐渐变浅绿色（湿法炼铜）。",
            listOf("铁", "硫酸铜", "湿法炼铜", "置换", "Fe", "CuSO4", "Cu")),
        EquationEntry("zn_cuso4", "锌与硫酸铜溶液", "置换反应",
            "Zn + CuSO4 = ZnSO4 + Cu", "Zn + CuSO4 → ZnSO4 + Cu", "常温",
            "锌表面析出红色固体，溶液蓝色褪去。",
            listOf("锌", "硫酸铜", "置换", "Zn", "CuSO4")),
        EquationEntry("zn_h2so4", "锌与稀硫酸制氢气", "置换反应",
            "Zn + H2SO4 = ZnSO4 + H2", "Zn + H2SO4 → ZnSO4 + H2", "常温",
            "实验室制氢气常用反应，产生无色气泡。",
            listOf("锌", "稀硫酸", "制氢气", "Zn", "H2SO4", "H2")),
        EquationEntry("mg_hcl", "镁与盐酸反应", "置换反应",
            "Mg + HCl = MgCl2 + H2", "Mg + 2HCl → MgCl2 + H2", "常温，放热",
            "反应剧烈，产生大量气泡，试管外壁发热。",
            listOf("镁", "盐酸", "制氢气", "Mg", "HCl", "MgCl2")),
        EquationEntry("h2_cuo", "氢气还原氧化铜", "置换反应",
            "H2 + CuO = Cu + H2O", "H2 + CuO → Cu + H2O", "加热",
            "黑色粉末变红，试管口有水珠；实验前要先通氢气排尽空气。",
            listOf("氢气", "氧化铜", "还原", "CuO", "Cu", "H2O")),
        EquationEntry("c_cuo", "碳还原氧化铜", "置换反应",
            "C + CuO = Cu + CO2", "C + 2CuO → 2Cu + CO2", "高温",
            "黑色粉末中出现红色固体，生成的气体使石灰水变浑浊。",
            listOf("碳", "氧化铜", "还原", "C", "CuO", "CO2")),
        EquationEntry("co_fe2o3", "一氧化碳还原氧化铁", "置换反应",
            "CO + Fe2O3 = Fe + CO2", "3CO + Fe2O3 → 2Fe + 3CO2", "高温",
            "炼铁高炉的主要反应，红棕色粉末变黑。",
            listOf("炼铁", "一氧化碳", "氧化铁", "高炉", "CO", "Fe2O3", "Fe")),
        EquationEntry("naoh_hcl", "氢氧化钠与盐酸中和", "中和反应",
            "NaOH + HCl = NaCl + H2O", "NaOH + HCl → NaCl + H2O", "常温，放热",
            "典型酸碱中和，无明显现象，需用酚酞等指示剂判断终点。",
            listOf("中和", "氢氧化钠", "盐酸", "氯化钠", "NaOH", "HCl", "NaCl")),
        EquationEntry("caoh2_hcl", "熟石灰与盐酸中和", "中和反应",
            "Ca(OH)2 + HCl = CaCl2 + H2O", "Ca(OH)2 + 2HCl → CaCl2 + 2H2O", "常温",
            "农业上用熟石灰改良酸性土壤也是中和原理。",
            listOf("中和", "熟石灰", "盐酸", "改良酸性土壤", "Ca(OH)2", "CaCl2")),
        EquationEntry("limewater_co2", "澄清石灰水变浑浊", "气体与沉淀",
            "Ca(OH)2 + CO2 = CaCO3 + H2O", "Ca(OH)2 + CO2 → CaCO3↓ + H2O", "常温",
            "检验二氧化碳的经典反应；CaCO3 是白色沉淀，用 ↓ 表示。继续通入过量 CO2 沉淀会溶解。",
            listOf("石灰水", "澄清石灰水", "检验二氧化碳", "碳酸钙", "沉淀", "Ca(OH)2", "CO2", "CaCO3")),
        EquationEntry("na2co3_hcl", "碳酸钠与盐酸", "复分解反应",
            "Na2CO3 + HCl = NaCl + H2O + CO2", "Na2CO3 + 2HCl → 2NaCl + H2O + CO2↑", "常温",
            "产生大量气泡；纯碱与酸反应是泡沫灭火器的旧原理。",
            listOf("纯碱", "碳酸钠", "盐酸", "气泡", "Na2CO3", "HCl", "CO2")),
        EquationEntry("caco3_hcl", "石灰石与稀盐酸制二氧化碳", "气体与沉淀",
            "CaCO3 + HCl = CaCl2 + H2O + CO2", "CaCO3 + 2HCl → CaCl2 + H2O + CO2↑", "常温",
            "实验室制 CO2；不能用硫酸，因为会生成微溶 CaSO4 覆盖表面。",
            listOf("石灰石", "大理石", "制二氧化碳", "稀盐酸", "CaCO3", "HCl", "CaCl2")),
        EquationEntry("agno3_nacl", "硝酸银与氯化钠", "气体与沉淀",
            "AgNO3 + NaCl = AgCl + NaNO3", "AgNO3 + NaCl → AgCl↓ + NaNO3", "常温",
            "生成不溶于稀硝酸的白色 AgCl 沉淀，用于检验氯离子。",
            listOf("硝酸银", "氯化钠", "氯化银", "白色沉淀", "检验氯离子", "AgNO3", "AgCl")),
        EquationEntry("bacl2_na2so4", "氯化钡与硫酸钠", "气体与沉淀",
            "BaCl2 + Na2SO4 = BaSO4 + NaCl", "BaCl2 + Na2SO4 → BaSO4↓ + 2NaCl", "常温",
            "生成不溶于稀硝酸的白色 BaSO4 沉淀，用于检验硫酸根。",
            listOf("氯化钡", "硫酸钠", "硫酸钡", "检验硫酸根", "BaCl2", "BaSO4")),
        EquationEntry("cuso4_naoh", "硫酸铜与氢氧化钠", "气体与沉淀",
            "CuSO4 + NaOH = Cu(OH)2 + Na2SO4", "CuSO4 + 2NaOH → Cu(OH)2↓ + Na2SO4", "常温",
            "生成蓝色絮状氢氧化铜沉淀。",
            listOf("硫酸铜", "氢氧化钠", "氢氧化铜", "蓝色沉淀", "CuSO4", "Cu(OH)2")),
        EquationEntry("fecl3_naoh", "氯化铁与氢氧化钠", "气体与沉淀",
            "FeCl3 + NaOH = Fe(OH)3 + NaCl", "FeCl3 + 3NaOH → Fe(OH)3↓ + 3NaCl", "常温",
            "生成红褐色氢氧化铁沉淀。",
            listOf("氯化铁", "氢氧化钠", "氢氧化铁", "红褐色沉淀", "FeCl3", "Fe(OH)3")),
        EquationEntry("fe2o3_hcl", "铁锈与盐酸", "复分解反应",
            "Fe2O3 + HCl = FeCl3 + H2O", "Fe2O3 + 6HCl → 2FeCl3 + 3H2O", "常温",
            "铁锈逐渐溶解，溶液变黄色；常用于除锈。",
            listOf("铁锈", "除锈", "氧化铁", "盐酸", "Fe2O3", "FeCl3")),
        EquationEntry("cuo_h2so4", "氧化铜与稀硫酸", "复分解反应",
            "CuO + H2SO4 = CuSO4 + H2O", "CuO + H2SO4 → CuSO4 + H2O", "常温 / 微热",
            "黑色粉末溶解，得到蓝色硫酸铜溶液。",
            listOf("氧化铜", "硫酸", "硫酸铜", "CuO", "H2SO4", "CuSO4")),
        EquationEntry("nh3_o2", "氨的催化氧化", "其他",
            "NH3 + O2 = NO + H2O", "4NH3 + 5O2 → 4NO + 6H2O", "催化剂，加热",
            "工业制硝酸的第一步（奥斯特瓦尔德法）。",
            listOf("氨气", "催化氧化", "制硝酸", "NH3", "NO")),
        EquationEntry("n2_h2", "合成氨", "其他",
            "N2 + H2 = NH3", "N2 + 3H2 → 2NH3", "高温、高压、催化剂",
            "哈伯法；这是可逆反应，工业上用 ⇌ 表示。",
            listOf("合成氨", "哈伯法", "氮气", "氢气", "N2", "H2", "NH3")),
        EquationEntry("so2_o2", "二氧化硫催化氧化", "其他",
            "SO2 + O2 = SO3", "2SO2 + O2 → 2SO3", "催化剂，加热",
            "接触法制硫酸的关键步骤。",
            listOf("二氧化硫", "三氧化硫", "制硫酸", "SO2", "SO3")),
        EquationEntry("na_h2o", "钠与水反应", "置换反应",
            "Na + H2O = NaOH + H2", "2Na + 2H2O → 2NaOH + H2↑", "常温，剧烈",
            "钠浮在水面熔成小球、四处游动并发出嘶嘶声，滴酚酞变红。",
            listOf("钠", "水", "氢氧化钠", "Na", "NaOH", "H2")),
        EquationEntry("cl2_naoh", "氯气与氢氧化钠", "其他",
            "Cl2 + NaOH = NaCl + NaClO + H2O", "Cl2 + 2NaOH → NaCl + NaClO + H2O", "常温",
            "制漂白液；氯气有毒，尾气要用碱液吸收。",
            listOf("氯气", "漂白液", "次氯酸钠", "Cl2", "NaOH", "NaClO")),
        EquationEntry("cu_agno3", "铜与硝酸银溶液", "置换反应",
            "Cu + AgNO3 = Cu(NO3)2 + Ag", "Cu + 2AgNO3 → Cu(NO3)2 + 2Ag", "常温",
            "铜丝表面析出银白色晶体，溶液由无色变蓝。",
            listOf("铜", "硝酸银", "置换", "Cu", "AgNO3", "Ag")),
        EquationEntry("caco3_co2", "碳酸钙溶于含 CO2 的水", "其他",
            "CaCO3 + CO2 + H2O = Ca(HCO3)2", "CaCO3 + CO2 + H2O → Ca(HCO3)2", "常温",
            "溶洞形成与硬水相关的反应；碳酸氢钙可溶，受热又分解出 CaCO3。",
            listOf("溶洞", "硬水", "碳酸氢钙", "CaCO3", "Ca(HCO3)2"))
    )

    /**
     * 支持中文名 / 俗称 / 化学式 / 类别搜索。
     * 多个词用空格分隔，取「全部命中」（AND），避免「石灰」误命中一大堆。
     */
    fun search(query: String, category: String = "全部"): List<EquationEntry> {
        val q = query.trim().lowercase()
        val terms = if (q.isEmpty()) emptyList() else q.split(Regex("""\s+""")).filter { it.isNotEmpty() }
        return all.filter { e ->
            (category == "全部" || e.category == category) &&
                terms.all { term ->
                    e.name.lowercase().contains(term) ||
                        e.category.lowercase().contains(term) ||
                        e.raw.lowercase().contains(term) ||
                        e.balanced.lowercase().contains(term) ||
                        e.condition.lowercase().contains(term) ||
                        e.phenomenon.lowercase().contains(term) ||
                        e.keywords.any { k -> k.lowercase().contains(term) }
                }
        }
    }

    /** 给「怎么读化学方程式」用的说明，避免用户只看到一串符号 */
    val readingGuide = listOf(
        "箭头左边是反应物，右边是生成物；「+」表示「和」，「→」表示「生成」。",
        "化学式前面的数字叫系数，表示微粒个数比（如 2H2 表示 2 个氢分子），系数为 1 时省略不写。",
        "元素符号右下角的小数字是原子个数，如 CO2 表示 1 个碳原子和 2 个氧原子，不能改动。",
        "↑ 表示生成气体，↓ 表示生成沉淀，写在对应化学式的后面；这两个符号只作状态标注，不参与配平。",
        "点燃、加热、催化剂等反应条件写在箭头附近，本库在每条反应的「条件」栏里用文字给出。",
        "配平的原则是等号两边每种元素的原子总数相等，只改系数、不改下标。"
    )
}
