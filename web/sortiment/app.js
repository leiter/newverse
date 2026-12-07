"use strict";

/*
 * The whole of the page's behaviour.
 *
 * Deliberately small, and deliberately free of arithmetic: every price in
 * catalog.json was already resolved per market by the app's own resolvePrice, on the
 * JVM, in SortimentCatalogTest. Switching market here is a lookup by market id and
 * nothing else.
 *
 * If you ever find yourself wanting to multiply, add or round a price in this file,
 * that is the signal to go back to the generator -- see §2.1 of
 * doc/design/catalogue-on-cutthecrap-subdomain.md for the four rules a second
 * implementation would get wrong.
 *
 * The same thrift applies to the other rules the generator could have kept: the
 * category order, the search haystack, the umlaut fold table and the market's
 * weekday number all arrive in the document rather than being rebuilt here.
 */

const WEEKDAYS = [
  "Montag", "Dienstag", "Mittwoch", "Donnerstag", "Freitag", "Samstag", "Sonntag",
];

/** The market the visitor last looked at, so a reload does not reset the choice. */
const STORAGE_KEY = "sortiment.market";

/** The app's drawable, copied into this folder. See placeholder(). */
const PLACEHOLDER = "place_holder_landscape.png";

/**
 * The bucket for an article whose `category` is blank.
 *
 * Hand-maintained articles really do arrive without one -- see matchesCategory in
 * ArticleSearch.kt -- and a shop window that silently drops a row it cannot file is
 * worse than one with a "Weiteres" heading. The label doubles as the value in the URL,
 * so there is no third spelling of it anywhere.
 */
const UNCATEGORISED = "Weiteres";

const DEFAULT_SORT = "name";

let catalogue = null;

/** Everything the URL can say, and the only state the page keeps. */
const view = { q: "", category: "", sort: DEFAULT_SORT, marketId: "" };

async function start() {
  hidePlaceholderStoreLinks();
  try {
    // Cache-busted on purpose: a refreshed catalogue has to reach a returning
    // visitor, and the document is small enough that this costs nothing.
    const response = await fetch("catalog.json", { cache: "no-store" });
    if (!response.ok) throw new Error("HTTP " + response.status);
    catalogue = await response.json();
  } catch (error) {
    document.getElementById("catalogue").innerHTML =
      '<p class="empty">Das Sortiment konnte nicht geladen werden.</p>';
    console.error("catalog.json", error);
    return;
  }

  readUrl();
  buildMarketPicker();
  buildChips();
  buildSearch();
  buildSort();
  renderAsOf();
  renderVat();
  renderImpressum();
  render();

  window.addEventListener("hashchange", syncDetailWithHash);
  // Escape and the close button both end up here. Dropping the fragment with
  // replaceState rather than history.back() keeps a directly pasted link from
  // navigating off the site when the visitor closes what they came to look at.
  // A click on the backdrop lands on the dialog element itself; a click on anything
  // inside it does not.
  document.getElementById("detail").addEventListener("click", (event) => {
    if (event.target === event.currentTarget) event.currentTarget.close();
  });
  document.getElementById("detail").addEventListener("close", () => {
    if (location.hash.startsWith("#artikel-")) {
      history.replaceState(null, "", location.pathname + location.search);
    }
  });
  syncDetailWithHash();
}

/* --- the URL is the state --------------------------------------------------- */

/*
 * Why the URL and not a variable: a shop window is something people send each other.
 * A link to "Kartoffeln, sortiert nach Preis" or to one article has to survive being
 * pasted into a message, and a reload has to land where the visitor was. German
 * parameter names because the page is German; the market id is the only opaque one.
 */

function readUrl() {
  const params = new URLSearchParams(location.search);
  view.q = params.get("q") || "";
  view.category = params.get("kategorie") || "";
  view.sort = ["name", "preis-auf", "preis-ab"].includes(params.get("sortierung"))
    ? params.get("sortierung")
    : DEFAULT_SORT;
  // The URL beats the remembered market: a link somebody sent means the market in
  // the link, not the one this browser last looked at.
  view.marketId = params.get("markt") || safeRead(STORAGE_KEY) || "";
}

/**
 * The address bar, rewritten to match the view.
 *
 * `replaceState`, not `pushState`: typing six letters into the search box must not
 * put six entries in the history and turn the Back button into a backspace key. The
 * article fragment is the exception and is handled separately -- there Back closing
 * the dialog is exactly what is wanted.
 */
function writeUrl() {
  const params = new URLSearchParams();
  if (view.q) params.set("q", view.q);
  if (view.category) params.set("kategorie", view.category);
  if (view.sort !== DEFAULT_SORT) params.set("sortierung", view.sort);
  if (view.marketId && (catalogue.markets || []).length > 1) params.set("markt", view.marketId);

  const query = params.toString();
  history.replaceState(null, "", location.pathname + (query ? "?" + query : "") + location.hash);
}

/* --- markets ------------------------------------------------------------- */

function buildMarketPicker() {
  const markets = catalogue.markets || [];
  const section = document.getElementById("market-section");

  // No market at all: nothing to say, so no furniture saying it.
  if (markets.length === 0) {
    section.hidden = true;
    return;
  }

  if (!markets.some((m) => m.id === view.marketId)) view.marketId = markets[0].id;

  // Exactly one: the name is written out and the dropdown stays hidden. An empty
  // <select> with a single invisible option reads as a broken control, which is
  // what the seller's live data produced -- two of their three markets are
  // deactivated, so only one survives the active filter.
  if (markets.length === 1) {
    const single = document.getElementById("market-single");
    single.textContent = markets[0].name;
    single.hidden = false;
    document.getElementById("market-label").htmlFor = "";
  } else {
    const select = document.getElementById("market");
    for (const market of markets) {
      const option = document.createElement("option");
      option.value = market.id;
      option.textContent = market.name;
      select.appendChild(option);
    }
    select.value = view.marketId;
    select.addEventListener("change", () => {
      view.marketId = select.value;
      safeWrite(STORAGE_KEY, select.value);
      writeUrl();
      describeMarket(selectedMarket());
      render();
      renderDetail();
    });
    select.hidden = false;
    renderMarketList(markets);
  }

  section.hidden = false;
  describeMarket(selectedMarket());
}

function selectedMarket() {
  const markets = catalogue.markets || [];
  if (markets.length === 0) return null;
  return markets.find((m) => m.id === view.marketId) || markets[0];
}

function describeMarket(market) {
  const line = document.getElementById("market-when");
  const next = document.getElementById("market-next");
  line.innerHTML = "";
  next.textContent = "";
  if (!market) return;

  const when = [market.dayOfWeek, hours(market)].filter(Boolean).join(", ");
  if (when) {
    const strong = document.createElement("strong");
    strong.textContent = when;
    line.appendChild(strong);
  }
  if (market.address) {
    if (when) line.appendChild(document.createTextNode(" · "));
    line.appendChild(mapLink(market));
  }

  const day = nextMarketDay(market);
  if (day) next.textContent = "Nächster Markttag: " + day;
}

function hours(market) {
  if (!market.begin || !market.end) return "";
  return market.begin + "–" + market.end + " Uhr";
}

/**
 * When the stall is next open, in words.
 *
 * A date calculation, not a price one: `dayIndex` arrives in the document (Monday =
 * 0, as `Market.dayIndex` has it) precisely so this does not have to parse the German
 * weekday back out of `dayOfWeek` with a second table of weekday names.
 *
 * Today counts as the next market day, including after closing time. The page does
 * not know whether the stall has packed up, and "nächster Markttag: Freitag in einer
 * Woche" on a Friday afternoon would be a confident wrong answer; the opening hours
 * are on the line above for whoever needs to judge it.
 */
function nextMarketDay(market) {
  if (typeof market.dayIndex !== "number" || market.dayIndex < 0 || market.dayIndex > 6) {
    return "";
  }
  const today = new Date();
  // JavaScript counts Sunday as 0; the app counts Monday as 0.
  const todayIndex = (today.getDay() + 6) % 7;
  const ahead = (market.dayIndex - todayIndex + 7) % 7;
  const day = new Date(today.getFullYear(), today.getMonth(), today.getDate() + ahead);
  const formatted = day.toLocaleDateString("de-DE", { day: "numeric", month: "long" });
  return (ahead === 0 ? "heute, " : "") + WEEKDAYS[market.dayIndex] + ", " + formatted;
}

/**
 * A link to the stall on a map.
 *
 * OpenStreetMap rather than Google Maps, so that looking up where the stall is does
 * not hand a third party a visit to this page; the rest of the page makes no network
 * request at all beyond the product photographs.
 */
function mapLink(market) {
  const link = document.createElement("a");
  link.className = "map-link";
  link.href = "https://www.openstreetmap.org/search?query=" + encodeURIComponent(market.address);
  link.rel = "noopener noreferrer";
  link.target = "_blank";
  link.textContent = market.address;
  return link;
}

/** Every market, for somebody deciding where to go rather than what to buy. */
function renderMarketList(markets) {
  const host = document.getElementById("market-list");
  host.innerHTML = "";
  for (const market of markets) {
    const row = document.createElement("li");
    const name = document.createElement("strong");
    name.textContent = market.name;
    row.appendChild(name);
    const when = [market.dayOfWeek, hours(market)].filter(Boolean).join(", ");
    if (when) row.appendChild(document.createTextNode(" · " + when));
    if (market.address) {
      row.appendChild(document.createTextNode(" · "));
      row.appendChild(mapLink(market));
    }
    host.appendChild(row);
  }
  host.hidden = markets.length < 2;
}

/* --- searching, filtering, sorting --------------------------------------- */

/**
 * What the visitor typed, folded the way the haystack was folded.
 *
 * The table comes from the document (`fold` in catalog.json, `FOLD` in the
 * generator), so there is one list of umlaut spellings in this project and not two.
 * The haystack carries both "kraeuter" and "krauter"; folding the needle with this
 * table alone is enough to reach either.
 */
function normalise(text) {
  let out = (text || "").trim().toLowerCase();
  const fold = (catalogue && catalogue.fold) || {};
  for (const from of Object.keys(fold)) out = out.split(from).join(fold[from]);
  return out;
}

/**
 * The articles on screen, in order.
 *
 * Same shape as the app's `filteredArticles`: a chain where each stage only ever
 * removes, so the result cannot depend on which control the visitor touched last.
 * The sort is the page's own addition -- the app has none.
 */
function visibleArticles() {
  const needle = normalise(view.q);
  const market = selectedMarket();

  let articles = (catalogue.articles || []).filter(
    (article) => !needle || (article.search || "").includes(needle)
  );
  if (view.category) {
    articles = articles.filter((article) => categoryOf(article) === view.category);
  }

  const byName = (a, b) => a.name.localeCompare(b.name, "de");
  // Comparing two numbers the generator already computed. Nothing is derived here:
  // the moment this function needs to know how a price is made up, it is in the
  // wrong file.
  const byPrice = (a, b) =>
    priceFor(a, market).gross - priceFor(b, market).gross || byName(a, b);
  // Only the price is reversed. Two articles at the same price stay A-Z either way,
  // because a tie is not part of what "teuerste zuerst" asked for.
  const byPriceDescending = (a, b) =>
    priceFor(b, market).gross - priceFor(a, market).gross || byName(a, b);

  return articles.slice().sort(
    view.sort === "preis-auf" ? byPrice
      : view.sort === "preis-ab" ? byPriceDescending
        : byName
  );
}

function categoryOf(article) {
  return article.category || UNCATEGORISED;
}

/** The categories the document declares, plus the bucket for the ones it does not. */
function allCategories() {
  const declared = (catalogue.categories || []).slice();
  if ((catalogue.articles || []).some((article) => !article.category)) {
    declared.push(UNCATEGORISED);
  }
  return declared;
}

function buildSearch() {
  const field = document.getElementById("search");
  const clear = document.getElementById("search-clear");
  // Controls for an empty shelf are furniture with nothing to do.
  document.getElementById("controls").hidden = (catalogue.articles || []).length === 0;

  field.value = view.q;
  clear.hidden = !view.q;

  // No debounce: the app has none either, and re-rendering a hundred cards costs
  // less than the keystroke that triggered it.
  field.addEventListener("input", () => {
    view.q = field.value;
    clear.hidden = !view.q;
    writeUrl();
    render();
  });

  clear.addEventListener("click", () => {
    field.value = "";
    view.q = "";
    clear.hidden = true;
    writeUrl();
    render();
    field.focus();
  });
}

function buildChips() {
  const host = document.getElementById("chips");
  host.innerHTML = "";

  const categories = allCategories();
  if (!categories.some((name) => name === view.category)) view.category = "";

  for (const name of [""].concat(categories)) {
    const chip = document.createElement("button");
    chip.type = "button";
    chip.className = "chip";
    chip.textContent = name || "Alle";
    chip.dataset.category = name;
    chip.setAttribute("aria-pressed", String(view.category === name));
    chip.addEventListener("click", () => {
      // Tapping the chip that is already on turns it off, the way the app's chips
      // do -- otherwise "Alle" is the only way back and it reads as a dead end.
      view.category = view.category === name ? "" : name;
      writeUrl();
      markChips();
      render();
    });
    host.appendChild(chip);
  }
}

function markChips() {
  for (const chip of document.querySelectorAll(".chip")) {
    chip.setAttribute("aria-pressed", String(chip.dataset.category === view.category));
  }
}

function buildSort() {
  const select = document.getElementById("sort");
  select.value = view.sort;
  select.addEventListener("change", () => {
    view.sort = select.value;
    writeUrl();
    render();
  });
}

/* --- the catalogue ------------------------------------------------------- */

function render() {
  const host = document.getElementById("catalogue");
  const market = selectedMarket();
  const articles = visibleArticles();
  const total = (catalogue.articles || []).length;

  renderCount(articles.length, total);
  host.innerHTML = "";

  if (total === 0) {
    host.innerHTML = '<p class="empty">Gerade liegt nichts am Stand.</p>';
    return;
  }
  if (articles.length === 0) {
    host.appendChild(nothingFound());
    return;
  }

  // The app's own grouping: Article.category, in the order the generator sorted
  // them -- which is the order the ProductCategory enum declares, not alphabetical.
  for (const category of allCategories()) {
    const inCategory = articles.filter((article) => categoryOf(article) === category);
    if (inCategory.length === 0) continue;

    const section = document.createElement("section");
    section.className = "category";

    const heading = document.createElement("h2");
    heading.textContent = category;
    section.appendChild(heading);

    const grid = document.createElement("div");
    grid.className = "grid";
    for (const article of inCategory) grid.appendChild(card(article, market));
    section.appendChild(grid);

    host.appendChild(section);
  }
}

function renderCount(shown, total) {
  const line = document.getElementById("result-count");
  if (total === 0) {
    line.textContent = "";
  } else if (shown === total) {
    line.textContent = total === 1 ? "1 Artikel im Sortiment" : total + " Artikel im Sortiment";
  } else {
    line.textContent = shown + " von " + total + " Artikeln";
  }
}

function nothingFound() {
  const box = document.createElement("p");
  box.className = "empty";
  box.textContent = "Dazu liegt gerade nichts am Stand. ";
  const reset = document.createElement("button");
  reset.type = "button";
  reset.className = "reset";
  reset.textContent = "Filter zurücksetzen";
  reset.addEventListener("click", () => {
    view.q = "";
    view.category = "";
    document.getElementById("search").value = "";
    document.getElementById("search-clear").hidden = true;
    writeUrl();
    markChips();
    render();
  });
  box.appendChild(reset);
  return box;
}

function card(article, market) {
  const el = document.createElement("article");
  el.className = "card";

  el.appendChild(photo(article));

  const name = document.createElement("h3");
  // The whole card is a link to the article, so a visitor can send somebody one
  // product rather than the whole shelf. A real <a href="#..."> rather than a click
  // handler: it can be middle-clicked, copied, and read out as a link.
  const link = document.createElement("a");
  link.href = "#" + fragmentFor(article.id);
  link.textContent = article.name;
  name.appendChild(link);
  el.appendChild(name);

  const price = priceFor(article, market);

  const row = document.createElement("div");
  row.className = "price-row";
  const amount = document.createElement("span");
  amount.className = "price";
  amount.textContent = price.display;
  row.appendChild(amount);
  if (article.unit) {
    const unit = document.createElement("span");
    unit.className = "unit";
    unit.textContent = "/ " + article.unit;
    row.appendChild(unit);
  }
  el.appendChild(row);

  const why = explainPrice(price);
  if (why) el.appendChild(why);

  if (article.detailInfo) {
    const detail = document.createElement("p");
    detail.className = "detail";
    detail.textContent = article.detailInfo;
    el.appendChild(detail);
  }

  if (article.bio) el.appendChild(bioBadge());

  return el;
}

/**
 * Why this market costs more, in the seller's words, with the figures that were
 * computed alongside the number -- never re-derived here.
 */
function explainPrice(price) {
  if (!price.adjusted || !price.components) return null;
  const why = document.createElement("p");
  why.className = "why";
  const was = document.createElement("span");
  was.className = "was";
  was.textContent = price.baseDisplay;
  why.appendChild(was);
  why.appendChild(document.createTextNode(" " + price.components.map(explain).join(", ")));
  return why;
}

function explain(component) {
  const note = component.note ? " (" + component.note + ")" : "";
  return component.amount + " " + component.cause + note;
}

function bioBadge() {
  const badge = document.createElement("span");
  badge.className = "bio";
  badge.textContent = "BIO";
  return badge;
}

/**
 * What this article costs at the market in context.
 *
 * Falls back to the base price when the seller has no markets at all, so a catalogue
 * without a stall still quotes the number the app would quote rather than nothing.
 */
function priceFor(article, market) {
  if (market && article.prices && article.prices[market.id]) return article.prices[market.id];
  return article.base;
}

function photo(article) {
  if (!article.imageUrl) return placeholder();

  const img = document.createElement("img");
  img.className = "photo";
  img.loading = "lazy";
  img.decoding = "async";
  img.src = article.imageUrl;
  // The name below carries the meaning; the photograph is decoration. An empty
  // alt is what tells a screen reader to skip it rather than read a URL.
  img.alt = "";
  // A Storage URL whose token was rotated would otherwise leave a broken icon.
  // The app does the same thing: SubcomposeAsyncImage falls back to the very same
  // drawable on an error as it uses for an article with no picture at all.
  img.addEventListener("error", () => img.replaceWith(placeholder()));
  return img;
}

/**
 * The app's own placeholder, copied byte for byte from
 * `shared/src/commonMain/composeResources/drawable/place_holder_landscape.png`
 * (`ProductImage`, both its empty-url and its error branch). A test fails if the two
 * files drift apart.
 *
 * Decorative: `aria-hidden` rather than alt text, because a screen reader announcing
 * "a market stall" for every article without a photograph is noise, not information.
 */
function placeholder() {
  const img = document.createElement("img");
  img.className = "photo";
  img.src = PLACEHOLDER;
  img.alt = "";
  img.setAttribute("aria-hidden", "true");
  img.loading = "lazy";
  img.decoding = "async";
  // Whatever happens, this one does not get replaced again: a placeholder that
  // fails to load must not start a loop.
  img.addEventListener("error", () => img.remove(), { once: true });
  return img;
}

/* --- one article, large -------------------------------------------------- */

/*
 * The read-only half of the app's ProductDetailScreen. The fragment is the opener:
 * a pasted link and a click on a card take exactly the same path through here, and
 * the Back button closes the dialog because the fragment is a real history entry.
 */

function fragmentFor(id) {
  return "artikel-" + encodeURIComponent(id);
}

function articleFromHash() {
  const hash = decodeURIComponent(location.hash.replace(/^#/, ""));
  if (!hash.startsWith("artikel-")) return null;
  const id = hash.slice("artikel-".length);
  return (catalogue.articles || []).find((article) => article.id === id) || null;
}

function syncDetailWithHash() {
  const dialog = document.getElementById("detail");
  const article = articleFromHash();

  if (!article) {
    if (dialog.open) dialog.close();
    return;
  }
  renderDetail();
  if (!dialog.open) dialog.showModal();
}

function renderDetail() {
  const article = articleFromHash();
  if (!article) return;

  const body = document.getElementById("detail-body");
  body.innerHTML = "";

  const picture = photo(article);
  picture.classList.add("detail-photo");
  picture.loading = "eager";
  body.appendChild(picture);

  const name = document.createElement("h2");
  name.id = "detail-name";
  name.textContent = article.name;
  body.appendChild(name);

  const price = priceFor(article, selectedMarket());
  const row = document.createElement("p");
  row.className = "detail-price";
  row.textContent = price.display + (article.unit ? " / " + article.unit : "");
  body.appendChild(row);

  const why = explainPrice(price);
  if (why) body.appendChild(why);

  if (article.bio) body.appendChild(bioBadge());

  if (article.category) {
    const category = document.createElement("p");
    category.className = "detail-row";
    const label = document.createElement("span");
    label.className = "label";
    label.textContent = "Kategorie";
    category.appendChild(label);
    category.appendChild(document.createTextNode(article.category));
    body.appendChild(category);
  }

  if (article.detailInfo) {
    const description = document.createElement("p");
    description.className = "detail-row";
    const label = document.createElement("span");
    label.className = "label";
    label.textContent = "Beschreibung";
    description.appendChild(label);
    description.appendChild(document.createTextNode(article.detailInfo));
    body.appendChild(description);
  }
}

/* --- footer -------------------------------------------------------------- */

function renderAsOf() {
  const line = document.getElementById("as-of");
  if (!catalogue.asOf) return;
  const stand = new Date(catalogue.asOf + "T00:00:00");
  const formatted = Number.isNaN(stand.getTime())
    ? catalogue.asOf
    : stand.toLocaleDateString("de-DE", { day: "2-digit", month: "long", year: "numeric" });
  // Said plainly, because a visitor reading a sold-out item is owed the age of the
  // answer rather than left to assume it is live.
  line.textContent =
    "Stand: " + formatted + ". Was am Stand liegt, kann sich bis zum Markttag ändern.";
}

/**
 * The VAT statement, as the generator wrote it.
 *
 * Never composed here. Whether prices include VAT is a fact about the seller, and a
 * sentence assembled in the page is one nobody checked against the data -- the
 * generator asserts that every published price actually carries a rate before it
 * writes this.
 */
function renderVat() {
  if (catalogue.vat) document.getElementById("vat").textContent = catalogue.vat;
}

/**
 * The Impressum, written out rather than linked.
 *
 * All of it or none of it: a half-filled Impressum is worth less than no page.
 */
function renderImpressum() {
  const data = catalogue.impressum;
  const host = document.getElementById("impressum");
  if (!data || !data.owner || !data.address || !data.email) return;

  const heading = document.createElement("h2");
  heading.textContent = data.title || "Impressum";
  host.appendChild(heading);

  host.appendChild(impressumRow(data.ownerLabel, data.owner));
  host.appendChild(impressumRow(data.addressLabel, data.address));

  const contact = document.createElement("p");
  const label = document.createElement("span");
  label.className = "label";
  label.textContent = "Kontakt";
  contact.appendChild(label);
  const mail = document.createElement("a");
  mail.href = "mailto:" + data.email;
  mail.textContent = data.email;
  contact.appendChild(mail);
  host.appendChild(contact);

  host.hidden = false;
}

function impressumRow(label, value) {
  const row = document.createElement("p");
  const name = document.createElement("span");
  name.className = "label";
  name.textContent = label || "";
  row.appendChild(name);
  // The address arrives as two lines in one string, the way the app stores it.
  value.split("\n").forEach((line, index) => {
    if (index > 0) row.appendChild(document.createElement("br"));
    row.appendChild(document.createTextNode(line));
  });
  return row;
}

/** A store link that still carries its placeholder id is removed, not shown. */
function hidePlaceholderStoreLinks() {
  for (const link of document.querySelectorAll(".stores a")) {
    if (link.getAttribute("href").includes("APPLE_APP_ID")) link.remove();
  }
}

/* localStorage throws in a few privacy configurations; the choice is not worth a
   broken page. */
function safeRead(key) {
  try {
    return window.localStorage.getItem(key);
  } catch (error) {
    return null;
  }
}

function safeWrite(key, value) {
  try {
    window.localStorage.setItem(key, value);
  } catch (error) {
    /* ignored on purpose */
  }
}

start();
