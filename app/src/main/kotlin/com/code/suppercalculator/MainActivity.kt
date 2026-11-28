package com.code.suppercalculator

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// ================= 全局赛博朋克配色 =================
val BgDark = Color(0xFF0F111A)
val NeonCyan = Color(0xFF00E5FF)
val NeonPink = Color(0xFFFF007F)
val GridGray = Color(0xFF2A2D3A)
val TextPrimary = Color(0xFFE2E8F0)
val SurfaceDark = Color(0xFF1E2233)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(background = BgDark, surface = SurfaceDark, primary = NeonCyan)) {
                Box(Modifier.windowInsetsPadding(WindowInsets.safeDrawing)) {
                    MainScreen()
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen() {
    var selectedTab by remember { mutableStateOf(0) }

    // 控制弹窗和“关于”对话框
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize()) {
        Scaffold(
            bottomBar = {
                NavigationBar(containerColor = SurfaceDark) {
                    TabItem("计算", selectedTab == 0) { selectedTab = 0 }
                    TabItem("绘图", selectedTab == 1) { selectedTab = 1 }
                    TabItem("分数", selectedTab == 2) { selectedTab = 2 }
                    TabItem("方程", selectedTab == 3) { selectedTab = 3 }
                    TabItem("化学", selectedTab == 4) { selectedTab = 4 }
                    // v2.0：三学科实验室入口，内部用 TabRow 切换 数学 / 化学 / 物理
                    TabItem("实验室", selectedTab == 5) { selectedTab = 5 }
                }
            }
        ) { paddingValues ->
            Box(Modifier.padding(paddingValues).fillMaxSize().background(BgDark)) {
                when (selectedTab) {
                    0 -> BasicCalculatorScreen()
                    1 -> PlotScreen()
                    2 -> FractionScreen()
                    3 -> EquationScreen()
                    4 -> ChemistryScreen()
                    5 -> SubjectHubScreen()
                }
            }
        }

        // 🎯 右上角悬浮的“隐形”齿轮
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .padding(top = 16.dp, end = 16.dp)
                .size(40.dp)
                .clickable { showSettingsSheet = true },
            contentAlignment = Alignment.Center
        ) {
            Text("⚙", color = NeonCyan.copy(alpha = 0.5f), fontSize = 24.sp)
        }
    }

    // ================= 底部设置弹窗 =================
    if (showSettingsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showSettingsSheet = false },
            containerColor = SurfaceDark,
            scrimColor = Color.Black.copy(alpha = 0.6f)
        ) {
            Column(Modifier.fillMaxWidth().padding(24.dp)) {
                Text("SETTINGS", color = NeonCyan, fontFamily = FontFamily.Monospace, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(24.dp))

                // 1. 角度制 / 弧度制 切换
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("三角函数模式", color = TextPrimary, fontFamily = FontFamily.Monospace)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        // DEG 按钮
                        Box(
                            Modifier.background(if (GlobalSettings.isDEG) NeonPink.copy(alpha = 0.3f) else SurfaceDark, RoundedCornerShape(8.dp))
                                .clickable { GlobalSettings.isDEG = true; showSettingsSheet = false }
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                        ) { Text("DEG", color = if (GlobalSettings.isDEG) NeonPink else TextPrimary) }

                        // RAD 按钮
                        Box(
                            Modifier.background(if (!GlobalSettings.isDEG) NeonCyan.copy(alpha = 0.3f) else SurfaceDark, RoundedCornerShape(8.dp))
                                .clickable { GlobalSettings.isDEG = false; showSettingsSheet = false }
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                        ) { Text("RAD", color = if (!GlobalSettings.isDEG) NeonCyan else TextPrimary) }
                    }
                }

                Divider(modifier = Modifier.padding(vertical = 16.dp), color = GridGray)

                // 2. 关于与开源
                Text(
                    "关于与开源声明",
                    color = TextPrimary,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.clickable {
                        showSettingsSheet = false
                        showAboutDialog = true
                    }.padding(vertical = 8.dp)
                )

                Spacer(Modifier.height(40.dp))
            }
        }
    }

    // ================= 开源声明对话框 =================
    if (showAboutDialog) {
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            containerColor = SurfaceDark,
            title = { Text("SuperCalculator v2.0", color = NeonCyan, fontFamily = FontFamily.Monospace) },
            text = {
                Text(
                    "纯本地算力、完全离线，不申请任何网络或敏感权限。\n\n" +
                    "原有：表达式解析、无限画布绘图、精确分数、方程求解、化学配平。\n\n" +
                    "v2.0 新增「数理化实验室」：\n" +
                    "数学 · 复数 / 矩阵 / 微积分 / 数论 / 统计回归\n" +
                    "化学 · 离线周期表 / 定量 / 限量试剂 / 溶液 pH / 氧化数\n" +
                    "物理 · 24 个可反解公式 / 单位换算 / 常量表\n\n" +
                    "基于 GPL-3.0 开源协议。",
                    color = TextPrimary,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 14.sp
                )
            },
            confirmButton = {
                TextButton(onClick = { showAboutDialog = false }) {
                    Text("确认", color = NeonCyan)
                }
            }
        )
    }
}

@Composable
fun RowScope.TabItem(label: String, isSelected: Boolean, onClick: () -> Unit) {
    NavigationBarItem(
        selected = isSelected, onClick = onClick,
        icon = { Text(if(isSelected) "★" else "☆", color = if(isSelected) NeonCyan else TextPrimary.copy(alpha = 0.5f)) },
        label = { Text(label, fontFamily = FontFamily.Monospace, color = if(isSelected) NeonCyan else TextPrimary.copy(alpha = 0.5f)) },
        colors = NavigationBarItemDefaults.colors(indicatorColor = NeonCyan.copy(alpha = 0.2f))
    )
}
