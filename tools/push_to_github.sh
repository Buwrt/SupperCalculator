#!/usr/bin/env bash
# 把本目录的源码与 v2.6.0 标签推送到 Buwrt/SupperCalculator。
# 令牌只从环境变量读取，通过 http.extraHeader 传递，不写入 .git/config、不落盘。
set -euo pipefail

: "${GITHUB_TOKEN:?请先设置环境变量 GITHUB_TOKEN（具备 Buwrt/SupperCalculator 写权限的新令牌）}"

REPO="Buwrt/SupperCalculator"
cd "$(dirname "$0")/.."

# GitHub 的 git smart-HTTP 端点要求 Basic 认证（用户名 x-access-token，密码为令牌）
AUTH=$(printf 'x-access-token:%s' "$GITHUB_TOKEN" | base64 -w0)

echo "→ 推送源码到 $REPO (main)"
git -c "http.extraHeader=AUTHORIZATION: basic $AUTH" push origin main

echo "→ 创建/更新标签 v2.6.0"
git tag -f v2.6.0 >/dev/null

echo "→ 推送标签（触发 GitHub Actions 自动构建 APK 并发布 Release）"
git -c "http.extraHeader=AUTHORIZATION: basic $AUTH" push origin v2.6.0

cat <<'EOF'

✓ 已完成推送。

接下来：
  1) 打开仓库的 Actions 页，等待 "Build APK" 跑完（会执行 JVM 单测 + assembleRelease）
  2) 标签触发的 Release 会自动附带 .apk 文件
  3) 也可在 Actions 的 Artifacts 里直接下载 APK

提示：GitHub 默认允许 Actions 创建 Release；如被拒绝，
请在 仓库 Settings → Actions → General → Workflow permissions 勾选 Read and write permissions。
EOF
