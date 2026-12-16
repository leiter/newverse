# Brand packs

A brand pack is everything that makes a build somebody's app. One folder per brand;
the folder name is the brand's id. No code outside this folder names a brand.

```
brands/<id>/
  brand.json                         # ids, sellers, identity, store names
  theme.json                         # the bundled theme (same shape as brand/{sellerId}/theme)
  logo.png                           # the mark: black on transparent, the app tints it
  icon.png                           # the app icon in full colour, for the About screen
  android/{main,buy,sell}/res/       # app name, launcher icons, splash, window colours
  ios/AppIcon.appiconset/            # the iOS app icon
  firebase/android/{debug,release}/google-services.json
  firebase/ios/GoogleService-Info-<Configuration>.plist
```

A pack without a Firebase project of its own says whose config it uses:
`"firebaseFrom": "<pack>"` in `brand.json` (that pack must own its config).

## Building for a brand

```bash
./gradlew :androidApp:assembleBuyDebug -Pbrand=beispielhof
brands/build-ios.sh beispielhof Buy -destination "id=<udid>" -derivedDataPath build/ios/sim-dd
```

Without `-Pbrand` (or `NEWVERSE_BRAND` in the environment) the build is for
`bodenschaetze`, and so is a plain Xcode build. On iOS, always go through
`build-ios.sh` for another brand: it hands the brand to every target as command-line
build settings. Setting `NEWVERSE_BRAND` on the app target in Xcode alone would give
the app one brand's icon and the shared framework another's data.

## What reads what

| Pack file | Read by | Becomes |
|-----------|---------|---------|
| `brand.json` `id`, `sellers.dev`, `sellers.prod` | `shared/build.gradle.kts` | BuildKonfig `TENANT_ID`, `DEV_SELLER_ID`, `PROD_SELLER_ID` (`TenantConfig`); Android `BuildConfig.DEFAULT_SELLER_ID` |
| `brand.json` `identity` | `BundledBrands` (generated `BundledBrandSource`) | name, tagline, mission, privacy link, Impressum, fallback contact, founding year: what the app shows when Firebase stores none |
| `brand.json` `newCustomerName` | `BundledBrands` | the display name a new buyer profile is stored with (`PLACEHOLDER_DISPLAY_NAME`) |
| `brand.json` `android.applicationId` | `androidApp/build.gradle.kts` | the base application id (`.buy` / `.sell` added) |
| `brand.json` `ios.displayName.{buy,sell}` | `build-ios.sh` | `APP_DISPLAY_NAME` (`CFBundleDisplayName`) |
| `brand.json` `ios.bundleId.{buy,sell}` | `build-ios.sh` | `PRODUCT_BUNDLE_IDENTIFIER` |
| `brand.json` `firebaseFrom` | `androidApp/build.gradle.kts`, `copy-firebase-plist.sh`, `build-ios.sh` | whose `firebase/` folder the build uses; default the pack's own |
| `firebase/android/<buildType>/google-services.json` | `androidApp/build.gradle.kts` | copied to `androidApp/src/<buildType>/` at configuration time (gitignored there), where the Google Services plugin reads it |
| `firebase/ios/GoogleService-Info-<Configuration>.plist` | `iosApp/copy-firebase-plist.sh` | the app's `GoogleService-Info.plist`; `build-ios.sh` also takes `GOOGLE_REVERSED_CLIENT_ID` from it |
| `theme.json` | `BundledBrands` | the theme the app is drawn with when Firebase stores none |
| `logo.png`, `icon.png` | `BundledBrands` (base64 in the generated source) | `AppLogoMark`, the splash, the About screen's icon |
| `android/<set>/res` | `androidApp/build.gradle.kts` (extra res dir per source set) | the resources below |
| `ios/AppIcon.appiconset` | Xcode, through `iosApp/iosApp/Assets.xcassets/AppIcon-<id>.appiconset` (a folder of links to the pack's files; the asset compiler does not follow a linked folder) | the app icon, `ASSETCATALOG_COMPILER_APPICON_NAME = AppIcon-$(NEWVERSE_BRAND)` |

What a seller stores under `brand/{sellerId}` in Firebase overrides the pack's
identity and theme at runtime; the pack is the fallback and the first frame.

### Android resources a pack must provide

`app_name` (main; buy and sell may override), `ic_launcher` and `ic_launcher_round`
(mipmap, adaptive plus legacy PNGs for API < 26), `ic_launcher_foreground` (drawable;
also the seller's notification icon), `splash` (drawable, the pre-Compose window), and
`window_background` (colour, with a `values-night` variant). Whatever else a pack
needs for these (backgrounds, colours) is its own business.

## Debug builds carry every pack

A debug build embeds all of `brands/`; any other build only its own, so a release
never ships another brand's identity. In **fake mode** a debug build can switch:

```bash
adb shell am start -S -n com.together.buy/com.together.newverse.android.BuyMainActivity \
    --es backend fake --es scenario sample --es brand beispielhof
xcrun simctl launch <udid> com.together.buy -backend fake -scenario sample -brand beispielhof
```

or live, on the About screen ("Marke (Debug, Fake-Modus)"). The switch changes what
the app draws from the pack (theme, name, logo, icon, texts, Impressum); the seller
ids, store ids, launcher icon and app name stay the build's.

## Rules

- `brand.json` `id` equals the folder name.
- Every pack passes `BrandFirebaseConfigTest`: it has a Firebase config (its own or
  through `firebaseFrom`), registered for its Android application ids and iOS bundle
  ids, with a Google sign-in client. The iOS copy phase checks the bundle id again.
- Every pack passes `BundledBrandsTest`: it decodes, its identity passes the checks a
  stored one must (and has an Impressum), its theme resolves in light and dark with
  contrast, and both images are PNGs.
- `BrandNameGuardTest` fails when the shared module's app code or resources name a
  brand (any pack's id or display name).

## The packs

| Id | What |
|----|------|
| `bodenschaetze` | The real tenant. Its sellers are the dev and prod sellers. |
| `beispielhof` | Made up, to prove the brand can be swapped: blue, a "B" mark, Erika Mustermann's Impressum. It has no Firebase project: `firebaseFrom: bodenschaetze`, with Bodenschätze's application and bundle ids so that config fits. Its seller ids exist nowhere, so it is meant for **fake mode** only; against Firebase it shows an empty shop. |

## Not in a pack yet

- Release signing; store listings (`fastlane`, `docs/`). (The iOS `AccentColor` is
  empty, the system default, so it carries no brand.)
- The fallback strings that still describe a farm shop (mission, tagline): the shop's
  domain stays the same for every brand, by decision.

## A real second brand

1. Register its apps in its Firebase projects (Android application ids `<id>.buy` and
   `<id>.sell`, iOS bundle ids), download the configs into `brands/<id>/firebase/`,
   and register the debug keystore's SHA-1 for Google sign-in.
2. Write `brand.json` (its sellers, identity, Impressum, ids, names), `theme.json`,
   the images, the Android resources and the iOS icon set; link the icon set into
   `Assets.xcassets/AppIcon-<id>.appiconset`, file by file.
3. Deploy the rules to its projects and create its seller.
4. Build with `-Pbrand=<id>` / `brands/build-ios.sh <id> …`. The tests above say
   what is missing.

See `doc/guides/whitelabel.md`.
