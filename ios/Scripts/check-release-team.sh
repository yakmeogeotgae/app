#!/bin/sh
# Release 빌드는 실제 값이 있어야 한다. 비었거나 임시 값(PLACEHOLDER_)이면 실패한다(docs/credentials.md).
# 검사하는 값: DEVELOPMENT_TEAM, YAK_TERMS_URL, YAK_PRIVACY_URL, API_BASE_URL(목 API로 Release를 만들지 않는다), KAKAO_NATIVE_APP_KEY. Xcode가 빌드 설정을 환경 변수로 넘겨준다.
set -eu

if [ "${CONFIGURATION:-}" != "Release" ]; then
  exit 0
fi

require() { # 이름 값 넣는 곳
  case "$2" in
    "" | PLACEHOLDER_*)
      echo "error: Release 빌드에 $1이 없습니다. $3에 넣으세요(docs/credentials.md)."
      exit 1
      ;;
  esac
}

require DEVELOPMENT_TEAM "${DEVELOPMENT_TEAM:-}" ios/Config/Secrets.xcconfig
require_url() { # 이름 값. xcconfig는 `//`부터 주석으로 읽어 주소가 `https:`로 잘린다. `https:/$()/호스트`로 적는다.
  require "$1" "$2" ios/Config/Base.xcconfig
  case "$2" in
    https://?*) ;;
    *)
      echo "error: Release 빌드의 $1이 https 주소가 아닙니다($2). xcconfig에는 https:/\$()/호스트/경로로 적으세요."
      exit 1
      ;;
  esac
}

require_url YAK_TERMS_URL "${YAK_TERMS_URL:-}"
require_url YAK_PRIVACY_URL "${YAK_PRIVACY_URL:-}"
require_url API_BASE_URL "${API_BASE_URL:-}"
require KAKAO_NATIVE_APP_KEY "${KAKAO_NATIVE_APP_KEY:-}" ios/Config/Secrets.xcconfig
if [ ! -f "${SRCROOT:-.}/App/Resources/GoogleService-Info.plist" ]; then
  echo "error: Release 빌드에 GoogleService-Info.plist가 없습니다. ios/App/Resources에 넣으세요(docs/credentials.md)."
  exit 1
fi
