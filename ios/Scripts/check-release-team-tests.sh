#!/bin/sh
# check-release-team.sh의 검사 [#11 AC-9]. scripts/check.sh ios가 부른다.
set -u
dir=$(cd "$(dirname "$0")" && pwd)
script="$dir/check-release-team.sh"
failed=0

TERMS=https://example.com/terms
PRIVACY=https://example.com/privacy
API=https://api.example.com
KAKAO=0123456789abcdef
# Firebase 설정 파일이 있는 소스 루트 [#43 AC-13]
root=$(mktemp -d)
trap 'rm -rf "$root"' EXIT
mkdir -p "$root/with/App/Resources" "$root/without/App/Resources"
: >"$root/with/App/Resources/GoogleService-Info.plist"
SRCROOT="$root/with"
export SRCROOT

expect() { # 기대(pass|fail) 구성 팀 설명 [약관 주소] [개인정보 주소] [API 주소] [카카오 키]
  if CONFIGURATION=$2 DEVELOPMENT_TEAM=$3 YAK_TERMS_URL=${5-$TERMS} YAK_PRIVACY_URL=${6-$PRIVACY} API_BASE_URL=${7-$API} KAKAO_NATIVE_APP_KEY=${8-$KAKAO} \
    sh "$script" >/dev/null 2>&1; then got=pass; else got=fail; fi
  if [ "$got" != "$1" ]; then
    echo "실패: $4 (기대 $1, 결과 $got)"
    failed=1
  fi
}

expect fail Release "" "Release에 Team ID가 비었으면 빌드가 실패한다"
expect fail Release PLACEHOLDER_TEAM_ID "Release에 임시 Team ID가 있으면 빌드가 실패한다"
expect pass Release ABCDE12345 "Release에 실제 Team ID가 있으면 빌드가 통과한다"
expect pass Debug "" "Debug는 Team ID가 비어도 빌드가 통과한다"
# 약관 주소 [#17]
expect fail Release ABCDE12345 "Release에 임시 약관 주소가 있으면 빌드가 실패한다" PLACEHOLDER_TERMS_URL
expect fail Release ABCDE12345 "Release에 임시 개인정보 주소가 있으면 빌드가 실패한다" "$TERMS" PLACEHOLDER_PRIVACY_URL
expect fail Release ABCDE12345 "Release에 약관 주소가 비었으면 빌드가 실패한다" ""
expect pass Debug "" "Debug는 임시 약관 주소로도 빌드가 통과한다" PLACEHOLDER_TERMS_URL PLACEHOLDER_PRIVACY_URL
expect fail Release ABCDE12345 "Release에 임시 API 주소(목 API)가 있으면 빌드가 실패한다" "$TERMS" "$PRIVACY" PLACEHOLDER_API_BASE_URL
expect fail Release ABCDE12345 "xcconfig 주석으로 잘린 약관 주소(https:)면 빌드가 실패한다" "https:" "$PRIVACY"
expect pass Debug "" "Debug는 목 API로 빌드가 통과한다" "$TERMS" "$PRIVACY" PLACEHOLDER_API_BASE_URL

# 카카오 앱 키 [#41 AC-7]
expect fail Release ABCDE12345 "Release에 임시 카카오 키가 있으면 빌드가 실패한다" "$TERMS" "$PRIVACY" "$API" PLACEHOLDER_KAKAO_NATIVE_APP_KEY
expect fail Release ABCDE12345 "Release에 카카오 키가 비었으면 빌드가 실패한다" "$TERMS" "$PRIVACY" "$API" ""
expect pass Debug "" "Debug는 임시 카카오 키로도 빌드가 통과한다" "$TERMS" "$PRIVACY" "$API" PLACEHOLDER_KAKAO_NATIVE_APP_KEY

# Firebase 설정 파일 [#43 AC-12, AC-13]
SRCROOT="$root/without"
expect fail Release ABCDE12345 "Release에 GoogleService-Info.plist가 없으면 빌드가 실패한다"
expect pass Debug "" "Debug는 GoogleService-Info.plist 없이 빌드가 통과한다"

# 앱 타깃의 빌드 단계에 검사가 붙어 있어야 한다.
# inputFiles 줄이 아니라 실행하는 줄을 찾는다.
if ! grep -qF '"${SRCROOT}/Scripts/check-release-team.sh"' "$dir/../project.yml"; then
  echo "실패: project.yml의 빌드 단계에 check-release-team.sh가 없다"
  failed=1
fi

exit "$failed"
