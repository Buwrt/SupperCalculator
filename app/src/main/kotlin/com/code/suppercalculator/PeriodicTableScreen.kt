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
 * v2.6 元素周期表页。
 * 之前 App 里只有 1~92 号元素的**数据**，但没有能看见的表格界面，
 * 用户说「看不到元素周期表」属实。这里按周期分组渲染格子，点格子看中文详情。
 * 数据完全离线，来自内置 IUPAC 常规原子量表。
 */
@Composable
fun PeriodicTableScreen() {
    var query by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf<ElementInfo?>(AtomicData.all.first()) }
    // v2.6.4：每个元素的常见化合价都给明确值；用户还能把它改成自己想要的写法
    var customValence by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var valenceEditing by remember { mutableStateOf(false) }
    var valenceDraft by remember { mutableStateOf("") }

    val filtered = remember(query) { ElementMeta.search(query) }
    val groups = remember(query) {
        if (query.isBlank()) ElementMeta.periods
        else filtered.groupBy { ElementMeta.periodOf(it.number) }.toSortedMap().map { (k, v) -> k to v }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp)) {
        ScienceText("元素周期表", color = Brand, fontSize = 21.sp, fontWeight = FontWeight.Bold)
        ScienceText("内置 1~92 号元素（氢 ~ 铀），点任意格子查看中文名、原子量、类别与常见化合价；化合价可自行改写",
            color = InkSoft, fontSize = 12.sp, lineHeight = 18.sp,
            modifier = Modifier.padding(top = 5.dp, bottom = 12.dp))

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { ScienceText("搜符号 / 中文名 / 原子序数 / 类别（如 Fe、铁、26、卤素）", fontSize = 11.sp) },
            singleLine = true,
            textStyle = LocalTextStyle.current.copy(fontSize = 14.sp),
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Brand, unfocusedBorderColor = Hairline),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(10.dp))
        ScienceText(if (query.isBlank()) "共 ${AtomicData.all.size} 种元素 · 按周期排列" else "找到 ${filtered.size} 种元素",
            color = InkSoft, fontSize = 12.sp, modifier = Modifier.padding(bottom = 8.dp))

        // ===== 选中元素详情 =====
        val e = selected
        if (e != null) {
            Card(colors = CardDefaults.cardColors(containerColor = CardBg),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.background(Brand.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 14.dp, vertical = 10.dp)) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                ScienceText("${e.number}", color = Brand, fontSize = 10.sp)
                                ScienceText(e.symbol, color = Brand, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            ScienceText("${e.nameCn}  ${e.symbol}", color = Ink, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                            ScienceText("第 ${ElementMeta.periodOf(e.number)} 周期 · ${ElementMeta.categoryOf(e.number)}",
                                color = InkSoft, fontSize = 12.sp, modifier = Modifier.padding(top = 3.dp))
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    DetailRow("原子序数 Z", "${e.number}")
                    DetailRow("相对原子质量", "${e.weight}")
                    DetailRow("所属周期", "第 ${ElementMeta.periodOf(e.number)} 周期")
                    DetailRow("元素类别", ElementMeta.categoryOf(e.number))

                    // v2.6.4：默认值明确，不再使用占位文字；点「改」可以显示成任意写法
                    val shownValence = ElementMeta.displayValence(e.symbol, customValence)
                    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp),
                        verticalAlignment = Alignment.Top) {
                        ScienceText("常见化合价", color = InkSoft, fontSize = 12.sp,
                            modifier = Modifier.width(96.dp))
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                ScienceText(shownValence, color = Ink, fontSize = 12.sp,
                                    lineHeight = 18.sp, modifier = Modifier.weight(1f))
                                ScienceText(if (valenceEditing) "收起" else "改",
                                    color = Brand, fontSize = 11.sp, fontWeight = FontWeight.Bold,
                                    modifier = Modifier.clickable {
                                        if (!valenceEditing)
                                            valenceDraft = customValence[e.symbol]
                                                ?: ElementMeta.valenceOf(e.symbol)
                                        valenceEditing = !valenceEditing
                                    }.padding(horizontal = 6.dp, vertical = 2.dp))
                            }
                            if (customValence.containsKey(e.symbol)) {
                                ScienceText("当前为自定义值，点这里恢复内置值",
                                    color = Accent, fontSize = 10.sp,
                                    modifier = Modifier.clickable {
                                        customValence = customValence - e.symbol
                                        valenceEditing = false
                                    }.padding(top = 4.dp))
                            }
                            if (valenceEditing) {
                                OutlinedTextField(
                                    value = valenceDraft,
                                    onValueChange = {
                                        valenceDraft = it
                                        customValence = if (it.isBlank()) customValence - e.symbol
                                        else customValence + (e.symbol to it)
                                    },
                                    label = { ScienceText("想显示成什么就填什么，如 +2、+3 或 −4、+2、+4", fontSize = 10.sp) },
                                    singleLine = true,
                                    textStyle = LocalTextStyle.current.copy(fontSize = 13.sp),
                                    visualTransformation = ChemicalVisualTransformation,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }

        // ===== 按周期分组的格子 =====
        if (groups.isEmpty()) {
            ScienceText("没有匹配的元素，换个词试试", color = InkSoft, fontSize = 13.sp)
        }
        groups.forEach { (period, list) ->
            ScienceText("第 $period 周期 · ${list.size} 种", color = Brand, fontSize = 13.sp,
                fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp, bottom = 7.dp))
            list.chunked(6).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    row.forEach { el ->
                        val isSel = selected?.symbol == el.symbol
                        val tint = when (ElementMeta.categoryOf(el.number)) {
                            "稀有气体" -> Accent
                            "卤素" -> Accent
                            "碱金属", "碱土金属" -> Brand
                            else -> Ink
                        }
                        Column(
                            Modifier
                                .weight(1f)
                                .background(
                                    if (isSel) tint.copy(alpha = 0.20f) else PageBg,
                                    RoundedCornerShape(8.dp)
                                )
                                .clickable { selected = el; valenceEditing = false }
                                .padding(vertical = 7.dp, horizontal = 2.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            ScienceText("${el.number}", color = InkSoft, fontSize = 9.sp)
                            ScienceText(el.symbol, color = tint, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            ScienceText(el.nameCn, color = InkSoft, fontSize = 9.sp, maxLines = 1)
                        }
                    }
                    repeat(6 - row.size) { Spacer(Modifier.weight(1f)) }
                }
                Spacer(Modifier.height(4.dp))
            }
        }

        Spacer(Modifier.height(14.dp))
        ScienceText("说明：镧系（57~71）归入第 6 周期、锕系（89~92）归入第 7 周期；相对原子质量为 IUPAC 常规值。1~92 号元素的常见化合价全部给出明确数值，不再使用任何占位文字；在上方详情里点「改」还能改成你想要的写法（本次使用有效）。全部数据随 App 离线内置，不联网。",
            color = InkSoft, fontSize = 11.sp, lineHeight = 17.sp)
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        ScienceText(label, color = InkSoft, fontSize = 12.sp, modifier = Modifier.width(96.dp))
        ScienceText(value, color = Ink, fontSize = 12.sp, lineHeight = 18.sp, modifier = Modifier.weight(1f))
    }
}
