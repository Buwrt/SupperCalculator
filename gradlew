#!/usr/bin/env bash
# 精简版 Gradle Wrapper 启动器。
# 注意：gradle-wrapper.jar 为二进制文件，未随源码压缩包分发，需先生成一次。
set -euo pipefail

APP_HOME="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
JAR="$APP_HOME/gradle/wrapper/gradle-wrapper.jar"

if [[ ! -f "$JAR" ]]; then
    cat >&2 <<'EOF'
缺少 gradle/wrapper/gradle-wrapper.jar（二进制文件未随源码分发）。

任选一种方式补齐：
  1) gradle wrapper --gradle-version 8.9
  2) 用 Android Studio 打开本目录，Gradle Sync 会自动生成
  3) 不用 wrapper，直接执行：gradle test assembleRelease

GitHub Actions 使用 gradle/actions/setup-gradle，不依赖此 jar。
EOF
    exit 1
fi

exec java -classpath "$JAR" org.gradle.wrapper.GradleWrapperMain "$@"
