#!/usr/bin/env bash
# ============================================================
# 一键把 AB 融合版推到 GitHub，并让 Actions 编译出新 APK
# ============================================================
# 用法：
#   export GITHUB_TOKEN="<新建的细粒度令牌：仅本仓库 Contents 读写、带过期时间>"
#   bash tools/push_ab.sh
#
# 前置：把本源码包解压到一个目录，脚本所在目录即包根。
# 流程：clone 当前 main → 用本包覆盖 → 提交 → push → 等 CI → 打 tag → 发 Release → 拉回 APK
# ============================================================
set -euo pipefail

: "${GITHUB_TOKEN:?请先 export GITHUB_TOKEN=<新令牌>}"

REPO="Buwrt/SupperCalculator"
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
WORK="${ROOT}/.push_ab_work"
VERSION="2.7.0"
TAG="v${VERSION}"

echo "==> 源码包根目录: ${ROOT}"
echo "==> 离线门禁自检"
python3 "${ROOT}/tools/verify_offline_atlas.py"
echo

echo "==> 拉取当前 main"
rm -rf "${WORK}"
git clone --depth=1 --quiet "https://github.com/${REPO}.git" "${WORK}"

echo "==> 用本包覆盖（保留 .git）"
# 先删掉旧的人文数据与配置，避免残留
for f in app/src/main/kotlin/com/code/suppercalculator/HumanitiesCatalog.kt \
         app/src/main/kotlin/com/code/suppercalculator/MainActivity.kt \
         app/build.gradle.kts .github/workflows/build-apk.yml; do
  rm -f "${WORK}/${f}"
done
cp -r "${ROOT}/app/." "${WORK}/app/"
cp -r "${ROOT}/tools/." "${WORK}/tools/"
cp -r "${ROOT}/.github/." "${WORK}/.github/"
cp "${ROOT}/ATTRIBUTION.md" "${ROOT}/离线说明.md" "${WORK}/"

cd "${WORK}"
git config user.name  "yuanbao"
git config user.email "yuanbao@local"
git add -A
if git diff --cached --quiet; then
  echo "!! 没有任何变更，检查覆盖是否生效"; exit 1
fi
git commit -q -m "feat(v${VERSION}): 离线历史舆图 + 2704 条历史地理事实（AB 融合） [skip ci]

- 新增第 6 个 Tab「舆图」：内嵌 193 文件 / 14.35MB 完全离线交互历史地图
- A 层：HumanitiesCatalog 追加 2704 条（编年大事/定点史事/疆域阶段/名关/人物/地名/年号/政权/史源/走廊），全库 4072 条、48 册
- B 层：剥离 CHGIS 郡州府图层，剔除全部外部字体/统计/反馈/深链，重建无网络快照
- 离线四层保证：Manifest 零权限 + WebView 白名单拦截 + 构建期剔除 + CI 门禁
- 前 5 个 Tab 与人文页样式一字未改"

echo "==> 推送 main（[skip ci] 避免立即重复触发，随后手动 dispatch）"
# 令牌只通过本次命令的 -c 参数传递，绝不写入 .git/config、不落盘
AUTH="$(printf 'git:%s' "$GITHUB_TOKEN" | base64 -w0)"
git -c "http.extraHeader=AUTHORIZATION: basic ${AUTH}" push -q origin main

echo "==> 触发 Build APK（workflow_dispatch）"
curl -fsS -X POST \
  -H "Authorization: Bearer ${GITHUB_TOKEN}" \
  -H "Accept: application/vnd.github+json" \
  "https://api.github.com/repos/${REPO}/actions/workflows/build-apk.yml/dispatches" \
  -d '{"ref":"main"}' > /dev/null

echo "==> 等待 CI（门禁 + 单测 + 打包 + APK 回传）"
for i in $(seq 1 60); do
  sleep 15
  RUN="$(curl -fsS -H "Authorization: Bearer ${GITHUB_TOKEN}" \
        -H "Accept: application/vnd.github+json" \
        "https://api.github.com/repos/${REPO}/actions/runs?per_page=1" \
        | python3 -c 'import sys,json;r=json.load(sys.stdin)["workflow_runs"][0];print(r["status"],r.get("conclusion") or "",r["id"])')"
  echo "  [${i}] ${RUN}"
  case "${RUN}" in
    "completed success"*) break ;;
    "completed"*) echo "!! CI 失败，请到 Actions 页看日志"; exit 2 ;;
  esac
done

echo "==> 打标签 ${TAG} 并发布 Release"
git tag -f "${TAG}" HEAD
git -c "http.extraHeader=AUTHORIZATION: basic ${AUTH}" push -q -f origin "refs/tags/${TAG}"
curl -fsS -X POST \
  -H "Authorization: Bearer ${GITHUB_TOKEN}" \
  -H "Accept: application/vnd.github+json" \
  "https://api.github.com/repos/${REPO}/actions/workflows/build-apk.yml/dispatches" \
  -d "{\"ref\":\"${TAG}\"}" > /dev/null || true

echo "==> 拉回新 APK"
for i in $(seq 1 30); do
  sleep 15
  git fetch -q origin main
  if ! git diff --quiet HEAD origin/main -- apk/app-release.apk; then
    git checkout origin/main -- apk/app-release.apk
    cp apk/app-release.apk "${ROOT}/超级计算器_v${VERSION}_离线舆图版.apk"
    echo "✓ 新 APK: ${ROOT}/超级计算器_v${VERSION}_离线舆图版.apk"
    sha256sum "${ROOT}/超级计算器_v${VERSION}_离线舆图版.apk"
    exit 0
  fi
  echo "  [${i}] 等待 APK 回传…"
done
echo "!! APK 未回传，请到 Actions 页检查 Commit APK 步骤"
exit 3
