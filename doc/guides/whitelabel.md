# Whitelabel: what makes a build somebody's app

**Status:** current on branch `humus`, 2026-12-10. Built: the tenant's seller ids
and its theme. Not built yet: the brand identity as data (name, logo, links), the
seller's brand editor, a second tenant. Plan: `doc/plans/humus-branch.md`, Phase 2.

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
| identity | Display name, logo, legal and support links, about text | planned (Phase 2b) |

A seller changes these without a release. The app always has a bundled fallback,
and keeps the last good copy on the device for the next cold start.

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
