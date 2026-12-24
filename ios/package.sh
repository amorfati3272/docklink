#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
xcodegen generate
work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT
xcodebuild -project DockLink.xcodeproj -scheme DockLink -configuration Release \
  -destination 'generic/platform=iOS' -derivedDataPath "$work/build" \
  CODE_SIGNING_ALLOWED=NO CODE_SIGNING_REQUIRED=NO build
mkdir "$work/Payload"
ditto "$work/build/Build/Products/Release-iphoneos/DockLink.app" "$work/Payload/DockLink.app"
app="$work/Payload/DockLink.app"
test -x "$app/DockLink"
test "$(plutil -extract MinimumOSVersion raw "$app/Info.plist")" = 15.0
ditto -c -k --keepParent "$work/Payload" DockLink-unsigned.ipa
unzip -t DockLink-unsigned.ipa
