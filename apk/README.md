# apk/

本目录由 GitHub Actions 在构建成功后写入 `app-release.apk`。

**注意**：本源码包刻意不带 APK。仓库里现存的 v2.7.0 安装包存在舆图白屏问题
（懒加载 URL 带 `?v=` 导致 file:// 下 404），装上去会看到一片空白。
v2.7.1 已修复，请执行 `bash tools/push_ab.sh` 让 CI 重新编译并回传新 APK，
或到 Releases / Actions Artifacts 下载 `SupperCalculator-v2.7.1-apk`。

本地构建：`gradle test assembleRelease`，产物在 `app/build/outputs/apk/release/`。
