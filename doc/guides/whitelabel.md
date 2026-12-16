# Whitelabel: what makes a build somebody's app

**Status:** current on branch `humus`, 2026-12-16. Built: brand packs (`brands/<id>/`)
chosen at build time with `-Pbrand`, holding the tenant's seller ids, the bundled
identity and theme, the logo and icon, the Android resources and the iOS icon; the
brand in Firebase and the seller's brand editor; a second, made-up brand
(`beispielhof`) and a debug brand switcher in fake mode. Plan:
`doc/plans/humus-branch.md`, Phase 7.

The aim: a second brand needs a pack and a build configuration, not code changes.
The branch may never merge into `main`; it is the whitelabel proof of concept.
Three kinds of things make up a brand, and they live in three places. The pack is
documented file by file in **`brands/README.md`**.

## 1. Build time, the brand pack: who the app belongs to

`brands/<id>/brand.json`, chosen with `-Pbrand=<id>` (or `NEWVERSE_BRAND`; default
`bodenschaetze`). `shared/build.gradle.kts` reads it:

| Value | From | Read through |
|-------|------|--------------|
| `TENANT_ID` | `id` | `TenantConfig.tenantId` |
| `DEV_SELLER_ID` | `sellers.dev`, the seller in `fire-one-58ddc` | `TenantConfig.devSellerId` |
| `PROD_SELLER_ID` | `sellers.prod`, the seller in the release project | `TenantConfig.prodSellerId` |
| the bundled brand | `identity`, `newCustomerName`, `theme.json`, `logo.png`, `icon.png` | `BundledBrands.active` (generated `BundledBrandSource`) |

They go into BuildKonfig (all platforms) and, for Android, into the per-build-type
`BuildConfig.DEFAULT_SELLER_ID`. `defaultSellerId` picks dev or prod with the
same debug/release axis that picks the Firebase project on each platform.
At runtime, code reads the seller through `SellerConfig`, never `TenantConfig`
directly and never a literal; and the brand through `BundledBrands` or the brand
sync, never a name.

`TenantConfigTest` fails if either seller id is written out anywhere in app code
(`shared`, `androidApp`, `iosApp`); a second copy is how a release once showed an
empty catalogue (2026-10-08). `BrandNameGuardTest` fails if the shared module's app
code or resources name a brand. `BundledBrandsTest` checks every pack.

A debug build carries every pack, and in fake mode switches between them (`--es brand
<id>` / `-brand <id>`, or the About screen); see `brands/README.md`.

## 2. Runtime, in Firebase: how the app looks and speaks

`brand/{sellerId}` (under `/humus` on this branch), readable by every signed-in
user, written only by that seller:

| Child | What | Status |
|-------|------|--------|
| `theme` | The theme document: colours by tone, spacing, radius, type. See `doc/guides/theme.md`. | built, live |
| `identity` | `displayName`, `logo`, `tagline`, `mission`, `privacyUrl` (texts per language), `impressum` (`owner`, `address`, `representedBy`), `contact` (`phone`, `email`), `established` | built, live |

A seller changes these without a release. The app always has a bundled fallback,
and keeps the last good copy on the device for the next cold start.

**The identity** (`ui/brand/BrandIdentity.kt`). Bundled: the pack's
(`brands/<id>/brand.json`, read through `BundledBrands`). A tagline or mission it
leaves out comes from the string resources; the Impressum, the fallback contact and
the founding year are the brand's only, and a stored identity without them keeps the
pack's. A stored identity is applied only when `problemsOf` finds nothing: a name of
1–40 characters, a logo that is `bundled:logo_mark` or an `https://` image, `https://`
privacy links, an Impressum with owner and address, lengths within limits, a plausible
year. The rules check the same shape.

Where it shows, through four helpers in `ui/brand/BrandStrings.kt`:

| Helper | Used for |
|--------|----------|
| `brandedString(res)` | strings that name the brand through `%1$s`: `nav_home` (home tab and title), `a11y_home_brand_about`, `a11y_brand_menu`. Safe for any string, so generic label sites (nav items, drawer, titles) always call it. |
| `brandWordmark()` | the name in capitals, where `app_name` used to be: splash, drawer, About, the default title |
| `brandText(texts, fallback)` | the About screen's tagline and mission |
| `AppLogoMark` | the pack's mark (`logo.png`, `bundledLogoPainter()`), tinted; or the brand's own `https://` image, untinted |

Contact details: the About screen reads the seller's published contact directory;
only when the seller has published none does it show the identity's `contact`.

**The Impressum** is part of the identity (decided 2026-12-16, with the pluggable
brand): a second brand shows its own legal notice without a code change, and the
static Sortiment page reads the same pack.

**Sync** (`data/brand/BrandSync.kt`): one `DocumentSync` per document, theme and
identity, each live, then cached, then bundled (the current pack, which the debug
brand switcher can change); a document that fails its checks
is never applied or cached. A missing node means "use the bundled one", which the
repository decides with `snapshot.exists`: on iOS a missing node's value is
`NSNull`, not null.

**The seller's editor** (sell app: Profile → "Marke & Aussehen",
`ui/screens/sell/BrandEditorViewModel.kt`). Edits the name, the German tagline,
the logo URL, the privacy link and one brand colour, and writes both documents
under the signed-in seller's uid; "Auf Standard zurücksetzen" removes both. It
never saves what the buy app would refuse: `BrandDraft.canSave` runs the same
`problemsOf` and contrast check. Other languages and the rest of the theme are
kept as they were stored.

The brand colour is kept exactly as `primary.t40`, the fill; the family's other
tones (t10, t20, t80, t90) are made from it in CIELAB, same hue, lightness = the
tone number (`ui/theme/spec/BrandColour.kt`). A colour too pale for white text
fails the contrast check and the editor says so.

## 3. Build time, per platform: what the stores see

From the pack, per brand:

| Thing | Where |
|-------|-------|
| Android application id | `brand.json` `android.applicationId`, plus `.buy` / `.sell` (`androidApp/build.gradle.kts`) |
| Android app name, launcher icons, splash, window colours | `brands/<id>/android/{main,buy,sell}/res`, added as resource folders |
| iOS display name | `brand.json` `ios.displayName`, passed by `brands/build-ios.sh` |
| iOS app icon | `brands/<id>/ios/AppIcon.appiconset`, linked file by file into `Assets.xcassets/AppIcon-<id>.appiconset` |
| iOS bundle ids | `brand.json` `ios.bundleId`, passed by `brands/build-ios.sh` |
| Firebase project, Android | `brands/<id>/firebase/android/{debug,release}/google-services.json`, copied into `androidApp/src/` by the build |
| Firebase project, iOS | `brands/<id>/firebase/ios/GoogleService-Info-<Configuration>.plist`, copied into the app by `copy-firebase-plist.sh`, which checks its bundle id |

A pack may borrow another pack's Firebase config with `firebaseFrom` (the made-up
`beispielhof` does); `BrandFirebaseConfigTest` checks that every config fits its pack.

Still one copy for every brand, until a second tenant is real:

| Thing | Where today |
|-------|-------------|
| Release signing | `androidApp/build.gradle.kts`, fastlane |
| Store listings | `iosApp/fastlane`, `iosApp/APP_STORE_METADATA.md`; `docs/` (privacy, terms, support) |
