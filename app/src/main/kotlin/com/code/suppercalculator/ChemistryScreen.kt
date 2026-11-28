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
 * v2.6 配平页：
 * 旧版把 "Ca(OH)2 + CO2 ==> CaCO3↓ + H2O" 整串用 22sp 洋红粗体渲染，
 * 系数被压成下标、↓ 插在式子中间、==> 像乱码，用户看不懂。
 * 现在改成「结构化方程式 + 中文说明 + 物质对照」，箭头统一 →，↑↓ 只在说明里出现。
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
                    // 统一走 ScienceText：化学式里的数字自动下标，系数保持正常大小；
                    // 不再依赖系统是否带 Unicode 下标字形，也不再出现 ==> 或插进式子的 ↓
                    ScienceText(
                        text = r.equation,
                        color = Ink,
                        fontSize = 17.sp,
                        lineHeight = 28.sp,
                        fontWeight = FontWeight.Normal,
                        modifier = Modifier.fillMaxWidth()
                    )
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
                ScienceText("提示：↑ 表示气体、↓ 表示沉淀，只作标注，不写进方程式本体，也不参与配平。",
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
