#!/usr/bin/env bash
# Tilo Android 构建入口（原生 Gradle 工具链，不使用 Docker）
# 用法：scripts/android-build.sh {assembleDebug|test|lint|clean} [gradle args...]
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
# shellcheck disable=SC1091
source "$SCRIPT_DIR/android-env.sh"
cd "$TILO_PROJECT_ROOT"

cmd="${1:-assembleDebug}"
if [ "$#" -gt 0 ]; then shift; fi

if [ ! -x ./gradlew ]; then
  echo "未找到可执行 ./gradlew（M0-T1 Gradle Wrapper 尚未生成）" >&2
  exit 2
fi

case "$cmd" in
  assembleDebug) ./gradlew :app:assembleDebug "$@" ;;
  test)          ./gradlew test "$@" ;;
  lint)          ./gradlew lint "$@" ;;
  clean)         ./gradlew clean "$@" ;;
  *)
    echo "用法: $0 {assembleDebug|test|lint|clean} [gradle args...]" >&2
    exit 2
    ;;
esac
