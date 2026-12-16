#!/bin/sh
# Builds the iOS app for one brand pack.
#
#   brands/build-ios.sh <brand> <Buy|Sell> [xcodebuild arguments...]
#   brands/build-ios.sh beispielhof Buy -destination "id=<udid>" -derivedDataPath build/ios/sim-dd
#
# Passes the brand to the whole build as build settings given on the command line,
# which is the only way every target sees them: NEWVERSE_BRAND reaches the Pods
# target's Gradle phase (the shared framework: ids, bundled identity and theme) and
# the app target (AppIcon-<brand>, the pack's icon set linked into Assets.xcassets;
# the Firebase plist, copied by iosApp/copy-firebase-plist.sh). From the pack also:
# APP_DISPLAY_NAME (ios.displayName), PRODUCT_BUNDLE_IDENTIFIER (ios.bundleId), and
# GOOGLE_REVERSED_CLIENT_ID, read from the Firebase plist the build will copy (the
# pack's own, or that of its "firebaseFrom" pack). Debug by default; CONFIG=Release
# for a release build. Without this script, Xcode builds bodenschaetze.
set -eu
[ $# -ge 2 ] || { sed -n '2,16p' "$0"; exit 2; }
brand=$1; flavor=$2; shift 2
root=$(cd "$(dirname "$0")/.." && pwd)
manifest="$root/brands/$brand/brand.json"
[ -f "$manifest" ] || { echo "No brand pack: $manifest" >&2; exit 1; }
[ -e "$root/iosApp/iosApp/Assets.xcassets/AppIcon-$brand.appiconset" ] || {
    echo "Link the pack's icons first: ln -s ../../../brands/$brand/ios/AppIcon.appiconset iosApp/iosApp/Assets.xcassets/AppIcon-$brand.appiconset" >&2
    exit 1
}
key=$(echo "$flavor" | tr '[:upper:]' '[:lower:]')
configuration="${CONFIG:-Debug}-$flavor"
name=$(plutil -extract "ios.displayName.$key" raw -o - "$manifest")
bundle_id=$(plutil -extract "ios.bundleId.$key" raw -o - "$manifest")
firebase_pack=$(plutil -extract firebaseFrom raw -o - "$manifest" 2>/dev/null || echo "$brand")
plist="$root/brands/$firebase_pack/firebase/ios/GoogleService-Info-$configuration.plist"
[ -f "$plist" ] || { echo "No Firebase plist for $configuration: $plist" >&2; exit 1; }
reversed_client_id=$(/usr/libexec/PlistBuddy -c 'Print :REVERSED_CLIENT_ID' "$plist")
exec xcodebuild build \
    -workspace "$root/iosApp/iosApp.xcworkspace" \
    -scheme "iosApp-$flavor" \
    -configuration "$configuration" \
    NEWVERSE_BRAND="$brand" \
    APP_DISPLAY_NAME="$name" \
    PRODUCT_BUNDLE_IDENTIFIER="$bundle_id" \
    GOOGLE_REVERSED_CLIENT_ID="$reversed_client_id" \
    "$@"
