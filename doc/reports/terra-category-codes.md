# Terra's category codes

**Status:** Findings as of 2026-12-18, against `pl_food_2612`, `pl_frisch_2612` and
`plf_kw47` (Trockensortiment, Frischesortiment, Obst & Gemüse). The code half is
implemented; the naming half is a worksheet waiting on the seller.

Written while preparing to widen the Sortiment past fruit and vegetables. The question
was narrow: the broad range is roughly 9,800 articles across 450 Terra categories, and
`BnnParser.extractCategory()` guesses a category from words in the product name against
13 produce-centric values. That does not survive wine, shampoo and cat food. Is there a
real category in the data?

## There is: field 16

Every BNN row carries a four-digit product group in field 16. It is Terra's own
taxonomy, and it is the thing to key categories on.

| List | Rows | Distinct codes |
|------|------|----------------|
| `plf_kw47.bnn` (produce) | 344 | 15 |
| `pl_frisch_2612.bnn` | 2,784 | 56 |
| `pl_food_2612.bnn` | 6,679 | 104 |

150 distinct codes in all, and **a code means the same thing in every list**. That was
worth checking, because 22 codes appear in both the Frische and the Trocken list and two
in both produce and Frische, so a list-local numbering would have collided:

- `0312` is root vegetables — `Möhren 5 Kg` in the produce list, `Möhren geschält 1kg`
  in the Frische list's pre-cut range.
- `0241` is eggs and egg products — `TERRA Eier Gr.M/L` and `Vollei pasteurisiert`.

The lists pad the code inconsistently; the produce list writes both `312` and `0312` for
root vegetables, so it is zero-padded on the way in or one group splits in two.

The leading two digits group the codes into something close to the shop's top level:
`01` baked goods, `02` dairy and cheese, `04` sausage, meat and fish, `05` grains,
pulses, nuts and seeds, `06` milled goods, pasta, muesli, `07` spreads and honey, `08`
condiments, oils, preserves, `09` confectionery and snacks, `10` frozen, `11` tea and
coffee, `12` drinks, `13` spirits, `16`/`18` display material. `00` is a mixed bucket.

## The XLSX headings are presentation, not taxonomy

The `.xlsx` edition of each list carries readable German section headings, and the first
hope was that they *were* the taxonomy. They are not: they are how the printed list is
laid out, and Terra lays parts of it out by brand.

The two modern sheets mark their headings by font — **bold 12 pt** for a group, **bold
10 pt** for a sub-group, anything lighter is a note under an article. The produce sheet
uses an older template, where the group sits in column C of a repeated `Art.Nr.` header
row. Both are easy to read.

What comes out is only partly a taxonomy:

- `Bio Company` stands over 446 rows across 57 codes — a customer own-brand range filed
  across every product group, not a category.
- `Altomayo`, `Vivani – Schokoriegel`, `Herzberger-Aufbackware`, `Sojade –
  Joghurtalternative`, `Mosaik`, `Cacao Crudo S.R.L.` are brands at group level.
- `Werbemittel "ECHT BIO"` and `TERRA-Formulare` are leaflets and forms, not products.
- The granularities disagree in both directions. For cheese the group is a flat `Käse`
  over eleven codes and the *sub*-group carries the real distinction (Frischkäse,
  Weichkäse, Schnittkäse, Hartkäse, Pasta Filata). For tea the group is a flat `Tee`
  while the codes split it seven ways, matching the shop's own nav. For frozen goods and
  for yoghurt the code is coarse and the heading is fine.

Voting the dominant heading per code lands about 80 % of Trocken rows and 66 % of
Frische rows on a plausible name — and names the rest after a brand. A wrong category
shown to a buyer is worse than no category, so the vote is not good enough to ship
unattended.

## What was built

`BnnParser` now reads field 16, zero-pads it, and drops anything non-numeric or `0`
(blank on a handful of rows, `0` where no group was assigned). It reaches
`Product.categoryCode` and persists on `SellerArticleData`, which needs no rules change
because `/seller_articles` does not whitelist keys.

**Nothing visible changed.** `Product.category` still holds the name guessed from the
product name, because the buy app's `CategoryChips` filters on its literal value —
`ProductCategory.OBST.displayName` and `GEMUESE.displayName` are hardcoded there, and
writing Terra's finer names into `category` would empty both chips for every newly
imported article. Switching the app over to the code means making that chip row
data-driven first; the Sortiment page already is, via `presentCategories()`.

## What is open: the names

`tmp/Terra/category-codes.tsv` (gitignored, regenerate from the lists) is a worksheet of
all 150 codes with, per code: the section, the row count, which lists it appears in,
Terra's own group and sub-group headings with their vote shares, and four real article
names. The examples settle most of the doubtful rows by inspection — `0806` votes
`Brühen, Bouillon und Fond` at only 34 %, and its examples are `Rinder Knochenbrühe`,
`Hühnerbouillon`, `Vegane Gemüsebrühe`.

Naming 150 rows is the seller's call, not a parsing problem, and it is the input to:

- whether the shop shows ~18 sections or ~120 leaves,
- what `ProductCategory` becomes once it is no longer 13 produce values,
- making `CategoryChips` data-driven.

## Also in the lists, recorded in `plans/TODO.md`

`info_herstellerkuerzel.xlsx` holds 627 manufacturer codes with names, against the ~10
of 52 that `BnnCodeTables` resolves today — the open "Producer names resolve for only
~10 of 52 supplier codes" item.

The modern sheets also carry **15 allergen columns** (Gluten, Milch, Lactose, Eier,
Soja, Erdnüsse, Schalenfrüchte, Sesam, Senf, Sellerie, Lupinen, Fisch, Krebstiere,
Weichtiere, Schwefeldioxid) as `J`/`N`/`S`, plus a `Hinweise` column of property codes.
None of it is in the BNN edition, and none of it is read.
