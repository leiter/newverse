# Terra's allergen data

**Status:** Findings as of 2026-12-18, against `pl_food_2612.xlsx` and
`pl_frisch_2612.xlsx`. The import is implemented; nothing renders it yet, and nothing
has been run on a device.

Selling packaged food rather than loose vegetables makes allergens something a buyer may
reasonably expect to see. The BNN edition of a Terra price list carries none; the `.xlsx`
edition carries fifteen columns of them. This is what is in them and what was built.

## The columns

Columns N to AB, identically in both lists, with a `Hinweise` column at AC:

Gluten, Milch, **Lactose**, Eier, Soja, Erdnüsse, Schalenfrüchte, Sesam, Senf, Sellerie,
Lupinen, Fisch, Krebstiere, Weichtiere, Schwefeldioxid.

Fourteen of those are the substances Annex II of Regulation (EU) 1169/2011 requires to be
declared. **Lactose is Terra's fifteenth and is not one of them** — an intolerance, not
an allergy. It is carried, and marked in `Allergen.LACTOSE` as not an Annex II allergen.

Coverage: 5,240 of 5,395 article rows in the Trockensortiment and 2,183 of 2,464 in the
Frischesortiment declare something.

## `J`, `N`, `S` — and the blank

Terra ships **no legend** for the letters, in the workbook or on the downloads page. `J`
and `N` are plainly ja and nein. `S` had to be inferred, and the inference is strong:

| Allergen | contains (`J`) | traces (`S`) |
|---|---|---|
| Erdnüsse | 68 | **612** |
| Schalenfrüchte | 445 | 1,460 |
| Soja | 440 | 1,213 |
| Sesam | 194 | 1,096 |
| Fisch | 90 | 102 |
| Krebstiere | 8 | 103 |

Peanuts are declared present on 68 articles and flagged `S` on 612. If `S` meant
"contains" the range would be nine-tenths peanut. And the letter clusters on tree nuts
(19 % of rows), soy (15 %) and sesame (14 %) while barely appearing on fish or molluscs
(1 %) — the shape of shared production lines, not of ingredients. So `S` is *Spuren*:
may contain traces. A spot check agrees: of 43 articles whose name says `glutenfrei`, 39
declare gluten `N`, one `S`, and two `J`, which is Terra's data being imperfect rather
than the letters meaning something else.

**This reading is not confirmed in writing by Terra.** It is worth a question to them
before any of it reaches a buyer, and it is recorded on `AllergenDeclaration.TRACES`.

### The blank is the one that matters

Around 500 rows per list carry no allergen data at all, and individual cells are blank
throughout. **A blank is not a statement that the article is free of the allergen.** The
model keeps four states — `CONTAINS`, `TRACES`, `ABSENT`, `UNKNOWN` — and never collapses
unknown into absent. `AllergenProfile.hasData` exists so a screen can stay silent instead
of claiming something.

The `Lactose` column shows why this matters. It reads as 4,964 `N` and 2,895 blank with
no `J` at all, which looks unmaintained until you check the pairs: `Lactose = N` appears
on products literally named `laktosefrei`, and on products with no milk in them. Terra
fills it only where they can assert it, and leaves it blank otherwise. Four states handle
that exactly; two would have published "lactose free" across the whole catalogue.

## What was built

- `Allergen`, `AllergenDeclaration`, `AllergenProfile` in `domain/model/Allergen.kt`. A
  profile is one character per allergen in ordinal order — fifteen bytes on a node every
  signed-in user reads, against some twenty times that for a map of names across nearly
  ten thousand articles. The enum order is the wire format, so entries are appended
  only.
- `TerraAllergenSheet` in `data/parser/` reads the two XML parts of a workbook. Pure
  common code, so it runs and is tested on every platform. It finds the allergen columns
  **by their headings, not by position**, so a column inserted before the band does not
  shift every declaration by one.
- `DocumentPicker.pickSpreadsheet()` unpacks the workbook. `.xlsx` is a zip of XML, so it
  cannot come back as decoded text the way a BNN file does; Android streams it through
  `java.util.zip.ZipInputStream` and keeps only the two wanted entries, because the
  Trockensortiment sheet alone is some 7 MB of XML.
- `AllergenMerge` joins profiles onto a BNN import by article number. Neither edition is
  a superset of the other — BNN has the base unit, the base-price factor and the category
  code; the spreadsheet has allergens — so the BNN stays the import and this supplements
  it. The seller may pick the two files **in either order**: a sheet read first is kept
  and applied when the price list arrives, and one read second is merged into the preview
  already on screen.
- `Article.allergens`, published on the public node. No rules change: `/articles` does
  not whitelist keys.
- A menu entry, "Allergene aus Tabelle ergänzen", beside the existing product import.

A merge of the December lists fills allergens on about 78 % of Trocken and 88 % of
Frische BNN rows. The gap is not a bug: the spreadsheet omits articles the shop is not
shown, and a profile without a price is not a product.

## What is not done

- **Nothing renders them.** The data is imported and stored; no buy-app screen shows it.
  That is the next decision, and it is a presentation question with a legal edge: what to
  show for `UNKNOWN`, and how to word `TRACES` while its meaning is unconfirmed.
- **Nothing has run on a device.** The unzip is exercised in tests by the same
  `ZipInputStream` path, against the real files, but no `.xlsx` has been picked through
  the Storage Access Framework on a phone.
- **iOS cannot read a spreadsheet.** `pickSpreadsheet()` returns an error there; no zip
  reader is in the build for that target. The BNN import is unaffected.
- **The `Hinweise` column is not read.** Its codes — `e`, `V0`/`V1`/`V2`, `v`, `l`, `g`,
  `h`, `P`, `FT`, `K1`–`K3` — look like vegan, vegetarian, lactose- and gluten-free
  markers and handling classes, but Terra ships no legend for them either and guessing at
  a dietary claim is the same mistake as guessing at `S`. Another question for Terra.
- **Allergens are not re-read on a plain BNN re-import.** Re-importing a price list
  without also picking the spreadsheet leaves the stored profiles alone, which is correct
  but means a changed recipe is not picked up until the sheet is picked again.
