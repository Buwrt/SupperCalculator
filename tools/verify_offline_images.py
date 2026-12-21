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

    # ---- 3. 应用层：零 WebView 残留 ----
    kt = SCREEN.read_text(encoding="utf-8") if SCREEN.exists() else ""
    kt_code = re.sub(r"/\*.*?\*/", "", kt, flags=re.S)
    kt_code = re.sub(r"//[^\n]*", "", kt_code)
    for bad in ["WebView", "WebViewAssetLoader", "loadUrl(", "shouldInterceptRequest",
                "setBlockNetworkLoads", "file:///android_asset"]:
        check(f"舆图页无 {bad} 残留（代码）", bad not in kt_code)
    check("舆图页使用 BitmapFactory 解码本地图片",
          "BitmapFactory.decodeStream" in kt_code)
    check("舆图页从 assets/atlas_img 读取", "atlas_img/" in kt_code)
    check("舆图页提供时间轴切朝", "Slider(" in kt_code and "jumpToYear" not in kt_code)

    g = GRADLE.read_text(encoding="utf-8") if GRADLE.exists() else ""
    check("build.gradle.kts 已移除 androidx.webkit", "androidx.webkit" not in g)

    print(f"\n========================================================\n"
          f"结果: {len(PASS)} PASS / {len(FAIL)} FAIL\n"
          f"========================================================")
    if FAIL:
        print("失败项: " + "; ".join(FAIL))
        sys.exit(1)


if __name__ == "__main__":
    main()
