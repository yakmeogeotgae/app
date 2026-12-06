#!/usr/bin/env bash
# 켜 둔 시뮬레이터(에뮬레이터)의 화면을 찍는다. 앱을 그 화면까지 띄운 뒤 실행한다.
# 사용: scripts/shot.sh <ios|android> <화면 ID> <light|dark|large>
# 기기: .review/device.env의 IOS_SIM_UDID, ANDROID_SERIAL. 없으면 켜 둔 시뮬레이터, 연결된 에뮬레이터.
# 결과: .review/shots/<ios|android>-<화면 ID>-<모드>.png
# 모드를 바꾸고 잠깐 기다린 뒤 찍고, 끝나면 화이트와 기본 글자 크기로 돌린다.
set -euo pipefail

if [ $# -ne 3 ]; then
  echo "사용: scripts/shot.sh <ios|android> <화면 ID> <light|dark|large>" >&2
  exit 2
fi
platform=$1 screen=$2 mode=$3
root=$(git rev-parse --show-toplevel)
# 병렬 세션은 전용 기기를 쓴다(scripts/devices.sh).
if [ -f "$root/.review/device.env" ]; then
  set -a
  . "$root/.review/device.env"
  set +a
fi
sim=${IOS_SIM_UDID:-booted}
out="$root/.review/shots/$platform-$screen-$mode.png"
mkdir -p "$(dirname "$out")"

case "$platform" in
  ios)
    if [ -z "${DEVELOPER_DIR:-}" ] && xcode-select -p 2>/dev/null | grep -q CommandLineTools; then
      export DEVELOPER_DIR=/Applications/Xcode.app/Contents/Developer
    fi
    case "$mode" in
      light) xcrun simctl ui "$sim" appearance light; xcrun simctl ui "$sim" content_size large ;;
      dark) xcrun simctl ui "$sim" appearance dark; xcrun simctl ui "$sim" content_size large ;;
      large) xcrun simctl ui "$sim" appearance light; xcrun simctl ui "$sim" content_size extra-extra-large ;;
      *) echo "모드는 light, dark, large 중 하나입니다" >&2; exit 2 ;;
    esac
    sleep 1.5
    xcrun simctl io "$sim" screenshot "$out" >/dev/null
    xcrun simctl ui "$sim" appearance light
    xcrun simctl ui "$sim" content_size large
    ;;
  android)
    adb_bin=${ANDROID_HOME:-$HOME/Library/Android/sdk}/platform-tools/adb
    adb() { if [ -n "${ANDROID_SERIAL:-}" ]; then "$adb_bin" -s "$ANDROID_SERIAL" "$@"; else "$adb_bin" "$@"; fi; }
    case "$mode" in
      light) adb shell cmd uimode night no; adb shell settings put system font_scale 1.0 ;;
      dark) adb shell cmd uimode night yes; adb shell settings put system font_scale 1.0 ;;
      large) adb shell cmd uimode night no; adb shell settings put system font_scale 1.3 ;;
      *) echo "모드는 light, dark, large 중 하나입니다" >&2; exit 2 ;;
    esac
    sleep 1.5
    adb exec-out screencap -p >"$out"
    adb shell cmd uimode night no
    adb shell settings put system font_scale 1.0
    ;;
  *)
    echo "플랫폼은 ios, android 중 하나입니다" >&2
    exit 2
    ;;
esac

echo "$out"
