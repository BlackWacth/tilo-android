#!/usr/bin/env bash
# Tilo Android 原生构建环境加载脚本（不使用 Docker）
# 用法：source scripts/android-env.sh 或在 android-build.sh 内引用。
# 公共工具链位置：/vol1/1000/works/tools/android/（JDK 21 + Android SDK + Gradle 8.14.9）

_tilo_android_env="${TILO_ANDROID_TOOLCHAIN_ENV:-/vol1/1000/works/tools/android/env.sh}"
if [ ! -f "$_tilo_android_env" ]; then
  echo "缺少 Android 工具链环境文件: $_tilo_android_env" >&2
  echo "请先按 docs/BUILD.md 部署 /vol1/1000/works/tools/android/" >&2
  return 1 2>/dev/null || exit 1
fi

# shellcheck disable=SC1090
source "$_tilo_android_env"

TILO_PROJECT_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
export TILO_PROJECT_ROOT
