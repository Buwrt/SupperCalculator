#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
「离线地图图片化」门禁 —— CI 在 gradle test 之前运行，任一 FAIL 即不出 APK。

v2.7.3 起舆图不再用 WebView：检查 assets/atlas_img 的 WebP 图片集、index.json、
Kotlin 侧零 WebView 残留、Manifest 零权限。不依赖 Android SDK，纯 Python。
"""
from pathlib import Path
import json, re, sys

ROOT = Path(__file__).resolve().parents[1]
IMG = ROOT / "app/src/main/assets/atlas_img"
MANIFEST = ROOT / "app/src/main/AndroidManifest.xml"
SCREEN = ROOT / "app/src/main/kotlin/com/code/suppercalculator/AtlasMapScreen.kt"
GRADLE = ROOT / "app/build.gradle.kts"

PASS, FAIL = [], []


def check(name, ok, detail=""):
    (PASS if ok else FAIL).append(name)
    print(f"  {'PASS' if ok else 'FAIL'}  {name}" + (f"  [{detail}]" if detail else ""))


def main():
    print("=== 离线地图图片化门禁 ===\n")

    # ---- 1. 系统层：零权限 ----
    m = MANIFEST.read_text(encoding="utf-8") if MANIFEST.exists() else ""
    perms = re.findall(r'uses-permission[^>]*android:name="([^"]+)"', m)
    check("AndroidManifest 零 uses-permission", bool(m) and not perms, str(perms))
    check("无 INTERNET 权限", "android.permission.INTERNET" not in m)
    check("无 ACCESS_NETWORK_STATE 权限", "ACCESS_NETWORK_STATE" not in m)

    # ---- 2. 资源层：图片集 ----
    check("assets/atlas_img 存在", IMG.is_dir())
    idx = IMG / "index.json"
    check("存在 index.json", idx.is_file())
    data = json.loads(idx.read_text(encoding="utf-8")) if idx.is_file() else {}
    items = data.get("items", [])
    check("index.json 声明 >= 200 幅", len(items) >= 200, f"{len(items)} 幅")
    check("index.json count 与 items 一致", data.get("count") == len(items))

    webps = sorted(p for p in IMG.glob("*.webp") if p.name != "总览.webp")
    check("WebP 实体数 == 声明数", len(webps) == len(items),
          f"实体 {len(webps)} / 声明 {len(items)}")

    names = {p.name for p in webps}
    missing = [it["file"] for it in items if it.get("file") not in names]
    check("index.json 每条都有实体文件", not missing, str(missing[:4]))

    bad_hdr, tiny = [], []
    for p in webps:
        head = p.read_bytes()[:16]
        if not (head.startswith(b"RIFF") and b"WEBP" in head):
            bad_hdr.append(p.name)
        if p.stat().st_size < 8000:
            tiny.append(p.name)
    check("所有 WebP 文件头合法", not bad_hdr, str(bad_hdr[:4]))
    check("无空白/过小图片（>=8KB）", not tiny, str(tiny[:4]))
    total = sum(p.stat().st_size for p in webps)
    check("图片总体积 < 35 MB", total < 35 * 1024 * 1024,
          f"{total/1024/1024:.1f} MB")
    print(f"  图片集: {len(webps)} 幅 / {total/1024/1024:.1f} MB / "
          f"均值 {total/max(1,len(webps))/1024:.0f} KB\n")

    # 索引里不得出现外链
    raw = idx.read_text(encoding="utf-8") if idx.is_file() else ""
    check("index.json 无 http(s) 外链", not re.search(r'https?://', raw))

    # 年份有序、caption 非空
    years = [it.get("year") for it in items if isinstance(it.get("year"), int)]
    check("年份按时间有序", years == sorted(years), str(years[:3]))
    check("每幅都有 caption/说明", all(it.get("caption") for it in items))

    # ---- 3. 应用层：图片版仍是纯 Compose 位图，WebView 只存在于独立交互屏 ----
    kt = SCREEN.read_text(encoding="utf-8") if SCREEN.exists() else ""
    kt_code = re.sub(r"/\*.*?\*/", "", kt, flags=re.S)
    kt_code = re.sub(r"//[^\n]*", "", kt_code)
    for bad in ["loadUrl(", "shouldInterceptRequest", "setBlockNetworkLoads",
                "file:///android_asset", "WebViewAssetLoader"]:
        check(f"图片版无 {bad} 残留（代码）", bad not in kt_code)
    check("图片版使用 BitmapFactory 解码本地图片",
          "BitmapFactory.decodeStream" in kt_code)
    check("图片版从 assets/atlas_img 读取", "atlas_img/" in kt_code)
    check("图片版提供时间轴切朝", "Slider(" in kt_code and "jumpToYear" not in kt_code)
    check("图片版提供交互版入口并可返回",
          "⇄ 交互版" in kt and "AtlasWebViewScreen(onBack" in kt_code)

    g = GRADLE.read_text(encoding="utf-8") if GRADLE.exists() else ""
    check("build.gradle.kts 声明 androidx.webkit 供交互版使用",
          "androidx.webkit:webkit:1.12.1" in g)

    # ---- 4. v2.7.4：能搜时间、能看「这个时期发生了什么」 ----
    KD = ROOT / "app/src/main/kotlin/com/code/suppercalculator"
    frames_kt = KD / "AtlasFrames.kt"
    events_kt = KD / "AtlasEvents.kt"
    fk = frames_kt.read_text(encoding="utf-8") if frames_kt.exists() else ""
    ek = events_kt.read_text(encoding="utf-8") if events_kt.exists() else ""

    check("存在 AtlasFrames.kt 帧索引", bool(fk))
    check("帧带真实起止年份", "val yearStart: Int" in fk and "val yearEnd: Int" in fk)
    check("帧索引提供按年份定位与搜索",
          "fun frameForYear(" in fk and "fun search(" in fk)
    # 帧索引行数必须与图片数一致
    fm = re.search(r'private const val RAW = "([^"]*)"', fk)
    ftext = fm.group(1).replace("\\n", "\n").replace("\\t", "\t") if fm else ""
    flines = [x for x in ftext.split("\n") if x.strip()]
    check("帧索引条数 == 图片数", len(flines) == len(items),
          f"帧 {len(flines)} / 图 {len(items)}")
    bad_span = []
    for ln in flines:
        c = ln.split("\t")
        if len(c) >= 6:
            a, b = int(c[4]), int(c[5])
            if a > b or a < -500 or b > 2100:
                bad_span.append(c[0])
    check("所有帧年份区间合法", not bad_span, str(bad_span[:4]))

    check("存在 AtlasEvents.kt 事件库", bool(ek))
    check("事件库含 编年大事/定点史事/教材时间线",
          all(x in ek for x in ["编年大事", "定点史事", "教材时间线"]))
    check("事件库提供区间查询与搜索",
          "fun inRange(" in ek and "fun forFrame(" in ek and "fun search(" in ek)
    ei = ek.find("private val RAW_CHUNKS")
    ej = ek.find("\n    )", ei)
    ev_chunks = re.findall(r'"((?:[^"\\]|\\.)*)"', ek[ei:ej if ej > ei else len(ek)])
    ev_lines = [x for lit in ev_chunks
                for x in lit.replace("\\n", "\n").split("\n") if x.strip()]
    check("解析出的史事 >= 1400 条", len(ev_lines) >= 1400, f"{len(ev_lines)} 条")
    check("生成脚本齐备",
          (ROOT / "tools/gen_atlas_frames.py").is_file() and
          (ROOT / "tools/gen_atlas_events.py").is_file())

    check("舆图页提供时间/事件搜索框",
          "OutlinedTextField(" in kt and "AtlasFrames.search(" in kt and "AtlasEvents.search(" in kt)
    check("舆图页列出本时期史事",
          "本时期发生了什么" in kt and "AtlasEvents.forFrame(" in kt)
    check("舆图页可由史事反查帧", "AtlasFrames.frameForYear(" in kt)
    # v2.7.5：地图不能被面板挤成缩略图
    check("舆图页提供全屏看图模式", "⛶ 全屏看图" in kt and "var fullscreen" in kt)
    check("事件面板默认收起，不抢地图高度", "showEvents by remember { mutableStateOf(false) }" in kt)
    check("全屏模式图片吃满剩余空间", "imageBox(Modifier.weight(1f)" in kt)
    # 同版本界面修订：整页一条滚动轴，不再有嵌套的小滚动框
    check("常规模式整页垂直滚动", ".verticalScroll(rememberScrollState())" in kt_code)
    check("图片按 720:960 原始比例固定高度", "aspectRatio(0.75f)" in kt_code)
    check("事件/搜索列表不再被 heightIn 截成小框", "heightIn(max" not in kt_code)
    check("事件列表完整展开可一路滑到底", "curEvents.take(60)" in kt_code)
    check("列表末尾提供收起入口", "收起 ▲" in kt)
    # 同版本再修订：有图片也要有文字介绍，且能滑得到
    check("图片手势只在双指时消费（单指让位整页滚动）",
          "awaitEachGesture" in kt_code and
          'event.changes.count { it.pressed } >= 2' in kt_code and
          "detectTransformGestures" not in kt_code)
    check("文字介绍位于图片上方（首屏可见）",
          kt_code.find("本时期发生了什么") < kt_code.find("imageBox(Modifier.fillMaxWidth().aspectRatio"))
    check("文字介绍默认展示前 3 条", "curEvents.take(3)" in kt_code)
    check("提供展开全部入口", "展开全部" in kt)
    s = kt_code.find('if (cur == null) "未找到内置地图"')
    e = kt_code.find('ScienceText("${index + 1}/${frames.size}"', s)
    title_seg = kt_code[s:e] if s >= 0 and e > s else ""
    check("当前帧标题不再截成一行", bool(title_seg) and "maxLines = 1" not in title_seg)
    # ---- 5. 上游信息层：在位纪年 / 史源 / Ghost 差分 / 点地溯源·点人溯事 ----
    lore_kt = (KD / "AtlasLore.kt").read_text(encoding="utf-8") if (KD / "AtlasLore.kt").exists() else ""
    def raw_of(name):
        # 字符串字面量按 UTF-8 上限分块存放，与 AtlasEvents.kt 的 RAW_CHUNKS 同思路
        m = re.search(r'private val %s_CHUNKS = listOf\((.*?)\n    \)' % name, lore_kt, re.S)
        if not m:
            return ""
        return "\n".join(x.replace("\\n", "\n") for x in re.findall(r'"([^"]*)"', m.group(1)))

    # 任何单个字面量都不得逼近 JVM CONSTANT_Utf8 的 65535 字节上限
    lits = [x for x in re.findall(r'"([^"]*)"', lore_kt) if len(x) > 100]
    check("信息层字面量不超 JVM UTF8 常量上限",
          bool(lits) and max(len(x.encode("utf-8")) for x in lits) < 60000,
          f"最大 {max((len(x.encode('utf-8')) for x in lits), default=0)} 字节")
    r_rows = [x for x in raw_of("REIGNS").split("\n") if x.strip()]
    p_rows = [x for x in raw_of("PHASES").split("\n") if x.strip()]
    l_rows = [x for x in raw_of("LORE").split("\n") if x.strip()]
    s_rows = [x for x in raw_of("SOURCES").split("\n") if x.strip()]
    check("存在 AtlasLore.kt 上游信息层", bool(lore_kt))
    check("生成脚本 gen_atlas_lore.py 齐备", (ROOT / "tools/gen_atlas_lore.py").is_file())
    check("在位纪年 351 条", len(r_rows) == 351, f"{len(r_rows)} 条")
    check("正史卷次史源 59 条", len(s_rows) == 59, f"{len(s_rows)} 条")
    check("Ghost 差分阶段与 224 帧严格同序", len(p_rows) == len(items), f"{len(p_rows)} / {len(items)}")
    check("阶段正文含 Ghost Boundary 差分说明",
          sum(1 for x in p_rows if "Ghost Boundary" in x) >= 220)
    check("可检索词条 701 条", len(l_rows) == 701, f"{len(l_rows)} 条")
    kinds = set(x.split("\t")[0] for x in l_rows)
    check("六类词条齐备",
          kinds == {"点地溯源", "点人溯事", "政权小传", "名关形胜", "交通走廊", "史源卷次"},
          str(sorted(kinds)))
    check("信息层提供 reignFor / phaseFor / search / byKind",
          all(k in lore_kt for k in ["fun reignFor(", "fun phaseFor(", "fun search(", "fun byKind("]))
    lore_code = re.sub(r"/\*.*?\*/", "", lore_kt, flags=re.S)
    lore_code = re.sub(r"//[^\n]*", "", lore_code)
    check("信息层零网络零 WebView（代码）",
          all(k not in lore_code for k in ["http://", "https://", "WebView", "INTERNET", "fetch("]))
    check("舆图页显示在位与纪年", "在位与纪年" in kt and "AtlasLore.reignFor(" in kt)
    check("舆图页显示较上一阶段疆域损益", "较上一阶段" in kt and "AtlasLore.phaseFor(" in kt)
    check("舆图页接入点地/点人溯事检索", "AtlasLore.search(" in kt and "AtlasLore.byKind(" in kt)
    check("词条详情可跳到代表年份疆域", "看 ${yearLabel(open.year)} 年疆域" in kt)
    # 用户要求版本号不要修改
    check("versionName 仍为 2.7.5", 'versionName = "2.7.5"' in g)
    check("versionCode 仍为 25", "versionCode = 25" in g)

    # ---- 6. 议题 #2 方案二：恢复原有交互（WebView 标准源 + 布局补丁） ----
    ATLAS = ROOT / "app/src/main/assets/atlas"
    web_kt = (KD / "AtlasWebViewScreen.kt").read_text(encoding="utf-8") if (KD / "AtlasWebViewScreen.kt").exists() else ""
    css = (ATLAS / "css/style.css").read_text(encoding="utf-8") if (ATLAS / "css/style.css").exists() else ""
    fix_js = (ATLAS / "js/atlas_layout_fix.js").read_text(encoding="utf-8") if (ATLAS / "js/atlas_layout_fix.js").exists() else ""
    html = (ATLAS / "index.html").read_text(encoding="utf-8") if (ATLAS / "index.html").exists() else ""
    web_files = sorted(p for p in ATLAS.rglob("*") if p.is_file()) if ATLAS.is_dir() else []
    check("存在 AtlasWebViewScreen.kt 交互屏", bool(web_kt))
    check("交互版使用 WebViewAssetLoader 标准虚拟源",
          "WebViewAssetLoader.Builder()" in web_kt and "AssetsPathHandler(ctx)" in web_kt)
    check("交互版严格白名单只放行 appassets 虚拟域名",
          'uri.host == ATLAS_HOST' in web_kt and "ByteArrayInputStream(ByteArray(0))" in web_kt)
    check("交互版不注册 JS 接口 / 下载监听",
          "addJavascriptInterface" not in web_kt and "setDownloadListener" not in web_kt)
    check("交互版有布局自检（容器与 svg 高度回显）",
          "|shell='+rh" in web_kt and "|svg='+vh" in web_kt and "__ATLAS_LAYOUT_FIX__" in web_kt)
    check("CSS 已移除动态视口单位（议题 #2 根因）", "100dvh" not in css)
    check("CSS 用 100vh + --atlas-vh 像素兜底",
          "height: 100vh" in css and "height: var(--atlas-vh, 100vh)" in css)
    check("存在 js/atlas_layout_fix.js 自愈脚本", bool(fix_js))
    check("补丁脚本多次自愈且解除等待态",
          "setProperty('--atlas-vh'" in fix_js and "is-awaiting-snapshot" in fix_js
          and fix_js.count("setTimeout(apply") >= 3)
    check("index.html 在 app.js 之前引入补丁脚本",
          html.find("js/atlas_layout_fix.js") >= 0
          and html.find("js/atlas_layout_fix.js") < html.find('id="atlas-app-script"'))
    check("离线网页包 >= 193 文件", len(web_files) >= 193, f"{len(web_files)} 文件")
    check("网页包门禁 verify_offline_atlas.py 齐备", (ROOT / "tools/verify_offline_atlas.py").is_file())

    # 综合解题台全学科
    gs = KD / "GeneralSolver.kt"
    gsk = gs.read_text(encoding="utf-8") if gs.exists() else ""
    check("综合解题台已接入人文学科解题", "HumanitiesSolver.solve(original)" in gsk)
    check("解题台例题含历史/政治/舆图",
          all(x in gsk for x in ["历史·简答", "政治·简答", "历史地理·舆图"]))

    print(f"\n========================================================\n"
          f"结果: {len(PASS)} PASS / {len(FAIL)} FAIL\n"
          f"========================================================")
    if FAIL:
        print("失败项: " + "; ".join(FAIL))
        sys.exit(1)


if __name__ == "__main__":
    main()
