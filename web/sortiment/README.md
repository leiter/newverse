# The Sortiment page

A public, read-only shop window: a cut-down resemblance of the buy app's overview
screen, as four static files. Design and the decisions behind it:
`doc/design/catalogue-on-cutthecrap-subdomain.md`.

> **Status: local only, on purpose.** Nothing here is deployed, no vhost exists, no
> DNS name points anywhere, and the server repo at
> `/home/mandroid/Musik/git_2025/server/cut.the.crap/` has not been touched. The page
> carries an orange "Vorschau" banner that says so. Read [Before it goes
> public](#before-it-goes-public) before removing that banner.

## Look at it

```bash
./gradlew :shared:testSellDebugUnitTest --tests '*SortimentCatalogTest' --rerun   # writes catalog.json
web/sortiment/serve.sh                                                    # http://localhost:8099
```

`file://` will not work: `app.js` fetches `catalog.json`, which a `file://` origin
refuses as cross-origin. Hence the one-line server.

**`--rerun` is not optional.** The dumps the generator reads are not declared Gradle
inputs, so without it Gradle finds the test task up to date, skips it, and leaves
whatever `catalog.json` was there before — which looks exactly like a generator that
ran and produced the wrong answer. The flag reruns that task alone; `--rerun-tasks`
would rebuild the world.

With no exported data present it builds the page from the committed fixtures in
`sample/` — invented articles and two invented markets, one of them carrying price
conditions so the market picker has something to show. That is what makes the page
buildable on a clean checkout with no credentials.

## With real data

```bash
firebase database:get /articles/<sellerId> --project prod > tmp/prod-articles.json
firebase database:get /markets/<sellerId>  --project prod > tmp/prod-markets.json
./gradlew :shared:testSellDebugUnitTest --tests '*SortimentCatalogTest' --rerun
```

Those two paths are the defaults; override with `-Dsortiment.articles=…`,
`-Dsortiment.markets=…`, `-Dsortiment.seller=…` (forwarded to the test JVM by the
`testOptions` block in `shared/build.gradle.kts` — Gradle does not pass its own `-D`
properties through, so without that forwarding the override would silently do
nothing). Use `--project dev` for the dev
database. The seller id is read from the dump when it is keyed by one seller, and is
never defaulted to a hardcoded production id — that is the trap `DEFAULT_SELLER_ID`
fell into on 2026-10-08, when a dev id in a release build showed an empty catalogue.

The export uses admin credentials through the Firebase CLI, so the page's existence
needs no security-rule change: `/articles` stays at `.read: auth != null` and nothing
public-facing ever touches the database.

## Check the photographs before publishing

```bash
./gradlew :shared:testSellDebugUnitTest --tests '*SortimentCatalogTest' --rerun \
    -Dsortiment.checkImages=true
```

Off by default, because a unit test that reaches the network is one that fails on a
train. It only reports; it never fails the build.

`Article.imageUrl` is a Firebase Storage download URL with a token in it. The object
can be deleted or the token rotated long after the article row last changed, so
**nothing in the database knows the picture has gone** — the row still looks complete.
The first production run found **five of thirty returning 403**: Braeburn Apfel,
Charneaux, Goldmarie Kartoffel, Havelländer Sauerkraut, Karelia Kartoffel. The page
falls back to the placeholder for those, and so does the buy app, which is the louder
half of the finding: buyers see the same gap today. Fixing it means re-uploading the
photo in the seller app; nothing on this page can repair it.

## Finding things on the page

A search box, category chips and a sort order, plus a dialog for one article. All of
it is filtering a list the generator already wrote: **no request leaves the page** and
nothing is recomputed, least of all a price.

Everything the visitor chooses is in the URL, because a shop window is something people
send each other:

| | |
|---|---|
| `?q=kartoffeln` | the search box |
| `?kategorie=Obst` | the selected chip (`Weiteres` is the bucket for an article with no category) |
| `?sortierung=name` \| `preis-auf` \| `preis-ab` | sort order, within each category |
| `?markt=<marketId>` | which market's prices; beats the remembered choice |
| `#artikel-<id>` | opens that article, large |

Written with `replaceState` while typing, so six letters do not leave six entries in the
history. The article fragment is the exception and is a real entry, so **Back closes the
dialog**.

**What the search matches, and what it deliberately does not.** The app
(`Article.matchesQuery`) searches the product name, the category and `searchTerms`. This
page searches the name, the category and `detailInfo` — everything the visitor can
already read on the card, and nothing else. `searchTerms` is a public field but it is
not published here, so the shopper synonyms the seller typed ("Porree" for Lauch,
"Pastinaken", "Kopfsalat") find the article in the app and find nothing on the page.
That is a decision about what belongs in a `view-source:`, and
`thePageSearchesTheVisibleTextOnly` is where it is written down.

Umlauts fold both ways: "Kräuter", "kraeuter" and "krauter" all find the same article.
The fold table lives in the generator and is **shipped in `catalog.json`** as `fold`;
`app.js` applies it to what the visitor types. One table, not two.

## Printing it

`Strg`/`⌘` + `P` gives the stall a price list: no banner, no bars, no controls, no
photographs — just the market, the date the data was taken, one article per line with
its price, then the VAT sentence and the Impressum. A filtered list prints what is on
screen, so "Kartoffeln, sortiert nach Preis" prints as exactly that.

## What the live data looks like

First run against the production dump, 2026-12-07: **30 articles on sale out of 99**,
and **one** market — the seller's three markets include two deactivated ones, and
deactivated markets are dropped, not listed. So on real data there is no picker: the
single market's name is written out instead, and the dropdown stays hidden.

That active market carries **no price conditions**, so every published price is the
base price. The per-market pricing path is therefore exercised by the sample fixtures
and by `every published price is the real resolved price`, not by production data —
worth knowing before assuming the market picker has been seen working on the real
catalogue.

One consequence of matching the app exactly: the **BIO badge almost never fires**.
`ModernProductCard` derives it from the product *name*, and this catalogue puts the
certification in `detailInfo` instead ("EG-Bio Spanien", "Waldpferdehof Demeter"). The
page is right to agree with the app, but on this data the badge is close to dead
weight — if it should fire on `detailInfo` too, that is a change to the app's rule
first and to the generator second, never to the page alone.

## The files

| File | What it is |
|---|---|
| `index.html` | The page. No framework, no web font, no CDN, no analytics. |
| `styles.css` | The Bodenschätze palette, taken from the app's `Color.kt`. Light and the Nachterde dark scheme. |
| `app.js` | fetch, search, filter, sort, group by category, swap market, render, one article large. **No arithmetic.** |
| `catalog.json` | Generated. Everything the page knows. |
| `sample/` | Fixtures, so the page builds with no live data. |
| `serve.sh` | `python3 -m http.server`, bound to localhost. |

The generator is `shared/src/testSell/.../web/SortimentCatalogTest.kt`, a test only
because that is the cheapest way to run the app's own code against real data — the
same arrangement as `WinterCatalogJsonTest`.

## Why the prices are computed in Kotlin

Each article arrives with its price **already resolved per market** by the real
`resolvePrice`, and switching market on the page is a lookup by market id. The page
contains no price logic at all.

This is the one load-bearing decision here. `resolvePrice` has four edges that exist
on purpose — narrowest scope wins per cause, factors are taken against the base and
never compounded, every component is rounded to cents and the gross is their *sum*,
never below zero — and a JavaScript re-implementation would get one of them wrong
eventually and quote a number the app never charged. If you ever want to multiply or
round a price in `app.js`, that is the signal to go back to the generator.

Running it on the JVM as a unit test, rather than from a `jvm()` target in `shared`,
is the other half of the same thrift: a new target would mean JVM actuals for the two
dozen `expect` declarations in `commonMain`, which is precisely the cost the design
doc charges against resurrecting the dead `js(IR)` web target. A test source set
already has all of `commonMain` on its classpath.

## What is deliberately not on the page

- **`scarcity`** — dropped at export, not at render. In the app the band tells a buyer
  to hurry; on an open page it broadcasts the stall's stock position to anyone who
  looks. A field that never leaves the database cannot leak from a cache, a
  `view-source:`, or somebody's saved copy of `catalog.json`. A test asserts the
  document contains neither the field nor any of its values.
- **Seller-side fields** — purchase price, markup, supplier, sourcing. Not a question:
  they live in `/seller_articles`, which the generator never reads.
- **Unavailable articles** — absent from the document, not hidden with CSS.
- **Per-100 g quoting** — `priceDisplayFor` lives on the unmerged `price-per-100g`
  branch, which is held back by decision. Prices are quoted per the article's own
  unit, which is what the app shows today.
- **Login, basket, ordering, messaging** — the app's job. The page links to the stores.

## Before it goes public

The moment this is served from a hostname rather than localhost, a price on it stops
being a number shown to an account holder and becomes an offer to the public. Three
things then apply (§7.2 of the design doc). **Two are now done; one is the gate.**

1. **Grundpreis — still open, and the only remaining blocker.** A unit price per kg or
   litre beside the selling price. This is what makes the `price-per-100g` branch
   load-bearing rather than cosmetic, including its open question about PAngV's real
   test being the customary sale quantity rather than a price threshold. Until that
   branch lands and `priceDisplayFor` is called in the generator, this page does not
   go public.
2. ~~A sentence about VAT.~~ **Done 2026-12-07.** `VAT_SENTENCE` in the generator,
   rendered in the footer. Note what it is: a **claim about the business**, confirmed
   as the ordinary-VAT case on 2026-12-07. A seller registered as a Kleinunternehmer
   under §19 UStG needs the opposite sentence, and printing this one instead would be
   the violation rather than a harmless default. `vatSentenceIsTrueOfTheData` fails the
   build if any published article carries no rate, so the sentence cannot end up
   standing beside a price it is untrue of.
3. ~~A reachable Impressum.~~ **Done 2026-12-07.** Written out in the footer, read by
   the generator from the app's own `strings.xml` (`about_impressum_*`, `about_email`)
   rather than copied, so the About screen and the page cannot drift apart. The
   generator refuses a missing key and a test refuses a blank one: all of it or none
   of it, because a half-filled Impressum is the one that causes trouble.

Two further things that are decisions rather than obligations:

- Publishing the shelf **changes the demand trial** running on production since
  2026-11-15. Whoever reads that trial's numbers needs to know the page went live and
  when (§7.3).
- Per-market price differences become **publicly comparable**, including each
  condition's note in the seller's own words. Inside the app a buyer sees one market;
  here they see the spread (§5).

One more thing to check in that same change: the **`og:` tags** in `index.html`. A link
preview has to be absolute — a scraper does not run JavaScript — so they already name
`https://bodenschaetze.cutthecrap.link/`, which does not resolve. Until it does, a
shared link previews as nothing; after it does, `og:url` and `og:image` are the two
lines to verify first.

Both store links are complete. The App Store id was missing from this repo until
2026-12-07, when it was read from **Apple's public lookup API**
(`itunes.apple.com/lookup?bundleId=com.together.buy`) rather than typed from memory:
**6757431931**, `Bodenschätze` 1.0.3, published 2026-11-25. The href deliberately
leaves the name slug out — `apps.apple.com/de/app/id<number>` redirects to whatever the
app is currently called, so renaming it in App Store Connect cannot break the link.
Only the **buy** app is published; `com.together.sell` returns no result, which is
right: the page is a shop window for buyers.

When it is deployed, §3 of the design doc has the server side: two vhosts copied from
`doc/apache2-jukestar.conf`, the dev host behind the basic-auth snippet pattern of
`doc/apache2-joerg-auth.conf`, and `NEWVERSE_WEB_SRC` / `DEPLOY_NEWVERSE_WEB` added to
`deploy.sh` behind the existing two-pass config guard.
