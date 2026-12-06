#!/bin/sh
# Release 빌드는 실제 값이 있어야 한다. 비었거나 임시 값(PLACEHOLDER_)이면 실패한다(docs/credentials.md).
# 검사하는 값: DEVELOPMENT_TEAM, YAK_TERMS_URL, YAK_PRIVACY_URL. Xcode가 빌드 설정을 환경 변수로 넘겨준다.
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
require YAK_TERMS_URL "${YAK_TERMS_URL:-}" ios/Config/Base.xcconfig
require YAK_PRIVACY_URL "${YAK_PRIVACY_URL:-}" ios/Config/Base.xcconfig
