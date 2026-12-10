# Whitelabel: what makes a build somebody's app

**Status:** current on branch `humus`, 2026-12-10. Built: the tenant's seller ids,
its theme, its identity (name, logo, texts, privacy link), and the seller's brand
editor. Not built yet: a second tenant. Plan: `doc/plans/humus-branch.md`, Phase 2.

Today there is one tenant, Bodenschätze. The aim is that a second one needs data
plus a build configuration, not code changes. Three kinds of things make up a
tenant, and they live in three places.

## 1. Build time, one Gradle source: who the app belongs to

`shared/build.gradle.kts`, top of the file:

| Value | Bodenschätze | Read through |
|-------|--------------|--------------|
| `TENANT_ID` | `bodenschaetze` | `TenantConfig.tenantId` |
| `DEV_SELLER_ID` | the seller in `fire-one-58ddc` | `TenantConfig.devSellerId` |
| `PROD_SELLER_ID` | the seller in `bodenschaetze-a988e` | `TenantConfig.prodSellerId` |

They go into BuildKonfig (all platforms) and, for Android, into the per-build-type
`BuildConfig.DEFAULT_SELLER_ID`. `defaultSellerId` picks dev or prod with the
same debug/release axis that picks the Firebase project on each platform.
At runtime, code reads the seller through `SellerConfig`, never `TenantConfig`
directly and never a literal.

`TenantConfigTest` fails if either id is written out anywhere in app code
(`shared`, `androidApp`, `iosApp`); a second copy is how a release once showed
an empty catalogue (2026-10-08).

## 2. Runtime, in Firebase: how the app looks and speaks

`brand/{sellerId}` (under `/humus` on this branch), readable by every signed-in
user, written only by that seller:

| Child | What | Status |
|-------|------|--------|
| `theme` | The theme document: colours by tone, spacing, radius, type. See `doc/guides/theme.md`. | built, live |
| `identity` | `displayName`, `logo`, `tagline`, `mission`, `privacyUrl` (texts per language) | built, live |

A seller changes these without a release. The app always has a bundled fallback,
and keeps the last good copy on the device for the next cold start.

**The identity** (`ui/brand/BrandIdentity.kt`). Bundled: `BodenschaetzeIdentity`,
which sets only the name and the privacy link; every text it leaves out comes from
the string resources. A stored identity is applied only when `problemsOf` finds
nothing: a name of 1–40 characters, a logo that is `bundled:logo_mark` or an
`https://` image, `https://` privacy links. The rules check the same shape.

Where it shows, through four helpers in `ui/brand/BrandStrings.kt`:

| Helper | Used for |
|--------|----------|
| `brandedString(res)` | strings that name the brand through `%1$s`: `nav_home` (home tab and title), `a11y_home_brand_about`, `a11y_brand_menu`. Safe for any string, so generic label sites (nav items, drawer, titles) always call it. |
| `brandWordmark()` | the name in capitals, where `app_name` used to be: splash, drawer, About, the default title |
| `brandText(texts, fallback)` | the About screen's tagline and mission |
| `AppLogoMark` | the bundled mark, tinted; or the brand's own `https://` image, untinted |

Contact details are not part of the identity: the About screen reads them from
the seller's contact directory, with the string resources as the fallback.

**Open:** the Impressum (owner, address, representative) is still only in the
string resources, so a second tenant would have to change code to show its own
legal notice. It belongs either in the identity or in the seller's profile; not
decided yet.

**Sync** (`data/brand/BrandSync.kt`): one `DocumentSync` per document, theme and
identity, each live, then cached, then bundled; a document that fails its checks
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

These cannot come from Firebase. They stay files, and are documented here so a
second tenant knows what to copy. Nothing is automated until a second tenant is
real.

| Thing | Where today |
|-------|-------------|
| Android application id | `androidApp/build.gradle.kts`: `com.together` plus `.buy` / `.sell` |
| Android launcher icons, app name | `androidApp/src/{main,buy,sell}/res` |
| Android Firebase project | `androidApp/src/{debug,release}/google-services.json` |
| iOS bundle ids | `iosApp/iosApp.xcodeproj` build settings: `com.together.buy`, `com.together.sell` |
| iOS `AppIcon`, `AccentColor` | `iosApp/iosApp/Assets.xcassets` |
| iOS Firebase project | `iosApp/copy-firebase-plist.sh` picks the `GoogleService-Info` plist |
| Store listings | `iosApp/fastlane`, `iosApp/APP_STORE_METADATA.md`; `docs/` (privacy, terms, support) |

The planned layout for a second tenant: an Android source set per tenant
(`androidApp/src/<tenant>/res`), an Xcode configuration per tenant, and a
`TENANT_ID` chosen by a Gradle property instead of a constant.
