# Accessibility

**Status:** current guidance. The kit section is current as of 2026-12-10 and is
enforced by tests; the coverage map below is kept by hand. (`ContactChannelUi.kt`,
once listed here as lacking semantics, draws nothing: it gives each contact channel
the name a contact row is read by, and its icon.)

Screen-reader support for the shared Compose UI (TalkBack on Android, VoiceOver on iOS).

## Principles

1. **Set semantics explicitly — never rely on inference.**
   On iOS the Compose semantics tree is mapped to `UIAccessibility`. If a composable
   exposes no `contentDescription` and no merged node, VoiceOver synthesises an element
   per child text/icon and the traversal order is often wrong. Always decide, per
   composable, what the screen reader should say and in what grouping.

2. **All description text comes from string resources**, in both `values/` (German,
   the default) and `values-en/`. No hardcoded literals. Naming:
   - `cd_*` — a `contentDescription` for a single control or graphic.
   - `a11y_*` — other accessibility-only strings (spoken phrases, state descriptions).

3. **Collapse cards and list rows into one node.** A product card should be a single
   swipe stop ("Tomaten, 2,50 € pro kg"), not eight (image, badge, name, "•", price
   fragments…). Use `Modifier.productCardSemantics(...)`.

4. **Decorative graphics are silent.** Product images sit next to the product name, so
   they carry no information for a screen-reader user. `ProductImage` clears its own
   semantics subtree by default; pass a `contentDescription` only for a standalone
   image with no adjacent label.

5. **Touch targets ≥ 48.dp.** Use `Modifier.minimumInteractiveComponentSize()` or an
   explicit size rather than shrinking `IconButton` below 48.dp.

6. **Toggles expose state, not a renamed label.** A favourite toggle keeps one stable
   `contentDescription` and reports on/off through `stateDescription`.

7. **Take colour from the scheme, and contrast comes for free.** Every
   text/background pair in both themes is at 4.5:1 or better, checked against
   the values as committed. That guarantee only holds for colours read from
   `MaterialTheme.colorScheme` (or `LocalBarColors` for the top and bottom
   bars) — a hardcoded colour owns its own contrast, and in practice also
   ignores the dark theme entirely. See [theme.md](theme.md).

8. **Colour is never the only signal.** The selected bottom-bar tab carries an
   orange pill *and* a label; the profile badge marks a state that is also
   reachable in text. A user who cannot separate the two colours must still be
   able to tell the states apart.

## Building blocks

| Helper | Location | Purpose |
|---|---|---|
| `ProductImage(url, …)` | `ui/components/ProductImage.kt` | Product image with consistent loading/fallback; a11y-silent by default. |
| `productPriceLabel(price, unit)` | `ui/a11y/ProductSemantics.kt` | "2,50 € pro kg" spoken phrase (replaces "2,50€ / kg"). |
| `Modifier.productCardSemantics(description)` | `ui/a11y/ProductSemantics.kt` | Merge a card/row into one node with the given description. |

## The kit

`ui/kit` builds the semantics in, so a screen that uses a kit component gets them
without deciding anything. Every interactive kit node is checked by
`KitCatalogueA11yTest`, which renders the kit catalogue (every component in every
state) in light, and in dark at 200 % text: a touch area of at least 48 × 48 dp and
a name a screen reader can say. Each component's own render test checks its roles
and states.

| Component | What a screen reader gets |
|---|---|
| `ActionButton` | A button named by its label; while disabled, the `disabledReason` after it; while Loading, "loading" after it and no presses. The label wraps to three lines before it is cut. |
| `KitCard` | Plain: nothing of its own. With `clickLabel`: one button stop, read as its `description` when it has one; then its content is silent, so every button inside must also be in `KitCardSpec.actions`, offered as the card's accessibility actions. With `selected`: a radio button, selected or not (and outlined). Folding: the header is a heading "Title (n)" and a button with expanded/collapsed state; its header action is a labelled button of its own. Loading: one "Loading" stop. Disabled: no tap, content faded. |
| `InputField` | The label names the field; an error is set as the field's error and its text is a polite live region; a password has a labelled show/hide button; `maxLength` shows a counter; the icon is decorative. |
| `Avatar` | With a `label`, one image stop saying it; without, silent (beside a name that already says who). Loading: a shimmering circle. |
| `IconAction` | Its label is required; a badge says what it counts (`IconBadge.spoken`), a toggle is read as on or off (or its `spokenState`); 48 dp touch whatever the icon; Loading is heard. |
| `KitDialog` | The title is a heading, so it is said first; the answers are `ActionButton`s. Loading ignores Back and outside taps and turns the other answers off, unless `dismissWhileBusy` is set (a write that waits for the network: offline it never answers). |
| `StatusPill` | Read as its text; the colour only repeats it. |
| `SectionHeader` | A heading, with its subtitle in the same stop; the icon is decorative. |
| `StateView` | Title and message as one stop; Empty and Error are polite live regions, since they replace what was on screen; Loading is read by its title. |
| `QuantityStepper` | A traversal group read amount, +, −; the unit is said with the field's label; the compact buttons keep a 48 dp touch area. |
| `PriceRow` | The breakdown as one stop; nothing at all when nothing was adjusted. |
| `ProductRow` | One stop: name, badge, price per unit; in selection mode, whether it is picked. |
| `ProductHero` | One summary stop (name, badge, price, amount in the basket), then its own controls. |
| `ProductTile` | Two stops: the tile as one summary (name, badge, price per unit) that opens the product, then its details button. |
| `ChipRow` | Single choice: radio buttons in a group, one selected. Multi: checkboxes, each on or off. Each chip is named by its label (or `spokenLabel`). |
| `SelectField` | One stop read as "label, value", with the drop-down list role; the menu's options say which one is selected. A stored value that is no longer an option still shows. |
| `ToggleRow` | The whole row is one switch or checkbox, named by its label and read with its description; at least 48 dp tall. |

Test tags come from the spec id (`Component/id[/part]`, `Modifier.kitTag`) and are
also Android resource ids, so Maestro finds the same names on both platforms.

iOS reads differently from Android in two places, and both are handled once:
- **A merged node with a description.** VoiceOver reads the description and then the
  children's text, while TalkBack reads the description alone. Use `speakAs(description)`
  (`ui/a11y`) for a summary whose children are only text; it clears them. Kit buttons
  silence their own label when they have a description (`spokenLabel`,
  `disabledReason`, loading).
- **A text field's name.** VoiceOver takes a Material field's floating label only
  sometimes: a filled field that was never focused says just its value, a focused one
  says the label too. `fieldName(label)` on the field and `fieldLabel()` on its label
  text give one name either way. Both are iOS only; on Android they do nothing.
  `InputField` does this itself.

Focus: `ActionButton`, a clickable `KitCard` and `ProductRow` draw a ring in the
primary colour while they hold focus (`Modifier.focusRing`), so a keyboard, switch or
D-pad user sees where they are; Material's own focus overlay is too faint on the
cream surfaces. Touch never moves focus there, so a tap shows no ring. The ring
follows the control's own focus, not a field inside it.

## Status

### Coverage map

| Buyer screen / area | Composables done | Still open |
|---|---|---|
| Product grid & hero (`MainScreenModern`) | `ModernProductCard`, `HeroProductCard`, `ProductSearchField`, `CategoryChips`, `SectionHeader` | — |
| Favourites (`FavoritesScreen`) | `FavoriteProductCard` | — |
| Product detail (`ProductDetailScreen`) | whole screen | — |
| Profile (`CustomerProfileScreenModern`, `ProfileIdentityCards`, `ProfileOrderingCards`, `ProfileAccessCards`) | `ProfileHeaderCard`, `PersonalInfoCard`, `GemusedateCard` (+ `TimePickerField`), `DemoModeCard`, `PendingInvitationsCard`, `AccessStatusCard`, `LoginStatusCard`, `QuickActionsCard` | — |
| App chrome | `AppScaffold` top bar, `BuyerBottomBar` (+ nav rail) | — |
| Basket (`BasketScreen`, `BasketTwoPane`, `BasketItemCards`, `BasketOrderInfo`, `BasketDateDialogs`, `BasketMergeDialogs`) | `BasketItemCard`, `BasketTotalCard`, `BasketEmptyCard`, `OrderInfoCard`, `BasketStatusMessages`, `DateOption` / `ResolutionOption` (kit option cards) / `MergeConflictItem`, all five basket dialogs, `BasketContent` / `BasketTwoPane` traversal | — |
| Pickup-time editor | `TimePickerDialog` | — |
| Account dialogs (`components/`) | `ConnectionConfirmDialog`, `DeleteAccountDialog`, `EmailLinkingDialog`, `LinkAccountDialog`, `LogoutWarningDialog` | announce-on-open pane title (framework-limited, see below) |
| Order history (`OrderHistoryScreen`) | order card, count header, empty & error states, merge dialog | — |
| Auth flow (`LoginScreen`, `RegisterScreen`, `ForcedLoginScreen`) | headings, error/success `liveRegion`s, decorative logo & social glyphs, sign-in/up progress announced, terms checkbox as one toggle, reset-dialog title | password show/hide toggle wording |
| Messaging (`MessagesScreen`, `ConversationDetailScreen`) | `ConversationItem`, `MessageBubble`, `MessageInput`, error / blocked live regions | — |
| Buyer contacts (`BuyerContactsScreen`, `AddBuyerContactScreen`) | contact rows, add-contact form | — |
| About (`AboutScreenModern`) | phone / email links, card headings | — |
| Sell flavour | `ForcedLoginScreen` (shared with auth flow), `SellerTopBar`, `SellerBottomNavigationBar` / `SellerNavigationRail`, `OverviewScreen` (+ kit `ProductRow`), `OrdersScreen`, `OrderDetailScreen`, `CreateProductScreen`, `ImportPreviewScreen`, `AbrechnungScreen`, `SellerProfileScreen`, `NotificationsScreen`, `ConversationListScreen` / `SellerConversationDetailScreen`, `PickDayScreen`, `AppDialog`, `LoadingOverlay` | — |

Dead / unused, not planned: `ContactActionButton` (never rendered).
`ProductDetailCard` was deleted on `humus` (it was never rendered).

### Per-composable notes

- `ModernProductCard` (buy product grid)
- `MainScreenModern` — the feed is a single `LazyColumn` (hero card, search
  field, category chips, then the "Frisch vom Feld" section header and the
  product grid, all as sequential items/sticky-header content), so the swipe
  order already matches the visual order — no `isTraversalGroup` /
  `traversalIndex` was needed. What was actually missing: the section
  header title and subtitle, and the "order locked" snackbar message and
  action label, were hardcoded German literals with no English translation —
  now `main_section_fresh_title` / `_subtitle` and
  `main_order_locked_snackbar` / `main_start_new_order`. `SectionHeader`'s
  title is now a `heading()` so TalkBack's next-heading gesture can jump to
  it.
- `FavoriteProductCard` (buy favourites list)
- `BuyerBottomBar` (buy bottom navigation + rail) — icons made decorative so the
  localized text label is not read twice; basket badge announces "N Artikel"
  instead of a bare number.
- `CategoryChips` (buy product-list filter row) — the `LazyRow` is a
  `selectableGroup()` so a screen reader announces "1 of 4"; each `FilterChip`
  already exposes its selected flag, so it only gains a localized
  `stateDescription` ("Ausgewählt" / "Nicht ausgewählt") in place of the default
  "checkbox, not checked". The leading check icon was already decorative.
- `ProductSearchField` (buy product-list search) — extracted from `MainScreenModern`;
  explicit `contentDescription` label instead of the vanishing placeholder; the
  empty-result message is a polite `liveRegion`. Filled in the missing English
  translations for the search strings.
- `HeroProductCard` (buy main hero) — `isTraversalGroup` + per-control
  `traversalIndex` fix the focus order to: summary → quantity field → plus →
  minus → add/change → cancel → favourite → info. The summary node reads name +
  price, plus running total and amount once a quantity is set. The add/change
  button's `contentDescription` says why it is disabled; the info button's label
  states that it opens the detail screen. Badge, gradient, "•" and the weight-unit
  label are cleared; the image goes through `ProductImage`. Localised the visible
  "In den Korb" / "Ändern" labels.
- `ProductDetailScreen` (buy product detail) — the hero image now goes through
  `ProductImage` (decorative, square corners) instead of a raw
  `SubcomposeAsyncImage`; the favourite overlay dropped its hardcoded English
  "Add/Remove from favourites" for the shared `cd_favourite_toggle` label plus an
  on/off `stateDescription`. Name + price + running total merge into one summary
  node ("Tomaten, 2,50 € pro kg, Gesamt 7,50 €, Menge 3 kg"). The category chip
  reads "Kategorie: Gemüse" as one node; "Beschreibung" and "Menge" are
  `heading()`s. The −/＋ steppers and the quantity field carry
  `cd_decrease_quantity` / `cd_increase_quantity` / `cd_quantity_input(_unit)`
  labels (the bare "-" glyph and the trailing unit label are cleared). The
  Add / Update buttons append a spoken reason when disabled ("… , zuerst Menge
  wählen" / "… , keine Änderungen"). No new string resources — all reused from
  the hero card.

- `ProfileHeaderCard` (buy profile, first card) — the whole card is one node via
  `clearAndSetSemantics`: name, verification, email and linked auth providers read
  in one go.
- `PersonalInfoCard` (buy profile, second card) — the section header is a single
  `Role.Button` toggle with an `onClickLabel` and expanded/collapsed
  `stateDescription`; the duplicate tap target on the chevron is hidden from the
  a11y tree. Field errors moved into `OutlinedTextField.supportingText` so they
  are announced with the field. Localised the "Toggle address visibility" and
  self-pickup hint strings.
- `GemusedateCard` (buy profile, third card) — the read-only pickup time reads as
  one node; the self-pickup row is a single `Role.Switch` `toggleable` so the
  label and on/off state are announced together (the raw `Switch` is cleared from
  the a11y tree). `TimePickerField` gained a `Role.Button` + `onClickLabel` on its
  trigger and a polite `liveRegion` on its error text.
- `DemoModeCard` (buy profile, fourth card) — collapsed to one node framed as
  "Modus: …" with a polite `liveRegion` so a mid-session mode change is announced.
  Filled in the missing English `mode_demo` / `mode_production`.
- `PendingInvitationsCard` (buy profile, fifth card) — the Accept/Decline buttons
  now carry a `contentDescription` naming the seller ("Einladung von X annehmen"),
  so they are unambiguous when there is more than one invitation. The card title
  is marked as a `heading()`.
- `AccessStatusCard` (buy profile, sixth card) — the status line is a polite
  `liveRegion` so a NONE→PENDING→APPROVED change is announced; the raw buyer id is
  framed as "Zugangs-ID: …" instead of being spelled out unlabelled; the request
  button gains a "wird gesendet" `stateDescription` while the request is in
  flight.
- `LoginStatusCard` (buy profile) — card title marked `heading()`; the guest
  status + its data-loss warning read as one node, as do the authenticated
  email + provider list. Localised the "Angemeldet" fallback.
- `QuickActionsCard` (buy profile) — section title marked `heading()`; the action
  cards were already labelled clickables.
- `TimePickerDialog` (pickup-time editor) — localised the title, the hours hint
  and the "Stunde"/"Minute" unit names; the selected-time preview is a labelled
  polite `liveRegion`; the +/- steppers carry "Stunde erhöhen"/"… verringern"
  descriptions and the value+unit read as one node. Filled in the English
  `pickup_time_*` translations that were missing entirely.

- `AppScaffold` top bar (buy) — the screen title is marked `heading()`. On the
  basket screen the title's two fragments ("Warenkorb (3)" + "7,50 €") merge into
  one heading node reading "Warenkorb, 3 Artikel, Gesamt 7,50 €". The history
  action icon was mislabelled "Warenkorb" — it now reads "Bestellungen". Localised
  the "Kontakt" icon-button label and the "E-Mail" / "Anrufen" contact-menu items.
- `BasketItemCard` (buy basket list) — a line item was four cryptic stops
  ("Tomaten", "2,50 €/kg", "× 3,00", "7,50 €"); it now reads as one node,
  "Tomaten, 2,50 € pro kg, Menge 3,00 kg, Gesamt 7,50 €". The Remove button names
  its product ("Tomaten entfernen") so it is unambiguous in a multi-item list.
- Basket screen supporting composables:
  - `BasketTotalCard` — merged to "Gesamt: 7,50 €", polite `liveRegion`.
  - `BasketEmptyCard` — title + explanation read as one heading.
  - `OrderInfoCard` — title is a `heading()`; the pickup / order-number / created
    rows each merge into one label+value node.
  - `BasketStatusMessages` — success and error banners are polite `liveRegion`s
    (the error drops its "✗" glyph from the spoken text).
  - `DateOption` / `ResolutionOption` — tappable cards now expose
    `Role.RadioButton` + selected state via `Modifier.optionSemantics`, instead of
    signalling selection only with a conditional check icon; `MergeConflictItem`
    wraps its options in a `selectableGroup()` and merges its header row.
  - `BasketContent` / `BasketTwoPane` traversal — the phone layout is a single
    `LazyColumn` whose items already run in visual order (order info → status
    messages → pickup date → items → total → checkout), so no grouping was
    needed there. The tablet-landscape `BasketTwoPane` is a `Row` of two tall
    columns; without an explicit order a screen reader walked them by geometry
    and interleaved the left-hand item rows with the right-hand summary rows.
    The `Row` is now `isTraversalGroup = true` and each pane carries
    `isTraversalGroup = true` + `traversalIndex` (left `0f`, right `1f`), so the
    whole item list is read before the pickup-date / total / checkout column.
  - Basket dialogs (`DatePickerDialog`, `CancelOrderDialog`,
    `ReorderDatePickerDialog`, `OrderMergeDialog`, `DraftWarningDialog`) —
    every title is now a `heading()`; the "no dates available" message and the
    in-flight "wird aktualisiert" / "wird zusammengeführt" spinner captions are
    polite `liveRegion`s. `OrderMergeDialog`'s existing-order summary had a
    hardcoded German "X Artikel, Y €" literal — now built from the existing
    `a11y_basket_item_count` resource. No new strings.
- Account dialogs (`components/`) — `AlertDialog` already traps focus and returns
  it on dismiss, so the pass is lighter: every dialog title is now a `heading()`;
  the `LogoutWarningDialog` bullet glyphs are cleared from the spoken text; the
  `DeleteAccountDialog` and `EmailLinkingDialog` in-flight spinners were silent —
  they now announce "Konto wird gelöscht" / "Konto wird verknüpft" via a polite
  `liveRegion` (the linking button borrows the label while its text is a
  spinner); the `EmailLinkingDialog` server-error line is a polite `liveRegion`
  (its field errors already ride `OutlinedTextField.supportingText`). Covers
  `ConnectionConfirmDialog`, `DeleteAccountDialog`, `EmailLinkingDialog`,
  `LinkAccountDialog`, `LogoutWarningDialog`. New strings
  `a11y_deleting_account` / `a11y_linking_account`.

  Since 2026-12-10 every dialog in both apps is a `KitDialog` (the only
  `AlertDialog` left is inside it). A busy answer is the dialog's Loading state:
  the `ActionButton` says "…, Wird geladen" as a polite live region, so
  `a11y_linking_account` and `a11y_changing_password` went; deleting still
  shows "Konto wird gelöscht" as live text.

  The dialog's announce-on-open pane title stays the generic "Dialog":
  `BasicAlertDialog` sets `paneTitle` after the caller's modifier, so it can't be
  overridden from the slot API without `clearAndSetSemantics`. The title text is
  still read on open, so the impact is small.
- Auth flow (`LoginScreen`, `RegisterScreen`, `ForcedLoginScreen`) — screen
  titles and the password-reset dialog titles are `heading()`s; the leaf-logo
  glyph and the Google/Apple letter glyphs on the social buttons are cleared so
  the button label is not prefixed with "G" / "" ; the error and success cards
  are polite `liveRegion`s (previously an auth failure after tapping "Anmelden"
  was silent); the sign-in / sign-up buttons announce "Anmeldung läuft" /
  "Konto wird erstellt" while their label is a spinner. `RegisterScreen`'s terms
  row is now a single `Role.Checkbox` `toggleable` (label + checked state read
  together; the raw `Checkbox` is cleared) and its terms error is a polite
  `liveRegion`; the success-card check icon dropped its duplicate
  `contentDescription`. `ForcedLoginScreen` had four hardcoded German strings
  ("Verkäufer Login", the subtitle, "🔒 Sicherer Login", the account-required
  footer) — now `seller_login_*` resources with English translations; its debug
  `println`s are gone (as is `LoginScreen`'s). New strings `a11y_signing_in`,
  `a11y_creating_account`, `seller_login_title` / `_subtitle` / `_secure` /
  `_account_required`. The password show/hide toggle is a text button whose
  visible label already states the action, so it was left as-is.
- `OrderHistoryScreen` — an order card was ~8 fragments ("Bestellung #ABC12345",
  "Erstellt: …", "Geplant", "Abholung: …", "in 3 Tagen", "3 Artikel", "Gesamt",
  "7,50 €"); it now reads as one node in a deliberate order (id → status → pickup
  → items → total → created) with an `onClickLabel` of "Bestelldetails öffnen".
  The count header is a `heading()`, the empty state merges into one heading, the
  error line is a polite `liveRegion`, and `OrderHistoryMergeDialog`'s title is a
  `heading()`. The status text is hoisted so the badge and the spoken description
  can't drift apart; the stray `println` in the load effect is gone. New string
  `a11y_open_order_details`.
- Messaging (`MessagesScreen`, `ConversationDetailScreen`) — `ConversationItem`
  was four fragments per row (avatar initial, name, timestamp, last message,
  unread badge); it now reads as one node ("Anna, 2 ungelesen, letzte
  Nachricht, 14:30") with an "Unterhaltung öffnen" click label, and the avatar
  initial is cleared. `MessageBubble` collapsed sender name + text + time into
  one node prefixed with the speaker ("Du: …" or the sender's name). The
  message input field keeps a stable "Nachricht" label now that its
  placeholder disappears once typing starts. The conversation-load error and
  the "blocked" notice are polite `liveRegion`s. New strings
  `a11y_open_conversation`, `a11y_message_you`.
- Buyer contacts (`BuyerContactsScreen`, `AddBuyerContactScreen`) — a contact
  row's tap target now carries a "Nachricht an X" click label and the
  redundant message icon-button is hidden from the a11y tree (`clearAndSetSemantics`);
  the remove button names its contact ("X entfernen") instead of a bare
  "Entfernen". The load-error line is a polite `liveRegion`. The
  "Sign in to manage contacts" placeholder was a hardcoded English literal,
  now `contacts_sign_in_required`. On the add-contact screen the two card
  titles are `heading()`s and the raw contact id is framed as
  "Kontakt-ID: …" instead of being spelled out unlabelled. New strings
  `a11y_message_to`, `a11y_contact_id`, `contacts_sign_in_required`.
- `AboutScreenModern` — the phone and email lines used the deprecated
  `ClickableText` with a substring URL annotation, which a screen reader
  can't reach as a control and which fell under the 48dp touch-target
  minimum. Both are now a plain `Text` with a `Role.Button` `clickable`
  (the whole line is the link, so no offset lookup is needed), an
  "Anrufen" / "E-Mail" click label, and vertical padding to reach 48dp. The
  four card titles (Kontakt, Impressum, Datenschutz, Unsere Mission) are
  `heading()`s. No new strings (reuses `action_call` / `action_email`).

#### Sell flavour

- Seller chrome (`SellerTopBar`, `SellerBottomNavigationBar` /
  `SellerNavigationRail`) — the nav-item icons repeated the visible text
  label as their `contentDescription`, so a screen reader read every tab
  name twice; the icons are now decorative (`contentDescription = null`),
  the nav item's own label + Tab role + selected state carry it. The count
  badges (pending orders on the Nachfrage tab / top-bar cart button,
  access requests on the Profil tab) exposed a bare "3"; each now carries a
  `clearAndSetSemantics` `contentDescription` — "3 offene Bestellungen" /
  "3 Zugangsanfragen" — via new `a11y_pending_orders_badge` /
  `a11y_access_requests_badge`. The top-bar screen title is a `heading()`.
  The interactive top-bar icons (back, close-selection, refresh, overflow,
  cart) already had localized `contentDescription`s.
- `OverviewScreen` (seller dashboard / product list) — `ProductListItem`
  (shared component, only rendered here) was a stop each for the thumbnail
  (whose `contentDescription` duplicated the name), the name and the
  "2,50€/kg" price fragment; it now reads as one merged node "Tomaten,
  2,50 € pro kg" via `productPriceLabel`, and the thumbnail / placeholders
  are decorative. It gained an optional `selected` param so the row in
  selection mode exposes `selected` + an "Ausgewählt" / "Nicht ausgewählt"
  `stateDescription` and the redundant leading `Checkbox` is cleared from
  the a11y tree. Two `println` image-load logs removed. On the screen
  itself: the three `StatCard`s each merge to one "Label: Wert" node
  (instead of the bare number being read first); "Ihre Produkte" and the
  no-products empty state are `heading()`s; the ⚠️ / 📦 glyphs are
  cleared; the error message is a polite `liveRegion`; the filter
  dropdown button gained a "Filter: Alle" `contentDescription` (new
  `a11y_product_filter`) so it is not just announced as "Alle". The five
  `AlertDialog` titles (delete / set-available / set-unavailable / import
  success / import failed) are now `heading()`s and the import-error body
  is a polite `liveRegion`.
- `OrdersScreen` (seller order queue) — `SellerOrderCard` was a stop each
  for the buyer name, "N Produkte", the pickup date, the note and every
  product line; it now reads as one merged node in a deliberate order
  (buyer → cancelled? → count → pickup → note → items) with an
  "Bestelldetails öffnen" `onClick` label (reuses `a11y_open_order_details`).
  Two hardcoded German literals are gone: `"$n Produkte"` now uses the
  existing `format_product_count`, `"Storniert"` the new
  `order_status_cancelled` (DE + EN). The error text is a polite
  `liveRegion` and the empty "keine Bestellungen" state is a `heading()`.
- `OrderDetailScreen` (seller order detail) — the status row showed and
  spoke the raw enum name ("PLACED"); it now maps through a localized
  `OrderStatus.labelRes()` (new `order_status_draft` / `_placed` /
  `_locked` / `_completed` / `_demo`, plus the `_cancelled` added for
  `OrdersScreen`). Each `OrderDetailRow` merges to one "Label: Wert" node;
  `OrderedProductDetailCard` merges to "Name, Menge, Gesamt X €, Y € pro
  Einheit" (no "€ slash kg"); `OrderTotalCard` merges to "Gesamtbetrag:
  X €". The two section titles, the "Bestellte Produkte" header and the
  delete-dialog title are `heading()`s; the "Bestellung nicht gefunden"
  message is a polite `liveRegion`.
- `CreateProductScreen` (seller product form) — the availability `Switch`
  and its "Verfügbar" label are now one `toggleable` row with
  `Role.Switch`, so a screen reader hears the label with the on/off state
  in one stop (the inner `Switch` is `clearAndSetSemantics { }`). The
  three `ExposedDropdownMenuBox` trailing arrows (unit, tax rate,
  category) are decorative `contentDescription = null` — the read-only
  field already exposes its label, value and expand action. The two
  image-picker error snackbars no longer build `"Fehler: …"` by hand;
  they format the existing `create_product_error` resource.
- `ImportPreviewScreen` (BNN import picker) — the top-bar title is a
  `heading()`. The summary card's two number/caption columns each merge to
  one node ("42 Produkte gefunden" / "5 ausgewählt") instead of speaking a
  bare number first; the selected-count column is a polite `liveRegion` so
  the running total is announced as rows are toggled. Each
  `ImportProductItem` merges to one node ("Name, Kategorie, Herkunft,
  X € pro Einheit") carrying `selected` + a selected/unselected
  `stateDescription`; the redundant leading `Checkbox` is
  `clearAndSetSemantics { }`.
- `AbrechnungScreen` (seller billing / settlement) — the pickup-date
  header, the "Artikelliste" title and the "Finanzübersicht" title are
  `heading()`s. Every `FinancialRow` merges to one "Label: 12,50 €" node
  instead of a separate label and amount; each `AggregatedArticleRow`
  merges to "Name, 2,500 kg, Gesamt: X €, Y € pro kg" (via
  `productPriceLabel`, so no "€ slash kg"). The error box is a polite
  `liveRegion` and the empty state is a `heading()`. Opportunistic: dropped
  an unused `TimeZone` local and three dead `kotlinx.datetime` imports.
- `SellerProfileScreen` (profile, markets, customers, access requests) —
  the screen title and every card/section title (`Statistiken`,
  `Einstellungen`, `Verbundene Kunden`, `QR-Code teilen`,
  `Einladung an Käufer senden`, buyer-link card, access-requests count,
  approved/blocked buyer lists) are `heading()`s. The profile-info card,
  each `StatCard` ("Label: Wert"), each `MarketListItem` info column
  ("Name, Tag Zeit, Adresse"), each `CustomerListItem` and `BuyerListItem`
  ("Name, Status"), and each access-request row ("Name, vor X") merge to a
  single node; the market edit/delete icons now name their market, the raw
  buyer UUID line is `clearAndSetSemantics { }`, and the markets card's
  click action is relabelled "Markt hinzufügen" (its `+` icon silenced).
  The error message is a polite `liveRegion`. Localization: the four
  `BuyerListItem` status chips were hardcoded English ("Approved" /
  "Blocked" / "Pending" / "None") — now `buyer_status_*` (DE + EN).
- `NotificationsScreen` (seller notification toggles) — was entirely
  hardcoded German (four section titles + six title/description pairs);
  all of it moved to `seller_notif_*` resources (DE + EN). Each
  `NotificationToggleItem` row is now a single `toggleable` switch
  (`Role.Switch`) so a screen reader hears the label, its description and
  the on/off state in one stop (the inner `Switch` is
  `clearAndSetSemantics { }`); every card title is a `heading()`. The
  repeated card scaffold collapsed into one `NotificationCard` helper.
- Seller messaging (`ConversationListScreen`,
  `SellerConversationDetailScreen`) — the shared `ConversationItem`,
  `MessageBubble` and `MessageInput` were already covered in the buyer
  pass; these screens add `heading()` on the top-bar title and the empty
  state, a polite `liveRegion` on the error text, and localize the
  detail screen's hardcoded `"Conversation"` fallback title
  (`messaging_conversation_title`, DE + EN). Dead `myId` no-op local
  dropped from the list screen.
- `AppDialog` (seller confirm / info / error dialogs) — all three dialog
  titles are `heading()`s.
- `LoadingOverlay` — the scrim now merges to one node that announces
  "Laden" as a polite `liveRegion` instead of an unlabelled busy spinner.
- `PickDayScreen` — each `DayCard` is now a single `toggleable`
  (`Role.Checkbox`) so the day name and checked state read as one stop;
  the inner `Checkbox` is `clearAndSetSemantics { }` (it duplicated the
  card's own tap target).

### Traversal order

Compose exposes a single linear accessibility order — "swipe down" and "swipe
right" walk the same sequence. Order a container's children with
`Modifier.semantics { isTraversalGroup = true }` on the container and
`traversalIndex = <n>f` on each child; lower indices come first, and any click
action on the same node is merged into that stop.
