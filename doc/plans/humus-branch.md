# Long-lived branch `humus`: the whole plan

## Context
The app should become **whitelabel**, **theme-agnostic**, **accessible**, **built from clear, composable components**, and in the end **server-driven**.

Today:
- Brand and seller are compiled in: `DEV/PROD_SELLER_ID`, iOS keeps a hand-copied list of the ids, and the name "Bodenschätze" sits in strings and colours.
- The theme is Material 3 with good colour roles. Spacing and shapes are not tokenised: about 1150 `dp` literals and 84 inline shapes.
- There is no component layer. Material is used directly everywhere (about 100 `TextButton`s and 85 `Card`s), and screens reach 2.6k lines.
- Accessibility semantics are used often, but nothing enforces them: no touch-target floor, no font-scale handling, no a11y tests.
- Server-driven UI is limited to `seller_ui_actions`, and those are rendered by a hand-written `when` in `AppScaffold.kt`.

The user's order: whitelabel together with the theme foundation first. That work already defines the server models and the components, so accessibility and server-driven UI build on it. The user's `MyIconAction` and `MyAvatar` snippets set the component style:
- layered tokens (`AppTheme.semantic.*`, `AppTheme.component.<name>.*`)
- a sealed style or type that carries the content
- a skeleton state and test tags
- few parameters, ideally fewer than 5

---

## Guiding rules (apply to every phase)
1. **Data first.** Brand, theme and component specs are plain `@Serializable` data: token keys, numbers and colour hex values. No `Painter`, `Dp` or lambdas in a spec. The Bodenschätze defaults are just the first instance of that data, so the same models later come from Firebase.
2. **Component shape:** `Component(spec, onAction: (KitAction) -> Unit, modifier = Modifier, state = UiState.Ready)`, at most 4 parameters.
   - `spec`: what it is (content, variant, size, label, `id`).
   - `state`: what is happening now: `Ready | Disabled | Loading` (Loading draws the skeleton), plus `selected` where it applies.
   - Inside: a pure `resolve(spec, state, tokens) → Look`, and the composable only draws the `Look`. "Enabled" is therefore its own input but is computed together with the style.
   - **One output channel.** A component reports everything through `onAction`, with no `onClick`/`onValueChange` parameters. This is the project's Action pattern (CLAUDE.md), extended down to the components.
7. **Components follow the `SellerUiAction` strategy** (`domain/model/SellerUiAction.kt`):
   - **The data names a behaviour the app already implements; it never carries instructions.** A spec has an optional `intent: KitIntent`, a closed `kind` plus a `value`, like `ActionKind` + `value` (e.g. `OPEN_URL`, `NAVIGATE`, `ADD_TO_BASKET`, `SEND_MESSAGE`, `DISMISS`). The scheme or route comes from the kind, never from the data (`toUri()`).
   - **The component does not act; it reports.** A tap emits `KitAction.Invoke(id, intent)`. The host decides what happens: one `when` over the intent kind that maps to the screen's `BuyAction`/`SellAction`, the way `AppScaffold` hands taps to `BuyUiAction` today. Inner events use the same channel: `KitAction.ValueChange(id, value)`, `Select(id, option)`, `Toggle(id, on)`, `Dismiss(id)`.
   - **Closed vocabularies with honest degradation.** Kinds, variants, icons (`IconKey`, like `ActionIcon` with its one `when` to a drawing) and slots are enums read with `fromStored`. An unknown name means the element is skipped. A missing optional field reads as its documented default, so older data keeps working (`ActionAudience.stored`).
   - **The slot decides what fits** (like `ActionLocation.kind`): a slot allows certain kinds and caps how many it holds, so an impossible pairing can neither be stored nor rendered.
   - **The rules live on the model, not in the renderer:** `isUsable`, `isComplete`, `readyToStore()`, `effectiveIcon`, a11y label fallback, stable order, caps. The renderer asks; it never decides.
   - **Lifecycle flags where a spec can come from the server:** `active` (parked, not deleted), `audience`, `persistence` (hide on action), with the same meanings as on `SellerUiAction`.
3. **A11y is part of `resolve` and the component,** never left to the caller:
   - The touch area is at least 48 dp, whatever the visual size.
   - A label is mandatory, or the spec explicitly marks the element as decorative.
   - State descriptions and roles are set.
   - Focus looks different from pressed.
   - A skeleton announces "loading" once.
4. **Test tags come from `spec.id`** (`"<Component>/<id>[/part]"`). No `testTagPrefix` parameter, and no `outerModifier` tricks.
5. **No Compose Styles API** until it is stable and supported in Compose Multiplatform. `resolve` is our own seam, so its inside can switch later without changing call sites.
6. **Proof in two stages** (Phase 0b): on the devices in **fake mode** for UI, logic and states, then against **`/humus`** for integration, at least once per phase and wherever rules or data shapes change. Every `/humus` check takes a before/after capture of `/humus`.

---

## Phase 0: the `/humus` sandbox (done 2026-12-09)
Done on branch `humus`:
- `DB_ROOT` (BuildKonfig) and `DbRoot` (`data/firebase/DbRoot.kt`). All 13 repositories and both `FirebaseWrites` actuals go through it. `DbRootGuardTest` fails on any direct `Firebase.database` use.
- `firebase/scripts/build-humus-rules.mjs` generates `database.rules.humus.json`. `firebase.json` deploys that file, and it is deployed to dev.
- The rules suite runs as `npm test` and `npm run test:humus`: 373 of 373 pass in both. Unit tests: buy 1390 pass; sell 1418, with only the known `WinterCatalogJsonTest` failure.
- The data is copied: `/humus` is identical to the root as of 2026-12-09 21:35.
- CLAUDE.md and `firebase/tests/README.md` describe the branch setup.

- Device check, 2026-12-09:
  - A buyer's favourite toggle on the iOS simulator was written to `/humus/buyer_profile/...` only.
  - A marker in a `/humus` article name showed up live in the seller app on the Android emulator.
  - Both were reverted, and the whole tree was identical to the pre-test capture. The root has been unchanged since the copy.

---

## Phase 0b: fake backend for the apps (decided 2026-12-09, before Phase 1 step 3)
**Progress (2026-12-10):** steps 1, 2, 4, 5, 7 (`ThemeRepository` has its fake) and the docs part of 8 done and verified on both devices; 3, 6 and the Maestro part of 8 open. What was built differs from the steps below in three places:
- Scenarios are `sample` (default) and `cold-start`. `busy-week` and `legacy-edges` are not restated in Kotlin: they arrive with the snapshot import (step 3), which reads the fixture trees themselves.
- Firebase is still initialised in fake mode; only no repository uses it. Skipping the init would have meant touching every direct SDK call outside the repositories (the buy activity's auth diagnostics, the seller's `ListenerService`) for no gain in safety.
- Android picks the mode once per process on the first launch (`am start -S`), because the `Application` cannot see intent extras.

Verified: sell on the emulator and buy on the simulator started in `sample`, showed the marker and the scenario's data; both went back to the real backend with their sign-ins intact; `/humus` byte-identical before and after. Unit tests: buy 1356, sell 1386, only the known `WinterCatalogJsonTest` failing (the 50 tests of the deleted `InMemoryAuthRepository` are gone, 4 scenario tests are new).

**Goal:** both apps can start on the devices with fakes instead of Firebase, from a known starting state. A change is proven, or an error reproduced, without touching dev data. Firebase is the second stage of proof, not the only one.

**Today:**
- Unit tests already use fakes only (`commonTest/.../test/Fake*Repository`, 16 of them, plus `TestData`; rule in `doc/guides/testing.md`).
- The apps on the devices always talk to Firebase.
- `commonMain/.../data/repository/Mock*Repository` and `InMemoryAuthRepository` (654 lines) are wired nowhere: dead remains of an earlier start.
- No fakes yet for `SellerEventRepository` and `BuyerContactRepository`.

**Steps:**
1. **One set of fakes for tests and apps.** Move `Fake*` out of `commonTest` into `commonMain/.../data/fake/`, so debug builds can wire them too and tests keep using them unchanged. Add the two missing fakes. Delete the dead `Mock*` classes. They compile into release builds too, but are wired only in debug; that small binary cost is accepted.
2. **Scenarios: named starting states** in Kotlin, built on `TestData`, mirroring `firebase/fixtures/` (`cold-start`, `busy-week`, `legacy-edges`), plus `humus-snapshot` later.
3. **Snapshot import (later):** load an RTDB JSON export (e.g. a `/humus` capture) into the fakes through the pure map parsers. `ArticleNodes`, `SaleNodes`, `StockNodes` and `MarketNodes` have them already. The order and profile parsing still inside the repositories moves into `OrderNodes`/`ProfileNodes`, which is worth doing anyway. Then an error state captured in dev can be replayed exactly.
4. **Switched at launch, debug builds only:**
   - Android: intent extras `--es backend fake --es scenario busy-week`.
   - iOS: launch arguments `-backend fake -scenario busy-week` (`simctl launch … -backend fake`).
   - In fake mode, Firebase is never initialised, and a `fakeBackendModule(scenario)` replaces the GitLive bindings in `AndroidDomainModule`, `IosDomainModule` and both flavour `AppModule`s.
   - A visible "FAKE · busy-week" marker on screen, so a screenshot can never be mistaken for real data.
5. **Fake auth:** the scenario decides who is signed in (buyer, seller, guest, nobody). The seller app becomes testable without the Google session.
6. **Fault injection:** a scenario or launch argument makes chosen repositories answer `permission denied`, `offline` or slowly, for error analysis that cannot be forced reliably against Firebase.
7. **Every new repository comes with its fake**, starting with `ThemeRepository` (Phase 1 step 3), whose fake can deliver a changed theme document to show a brand switch before anything is in Firebase.
8. **Maestro and docs:** flows can start the app in fake mode. Document it in `doc/guides/testing.md` and in CLAUDE.md "Test Devices and Accounts".

**Proof in two stages, from here on:**
1. **Fake:** UI, logic and states. Fast, repeatable, no dev data touched.
2. **`/humus`:** integration (rules, sync between devices, GitLive mapping, platform quirks such as iOS booleans), once per phase or wherever rules or data shapes change.

**Verify:**
- Both apps start on the devices in fake mode with `busy-week`, showing the marker and the scenario's data.
- `/humus` is unchanged after a session.
- An injected `permission denied` shows the app's error state.
- All unit tests still pass with the moved fakes.

---

## Phase 1: theme foundation (Bodenschätze's values in Firebase)
**Progress (2026-12-10):**
1. Done: `ThemeSpec`, `SemanticMapping`, `resolveTheme`, `BodenschaetzeTheme`; `NewverseTheme` draws from it, unchanged on the devices.
2. Done (superseded 2026-12-16 by Phase 7: the theme is `brands/bodenschaetze/theme.json`, the source rather than generated): `firebase/brand/bodenschaetze.theme.json` is written from the Kotlin value by `BodenschaetzeThemeJsonTest` (`-Dtheme.write=true`; a stale file fails the test). Rules for `/brand/$sellerId` (`theme` only, shape checked loosely; the app validates the rest) with `firebase/tests/brand.test.js`, 380/380 at the root and under `/humus`, deployed to dev. Pushed to `/humus/brand/{devSeller}/theme`; the read-back equals the file except the empty `overrides`, which Firebase does not store and which decodes to its default.
3. Done: `ThemeRepository` (`GitLiveThemeRepository`, parsing in `ThemeNodes`), `ThemeCache` per platform, `ThemeSync` → `ActiveTheme` → `NewverseTheme`; fakes `FakeThemeRepository` and `InMemoryThemeCache`, and a `themed` scenario. Verified: `themed` turned both apps blue in fake mode; on the real `/humus`, setting `primary.t40` to `#0B4F8A` turned both apps blue live, without a restart, and restoring `#0A6308` turned them back; `/humus` identical before and after.
4. Done: `Color.kt`, `Type.kt` and `Shape.kt` moved to `commonTest/.../ui/theme/golden/` as the frozen reference for the equality test; the deprecated aliases, `Gray*` and the unused semantic colours deleted. `ColorLiteralGuardTest` (exempting `ui/theme/spec/`, `ui/debug/` and Google's red on the sign-in placeholder) proven to fail on a literal in `shared` and in `androidApp`.

**Phase 1 is done** (2026-12-10). Not done from "Migration" below: the `dp` and shape literals, which move to `AppTheme.dimens` screen by screen with Phase 3.

Deviation from "Single source" below: the source is the Kotlin value `BodenschaetzeTheme`, and the JSON is generated from it, not the other way round. Kotlin gets compile-time checks and needs no resource loading before the first frame; the staleness test keeps the two equal.

**Goal:** every visual value of the app comes from one theme document. The bundled copy is the fallback, and the live copy is in `/humus/brand/{sellerId}/theme`. Nothing changes visibly.

The user's three-layer token model (base, semantic, component) is the inspiration, not a template. Every name below comes from what newverse uses today, measured on 2026-12-09.

### Base: what a brand supplies (data, in Firebase)
- **Colour families with tone keys.** A brand names its colours by family and tone, not by meaning: `primary`, `secondary`, `tertiary`, `neutral`, `neutralVariant`, `error`, plus `positive`, `warning` and `info` (unused today and optional). Each family maps tone keys to hex values. For Bodenschätze:
  - `primary`: `t10 #052E03`, `t20 #053902`, `t40 #0A6308` (the brand green), `t80 #8FD47F`, `t90 #C6E8BC`
  - `tertiary`: `t15 #4A2500`, `t40 #8F4A0E`, `t70 #FA9C4D` (the badge orange), `t80 #FFB77C`
  - `secondary` (soil), `error`, `neutral` (paper, card, ink, the surface containers, Nachterde) the same way, with every hex in `Color.kt` and none invented.

  The keys carry a `t` prefix because Firebase turns objects with numeric keys into arrays.
- **Dimensions,** from the measured use:

  | Token | Values |
  |---|---|
  | `spacing` | `xxs 2`, `xs 4`, `s 8`, `m 12`, `l 16`, `xl 20`, `xxl 24`, `x3l 32`, `x4l 40`, `x5l 48` (covers about 95 % of today's padding, spacing and size values) |
  | `radius` | `xs 4`, `s 8`, `m 12`, `l 16`, `xl 20`, `xxl 24`, `x3l 28`, `circle` |
  | `elevation` | `none 0`, `low 2`, `mid 4`, `high 6`, `top 8` |
  | `stroke` | `thin 1`, `medium 2` |
- **Typography:** a font key (`default` today) and, per role, size, line height, weight and letter spacing. These are today's `Type.kt` values.

### Semantic: what the app means (code, overridable)
- **Colour roles** are the Material roles the screens use today: `primary` and `onPrimary` through `surfaceContainer*`, `outline*` and `inverse*`, 28 of them in use. Plus `bar` (container, content, selectionIndicator, onSelectionIndicator, now a role instead of `LocalBarColors`) and `status` (positive, warning, info).
- **Mapping:** one per mode (light and dark), each role pointing to `family.tone`. Example: light `primaryContainer → primary.t90`, dark `primaryContainer → primary.t40`. The mapping is code: the same for every brand, and it carries the rules in `theme.md`, such as orange as fill only and the bars brown in both modes.
- **Overrides:** a brand may point any role to a different `family.tone` (data, next to the base). Bodenschätze needs none if the mapping is right; that's the test.
- **Typography roles** keep the Material names used today: `bodyMedium` 132 uses, `bodySmall` 108, `titleMedium` 76, and so on. `amount` (prices) is the first app-specific role.
- **Validation:** every reference resolves, and each text/background pair meets WCAG AA contrast in both modes. A theme that fails falls back to the bundled one and logs a warning.

### Component: only for components that exist
Component tokens are derived from semantic in code and added with each kit component in Phase 3. The one component token in Phase 1 is the bars, which replace `BarColors`.

### Runtime
- `ThemeSpec` (`@Serializable`) holds the base and the overrides. `resolve(spec, dark)` returns the `AppTokens` (Compose `Color`/`Dp`/`TextStyle`).
- `AppThemeProvider` provides `AppTokens` through `staticCompositionLocalOf`, **and builds the M3 `ColorScheme`, `Typography` and `Shapes` from them**, so the 1150 existing call sites keep working.
- `NewverseTheme`, `NewverseLightTheme` and `NewverseDarkTheme` keep their signatures.
- **Single source:** `composeResources/files/brand/bodenschaetze.theme.json`. The app bundles it as the fallback, a script pushes the same file to `/humus/brand/{sellerId}/theme`, and a test decodes it and asserts that the resolved M3 schemes equal today's `Light*`/`Dark*` values, colour for colour. After that, the `Light*`/`Dark*`/`Boden*` constants and the unused ones (`Gray*`, `SuccessGreen`, `InfoBlue`, `WarningOrange`, `ErrorRed`, the deprecated aliases) are deleted.
- **Reading the live theme:** `ThemeRepository` reads `/humus/brand/{sellerId}/theme` through `DbRoot` and caches the last valid copy for the next cold start. Order of preference: live, then cached, then bundled.
- **Rules:** `/brand/$sellerId` is readable by every signed-in user and writable only by that seller. Tests in `firebase/tests/brand.test.js`.

### Migration
- `dp` and shape literals move to tokens screen by screen in Phase 3, not as one sweep.
- A guard test: no `Color(0x…)` outside the theme, no theme constants imported outside `ui/theme`.

### Verify
- The equality test: resolved schemes equal today's values, light and dark, plus the bars.
- Contrast and validation tests.
- Rules tests: `npm test` and `npm run test:humus`.
- On the devices: both apps look unchanged. Then change `primary.t40` in `/humus` and the buyer's simulator turns that green after a restart (live where possible); restore the value.

---

## Phase 2: whitelabel (brand as data, seller binding as config)
**Goal:** a new seller or brand needs data plus a build configuration, not code changes.

**Progress (2026-12-10):** split into 2a tenant ids, 2b identity as data, 2c name and logo in the UI, 2d the seller's editor, 2e the guide.
- 2a done: `TENANT_ID`, `DEV_SELLER_ID`, `PROD_SELLER_ID` in `shared/build.gradle.kts` reach every platform through BuildKonfig (`TenantConfig`); the copies in `DefaultSellerId.ios.kt` and `.js.kt` are gone. `GitLiveArticleRepository.DEFAULT_SELLER_ID` is deleted; the article and order repositories read the injected `SellerConfig`. Koin now loads the platform module before the flavour module, so the buy flavour's `SellerConfig` wins, as its comment always said (no behaviour change today: a buyer can only have the default seller). `TenantConfigTest` fails on a seller id written out in `shared`, `androidApp` or `iosApp`. The shared test tasks now declare `androidApp` and `iosApp` sources as inputs, so the source guards re-run when those change (they did not before). Verified on both devices: start and show their data; `/humus` unchanged.
- 2b done: `BrandIdentity` (`ui/brand/`) at `brand/{sellerId}/identity`, rules and 4 rule tests (384/384 at the root and under `/humus`, deployed to dev). The theme's repository, cache and sync became generic over the document: `BrandRepository`, `BrandCache`, `DocumentSync`/`BrandSync` → `ActiveBrand`. The `themed` fake scenario is now a whole second brand ("Probehof"). Found on the device and fixed: on iOS a missing node reads as `NSNull`, so a removed document counted as unreadable and the cached one stuck for good; the repository now asks `snapshot.exists`.
- 2c done: `nav_home`, `a11y_home_brand_about`, `a11y_brand_menu` take `%1$s`; `app_name` is gone in favour of `brandWordmark()`; the About screen's tagline, mission and privacy link come from the identity with the resources as fallback; `AppLogoMark` draws a brand's `https://` logo. Verified on the buyer's simulator: `themed` in fake mode shows "Probehof" in blue; on the real `/humus`, writing an identity renamed the home tab live and removing it brought "Bodenschätze" back; `/humus` unchanged.
- 2e done: `doc/guides/whitelabel.md`.
- Open: the Impressum is still only in the string resources (see `whitelabel.md`); identity or seller profile, to be decided.
- 2d done: the seller's brand editor (Profile → "Marke & Aussehen"): name, German tagline, logo URL, privacy link, brand colour with six suggestions; live preview; Save refused while the name, links or contrast fail; reset removes both documents. `BrandRepository` gained `saveTheme`, `saveIdentity`, `remove`; `BrandColour` makes the primary family from one colour. Verified under the real rules: the seller's save turned the buyer blue and renamed it "Probehof" live, a pale `#FFE680` was refused in the editor, reset brought back green "Bodenschätze"; `/humus` back to identical after restoring the stored bundled theme the reset removed.
- Phase 2 done, apart from the open Impressum question.
- 0b step 6 done (2026-12-10): `fault=area:kind` at launch (`Faults`, decorators in `FaultyRepositories.kt` for articles, orders, profile, markets, brand). Verified: seller `orders:denied` shows its error with Retry; buyer `articles:offline` shows the catalogue's error.
- **Finding from fault injection, for Phase 3 (`StateView`):** the buyer's catalogue error is the raw exception text ("Client is offline …") with no Retry, while the seller's orders screen has a message and Retry. Error states differ per screen; the kit's `StateView` should make them one.
- 0b step 3 done (2026-12-10): order and profile parsing moved out of the repositories into `OrderNodes` and `ProfileNodes` (pure, unchanged); `RawJson` reads export text as snapshot values; `SnapshotImport` seeds the fakes; `snapshot`/`user` launch arguments on both platforms. `SnapshotImportTest` replays all three fixtures with their own counts. A `/humus` replay matched the live apps on both devices once the fake order repository shared the real selection rules (`BuyerOrderSelection`): it had returned every order to the buyer and taken the first as the open one, which was the "known fake-mode gap" of the sample scenario.
- Phase 0b done (step 8 on 2026-12-10): `maestro/` has flows that start the apps in fake mode themselves and find everything by kit tags (buyer home, buyer order path, seller stock), documented in `maestro/README.md`, `testing.md` and CLAUDE.md.
- **Phase 3 progress (2026-12-10):**
  - Article badge done: `BadgeKey` (`REGIONAL`, `NEW`, `SEASON`, `OFFER`) on `Article`, stored by name in the public half through `ArticleNodes` (null deletes); rule and 4 rule tests (388/388 both runs, deployed to dev); `ArticleBadgeChip` with a theme colour pair per key, the label part of the buyer hero's screen-reader summary; the literal "Regional & frisch" gone from both hero cards; a badge choice in the seller's product editor. New articles and imported ones start as `REGIONAL`. Migration `firebase/scripts/article-badge-migration.py` run on `/humus` (21 articles; keep it for Phase 6's prod migration).
  - Found on the device and fixed: the buyer's hero kept the article copy it was selected with, so a live change (badge, and equally price or name) reached the grid but not the card. The selection now follows the live article while it stays on sale (test in `BuyAppViewModelHeroSelectionTest`).
  - Kit base and first component: `ui/kit/Kit.kt` (`KitState` Ready/Disabled/Loading, `KitAction` Invoke/ValueChange/Toggle/Focus with component id and part, `Modifier.kitTag`), and `ProductHero(spec, onAction, modifier, state)`. The buyer's hero card moved there unchanged in look and screen-reader order; `ProductHeroSpec` is serialisable data projected by `Article.toHeroSpec` and `MainScreenState.heroSpec`; the buy home screen is the one place a hero `KitAction` becomes a `BuyAction`. Loading draws the skeleton as one "loading" stop. Removed: the buyMain skeleton wrapper and the sell app's unreachable copy of the buyer's home screen (773 lines, with its own hero card). Tests: `HeroProjectionTest` (3), `ProductHeroRenderTest` (6, by kit tags). On the simulator: unchanged against `/humus`; a Maestro flow in fake mode finds the parts by `ProductHero/.*/{part}` (`.claude/maestro/product-hero-kit.yaml`, local).
  - `StateView(spec, onAction)` (Empty, Error, Loading): title and message as one stop, announced politely, retry reported as `StateView/{id}/retry`. `ErrorState.toStateViewSpec` picks the texts from `ErrorType` (network, no access, general); `ErrorType.of(throwable)` reads the kind from the message chain. The buyer's catalogue now says "Keine Verbindung" or "Kein Zugriff" with a Retry, instead of the exception text; its no-results line is a `StateView` too. Reloading the catalogue replaces its listener (`articlesJob`) instead of adding one. Checked on the simulator with `fault articles:offline` and `articles:denied` (Maestro, by tag); live unchanged.
  - `SectionHeader(spec)` with `IconRef` (keys resolved by the one `KitIcons` registry; an unknown key draws nothing) and `KitTone` (a theme role, never a colour). Replaces the buy home's header and the profile's private copy, which was no heading for a screen reader. `StateView` moved to `AppTheme.dimens`; `KitLiteralGuardTest` fails on `N.dp` or `RoundedCornerShape(` in `ui/kit` (`ProductHero.kt` was excepted until its stepper was lifted; since 2026-12-10 it is on tokens too, and the exception list is empty).
  - `QuantityStepper(spec, onAction)` (Compact in the hero, Regular on the detail screen) replaces both copies of the amount control; its input rules are the pure, tested `filterAmountInput`/`parseAmount`. Reading order amount, +, − in both places (the detail screen read −, amount, + before); the detail screen now formats weights with the shared formatter, so 0.1 + 0.2 kg shows "0,3" instead of float noise. Compact's 36 dp buttons are tested to keep a 48 dp touch area. Hero amount tags are now `QuantityStepper/{articleId}/{part}`.
  - `StatusPill(spec)` with `PillTone` (Neutral, Primary, Highlight, Urgent: container pairs the theme checks) and two sizes. `OrderStanding.of(daysUntilPickup, canEdit)` is the one buyer-facing status rule with its label and tone (tested); the history row's badge and demo marker are pills, and the order detail reads the same rule instead of its own copy.
  - `ActionButton(spec, onAction)` (Primary, Secondary, Text, Negative, NegativeSecondary; a `disabledReason` said after the label; Loading shows a spinner and says so) and `KitDialog(spec, onAction)` (a heading title, answers as `ActionButtonSpec`s reported as `Invoke(dialogId, buttonId)`, `dismiss` for outside/Back).
  - First screen migrated: **OrderHistoryScreen** (659 → 548 lines). Loading, error and empty are `StateView`s (the error in words, from `ErrorType.of(e)`, which its two loaders now set instead of GENERAL), card buttons `ActionButton`s, its three dialogs `KitDialog`s. Checked live and with `fault orders:denied`.
  - `KitCard(spec, onAction, …) { content }`: `CardTone` (Surface, Muted, Primary, Secondary, Highlight, Negative), raised or flat, three paddings, a whole-card click (`open`) read as one stop, and a folding header (`CardFold`, `Toggle(id, "fold")`) with an optional header button. Replaces `ExpandableCard` (deleted) on the seller profile and closures, and the plain cards of the order history, favourites and login status. Both Android activities now expose test tags as resource ids, so Maestro finds kit nodes on the emulator by the same names as on iOS.
  - `InputField(spec, onAction)`: `InputKind` picks keyboard, capitalisation and hiding (a password has its own show/hide); supporting text, an error set as semantics and announced politely, a counter with `maxLength`, a decorative `IconRef`, the IME key reported as `ime` after its default behaviour. Reports `KitAction.TextChange` (new). Login, forced login, register and change password use it; the forced login's password gained the show/hide it only had a TODO for.
  - `PriceRow(spec)` from `ResolvedPrice.toPriceRowSpec` (replaces `PriceBreakdown` on the buyer's order detail and the seller's price preview) and `ProductRow(spec, onAction)` (replaces `ProductListItem`; name, badge, price as one stop; `open`/`hold`; selection in its semantics). The seller's product list shows the badge.
- First wave complete (2026-12-10). `Avatar(spec)`: `AvatarContent` Initials / Glyph / Picture (an `ImageRef`, with an icon fallback while loading and on error) / Flag (regional indicators, no platform API); sizes from tokens; a label or decorative silence; used by the buyer profile and the conversation list. `IconAction`: `IconActionSpec(id, icon, label, badge, selected, selectedIcon, tone, spokenState)`; a badge is data with its spoken text (`IconBadge`), `selected` makes it a toggle; 48 dp touch, focus ring, Loading heard. The buyer's `IconButton`s are on it except three that draw something else (the brand mark, the shaking cart, `ProductCard`'s compact info button) and the seller-picked choice icon.
- Screen migrations done (2026-12-10), every file under 600 lines:
  - sell `OrdersScreen` (715 → 299 + `SellerOrderCards.kt` 295); the `ProductDetailScreen`s; `SellerProfileScreen` (1628 → 571 + `SellerMarketsSection.kt` 383 + `SellerBuyersSection.kt` 553).
  - `CustomerProfileScreenModern` (2035 → 561 + `ProfileIdentityCards.kt` 531 + `ProfileOrderingCards.kt` 595 + `ProfileAccessCards.kt` 394).
  - `BasketScreen` (2616 → six files, the largest 468). The single-pane list had its own copies of the status, empty and total cards; both layouts now share one each, and `CheckoutButton` is Loading while the order is sent.
  - Kit additions on the way: `KitCardSpec.selected` (a clickable card as a radio option, outlined while chosen; replaces `optionSemantics`), `KitDialog` with a content slot, an optional confirm (a picker answers by its options) and a `state` for the confirm (Loading also turns the other answers off and ignores Back). `kitTag` marks every kit node's tag as an Android resource id itself (an `expect`), because a dialog is its own window.
  - Every dialog in both apps is a `KitDialog` since 2026-12-10 (31 `AlertDialog`s; the seller's `AppDialog` maps its `DialogState` onto it; the two login screens share one `PasswordResetDialog`). `KitDialogSpec` gained a decorative `icon` with a tone. A Loading `ActionButton` is a polite live region. `testSell` has Compose render tests now.
  - Every `IconButton` (but four that draw something else) and every plain `Button`/`OutlinedButton`/`TextButton` is on the kit since 2026-12-10 (`IconAction`, `ActionButton`; new variant `NegativeText`). Raw on purpose: the Google and Apple sign-in buttons (they draw the provider's mark), the time picker's +/−, the published top-bar text action, the seller's sort filter and the per-channel contact button. The raw `Card`s followed the same day (35 of 43; a `description` now silences a card's content whether or not it is tappable, since a caller's `clearAndSetSemantics` took the kit tag with it). Raw on purpose: the two skeletons, the snackbar, the product-image picker, the import and pick-day checkbox rows (`toggleable`, which `KitCard` has no form for), the reminder card that folds by its own header.
  - `ChipRow(spec, onAction)` (2026-12-10): `ChipSpec(id, label, selected, icon, spokenLabel)`, `ChipChoice` Single (radio buttons in a group) or Multi (checkboxes), a scrolling line or `wrap`; reports `Toggle(row, chip, on)`; the state in words ("Ausgewählt"), filled in the primary role and led by an icon. Every chip row in both apps is on it (home filters, seller categories and stock filters, settlement period, invitation expiry, badge, reminder days, fulfilment, the seller-published choice picker); the seller's customer status was a disabled chip and is a `StatusPill`. Left: the stock screen's booking chips, which are actions, not choices.
  - `ProductTile(spec, onAction)` (2026-12-10): the grid's product, two stops (the tile as one summary reporting `open`, its details `IconAction` reporting `details`), badge, a warning note, the BIO mark, a skeleton. The home grid's `ModernProductCard` is a projection onto it. With the chips and the search field, **the buyer's home is now built from kit parts throughout** (hero, search, chips, section header, tiles, state views), which was Phase 5's condition for being picked up.
  - Text fields: the email-linking dialog's three are `InputField`s (the kit's password reveal replaces its own show/hide buttons); the unused `ProfileInputField` is gone. Raw on purpose: the product form's three read-only dropdown anchors and the seller's `MenuField` (the kit has no select yet), the latitude/longitude pair with its shared hint, the seller's top-bar search (borderless inside the bar) and the two chat inputs. The buyer's home search is an `InputField` of the new `Search` kind (placeholder only, the label kept as its spoken name, a magnifier, `clearLabel` for a clear button reported as `clear`, the search key gives focus up).
  - `CheckoutConfirmDialog` is a `KitDialog` since 2026-12-10, its fields are `InputField`s, and "Bestellen" says why it is off ("Bitte Lieferadresse angeben"). The "Lieferung" chip wraps instead of breaking (font-scale pass).
- Phase 3 gaps closed (2026-12-11):
  - `SelectField(spec, onAction)`: a labelled read-only field over a menu, reporting the new `KitAction.Select(id, optionId)`; one stop, a drop-down list named "label, value"; the picked option has a check and is marked selected; a stored value no longer offered still shows. On it: the product form's unit, tax and category, the price-condition editor, the published-action editor, the contact channel, the closure's market and the market day (an inline radio list until then). `MenuField` is gone.
  - `ToggleRow(spec, onAction)`: a whole-width row that is one switch or checkbox, with an optional description and icon; `Toggle(id, "toggle", on)`. On it: every switch and checkbox row in both apps, the pick-day and import-preview cards included (`KitCard` + `ToggleRow`). Two were not one stop before ("only remind when not ordered", the market-scope checkboxes). The one raw `Switch` left sits inline beside other controls in the action editor's header row.
  - The stock screen's booking chips are secondary `ActionButton`s with an icon (they open a dialog; they pick nothing), each spoken with its article, wrapping in a `FlowRow`.
  - Raw on purpose, and left to Phase 5's app frame: the seller's top-bar search (borderless, focused on open, inside the bar) and the two chat inputs. Also raw: the latitude/longitude pair with its shared hint.
- Kit catalogue done (2026-12-10): `KitCatalogueScreen` (`ui/kit/catalogue`, route `debug/kit`) shows every kit component in every state, with switches for the dark scheme and 200 % text (tags `KitCatalogue/dark`, `KitCatalogue/large-text`, `KitCatalogue/{Component}` per section). Debug builds only: a link at the foot of About in the buy app, a link card on the seller profile in the sell app (sell has no route to About). Checked on both devices. First findings for Phase 4: in the dark scheme a raised `Surface` card and a flat one have almost no edge against the background.
- Phase 4 started (2026-12-10):
  - `KitCatalogueA11yTest` checks every interactive node in the catalogue (so every kit component in every state), light and dark at 200 % text: touch area ≥ 48 dp and a spoken name. The kit passed; the catalogue's own switches did not and were fixed.
  - `Surface`-tone cards carry an `outlineVariant` hairline in both schemes (they had no edge in dark), and a disabled card's content fades to Material's disabled opacity (it looked enabled).
  - `accessibility.md` has a kit section (each component's built-in semantics, and the test that enforces them). `ContactChannelUi.kt` needed nothing: it is used (18 imports) and draws nothing; it names channels.
  - Font scale, checked at 200 % on the seller emulator and at iOS's largest size on the buyer simulator. Fixed: every text style hyphenates (`Hyphens.Auto`, `LineBreak.Paragraph`), so "Feigen-bananen" instead of "Feigenbana / nen" (Android only: Compose on iOS ignores it, a platform limit); bottom-bar and rail labels stay on one line and grow to 130 % at most (`NavBarLabel`; iOS's own tab bar does not scale at all; the full name is still spoken); the seller's three stat cards and the buyer hero's stepper and button stack once the text is large (`isLargeText()`, ≥ 150 %); the hero's stepper and buttons have a minimum height instead of a fixed 44 dp.
  - The hero's badge, favourite and info row wraps (`FlowRow`); at iOS's largest size the info button had been pushed out of the card.
  - The checkout dialog's pickup/delivery chips wrap ("Lieferung" broke mid-word on the iPhone SE even at default size), and the home search placeholder keeps to one line (it was cut in half at iOS's largest size).
  - Focus indicator: `Modifier.focusRing` on `ActionButton`, clickable `KitCard` and `ProductRow`; checked with a hardware Tab on the seller emulator.
  - Screen-reader audit (`doc/reports/screen-reader-audit-2026-12-10.md`): a live TalkBack/VoiceOver pass could not be driven without a person, so the accessibility tree was read along one path per app instead. Fixed: VoiceOver repeating a summary's or button's text (`speakAs`, `spokenLabel`), filled fields losing their label on iOS (`fieldName`), German pickup line and "1 products" in the English seller app, "Gesamt::".
  - Seller side: 13 text-only merge-plus-description sites now clear their children; four that hold a control are listed in the report.
  - Every text field is on `InputField` or named with `fieldName`/`fieldLabel`; disabled-but-clickable pickers became `MenuField`; unnamed switches became row toggles.
- Next in Phase 4: the live pass by hand (the report lists what to listen for); it needs a person. Open from the audit, both waiting for the user (the report has a recommendation for each): "Sie"/"du" in the German copy; the decimal comma in English.

**Tenant (build time):**
- `TenantConfig`: tenant id, seller id per Firebase project, and the bundled default brand. It is generated from a single Gradle source into BuildKonfig.
- That replaces the hand-copied ids in `iosMain/.../DefaultSellerId.ios.kt` and `jsMain`, and `DefaultSellerId.android.kt` reads the same generated field.
- The deprecated `GitLiveArticleRepository.DEFAULT_SELLER_ID` and `GitLiveOrderRepository.getFirstSellerId` are removed. Everything reads `SellerConfig`.

**Brand (runtime):**
- `BrandSpec(@Serializable)` holds: displayName, shortName, logo (an image reference: a Storage URL or a bundled key), `themeId` or an inline `ThemeSpec`, legal and support links, contact channels, and the about text.
- Stored at `/humus/brand/{sellerId}`. Readable by every signed-in user; only the seller may write. Rules and rule tests come with it.
- `BrandRepository` follows the existing GitLive pattern, through `DbRoot`. It caches the last good `BrandSpec` locally (like `AnnouncementDismissalStorage`), so a cold start shows the right brand at once. It falls back to the bundled default.
- Strings: compiled resources that name the brand (`app_name`, `nav_home`, `a11y_home_brand_about`, `a11y_brand_menu`, `profile_new_customer`) take a `%1$s` placeholder filled from `BrandSpec`.
- `AppLogoMark` takes its image from `BrandSpec`. The About screen reads it from there too.
- **Seller app:** a "Brand" section in the seller profile to edit name, logo, links and theme colours. It shows a live preview and the contrast check from Phase 1, and refuses to save a theme that fails it.

**Stays build-time (documented, not automated now):** launcher icons, store names and bundle ids, fastlane metadata, and the iOS `AppIcon`/`AccentColor`. Planned layout per tenant: `androidApp/src/<tenant>/res`, an Xcode configuration per tenant. Written down in `doc/guides/whitelabel.md`; building it only when a second tenant is real.

**Verify:**
- The seller changes the brand colour and name on the emulator. The buyer's simulator shows them after a restart, or live, with no build.
- An invalid colour pair is rejected in the editor.
- Deleting `/humus/brand` gives the bundled default.

---

## Phase 3: component kit (composable by design)
**Goal:** one package, `commonMain/.../ui/kit/`, with components that follow the guiding rules. Screens are built from it and get much smaller.

**Approach: the existing composables are converted, not duplicated.** Domain data from RTDB is the source, and each place renders a *projection* of it: a mapper on the model side builds the component's spec, and the composable never sees the domain type.
- `Article` + context (resolved price, basket line, favourite, entered quantity) projects to:
  - `toHeroSpec()` → `ProductHero`, the ordering panel for the selected article (today buy `HeroProductCard.kt` plus the private copy in sell `MainScreenModern.kt`). This is the **first kit component**: it is the richest projection (quantity input, basket intents, favourite, skeleton, a11y), and it shrinks 14 parameters to 4.
  - `toItemSpec()` → `ProductItem`, the list item (today `ModernProductCard`, `FavoriteProductCard`, `ProductListItem`).
  - `toDetailSpec()` → the product detail screen, later.
- The hero/ordering panel is chosen by the buyer's selection; list items by the list. The article does not choose its component.
- **Where projections live (decided 2026-12-09):**
  - Projections are **extension functions that return a spec**: `fun Article.toHeroSpec(ctx): ProductHeroSpec`. They are pure (no Compose, no strings; keys like `BadgeKey` instead of text) and sit in the state layer. ViewModels call them, so screen state holds specs (`heroSpec: ProductHeroSpec?`), not domain objects plus lookups.
  - **No extensions that return composables** (`Article.hero(): @Composable …`). Such lambdas are unstable for recomposition, untestable by equality, impossible to deliver from the server, they pull Compose into the domain layer, and they hide rules in closures.
  - A thin `@Composable fun Article.Hero(ctx, onAction, modifier) = ProductHero(toHeroSpec(ctx), …)` is allowed as sugar for previews and the kit catalogue only, with no logic of its own.

**Article badge (decided 2026-12-09):** the article carries a configurable badge, replacing the literal `"Regional & frisch"` that today sits on *every* article in both hero cards, unlocalised and hidden from screen readers (`clearAndSetSemantics {}`).
- `ArticleBadge(key: BadgeKey)`, stored at `articles/{sellerId}/{articleId}/badge` in the public half, written atomically through `ArticleNodes`.
- `BadgeKey` is closed: `REGIONAL`, `NEW`, `SEASON`, `OFFER`, stored by name. An unknown name means no badge; absent means no badge. No free text for now.
- Each key gets a localised string (`product_badge_*`) and a semantic colour role from the theme.
- Screen readers hear it as part of the card summary.
- `OFFER` is a label only: the price still comes from the price conditions.
- Derived status ("knapp", "nicht mehr verfügbar") stays derived from `scarcity`/availability and is never a badge.
- Shown on `ProductHero` and `ProductItem` (buy), as a preview in the seller's product list, and edited on the seller's product screen. The Sortiment page may read it later.
- Rules: only the four names; tests in `firebase/tests/articles.test.js`.
- Migration in `/humus`: every article gets `REGIONAL`, so nothing changes visibly, and the seller then removes it where it does not fit.

**Shared base:**
- `UiState`, `ComponentId`, `Modifier.kitTag(component, id, part)`.
- `KitAction` (what a component reports: `Invoke`, `ValueChange`, `Select`, `Toggle`, `Dismiss`, each carrying the component `id`) and `KitIntent` (what the data asks for: a closed `kind` + `value`), following rule 7. One host-side mapper per app, `KitIntent → BuyAction/SellAction`, is the only place an intent becomes behaviour.
- `Look` types and the 48 dp touch floor.
- A cross-platform skeleton: lift `ShimmerBrush`/`SkeletonBox` from `ui/components/SkeletonComponents.kt`, and delete the redundant `buyMain` wrapper.
- Image references (`ImageRef.Url | ImageRef.Bundled(key)`) resolved by Coil (`ui/components/ProductImage.kt` is the model).
- Icon references (`IconRef(key)`) resolved through one icon registry. That replaces scattered `Icons.*` calls in specs and is the precondition for server-sent icons.

**First wave**, chosen from the usage count, each with a spec, `resolve`, a skeleton, a11y, previews and tests:
1. `IconAction`: the user's snippet, fixed. The badge carries a state description, the badge mask works on every platform (no `Build.VERSION`), and focus looks different from pressed.
2. `Avatar`: Initials, Icon, Flag, Logo. Uses `ImageRef` and `IconRef`, sizes as tokens, an optional label (hidden only if decorative), a cross-platform `toFlag`, and no `modifier` passed down to children.
3. `ActionButton`: variants primary/secondary/text/negative. Replaces Button, OutlinedButton and TextButton (about 230 uses).
4. `KitCard`: surface variants with an optional click. Replaces `Card` (about 85 uses) and `ExpandableCard`.
5. `InputField`: replaces `OutlinedTextField` (about 80 uses). Label, supporting text, error and counter all come from the spec.
6. `KitDialog`: replaces `AlertDialog` (about 43) and sell's `AppDialog`.
7. `SectionHeader`: three copies today (buy `SectionHeader.kt`, `CustomerProfileScreenModern.kt:1678`, sell `MainScreenModern.kt:586`).
8. `QuantityStepper`: duplicated across `HeroProductCard`, `ProductDetailScreen`, `BasketScreen` and `ProductDetailCard`.
9. `StatusPill`: order status (it doesn't exist yet; `buyerFacingStatus()` is plain text today).
10. `StateView`: empty, error and loading, built on `ui/state/core/StateContentHelpers.kt`. Replaces `EmptyState`, `BasketEmptyCard`, `ErrorContent` and `ErrorBox`.
11. `PriceRow` and `ProductRow`: built on `PriceBreakdown`, `ProductListItem` and `ui/a11y/ProductSemantics.kt` (keeps `productPriceLabel` and `productCardSemantics`).

**Migration, screen by screen, smallest win first:**
- Order: `OrderHistoryScreen` (buy), then the sell `OrdersScreen`, the `ProductDetailScreen`s, `SellerProfileScreen`, `CustomerProfileScreenModern`, and finally `BasketScreen`.
- Each large screen is split into section composables built from kit parts. Target: no screen file over about 600 lines.
- Each migration is one commit with a device check of that screen. Spacing and shape tokens (Phase 1) go in along the way.

**Tooling:**
- `@Preview` per component and state, using the existing multiplatform `org.jetbrains.compose.ui.tooling.preview.Preview` setup.
- A "Kit catalogue" debug screen in both apps that lists every component in every state, in light and dark, at font scale 1.0 and 2.0. It's the manual review surface, and a stable target for Maestro screenshots.
- Compose UI tests in `testBuy`/`testSell` following `BrandActionRenderTest.kt` (`createComposeRule`). They find nodes by kit tags and check semantics.
- Screenshot testing: decide after the first wave whether Roborazzi earns its keep. Not part of this plan's must-haves.
  - Decided 2026-12-10, after the first wave: **not now.** The kit's regressions so far were semantic (a lost tag, a lost live region, a double read), and the render and a11y tests caught or now guard those; none was a pixel change a screenshot diff would have caught first. The catalogue covers looks by eye on both devices, and pixel baselines would have to be redone for every theme the seller can now set. Revisit when the brand editor lets sellers change more than colours.

**Verify:** per component, `resolve` unit tests and semantics UI tests. Per migrated screen, the existing unit tests stay green and a Maestro flow on the device finds its elements by kit tags.

---

## Phase 4: accessibility (from built-in to proven)
Phase 3 builds a11y into the components; this phase proves it and fills the gaps.
- **Semantics tests per component:** role, label, state description, merged nodes, touch area ≥ 48 dp. These are written as assertions that run in each component's UI test.
- **Font scale:** nothing has a fixed height where text lives. The kit catalogue and the main screens are checked at 200 %, and long German words wrap or hyphenate instead of being cut off.
- **Contrast:** enforced by `ThemeSpec.validate()` (Phase 1). The tests cover both bundled schemes, and the seller's brand editor uses the same check.
- **Focus and keyboard:** a visible focus indicator in the kit, and a logical traversal order on every migrated screen (`traversalIndex` only where the layout order is wrong).
- **Screen-reader pass on devices:** TalkBack on the seller emulator, VoiceOver on the buyer simulator. One scripted path per app (buyer: browse → basket → order; seller: orders → detail → mark done), with the findings recorded.
- **Docs:** `doc/guides/accessibility.md` gets the kit rules and the complete coverage map. `ContactChannelUi.kt` is fixed or deleted (it is unused).

**Verify:** a11y tests in CI-equivalent runs, and the scripted screen-reader passes recorded in `doc/reports/`.

---

## Phase 5: server-driven screens (both first targets done 2026-12-11)
**Status:** picked up 2026-12-11. **Target (1) done:** the buyer's bar is an app frame (`ui/navigation/frame/`): `BuyAppState.topBarFrame(route, …)` projects `seller_ui_actions` onto its slots (title, collapsed-row icons, choice icon, published buttons) with the precedence rules tested (`TopBarFrameTest`, 10); `TopBarFrameActions` draws it and reports `KitAction`s (render test, 4); `KitIntent` (`ui/kit/KitIntent.kt`: `OPEN_URL`, `EXPAND`, `DISMISS`, `OPEN_PANEL`, read with `fromStored`) is what a tap means, and `AppScaffold` maps intents to `BuyUiAction`s in one `when`. Same behaviour, checked on the simulator with the new fake scenario `published` (`maestro/buy/seller-frame.yaml`, plus a link opening Safari and a long press putting a row away with its undo). Not moved: the title bodies (`SellerAnnouncementTitle`, `QuickMessageInput`) and the choice panel, which stay components the frame's title slot draws, and the brand seat with its override. **Target (2) done (2026-12-11):** the buyer's home is a `ScreenSpec` with the `FEED` template (`domain/model/ScreenSpec.kt`: `CATALOGUE`, `PRODUCTS`, `NOTICE` sections, `showHero`), stored at `ui/{sellerId}/home` with rules and rule tests, read live through `HomeScreenSource`, drawn by `MainScreenModern` with today's home as the bundled default; the seller edits it under Profile → Startseite (`HomeEditorScreen`). Rules deployed to dev; checked live on both devices against `/humus` (save, reorder, switch off, reset; the buyer followed each save without a restart). Guide: `doc/guides/server-driven-ui.md`.

**Pick it up when** the first wave of the kit exists and the buyer's home screen is built from it. That home screen becomes the first template, cut from something real.

**Why waiting costs nothing:** rules 1, 2 and 7 already provide what templates need: serialisable specs, one action channel, a closed `KitIntent`, ids on everything, rules on the spec, and a pure renderer.

**Direction already decided** (not to be re-argued, only refined when picked up):
- **Screen templates on the client, not a free layout tree from the server.** A small, closed `ScreenTemplate` set (e.g. `Feed`, `Detail`, `Info`). Each template declares its slots: `key`, which kit kinds it accepts, `max`, `required`. This is the `ActionLocation` strategy at screen level.
- **The client owns structure:** layout, scrolling, sticky actions, heading and focus order, landmarks. These are tested once per template.
- **The server owns content and choice:** `ScreenSpec(schema, id, template, slots, active, audience)`, stored at `/humus/ui/{sellerId}/{screenId}`.
- **Data the server cannot supply** (products, basket) arrives in a slot as a *data source* (e.g. `ProductSection(source = "category:Gemüse", limit = 6)`). The ViewModel resolves it; the renderer stays pure.
- **Flow screens stay native:** basket, order editing, the seller's order handling, stock, settlement. They may offer *open slots* for server content (hybrid).
- **Degradation:** an unknown template or kind falls back to the bundled default for that screen. Order of preference: live, then cached, then bundled, like the theme.
- **Only the flags `SellerUiAction` has:** `active`, `audience`, `persistence`. No conditions or scripts in data.
- `KitIntent` (Phase 3) is the generalisation of `ActionKind`. `SellerUiAction`'s top-bar slots become slots of the app frame, and `SellerUiAction` becomes one producer of kit specs among others.
- **First targets when resumed:** (1) render `seller_ui_actions` through the kit and the frame slots, same behaviour; (2) the buyer's home as a `Feed` template, with today's home as its bundled default.

---

## Phase 6: bringing it home
- **Data migration script** (`firebase/scripts/`): from the root shapes to the new ones (`brand`, `ui`, any reshaped nodes). Dry-run against a dev copy first, then the user runs it against prod with `!`.
  - Written 2026-12-11: `firebase/scripts/bring-home-migration.py` prints one update for `/` and writes nothing. The only reshaped data is the article badge (`REGIONAL` wherever none is set); `--theme <sellerId>` adds the bundled theme document where none is stored (optional: the bundled theme is the same value). `ui` needs nothing: no stored home is today's home. Rules go first (`database.rules.json` accepts `badge`, `brand`, `ui`).
  - Dry run 2026-12-11, read-only against the dev root: 21 articles would get `REGIONAL`, plus one theme document. Not applied: the root tree serves `main` until the branch merges. Prod is the user's to run with `!`.
- **Retire the sandbox:**
  - `DB_ROOT` returns to `""`.
  - `firebase.json` points back at `database.rules.json`, or keeps the generator if a sandbox stays useful.
  - `/humus` is deleted from dev only after the user agrees.
- **Docs:** new `doc/guides/design-system.md`, `whitelabel.md` and `server-driven-ui.md`; CLAUDE.md updated; `doc/plans/TODO.md` items closed. Done 2026-12-11 for the three guides and CLAUDE.md; `TODO.md` waits for the merge.
- **Release gate:** `doc/plans/pre-release-checklist.md` plus the screen-reader passes.

---

## Phase 7: pluggable brands (started 2026-12-16)
**Why:** the user, 2026-12-16: `humus` may never merge into `main`; it should grow into a full whitelabel app whose brand can be exchanged. Phase 6's merge is no longer the next milestone.

**Decided (2026-12-16):** brands swap at **build time** (`-Pbrand=<id>`), plus a **debug-only switcher** in fake mode; the proof is a second, **made-up** brand in **fake mode only** (no new seller accounts); a brand covers **look, identity, legal notice and store ids**, not the shop's domain (categories, units, pickup rules stay).

**Done (2026-12-16):**
1. Brand packs, `brands/<id>/` (`brands/README.md`): `brand.json` (id, sellers, identity, `newCustomerName`, Android application id, iOS display names), `theme.json`, `logo.png`, `icon.png`. `shared/build.gradle.kts` reads the chosen pack into BuildKonfig and generates `BundledBrandSource`; the app reads `BundledBrands.active`. `BodenschaetzeTheme.kt`, `BodenschaetzeIdentity` and `BodenschaetzeThemeJsonTest` are gone: the JSON is the source now, not generated from Kotlin.
2. The Impressum, the fallback contact and the founding year are part of the identity (the open Impressum question of Phase 2, decided with this phase); rules and rule tests for them, deployed to dev. Seven brand strings deleted; the Sortiment page reads the pack.
3. Android: the pack's `android/{main,buy,sell}/res` are resource folders of the app (app name, launcher icons, splash, window colours), the application id comes from the pack. iOS: `brands/build-ios.sh <brand> <Buy|Sell>` passes `NEWVERSE_BRAND` and the display name to every target; the icon set is `AppIcon-$(NEWVERSE_BRAND)`, linked file by file from the pack.
4. `beispielhof`, a made-up brand: blue, a "B" mark, its own Impressum, tagline, contact, Android resources and iOS icon. Shares Bodenschätze's application and bundle ids, so fake mode only.
5. Debug builds carry every pack; in fake mode `--es brand <id>` / `-brand <id>`, or the About screen's switcher, swaps theme, name, logo, icon and texts live. A stored brand still wins.
6. Guards: `BundledBrandsTest` (every pack decodes, its identity passes the stored checks and has an Impressum, its theme resolves in both modes, its images are PNGs), `BrandNameGuardTest` (no brand's id or name in the shared module's app code or resources).

**Verified:** unit tests buy 1545/1545, sell 1498 with only `WinterCatalogJsonTest` failing (needs a file not in git); rules 399/399 at the root and under `/humus`. Simulator, fake mode: Bodenschätze's About unchanged; switched live to Beispielhof (theme, name, logo, icon, tagline, email-only contact, Impressum); started with `-brand beispielhof`; built with `build-ios.sh beispielhof Buy`, the home screen shows "Beispielhof" with its icon. Emulator: the Bodenschätze sell build in fake mode as before ("Marktplatz"); a `-Pbrand=beispielhof` buy build shows "Beispielhof" and its icon in the launcher and runs as Beispielhof (removed afterwards; it was not installed before). The regular buyer build reinstalled, test buyer still signed in, `/humus` unchanged.

7. Firebase config per brand (2026-12-16): `google-services.json` and the `GoogleService-Info` plists live in `brands/<id>/firebase/`; Android copies the pack's into `src/<buildType>/` at configuration time (gitignored there), iOS's copy phase reads the pack and refuses a plist for another bundle id. iOS bundle ids come from the pack (`build-ios.sh`, with `GOOGLE_REVERSED_CLIENT_ID` from the plist). `firebaseFrom` lets a pack borrow another's config (`beispielhof`). `BrandFirebaseConfigTest` checks every pack's config against its app ids. Checked: both Android apps build (release configs found), iOS Debug-Buy builds as Bodenschätze and as Beispielhof with the right plist; a wrong bundle id fails both the test and the iOS build.

**Next:**
- (The iOS `AccentColor` needs nothing: it is empty, the system default, for every brand.)
- The seller's brand editor for the Impressum and contact (today: the pack, or a stored identity written by hand).
- A Maestro flow for the switcher, and a check that every pack has every required Android resource (today a missing one fails the build, which is late but loud).

---

## Decisions (taken with the plan's approval, 2026-12-09)
1. **`state` as one input** (`Ready | Disabled | Loading`, plus `selected`), replacing `enabled` and `showSkeleton`.
2. **Specs serialisable from the start**, with references instead of `Painter`/`Dp`.
3. **Tenancy: one app build per tenant now, with brand and theme loaded at runtime.** A runtime seller picker is out of scope.
4. **Package name `ui/kit`.**
5. **Styles API: not used** until it is stable in Compose Multiplatform (see rule 5).

## Verification across all phases
- Unit tests for buy and sell stay at the baseline, plus the new tests. The rules suite passes in both runs (root and `/humus`).
- Guard tests: `DbRootGuardTest`, the theme literal guard, and the kit rule guard.
- Each phase ends with a scripted device check on the emulator (seller) and the simulator (buyer) against `/humus`, with a before/after diff of `/humus` that is reverted.
