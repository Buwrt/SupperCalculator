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

// ================= v2.1 清爽浅色卡片配色 =================
// 浅灰白底 + 白色圆角卡片 + 青蓝主色 + 洋红点缀，正常字体、加大留白。
val PageBg = Color(0xFFF3F6FA)        // 页面底色
val CardBg = Color(0xFFFFFFFF)        // 卡片/面板
val Brand = Color(0xFF0E7490)         // 青蓝主色（白底可读）
val Accent = Color(0xFFBE185D)        // 结果与强调
val Hairline = Color(0xFFDCE3EC)      // 分隔线 / 网格
val Ink = Color(0xFF1F2937)           // 正文
val InkSoft = Color(0xFF64748B)       // 次级文字

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(
                colorScheme = lightColorScheme(
                    background = PageBg,
                    surface = CardBg,
                    primary = Brand,
                    secondary = Accent,
                    onBackground = Ink,
                    onSurface = Ink,
                    onPrimary = Color.White
                )
            ) {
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

    var showSettingsSheet by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = PageBg,
        topBar = {
            TopAppBar(
                title = { ScienceText("超级计算器", color = Brand, fontSize = 18.sp, fontWeight = FontWeight.Bold) },
                actions = {
                    IconButton(onClick = { showSettingsSheet = true }) {
                        ScienceText("⚙", color = Brand, fontSize = 20.sp)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = CardBg, titleContentColor = Brand, actionIconContentColor = Brand
                )
            )
        },
        bottomBar = {
            NavigationBar(containerColor = CardBg, tonalElevation = 0.dp) {
                TabItem("首页", selectedTab == 0) { selectedTab = 0 }
                TabItem("数学", selectedTab == 1) { selectedTab = 1 }
                TabItem("化学", selectedTab == 2) { selectedTab = 2 }
                TabItem("物理", selectedTab == 3) { selectedTab = 3 }
                TabItem("人文", selectedTab == 4) { selectedTab = 4 }   // v2.6.5：历史 / 政治
                TabItem("舆图", selectedTab == 5) { selectedTab = 5 }   // v2.7.0：离线历史地图
            }
        }
    ) { paddingValues ->
        Box(Modifier.padding(paddingValues).fillMaxSize().background(PageBg)) {
            when (selectedTab) {
                0 -> HomeScreen()
                1 -> MathSubjectScreen()
                2 -> ChemSubjectScreen()
                3 -> PhysSubjectScreen()
                4 -> HumanitiesSubjectScreen()
                5 -> AtlasMapScreen()
            }
        }
    }

    if (showSettingsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showSettingsSheet = false },
            containerColor = CardBg,
            scrimColor = Color.Black.copy(alpha = 0.32f)
        ) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp)) {
                ScienceText("设置", color = Brand, fontFamily = FontFamily.Default,
                    fontSize = 20.sp, fontWeight = FontWeight.Bold)
                ScienceText("全部计算均在本机完成，不联网、不上传任何数据",
                    color = InkSoft, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
                Spacer(Modifier.height(24.dp))

                ScienceText("三角函数角度模式", color = Ink, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                ScienceText("影响 sin / cos / tan 及反三角函数的输入与输出单位",
                    color = InkSoft, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
                Spacer(Modifier.height(12.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier
                            .weight(1f)
                            .background(if (GlobalSettings.isDEG) Brand.copy(alpha = 0.12f) else CardBg, RoundedCornerShape(12.dp))
                            .clickable { GlobalSettings.isDEG = true; showSettingsSheet = false }
                            .padding(vertical = 14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            ScienceText("角度制", color = if (GlobalSettings.isDEG) Brand else Ink,
                                fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            ScienceText("DEG · 0°~360°", color = InkSoft, fontSize = 11.sp)
                        }
                    }
                    Box(
                        Modifier
                            .weight(1f)
                            .background(if (!GlobalSettings.isDEG) Brand.copy(alpha = 0.12f) else CardBg, RoundedCornerShape(12.dp))
                            .clickable { GlobalSettings.isDEG = false; showSettingsSheet = false }
                            .padding(vertical = 14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            ScienceText("弧度制", color = if (!GlobalSettings.isDEG) Brand else Ink,
                                fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            ScienceText("RAD · 0~2π", color = InkSoft, fontSize = 11.sp)
                        }
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 20.dp), color = Hairline)

                ScienceText(
                    "关于与开源声明",
                    color = Ink,
                    fontSize = 15.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showSettingsSheet = false; showAboutDialog = true }
                        .padding(vertical = 10.dp)
                )
                Spacer(Modifier.height(32.dp))
            }
        }
    }

    if (showAboutDialog) {
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            containerColor = CardBg,
            title = { ScienceText("超级计算器 v2.7.0", color = Brand, fontWeight = FontWeight.Bold) },
            text = {
                ScienceText(
                    "完全离线、零权限的 Android 原生科学计算器。\n\n" +
                    "综合解题台：一个输入框进去，分析归分析、结果归结果\n" +
                    "  · ① 分析解析：输入类型、求解路径、识别题型、数值变量、自动列式\n" +
                    "  · ② 求解结果：中文分步链与结果解读，二者不再混在一起\n" +
                    "  · 其余工具（例题、公式速查、单位换算、符号注解、参数调整）默认收起\n" +
                    "首页：基础计算、函数绘图、精确分数、方程求解、根式化简\n" +
                    "数学：复数、矩阵、微积分、数论、统计、向量、概率、数列、数值方法\n" +
                    "化学：方程式配平（中文讲解）、定量计算、方程式查询、元素周期表、电化学、热化学、电离平衡\n" +
                    "物理：48 个可反解公式（含转动、流体、交流、近代物理）、单位换算、常量表\n" +
                    "人文：历史 / 政治两个二级页，全库检索 + 时间线 / 知识点 / 题库 / 概念卡 / 教材目录 / 自建词条，初中到大学通识考点全覆盖\n" +
                    "符号注解：国际通用符号保留，每个都有中文名、含义与单位\n" +
                    "v2.6：配平结果改成清晰方程式 + 中文说明；新增方程式查询与元素周期表\n" +
                    "v2.6.1：再补逐元素原子守恒校验表，左右个数一眼能核对\n" +
                    "v2.6.2：化学式小数字（下标）与上标全 App 统一显示，输入框里也能看见\n" +
                    "v2.6.3：↑↓ 重新写回配平后的方程式，并单独解释为什么某个符号没出现\n" +
                    "v2.6.4：1~92 号元素常见化合价全部给明确数值，也可自行改写\n" +
                    "v2.6.5：新增第 5 个 Tab「人文」，历史与政治覆盖初中→高中→大学通识\n" +
                    "v2.6.6：人文扩到 1000+ 条可检索条目，支持同义词/错字/拼音检索、零结果推荐、教材目录与自建词条\n" +
                    "v2.7.0：新增「舆图」Tab —— 离线交互历史地图（18 时期 / 224 幅疆域快照 / 549 编年大事）；"
                    + "人文数据补入 2704 条历史地理事实（定点史事、名关、人物、古今地名、年号、政权、史源卷次）。\n" +
                    "v2.7.5：舆图新增「全屏看图」，事件面板默认收起，地图不再被挤成缩略图。\n\n" +
                    "v2.7.4：综合解题台覆盖全学科（数学/化学/物理/历史/政治/历史地理）；舆图可搜年份与事件，并列出同期史事。\n\n" +
                    "v2.7.3：舆图改为内置离线图片（224 幅），无 WebView、无 INTERNET 权限，无网络也能看。\n\n" +
                    "舆图基于「江山时序 Jiangshan Atlas」(DeanChensj/jiangshan-map, GPL-3.0)，"
                    + "已剔除 CHGIS 郡州府图层；本作品同样遵循 GPL-3.0。",
                    color = Ink,
                    fontSize = 14.sp,
                    lineHeight = 21.sp
                )
            },
            confirmButton = {
                TextButton(onClick = { showAboutDialog = false }) {
                    ScienceText("知道了", color = Brand, fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}

@Composable
fun RowScope.TabItem(label: String, isSelected: Boolean, onClick: () -> Unit) {
    NavigationBarItem(
        selected = isSelected,
        onClick = onClick,
        icon = {
            ScienceText(if (isSelected) "●" else "○",
                color = if (isSelected) Brand else InkSoft,
                fontSize = 11.sp)
        },
        label = {
            ScienceText(label,
                fontFamily = FontFamily.Default,
                fontSize = 12.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                color = if (isSelected) Brand else InkSoft)
        },
        colors = NavigationBarItemDefaults.colors(indicatorColor = Brand.copy(alpha = 0.12f))
    )
}
