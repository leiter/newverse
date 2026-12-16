# Design system: tokens and the component kit

Status: current on branch `humus` (2026-12-11). How screens are built: the theme's
tokens, the component kit in `shared/src/commonMain/.../ui/kit/`, and the rules that
keep both honest. Related: `theme.md` (where colours come from and the Bodenschätze
palette), `accessibility.md` (what each component gives a screen reader),
`server-driven-ui.md` (the kit as the vocabulary of seller-composed screens),
`whitelabel.md` (the brand as data).

## Three layers

1. **Tokens: the theme as data.** A `ThemeSpec` (`ui/theme/spec/`) holds the palette,
   spacing, radius, elevation, stroke and typography as plain numbers and hex values.
   `resolveTheme` turns it into Compose types once, checks every text/background
   pair for 4.5 : 1 contrast in light and dark, and refuses an invalid spec (the
   bundled `BodenschaetzeTheme` is drawn instead). A seller's stored theme replaces
   it live (`brand/{sellerId}/theme`).
2. **Semantic roles.** Screens ask for meanings, never values:
   `MaterialTheme.colorScheme.*` for colour roles (built from the spec), and
   `AppTheme.dimens` for sizes:
   - `spacing`: `xxs 2 · xs 4 · s 8 · m 12 · l 16 · xl 20 · xxl 24 · x3l 32 · x4l 40 · x5l 48`
   - `radius`: `xs … x3l`; `elevation`: `none, low, mid, high, top`; `stroke`: `thin, medium`
3. **Components: the kit.** Composables that take a spec and draw it from the roles.

## The shape of a kit component

```kotlin
@Composable
fun Component(spec: ComponentSpec, onAction: (KitAction) -> Unit, modifier: Modifier = Modifier, state: KitState = KitState.Ready)
```

- **`spec`**: what it shows, plain `@Serializable` data with an `id`. No `Painter`,
  `Dp`, `Color` or lambda in a spec: icons are `IconRef(key)` (resolved by
  `KitIcons`; an unknown key draws nothing), images `ImageRef(url)`, colours a
  `KitTone` or `CardTone` role. That is what lets a spec come from the server.
- **`onAction`**: what the person did, as a `KitAction`: `Invoke`, `ValueChange`,
  `TextChange`, `Toggle`, `Select` or `Focus`, each with the component's `id` and the
  `part` used (`add`, `open`, an option id…). The component never decides what an
  action means; the screen maps it to its own `*Action`. Server-fed UI maps it to a
  `KitIntent` instead (`OPEN_URL`, `EXPAND`, `DISMISS`, `OPEN_PANEL`).
- **`state`**: `Ready`, `Disabled` (shown, nothing usable) or `Loading` (draws its
  skeleton and says "loading" once). Separate from what it shows.
- **Test tags** come from the id: `Component/id[/part]` via `Modifier.kitTag`, and are
  Android resource ids too, so UI tests and Maestro find the same names on both
  platforms. No caller passes a tag.
- **Accessibility is built in:** a 48 dp touch area whatever the visual size, a
  required label (or an explicit decorative flag), roles and states set, a visible
  focus ring (`Modifier.focusRing`).

## The components

| Component | For | Spec highlights |
|---|---|---|
| `ActionButton` | every button | `ButtonVariant` Primary/Secondary/Text/Negative…, icon, `spokenLabel`, `disabledReason` |
| `IconAction` | icon-only buttons, toggles | required label, `IconBadge`, `selected`, `tone` |
| `KitCard` | every card | `CardTone`, `clickLabel` (one stop), `fold`, `headerAction`, `selected`, `actions` |
| `InputField` | text entry | `InputKind`, supporting/error, `maxLength` counter, `suffix`, `ime` |
| `SelectField` | pick one of a list | `SelectOption(id, label)`; reports `Select(id, optionId)` |
| `ToggleRow` | a labelled switch or checkbox | `ToggleStyle`, description, icon; the whole row toggles |
| `ChipRow` | filters and choices | `ChipChoice` Single/Multi, scrolling or `wrap` |
| `KitDialog` | every dialog | title as heading, answers as `ActionButton`s |
| `SectionHeader` | section titles | subtitle, icon, `HeaderSize` |
| `StatusPill` | an order's status | text first; colour only repeats it |
| `StateView` | empty, error, loading | live region for Empty and Error |
| `QuantityStepper` | amounts | unit, step, compact |
| `Avatar` | people and sellers | Initials, Icon, Flag, Logo |
| `PriceRow` | a price's breakdown | silent when nothing was adjusted |
| `ProductRow`, `ProductTile`, `ProductHero` | products in lists, the grid, the hero | one summary stop, then their own controls |

Every component in every state, light and dark, at 100 % and 200 % text: the **kit
catalogue** (debug route `debug/kit`; debug builds only: the seller opens it from Profile, the buyer from About).

## Rules the build enforces

| Test | Fails on |
|---|---|
| `KitLiteralGuardTest` | a `N.dp` or a numbered shape (`RoundedCornerShape(12`) in `ui/kit`: use `AppTheme.dimens`, or a `Dp(40f)` constant for a fixed component size |
| `ColorLiteralGuardTest` | a `Color(0x…)` outside `ui/theme/spec`, `ui/debug` and two named exceptions |
| `KitCatalogueA11yTest` | an interactive kit node under 48 × 48 dp, or one without a name, in any catalogue state |
| `BundledBrandsTest` | a brand pack that does not decode, whose identity fails the stored checks, whose theme does not resolve, or whose images are no PNGs |
| `BrandNameGuardTest` | a brand's id or name written into the shared module's app code or resources |
| `DbRootGuardTest` | a database path that does not go through `DbRoot` |

Outside `ui/kit`, screens still hold `dp` literals (about 700); they move to
`AppTheme.dimens` as a screen is touched, not in one sweep.

## Adding a component

1. Look for one that fits first; a new variant on a spec is cheaper than a component.
2. `ui/kit/Name.kt`: a `@Serializable` spec with an `id`, a `const val NAME = "Name"`
   for its tags, and the composable in the shape above (at most four parameters).
   Sizes from `AppTheme.dimens`, colours from roles, icons by `IconRef` (a new key goes
   into `KitIcons`).
3. Semantics in the component: role, label, state description, touch area.
4. A section in the kit catalogue showing every state; add its interactive tags to
   the list in `KitCatalogueA11yTest`.
5. A render test in `testBuy/.../ui/kit/NameRenderTest.kt` (`createComposeRule`):
   find nodes by kit tag, assert semantics and the `KitAction`s reported.
6. A row in this guide and in `accessibility.md`'s kit table.
