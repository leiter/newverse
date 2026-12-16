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
```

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
- Every pack passes `BundledBrandsTest`: it decodes, its identity passes the checks a
  stored one must (and has an Impressum), its theme resolves in light and dark with
  contrast, and both images are PNGs.
- `BrandNameGuardTest` fails when the shared module's app code or resources name a
  brand (any pack's id or display name).

## The packs

| Id | What |
|----|------|
| `bodenschaetze` | The real tenant. Its sellers are the dev and prod sellers. |
| `beispielhof` | Made up, to prove the brand can be swapped: blue, a "B" mark, Erika Mustermann's Impressum. Its seller ids exist in no Firebase project and it shares Bodenschätze's application and bundle ids (so the same Firebase config files fit), so it is meant for **fake mode** only; against Firebase it shows an empty shop. |

## Not in a pack yet

- Firebase config files (`androidApp/src/{debug,release}/google-services.json`, the
  iOS `GoogleService-Info` plists): a real second tenant registers its own apps and
  needs its own files; the Google Services plugin looks for them in fixed places.
- iOS bundle ids and the `AccentColor`; release signing; store listings (`fastlane`,
  `docs/`).
- The fallback strings that still describe a farm shop (mission, tagline): the shop's
  domain stays the same for every brand, by decision.

See `doc/guides/whitelabel.md`.
