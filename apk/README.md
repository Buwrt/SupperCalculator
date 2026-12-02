# apk/

本目录由 GitHub Actions 在构建成功后写入 `app-release.apk`。

**本源码包刻意不带旧版 APK**：v2.6.6 的安装包没有「舆图」Tab，装上去会误以为融合失败。
执行 `bash tools/push_ab.sh` 后，脚本会等 CI 编译并把 **v2.7.0 的 APK** 回传到仓库根目录；
也可到 Releases / Actions Artifacts 下载 `SupperCalculator-v2.7.0-apk`。

本地构建：`gradle test assembleRelease`，产物在 `app/build/outputs/apk/release/`。
