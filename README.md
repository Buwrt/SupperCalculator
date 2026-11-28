# SupperCalculator · 超级计算器 v2.2

一个**完全离线、零权限**的 Android 原生科学计算器。纯 Kotlin + Jetpack Compose，不申请任何网络权限，无广告、无后台追踪。

在 v1.0 五个模块之上，v2.0 从数学、化学、物理三个学科补齐「算得更深」与「算完能用起来」的能力；**v2.1** 把界面整个重做了一遍（全中文、浅色卡片、正常字体、底部四 Tab）；**v2.2** 补上跨学科综合解题台、三科子领域工具、量纲单位引擎与逐符号中文注解。

---

## 一、这次到底改了什么

原目标仓库 `Buwrt/SupperCalculator` 只有一个 `README.md`（Initial commit），没有源码；源码来自公开仓库 `A-zhu1/SupperCalculator`。要把它变成「能改、能编译、能出 APK、能上传」的工程，做了这些事：

| # | 改动 | 原因 |
|---|---|---|
| 1 | 迁入完整 Kotlin 源码与资源 | 目标库原本是空壳 |
| 2 | **补齐标准 Gradle 工程** | 原工程只有 `app/module.toml`（IDE 描述文件），没有 `settings.gradle.kts` / `build.gradle.kts` / `gradle.properties` / wrapper，**无法产出 APK** |
| 3 | 表达式引擎 `Float → Double` | 新增微积分/物理数值工具需要双精度；保留 `evaluate(Float)` 兼容原 5 个页面 |
| 4 | 隐式乘 + 新函数 | 支持 `2x`、`3(1+2)`、`(a)(b)`；新增 asin/acos/atan、双曲、lb、cbrt、exp、取整、tau/phi |
| 5 | 新增三学科模块 | `MathLab.kt` / `ChemLab.kt` / `PhysicsLab.kt`，纯 Kotlin、无 Android 依赖、可 JVM 单测 |
| 6 | 新增 `SubjectHubScreen.kt` | 三学科实验室 UI，提供数学 / 化学 / 物理三个独立页面 |
| 7 | 配平器改造 | `parseFormula` 由 private 改 public，元素白名单统一到离线周期表，**配平与算料共用一套解析规则** |
| 8 | 单元测试 + CI | 4 个 JVM 测试类 + GitHub Actions 自动跑测试、构建 APK、发布 Release |
| 9 | **v2.1 界面重做** | 全中文文案、浅色卡片配色、正常字体、底部 4 Tab 导航、应用名改「超级计算器」 |
| 10 | 新增 `NavigationScreens.kt` | 首页二级 Tab 收纳 5 个基础工具（含原本没有入口的根式化简），化学再分「配平 / 定量计算」 |
| 11 | **v2.2 跨学科** | 综合解题台、解题全链路、量纲单位引擎、三科子领域补全、48 个公式、逐符号中文注解 |

> `app/module.toml` 作为历史描述文件保留，**实际构建一律以 Gradle 为准**。

---

## 二、v2.2 跨学科与「各个方面」

用户反馈「不要数学一页、化学一页、物理一页各管各的」，因此这一版把能力按**解题链路**重新组织，而不是按学科分页。

| 能力面 | 落地内容 |
|---|---|
| **跨学科综合解题台** | 首页二级 Tab 首位。输入中文题目 → 关键词识别题型 → 自动拆成「单位换算 → 化学计量 → 物理定律 → 数学计算 → 中文解读」的步骤链。内置 7 个中文例题：理想气体、燃烧放热、电解镀层、缓冲液 pH、抛体与能量、浓度→压强、光子能量与键能 |
| **解题全链路** | 公式速查（48 个公式，点开看逐符号注解）→ 带单位代入 → 自动换算与量纲校验 → 画图/拟合建议 → 分步中文解释 → 中文例题 → 结果解读句 → 收藏常用题 |
| **量纲与单位引擎** | `UnitEngine.kt`：7 个 SI 基本量纲、40+ 单位、带单位解析（如 `36 km/h`）、自动挑合适量级、量纲一致性校验；`ScienceBridge` 打通 mol/L ↔ Pa（经 PV=nRT）、J ↔ eV、kJ/mol ↔ J、C ↔ mol(e⁻) |
| **数学补全** | 向量（点积/叉积/夹角/投影）、概率分布（二项/泊松/正态 pdf·cdf·区间概率）、数列与级数（等差/等比/斐波那契/Σ 数值和/部分和）、数值方法（梯形 vs 辛普森、插值、割线法、差分表） |
| **化学补全** | 电化学（能斯特 25℃简式、法拉第电解、电动势→平衡常数）、热化学（生成焓表、反应焓、盖斯定律、键能估算、温升）、电离平衡（精确弱酸解、Henderson–Hasselbalch 缓冲、电离度、Kp/Kc、Ksp 与沉淀判断） |
| **物理补全 24 式** | 转动（5）、流体（4）、振动与波（4）、交流电（5）、近代物理（6），合计 **48 个公式**均可「留空一项即反解」 |
| **符号注解** | `SymbolNotes.kt`：键盘符号（sin/cos/tan/√/π/^/ln/log/e）与跨科通用符号（v₀、λ、Δ、pH、Ka、Ksp、Σ、σ、eV…）逐条给出中文名、含义、单位；公式详情页可展开每个字段的说明与适用条件 |

> 题目识别是**关键词 + 题型模板**驱动，不是任意自然语言理解：命中模板后自动带出参数，未命中会列出全部中文例题供选择。这一点在界面里也写明了。

## 三、v2.1 界面与交互重做

| 项目 | 之前 | 现在 |
|---|---|---|
| 文案 | PLOT / SOLVE / BALANCE / SETTINGS / MATH LAB、READY、SYSTEM READY、ERROR、EXECUTE | 全部中文化，连错误提示和设置项一起改；只保留 sin/cos/tan、DEG/RAD、化学式等国际通用符号 |
| 配色 | 深黑底 + 霓虹青/粉 | 浅灰白底 + 白色圆角卡片 + 青蓝主色 + 洋红点缀，1dp 轻阴影 |
| 字体 | 全屏等宽字体 | 系统正常字体，标题 20~22sp、正文层级分明，加大留白与行高 |
| 导航 | 底部硬塞 6 个 Tab | 底部 4 个：**首页 / 数学 / 化学 / 物理**；首页二级 Tab 放基础计算、函数绘图、精确分数、方程求解、根式化简；化学再分「方程式配平 / 定量计算」 |
| 应用名 | SuperCalculator | 超级计算器 |
| 遗漏 | 根式化简页写好了却从未挂到入口 | 已补进首页二级 Tab |

系统处于深色模式时也固定使用这套浅色主题，避免冷启动闪一下暗底。设置页的角度制/弧度制改为「角度制 DEG」「弧度制 RAD」并补了说明文字。

## 四、功能清单（三学科）

### 🔢 数学（MATH LAB）
- **复数**：`a+bi` 四则、模、辐角、共轭、整数次幂
- **矩阵 / 线性方程组**：行列式、逆、秩、迹、转置、加减乘、高斯-约当解 `Ax=b`
- **微积分数值工具**：一阶/二阶导、复合辛普森定积分、二分法与牛顿法求根、切线、区间极值扫描（直接复用表达式引擎）
- **数论与组合**：gcd/lcm、质因数分解、素数判定、快速模幂、C(n,k)/P(n,k)（BigInteger 防溢出）
- **统计**：均值/方差/标准差、最小二乘线性回归、皮尔逊相关系数

> ⚠️ 微积分工具里的三角函数受设置页 **DEG / RAD** 影响：算 `∫sin(x)dx` 这类弧度积分时，请切到 **RAD**。

### ⚗️ 化学（CHEM LAB）
- **离线周期表**：1~92 号元素，原子量 / 原子序数 / 中文名，纯内置数据、零网络
- **摩尔质量与定量**：复用配平器解析器（支持 `Ca(OH)2` 嵌套括号），质量 ↔ 物质的量 ↔ 粒子数 ↔ 标况气体体积，元素质量分数
- **限量试剂与产率**：反应进度 ξ、限量试剂、理论产量、按产率折算实际产量
- **溶液与酸碱**：`C₁V₁=C₂V₂`、质量分数 ↔ 物质的量浓度、pH / pOH / [H⁺] / [OH⁻]、一元弱酸 `√(Ka·C)` 近似及适用条件校验
- **理想气体**：`PV=nRT`，任意留空一项即可反解
- **氧化数**：简化规则指派（H₂SO₄ → S:+6，KMnO₄ → Mn:+7），多可变价元素会提示人工判断

### 🧲 物理（PHYSICS LAB）
- **24 个可反解公式**，覆盖 5 组：运动学（匀变速、自由落体、抛体）、力学（F=ma、动能/势能/动量、做功、单摆、万有引力、弹性碰撞）、电磁（欧姆、串并联、电功率、库仑）、热学（比热、理想气体）、波与光（v=λf、斯涅尔折射、薄透镜）
  - 用法统一：**填好其余量，恰好留空一项** → 自动反解，含定义域校验
- **单位换算**：长度 / 质量 / 时间 / 速度 / 能量 / 压强 / 频率 / 角度 / 电荷，温度单独处理零点偏移
- **物理常量表**：g、G、c、h、e、k、N_A、R、ε₀、atm 等 15 项 SI 常量

---

## 五、工程结构

```
├── settings.gradle.kts / build.gradle.kts / gradle.properties
├── gradle/wrapper/gradle-wrapper.properties
├── app/
│   ├── build.gradle.kts                 # ★ 标准 Android 构建配置
│   ├── module.toml                      # 历史描述文件（保留，不参与构建）
│   └── src/
│       ├── main/kotlin/com/code/suppercalculator/
│       │   ├── MathEngine.kt            # 表达式引擎（Double 化）
│       │   ├── MainActivity.kt          # 浅色主题 + 4 Tab 导航
│       │   ├── NavigationScreens.kt     # ★ 首页/数学/化学/物理四个容器
│       │   ├── UnitEngine.kt            # ★ 量纲与单位引擎 + 跨科桥梁
│       │   ├── SubjectExtras.kt        # ★ 数学/化学补充子领域算法
│       │   ├── ExtraFormulas.kt        # ★ 物理补充 24 个可反解公式
│       │   ├── SymbolNotes.kt          # ★ 逐符号中文注解
│       │   ├── ScienceWorkbench.kt     # ★ 综合解题台题型与步骤链
│       │   ├── WorkbenchScreen.kt      # ★ 解题全链路 UI
│       │   ├── BasicCalculator / Plot / Fraction / Equation / Chemistry / Radical  ← 原有
│       │   ├── ChemBalancer.kt          # 配平器（解析函数已公开）
│       │   ├── MathLab.kt               # ★ 数学算法
│       │   ├── ChemLab.kt               # ★ 化学算法 + 周期表
│       │   ├── PhysicsLab.kt            # ★ 物理公式与单位换算
│       │   └── SubjectHubScreen.kt      # ★ 三学科实验室 UI（三个公开页面）
│       └── test/kotlin/.../            # ★ 4 个 JVM 单元测试
├── tools/verify_algorithms.py           # 63 项公式数值自检（Python，无需 Android 环境）
├── tools/push_to_github.sh              # 一键推送脚本
└── .github/workflows/build-apk.yml      # ★ 自动测试 + 构建 APK + 发 Release
```

---

## 六、构建 APK

### 方式 A：GitHub Actions（推荐，无需本地 Android 环境）
推送 `main` 会跑单测并构建 APK 存到 **Actions Artifacts**；推送 `v*` 标签会额外创建 **Release 并把 .apk 作为 Asset 上传**。

### 方式 B：本地 / Android Studio
- 用 Android Studio（Ladybug 及以上）打开本目录，Gradle Sync 后直接 Run；
- 或命令行（需 JDK 17 + Android SDK platform 35 + Gradle 8.9）：
  ```bash
  gradle test assembleRelease
  ```
  产物：`app/build/outputs/apk/release/app-release.apk`

> `gradlew` 需要 `gradle-wrapper.jar`（二进制，未随源码压缩包分发）。首次可运行
> `gradle wrapper --gradle-version 8.9` 生成，或直接让 Android Studio Sync 自动补齐，或直接用上面的 `gradle` 命令。
> release 构建复用了 debug 签名，产出的 APK **可直接侧载安装**；正式上架请换成自己的 keystore。

---

## 七、上传到 Buwrt/SupperCalculator

当前线上状态（已验证）：`main` 已包含全部源码、`v2.2.0` 标签已推送、GitHub Actions **单测与 assembleRelease 全部通过**、Release `v2.2.0` 已附带 `app-release.apk`（7,035,192 字节，约 6.7 MB），由本库 Actions 编译并发布。APK 可在仓库 **Releases** 页直接下载，无需本地 Android 环境。

源码已在本目录整理好（含本地提交）。推送需要**具备该仓库写权限的 GitHub 令牌**：

```bash
export GITHUB_TOKEN="<你的新令牌，需 repo 权限>"
bash tools/push_to_github.sh
```

脚本会：推送 `main` → 打标签 `v2.2.0` → 推送标签 → 触发 CI 自动构建 APK 并发布 Release。令牌通过 `http.extraHeader` 临时传递，**不写进 `.git/config`、不落盘、不进仓库**。

> 🔐 **安全提醒**：任何粘贴到聊天/日志里的令牌都应视为已泄露，请立即在
> GitHub → Settings → Developer settings → Personal access tokens 撤销并重生成。
> 重建时用细粒度令牌、最小权限、设置过期时间；**永远不要把令牌写进代码、README 或提交信息**。
> 若 Release 创建被拒，请在 仓库 Settings → Actions → General → Workflow permissions 勾选 **Read and write**。

---

## 八、安装与权限

- Android 8.0（API 26）及以上，下载 `.apk` 后允许「未知来源」安装。
- `AndroidManifest.xml` **未申请任何网络或敏感权限**，全部计算与周期表数据都在本地。

---

## 九、已知限制

- 化学配平仍是**穷举试凑**（物质 ≤ 6、系数 ≤ 20），复杂方程可能偏慢；后续可换成「元素守恒线性方程组 + 有理数零空间求最小整数解」。
- 氧化数采用简化规则，含多个可变价元素的物质会提示人工判断。
- 抛体公式忽略空气阻力、落点与起点等高；弱酸近似要求 `C/Ka ≥ 400`（界面会校验）。
- 数值求根（二分法）要求区间端点异号；多根方程只返回其中一个根。

---

基于 [A-zhu1/SupperCalculator](https://github.com/A-zhu1/SupperCalculator) (GPL-3.0) 扩展，遵循 **GPL-3.0** 开源协议。

*愿数学、化学与物理之光与你同在。*
