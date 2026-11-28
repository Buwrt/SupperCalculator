package com.code.suppercalculator

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * v2.6 化学方程式查询页。
 * 之前化学 Tab 只有「配平 / 定量计算」，想查一个反应必须自己记得式子；
 * 这里提供离线反应库：中文名 / 俗称 / 化学式 / 类别搜索，一键带入配平。
 */
@Composable
fun EquationLibraryScreen(onUse: (String) -> Unit) {
    var query by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("全部") }
    var expandedId by remember { mutableStateOf<String?>(null) }

    val results = remember(query, category) { EquationLibrary.search(query, category) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp)) {
        ScienceText("化学方程式查询", color = Brand, fontSize = 21.sp, fontWeight = FontWeight.Bold)
        ScienceText("内置 ${EquationLibrary.all.size} 条中学常见反应，完全离线；可搜中文名、俗称、化学式或反应类型",
            color = InkSoft, fontSize = 12.sp, lineHeight = 18.sp,
            modifier = Modifier.padding(top = 5.dp, bottom = 12.dp))

        OutlinedTextField(
            visualTransformation = ChemicalVisualTransformation,
            value = query,
            onValueChange = { query = it },
            label = { ScienceText("例如：石灰石 / 中和 / CO2 / 制氧气 / 沉淀", fontSize = 12.sp) },
            singleLine = true,
            textStyle = LocalTextStyle.current.copy(fontSize = 14.sp),
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Brand, unfocusedBorderColor = Hairline),
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(10.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            EquationLibrary.categories.forEach { cat ->
                val on = cat == category
                Box(
                    Modifier
                        .background(
                            if (on) Brand.copy(alpha = 0.14f) else PageBg,
                            RoundedCornerShape(9.dp)
                        )
                        .clickable { category = cat }
                        .padding(horizontal = 11.dp, vertical = 7.dp)
                ) {
                    ScienceText(cat, color = if (on) Brand else InkSoft, fontSize = 12.sp,
                        fontWeight = if (on) FontWeight.Bold else FontWeight.Normal)
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        ScienceText("找到 ${results.size} 条反应" + if (query.isNotBlank()) " · 关键词「${query.trim()}」" else "",
            color = InkSoft, fontSize = 12.sp, modifier = Modifier.padding(bottom = 8.dp))

        if (results.isEmpty()) {
            Card(colors = CardDefaults.cardColors(containerColor = CardBg),
                shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    ScienceText("没有匹配的反应", color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    ScienceText("换个词试试，例如「燃烧」「制氧气」「石灰水」「中和」「沉淀」；也可以切到「全部」类别。",
                        color = InkSoft, fontSize = 12.sp, lineHeight = 18.sp,
                        modifier = Modifier.padding(top = 8.dp))
                }
            }
        }

        results.forEach { e ->
            val open = expandedId == e.id
            Card(
                colors = CardDefaults.cardColors(containerColor = CardBg),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp)
            ) {
                Column(Modifier.padding(14.dp)) {
                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        ScienceText(e.name, color = Ink, fontSize = 15.sp, fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f))
                        Box(Modifier.background(Brand.copy(alpha = 0.10f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 7.dp, vertical = 3.dp)) {
                            ScienceText(e.category, color = Brand, fontSize = 10.sp)
                        }
                    }
                    Spacer(Modifier.height(9.dp))
                    Box(Modifier.fillMaxWidth().background(PageBg, RoundedCornerShape(10.dp)).padding(12.dp)) {
                        ScienceText(e.balanced, color = Ink, fontSize = 15.sp, lineHeight = 22.sp)
                    }
                    Spacer(Modifier.height(8.dp))
                    ScienceText("条件：${e.condition}", color = InkSoft, fontSize = 11.sp, lineHeight = 17.sp)
                    if (open) {
                        ScienceText("现象与说明：${e.phenomenon}", color = Ink, fontSize = 12.sp, lineHeight = 18.sp,
                            modifier = Modifier.padding(top = 6.dp))
                        ScienceText("未配平写法：${e.raw}", color = InkSoft, fontSize = 11.sp,
                            modifier = Modifier.padding(top = 5.dp))
                        ScienceText("检索词：${e.keywords.joinToString("、")}", color = InkSoft, fontSize = 11.sp,
                            lineHeight = 17.sp, modifier = Modifier.padding(top = 5.dp))
                    }
                    Spacer(Modifier.height(9.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onUse(e.raw) },
                            colors = ButtonDefaults.buttonColors(containerColor = Brand.copy(alpha = 0.14f)),
                            shape = RoundedCornerShape(9.dp), modifier = Modifier.weight(1f)
                        ) { ScienceText("带入配平", color = Brand, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                        Button(
                            onClick = { expandedId = if (open) null else e.id },
                            colors = ButtonDefaults.buttonColors(containerColor = PageBg),
                            shape = RoundedCornerShape(9.dp), modifier = Modifier.weight(1f)
                        ) { ScienceText(if (open) "收起说明" else "展开说明", color = InkSoft, fontSize = 12.sp) }
                    }
                }
            }
        }
        Spacer(Modifier.height(20.dp))
    }
}
