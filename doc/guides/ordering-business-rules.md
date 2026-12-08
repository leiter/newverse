# Ordering Business Rules

**Status:** current — verified against `shared/src` on 2026-10-24
**Scope:** `OrderDateUtils`, `PickupSlots`, `Market.scheduleConfig`,
`BuyAppViewModelBasket`, `BasketRepository`
**Supersedes:** `archive/draft-order-behavior.md`,
`archive/order_editing_workflow.md`

## Core Rules

### 1. Pickup Schedule
- **Pickup Day:** per market (`Market.dayOfWeek`); Thursday where a seller runs one market
- **Pickup Time:** [To be defined - e.g., 10:00-18:00]
- **Pickup Location:** the market the slot names (`Order.marketId`)

### 2. Order Placement Window

**Decided 2026-10-16: a buyer may order for the next open slot only.** One slot per
eligible market — its next date that is not closed and whose deadline has not passed —
and nothing beyond it. The seller cannot promise a catalogue or a price weeks ahead,
and `OrderedProduct` snapshots both at order time, so a longer horizon makes a promise
the seller has no way to keep. A buyer who misses this week orders next week.

There is no dead window: `calculateNextPickupDate` rolls past the deadline, so from
Wednesday 00:00 the next open slot is already the following week's. Exactly one cycle
is orderable at any moment.

**Implemented** (commit `b35f181`). `PickupSlots.nextPerMarket(markets, closures)`
returns one slot per eligible market and no more; with no market configured it falls
back to `OrderDateUtils.getAvailablePickupDates(count = 1, closures)`.
`availablePickupDates` is still populated alongside `availableSlots`, for the callers
that read dates without a market.

- **Target Pickup:** the next open slot
- **Order Deadline:** Tuesday 23:59 before pickup Thursday
- **Example:**
  - Today: Monday, Nov 11
  - Order deadline: Tuesday, Nov 12 at 23:59
  - Pickup date: Thursday, Nov 14

### 3. Order Modification Rules

#### 3.1 Draft Orders (Not Yet Placed)
- **Status:** `DRAFT` or order doesn't exist in Firebase
- **Behavior:**
  - Can be modified freely
  - Auto-updates pickup date to next Thursday
  - No edit deadline applies
  - Stored only in `BasketRepository` (memory)

#### 3.2 Placed Orders (Confirmed)
- **Status:** `PLACED` / `CONFIRMED`
- **Behavior:**
  - Can be modified until Tuesday 23:59 before pickup
  - Cannot change pickup date
  - After deadline: Read-only
  - Stored in Firebase

#### 3.2.1 Where the edit was made decides whether it is confirmed

A placed, still-editable order is a *standing* order, and an edit to it is written
back in one of two ways depending on which screen it came from:

| Edit made on | What happens | Why |
|--------------|--------------|-----|
| Home screen, product detail | **Written straight to the order.** A snackbar says so. | The buyer dialled an amount and tapped add — they have already said what they want. Sending them to the basket screen to press *Bestellung aktualisieren* asked the same question twice, and when they did not, the order reached the seller without the item. |
| Basket screen (rows, fulfilment, address) | **Keeps the *Bestellung aktualisieren* button.** | This is the screen where a whole order is reviewed at once, and a review ends in a confirmation. |

`BasketScreenState.editedOnBasketScreen` is the flag that records the origin;
`autoSaveStandingOrder()` is the auto-save and `basketScreenUpdateOrder(silent = true)`
the write. There is one writer for both paths — `silent` changes only who is told, not
what is written, so every guard in front of it (the deadline, withdrawn articles, an
impossible delivery) applies equally.

The auto-save stands down, leaving the button as the way to save, when: the basket
screen has an unconfirmed edit of its own waiting (committing would carry it along);
the basket is now empty (that is a cancellation, which is never done on the buyer's
behalf from another screen — `basketScreenRemoveItem` has the deliberate path behind
its own dialog); the deadline has passed; a write is already in flight; or nothing
actually differs from the order as placed.

Tests: `BuyAppViewModelAutoSaveStandingOrderTest`.

#### 3.3 Past Orders
- **Status:** `COMPLETED` / `PAST`
- **Behavior:**
  - Read-only (always)
  - Can be cloned to new order

### 4. Order State Transitions

```
[Empty Basket]
    ↓ (add items)
[Draft Order]
    ↓ (place order)
[Placed Order - Editable]
    ↓ (Tuesday 23:59 passes)
[Placed Order - Locked]
    ↓ (Thursday pickup passes)
[Completed Order]
```

### 5. Date Calculation Logic

#### 5.1 Next Pickup Date (Thursday)
From any given day:
- **Monday → Thursday (this week)** - 3 days away
- **Tuesday → Thursday (this week)** - 2 days away
- **Wednesday → Thursday (this week)** - 1 day away
- **Thursday 00:00-23:59 → Thursday (next week)** - 7 days away
- **Friday → Thursday (next week)** - 6 days away
- **Saturday → Thursday (next week)** - 5 days away
- **Sunday → Thursday (next week)** - 4 days away

**Special Cases:**
- If today is Thursday, pickup is NEXT Thursday (not today)
- If today is after Tuesday 23:59, order is for next week's Thursday

#### 5.2 Edit Deadline (Tuesday 23:59)
For a given Thursday pickup:
- **Deadline:** Tuesday at 23:59:59 (same week as pickup)
- **Example:**
  - Pickup: Thursday, Nov 14
  - Deadline: Tuesday, Nov 12 at 23:59:59

#### 5.3 Order Window Status
Given current time and pickup date, determine:
```kotlin
enum class OrderWindowStatus {
    OPEN,           // Can place or edit order
    DEADLINE_PASSED, // Cannot edit (after Tuesday 23:59)
    PICKUP_PASSED   // Order completed (after Thursday)
}
```

### 6. Business Rules Matrix

| Current Day | Time | Can Place Order? | Can Edit Existing? | Pickup Date |
|-------------|------|------------------|-------------------|-------------|
| Monday | Any | ✅ Yes | ✅ Yes | This Thursday |
| Tuesday | 00:00-23:59 | ✅ Yes | ✅ Yes | This Thursday |
| Tuesday | 23:59:59 | ✅ Yes (last second!) | ✅ Yes (last second!) | This Thursday |
| Wednesday | 00:00 onwards | ❌ No (deadline passed) | ❌ No | Next Thursday* |
| Thursday | Any | ✅ Yes | ❌ No | Next Thursday |
| Friday | Any | ✅ Yes | ❌ No | Next Thursday |
| Saturday | Any | ✅ Yes | ❌ No | Next Thursday |
| Sunday | Any | ✅ Yes | ❌ No | Next Thursday |

*For new orders on Wednesday, pickup is next Thursday (not this Thursday, since deadline passed)

### 7. Edge Cases

#### 7.1 Order Placed on Tuesday at 23:58
- Can place order ✅
- Pickup: This Thursday
- Can edit: For 2 minutes only (until 23:59:59)

#### 7.2 User Edits Order on Tuesday at 23:55
- Starts editing at 23:55 ✅
- Clock hits 00:00 (Wednesday) while editing
- What happens?
  - **Option A:** Allow save (grace period)
  - **Option B:** Reject save with error
  - **Recommended:** Option B (strict enforcement)

#### 7.3 Time Zone Handling

**Superseded 2026-10-16.** The rule below used to read "use the user's device timezone"
and "store the deadline at 23:59:59 in the user's timezone". That is the cause of
manual-test-plan **E2 (S1 critical)**: `pickUpDate` is an instant, and re-deriving a
calendar day from it in a different zone yields a different `yyyyMMdd`, so the
`/orders/{sellerId}/{yyyyMMdd}` path and the `placedOrderIds` key stop agreeing and the
order vanishes from the buyer's list while the seller still sees it.

The decided rule:

- **Pickup day, deadline and date keys are computed in the seller's zone**
  (Europe/Berlin). A market happens at a place, on that place's calendar; a buyer's
  device clock does not move it.
- **Display** may use the device zone — only the arithmetic is pinned.
- Store the pickup date as **midnight of the pickup day in the seller's zone**, and the
  deadline as **23:59:59.999 of the deadline day in the seller's zone**.

**Still not implemented — re-verified 2026-10-20.** Production mixes both, and the
split runs exactly along the arithmetic/display line the rule above draws, only the
wrong way round from what is wanted:

| | Zone | Where |
|---|---|---|
| Deadline and pickup arithmetic | **device** | `OrderDateUtils.kt` — 14 uses of `TimeZone.currentSystemDefault()`, all as default parameters |
| Slot dates | **device** | `PickupSlot.kt:41`, `:83`, `:110` |
| The `yyyyMMdd` order path segment | **device** | `GitLiveOrderRepository.kt:533`, `:881` |
| Basket date display | Berlin | `BasketScreen.kt:1138`, `:1175` |
| Shared date formatting | Berlin | `DateFormattingUtils.kt:16` (default parameter) |

42 non-test uses of `currentSystemDefault()` in all, against three Berlin pins — and
the three pins are the *display* side, which the rule says may stay on the device zone.
The arithmetic, which the rule says must be pinned, is the part that is not. That
inversion is manual-test-plan E1; E2 (S1 critical) is its consequence.

The order path segment is the one to be careful with: it decides *where an order lives*,
so changing how it is derived orphans any order whose key was written in another zone.
Inventory before changing it.

#### 7.4 Order Exists for Next Thursday
- User has order for Nov 14 (Thursday)
- User tries to add items on Nov 10 (Sunday)
- **Behavior:**
  - Load existing order into basket
  - Show "Editing order for Nov 14"
  - Allow modifications (deadline not passed)

#### 7.5 Multiple Orders
**Rule:** Only one order per pickup date per user
- If order exists for Thursday Nov 14 → Edit it
- If no order exists → Create new one
- Cannot create second order for same pickup date

> **The code does not do this — undecided, needs a ruling.**
>
> §7.4 and §7.5 say a second basket for a date that already has an order cannot exist:
> load the order and edit it. The app instead builds a second basket and resolves it at
> checkout with a merge dialog — `BuyAppViewModelBasket.kt:695` (and a second path from
> the order history, `BuyAppViewModelHistory.reuseHistoryOrder`), over the conflicts computed by
> `basketScreenCalculateMergeConflicts`.
>
> It matters now because with one orderable slot (§2) the collision stops being an edge
> case: a buyer's second checkout in a week *always* lands on the order they already
> have, so whichever answer is right becomes the main path.
>
> - **Follow the rule:** route into edit mode, delete both merge paths and the conflict
>   model. Simpler, and it matches what §3.2 already says about a placed order.
> - **Follow the code:** amend §7.4/§7.5 to allow a second basket, and keep merging as
>   a real feature. It is built, tested and listed as implemented in `doc/plans/TODO.md`.
>
> Recommendation: follow the rule — but this is a behaviour change for buyers who use
> merging today, so it is a decision, not a cleanup.

### 8. User Experience Guidelines

#### 8.1 Deadline Warnings
Show warnings as deadline approaches:
- **48 hours before:** "Order editable for 2 more days"
- **24 hours before:** "Order editable until tomorrow 23:59"
- **6 hours before:** "Order closes at 23:59 today"
- **1 hour before:** "⚠️ Last chance to edit! Closes in 1 hour"

#### 8.2 Clear Communication
Always show:
- ✅ "Pickup: Thursday, Nov 14"
- ✅ "Order deadline: Tuesday, Nov 12 at 23:59"
- ✅ "Time remaining: 2 days, 5 hours"

#### 8.3 Error Messages
When deadline passed:
```
"Order cannot be modified"
"The deadline (Tuesday 23:59) has passed"
"Pickup: Thursday, Nov 14"
"Your order is confirmed and cannot be changed"
```

### 9. Implementation Requirements

#### 9.1 Date Utilities Needed
```kotlin
// Calculate next Thursday from any date
fun calculateNextPickupDate(fromDate: Instant = Clock.System.now()): Instant

// Calculate edit deadline (Tuesday 23:59) for a given pickup date
fun calculateEditDeadline(pickupDate: Instant): Instant

// Check if order can be edited
fun canEditOrder(pickupDate: Instant, now: Instant = Clock.System.now()): Boolean

// Get order window status
fun getOrderWindowStatus(pickupDate: Instant, now: Instant = Clock.System.now()): OrderWindowStatus

// Check if order is for current ordering cycle
fun isCurrentOrderingCycle(pickupDate: Instant, now: Instant = Clock.System.now()): Boolean
```

#### 9.2 Order State Tracking
```kotlin
data class Order(
    // ... existing fields
    val status: OrderStatus,
    val placedAt: Long,      // When order was placed
    val pickupDate: Long,    // Thursday date
    val editDeadline: Long   // Tuesday 23:59
)

enum class OrderStatus {
    DRAFT,      // In basket, not saved
    PLACED,     // Saved to Firebase
    LOCKED,     // Deadline passed, read-only
    COMPLETED,  // Pickup date passed
    CANCELLED   // User cancelled
}
```

### 10. Testing Scenarios

#### Scenario 1: Monday → Place Order
- Today: Monday, Nov 11, 10:00
- Expected pickup: Thursday, Nov 14
- Expected deadline: Tuesday, Nov 12, 23:59
- Can edit: Yes

#### Scenario 2: Tuesday 23:58 → Place Order
- Today: Tuesday, Nov 12, 23:58
- Expected pickup: Thursday, Nov 14
- Expected deadline: Tuesday, Nov 12, 23:59 (2 minutes away!)
- Can edit: Yes (for 2 minutes)

#### Scenario 3: Wednesday → Try to Edit
- Today: Wednesday, Nov 13, 00:01
- Existing order: Thursday, Nov 14
- Deadline passed: Tuesday, Nov 12, 23:59
- Can edit: No

#### Scenario 4: Thursday → Place New Order
- Today: Thursday, Nov 14, 15:00
- Expected pickup: Thursday, Nov 21 (next week)
- Expected deadline: Tuesday, Nov 19, 23:59
- Can edit: Yes

#### Scenario 5: Sunday → Edit Existing Order
- Today: Sunday, Nov 10, 20:00
- Existing order: Thursday, Nov 14
- Deadline: Tuesday, Nov 12, 23:59 (48 hours away)
- Can edit: Yes

## Delivery

**Built 2026-10-20.** An order is either collected at a market or delivered to an
address, and it carries which — plus the address — as a **snapshot**.

### Why a snapshot rather than a lookup

The seller cannot read `buyer_profile` at all: its rule is
`".read": "auth != null && $userId === auth.uid"`. So an order that does not carry its
own destination has none, and there is no path by which the seller could find one.

Before this, an order carried `buyerId`, `buyerName` and `buyerEmail` and nothing else.
A delivery order was indistinguishable from a pickup, and since `BuyerProfile.isSelfPickup`
defaults to **false**, every buyer who never touched that toggle was nominally a delivery
customer the seller knew nothing about.

Snapshotting also settles the awkward case. A buyer who moves house, or switches their
preference, must not re-aim an order the seller has already packed for the stall or
loaded onto a van. The order records what was true at the moment of commitment — the
same discipline as `OrderedProduct.price` and `Order.pricingRevision`.

### The choice is per order

`Fulfilment` defaults from the profile (`Fulfilment.fromProfile`) and is changed on the
order, not in the profile: at the checkout confirmation before it is placed, and in the
basket's order card — *Bestellung bearbeiten* — for as long as the order is editable. A buyer may collect this week and want it
brought next, and a one-off delivery somewhere else must not require rewriting their
address — nor should rewriting their address re-aim orders already placed. Choosing for
one order never writes the profile.

Switching to delivery seeds the address from the profile when nothing has been typed,
so the common case is one tap rather than retyping what the app already holds.

### A market that does not deliver

Delivery is a capability of the stall, not a wish of the buyer: `Market.allowsDelivery`.
The seller delivers on the round that goes with a market day, or they do not, and they
set it per market in the market dialog. `true` by default, so every market stored before
the field keeps offering what it offered — and a market whose field never arrives is not
quietly stripped of delivery.

`Fulfilment.forMarket(market, preferred)` is the **one** place the capability and the
preference meet, and the capability wins. This is not a corner case:
`BuyerProfile.isSelfPickup` defaults to `false`, so `fromProfile` reads every untouched
profile as DELIVERY, and a pickup-only market is the common path. Four callers use it —
the slot choke point (`basketScreenApplySlot`), the profile seed at startup, the
fulfilment action, and the write gate — because a second copy of the rule would drift,
and the symptom (a delivery standing against a stall that has no van) reads as a seller
problem long before anyone suspects the seed.

Where the buyer meets it:

- **Slot picker:** a *nur Abholung* line under the stall's name — but only when another
  offered market does deliver. A seller who delivers nowhere would otherwise have the
  words stamped on every date, which says nothing.
- **Switching to a pickup-only slot:** the basket converts to a pickup and says so once.
  Switching back does not silently restore delivery; the buyer chooses it again.
- **Checkout:** the two chips are replaced by the statement *Dieser Markt liefert nicht*.
  A choice that is absent without explanation reads as a bug.
- **Editing a placed order:** the same `FulfilmentChoice` row, one composable shared with
  the confirmation. The stall is the order's own (`BasketScreenState.orderMarketId`),
  because loading an order selects no slot — without it a pickup-only market would offer
  delivery here and the write would be refused by the rules with no reason the buyer
  can read.
- **The write:** `refuseImpossibleDelivery` refuses it, and the rules refuse it again —
  a market can turn pickup-only while a buyer sits in the basket.

A placed delivery order **stands** when its market stops delivering, the same way a
closure does not retract orders already placed: the seller may already have loaded the
van. Only an edit moves it, and the edit goes through `forMarket` like any other change.

### Changing it on an order already placed

Up to the deadline, in the basket's order card. The chips and the address form appear
under *Bestellung bearbeiten*, and a changed fulfilment counts as an unsaved change the
same way a changed quantity does (`BasketScreenState.fulfilmentChanged`, combined into
`hasPendingEdits`): the *Aktualisieren* button appears, and the write re-snapshots
`fulfilment` and `deliveryAddress` onto the stored order.

Needed, not a convenience: `isSelfPickup` defaults to false, so a buyer who never
touched the toggle placed a delivery, and until this existed the only way back to a
pickup was cancelling the order. The pickup *slot* is a separate question and is still
not editable — see **Still open**.

### A delivery with no address cannot be placed

`basketScreenRequestCheckout` refuses it before the confirmation can be accepted. This
is the last line: there is no recovery after the write. `Order.isDeliveryWithoutAddress`
exists for orders that predate the field — the seller's list and detail screen say so in
red rather than showing a blank where an address belongs.

### What the seller sees

- **Order list:** a *Lieferung* badge and the address on the row, so a day's orders can
  be split into what stays on the stall and what travels. Also in the row's merged
  accessibility description, since a badge is invisible to a screen reader.
- **Order detail:** a *Abholung oder Lieferung* section above the items, with the
  address and any note the buyer added.

### A placed order, and a preference changed afterwards

The order keeps its snapshot. The buyer is **told**, by
`notifyProfileFulfilmentDiffersFromOrder`, and pointed at the edit path — which
re-snapshots the order's fulfilment and respects the deadline like any other change.
Past the deadline the message says only that the order stands.

The alternative, propagating to any still-editable order, was rejected: it changes an
order the seller has already seen without the seller acting, and the seller has no
notification channel to learn about it (`doc/design/order-ready-notification-design.md`
is unbuilt).

### Storage

`fulfilment` is written on every order; `deliveryAddress` **only on a delivery** — a
buyer's postal address is not data to scatter into orders it is irrelevant to, which is
the class of finding in `doc/reports/buyer-profile-data-safety.md`. Both validated in
`firebase/database.rules.json` on `orders` and `demo_orders`, where the `fulfilment`
rule also reads `markets/{sellerId}/{marketId}/allowsDelivery` and refuses a delivery
the stall cannot make. An absent `allowsDelivery` reads as *delivers* there too, so the
rule and `Fulfilment.forMarket` agree about a market stored before the field.
**Needs deploying:** `markets` has a closed schema (`"$other": { ".validate": false }`),
so until the rules are live the seller app cannot save a market carrying the new field
at all. Tests in `firebase/tests/market-delivery.test.js`.

### Still open

- The seller cannot filter or group the order list by delivery, only see the badges.
- Nothing tells a buyer whose profile asks for delivery that the stall they usually
  collect at is the only one that delivers; they find out at the slot picker.
- Nothing routes or orders deliveries — no round planning, no sequence.
- **A placed order's pickup slot cannot be changed**, only its fulfilment. The order's
  Firebase path is keyed by `yyyyMMdd`, and `GitLiveOrderRepository.updateOrder` writes
  the new date's path without deleting the old one, so moving a date would leave the
  seller the same order twice. Changing the market also has to reprice and re-check the
  deadline at both ends. Making `updateOrder` a move — write, delete, re-index in one
  multi-path update — is the precondition.
- `CheckoutData.deliveryAddress` remains dead code from an older design;
  `BuyOrderAction.PlaceOrder` is a no-op in both flavors.

## Pickup time

**Moved to checkout 2026-11-05. Extended to deliveries 2026-11-06.** `Order.pickupTime`
— the buyer saying roughly when they want the order — is asked at checkout, carried on
the order, and read by the seller. On a pickup it is when they mean to come; on a
delivery, when they would like it brought round. One field, because it is one question
and the seller reads it the same way; only the wording differs.

### Where it was before

It was `BuyerProfile.defaultPickUpTime`: a **required** profile field. Not a soft
requirement — `MissingProfileData` counted it, the "Profil unvollständig" banner named
it, and `requestAccess()` refused to send an access request without it. A buyer could
not ask a seller to let them order until they had named an hour.

And no screen in `sellMain` read it. It was written into `OrderDto.defaultTime`, a DTO
with no callers; `GitLiveOrderRepository.orderToMap` never wrote it at all. The field
was compulsory for the buyer and invisible to the seller.

### The shape it has now

Exactly the delivery address's, for the same reasons:

| | |
|---|---|
| **Asked** | At the checkout confirmation, and again in the basket while the order is editable — `FulfilmentChoice`, underneath the address rather than instead of it |
| **Defaulted** | From `BuyerProfile.defaultPickUpTime`, which is now *only* a default; the profile field says so where it is edited |
| **Saved back** | On request, `SavePickupTimeToProfile`. Never implicitly: coming early once is not a change of habit. A blank is not written over a stored default |
| **Snapshotted** | On the order. The seller cannot read `buyer_profile`, so a time that lives only there reaches them not at all |
| **Optional** | Blank is a complete answer. The picker has a *Keine Abholzeit angeben* way back, because a field that can be filled but not emptied is not optional |
| **Bounded** | A time that *is* given is between 7:00 and 18:59 — one rule, `ProfileValidation.isTimeInBusinessHours`, shared with the profile field and with the picker's own hour range |
| **Either fulfilment** | Carried on a delivery as well as a pickup. `Order.statedPickupTime` is the one reading of "a time worth showing", and no longer asks which |
| **Not a promise** | A delivery does arrive when the seller's round reaches it — which is why this is a wish, not an appointment. The round is planned by someone who is better off knowing one buyer is out until four |

An edit of it counts as an unsaved change through `BasketScreenState.fulfilmentChanged`
on both fulfilments — that accessor used to count the time only on a pickup, so a buyer
who moved their delivery an hour later found no Save button to press —
the same accessor that carries a fulfilment or address edit past the next basket
emission, and it is always an edit *on the basket screen* — it is asked nowhere else —
so it keeps its confirmation rather than being auto-saved (§3.2.1).

### What the seller sees

- **Order list** (`OrdersScreen`): *"Kommt gegen 14:30 Uhr"* under the pickup date, or
  *"Wunschzeit gegen 16:30 Uhr"* on a delivery, only when the buyer named one. In the
  card's single accessibility description too.
- **Order detail**: a row in the *Abholung oder Lieferung* section, beside the
  fulfilment and the delivery address, labelled *Abholzeit* or *Wunschzeit*.

The wording is picked from `order.isDelivery` at every one of those sites, the same way
the collector's row already picks between *Abholung durch* and *Annahme durch*.

Nothing says "keine Angabe". An absent time is an answer, and a row stating it would
read as data the app failed to collect — which is the reading that made this a required
field in the first place.

### Validation

Blank, or a readable `HH:mm` between 7:00 and 18:59 — **the same rule as the profile
field**, `ProfileValidation.isTimeInBusinessHours`, which is also the range the time
picker's hour wheel offers. A collection promised at 03:00 is not a promise anyone can
keep, and the seller reading a day's list has no way to tell one from a typo.

`refuseUnusablePickupTime` refuses anything else and says why — on a delivery too,
since the rules hold the same range whichever way the order reaches the buyer, and
without the gate the write would be what refuses, far less politely. The rules needed
**no change** for any of this: they never looked at `fulfilment`, so a delivery with a
time was always permitted and simply never written. `database.rules.json` validates the
same range on `orders` and `demo_orders` —
written as `null` rather than `""` when absent, so the empty string is refused there
too. Three places state the range, which is one too many: when a market gains its own
opening hours, `isTimeInBusinessHours` is the one that has to learn them, and the
picker and the rules follow. Tests: `firebase/tests/order-pickup-time.test.js`,
`BuyAppViewModelPickupTimeTest`.

### Still open

- `DemoOrderDto` carries `pickupTime` but still carries neither `fulfilment` nor
  `deliveryAddress`, so a **local** demo order loses its fulfilment across the local
  round trip. Pre-existing, and unrelated to the time.
- `Order.getFormattedPickupDateAndTime()` renders a time of day out of the pickup
  *timestamp*, which is not a time anyone stated. The seller's card and detail still
  show it, now with the buyer's real time beneath. Worth collapsing into one line.
- Three copies of the 7:00–18:59 range: `ProfileValidation`, the picker's hour wheel,
  and the database rules' regex. A per-market opening time would have to reconcile them.

## Who takes receipt, and on what number

**Built 2026-11-05.** `Order.pickupName` and `Order.pickupPhone`: who is collecting
this order — or taking it in at the door — and a number to reach them on.

### What each one fixes

**The name.** The person who places an order routinely is not the person who turns up:
a flatmate, a partner, somebody sent round on the way home. The seller's card was
titled with the account holder's name and said nothing else, so the only way to tell
them otherwise was to write it into the free-text order message and hope it was read.

**The number.** `BuyerProfile.telephoneNumber` has been collected on the profile page
for as long as there has been one, and `GitLiveOrderRepository.orderToMap` never wrote
it: `OrderDetailScreen` carried a phone row that **could not fill**. Collected and
delivered nowhere, exactly like the pickup time. Asked per order it is also
*withdrawable* per order, which a profile field is not — and it is written only when
non-blank, so it does not scatter into orders with no use for it
(`doc/reports/buyer-profile-data-safety.md`).

### The shape

| | |
|---|---|
| **Asked** | `PickupContactFields`, in the checkout confirmation and again in the basket while the order is editable — below the pickup-or-delivery choice, since those are facts about the order and these about the handover |
| **Both fulfilments** | Unlike the address and the time, which are exclusive by construction: somebody takes receipt at a stall or at a door either way. Only the wording changes (*Abholung durch* / *Annahme durch*) |
| **Pre-filled** | Name from `displayName`, number from `telephoneNumber` |
| **Saved back** | The **number** only, on request (`SavePickupPhoneToProfile`). The name deliberately has no such offer: a flatmate's name is not the buyer's name |
| **Optional** | A blank number is an answer. A name left as pre-filled means "me" |
| **Written when it says something** | `Order.statedPickupName` ignores a name matching the buyer's own, `statedPickupPhone` a blank number, and `orderToMap` writes `null` for both — so the seller's screens have nothing to suppress |

An edit of either counts as an unsaved change through
`BasketScreenState.contactChanged`, kept apart from `fulfilmentChanged` because it
applies to a delivery too, and from `hasChanges` because that is recomputed from the
basket items on every emission and would drop it. `hasPendingEdits` is now the union of
all three, and the standing-order auto-save stands down on all three alike.

One asymmetry had to be handled explicitly: the order stores **no** name when the buyer
collects it themselves, while the field shows their name. So loading an order seeds the
field — and its baseline — with `pickupName.ifBlank { buyerProfile.displayName }`, and a
successful update writes the same resolved value into both. Setting only the baseline
left the two disagreeing and the card offering to save an order it had just saved;
two auto-save tests caught it.

### What the seller sees

- **Order list**: *"Abholung durch Jonas Weber"* in bold under the pickup date — bold
  because it is the line that contradicts the name at the top of the card, and it is
  read while handing a box over. The number joins the card's accessibility description.
- **Order detail**: a *Abholung durch* row in the customer section, and the phone row
  that finally fills. It falls back to `buyerProfile.telephoneNumber` for an order
  written by some other path that does carry a profile. **The row dials**: the number
  is put through `ContactChannel.PHONE.normalize` — digits and a leading `+` — and
  opened with that channel's own `tel:` scheme, so the forgiving field the buyer typed
  into (`030 / 12 34`) still produces a URI. Nothing dialable left means a plain text
  row rather than a tap that opens an empty dialler.

### Validation

The name is bounded at 100 characters and otherwise unchecked — it is a person's name,
and the app is in no position to say what one looks like. The number is characters
only, `ProfileValidation.hasValidPhoneChars` (digits and `+ ( ) / - .`), at most 30:
there is no shape a phone number has to take, and a rule insisting on one refuses real
numbers written the way their owners write them. `refuseUnusablePickupContact` says
which field and why; `database.rules.json` validates both on `orders` and
`demo_orders`, refusing the empty string in each since absent is written as `null`.
Tests: `firebase/tests/order-pickup-time.test.js`,
`BuyAppViewModelPickupContactTest`.

### Still open

- The order *list* does not dial, only the detail screen. The card is a navigation
  target, and a second tappable thing inside it competes with opening the order.
- A name on the order is unverified, and deliberately: the seller decides at the stall
  whether the person in front of them is the one named. Worth saying out loud because
  it is the kind of field an identity check gets bolted onto later.

## Order Editing

An editable order is loaded into the basket at startup, so editing an order and
building a new one are the same screen and the same repository.

```
Startup → auth → buyer profile → placedOrderIds
        → load most recent editable order
        → BasketRepository.loadOrderItems(items, orderId, orderDate)

Buyer changes quantities → BasketRepository.addItem/updateQuantity/removeItem
        → observeBasket() StateFlow emits → badge and totals update

BasketScreen compares current vs. original items
        → hasChanges → "Bestellung aktualisieren" enabled
        → deadline re-checked → OrderRepository.updateOrder()
```

`BasketRepository` is the single source of truth for basket contents, whether they
came from an order or from browsing:

```kotlin
fun observeBasket(): StateFlow<List<OrderedProduct>>
suspend fun addItem(item: OrderedProduct)
suspend fun updateQuantity(productId: String, newQuantity: Double)
suspend fun removeItem(productId: String)
suspend fun clearBasket()
suspend fun loadOrderItems(items: List<OrderedProduct>, orderId: String, orderDate: String)
fun getLoadedOrderInfo(): Pair<String, String>?       // orderId to orderDate, or null
fun hasDraftBasket(): Boolean
suspend fun loadFromProfile(draftBasket: DraftBasket)
fun toDraftBasket(selectedPickupDate: String? = null, selectedMarketId: String = ""): DraftBasket
```

The draft basket round-trips through the buyer profile (`loadFromProfile` /
`toDraftBasket`), carrying the selected market as well as the date — so a basket
abandoned on one device reappears on the next with its pickup choice intact.

**Change detection** compares the live basket against the items the order was loaded
with: a differing size, a missing product, or a changed `amountCount` all count as a
change. **The deadline is re-validated at submit time**, not only when the button is
drawn, because the basket can sit open across the deadline.

Where the buyer is collecting is resolved basket-first: `contextualMarketId` reads
`basketScreen.selectedMarketId` before falling back to the profile default
(commit `8d04158`). `BuyerProfile.defaultMarket` currently has no UI write path — it
is read-only in the app as it stands.

### From the order history

A history row has two targets, because reusing an order and reading one are different
things:

- **Tapping the row** opens `buy/order/{orderId}` — the order as placed, read-only:
  items with the price actually charged and its breakdown, pickup day, fulfilment,
  who is collecting, the buyer's message. This is what the row always announced
  (`a11y_open_order_details`) and until December 2026 did not do.
- **The button on the row** reuses the order (`BuyProfileAction.ReuseHistoryOrder`,
  `BuyAppViewModelHistory.reuseHistoryOrder`), and reads *Bestellung ändern* or
  *Erneut bestellen* depending on which side of its pickup day the order sits. The
  same button sits inline at the foot of the detail screen.

Reuse replaces the basket either way, so a draft in it is a question:

| Order's pickup | Basket | What happens |
|---|---|---|
| ahead, before the deadline | already holds this order | straight to the basket; nothing is asked or cleared |
| ahead, before the deadline | empty | items loaded over the basket, on to the basket screen |
| ahead, before the deadline | holds a draft | `draftOverwriteOrder` — overwrite, or keep the draft |
| ahead, past the deadline | either | no button; the badge says it is settled and an update would be refused |
| behind us | empty | reorder |
| behind us | holds a draft | the reorder merge dialog, unchanged |

The first row is the common case, not an edge: startup loads the most recent editable
order into the basket, so a buyer with one order open *is* looking at it. Clearing
there would forget the loaded order id and the edit would return as a second order for
the same day.

When an order *is* loaded over the basket, the basket's identity goes with its
contents: `orderId`, `orderDate`, `pickupDate`, `createdDate` and `originalOrderItems`
are cleared, and `selectedPickupDate`/`selectedMarketId` are set to the loaded order's
own slot. The basket is a draft again, and checkout reconciles it against whatever
already stands for that day. Leaving the old identity in place pointed every write at
the *previous* order — `basketScreenUpdateOrder` writes `basketScreen.items` to
`basketScreen.orderId`, and `autoSaveStandingOrder` makes that write with no
confirmation as soon as the buyer adds anything from the home screen, so one order's
articles could be saved onto another's. Only reachable with two live orders at once,
which needs two markets.

Merging is offered on a reorder and not on an edit, on purpose: an edit has to stay
the order the seller is holding plus the buyer's changes, not that order with an
unrelated draft folded into it. The edit path used to call `clearBasket()` with no
question at all, on a single tap of the row. Tests:
`BuyAppViewModelHistoryReuseTest`.

Cancelling an order is still only on the basket screen; the detail screen does not
offer it yet.

## Document history

Rules dated 2025-11-12 originally; rewritten for per-market scheduling and the
single-slot decision in October 2026. The old "3 days before pickup" and
"tomorrow as pickup" implementations, and the 9-day development offset, are all
gone — if you find one, it is a bug, not a baseline.
