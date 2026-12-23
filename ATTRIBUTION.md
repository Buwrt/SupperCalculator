# 署名与许可 · Attribution

本仓库（SuperCalculator / 超级计算器）基于 **GPL-3.0** 开源，与上游许可兼容。

## 内嵌的「江山时序」离线舆图

- 上游项目：**Chronicles of the Realm · 江山时序**
  <https://github.com/DeanChensj/jiangshan-map>
- 官方网站：<https://deanchen.me/jiangshan-map/>
- 许可：**GNU GPL-3.0**（代码与项目自整理数据）
- 采用范围（v2.7.3 起）：`app/src/main/assets/atlas_img/` 下 **224 幅由上游数据构建的疆域 WebP 图片**及其 `index.json`；`HumanitiesCatalog.kt` 中 2704 条「专题·历史地理」事实条目；`AtlasEvents.kt` 由其中带年份的编年大事与定点史事构造，`AtlasFrames.kt` 由帧索引与 caption 构造。
- 这 224 幅图片是**在构建期用 Chromium 加载上游离线页面、逐朝代渲染后截图并压缩**得到的演绎作品，仍属 GPL-3.0 覆盖范围，署名与上游链接义务不变。生成脚本见 `tools/bake_atlas_images.js` 与 `tools/bake_atlas_index.py`。
- `app/src/main/assets/atlas/`（v2.7.5 交互版）：194 文件自包含离线网页包，由上游 Web 站在构建期裁出（外部字体/统计/反馈/深链剔除、地形索引内联、query 版本号保留于标准虚拟源下），并应用议题 #2 的布局补丁 `js/atlas_layout_fix.js`；仍为 GPL-3.0 覆盖，署名与上游链接义务不变。CHGIS 郡州府边界按其条款仍未收录。
- `AtlasLore.kt`（v2.7.5 信息层）由 `tools/gen_atlas_lore.py` 从上述 `HumanitiesCatalog.kt` 专题条目生成：351 条正统纪年、59 条正史卷次、223 条 Ghost Boundary 疆域阶段、701 条点地溯源/点人溯事等词条。**没有引入任何新的上游文件或网络请求**，仍为 GPL-3.0 覆盖的演绎数据。
- v2.7.0~v2.7.2 曾内嵌 `app/src/main/assets/atlas/` 网页包（页面/脚本/样式/地形晕渲），因 Android WebView 容器层白屏，v2.7.3 起已移除；手机端不再运行任何上游 JS。
- 本项目是**第三方衍生/嵌入版本**，不是江山时序官方站点。

### 上游各图层的来源与授权（据上游 README「数据来源与授权」）

| 图层 / 内容 | 来源 | 授权 |
| :-- | :-- | :-- |
| 页面、脚本、CLI、构建工具 | 江山时序 | GPL-3.0 |
| 政权疆域轮廓 `polity` | aourednik/historical-basemaps（GPL-3.0）为起点，依史籍手工重绘 | GPL-3.0 |
| 一级政区 `region`（刺史部/道/路/省） | 依史籍手工绘制 | GPL-3.0 |
| 古地名、编年大事、行迹、人物年谱、地名沿革 | 江山时序依史籍整理 | GPL-3.0 |
| 现代省界、水系湖泊 | DataV GeoAtlas（阿里云）/ 公有领域 | 以 DataV GeoAtlas 条款为准 / 公有领域 |
| 地形晕渲图片 | AWS Terrain Tiles（SRTM/GMTED2010/ETOPO1，公有领域）渲染 | GPL-3.0（图片） |
| 古琴录音 | Wikimedia Commons，公有领域 | **离线包已裁掉，未收录** |

### 明确未收录的图层

**郡 / 州 / 府级边界（`prefecture`）** 源自 **CHGIS V6**（哈佛大学费正清中国研究中心、复旦大学历史地理研究中心）与 **Robert M. Hartwell China Historical GIS**，其条款为「仅限学术、非商业用途，**不得再分发**」，**不适用 GPL-3.0**。

因此本离线包：
- 从 225 个快照源文件里清空了所有 `snapshot.prefectures` 引用；
- 删除了全部仅由该层引用的几何要素；
- 用上游 `scripts/build_atlas.js` 重新生成 `atlas_snapshots.js` / `atlas_boot.js` / `snapshots/*.js`；
- `tools/verify_offline_atlas.py` 断言产物里所有 `prefectures` 数组为空、无 `CHGIS` 字样。

如需该层，请从 CHGIS 官方渠道（Harvard Dataverse）按其条款获取。

上游引用格式：*CHGIS, Version: 6. © Fairbank Center for Chinese Studies of Harvard University and the Center for Historical Geographical Studies at Fudan University, 2016.*

### 上游对二次开发的要求（已遵守）

- 在应用「关于」弹窗与本文件保留上游名称与可见链接；
- 标明这是第三方衍生版本，不以官方站点身份出现；
- 保留 GPL-3.0 许可与上游原始来源说明；
- 历史疆域为**示意性近似边界**，非测绘成果，不作权威边界依据。

## 本仓库原有部分

基于 A-zhu1/SupperCalculator (GPL-3.0) 扩展；数理化引擎、教材知识点、题库、概念卡、
人文检索与本机词条均为本仓库自有内容。
