# Server-driven UI

Status: implemented on branch `humus` (2026-12-11), verified on both devices against
`/humus`. Plan: `doc/plans/humus-branch.md`, Phase 5.

The seller shapes parts of the buy app from data, with the component kit
(`ui/kit/`) as the vocabulary. **The client owns structure, the server owns content
and choice.** No free layout tree comes from the server: there is a small, closed set
of templates, each with its slots, layout, scrolling and reading order, all tested
once in the app.

Two producers today:

| What | Stored at | Drawn by |
|------|-----------|----------|
| The buyer's top bar (announcement, message box, choice, buttons) | `seller_ui_actions/{sellerId}` | the app frame, `buyMain/ui/navigation/frame/` |
| The buyer's home screen | `ui/{sellerId}/home` | `MainScreenModern`, from a `ScreenSpec` |

On branch `humus` every path has `humus/` in front (`DbRoot`).

## The top bar as an app frame

`BuyAppState.topBarFrame(route, isBasket, displayTitle)` projects the published rows
onto the bar's slots: the title, the collapsed-row icons, the choice icon, the
published buttons. Every precedence rule lives there and is tested (`TopBarFrameTest`).
`TopBarFrameActions` draws the slots and reports `KitAction`s; `TopBarFrame.intentFor`
turns them into a `KitIntent` (`OPEN_URL`, `EXPAND`, `DISMISS`, `OPEN_PANEL`), and
`AppScaffold` maps an intent to a `BuyUiAction` in one `when`. What a published row
means is in `doc/guides/seller-ui-actions.md`.

## The home screen as a `ScreenSpec`

`domain/model/ScreenSpec.kt`:

- `ScreenSpec(schema, id = "home", template = "FEED", showHero, sections)`.
- The `FEED` template is the app's header (hero card, search, filter chips), then a
  feed of `FeedSection`s in the seller's order. `showHero` hides the hero card; search
  and filters always show. Without the hero, a tap on a product opens its detail page
  instead of loading it into the hero.
- `FeedSection(id, kind, title, subtitle, source, limit, body, active, audience)`, with
  three kinds:
  - `CATALOGUE`: the whole catalogue, the section search and filters apply to.
    Exactly one, always shown (it cannot be switched off or narrowed to an
    audience). An empty title keeps the app's own heading ("Frisch vom Feld").
  - `PRODUCTS`: at most `limit` (1–12) products on sale from a `source`:
    `favourites`, `badge:<BadgeKey>` or `category:<name>`. Not drawn while empty.
  - `NOTICE`: a heading and up to 280 characters, as a highlighted card.
- `active` and `audience` work as on `SellerUiAction`. No conditions or scripts in data.

**Degradation.** Kinds and templates are stored as strings and read with
`fromStored`, so a row from a newer app degrades instead of failing to decode. An
unknown section kind is skipped. A spec that is not `isUsable` (a newer schema, an
unknown template, no or two catalogues, more than six sections, a duplicate id) is
replaced whole by the bundled home, `ScreenSpec.bundledHome(...)`: today's screen.

**While the buyer narrows** (a search or a filter), the feed is the catalogue alone:
that is where the search lands, and a row of picks above it would not obey it
(`MainScreenState.feedSections`).

**Data flow.** `HomeScreenSource` (`data/ui/`) observes `ui/{sellerId}/home` through
`DocumentSync`, the same live-then-cached-then-bundled path the brand uses, with cache
key `ui-home`. The documents are readable only when signed in and a refused read ends its
subscription, so `DocumentSync` subscribes anew whenever the signed-in user changes. `BuyAppViewModel` puts it into `BuyAppState.homeSpec`; the screen
resolves product sources from the articles it already has
(`FeedSection.products`). Rendering stays pure: no section loads anything itself.

## The seller's editor

Seller app, Profile → **Startseite** (`sell/home_editor`,
`HomeEditorScreen`/`HomeEditorViewModel`). It shows and hides the hero card, adds a
note or a product row on top, moves sections up and down, switches them off, edits
their words, saves, or resets to the bundled home (removes the node).

`HomeDraft` is pure and asks the buy app's own questions (`ScreenSpec.isUsable`,
`FeedSection.isUsable`), so what can be saved is exactly what a buyer can be shown; a
section the app could not draw is marked under its card. A stored home that is not
usable is not offered for editing; the editor starts from today's home. A failed read is
shown with a retry and blocks saving, so it is never taken for "nothing stored"; a home
that cannot be decoded can only be reset.

## Rules

`firebase/database.rules.json`, `ui/$sellerId/$screenId`: readable by every signed-in
user, written only by the seller. `$screenId` is `^[a-z][a-z0-9-]{0,31}$`; `schema`
and `template` are required; sections are indexed `0`–`9` with each field typed and
sized; nothing else is accepted. Tests: `firebase/tests/ui.test.js`. Deployed to dev
on 2026-12-11 (via `database.rules.humus.json`), not to prod.

## Checking it

- Fake mode, buyer: scenario `published` composes a home (a note, "Jetzt in Saison"
  by the SEASON badge, the catalogue). `maestro/buy/home-feed.yaml`.
- Fake mode, seller: `maestro/sell/home-editor.yaml` (writes only to the fake).
- Tests: `ScreenSpecTest`, `HomeScreenSourceTest`, `HomeFeedStateTest`,
  `HomeDraftTest`, `HomeEditorViewModelTest`, `TopBarFrameTest`.
- Live, 2026-12-11, against `/humus`: the seller saved a note on the emulator, moved it
  above the catalogue and switched it off; the buyer's simulator followed each save
  without a restart. Reset removed the node again.

## Not built

- More templates (`Detail`, `Info`) and open slots in the native flow screens.
- Sections for the seller app.
- A preview of the buyer's home inside the editor.
