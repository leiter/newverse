# Manual test: amount input, tablet widths, in-app message

**Status:** Open — written 2026-12-01, for the five commits merged in `c4a63bf9`.
Nothing below has been run yet; none of this work has been on a device at all.

Covers what unit tests cannot reach: tap targets, the keyboard, layout at width,
and a message crossing between two apps. The 2751 unit tests already passing say
nothing about any of it.

---

## Setup — read this first

Three things need doing before any of it can be tested.

### 1. A tablet, for sections B and C

Sections B and C **cannot be tested on a phone**, at all. `BuyMainActivity.kt:83`
locks anything under `smallestScreenWidthDp` 600 to portrait, and both layouts key
on `WindowWidthClass != Compact` — a phone never reaches it in either orientation.

Right now the only attached device is a Pixel 7a (`37281JEHN03065`,
sw 411 dp). The Huawei BAH-L09 tablet these were built against is **not connected**.
Either reattach it or start a `sw600dp`+ emulator.

If it is the Huawei: it was pinned to landscape on 2026-12-01 and **may still be**.
Let it rotate again with

```bash
adb -s XMRNU17B29115402 shell settings put system accelerometer_rotation 1
```

### 2. Install without losing the signed-in session

The buy app already on the Pixel is **release-signed** — `dumpsys` reports
`pkgFlags=[ HAS_CODE ALLOW_CLEAR_USER_DATA ]` with no `DEBUGGABLE`. A debug build
will be refused with `INSTALL_FAILED_UPDATE_INCOMPATIBLE`, and the uninstall that
would clear the way **wipes the FirebaseAuth session** — you would be logging back
in, and on the tablet that is a real cost.

So install the release build, which goes over the top and keeps the session:

```bash
./install-buy-release.sh          # add -s <device> with more than one attached
./install-sell-release.sh
```

Not minified, so stack traces stay readable. It logs nothing below `Log.e`
regardless — the level follows `android:debuggable`, not R8. If you need logs,
`reinstall-buy-debug.sh` exists but costs you the session.

### 3. The seller must publish an in-app contact row — section D is dead without it

Section D tests a contact row that **does not exist yet in any data**. Nothing
created it; `IN_APP_MESSAGE` is a channel the seller has to add.

In the **sell** app: Profil → the contact editor → add a contact → pick
**"Nachricht in der App"**. It asks for no value, and shows the hint
*"Keine Eingabe nötig – Käufer schreiben Ihnen hier direkt in der App."* — that
hint is itself the first thing to check. Save.

### 4. There is nothing to do about `connectedSellerId` — but know which seller it is

`connectedSellerId` is **not** something a buyer establishes. It is baked into the
build. `BuyAppViewModel.kt:147` seeds it from `sellerConfig.sellerId` in the very
first state, and `BuyerSellerConfig.sellerId` resolves to
`storage.getConnectedSellerId() ?: demoSellerId` — where that storage is *actively
cleared* in `BuyerSellerConfig`'s `init` for anything other than the default,
because "only one seller is supported". So it is non-empty from the first frame and
cannot be pointed anywhere else. `MutableSellerConfig.setSellerId` exists for a QR
scan that is not wired up.

Which seller depends on the **build type**, not the flavor (`shared/build.gradle.kts:298`):

| Build | `DEFAULT_SELLER_ID` | Firebase project |
|---|---|---|
| debug | `cPkcZSiF3LMXjWoqW6AqpA9paoO2` | dev |
| release | `x64pN9m4wcYlZqB2qMTxpwIm9DD2` | prod |

Two consequences that matter more than the setup itself:

- **Buy and sell must be the same build type.** A debug buy app talks to dev and a
  release sell app to prod; they would never see each other's messages, and the
  symptom is a thread that sends fine and never arrives.
- **Testing on the release build means messaging the real production seller**, and
  writing real rows under `conversations/` and `messages/` in prod. Since setup 2
  pushes you toward the release build to keep the session, section D is a **prod
  write** unless you accept the debug reinstall and its lost login. Decide which
  before step D1, not during it. The sell app must also be signed in as
  `x64pN9m4…` to see the thread.

So the only real gate on `sellerConversationRoute()` is the **buyer being signed
in**: it reads `(user as? UserState.LoggedIn)?.id`. `UserState.Guest` is a separate
object carrying no id, so **a guest sees no in-app row at all** — the rows are left
out rather than drawn dead. Worth one explicit check (D7), and worth knowing because
"I see no row" is otherwise indistinguishable from a bug.

---

## A. The copy/paste popup is gone — phone is fine

The Pixel is enough for all of A.

1. Hero card on the main screen, amount field: **long-press** the number.
   - **Expect:** no Copy / Paste / Select-all popup.
   - **Expect also:** the text still highlights and the selection handles still
     appear. That is not a bug — suppressing the toolbar is all the value-based
     `TextField` API offers, and it was a stated limit of the change, not an
     oversight.
2. Same long-press in the **product search** field. No popup. Check that the
   suggestion list underneath is now unobscured — the popup landing on top of it is
   what prompted this.
3. Now the fields deliberately **left alone**. These must still show the popup,
   because people paste into them:
   - login email and password, name, address
   - the stock **note** (not the quantity)
   - an article's number and descriptions
   - market ZIP, and the lat/long in the seller's contact editor — coordinates get
     pasted off a map, so a missing popup here is a real regression
4. Sell app: quantity fields in Stock and the walk-in sale dialog — no popup. The
   note beside them — popup.

## B. The amount beside the basket button — tablet only

Product detail screen, tablet, either orientation (both are ≥ 600 dp).

1. **Expect:** the heading, then the amount field and *In den Warenkorb* side by
   side on one row.
2. **The thing to actually look at: their heights match.** This is what the fix was
   for — the field was 64 dp against a 56 dp button. It is `IntrinsicSize.Min` plus
   `fillMaxHeight()`, not a fixed number, so it must survive:
   - **font scale.** Settings → Display → Font size, push it to the largest. Both
     grow together, nothing clips. A fixed constant would have failed here, which
     is why it was not used.
   - a German label long enough to wrap.
3. With the article already in the basket, the **remove** button appears full width
   below the row, not squeezed into it.
4. Rotate to portrait. Still a row (Medium is also non-Compact), still matched.
5. On the **phone**, confirm the opposite: stacked, with the amount capped at
   280 dp rather than stretched.

## C. The buyer profile does not stretch — tablet landscape only

1. Buyer profile, tablet, **landscape**.
   - **Expect:** the form held to 480 dp and centred, not stretched across ~1129 dp.
2. **Open the keyboard** — tap any text field. This is the case the cap was
   questioned over: roughly 250 dp of page is left. Nothing important must be
   stranded under the IME, and scrolling must still reach the bottom.
3. The **save bar** at the bottom: its *background* still spans the full width,
   while the buttons inside it line up with the 480 dp form above. If the bar itself
   is narrow, that is the bug.
4. Only the **buyer** profile was changed. Seller screens stretching is the intended
   state, not a miss.

## D. "Nachricht senden" opens a thread instead of SMS

Needs setup 3. The headline check: **no SMS app opens at any point.**

1. As an **approved** buyer, open the top-bar brand menu. Tap the in-app row.
   - **Expect:** the conversation thread, inside the app. Not the SMS composer.
2. Type and send. Switch to the **sell** app → Profil → the **Kontakte** card →
   **"Nachrichten der Kunden"** → the thread is there. Reply. It arrives on the buy
   side. That button is new: until it was added the destination existed in the nav
   graph with nothing navigating to it, so the seller was being written to and had
   no way to answer. Note it is *not* the "Wünsche der Kunden" button, which is the
   wishbox and lives in the published-actions card.
3. **Now the known gap, and it is expected:** nothing on the seller side announced
   that message. No badge, no count, no notification. `Sell.Inbox` — the wishbox,
   reached from a button on the profile screen — is a **different screen** and stays
   empty. That is recorded as open work in `TODO.md`; do not file it again.
4. As an **unapproved** buyer: the profile's access card shows the row
   (`accessStatus != APPROVED`), and the top-bar shortcut is hidden — so the card is
   the only way in. Tap it, send, confirm the seller can answer. This is the case
   the channel exists for.
5. About screen, both flavors. The row is there on buy; on **sell** the contact card
   must not render an in-app row addressed to the seller themselves, and must not
   draw an empty card.
6. If the seller had a **stored SMS row** from before, it still works and still
   opens the SMS app — nothing rewrote existing data, by choice. New SMS rows cannot
   be added; the channel is out of the picker.

7. Sign out and **continue as a guest**. The in-app row must be **absent**, not
   present-and-broken — a guest has no id to address a thread with. The other
   contact rows (phone, email) stay.

### Watch for this one

`GitLiveMessageRepository.checkIfBlocked` reads `buyer_blocked`, whose read rule is
`$buyerId === auth.uid` — so a **buyer** checking whether the seller blocked them
should be denied. Pre-existing, but this row is what puts buyers on that path. If
sending fails or hangs with a permission error in the log, that is this, not the new
channel. Needs a debug build to see.

## E. The tap targets that started all this

1. Hero card: tap the amount's **box**, anywhere, not the digits.
   - **Expect:** focus, keyboard up, and the existing value **fully selected** so
     typing replaces it.
2. Press `+` a few times first, *then* tap the box. Select-all must still work.
   This is the regression guard for a real bug caught before shipping: the
   `pointerInput` block had captured a state object that gets rebuilt on every
   amount change, so from the first `+` onwards select-all wrote into a dead state.
   Fixed with `rememberUpdatedState`; one `+` is enough to catch it coming back.
3. Same two steps on the **detail** screen's amount field.
4. Tap the **product image** on the hero card → detail screen opens, keyboard put
   away on the way. The info button must still work too; the image is a second way
   in, not a replacement.
5. Tap an empty part of the page → keyboard goes away. If the Huawei is the device:
   it re-steals focus after a bare `clearFocus`, which the focus sink exists to
   handle, so this one is worth a second look there specifically.
