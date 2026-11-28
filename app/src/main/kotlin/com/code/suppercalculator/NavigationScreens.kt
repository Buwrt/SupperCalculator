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
        edgePadding = 16.dp,
        indicator = { positions ->
            TabRowDefaults.Indicator(
                modifier = Modifier.tabIndicatorOffset(positions[selected]),
                color = Brand,
                height = 2.dp
            )
        }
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
    val labels = listOf("基础计算", "函数绘图", "精确分数", "方程求解", "根式化简")
    Column(Modifier.fillMaxSize()) {
        SubTabs(labels, sub) { sub = it }
        HorizontalDivider(color = Hairline)
        when (sub) {
            0 -> BasicCalculatorScreen()
            1 -> PlotScreen()
            2 -> FractionScreen()
            3 -> EquationScreen()
            4 -> RadicalScreen()   // v2.1：原工程里写好了但从未挂到入口，这次补上
        }
    }
}

@Composable
fun MathSubjectScreen() = MathLabScreen()

@Composable
fun ChemSubjectScreen() {
    var sub by remember { mutableStateOf(0) }
    val labels = listOf("方程式配平", "定量计算")
    Column(Modifier.fillMaxSize()) {
        SubTabs(labels, sub) { sub = it }
        HorizontalDivider(color = Hairline)
        when (sub) {
            0 -> ChemistryScreen()
            1 -> ChemLabScreen()
        }
    }
}

@Composable
fun PhysSubjectScreen() = PhysicsLabScreen()
