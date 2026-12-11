# Testing Guide

**Status:** current — counts and layout verified on 2026-10-26
**Scope:** `shared/src/{commonTest,testBuy,testSell}`,
`androidApp/src/androidTest`, `firebase/tests`

## Test credentials

```
Buyer:  test@buyer.com  / password123
Seller: test@seller.com / password123
```

## Running tests

```bash
# Shared unit tests, per flavor
./gradlew :shared:testBuyDebugUnitTest
./gradlew :shared:testSellDebugUnitTest

# A single class
./gradlew :shared:testBuyDebugUnitTest --tests "*.BuyAppViewModelTest"

# Android instrumentation
./gradlew connectedAndroidTest
./gradlew connectedAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.class=com.together.newverse.android.authentication.LoginCases

# Firebase security rules (needs the emulator)
cd firebase/tests && ./run-tests.sh
```

In a **git worktree**, symlink `tmp/` and `debug.keystore` in before any
`androidTest` build, or the build fails.

## Source sets

There are three Kotlin test source sets, and which one a test belongs in is decided
by what it needs rather than what it tests:

| Source set | What goes there | Files | `@Test` |
|------------|-----------------|-------|---------|
| `commonTest` | Model, parser, repository, util, core state — anything flavor-agnostic. (The fakes moved to `commonMain`, see [Fakes](#fakes).) | 74 | 948 |
| `testBuy` | Tests that need buy-flavor `BuildKonfig` or `buyMain` types | 28 | 326 |
| `testSell` | Tests that need sell-flavor `BuildKonfig` or `sellMain` types | 15 | 315 |
| **Total** | | **117** | **1589** |

No single run executes all 1589: `commonTest` runs in both flavors, so
`testBuyDebugUnitTest` reports 1274 (948 + 326) and `testSellDebugUnitTest`
1263 (948 + 315). Both were green on 2026-11-09, with nothing skipped or
`@Ignore`d. The file counts include fakes and helpers, which carry no `@Test` of
their own.

A ViewModel test lands in `testBuy`/`testSell` because `BuyAppViewModel` and
`SellAppViewModel` live in the flavor source sets. Everything they depend on —
`MainDispatcherRule` in `commonTest`, the fakes and `TestData` in
`commonMain/.../data/fake/` — is visible to both.

```
shared/src/commonTest/kotlin/com/together/newverse/
├── test/              # MainDispatcherRule
├── domain/model/      # Order, Market, Stock*, pricing
├── domain/reminder/
├── data/firebase/     # *Nodes multi-path writes
├── data/parser/       # BNN parser
├── data/repository/
├── ui/state/core/     # AsyncState, AuthAwareState, FormState
├── ui/components/
└── util/
```

## Fakes

Fake-first: a test uses a fake repository, not a mock framework. Since 2026-12-10
the fakes live in `commonMain/.../data/fake/` (package
`com.together.newverse.data.fake`), not in `commonTest`, because the apps use the
same ones in fake mode (below). One fake per repository interface:

`FakeArticleRepository`, `FakeAuthRepository`, `FakeBasketRepository`,
`FakeBuyerContactRepository`, `FakeInvitationRepository`, `FakeMarketRepository`,
`FakeMessageRepository`, `FakeOrderRepository`, `FakeProfileRepository`,
`FakeSaleRepository`, `FakeSellerArticleRepository`, `FakeSellerConfig`,
`FakeSellerEventRepository`, `FakeSellerInboxRepository`,
`FakeSellerUiActionRepository`, `FakeStockRepository`, `FakeStorageRepository`,
`FakeTextFileSharer`, plus `TestData`.

When you add a repository interface, add its fake in the same change, and bind it
in `di/FakeBackendModule.kt`. Otherwise every ViewModel test that touches it is
blocked, and fake mode silently falls through to Firebase for it.

Fakes are common code now: no JVM-only APIs in them (`kotlin.time.Clock`, not
`System.currentTimeMillis()`). They compile into release builds too, but only a
debug build can select them.

## Fake mode: the apps without Firebase

Debug builds of both apps can start on the fakes instead of Firebase, seeded from a
named scenario (`data/fake/FakeBackend.kt`). Nothing is read from or written to the
database; what the app writes stays in memory until the process ends. Every screen
carries a red **FAKE · scenario** label (`ui/debug/FakeBackendFrame.kt`, test tag
`FakeBackendMarker`), so a screenshot can't pass for real data.

| Scenario | What it is |
|----------|------------|
| `sample` (default) | `TestData` catalogue and markets under the build's seller; the buy app signed in as an approved buyer with past orders, the sell app as the seller |
| `cold-start` | Catalogue and markets only; nobody signed in |
| `themed` | `sample` under a second brand: the theme's green turned blue, the name "Probehof" |
| `published` | `sample` with the seller's rows in the buyer's bar: an announcement, a message box, a choice picker, two links |
| *(snapshot)* | Not a scenario key: `snapshot <file>` replays an RTDB export; see below |

```bash
# Android: -S stops the app first. The choice is made once per process, on the first launch.
adb shell am start -S -n com.together.sell/com.together.newverse.android.SellMainActivity \
    --es backend fake --es scenario sample

# iOS simulator
xcrun simctl launch --terminate-running-process <udid> com.together.buy -backend fake -scenario sample
```

Launching without the arguments (again with `-S` / `--terminate-running-process`)
returns to the real backend. Fake mode never touches the Firebase Auth session, so
the seller's Google sign-in and the test buyer's session survive it.

Proof comes in two stages: fake mode for UI, logic and states; then the real
backend for rules, sync, the GitLive mapping and platform quirks.

### Fault injection

A `fault` argument makes chosen repositories fail or answer late, for error states
that cannot be forced reliably against Firebase:

```bash
adb shell am start -S -n com.together.sell/com.together.newverse.android.SellMainActivity \
    --es backend fake --es scenario sample --es fault orders:denied
xcrun simctl launch --terminate-running-process <udid> com.together.buy \
    -backend fake -scenario sample -fault articles:offline,brand:slow
```

The value is `area:kind[,area:kind…]` (`data/fake/Faults.kt`). Areas: `articles`,
`orders`, `profile`, `markets`, `brand`, and `all` for every area not named on its
own. Kinds: `denied` and `offline` fail with Firebase's own messages
("Permission denied", "Client is offline"); `slow` answers after 4 s, long enough to
screenshot a loading state. The faults sit in decorators (`FaultyRepositories.kt`)
around the fakes, on the reads a screen loads from and the writes a user triggers;
the label shows them ("FAKE · sample · orders:denied").

### Replaying a snapshot

`snapshot` seeds the fakes from an RTDB export instead of a scenario: a `/humus`
capture, the whole dev tree (its `/humus` copy is used), or a
`firebase/fixtures/` file. A state seen in dev can then be looked at again, offline
and repeatably, with faults on top if needed. The file goes into the app's own
folder first:

```bash
firebase database:get /humus --project dev > humus.json

# Android (debug builds allow run-as)
adb push humus.json /data/local/tmp/ && \
  adb shell run-as com.together.sell sh -c "'mkdir -p files && cp /data/local/tmp/humus.json files/'"
adb shell am start -S -n com.together.sell/com.together.newverse.android.SellMainActivity \
    --es backend fake --es snapshot humus.json

# iOS simulator
cp humus.json "$(xcrun simctl get_app_container <udid> com.together.buy data)/Documents/"
xcrun simctl launch --terminate-running-process <udid> com.together.buy \
    -backend fake -snapshot humus.json -user <buyer uid>
```

`user` picks who is signed in; without it the sell app is the seller and the buy
app the first approved buyer. Imported through the repositories' own readers
(`ArticleNodes`, `MarketNodes`, `OrderNodes`, `ProfileNodes`, `BrandNodes`;
`data/fake/SnapshotImport.kt`): articles, markets, seller profile, orders and demo
orders, access records, the signed-in buyer's profile, the brand. Not imported:
sales, stock, published UI actions, the inbox. The label shows the file name.
Delete the copy from the device afterwards; it holds real profiles.

Checked on 2026-12-10: a `/humus` replay shows the seller's overview figure for
figure and the test buyer's home screen identical to the live app. That needed the
fake order repository to choose the buyer's order the way the real one does
(`BuyerOrderSelection`); before, it took the first order it held.

### Maestro flows in fake mode

`maestro/` holds flows that start either app in fake mode on their own (`launchApp:
arguments:`) and find everything by kit tags: the buyer's home and order path on the
simulator, the seller's stock screen on the emulator. No account, nothing written.
`maestro/README.md` lists them and the platform differences they had to handle.

## Instrumentation tests

`androidApp/src/androidTest/`, Espresso, with:

- `utils/BaseTest.kt` — login/logout helpers
- `utils/IdleMessenger.kt` — `IdlingResource` for async work
- `androidApp/src/debug/.../TestContainerActivity.kt` — debug-only host activity

Classes: `LoginCases`, `CatalogUploadTests`, `ProductDataTests`,
`OfferProductDataTests`, `LowPriceOfferProductDataTests`, `ImageUploadArticleTests`,
with their row data under `android/data/`.

`CatalogUploadTests` uploads price and image data idempotently — it can be re-run
against the same catalog without duplicating rows.

> The `BuyerStoriesRunner` / `BuyerStory` scripted walkthroughs described in earlier
> versions of this guide no longer exist. `androidApp/src/debug/` now holds only
> `TestContainerActivity` and Compose `Previews`.

## Compose UI tests

New on 2026-11-09, and so far one class: `testBuy/.../BrandActionRenderTest.kt`. These
run on the JVM with the ordinary unit tests — no device, no emulator — so
`./gradlew :shared:testBuyDebugUnitTest` runs them with everything else.

What makes that work is in `shared/build.gradle.kts`:

- `compose.uiTest` in `commonTest`,
- Robolectric, `ui-test-junit4-android`, `ui-test-manifest` and `activity-compose` in
  the `testBuy` and `testSell` source sets (`testSell` since 2026-12-10),
- `android.testOptions.unitTests.isIncludeAndroidResources = true`, without which
  `stringResource` returns nothing and every text assertion fails for the wrong reason.

A test needs the runner, an SDK and a locale, then the rule:

```kotlin
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "en")
class MyScreenTest {
    @get:Rule val composeRule = createComposeRule()
}
```

Pin the locale. German lives in `values/` (the default) and English in `values-en/`, so
asserting on an English string is also an assertion that the resource resolved rather
than fell back.

**`runComposeUiTest` does not work here** — it throws `NullPointerException`, because
the shared module has no JVM/desktop target and an Android unit test has no Compose
platform of its own without Robolectric. Use `createComposeRule()`.

**Prefer pinning the rule, not the pixels.** `BrandAction` keeps its decision in a pure
`brandSeat()` function that `BrandActionTest` covers with ordinary unit tests; the UI
test then only asserts what a pure function cannot — that a tap opens the menu rather
than navigating, that each row calls back with its own target, and that the rows are
drawn in the promised order. Order is asserted from `positionInRoot.y`, not from the
semantics tree's print order: a menu composed correctly and drawn wrongly still reads
wrong to the buyer. Note that `onRoot()` finds **two** roots once a `DropdownMenu` is
open, since the popup is a root of its own.

## Firebase security rules tests

`firebase/tests/` is a JS suite against the emulator, one file per node group:
`access`, `articles`, `conversations`, `invite-tokens`, `market-eligibility`,
`markets`, `profile-orders-events`, `sales`, `stock`. Every rules change needs a
test here — the rules are the only thing standing between a buyer and another
buyer's data.

## Behaviours worth asserting

- **Pickup day is per market** (`Market.dayOfWeek`), not globally Thursday. A seller
  with one market happens to run Thursdays. See `guides/ordering-business-rules.md`.
- **Edit deadline** keeps its *distance* from the pickup day across markets, rather
  than pinning a weekday — `Market.scheduleConfig()`.
- **A buyer may order for the next open slot only** (decided 2026-10-16).
- Order status: `DRAFT → PLACED → LOCKED → COMPLETED`.
- Cart badge count matches the basket.
