# Screen-reader audit, 2026-12-10

Branch `humus`, debug builds in fake mode (`sample` scenario). Phase 4 of
`doc/plans/humus-branch.md`.

## What was done, and what was not

The plan asked for a TalkBack pass on the seller emulator and a VoiceOver pass on
the buyer simulator. **A live pass was not possible without a person.** TalkBack
runs on the emulator, but injected swipes moved its focus only now and then: five
did nothing, then one opened an order. TalkBack's keyboard shortcut (Alt+→) did not
move it at all. VoiceOver on the simulator cannot be driven from the command line.

What was done instead is reading the **accessibility tree** at each step of the
scripted path. That is the same tree a screen reader walks: every stop, the name it
speaks, its value and state, and any control without a name.
- Android: `uiautomator dump`
- iOS: `maestro hierarchy`

This catches wrong, missing, duplicated and untranslated names. It does **not**
prove the swipe order, live-region timing or how a dialog takes focus. Those still
need a person (see "Still to do by hand").

| App | Path | Device |
|---|---|---|
| sell | Orders → past orders → order detail (products, delete) | emulator `newverse_seller`, English |
| buy | Home (hero, search, chips, grid) → basket → pickup date → checkout dialog | simulator `newverse_buyer`, German |

## Found and fixed

| What a screen reader said | Why | Fix (commit) |
|---|---|---|
| "Feigenbananen, 2,30 € pro kg, **Feigenbananen, 2,30 € / kg**" (buyer hero; also basket item, basket title bar, product detail) | VoiceOver reads a merged node's description, *then its children's text*; TalkBack reads the description alone, so Android hid it | `speakAs()` clears the children (`1478c0c7`) |
| "In den Korb, zuerst Menge wählen, **In den Korb**"; "Menge von Feigenbananen ändern, **Menge ändern**" | same, on buttons | ActionButton silences its label when it has a description; `spokenLabel` (`1478c0c7`) |
| "Warenkorb, 1 Artikel, **Warenkorb**" (tab bar) | same | `NavBarLabel(silent = …)` (`1478c0c7`) |
| "Gesamt**::** 2,30 €" | label resource ends in a colon, description added another | the title bar's "Gesamt 2,30 €" phrase (`1478c0c7`) |
| "Marco" / "0172-1234567" (checkout, filled fields) | on iOS a filled Material field drops its floating label from the name | `fieldName(label, value)`, iOS only; in `InputField` and the checkout fields (this commit) |
| "Pickup Date: **Abholung** 05.11.2023 **um** 17:00 **Uhr**" in the English seller app | built in Kotlin, not from resources | `order_pickup_on`, `order_date_at` (`82ca5b91`) |
| "1 products" | no plural | `order_product_count` plural (`82ca5b91`) |

Found later in the same pass, while moving seller fields onto the kit:

| What was wrong | Fix |
|---|---|
| Five menus (own buttons ×4, price condition, closure market, market weekday, contact channel) were *disabled* fields made clickable: TalkBack said "disabled" about a working menu, and they looked greyed out | `MenuField`: the field is silent, and a tap layer is one stop with role "dropdown list" saying "label, value" (`789417ee`, `ca9ea505`) |
| The market's delivery switch and the buyer's order-reminder switch had no name | the row is the toggle (`ca9ea505`) |
| The focus ring lit up a card around a focused field inside it | ring follows the control's own interaction source (`d8355d54`) |
| Stock: every article's chips said just "Intake / Count / Loss" | each says its article: "Intake, Erdbeeren" |
| "Add new product" opened a screen titled "Edit product" | navigation used the route pattern; `createRoute()` (`d9b43c1f`) |
| **Regression from `1478c0c7`:** a tappable `KitCard` with a summary silences its content, so the buttons inside two such cards were gone for a screen reader: the buyer's order history ("Bearbeiten" / "Nochmal bestellen", and on a demo order "Bestätigen" / "Verwerfen") and the seller order card's expand button. Touch still worked | `KitCardSpec.actions`: the card offers them as its own accessibility actions ("Aktionen verfügbar"); a scan of every one-stop card found no other with a control inside |
| The market editor's "fill in all fields" sat below a long scrolling form: Save seemed to do nothing | the error scrolls into view and is announced (`a708c826`) |

Checked and fine:
- every control on both paths has a name
- chips, favourite and selection carry their state
- the stepper says its unit
- disabled buttons say why

## Still open

1. **The same merge-plus-description pattern on the seller side.** Done for 13
   text-only sites (order detail rows, the phone row, product and total cards,
   order-card rows, settlement rows, overview stats, import counts, market rows,
   conversation rows, loading overlay); re-checked on the emulator. The four that held
   a control are done too, each by taking the control out of the silenced stop:
   - the access-request card: the request is one stop, approve and block follow it and
     say whom ("Freischalten, Mandy")
   - the buyer list row: name and status are one stop that opens the buyer, the scope
     line is a button of its own, the action says whom ("Block, Marco")
   - the import row: the card is the checkbox (role and state on the card, content
     silent)
   - the order card's expand button: a card action (see above)
2. **Plain `OutlinedTextField`s.** VoiceOver's name for a Material field depends on
   focus: a filled field never focused drops its label, a focused one keeps it.
   `fieldName` and `fieldLabel` give one name either way, and `InputField` uses both.
   - The buyer's checkout (address, name, phone), the access request and add-contact
     fields are on `InputField` now.
   - `EmailLinkingDialog` keeps its own fields (password reveal, match icon) and uses
     the two helpers directly.
   - The seller's fields have moved too. That fixed two fields with no label at all
     (the stock message box; the pickup quantities, now labelled by their product).
     What stays plain does so on purpose and is named with the helpers: the kit's
     own field, MenuField, three dropdown anchors, the two coordinate fields (one
     shared error line), the email-linking dialog, the search field, the chat input.

   Typing on iOS also showed that a field fed from a ViewModel scrambled fast input
   ("01234" became "12340"). `InputField` now keeps its own text and caret, and a test
   reproduces the old fault.
3. **"Sie" and "du" are mixed** in the German copy: 50 strings say "Sie" (login,
   registration, account dialogs, basket hints, the seller's overview), 24 say "du"
   (checkout, market choice, delivery, most newer copy). Not an accessibility fault but a
   copy decision, so it waits for the user. Recommendation: "du", which the newer,
   buyer-facing copy already uses and which fits a market stall.
4. **Numbers keep the German decimal comma in English** ("2,000 kg Feigenbananen").
   `formatPrice` and `formatQuantity` are German by design. Making them follow the
   language changes every price on screen, where the € goes, and what a quantity field
   accepts, and prices are a legal display (PAngV), so this too waits for the user.
   Recommendation: keep German numbers in both languages while the market is German,
   and say so in the English store listing.

## Still to do by hand

A person with the device runs each path once and listens for:
- the swipe order: does it follow the visual order?
- live regions: is the basket total re-announced when an amount changes?
- dialogs: does focus go into the pickup-date and checkout dialogs, and back to the
  opener when they close?
- the result: does the order confirmation get read?

To run it:
- **Android:** Settings → Accessibility → TalkBack.
- **iOS simulator:** Accessibility Inspector, or VoiceOver on a real iPhone.
