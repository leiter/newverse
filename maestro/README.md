# Maestro flows (fake mode)

Flows that start the app in fake mode themselves and find everything by kit tags
(`<Component>/<id>[/part]`, see `doc/guides/accessibility.md`). They need no account,
no Firebase and no seller sign-in, and they write nothing anywhere, so they can run
at any time on the two test devices (CLAUDE.md, "Test Devices and Accounts").

| Flow | App | What it walks |
|------|-----|---------------|
| `buy/home.yaml` | buy, iOS simulator | market question, hero, filter chips, search and clear, a grid tile into the hero |
| `buy/order.yaml` | buy, iOS simulator | an amount into the basket, pickup date, up to the order confirmation (not placed) |
| `buy/seller-frame.yaml` | buy, iOS simulator | the seller's rows in the bar (`published` scenario): announcement closed to an icon and back, the message box under it, the choice panel, two links in a menu |
| `buy/home-feed.yaml` | buy, iOS simulator | the home the seller composed (`published` scenario): a note, "Jetzt in Saison", the catalogue; a search narrows the feed to the catalogue |
| `sell/home-editor.yaml` | sell, Android emulator | the home editor (profile → Home screen): a note added, filled in, moved below the catalogue, saved to the fake |
| `sell/stock.yaml` | sell, Android emulator | overview figures, stock filter chips, the intake dialog (cancelled) |

```bash
maestro --device <sim-udid> test maestro/buy/home.yaml
maestro --device emulator-5554 test maestro/sell/stock.yaml
```

Install a current debug build first (`testing.md`). Things learned writing them:

- `launchApp: arguments:` starts fake mode. iOS takes the keys with their dash
  (`"-backend": fake`); Android takes them bare (`backend: fake`), as intent extras.
- A modal dialog hides everything under it from Maestro, the fake-mode label
  included; answer it first (the market question, `KitDialog/market-choice`).
- Wait for the label by its text (`"FAKE · .*"`): it is no resource id on Android.
- A chip's state is `selected` on iOS and `checked` on Android.
- A tab with a count reads "Warenkorb, 1 Artikel"; match it with `.*`.
- Fake mode keeps a put-away announcement in the device's real storage (the
  dismissal store is a platform class). `seller-frame.yaml` only collapses and
  restores, so it repeats; after a long press by hand, remove the
  `dismissed_announcements` key from the app's preferences plist
  (`xcrun simctl get_app_container <udid> com.together.buy data`, then
  `Library/Preferences/com.together.buy.plist`) with the app stopped.
- A swipe over the buyer's hero moves the top bar, not the list (the header hands
  its drags to the bar); don't `scrollUntilVisible` from the screen's centre there.

Flows that need the real backend and the test buyer's password stay in the
gitignored `.claude/maestro/` (`buyer-login.yaml`).
