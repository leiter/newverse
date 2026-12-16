#!/bin/sh
# Builds the iOS app for one brand pack.
#
#   brands/build-ios.sh <brand> <Buy|Sell> [xcodebuild arguments...]
#   brands/build-ios.sh beispielhof Buy -destination "id=<udid>" -derivedDataPath build/ios/sim-dd
#
# Passes the brand to the whole build as build settings given on the command line,
# which is the only way every target sees them: NEWVERSE_BRAND reaches the Pods
# target's Gradle phase (the shared framework: ids, bundled identity and theme) and
# the app target (AppIcon-<brand>, the pack's icon set linked into Assets.xcassets);
# APP_DISPLAY_NAME is the pack's ios.displayName. Debug by default; CONFIG=Release
# for a release build. Without this script, Xcode builds bodenschaetze.
set -eu
[ $# -ge 2 ] || { sed -n '2,13p' "$0"; exit 2; }
brand=$1; flavor=$2; shift 2
root=$(cd "$(dirname "$0")/.." && pwd)
manifest="$root/brands/$brand/brand.json"
[ -f "$manifest" ] || { echo "No brand pack: $manifest" >&2; exit 1; }
[ -e "$root/iosApp/iosApp/Assets.xcassets/AppIcon-$brand.appiconset" ] || {
    echo "Link the pack's icons first: ln -s ../../../brands/$brand/ios/AppIcon.appiconset iosApp/iosApp/Assets.xcassets/AppIcon-$brand.appiconset" >&2
    exit 1
}
key=$(echo "$flavor" | tr '[:upper:]' '[:lower:]')
name=$(python3 -I -c 'import json, sys; print(json.load(open(sys.argv[1]))["ios"]["displayName"][sys.argv[2]])' "$manifest" "$key")
exec xcodebuild build \
    -workspace "$root/iosApp/iosApp.xcworkspace" \
    -scheme "iosApp-$flavor" \
    -configuration "${CONFIG:-Debug}-$flavor" \
    NEWVERSE_BRAND="$brand" \
    APP_DISPLAY_NAME="$name" \
    "$@"
