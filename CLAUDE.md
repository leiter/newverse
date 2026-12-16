# Newverse Project Guide

## Overview

**Newverse** is a Kotlin Multiplatform (KMP) marketplace app with separate buyer and seller flavors. It enables customers to browse products, manage orders, and sellers to manage inventory and fulfill orders.

## Tech Stack

| Category | Technology |
|----------|------------|
| Language | Kotlin 2.3.0 (K2 compiler) |
| UI | Compose Multiplatform 1.10.3 |
| Architecture | MVVM + Repository Pattern |
| DI | Koin 4.1.0 |
| Async | Coroutines 1.10.2, StateFlow |
| Backend | Firebase (GitLive SDK for cross-platform) |
| Images | Coil3 3.3.0 |
| Navigation | Navigation Compose 2.9.1 |

## Project Structure

```
newverse/
├── androidApp/          # Android app module
│   └── src/
│       ├── buy/         # Buy flavor resources
│       └── sell/        # Sell flavor resources
├── shared/              # KMP shared code
│   └── src/
│       ├── commonMain/  # Shared code (domain, data, ui, di)
│       ├── buyMain/     # Buy flavor screens & navigation
│       ├── sellMain/    # Sell flavor screens & navigation
│       ├── androidMain/ # Android implementations
│       └── iosMain/     # iOS implementations
└── doc/                 # Documentation
```

## Build Flavors

| Flavor | Package | Purpose |
|--------|---------|---------|
| buy | com.together.buy | Customer app - browse, order, checkout |
| sell | com.together.sell | Seller app - manage products & orders |

Base `applicationId` is `com.together`, plus a flavor suffix. A plain `:shared`
build resolves to a third **combined** configuration where both `IS_BUY_APP` and
`IS_SELL_APP` are `false` — see `doc/guides/build-flavors.md`.

```bash
./gradlew :androidApp:assembleBuyDebug
./gradlew :androidApp:assembleSellDebug
```

## Architecture Patterns

### MVVM + State Hoisting

```kotlin
// Screen (Stateful) - has ViewModel
@Composable
fun ProductsScreen(viewModel: ProductsViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsState()
    ProductsContent(state = state, onAction = viewModel::onAction)
}

// Content (Stateless) - receives state + callbacks
@Composable
fun ProductsContent(state: State, onAction: (Action) -> Unit) { }
```

### Action Pattern

```kotlin
sealed interface ProductsAction {
    data class AddToBasket(val article: Article) : ProductsAction
    data object Refresh : ProductsAction
}
```

### Repository Pattern

- Interfaces in `domain/repository/`
- Implementations in `data/repository/`
- GitLive implementations for cross-platform Firebase

## Key Domain Models

| Model | Purpose |
|-------|---------|
| `Order` | Customer order with status, items, pickup date |
| `Product` / `Article` | Marketplace product |
| `OrderedProduct` | Item in basket/order with quantity |
| `BuyerProfile` | Customer profile with favorites, order history |
| `SellerProfile` | Vendor profile with markets |

## Order Business Rules

- **Pickup Day:** per market (`Market.dayOfWeek`). Thursday where a seller runs one
  market, which is every seller today — not a global rule.
- **Edit Deadline:** the same *distance* before pickup that Tuesday 23:59 is before
  Thursday, so a Monday market and a Saturday market get equal notice
  (`Market.scheduleConfig`).
- **Order Window:** the next open slot only — one slot per eligible market, and
  nothing beyond it. An order snapshots the catalogue and the price it was placed
  against, so a longer horizon promises what the seller cannot keep.
- **Order States:** DRAFT → PLACED → LOCKED → COMPLETED
- **Pricing:** per market, via `Market.priceConditions`. The charged price, its base
  and its breakdown are snapshotted onto each `OrderedProduct`, with the market's
  `pricingRevision` on the `Order`.

```kotlin
val slots = PickupSlots.nextPerMarket(markets, closures)  // one per market
val canEdit = order.canEdit()                             // checks the deadline
val resolved = state.priceOf(article)                     // gross + why
```

Details: `doc/guides/ordering-business-rules.md` and
`doc/guides/market-pricing-and-access-design.md`.

## Key Files

### ViewModels
- `shared/src/buyMain/.../BuyAppViewModel.kt`
- `shared/src/sellMain/.../SellAppViewModel.kt`
- `shared/src/commonMain/.../ui/screens/buy/BasketViewModel.kt`

### Repositories
- `shared/src/commonMain/.../domain/repository/` (interfaces)
- `shared/src/commonMain/.../data/repository/` (implementations)

### Navigation
- `shared/src/buyMain/.../navigation/BuyNavGraph.kt`
- `shared/src/sellMain/.../navigation/SellNavGraph.kt`

### DI
- `shared/src/buyMain/.../AppModule.kt`
- `shared/src/sellMain/.../AppModule.kt`

## Firebase Structure

Realtime Database, top-level node first, then owner:

```
/articles/{sellerId}/{articleId}          # Public product data, readable by every signed-in user
/seller_articles/{sellerId}/{articleId}   # Seller-only: purchase price, markup, sourcing
/orders/{sellerId}/{yyyyMMdd}/{orderId}   # Orders by pickup date
/demo_orders/{sellerId}/{yyyyMMdd}/{id}   # Orders from buyers the seller has not approved
/sales/{sellerId}/{yyyyMM}/{saleId}        # Booked sales (seller-only, add-only)
/sale_index/{sellerId}/{orderId}/{saleId}  # = yyyyMM: which sales belong to an order
/stock_movements/{sellerId}/{yyyyMM}/{id}  # Stock ledger, append-only (seller-only)
/stock/{sellerId}/{articleId}              # The level those movements add up to
/markets/{sellerId}/{marketId}            # Seller's markets, readable by every signed-in user
/ui/{sellerId}/{screenId}                 # Screens the seller composes for the buy app (ScreenSpec; today the home)
/seller_ui_actions/{sellerId}/{id}        # Buttons, announcements and message boxes the seller publishes into the buy app
/seller_inbox/{sellerId}/{messageId}      # What buyers sent back through a published message box (seller-readable, add-only)
/seller_profile/{sellerId}                # Seller profile
/buyer_profile/{buyerId}                  # Buyer profile with order history
```

An order records where it came from in `Order.origin` — `DEMO`, `TRANSITIONED` or
`PRODUCTION`. The *path* is the access and traffic boundary (the seller subscribes to
`/orders` only, never `/demo_orders`); the flag is provenance. On the seller approving a
buyer, their demo orders move into `/orders` as `TRANSITIONED` in one multi-path update.
`doc/guides/demo-order-provenance.md` has the model and the open abuse-containment questions.

An article's two halves are always written and deleted together in one
multi-path update (`ArticleNodes`); the seller app reads them through
`SellerArticleRepository`, buyers through `ArticleRepository`. Every node and
its access rules: `firebase/database.rules.json` (tests in `firebase/tests`).

## Feature Flags

In `FeatureFlags.kt`:
- `authProvider` - FIREBASE, GITLIVE, AUTO
- `useGitLiveStorage` - Storage provider selection
- `gitLiveRolloutPercentage` - Gradual migration control

## Coding Conventions

### State Management
- Use `StateFlow` (not LiveData)
- Use sealed interfaces for UI states
- Keep ViewModels platform-agnostic

### Compose
- Hoist state to Screen level
- Pass callbacks, not ViewModels to children
- Use `koinViewModel()` for injection

### Naming
- Screens: `*Screen.kt` (stateful), `*Content` (stateless)
- ViewModels: `*ViewModel.kt`
- Actions: `*Action` sealed interface
- States: `*State` or `*UiState`

## Common Tasks

### Add New Screen

1. Create `NewScreen.kt` with ViewModel injection
2. Add route to `NavRoutes.kt`
3. Add to NavGraph (`BuyNavGraph.kt` or `SellNavGraph.kt`)
4. Register ViewModel in AppModule

### Add Repository

1. Define interface in `domain/repository/`
2. Create GitLive implementation in `data/repository/`
3. Register in Koin module

### Add Localized String

1. Add to `shared/src/commonMain/composeResources/values/strings.xml`
2. Add translation to `values-en/strings.xml`
3. Use: `stringResource(Res.string.my_string)`

## Documentation

`doc/` is organized by lifecycle. **Start at `doc/README.md`** — it indexes every
file with its status.

| Folder | Means |
|--------|-------|
| `doc/guides/` | How the app works now; verified against the code |
| `doc/design/` | Proposed, not built |
| `doc/plans/` | Work in flight |
| `doc/reports/` | Dated snapshots, accurate as of their date |
| `doc/archive/` | Superseded or done; kept as history |

Most-used:
- `doc/guides/architecture.md` - MVVM, state patterns, core state abstractions
- `doc/guides/navigation.md` - Routes, per-flavor nav graphs
- `doc/guides/auth-and-accounts.md` - Startup auth, guest accounts, linking, deletion
- `doc/guides/ordering-business-rules.md` - Order logic, per-market pickup, editing
- `doc/guides/stock-driven-availability-design.md` - Stock vs. demand, derived `available`, refill reminder
- `doc/guides/design-system.md` - Theme tokens and the component kit (`ui/kit`): the `Component(spec, onAction, modifier, state)` shape, tags, guard tests
- `doc/guides/server-driven-ui.md` - The buyer's top bar and home screen drawn from seller data (`ScreenSpec` at `ui/{sellerId}/home`), and the seller's home editor
- `doc/guides/seller-ui-actions.md` - Seller-published top-bar buttons and the home-title announcement; the scheme is never stored
- `doc/guides/quick-message-wishbox.md` - The seller's published message box, the `seller_inbox` it sends to, and the `active`/`persistence` flags on every published row
- `doc/guides/build-flavors.md` - applicationIds, BuildKonfig, the combined build
- `doc/guides/theme.md` - The Bodenschätze palette from the flyer, the Nachterde dark scheme, the brown bars; never take colour from a palette constant
- `doc/guides/testing.md` - Source sets, fakes, how to run what
- `doc/plans/TODO.md` - Feature status and roadmap
- `doc/plans/pre-release-checklist.md` - What must happen before a release reaches a user

Note: `docs/` at the repo root is the GitHub Pages site (privacy/terms/support),
not developer documentation. It is on the Bodenschätze palette since 2026-11-20,
the same values as the app — see `GITHUB_PAGES_SETUP.md`. The store listings point
at the **root** copies (`docs/privacy.html` and siblings) while the app's About
screen links the localized `docs/de/`; both sets are live, so a change to one needs
the same change to the other.

Guest access, for the avoidance of doubt: **the buy flavor does not sign anyone in
automatically.** A buyer with no session sees the login screen, and an anonymous
account is created only if they tap "Continue as Guest".

## Current Status

- Android: Functional for both flavors
- iOS: In progress with known issues
- Web: the **Compose web app is not maintained** and is not coming back. The `js(IR)`
  target and `webApp` module stay in the build but dead; `compileKotlinJs` is expected
  to fail, the breakage grows with every new `expect` in `commonMain`, and a web break
  is not a regression. Do not add `jsMain` actuals.
  The public web surface is a **static Sortiment page** instead, meant for
  `bodenschaetze.cutthecrap.link`. Built and working **locally** since 2026-12-07 in
  `web/sortiment/` (read its README first); **not deployed**, and local-only by
  decision until the PAngV items are answered. It carries the read-only browse half of
  the buy app's overview screen — search, category chips, sort, an article dialog,
  shareable links — and §5a of the design doc records the four places it differs from
  the app on purpose. Prices are precomputed on the JVM by
  `SortimentCatalogTest` with the real `resolvePrice` — never re-implement a price
  rule in the page's JavaScript. Design:
  `doc/design/catalogue-on-cutthecrap-subdomain.md`.
- Localization: German (primary), English

## Test Devices and Accounts

Verification runs against **Firebase dev** (`fire-one-58ddc`, the `default`/`dev`
alias), which every debug build already points at. Each app has a fixed device and account:

| App | Device | Account | Who signs in |
|-----|--------|---------|--------------|
| sell (debug) | Android emulator, AVD `newverse_seller` (API 36, Play image) | the dev seller `cPkcZSiF3LMXjWoqW6AqpA9paoO2`, **Google sign-in only** | the user, once, by hand |
| buy (debug) | iOS simulator `newverse_buyer` (iPhone SE 3rd gen, iOS 26.4; small and light) | test buyer `bcQHALrRkuSljXKdO6sxhHlnhNv2`, email/password | Claude, via Maestro |

- The seller emulator keeps its Google session in the AVD (quick-boot snapshot); do not
  wipe its data or cold-boot it with `-wipe-data`. Boot with
  `~/Library/Android/sdk/emulator/emulator -avd newverse_seller -no-boot-anim`, then
  `./gradlew :androidApp:installSellDebug` and
  `adb shell am start -n com.together.sell/com.together.newverse.android.SellMainActivity`.
- The buyer's credentials live in `.claude/test-accounts.local.env`, never in the repo
  (`.claude/` is gitignored). The session survives app restarts, so signing in is only
  needed after a reinstall that wipes data or a sign-out. The flow is
  `.claude/maestro/buyer-login.yaml` (its header shows how to run it).
- Build the buyer for the simulator with `xcodebuild build -workspace iosApp/iosApp.xcworkspace
  -scheme iosApp-Buy -configuration Debug-Buy -destination "id=<udid>" -derivedDataPath
  build/ios/sim-dd`; the shared pod's script phase runs Gradle itself.
- iOS logs: `Log` prints to stdout, which the unified log (`log show`) never sees. Launch
  with `xcrun simctl launch --terminate-running-process --stdout=build/ios/buy-app.log
  --stderr=build/ios/buy-app.log <udid> com.together.buy` (an absolute path under the
  project; the file must exist first). Android: `adb logcat`, debug builds only.
- Maestro on iOS leaves the app in the background when a flow ends. That is not a
  crash; `xcrun simctl launch <udid> com.together.buy` brings it back. Compose exposes
  icon buttons by their content description (e.g. "Menge erhöhen"), not by the glyph.
- Flows that need no account live in `maestro/` and start fake mode themselves
  (`maestro --device <udid> test maestro/buy/home.yaml`; `maestro/README.md`).
- **Fake mode** (debug builds): both apps can start on in-memory fakes instead of
  Firebase, from a named scenario: `--es backend fake --es scenario sample` with
  `am start -S` on Android, `-backend fake -scenario sample` after the bundle id with
  `simctl launch` on iOS. Add `fault orders:denied` (or `articles:offline`,
  `all:slow`…) to force an error state, or `snapshot humus.json` to replay a
  `/humus` capture copied into the app's files (`testing.md`, "Replaying a snapshot"). A red "FAKE · sample" label marks every screen. Prove UI and
  logic there first; it writes nothing to dev and leaves both sign-ins alone. Details:
  `doc/guides/testing.md`, "Fake mode".
- Device tests write to dev. Capture `database:get /` right before a test, diff after,
  and revert only what the test changed: the user works in dev too, and restoring a
  whole node from an older snapshot undoes their changes.

- **Branch `humus` works in `/humus`.** Its builds put `DB_ROOT = "humus"`
  (`shared/build.gradle.kts`) in front of every path, through `DbRoot`. `/humus` is a
  one-time copy of the dev tree from 2026-12-09, and the two trees drift apart from there, so
  on this branch take the before/after capture with `database:get /humus`. Things to know:
  - Auth and Storage are shared by both trees. Never delete a product image from a test.
    An account deleted from a branch build is cleaned out of `/humus` only.
  - Rules: edit `firebase/database.rules.json` as always, then run
    `node firebase/scripts/build-humus-rules.mjs`. `firebase.json` deploys the generated
    `database.rules.humus.json` (root rules plus the `/humus` copy). Run the rules tests with
    `npm test` and `npm run test:humus`.
  - A device runs either the main build or the branch build, never both. After switching,
    reinstall and sign the buyer in again with Maestro.
  - **Brands are packs** (`brands/<id>/`, read `brands/README.md`): ids, identity,
    Impressum, theme, logo, Android resources and iOS icon per brand, chosen with
    `-Pbrand=<id>` (iOS: `brands/build-ios.sh`); default `bodenschaetze`. No app code
    names a brand (`BrandNameGuardTest`). `beispielhof` is made up and runs in fake mode
    only (`--es brand beispielhof` / `-brand beispielhof`, or the About screen's debug
    switcher). The branch may never merge into `main`: it is the whitelabel proof of concept.
- The dev seller has **no password**. Do not try the email/password form, and do not
  create a substitute seller: the buy app's debug build is bound to this uid
  (`sellers.dev` in `brands/bodenschaetze/brand.json` on branch `humus`, `DEV_SELLER_ID`
  in `shared/build.gradle.kts` on `main`). If the emulator's session is gone,
  stop and ask the user to sign in again.
- Prod (`bodenschaetze-a988e`, alias `prod`) is denied to Claude in
  `.claude/settings.json` (local to this machine, as all of `.claude/` is gitignored). Anything against prod is run by the user with `!`.
- The `firebase` CLI is logged in as the user and has admin rights. Its reads and writes
  bypass the security rules, so they prove nothing about what the app may do; only the
  apps on the devices run under the real rules.
- Android debug signing uses `debug.keystore` in the repo root (gitignored, a copy of
  `~/.android/debug.keystore`). Its SHA-1 `0eb1fa…2a65` is registered on both dev
  Android apps; without that, Google sign-in fails on the emulator. On a new machine,
  register that machine's key with `firebase apps:android:sha:create`.

## Debug Tips

```bash
# Filter logs
adb logcat -s "BasketViewModel" -s "GitLiveAuthRepository"

# Check auth state
adb logcat | grep -E "Auth|Firebase"
```

Both need a **debug** build. A release APK logs nothing below `Log.e`, even the
unminified one `install-sell-release.sh` sideloads: the level follows
`android:debuggable`, not R8 (`Log.kt`, `DebugConfig.android.kt`). The release block
in `androidApp/build.gradle.kts` has the line to uncomment when a sideloaded release
needs to talk.
