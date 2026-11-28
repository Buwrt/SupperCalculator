package com.code.suppercalculator

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * v2.1 导航：底部 4 个 Tab（首页 / 数学 / 化学 / 物理）。
 * 首页用二级 Tab 收纳原来的基础工具，化学再分「配平」与「定量计算」，
 * 避免 6 个标签挤在手机窄屏上。
 */

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SubTabs(labels: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    ScrollableTabRow(
        selectedTabIndex = selected,
        containerColor = CardBg,
        contentColor = Brand,
        edgePadding = 16.dp
    ) {
        labels.forEachIndexed { i, label ->
            Tab(
                selected = selected == i,
                onClick = { onSelect(i) },
                text = {
                    Text(
                        label,
                        fontSize = 14.sp,
                        fontWeight = if (selected == i) FontWeight.Bold else FontWeight.Normal,
                        color = if (selected == i) Brand else InkSoft
                    )
                }
            )
        }
    }
}

@Composable
fun HomeScreen() {
    var sub by remember { mutableStateOf(0) }
    // v2.2：综合解题台放首位并设为默认，把原来按学科切开的能力串成一条解题链
    val labels = listOf("综合解题", "基础计算", "函数绘图", "精确分数", "方程求解", "根式化简")
    Column(Modifier.fillMaxSize()) {
        SubTabs(labels, sub) { sub = it }
        HorizontalDivider(color = Hairline)
        when (sub) {
            0 -> WorkbenchScreen()
            1 -> BasicCalculatorScreen()
            2 -> PlotScreen()
            3 -> FractionScreen()
            4 -> EquationScreen()
            5 -> RadicalScreen()   // v2.1：原工程里写好了但从未挂到入口，这次补上
        }
    }
}

@Composable
fun MathSubjectScreen() = MathLabScreen()

@Composable
fun ChemSubjectScreen() {
    var sub by remember { mutableStateOf(0) }
    // v2.6：配平输入框提升到这一层，方程式查询点「带入配平」后能自动切回并带上式子
    var chemInput by remember { mutableStateOf("Ca(OH)2 + CO2 = CaCO3 + H2O") }
    val labels = listOf("方程式配平", "定量计算", "方程式查询", "元素周期表")
    Column(Modifier.fillMaxSize()) {
        SubTabs(labels, sub) { sub = it }
        HorizontalDivider(color = Hairline)
        when (sub) {
            0 -> ChemistryScreen(chemInput) { chemInput = it }
            1 -> ChemLabScreen()
            2 -> EquationLibraryScreen(onUse = { raw ->
                chemInput = raw
                sub = 0          // 带入后直接回到配平页，用户不用再自己切
            })
            3 -> PeriodicTableScreen()
        }
    }
}

@Composable
fun PhysSubjectScreen() = PhysicsLabScreen()
