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
 */

const WEEKDAY_ORDER = [
  "Montag", "Dienstag", "Mittwoch", "Donnerstag", "Freitag", "Samstag", "Sonntag",
];

/** The market the visitor last looked at, so a reload does not reset the choice. */
const STORAGE_KEY = "sortiment.market";

/** The app's drawable, copied into this folder. See placeholder(). */
const PLACEHOLDER = "place_holder_landscape.png";

let catalogue = null;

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

  buildMarketPicker();
  renderAsOf();
  renderVat();
  renderImpressum();
  render();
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

  // Exactly one: the name is written out and the dropdown stays hidden. An empty
  // <select> with a single invisible option reads as a broken control, which is
  // what the seller's live data produced -- two of their three markets are
  // deactivated, so only one survives the active filter.
  if (markets.length === 1) {
    const single = document.getElementById("market-single");
    single.textContent = markets[0].name;
    single.hidden = false;
    document.getElementById("market-label").htmlFor = "";
    section.hidden = false;
    describeMarket(markets[0]);
    return;
  }

  const select = document.getElementById("market");
  for (const market of markets) {
    const option = document.createElement("option");
    option.value = market.id;
    option.textContent = market.name;
    select.appendChild(option);
  }

  const remembered = safeRead(STORAGE_KEY);
  if (remembered && markets.some((m) => m.id === remembered)) select.value = remembered;

  select.addEventListener("change", () => {
    safeWrite(STORAGE_KEY, select.value);
    describeMarket(selectedMarket());
    render();
  });

  select.hidden = false;
  section.hidden = false;
  describeMarket(selectedMarket());
}

function selectedMarket() {
  const markets = catalogue.markets || [];
  if (markets.length === 0) return null;
  if (markets.length === 1) return markets[0];
  const chosen = document.getElementById("market").value;
  return markets.find((m) => m.id === chosen) || markets[0];
}

function describeMarket(market) {
  const line = document.getElementById("market-when");
  if (!market) {
    line.textContent = "";
    return;
  }
  const when = [market.dayOfWeek, hours(market)].filter(Boolean).join(", ");
  line.innerHTML = "";
  if (when) {
    const strong = document.createElement("strong");
    strong.textContent = when;
    line.appendChild(strong);
  }
  if (market.address) {
    line.appendChild(document.createTextNode((when ? " · " : "") + market.address));
  }
}

function hours(market) {
  if (!market.begin || !market.end) return "";
  return market.begin + "–" + market.end + " Uhr";
}

/* --- the catalogue ------------------------------------------------------- */

function render() {
  const host = document.getElementById("catalogue");
  const market = selectedMarket();
  const articles = catalogue.articles || [];

  host.innerHTML = "";
  if (articles.length === 0) {
    host.innerHTML = '<p class="empty">Gerade liegt nichts am Stand.</p>';
    return;
  }

  // The app's own grouping: Article.category, in the order the generator sorted
  // them, with anything uncategorised last rather than dropped.
  const categories = (catalogue.categories || []).slice();
  const uncategorised = articles.filter((a) => !a.category);
  if (uncategorised.length > 0) categories.push("");

  for (const category of categories) {
    const inCategory = articles.filter((a) => (a.category || "") === category);
    if (inCategory.length === 0) continue;

    const section = document.createElement("section");
    section.className = "category";

    const heading = document.createElement("h2");
    heading.textContent = category || "Weiteres";
    section.appendChild(heading);

    const grid = document.createElement("div");
    grid.className = "grid";
    for (const article of inCategory) grid.appendChild(card(article, market));
    section.appendChild(grid);

    host.appendChild(section);
  }
}

function card(article, market) {
  const el = document.createElement("article");
  el.className = "card";

  el.appendChild(photo(article));

  const name = document.createElement("h3");
  name.textContent = article.name;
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

  // Why this market costs more, in the seller's words, with the figures that were
  // computed alongside the number -- never re-derived here.
  if (price.adjusted && price.components) {
    const why = document.createElement("p");
    why.className = "why";
    const was = document.createElement("span");
    was.className = "was";
    was.textContent = price.baseDisplay;
    why.appendChild(was);
    why.appendChild(document.createTextNode(" " + price.components.map(explain).join(", ")));
    el.appendChild(why);
  }

  if (article.detailInfo) {
    const detail = document.createElement("p");
    detail.className = "detail";
    detail.textContent = article.detailInfo;
    el.appendChild(detail);
  }

  if (article.bio) {
    const badge = document.createElement("span");
    badge.className = "bio";
    badge.textContent = "BIO";
    el.appendChild(badge);
  }

  return el;
}

function explain(component) {
  const note = component.note ? " (" + component.note + ")" : "";
  return component.amount + " " + component.cause + note;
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
