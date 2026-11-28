package com.code.suppercalculator

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 配平页：
 * v2.6 把 "Ca(OH)2 + CO2 ==> CaCO3↓ + H2O" 这种糊成一团的洋红大字拆成结构化结果；
 * 但当时把 ↑↓ 完全挪进说明、式子本体不显示，用户反而问「↑↓ 这两个符号呢」。
 * v2.6.3 起：↑↓ 重新写回方程式本体，紧跟对应化学式，同时用独立卡片解释
 * 「谁标了、为什么另一个符号没出现」，兼顾教材写法与可读性。
 */
@Composable
fun ChemistryScreen(input: String, onInputChange: (String) -> Unit) {
    var outcome by remember { mutableStateOf<BalanceOutcome?>(null) }
    var guideOpen by remember { mutableStateOf(false) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        ScienceText("化学方程式配平", color = Brand, fontSize = 21.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(top = 8.dp, bottom = 5.dp))
        ScienceText("输入反应式，自动配平并用人话讲清楚每个符号",
            color = InkSoft, fontSize = 12.sp, modifier = Modifier.padding(bottom = 14.dp))

        OutlinedTextField(
            value = input,
            onValueChange = onInputChange,
            label = { ScienceText("输入方程式（如 C2H6 + O2 = CO2 + H2O）", fontSize = 12.sp) },
            textStyle = LocalTextStyle.current.copy(fontSize = 15.sp),
            // 输入 CO2 就直接看到 CO₂ 效果：底层仍是 ASCII 数字，光标不错位，
            // 也不依赖手机字体里有没有 Unicode 下标字形
            visualTransformation = ChemicalVisualTransformation,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Brand, unfocusedBorderColor = Hairline)
        )
        ScienceText(
            "小数字会自动显示为下标：输入 CO2 看到 CO₂、Ca(OH)2 看到 Ca(OH)₂；系数（如 2H2 前面的 2）保持正常大小。",
            color = InkSoft, fontSize = 11.sp, lineHeight = 16.sp,
            modifier = Modifier.fillMaxWidth().padding(top = 7.dp)
        )

        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { outcome = ChemBalancer.balanceDetailed(input) },
                modifier = Modifier.weight(2f).height(48.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Brand.copy(alpha = 0.18f))
            ) { ScienceText("配平并讲解", color = Brand, fontWeight = FontWeight.Bold, fontSize = 15.sp) }
            Button(
                onClick = { onInputChange(""); outcome = null },
                modifier = Modifier.weight(1f).height(48.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = PageBg)
            ) { ScienceText("清空", color = InkSoft, fontSize = 14.sp) }
        }

        Spacer(Modifier.height(14.dp))

        // ================= 结果区 =================
        val r = outcome
        if (r == null) {
            ResultCard {
                ScienceText("等待输入…", color = InkSoft, fontSize = 14.sp)
                ScienceText("想查常见反应，请切到上方「方程式查询」；想看元素，请切到「元素周期表」。",
                    color = InkSoft, fontSize = 12.sp, lineHeight = 18.sp,
                    modifier = Modifier.padding(top = 8.dp))
            }
        } else if (!r.ok) {
            ResultCard {
                ScienceText("没能配平", color = Accent, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                ScienceText(r.message, color = Ink, fontSize = 14.sp, lineHeight = 21.sp,
                    modifier = Modifier.padding(top = 8.dp))
                ScienceText("正确写法示例：C2H6 + O2 = CO2 + H2O；用 + 连接物质，用 = 或 → 分开两边，元素大小写要写对（Ca 不是 CA）。",
                    color = InkSoft, fontSize = 12.sp, lineHeight = 18.sp,
                    modifier = Modifier.padding(top = 10.dp))
            }
        } else {
            ResultCard {
                ScienceText("配平后的方程式", color = Brand, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(10.dp))
                Box(Modifier.fillMaxWidth().background(PageBg, RoundedCornerShape(10.dp)).padding(14.dp)) {
                    // v2.6.3：↑↓ 重新写回方程式本体，按教材写法紧跟在对应化学式后面。
                    // 统一走 ScienceText：系数正常大小、化学式数字下标、↑↓ 作为独立字符清晰显示，
                    // 不再像旧版那样把整串压成一团洋红大字。
                    ScienceText(
                        text = r.annotatedEquation,
                        color = Ink,
                        fontSize = 17.sp,
                        lineHeight = 28.sp,
                        fontWeight = FontWeight.Normal,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // v2.6.3：把「谁标了 ↑↓、为什么另一个符号没出现」单独讲清楚
                Spacer(Modifier.height(12.dp))
                ScienceText("气体与沉淀标注", color = Brand, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Box(Modifier.fillMaxWidth().background(PageBg, RoundedCornerShape(10.dp)).padding(12.dp)) {
                    Column {
                        ScienceText("↑ = 气体逸出　　↓ = 沉淀析出",
                            color = Ink, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        ScienceText("符号紧跟在对应化学式后面，只表示物质状态，不参与配平系数计算。",
                            color = InkSoft, fontSize = 11.sp, lineHeight = 16.sp,
                            modifier = Modifier.padding(top = 4.dp))
                        r.markDetails.forEach { m ->
                            Row(Modifier.fillMaxWidth().padding(top = 9.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                ScienceText(m.symbol,
                                    color = if (m.symbol == "↑") Brand else Accent,
                                    fontSize = 16.sp, fontWeight = FontWeight.Bold,
                                    modifier = Modifier.width(26.dp))
                                Column(Modifier.weight(1f)) {
                                    ScienceText("${m.nameCn}（${m.formula}）",
                                        color = Ink, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    ScienceText(m.reason, color = InkSoft, fontSize = 11.sp,
                                        lineHeight = 16.sp, modifier = Modifier.padding(top = 2.dp))
                                }
                            }
                        }
                        val hasUp = r.markDetails.any { it.symbol == "↑" }
                        val hasDown = r.markDetails.any { it.symbol == "↓" }
                        if (!hasUp) {
                            ScienceText(
                                "· 本题没出现 ↑：" + if (r.gasSuppressed)
                                    "反应物里已有气体，按化学书写规范，生成物里的气体不再重复标注。"
                                else "本题没有气体生成。",
                                color = InkSoft, fontSize = 11.sp, lineHeight = 17.sp,
                                modifier = Modifier.padding(top = 9.dp))
                        }
                        if (!hasDown) {
                            ScienceText("· 本题没出现 ↓：没有沉淀生成。例如 Ca(OH)2 + CO2 = CaCO3 + H2O 会标出 CaCO3↓。",
                                color = InkSoft, fontSize = 11.sp, lineHeight = 17.sp,
                                modifier = Modifier.padding(top = 6.dp))
                        }
                    }
                }
                // v2.6.1：把「两边原子总数相等」摊开成看得见的数字，学生不用自己数
                if (r.checks.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    ScienceText("原子守恒校验", color = Brand, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    ScienceText("反应物与生成物里，每种元素的原子个数必须一样多",
                        color = InkSoft, fontSize = 11.sp, lineHeight = 16.sp,
                        modifier = Modifier.padding(top = 3.dp, bottom = 7.dp))
                    Box(Modifier.fillMaxWidth().background(PageBg, RoundedCornerShape(10.dp)).padding(12.dp)) {
                        Column {
                            Row(Modifier.fillMaxWidth()) {
                                ScienceText("元素", color = InkSoft, fontSize = 11.sp, modifier = Modifier.weight(1.2f))
                                ScienceText("反应物 / 生成物", color = InkSoft, fontSize = 11.sp, modifier = Modifier.weight(1.4f))
                                ScienceText("守恒", color = InkSoft, fontSize = 11.sp, modifier = Modifier.width(34.dp))
                            }
                            r.checks.forEach { c ->
                                Row(Modifier.fillMaxWidth().padding(top = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                                    ScienceText("${c.symbol} ${c.nameCn}", color = Ink, fontSize = 12.sp, modifier = Modifier.weight(1.2f))
                                    ScienceText("${c.left} / ${c.right}", color = Ink, fontSize = 12.sp, modifier = Modifier.weight(1.4f))
                                    ScienceText(if (c.ok) "✓" else "✗",
                                        color = if (c.ok) Brand else Accent,
                                        fontSize = 13.sp, fontWeight = FontWeight.Bold,
                                        modifier = Modifier.width(34.dp))
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                ScienceText("中文说明", color = Brand, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                r.notes.forEach { n ->
                    ScienceText("· $n", color = Ink, fontSize = 12.sp, lineHeight = 19.sp,
                        modifier = Modifier.padding(top = 6.dp))
                }
                Spacer(Modifier.height(12.dp))
                ScienceText("物质对照（系数 × 中文名）", color = Brand, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                r.substances.forEach { s ->
                    ScienceText("· $s", color = InkSoft, fontSize = 12.sp, lineHeight = 18.sp,
                        modifier = Modifier.padding(top = 4.dp))
                }
                ScienceText("提示：方程式里紧跟化学式后面的 ↑↓ 是状态标注；把它们去掉不影响配平结果，只影响书写是否规范。",
                    color = InkSoft, fontSize = 11.sp, lineHeight = 17.sp,
                    modifier = Modifier.padding(top = 10.dp))
            }
        }

        // ================= 读法说明 =================
        Spacer(Modifier.height(12.dp))
        Card(
            colors = CardDefaults.cardColors(containerColor = CardBg),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(14.dp)) {
                Box(Modifier.fillMaxWidth().background(PageBg, RoundedCornerShape(10.dp))
                    .clickable { guideOpen = !guideOpen }.padding(12.dp)) {
                    ScienceText(if (guideOpen) "▾ 收起「怎么读化学方程式」" else "▸ 展开「怎么读化学方程式」",
                        color = Brand, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
                if (guideOpen) {
                    EquationLibrary.readingGuide.forEach { g ->
                        ScienceText("· $g", color = Ink, fontSize = 12.sp, lineHeight = 18.sp,
                            modifier = Modifier.padding(top = 7.dp))
                    }
                }
            }
        }
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
private fun ResultCard(content: @Composable ColumnScope.() -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = CardBg),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(16.dp), content = content)
    }
}
