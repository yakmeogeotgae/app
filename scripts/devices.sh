#!/usr/bin/env bash
# 병렬 세션마다 전용 기기를 정한다. 출력은 워크트리의 .review/device.env에 그대로 저장한다.
# 사용: scripts/devices.sh ios <슬롯 번호>      → yak-ios-<번호> 시뮬레이터(iPhone 17)가 없으면 만든다
#       scripts/devices.sh android <슬롯 번호>  → yak_pixel 에뮬레이터를 포트 5554+2*(번호-1)로 쓴다
# scripts/check.sh와 scripts/shot.sh는 .review/device.env가 있으면 그 기기를 쓴다.
set -euo pipefail

if [ $# -ne 2 ]; then
  echo "사용: scripts/devices.sh <ios|android> <슬롯 번호>" >&2
  exit 2
fi
platform=$1 slot=$2

case "$platform" in
  ios)
    name="yak-ios-$slot"
    udid=$(xcrun simctl list devices -j | python3 -c '
import json, sys
name = sys.argv[1]
for runtime, devices in json.load(sys.stdin)["devices"].items():
    for d in devices:
        if d["name"] == name and d.get("isAvailable", True):
            print(d["udid"]); sys.exit()' "$name")
    if [ -z "$udid" ]; then
      runtime=$(xcrun simctl list runtimes -j | python3 -c '
import json, sys
rs = [r for r in json.load(sys.stdin)["runtimes"] if r["platform"] == "iOS" and r["isAvailable"] and r["identifier"].rsplit("iOS-", 1)[-1].count("-") == 1]
print(sorted(rs, key=lambda r: [int(x) for x in r["version"].split(".")])[-1]["identifier"])')
      udid=$(xcrun simctl create "$name" com.apple.CoreSimulator.SimDeviceType.iPhone-17 "$runtime")
    fi
    echo "IOS_SIM_UDID=$udid"
    echo "IOS_SIM_NAME=$name"
    ;;
  android)
    port=$((5554 + 2 * (slot - 1)))
    echo "ANDROID_AVD=yak_pixel"
    echo "ANDROID_SERIAL=emulator-$port"
    echo "ANDROID_EMULATOR_PORT=$port"
    ;;
  *)
    echo "플랫폼은 ios, android 중 하나입니다" >&2
    exit 2
    ;;
esac
