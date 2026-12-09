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
2. **Component shape:** `Component(spec, onAction?, modifier = Modifier, state = UiState.Ready)`, at most 4 parameters.
   - `spec`: what it is (content, variant, size, label, `id`).
   - `state`: what is happening now: `Ready | Disabled | Loading` (Loading draws the skeleton), plus `selected` where it applies.
   - Inside: a pure `resolve(spec, state, tokens) → Look`, and the composable only draws the `Look`. "Enabled" is therefore its own input but is computed together with the style.
3. **A11y is part of `resolve` and the component,** never left to the caller:
   - The touch area is at least 48 dp, whatever the visual size.
   - A label is mandatory, or the spec explicitly marks the element as decorative.
   - State descriptions and roles are set.
   - Focus looks different from pressed.
   - A skeleton announces "loading" once.
4. **Test tags come from `spec.id`** (`"<Component>/<id>[/part]"`). No `testTagPrefix` parameter, and no `outerModifier` tricks.
5. **No Compose Styles API** until it is stable and supported in Compose Multiplatform. `resolve` is our own seam, so its inside can switch later without changing call sites.
6. **Every phase ends verified on both devices against `/humus`,** with a before/after capture of `/humus`.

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

## Phase 1: theme foundation (tokens as data)
**Goal:** every visual value comes from a token object that can be serialised. Bodenschätze becomes `ThemeSpec` data instead of `Color.kt` constants.

**Model** (`commonMain/.../ui/theme/spec/`, `@Serializable`):
- `ThemeSpec(id, light: Scheme, dark: Scheme, typography, shape, spacing, components)`
- `Scheme` has three layers:
  - `palette`: raw hex values by name, the brand's colours.
  - `semantic`: roles that point to palette names, e.g. `text.title`, `icon.primary/pressed/disabled/onDark`, `surface.*`, `border.*`, `status.positive/negative/warning`, `bar.*`.
  - `component` overrides, only where a component differs from its semantic default.
- `spacing`: a scale (`xs…xl`) in dp numbers. `shape`: radii by key. `typography`: roles (`title`, `sectionHeader`, `body`, `caption`, `captionBold`…) with size, weight and line height, plus an optional font key.
- `ComponentTokens`: one small data class per component (e.g. `iconAction{size, radius, badgeDot}`, `avatar{sizes, radius, padding, border, shadow}`), with defaults derived from the semantic layer.

**Runtime:**
- `AppTheme` is an object with `@Composable` getters: `AppTheme.semantic`, `.component`, `.spacing`, `.typography`, `.shape`. They are backed by `staticCompositionLocalOf`, following the pattern of the existing `LocalBarColors` in `Theme.kt`.
- `AppThemeProvider(spec, darkTheme)` resolves the spec once into Compose types (`Color`, `Dp`, `TextStyle`). It **also builds the M3 `ColorScheme`, `Typography` and `Shapes` from it**, so existing screens keep working untouched during the migration.
- `NewverseTheme` becomes `AppThemeProvider(BodenschaetzeTheme)`, where `BodenschaetzeTheme` is the current `Color.kt` values written as a `ThemeSpec`. The rules in `doc/guides/theme.md` become semantic roles: the orange `#FA9C4D` is a fill only, `tertiary` is for text, and the bar colours become `semantic.bar`.
- **Validation:** `ThemeSpec.validate()` checks that every reference resolves and that WCAG AA contrast holds for each text/background pair, in both light and dark. An invalid spec falls back to the bundled default and logs a warning. This becomes essential once themes come from the server (Phase 2).

**Migration:**
- Mechanical: repeated `dp` values become `AppTheme.spacing`, inline `RoundedCornerShape` becomes `AppTheme.shape`. This goes screen by screen and is bundled with Phase 3, not done as one big sweep.
- A guard test, like `DbRootGuardTest`: no `Color(0x…)` outside `ui/theme/spec`, and no `RoundedCornerShape(N.dp)` or `N.dp` in `ui/kit` (the component package).

**Verify:** unit tests check that `BodenschaetzeTheme` produces exactly today's M3 colour scheme (no visual change), plus the validation and contrast tests. On the devices, both apps look unchanged in light and dark.

---

## Phase 2: whitelabel (brand as data, seller binding as config)
**Goal:** a new seller or brand needs data plus a build configuration, not code changes.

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

**Shared base:**
- `UiState`, `ComponentId`, `Modifier.kitTag(component, id, part)`.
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

## Phase 5: server-driven UI (specs from Firebase)
**Goal:** the seller, and later the platform, composes parts of the buyer's UI from data, using the kit as its vocabulary.

**Model:**
- `UiNode`: a sealed, `@Serializable` tree with `type`, `id` and `spec` (the kit specs from Phase 3), plus a few layout nodes (`Column`, `Row`, `Section`, `List`, `Spacer`).
- `UiAction`: the generalisation of today's `ActionKind` (OPEN_URL, ANNOUNCE, QUICK_MESSAGE, CHOICE), plus `NAVIGATE(route)`, `ADD_TO_BASKET(articleId)` and `SEND_MESSAGE`. Only actions from a fixed allowlist are executed.
- `ScreenSpec(schemaVersion, id, root: UiNode)`, stored at `/humus/ui/{sellerId}/{screenId}`.
- Every node also has `active` and `audience`, the same flags `seller_ui_actions` has (`doc/guides/quick-message-wishbox.md`).

**Renderer:**
- `KitRegistry: Map<String, @Composable (UiNode) -> Unit>`.
- An unknown `type` or newer `schemaVersion` renders nothing and logs. Older apps must never crash on newer data.
- Rendering is pure: no data loading inside nodes. Nodes that need data (e.g. "products of category X") name a data source, the ViewModel resolves it, and the renderer receives filled specs.

**First targets:**
1. Move the `seller_ui_actions` rendering in `buyMain/.../ui/navigation/AppScaffold.kt` onto the registry (`SellerAnnouncementTitle`, `QuickMessageInput`, `ChoicePicker*`, `BrandAction`, `topBarActionsFor`). Same behaviour, new engine, so it is a safe proof.
2. Home screen sections for the buyer: announcement, hero products, category rows, as a `ScreenSpec`, with the current hard-coded home as its bundled default.

**Server side:**
- Rules for `/humus/ui` and the schema validation that is possible in rules (`type` is a string, size limits), with rule tests.
- The seller-app editor starts simple: reorder, show/hide and edit text on existing sections. Free composition is a later step.
- Caching and fallback work like `BrandSpec`: last good spec, then the bundled default.

**Verify:**
- The seller reorders or hides a home section on the emulator, and the buyer's simulator updates live.
- Unknown node types in `/humus` are ignored without a crash.
- The existing seller-action behaviour is unchanged, checked against `doc/guides/seller-ui-actions.md`.

---

## Phase 6: bringing it home
- **Data migration script** (`firebase/scripts/`): from the root shapes to the new ones (`brand`, `ui`, any reshaped nodes). Dry-run against a dev copy first, then the user runs it against prod with `!`.
- **Retire the sandbox:**
  - `DB_ROOT` returns to `""`.
  - `firebase.json` points back at `database.rules.json`, or keeps the generator if a sandbox stays useful.
  - `/humus` is deleted from dev only after the user agrees.
- **Docs:** new `doc/guides/design-system.md`, `whitelabel.md` and `server-driven-ui.md`; CLAUDE.md updated; `doc/plans/TODO.md` items closed.
- **Release gate:** `doc/plans/pre-release-checklist.md` plus the screen-reader passes.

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
