#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
「确确实实离线」门禁 —— CI 在 gradle test 之前运行，任一 FAIL 即不出 APK。

检查对象：app/src/main/assets/atlas/ 下全部文件 + AndroidManifest + 快照产物。
不依赖 Android SDK，纯 Python；GitHub Actions 的 ubuntu-latest 自带 python3。
"""
from pathlib import Path
import re, json, sys, hashlib

ROOT = Path(__file__).resolve().parents[1]          # 脚本位于 <repo>/tools/，parents[1] 即仓库根
ATLAS = ROOT / "app/src/main/assets/atlas"
MANIFEST = ROOT / "app/src/main/AndroidManifest.xml"

PASS, FAIL = [], []


def check(name, ok, detail=""):
    (PASS if ok else FAIL).append(name)
    print(f"  {'PASS' if ok else 'FAIL'}  {name}" + (f"  [{detail}]" if detail else ""))


# 允许出现的 URL（XML 命名空间 / 纯文本署名，不会产生网络请求）
URL_WHITELIST = (
    "http://www.w3.org/2000/svg",
    "http://www.w3.org/1999/xhtml",
    "https://github.com/DeanChensj/jiangshan-map",   # 仅允许纯文本署名
)
BANNED_HOSTS = (
    "fonts.googleapis.com", "fonts.loli.net", "fonts.gstatic.com",
    "stats.deanchen.me", "feedback.deanchen.me", "deanchen.me/jiangshan-map",
    "events.vercount.one", "static.cloudflareinsights.com",
    "upload.wikimedia.org", "schema.org", "ogp.me", "twitter.com",
    "npc.gov.cn", "wikisource.org", "harvard.edu", "amap.com", "aliyun.com",
)
# navigator.modelContext 是浏览器内建 WebMCP 能力检测，不发起网络请求；
# 本地相对路径的 fetch（地形瓦片索引）由第 3 项单独验证，这里只抓外部调用。
NET_CALLS = re.compile(
    r"\b(?:XMLHttpRequest|sendBeacon|new\s+WebSocket|EventSource|importScripts\s*\()", re.I)
REMOTE_FETCH = re.compile(r"fetch\s*\(\s*['\"](?:https?:)?//", re.I)


def text_files():
    return sorted(p for p in ATLAS.rglob("*")
                  if p.is_file() and p.suffix in
                  (".html", ".js", ".css", ".json", ".webmanifest", ".svg", ".txt", ".md"))


def main():
    print("=== 离线舆图门禁 ===\n")
    if not ATLAS.exists():
        print("  FAIL  assets/atlas 不存在")
        sys.exit(1)

    files = sorted(p for p in ATLAS.rglob("*") if p.is_file())
    tfiles = text_files()
    print(f"  assets/atlas：{len(files)} 文件 / "
          f"{sum(p.stat().st_size for p in files)/1024/1024:.2f} MB / 文本 {len(tfiles)} 个\n")

    # ---- 1. 零网络权限 ----
    m = MANIFEST.read_text(encoding="utf-8")
    perms = re.findall(r"uses-permission[^>]*android:name=\"([^\"]+)\"", m)
    check("AndroidManifest 零 uses-permission", len(perms) == 0, str(perms))
    check("无 INTERNET 权限", "android.permission.INTERNET" not in m)
    check("无 ACCESS_NETWORK_STATE 权限", "ACCESS_NETWORK_STATE" not in m)

    # ---- 1.5 WebView 容器层（v2.7.2：彻底绕开 file://） ----
    kt_path = ROOT / "app/src/main/kotlin/com/code/suppercalculator/AtlasMapScreen.kt"
    kt = kt_path.read_text(encoding="utf-8") if kt_path.exists() else ""
    # 去掉注释再判定：文档注释里会解释「为什么不再用 file://」，不算代码
    kt_code = re.sub(r"/\*.*?\*/", "", kt, flags=re.S)
    kt_code = re.sub(r"//[^\n]*", "", kt_code)
    check("舆图页不再使用 file:///android_asset/",
          bool(kt) and "file:///android_asset" not in kt_code)
    check("使用 WebViewAssetLoader 标准 https 虚拟源",
          "WebViewAssetLoader" in kt and "appassets.androidplatform.net" in kt
          and "AssetsPathHandler" in kt)
    check("请求严格域名白名单且全部经 AssetLoader 映射",
          "uri.host == ATLAS_HOST" in kt
          and "assetLoader.shouldInterceptRequest(uri)" in kt
          and "blockedRef.incrementAndGet()" in kt)
    check("收紧 file/content 访问并尊重 viewport",
          all(s in kt for s in [
              "setAllowFileAccess(false)", "setAllowContentAccess(false)",
              "setAllowFileAccessFromFileURLs(false)",
              "setAllowUniversalAccessFromFileURLs(false)",
              "setUseWideViewPort(true)"]))
    check("WebView 控制台错误回显到页顶状态条",
          "onConsoleMessage" in kt and "jsError" in kt)

    # ---- 2. 外部 URL / 域名 ----
    bad_urls, bad_hosts, bad_calls = [], [], []
    for p in tfiles:
        t = p.read_text(encoding="utf-8", errors="replace")
        rel = p.relative_to(ATLAS).as_posix()
        for mm in re.finditer(r"https?://[^\s\"'<>\)]+", t):
            u = mm.group(0).rstrip(".,;")
            if not any(u.startswith(w) for w in URL_WHITELIST):
                bad_urls.append((rel, u[:100]))
        for h in BANNED_HOSTS:
            if h in t:
                bad_hosts.append((rel, h))
        for mm in NET_CALLS.finditer(t):
            line = t[:mm.start()].count("\n") + 1
            bad_calls.append((rel, line, mm.group(0)[:40]))
        for mm in REMOTE_FETCH.finditer(t):
            line = t[:mm.start()].count("\n") + 1
            bad_calls.append((rel, line, "remote fetch"))
    check("无白名单外的 http(s) URL", not bad_urls,
          f"{len(bad_urls)} 处，如 {bad_urls[:3]}")
    check("无被禁外部域名", not bad_hosts, f"{len(bad_hosts)} 处，如 {bad_hosts[:3]}")
    check("无外部网络调用（XHR/Beacon/WebSocket/远程 fetch）", not bad_calls,
          f"{len(bad_calls)} 处：{bad_calls[:4]}")

    # ---- 3. 运行时零 fetch（地形索引已构建期内联，规避 file:// 的 CORS 限制） ----
    app = (ATLAS / "js/app.js").read_text(encoding="utf-8")
    fetches = re.findall(r"fetch\s*\(", app)
    check("app.js 运行时零 fetch 调用", not fetches, str(fetches[:4]))
    check("地形瓦片索引已内联", "ATLAS_OFFLINE_TERRAIN_INDEX" in app
          and "tileSize" in app and "levels" in app)
    check("运行时不再依赖 fetch 能力检测", "typeof fetch ===" not in app)

    # ---- 4. 统计/反馈/字体脚本已被禁用 ----
    for name in ("atlas_track.js", "atlas_feedback.js", "quiz_poster.js"):
        p = ATLAS / "js" / name
        if p.exists():
            t = p.read_text(encoding="utf-8")
            check(f"{name} 为离线 no-op",
                  "fetch" not in t and "sendBeacon" not in t and "http" not in t.lower())
    idx = (ATLAS / "index.html").read_text(encoding="utf-8")
    check("index.html 无 data-font-href（外部字体）", "data-font-href" not in idx)
    check("index.html 不加载 atlas_track.js", "atlas_track.js" not in idx)
    check("index.html 不加载 atlas_feedback.js", "atlas_feedback.js" not in idx)
    check("index.html 带离线标记", 'name="atlas-offline"' in idx)
    # —— 白屏根因专项：file:///android_asset 不接受 query string ——
    # app.js 的 _lazyAssetUrl() 会读 data-v-* 拼出 "js/xxx.js?v=abc"，
    # Android AssetManager 把 ?v= 当文件名一部分 → 404 → 页面永远停在
    # is-awaiting-snapshot（CSS visibility:hidden），只剩羊皮纸底色。
    check("index.html 无 data-v-* 资产版本号（懒加载 URL 不带 ?v=）",
          not re.search(r'data-v-[A-Za-z0-9_-]+=', idx),
          str(re.findall(r'data-v-[A-Za-z0-9_-]+=', idx)[:3]))
    check("js/atlas_snapshots.js 已静态前置加载",
          re.search(r'<script[^>]+src="js/atlas_snapshots\.js"', idx) is not None)
    check("存在离线诊断条（JS 出错可见，不再无声白屏）",
          "atlas-offline-error" in idx and "window.addEventListener('error'" in idx)
    check("存在等待快照超时兜底", "is-awaiting-snapshot" in idx
          and "快照加载超时" in idx)
    check("index.html 无 canonical / hreflang 外链",
          'rel="canonical"' not in idx and "hreflang" not in idx)
    check("index.html 无 JSON-LD 外链块", "application/ld+json" not in idx)
    check("index.html 无可跳外链 href", not re.search(r'href="https?://', idx))

    # ---- 5. 所有本地引用都有实体文件 ----
    missing = []
    for mm in re.finditer(r'(?:src|href|data-href|data-href-mobile)="([^"#?]+)', idx):
        u = mm.group(1).split("?")[0]
        if u.startswith(("http://", "https://", "//", "mailto:", "#", "data:")):
            continue
        if not (ATLAS / u).exists():
            missing.append(u)
    check("index.html 引用的本地资源全部存在", not missing, str(missing[:6]))

    # 懒加载 js 路径
    lazy_missing = []
    for p in (ATLAS / "js").rglob("*.js"):
        t = p.read_text(encoding="utf-8", errors="replace")
        for mm in re.finditer(r"['\"](js/[A-Za-z0-9_./-]+\.js)['\"]", t):
            rel = mm.group(1)
            if not (ATLAS / rel).exists():
                lazy_missing.append(rel)
    check("所有懒加载 js 路径都有实体文件", not lazy_missing,
          str(list(dict.fromkeys(lazy_missing))[:6]))

    # ---- 6. CHGIS 图层已剔除 ----
    snap = (ATLAS / "js/atlas_snapshots.js").read_text(encoding="utf-8")
    nonempty = re.findall(r"prefectures\s*:\s*\[[^\]]+\]", snap)
    check("atlas_snapshots.js 无 prefecture 几何（数组全空）", not nonempty,
          f"{len(nonempty)} 个非空")
    check("atlas_snapshots.js 不含 CHGIS 字样", "CHGIS" not in snap)
    check("离线包不含 data/atlas 源 GeoJSON",
          not any(p.suffix == ".geojson" for p in files))
    check("离线包不含郡州府基线文件",
          not any("prefecture_baseline" in p.name for p in files))

    # ---- 7. 体积与非运行时资源 ----
    check("离线包不含 mp3 音频", not any(p.suffix == ".mp3" for p in files))
    check("离线包总体积 < 30 MB",
          sum(p.stat().st_size for p in files) < 30 * 1024 * 1024,
          f"{sum(p.stat().st_size for p in files)/1024/1024:.2f} MB")

    # ---- 8. 清单完整性 ----
    mf = ATLAS / "offline-manifest.json"
    check("存在 offline-manifest.json", mf.exists())
    if mf.exists():
        data = json.loads(mf.read_text(encoding="utf-8"))
        declared = {x["path"]: x["sha256"] for x in data["files"]}
        actual = {p.relative_to(ATLAS).as_posix():
                  hashlib.sha256(p.read_bytes()).hexdigest()[:16]
                  for p in files if p != mf}
        mismatch = [k for k, v in actual.items()
                    if declared.get(k) != v]
        check("清单 sha256 与实体文件一致", not mismatch, str(mismatch[:4]))
        check("清单声明 network_requests = 0", data.get("network_requests") == 0)

    print(f"\n========================================================\n"
          f"结果: {len(PASS)} PASS / {len(FAIL)} FAIL\n"
          f"========================================================")
    if FAIL:
        print("失败项:", ", ".join(FAIL))
        sys.exit(1)
    sys.exit(0)


if __name__ == "__main__":
    main()
