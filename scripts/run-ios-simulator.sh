#!/bin/zsh
# Build sample/iosApp and run it on an iOS simulator that is already installed.
# Usage: scripts/run-ios-simulator.sh [simulator-udid]
set -euo pipefail

ROOT="${0:A:h:h}"
PROJECT="$ROOT/sample/iosApp/iosApp.xcodeproj"
DERIVED="$ROOT/build/ios-derived"
BUNDLE_ID="io.github.derysudrajat.biometric.sample"

UDID="${1:-}"
if [[ -z "$UDID" ]]; then
  # Prefer a booted iPhone, else the first available iPhone.
  UDID=$(xcrun simctl list devices booted | grep -m1 -E "iPhone" | grep -oE "[0-9A-F-]{36}" || true)
  if [[ -z "$UDID" ]]; then
    UDID=$(xcrun simctl list devices available | grep -m1 -E "iPhone" | grep -oE "[0-9A-F-]{36}")
  fi
fi
echo "▶ Simulator: $UDID"

xcrun simctl boot "$UDID" 2>/dev/null || true
open -a Simulator --args -CurrentDeviceUDID "$UDID" 2>/dev/null || true

echo "▶ Building iosApp (Kotlin framework + Swift)…"
xcodebuild -project "$PROJECT" -scheme iosApp -configuration Debug \
  -destination "generic/platform=iOS Simulator" ARCHS=arm64 \
  -derivedDataPath "$DERIVED" CODE_SIGNING_ALLOWED=NO -quiet build

APP="$DERIVED/Build/Products/Debug-iphonesimulator/iosApp.app"
echo "▶ Installing and launching…"
xcrun simctl install "$UDID" "$APP"
xcrun simctl launch --terminate-running-process "$UDID" "$BUNDLE_ID"
echo "✅ Running on simulator $UDID"
