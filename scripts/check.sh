#!/usr/bin/env bash
# 로컬과 CI가 함께 쓰는 검사.
# 사용: scripts/check.sh [all|lint|ios|android]   (기본 all)
# - lint: 앱 규칙 검사(scripts/lint_ui.py, 뷰모델 실패 분기의 테스트 검사 lint_vm_tests.py,
#   한도 상수의 경계 테스트 검사 lint_limit_tests.py,
#   동작 줄이기 테스트 검사 lint_motion_tests.py, 지금 티켓의 수용 기준 테스트 검사 lint_ac_tests.py 포함)와
#   다섯 검사의 테스트
# - ios: SwiftFormat 검사, Release Team ID 검사의 테스트, XcodeGen, xcodebuild test (ios/project.yml이 없으면 건너뜀)
# - PR의 CI(GITHUB_EVENT_NAME=pull_request)는 빌드와 테스트를 건너뛴다. iOS 화면 테스트는 main의 CI만 돌린다.
# - android: ktlint, 단위 테스트, 디버그 빌드, 릴리스 컴파일과 Hilt 그래프(디버그 전용 코드의 릴리스 짝 확인) (android/settings.gradle.kts가 없으면 건너뜀)
# 출력은 단계마다 한 줄이고, 실패한 단계만 로그의 끝 60줄을 보인다. 전체 로그는 .review/logs/에 있다.
set -uo pipefail

root=$(git rev-parse --show-toplevel)
cd "$root"
target=${1:-all}
# 병렬 세션은 전용 기기를 쓴다(scripts/devices.sh).
if [ -f "$root/.review/device.env" ]; then
  set -a
  . "$root/.review/device.env"
  set +a
fi
logs="$root/.review/logs"
mkdir -p "$logs"
failed=0

step() {
  local name=$1
  shift
  printf '%-28s' "$name"
  if "$@" >"$logs/$name.log" 2>&1; then
    echo "통과"
  else
    echo "실패 ($logs/$name.log)"
    tail -n 60 "$logs/$name.log"
    failed=1
  fi
}

skip() {
  printf '%-28s건너뜀 (%s)\n' "$1" "$2"
}

use_xcode() {
  # xcode-select가 명령줄 도구를 가리키면 설치된 Xcode를 쓴다.
  if [ -z "${DEVELOPER_DIR:-}" ] && xcode-select -p 2>/dev/null | grep -q CommandLineTools; then
    export DEVELOPER_DIR=/Applications/Xcode.app/Contents/Developer
  fi
}

ios_destination() {
  if [ -n "${IOS_SIM_UDID:-}" ]; then
    echo "$IOS_SIM_UDID"
    return
  fi
  # IOS_SIM(이름)이 있으면 그것을, 없으면 iPhone 17, 그것도 없으면 가장 최신 런타임의 마지막 iPhone을 고른다.
  xcrun simctl list devices available -j | python3 -c '
import json, os, sys
want = os.environ.get("IOS_SIM") or "iPhone 17"
runtimes = json.load(sys.stdin)["devices"]
phones = [(r, d) for r, ds in runtimes.items() if "iOS" in r for d in ds if d["name"].startswith("iPhone")]
if not phones:
    sys.exit("사용할 iPhone 시뮬레이터가 없습니다")
exact = [d for r, d in phones if d["name"] == want]
# 런타임 이름 예: ...SimRuntime.iOS-27-2 (일반), ...SimRuntime.iOS-27-2-iPhone19-4 (특정 기기용). 일반 런타임을 먼저 고른다.
def key(rd):
    parts = rd[0].rsplit("iOS-", 1)[-1].split("-")
    version = [int(x) for x in parts[:2] if x.isdigit()]
    return (version, len(parts) == 2, rd[1]["name"])
print((exact[0] if exact else sorted(phones, key=key)[-1][1])["udid"])'
}

ios_test() {
  use_xcode
  local udid
  udid=$(ios_destination) || return 1
  (cd ios && xcodegen generate --quiet) || return 1
  # 화면 테스트는 main의 CI만 돌린다(ADR-0011).
  local skip="-skip-testing:YakmeogeotgaeUITests"
  [ "${GITHUB_EVENT_NAME:-}" = push ] && skip=""
  # -quiet은 실패한 테스트의 이름만 남긴다. 실패한 줄과 이유는 결과 묶음에서 꺼낸다.
  local bundle="$root/.review/ios.xcresult" # logs/ 밖에 둬 CI 산출물로 올리지 않는다
  rm -rf "$bundle"
  xcodebuild -project ios/Yakmeogeotgae.xcodeproj -scheme Yakmeogeotgae \
    -destination "id=$udid" -resultBundlePath "$bundle" $skip -quiet test && return 0
  ios_failures "$bundle"
  return 1
}

ios_failures() {
  [ -d "$1" ] || return 0
  xcrun xcresulttool get test-results summary --path "$1" --compact | python3 -c '
import json, sys
for f in json.load(sys.stdin).get("testFailures", []):
    print("%s: %s" % (f.get("testIdentifierString"), f.get("failureText")))'
}

android_gradlew() {
  (cd android && ./gradlew --console=plain "$@" ktlintCheck testDebugUnitTest assembleDebug :app:compileReleaseKotlin :app:hiltJavaCompileRelease)
}

android_gradle() {
  # 지워진 작업 폴더의 Gradle을 가리키는 낡은 데몬에 붙으면 NoSuchFileException으로 실패한다. 데몬 없이 한 번 더 돌린다.
  local out="$logs/android-gradle.out"
  android_gradlew >"$out" 2>&1
  local status=$?
  cat "$out"
  [ "$status" -ne 0 ] && grep -q 'NoSuchFileException.*gradle' "$out" || return "$status"
  echo "낡은 Gradle 데몬으로 보여 --no-daemon으로 다시 돌립니다"
  android_gradlew --no-daemon
}

if [ "$target" = all ] || [ "$target" = lint ]; then
  step "lint-ui-test" python3 scripts/test_lint_ui.py
  step "lint-ui" python3 scripts/lint_ui.py
  step "lint-vm-tests-test" python3 scripts/test_lint_vm_tests.py
  step "lint-limit-tests-test" python3 scripts/test_lint_limit_tests.py
  step "lint-motion-tests-test" python3 scripts/test_lint_motion_tests.py
  step "lint-ac-tests-test" python3 scripts/test_lint_ac_tests.py
  step "lint-ac-tests" python3 scripts/lint_ac_tests.py
fi

if [ "$target" = all ] || [ "$target" = ios ]; then
  if [ -f ios/project.yml ]; then
    if command -v swiftformat >/dev/null; then
      step "ios-swiftformat" swiftformat --lint --quiet ios
    else
      echo "swiftformat이 없습니다. brew install swiftformat" >&2
      failed=1
    fi
    step "ios-release-team" sh ios/Scripts/check-release-team-tests.sh
    if [ "${GITHUB_EVENT_NAME:-}" = pull_request ]; then
      skip "ios-build-test" "PR의 CI는 빌드하지 않음"
    else
      step "ios-build-test" ios_test
    fi
  else
    skip "ios" "ios/project.yml 없음"
  fi
fi

if [ "$target" = all ] || [ "$target" = android ]; then
  if [ "${GITHUB_EVENT_NAME:-}" = pull_request ]; then
    skip "android-build-test" "PR의 CI는 빌드하지 않음"
  elif [ -f android/settings.gradle.kts ]; then
    step "android-build-test" android_gradle
  else
    skip "android" "android/settings.gradle.kts 없음"
  fi
fi

exit "$failed"
