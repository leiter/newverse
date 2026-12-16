# Brand packs

A brand pack is everything that makes a build somebody's app. One folder per brand;
the folder name is the brand's id.

```
brands/<id>/
  brand.json   # id, sellers per Firebase project, the bundled identity
  theme.json   # the bundled theme document (the same shape as brand/{sellerId}/theme)
```

Pick the brand when building:

```bash
./gradlew :androidApp:assembleBuyDebug -Pbrand=beispielhof
NEWVERSE_BRAND=beispielhof xcodebuild …      # iOS: the Xcode build passes it to Gradle
```

Without either, the build is for `bodenschaetze`.

## What reads what

| File | Read by | Becomes |
|------|---------|---------|
| `brand.json` `id`, `sellers.dev`, `sellers.prod` | `shared/build.gradle.kts` | BuildKonfig `TENANT_ID`, `DEV_SELLER_ID`, `PROD_SELLER_ID` (`TenantConfig`), Android `BuildConfig.DEFAULT_SELLER_ID` |
| `brand.json` `identity` | `BundledBrands` (generated `BundledBrandSource`) | the identity the app shows when Firebase has none stored |
| `theme.json` | `BundledBrands` | the theme the app is drawn with when Firebase has none stored |

What a seller stores under `brand/{sellerId}` in Firebase overrides the pack at
runtime; the pack is the fallback and the first frame.

A **debug** build carries every pack (for the debug brand switcher); any other build
carries only its own, so a release never ships another brand's identity.

## Rules

- No code outside `brands/` names a brand. The app reads the brand through
  `BundledBrands.active` (or the brand sync that falls back to it).
- Every pack must pass `BundledBrandsTest`: the identity passes the same checks as a
  stored one, and the theme resolves in light and dark (contrast included).
- `brand.json` `id` equals the folder name.

## The packs

| Id | What |
|----|------|
| `bodenschaetze` | The real tenant. Its sellers are the dev and prod sellers. |
| `beispielhof` | Made up, to prove the brand can be swapped. Its seller ids exist in no Firebase project, so it is meant for **fake mode** only; against Firebase it shows an empty shop. |

See `doc/guides/whitelabel.md`.
