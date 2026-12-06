#!/bin/sh
# Release 빌드는 실제 Team ID가 있어야 한다. 비었거나 임시 값(PLACEHOLDER_)이면 실패한다(docs/credentials.md).
# Xcode가 CONFIGURATION, DEVELOPMENT_TEAM을 넘겨준다.
set -eu

if [ "${CONFIGURATION:-}" != "Release" ]; then
  exit 0
fi

case "${DEVELOPMENT_TEAM:-}" in
  "" | PLACEHOLDER_*)
    echo "error: Release 빌드에 DEVELOPMENT_TEAM이 없습니다. ios/Config/Secrets.xcconfig에 넣으세요(docs/credentials.md)."
    exit 1
    ;;
esac
