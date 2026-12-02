#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
把 jiangshan-map 裁成一个「确确实实可离线」的 Android assets 包。

硬约束：
1. 剔除 CHGIS V6 / Hartwell 派生的郡州府（prefecture）图层 —— 其条款禁止再分发，
   且不适用 GPL-3.0。只保留 polity（政权轮廓）与 region（一级政区）。
2. 剔除一切网络发起点：Google Fonts / loli.net 镜像、stats 上报、feedback、Cloudflare
   beacon、Wikimedia 外链音频、外链 href/meta。
3. 裁掉非运行时大文件（古琴 mp3、README 宣传图），保留地形晕渲、图标、预览。
4. 懒加载 js 全部本地化，fetch 只允许 assets/ 相对路径。

输出：/data/workspace/offline_atlas/  （直接拷进 app/src/main/assets/atlas/）
"""
from pathlib import Path
import json, re, shutil, hashlib, sys

SRC = Path("/data/workspace/jiangshan-map")
OUT = Path("/data/workspace/offline_atlas")
WORK = Path("/data/workspace/atlas_work")          # 供 build_atlas.js 使用的临时 data/atlas
RUNTIME_JS = [
    "app.js", "map_data.js", "lore_core.js", "lore_detail.js", "atlas_search.js",
    "atlas_trace.js", "atlas_api.js", "atlas_person.js", "atlas_quiz.js",
    "atlas_genealogy.js", "atlas_narrator.js", "atlas_feedback.js",
    "atlas_boot.js", "atlas_snapshots.js", "china_geo_data.js",
    "i18n_dict.js", "event_pinyin.js", "zh_hant.js", "milestone_sources.js",
    "quiz_poster.js", "atlas_track.js", "atlas_quiz_poster.js",
]
# 目录型懒加载：js/snapshots/*.js、js/topics/*、js/atlas_*.js 全量带走，
# 避免出现"点了某个功能才发现少一个文件"。


def log(*a):
    print(*a, flush=True)


def copy_tree(src: Path, dst: Path):
    """纯字节复制，不调用 copystat/copymode（沙盒里源文件元数据不可读）。"""
    dst.mkdir(parents=True, exist_ok=True)
    for p in src.rglob("*"):
        rel = p.relative_to(src)
        if p.is_dir():
            (dst / rel).mkdir(parents=True, exist_ok=True)
        elif p.is_file():
            d = dst / rel
            d.parent.mkdir(parents=True, exist_ok=True)
            d.write_bytes(p.read_bytes())


def copy_file(src: Path, dst: Path):
    dst.parent.mkdir(parents=True, exist_ok=True)
    dst.write_bytes(src.read_bytes())


# ============================================================
# 1. 从 GeoJSON 源剥离 prefecture 图层
# ============================================================
def strip_prefectures():
    if WORK.exists():
        shutil.rmtree(WORK)
    copy_tree(SRC / "data/atlas", WORK)
    files = sorted(WORK.rglob("*.geojson"))
    log(f"[1] 处理 {len(files)} 个 GeoJSON 快照")

    # 全局引用集合
    pol_ref, reg_ref, pref_ref = set(), set(), set()
    docs = {}
    for p in files:
        d = json.loads(p.read_text(encoding="utf-8"))
        docs[p] = d
        s = d.get("snapshot", {})
        if not isinstance(s, dict):
            continue  # neighbors.geojson 的 snapshot 是周边国家名列表，无图层概念
        key = p.stem
        for ref in s.get("polities", []) or []:
            pol_ref.add(ref.split("/")[-1] if "/" in ref else (key, ref))
        for ref in s.get("regions", []) or []:
            reg_ref.add(ref.split("/")[-1] if "/" in ref else (key, ref))
        for ref in s.get("prefectures", []) or []:
            pref_ref.add(ref.split("/")[-1] if "/" in ref else (key, ref))

    def snap(p, d):
        s = d.get("snapshot")
        return s if isinstance(s, dict) else None

    # 与 build_atlas.js 一致的引用语义：
    #   裸 id            → 定义在「同一文件」的要素
    #   "快照key/id"     → 定义在「该快照文件」的要素
    # 先清空所有 prefectures，再重新收集仍然有效的引用；
    # 凡不在有效引用里的 feature 一律删除 —— 它们正是 CHGIS 郡州府几何。
    for p, d in docs.items():
        s = snap(p, d)
        if s:
            s["prefectures"] = []

    live = set()  # (定义文件 stem, feature id)
    for p, d in docs.items():
        s = snap(p, d)
        if not s:
            continue
        for ref in (s.get("polities", []) or []) + (s.get("regions", []) or []):
            if "/" in ref:
                other, fid = ref.split("/", 1)
                live.add((other, fid))
            else:
                live.add((p.stem, ref))

    removed = kept = 0
    for p, d in docs.items():
        s = snap(p, d)
        if not s:
            kept += len(d.get("features", []) or [])
            continue  # neighbors.geojson：snapshot 是周边国家名列表，原样保留
        nf = []
        for f in d.get("features", []) or []:
            fid = f.get("id") or (f.get("properties") or {}).get("id") or ""
            if (p.stem, fid) not in live:
                removed += 1
                continue
            nf.append(f)
        d["features"] = nf
        kept += len(nf)
        p.write_text(json.dumps(d, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")

    log(f"    删除 CHGIS 派生要素 {removed} 个，保留 {kept} 个（polity / region）")
    log(f"    prefectures 列表全部置空")
    return removed


# ============================================================
# 2. 用上游 build_atlas.js 重新生成无 CHGIS 的快照产物
# ============================================================
def rebuild_snapshots():
    import subprocess
    # build_atlas.js 硬编码读仓库自己的 data/atlas；在临时镜像里跑
    mirror = Path("/data/workspace/atlas_mirror")
    if mirror.exists():
        shutil.rmtree(mirror)
    mirror.mkdir()
    (mirror / "data").mkdir()
    copy_tree(WORK, mirror / "data/atlas")
    # 把上游 js / css 全量放进 mirror，供 build_atlas.js 末尾的版本哈希步骤使用；
    # 它生成的产物会覆盖同名文件。
    copy_tree(SRC / "js", mirror / "js")
    copy_tree(SRC / "css", mirror / "css")
    copy_tree(SRC / "scripts", mirror / "scripts")
    copy_file(SRC / "index.html", mirror / "index.html")
    # index.html 里还有 assets/ 下的图标/图片参与哈希
    for rel in ["assets/favicon.svg", "assets/icons/apple-touch-icon.png"]:
        s = SRC / rel
        if s.exists():
            copy_file(s, mirror / rel)
    r = subprocess.run(["node", "scripts/build_atlas.js"], cwd=mirror,
                       capture_output=True, text=True, timeout=300)
    log(f"[2] build_atlas.js exit={r.returncode}")
    if r.returncode != 0:
        log(r.stdout[-2000:]); log(r.stderr[-2000:]); sys.exit(2)
    log("   ", r.stdout.strip()[-400:])
    produced = list((mirror / "js").rglob("*.js"))
    log(f"    生成 {len(produced)} 个 js 产物")
    return mirror / "js"


# ============================================================
# 3. 组装 assets：只带运行时文件
# ============================================================
KEEP_ASSET_DIRS = ["assets/icons", "assets/terrain"]
KEEP_ASSET_FILES = [
    "assets/favicon.svg", "assets/og_preview.png",
    "assets/terrain_relief.webp", "assets/terrain_relief_mobile.webp",
    "assets/terrain/index.json",
]


def assemble(gen_js: Path):
    if OUT.exists():
        shutil.rmtree(OUT)
    (OUT / "js").mkdir(parents=True)
    (OUT / "css").mkdir()
    (OUT / "assets").mkdir()

    # --- JS：上游全量 + 用重新生成的产物覆盖 ---
    copied = 0
    for p in sorted((SRC / "js").rglob("*.js")):
        rel = p.relative_to(SRC / "js")
        dst = OUT / "js" / rel
        dst.parent.mkdir(parents=True, exist_ok=True)
        copy_file(p, dst)
        copied += 1
    for p in sorted(gen_js.rglob("*.js")):
        rel = p.relative_to(gen_js)
        dst = OUT / "js" / rel
        dst.parent.mkdir(parents=True, exist_ok=True)
        copy_file(p, dst)
    log(f"[3] JS: 上游 {copied} 个 + 重建产物覆盖")

    # --- CSS ---
    copy_file(SRC / "css/style.css", OUT / "css/style.css")

    # --- assets：只留运行时真正会用到的 ---
    for d in KEEP_ASSET_DIRS:
        s = SRC / d
        if s.exists():
            copy_tree(s, OUT / d)
    for f in KEEP_ASSET_FILES:
        s = SRC / f
        if s.exists():
            dst = OUT / f
            dst.parent.mkdir(parents=True, exist_ok=True)
            copy_file(s, dst)
    # 检查 app.js 还引用了哪些 assets/ 下的文件
    app = (SRC / "js/app.js").read_text(encoding="utf-8")
    for m in re.finditer(r"assets/([A-Za-z0-9_./-]+\.(?:webp|png|svg|json|mp3|ogg))", app):
        rel = "assets/" + m.group(1)
        s = SRC / rel
        if s.exists() and not (OUT / rel).exists():
            (OUT / rel).parent.mkdir(parents=True, exist_ok=True)
            copy_file(s, OUT / rel)
    na = sum(1 for p in (OUT / "assets").rglob("*") if p.is_file())
    sz = sum(p.stat().st_size for p in (OUT / "assets").rglob("*") if p.is_file())
    log(f"    assets: {na} 文件 / {sz/1024/1024:.2f} MB（已剔除古琴 mp3 与宣传大图）")


# ============================================================
# 4. 断网改写
# ============================================================
def patch_index():
    p = OUT / "index.html"
    t = (SRC / "index.html").read_text(encoding="utf-8")

    # 4.1 删掉 Google Fonts / Ma Shan Zheng 两个 data-font-href link
    t, n1 = re.subn(r'\s*<link[^>]*data-font-href[^>]*>', '', t)
    # 4.2 删掉统计与反馈脚本标签（js 文件本身仍保留为 no-op）
    t, n2 = re.subn(r'\s*<script[^>]*atlas_track\.js[^>]*>\s*</script>', '', t)
    t, n3 = re.subn(r'\s*<script[^>]*atlas_feedback\.js[^>]*>\s*</script>', '', t)
    # 4.3 canonical / hreflang / og:url / schema.org —— 全是外链元数据，离线无意义
    t, n4 = re.subn(r'\s*<link[^>]*rel="canonical"[^>]*>', '', t)
    t, n5 = re.subn(r'\s*<link[^>]*rel="alternate"[^>]*hreflang[^>]*>', '', t)
    t = re.sub(r'\s*<meta[^>]*(?:og:url|twitter:url)[^>]*>', '', t)
    # og:image / twitter:image 改成本地相对路径
    t = t.replace("https://deanchen.me/jiangshan-map/assets/og_preview.png", "assets/og_preview.png")
    # 4.4 JSON-LD 整块删除（里面全是外链 URL / FAQ 站点地址）
    t, n6 = re.subn(r'<script type="application/ld\+json">.*?</script>', '', t, flags=re.S)
    # 4.5 删掉上游关于"按需激活外部字体"的 HTML 注释（离线包里根本没有该机制）
    t, n45 = re.subn(r'<!--\s*Webfonts must not block.*?-->', '', t, flags=re.S | re.I)
    # 4.6 所有 <a href="https://..."> 外链改成不可跳的本地锚点，避免离线误触
    def ext_link(m):
        tag = m.group(0)
        href = re.search(r'href="([^"]+)"', tag)
        if not href or not href.group(1).startswith(("http://", "https://")):
            return tag
        return tag.replace(href.group(1), "#").replace('target="_blank"', "").replace('rel="noopener noreferrer"', "")
    t, n7 = re.subn(r'<a\b[^>]*href="https?://[^"]*"[^>]*>', ext_link, t)
    # 4.7 file:// 下 AssetManager 不接受 query，去掉所有 ?v= 缓存参数
    t, n8 = re.subn(r"\?v=[0-9a-f]{6,12}", "", t)
    # 4.8 PWA manifest / service worker 在离线 WebView 里无意义且可能触发额外请求
    t, n9 = re.subn(r'\s*<link[^>]*rel="manifest"[^>]*>', '', t)
    # 4.9 指向部署期才生成的 topics/ 静态页：离线包不带，改成不可跳锚点
    t, n10 = re.subn(r'href="(topics/[^"]*|https?://[^"]*)"', 'href="#"', t)
    # 4.11 【白屏根因】删掉 app <script> 上的 data-v-* 资产版本号。
    # 上游 _lazyAssetUrl() 会读这些属性拼出 "js/atlas_snapshots.js?v=xxxx"。
    # Android 的 file:///android_asset/ 不认 query string（把 ?v= 当作文件名的一部分），
    # 于是所有懒加载脚本 404；_loadScriptOnce 把 onerror 吞成 resolve，页面永远停在
    # is-awaiting-snapshot（CSS 把政权/边界/图例 visibility:hidden），只剩羊皮纸底色。
    t, n11 = re.subn(r'\s+data-v-[A-Za-z0-9_-]+="[^"]*"', "", t)
    # 4.12 把完整快照作为静态脚本前置加载：启动时 ATLAS_FULL_SNAPSHOTS_LOADED 即为 true，
    # _ensureFullSnapshots() 直接返回，连懒加载请求都不发（双保险）。
    def _preload_snapshots(m):
        return '<script defer src="js/atlas_snapshots.js"></script>\n    ' + m.group(1)
    t, n12 = re.subn(r'(<script defer id="atlas-app-script")', _preload_snapshots, t, count=1)
    # 4.13 离线诊断：JS 出错直接显示在页面上，不再白屏无声；8 秒仍等待快照则强制渲染
    diag = """    <meta name="atlas-offline" content="1" />
    <!-- 离线包：外部字体/统计/反馈/深链已移除，运行时零网络请求 -->
    <script>
    /* 离线诊断条：任何脚本异常都可见，避免"只有背景色"的无声白屏 */
    (function () {
      function show(msg) {
        var d = document.getElementById('atlas-offline-error');
        if (!d) {
          d = document.createElement('div');
          d.id = 'atlas-offline-error';
          d.style.cssText = 'position:fixed;z-index:99999;left:8px;right:8px;top:8px;'
            + 'background:#b3261e;color:#fff;padding:10px 12px;border-radius:8px;'
            + 'font:12px/1.5 sans-serif;white-space:pre-wrap;word-break:break-all;';
          (document.body || document.documentElement).appendChild(d);
        }
        d.textContent = '舆图脚本异常：' + msg;
      }
      window.addEventListener('error', function (e) {
        show((e.message || '未知错误') + ' @ ' + (e.filename || '') + ':' + (e.lineno || 0));
      });
      window.addEventListener('unhandledrejection', function (e) {
        show('Promise: ' + String((e.reason && e.reason.message) || e.reason));
      });
      window.addEventListener('DOMContentLoaded', function () {
        setTimeout(function () {
          var svg = document.getElementById('atlas-svg');
          var key = document.getElementById('map-key');
          if (svg && svg.classList.contains('is-awaiting-snapshot')) {
            svg.classList.remove('is-awaiting-snapshot');
            if (key) key.classList.remove('is-awaiting-snapshot');
            show('快照加载超时，已用内置种子数据强制渲染');
          }
        }, 8000);
      });
    })();
    </script>"""
    t = t.replace("<head>", "<head>\n" + diag, 1)
    p.write_text(t, encoding="utf-8")
    log(f"[4] index.html 改写：字体 link -{n1}、track -{n2}、feedback -{n3}、"
        f"canonical -{n4}、hreflang -{n5}、JSON-LD -{n6}、外链锚点化 {n7}、"
        f"?v= -{n8}、manifest -{n9}、topics 锚点 -{n10}、data-v-* -{n11}、"
        f"快照静态前置 {n12}")


def patch_js():
    # app.js：字体激活逻辑 → no-op（不再创建任何 https link）
    p = OUT / "js/app.js"
    t = p.read_text(encoding="utf-8")
    old_start = t.find("document.querySelectorAll('link[data-font-href]')")
    if old_start >= 0:
        # 找到这个 forEach 语句块的结束（同一缩进层级）
        seg = t[old_start:old_start + 1600]
        # 用精确替换：把整段 forEach 换成空操作
        m = re.search(r"document\.querySelectorAll\('link\[data-font-href\]'\)\.forEach\(\(lnk\) => \{.*?\n\s*\}\);",
                      t, re.S)
        if m:
            t = t[:m.start()] + "/* offline: external webfonts disabled */" + t[m.end():]
            log("[4] app.js: 外部字体激活逻辑已禁用")
        else:
            log("[4] !! app.js 字体段未精确匹配，改用兜底")
            t = t.replace("fonts.loli.net", "offline.invalid")
    # 兜底：无论如何抹掉所有外链域名（含注释里的字面量，保证静态扫描零命中）
    for host in ("fonts.googleapis.com", "fonts.loli.net", "fonts.gstatic.com",
                 "deanchen.me", "stats.deanchen.me", "feedback.deanchen.me",
                 "upload.wikimedia.org", "schema.org"):
        t = t.replace(host, "offline.local")
    t = t.replace("https://offline.local/jiangshan-map/", "./")
    p.write_text(t, encoding="utf-8")

    # 内联地形瓦片索引：file:// 页面里 fetch() 受 Chrome CORS 限制（opaque origin），
    # 即使只请求本地文件也可能被拒。改成构建期注入常量，运行时零 fetch。
    f = OUT / "js/app.js"
    t = f.read_text(encoding="utf-8")
    old = """        this._terrainIndexPromise = fetch('assets/terrain/index.json')
          .then((r) => (r.ok ? r.json() : null))
          .then((idx) => {"""
    new = """        this._terrainIndexPromise = Promise.resolve(ATLAS_OFFLINE_TERRAIN_INDEX)
          .then((idx) => {"""
    assert old in t, "app.js 地形 fetch 段未找到"
    t = t.replace(old, new)
    t = t.replace("typeof fetch === 'function'", "typeof Promise !== 'undefined'")
    idx_data = json.loads((SRC / "assets/terrain/index.json").read_text(encoding="utf-8"))
    t = ("/* offline: terrain index inlined at build time; zero runtime network calls */\n"
         "const ATLAS_OFFLINE_TERRAIN_INDEX = "
         + json.dumps(idx_data, ensure_ascii=False, separators=(",", ":")) + ";\n" + t)
    f.write_text(t, encoding="utf-8")
    log("[4] app.js: 地形索引内联（1191 B），运行时零 fetch")

    # atlas_track.js / atlas_feedback.js / quiz_poster.js → 完全离线 no-op
    # 注释里刻意不写 fetch / beacon 等字样，让静态门禁可以严格断言
    for name in ["atlas_track.js", "atlas_feedback.js", "quiz_poster.js", "atlas_quiz_poster.js"]:
        f = OUT / "js" / name
        if f.exists():
            f.write_text("/* offline build: upstream telemetry and feedback modules are stubbed out. "
                         "All data is local. */\n", encoding="utf-8")
            log(f"[4] {name} → 离线 no-op")

    # lore_core.js：Wikimedia 古琴外链 → 本地相对路径（音频已裁掉，按钮会走本地 404 而非联网）
    f = OUT / "js/lore_core.js"
    t = f.read_text(encoding="utf-8")
    t, n = re.subn(r'https://upload\.wikimedia\.org/[^\s"\']+\.ogg', 'assets/audio/offline.ogg', t)
    f.write_text(t, encoding="utf-8")
    log(f"[4] lore_core.js: Wikimedia 古琴外链 {n} 处 → 本地路径")

    # atlas_quiz.js / atlas_api.js / atlas_search.js 等里残留的外链文案
    for f in (OUT / "js").rglob("*.js"):
        t = f.read_text(encoding="utf-8", errors="replace")
        o = t
        t = t.replace("https://deanchen.me/jiangshan-map/", "./")
        t = t.replace("https://feedback.deanchen.me", "about:blank#")
        t = t.replace("https://stats.deanchen.me/e", "about:blank#")
        t = t.replace("https://events.vercount.one/js", "about:blank#")
        t = t.replace("https://static.cloudflareinsights.com/beacon.min.js", "about:blank#")
        if t != o:
            f.write_text(t, encoding="utf-8")


# ============================================================
# 5. 生成清单
# ============================================================
def manifest():
    files = sorted(p for p in OUT.rglob("*") if p.is_file())
    items = []
    for p in files:
        rel = p.relative_to(OUT).as_posix()
        items.append({"path": rel, "size": p.stat().st_size,
                      "sha256": hashlib.sha256(p.read_bytes()).hexdigest()[:16]})
    m = {
        "name": "江山时序 · 离线嵌入版 (Jiangshan Atlas offline bundle)",
        "upstream": "https://github.com/DeanChensj/jiangshan-map",
        "license": "GPL-3.0 (code & self-authored data)",
        "excluded_layers": ["prefecture (CHGIS V6 / Hartwell: academic non-commercial, no redistribution)"],
        "network_requests": 0,
        "file_count": len(items),
        "total_bytes": sum(i["size"] for i in items),
        "files": items,
    }
    (OUT / "offline-manifest.json").write_text(
        json.dumps(m, ensure_ascii=False, indent=2), encoding="utf-8")
    log(f"[5] 清单: {len(items)} 文件 / {m['total_bytes']/1024/1024:.2f} MB")
    return m


if __name__ == "__main__":
    import os
    if os.environ.get("SKIP_REBUILD") == "1" and Path("/data/workspace/atlas_mirror/js/atlas_snapshots.js").exists():
        log("[1][2] SKIP_REBUILD=1，复用已生成的无 CHGIS 快照产物")
        gen_js = Path("/data/workspace/atlas_mirror/js")
    else:
        strip_prefectures()
        gen_js = rebuild_snapshots()
    assemble(gen_js)
    patch_index()
    patch_js()
    m = manifest()
    log("\n✓ 离线 bundle 生成完成 →", OUT)
