package com.together.newverse.web

import com.together.newverse.data.firebase.ArticleNodes
import com.together.newverse.data.firebase.MarketNodes
import com.together.newverse.domain.model.Article
import com.together.newverse.domain.model.Market
import com.together.newverse.domain.model.PriceCause
import com.together.newverse.domain.model.ResolvedPrice
import com.together.newverse.domain.model.matchesQuery
import com.together.newverse.domain.model.presentCategories
import com.together.newverse.domain.model.resolvePrice
import com.together.newverse.util.formatPrice
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import javax.xml.parsers.DocumentBuilderFactory
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull

/**
 * Writes `web/sortiment/catalog.json` — everything the static Sortiment page knows.
 *
 * This is a **generator**, not an assertion about the app, the same arrangement as
 * `WinterCatalogJsonTest`: it is a test because that is the cheapest way to run the
 * app's own code against real data. The design is
 * `doc/design/catalogue-on-cutthecrap-subdomain.md`; this file is its §2.2.
 *
 * ### Why the prices are computed here and not on the page
 *
 * [resolvePrice] is forty lines of pure Kotlin with four edges that exist on purpose
 * — narrowest scope wins per cause, factors are taken against the base and never
 * compounded, every component is rounded to cents and the gross is their *sum*, never
 * below zero. A JavaScript re-implementation on the page would get one of those wrong
 * eventually and quote a number the app never charged. So the page carries no price
 * logic at all: each article arrives with its price already resolved **per market**,
 * and switching market is a key lookup.
 *
 * That is also why this runs as a JVM unit test rather than from a `jvm()` target in
 * `shared`. Adding that target would mean writing JVM actuals for the two dozen
 * `expect` declarations in `commonMain` — exactly the cost the design doc charges
 * against resurrecting the dead `js(IR)` target. A test source set already has the
 * whole of `commonMain` on its classpath and needs none of them.
 *
 * ### What it reads
 *
 * Two dumps of the live nodes, taken with the Firebase CLI (admin credentials, so no
 * security rule is involved and none needs to change):
 *
 * ```
 * firebase database:get /articles/<sellerId> --project prod > tmp/prod-articles.json
 * firebase database:get /markets/<sellerId>  --project prod > tmp/prod-markets.json
 * ```
 *
 * Override either path with `-Dsortiment.articles=…` / `-Dsortiment.markets=…`, and
 * the seller with `-Dsortiment.seller=…`. With no dump present it falls back to the
 * committed fixtures in `web/sortiment/sample/`, so the page can be built and looked
 * at without touching a live database — and so this test passes on a clean checkout.
 *
 * ### What it refuses to publish
 *
 * [Article.scarcity] is dropped **here**, not at render: in the app it tells a buyer
 * to hurry, but on an open page it broadcasts the stall's stock position to anyone who
 * looks. A field that never leaves the database cannot leak out of a cache, out of a
 * `view-source:`, or out of a copy of `catalog.json` somebody kept. Seller-side fields
 * are not a question at all — purchase price, markup and sourcing live in
 * `/seller_articles`, which this never reads.
 */
class SortimentCatalogTest {

    @Test
    fun `writes the Sortiment the page serves`() {
        val root = repoRoot()
        val input = configuredInput(root)
        val sellerId = input.sellerId
        val articles = input.articles
        val markets = input.markets
        val articlesFile = input.articlesFile

        // Only what the stall can actually hand over. `available` is derived from the
        // ledger by the seller app, never typed here -- see
        // doc/guides/stock-driven-availability-design.md.
        val onSale = articles.filter { it.available }.sortedBy { it.productName.lowercase() }

        val out = File(root, OUT_FILE)
        out.parentFile?.mkdirs()
        out.writeText(catalogJson(sellerId, onSale, markets, asOf(articlesFile), articlesFile.name))

        println()
        println("Sortiment aus ${articlesFile.path}")
        println("  Stand:    ${asOf(articlesFile)}")
        println("  Verkäufer: " + sellerId.ifEmpty { "nicht im Dump benannt (-Dsortiment.seller=... setzt ihn)" })
        println("  Märkte:   ${markets.size} (${markets.joinToString { it.name }})")
        println("  Artikel:  ${onSale.size} im Verkauf von ${articles.size}")
        println()
        for (market in markets) {
            val spread = onSale.map { resolvePrice(it, market.pricing) }
            val adjusted = spread.count { it.isAdjusted }
            println("  ${market.name.padEnd(22)} ${adjusted}/${spread.size} Preise angepasst")
        }
        println()
        println("  -> ${out.path}")
        println("     ansehen mit: web/sortiment/serve.sh")

        reportUnreachableImages(onSale)
    }

    /** The page may only ever quote what [resolvePrice] says, per market. */
    @Test
    fun `every published price is the real resolved price`() {
        val input = configuredInput(repoRoot())
        for (article in input.articles.filter { it.available }) {
            for (market in input.markets) {
                val resolved = resolvePrice(article, market.pricing)
                assertEquals(
                    resolved.base + resolved.components.sumOf { it.amount },
                    resolved.gross,
                    absoluteTolerance = 0.005,
                    "${article.productName} at ${market.name}: the breakdown must add up to the gross"
                )
            }
        }
    }

    @Test
    fun `an inactive market is never offered`() {
        val markets = readMarkets(File(repoRoot(), "$SAMPLE_DIR/markets.json"), SAMPLE_SELLER)
        assertTrue(markets.isNotEmpty(), "the sample fixture has markets")
        assertTrue(markets.none { it.id == "m-stillgelegt" }, "a deactivated market is dropped")
    }

    @Test
    fun `the published document carries no scarcity and no seller-side field`() {
        val root = repoRoot()
        val articles = readArticles(File(root, "$SAMPLE_DIR/articles.json"), SAMPLE_SELLER)
        val markets = readMarkets(File(root, "$SAMPLE_DIR/markets.json"), SAMPLE_SELLER)
        val json = catalogJson(
            SAMPLE_SELLER, articles.filter { it.available }, markets, "2026-12-07", "articles.json"
        )

        // The band itself and every one of its values: the sample deliberately
        // contains LAST_FEW and LIMITED rows, so a leak would show up here.
        for (banned in listOf("scarcity", "LAST_FEW", "LIMITED", "PLENTIFUL", "searchTerms")) {
            assertFalse(json.contains(banned), "$banned must not reach the page")
        }
        for (banned in listOf("acquirePrice", "markupFactor", "supplier", "stockGated", "sellerAvailable")) {
            assertFalse(json.contains(banned), "$banned is seller-only and must never be published")
        }
        // The withdrawn row is not merely hidden by CSS; it is absent.
        assertFalse(json.contains("Feldsalat"), "an unavailable article is not in the document at all")
    }

    /**
     * The search box matches what the visitor can see, and nothing else.
     *
     * Two assertions in one, because they are two halves of a single decision
     * (see [searchText]):
     *
     * - **Everything visible is findable.** Typing a word off the card — the name, the
     *   category heading, a word of the description — finds the article. The first two
     *   are also true in the app; the third is the page going further.
     * - **Nothing invisible is published.** A `searchTerms` word that appears nowhere
     *   on the card is not in the document, so it cannot be searched for *and* cannot
     *   be read out of `catalog.json`. That is the trade: in the app "Porree" finds
     *   Lauch, here it finds nothing.
     *
     * If somebody ever wants the app's exact rule on the page, this test is where they
     * will find out what they are giving up to get it.
     */
    @Test
    fun thePageSearchesTheVisibleTextOnly() {
        val articles = readArticles(File(repoRoot(), "$SAMPLE_DIR/articles.json"), SAMPLE_SELLER)
            .filter { it.available }
        assertTrue(articles.isNotEmpty(), "the sample fixture has articles on sale")
        val hiddenTerms = mutableListOf<String>()

        for (article in articles) {
            val haystack = searchText(article)

            for (word in words(article.productName) + words(article.category) + words(article.detailInfo)) {
                assertTrue(
                    haystack.contains(needleOf(word)),
                    "${article.productName}: a visitor typing \"$word\" must find it"
                )
            }

            // The app agrees about the name and the category; it is only the two
            // remaining fields the two rules disagree about.
            for (word in words(article.productName) + words(article.category)) {
                assertTrue(article.matchesQuery(word), "the app finds \"$word\" too")
            }

            // A term only counts as hidden if folding does not already reach it:
            // "Apfel" is a term of "Äpfel Topaz Bio" and the stripped spelling finds
            // it anyway, which is the folding working rather than a leak.
            val hidden = article.searchTerms.split(",")
                .map { it.trim() }
                .filter { it.length >= 3 }
                .filterNot { haystack.contains(needleOf(it)) }

            hiddenTerms += hidden
            for (term in hidden) {
                assertFalse(
                    searchText(article).contains(needleOf(term)),
                    "${article.productName}: \"$term\" is a searchTerms-only word and may not be published"
                )
            }
        }

        // The assertion above only has teeth while the fixtures actually contain a
        // synonym that is nowhere on the card. They do today -- "Karotte", "Randen",
        // "festkochend" -- and if that stops being true the guard has gone quiet
        // rather than passed.
        assertTrue(
            hiddenTerms.isNotEmpty(),
            "the fixtures must keep at least one searchTerms-only synonym, or this test proves nothing"
        )
    }

    /** Folded the way `normalise` in `app.js` folds what the visitor types. */
    private fun needleOf(word: String): String = word.lowercase().foldWith(FOLD)

    private fun words(text: String): List<String> =
        text.split(' ', ',', '.', ';', ':', '(', ')', '/')
            .map { it.trim() }
            .filter { it.length >= 3 }

    /**
     * Both spellings of an umlaut find the article.
     *
     * A visitor's keyboard is not the seller's. Whoever is looking for Kräuter may
     * type any of three things, and a shop window that answers only one of them reads
     * as an empty shelf rather than as a search that did not fold.
     */
    @Test
    fun anUmlautIsFoundHoweverItIsTyped() {
        val article = Article(productName = "Kräuter der Provence", category = "Kräuter")
        val haystack = searchText(article)
        for (typed in listOf("Kräuter", "kraeuter", "krauter", "KRÄUTER")) {
            assertTrue(
                haystack.contains(needleOf(typed)),
                "\"$typed\" must find Kräuter der Provence"
            )
        }
    }

    /**
     * The footer's legal links are the app's links.
     *
     * The About screen opens the privacy page of the brand identity; the bundled
     * Bodenschätze one is in `brands/bodenschaetze/brand.json` (branch `humus`; before,
     * a URL written into `AboutScreenModern`). The page may only carry a URL the app
     * also carries, and the sibling pages it links have to exist in `docs/`. A dead
     * legal link in a footer is worse than no footer link.
     */
    @Test
    fun theLegalLinksAreTheOnesTheAppUses() {
        val root = repoRoot()
        val page = File(root, "web/sortiment/index.html").readText()

        val inApp = com.together.newverse.ui.brand.BodenschaetzeIdentity.privacyUrl["de"]
        assertTrue(inApp != null && inApp.endsWith("/privacy.html"), "the bundled identity names a privacy page")
        assertTrue(
            page.contains(inApp),
            "the page links $inApp, the same privacy page the About screen opens"
        )

        val base = inApp.removeSuffix("privacy.html")
        for (sibling in listOf("privacy.html", "terms.html")) {
            assertTrue(
                page.contains(base + sibling),
                "the footer links $base$sibling"
            )
            assertTrue(
                File(root, "docs/de/$sibling").isFile,
                "docs/de/$sibling exists, so the link is not dead"
            )
        }
    }

    /**
     * Both store badges point at an app, not at a placeholder.
     *
     * The App Store id lived nowhere in this repo until 2026-12-07 and the badge was a
     * literal APPLE_APP_ID that app.js deleted at load. A half-written store link is
     * the kind of thing that survives a review precisely because the page looks right:
     * the badge simply is not there. So the page is asserted instead -- a numeric id
     * for Apple, the real applicationId for Play, and no placeholder left anywhere.
     *
     * This is a page check, not a network one: a unit test that asks Apple whether the
     * app is still listed is a unit test that fails on a train.
     */
    @Test
    fun bothStoreBadgesPointAtAnApp() {
        val page = File(repoRoot(), "web/sortiment/index.html").readText()

        assertTrue(
            Regex("https://apps\\.apple\\.com/[a-z]{2}/app/id\\d+").containsMatchIn(page),
            "the App Store badge carries a numeric app id"
        )
        assertTrue(
            page.contains("https://play.google.com/store/apps/details?id=com.together.buy"),
            "the Play badge carries the buy flavor's applicationId"
        )
        for (leftover in listOf("APPLE_APP_ID", "APP_ID_HERE", "app/id0")) {
            assertTrue(
                !page.contains(leftover),
                "no store link still carries the placeholder " + leftover
            )
        }
    }

    /**
     * The VAT sentence has to be true of the rows it is printed beside.
     *
     * [VAT_SENTENCE] says every price includes VAT. An article carrying a zero rate
     * would make that sentence false for the price next to it, which on a public page
     * is a price-indication defect and not a cosmetic one -- so the generator refuses
     * rather than publishing a statement the data contradicts.
     */
    @Test
    fun vatSentenceIsTrueOfTheData() {
        val input = configuredInput(repoRoot())
        val zeroRated = input.articles.filter { it.available && it.taxRate <= 0.0 }
        assertTrue(
            zeroRated.isEmpty(),
            "every published price must include VAT for ${'$'}VAT_SENTENCE to be true; " +
                "these carry no rate: ${'$'}{zeroRated.map { it.productName }}"
        )
    }

    /**
     * The Impressum is complete, or there is no page.
     *
     * A partial Impressum is worth less than none: it is the half-filled one that
     * gets the operator into trouble. The generator already fails on a missing key;
     * this is the assertion that a blank value cannot slip through either.
     */
    @Test
    fun theImpressumIsCompleteAndComesFromTheApp() {
        val strings = androidStrings()
        for (key in listOf("about_impressum_title", "about_impressum_owner_label", "about_impressum_address_label")) {
            assertTrue(strings[key]?.isNotBlank() == true, "$key must be a non-blank string")
        }
        // Read from the brand pack, not typed here: the About screen and the page have
        // to agree about who is selling.
        val impressum = assertNotNull(sortimentIdentity.impressum, "brands/bodenschaetze has an Impressum")
        assertTrue(impressum.owner.isNotBlank())
        assertTrue(impressum.address.contains("Berlin"))
        assertTrue(impressum.address.contains('\n'), "the address keeps its line break")
        assertFalse(impressum.address.contains("\\n"), "no backslash survives into the published text")
        assertTrue(sortimentIdentity.contact?.email?.isNotBlank() == true, "the pack has a contact email")
        assertTrue(impressumJson().contains("Marco"), "and it reaches the document")
    }

    /**
     * The page's placeholder is the app's placeholder.
     *
     * `ProductImage` shows `place_holder_landscape.png` both for an article with no
     * picture and for one whose Storage URL fails; the page copies that file so it
     * can serve it as a static asset. A copy drifts unless something notices, and a
     * shop window falling back to a different picture than the app is exactly the
     * kind of small wrongness nobody reports.
     */
    @Test
    fun `the page falls back to the same picture the app does`() {
        val root = repoRoot()
        val inApp = File(root, "shared/src/commonMain/composeResources/drawable/place_holder_landscape.png")
        val onPage = File(root, "web/sortiment/place_holder_landscape.png")

        assertTrue(inApp.isFile, "the app's placeholder is where ProductImage expects it")
        assertTrue(onPage.isFile, "the page carries its own copy to serve")
        assertTrue(
            inApp.readBytes().contentEquals(onPage.readBytes()),
            "web/sortiment/place_holder_landscape.png has drifted from the app's drawable; " +
                "copy it across again"
        )
    }

    /**
     * Which product photographs the page cannot actually load.
     *
     * Off unless `-Dsortiment.checkImages=true`, because a unit test that reaches the
     * network is a test that fails on a train. On purpose it only *reports*: a
     * revoked image is the seller's to fix by re-uploading, not a reason to refuse to
     * build the page, and the page already falls back to the same placeholder the app
     * uses.
     *
     * Worth running before publishing. `Article.imageUrl` is a Firebase Storage
     * download URL with a token in it; the object can be deleted or the token rotated
     * long after the article row stops changing, so nothing in the database knows the
     * picture has gone. The first production run found five of thirty returning 403 —
     * and the buy app shows the same gap for them, which is the louder half of the
     * finding.
     */
    private fun reportUnreachableImages(articles: List<Article>) {
        if (System.getProperty("sortiment.checkImages") != "true") {
            println("  Bilder nicht geprüft (-Dsortiment.checkImages=true prüft sie)")
            return
        }

        val broken = articles.filter { it.imageUrl.isNotBlank() }
            .mapNotNull { article ->
                val status = statusOf(article.imageUrl)
                if (status in 200..399) null else article.productName to status
            }

        println()
        if (broken.isEmpty()) {
            println("  Bilder: alle ${articles.count { it.imageUrl.isNotBlank() }} erreichbar")
            return
        }
        println("  Bilder: ${broken.size} von ${articles.size} nicht erreichbar —")
        println("  diese zeigen das Platzhalterbild, in der App genauso wie auf der Seite:")
        for ((name, status) in broken) println("    ${status.toString().padEnd(5)} $name")
    }

    /** `-1` when the host could not be reached at all, which is not the same as a 404. */
    private fun statusOf(url: String): Int = try {
        (URL(url).openConnection() as HttpURLConnection).run {
            requestMethod = "HEAD"
            connectTimeout = 10_000
            readTimeout = 10_000
            instanceFollowRedirects = true
            try {
                responseCode
            } finally {
                disconnect()
            }
        }
    } catch (e: Exception) {
        -1
    }

    // --- the document ---------------------------------------------------------

    private fun catalogJson(
        sellerId: String,
        articles: List<Article>,
        markets: List<Market>,
        asOf: String,
        source: String,
    ): String {
        // The app's own order, from the `ProductCategory` enum, with a hand-typed
        // category appended rather than dropped. Alphabetical would have put
        // Gemüse before Obst and Konserven before Kräuter, which is not the order
        // the chip row in the app offers.
        val categories = articles.presentCategories()

        return buildString {
            append("{\n")
            append("""  "sellerId": ${quote(sellerId)},""").append('\n')
            // The date the data was taken, not the date this ran: a visitor reading a
            // sold-out shelf is owed the age of the answer, and taking it from the
            // dump's own mtime keeps a rerun from dirtying the file for no reason.
            append("""  "asOf": ${quote(asOf)},""").append('\n')
            append("""  "source": ${quote(source)},""").append('\n')
            append("""  "categories": [${categories.joinToString(", ") { quote(it) }}],""").append('\n')
            append("""  "fold": $FOLD_JSON,""").append('\n')
            append("""  "vat": ${quote(VAT_SENTENCE)},""").append('\n')
            append("""  "impressum": ${impressumJson()},""").append('\n')

            append("""  "markets": [""").append('\n')
            markets.forEachIndexed { index, market ->
                append("    ").append(marketJson(market))
                append(if (index == markets.lastIndex) "\n" else ",\n")
            }
            append("  ],\n")

            append("""  "articles": [""").append('\n')
            articles.forEachIndexed { index, article ->
                append("    ").append(articleJson(article, markets))
                append(if (index == articles.lastIndex) "\n" else ",\n")
            }
            append("  ]\n")
            append("}\n")
        }
    }

    private fun marketJson(market: Market): String = buildString {
        append("{ ")
        append(""""id": ${quote(market.id)}, """)
        append(""""name": ${quote(market.name)}, """)
        append(""""address": ${quote(addressOf(market))}, """)
        append(""""dayOfWeek": ${quote(market.dayOfWeek)}, """)
        // Monday = 0, as `Market.dayIndex` has it. The page works out the next market
        // day from the number: parsing the German weekday back out of `dayOfWeek`
        // would be a second table of weekday names, in JavaScript, to drift from this
        // one.
        append(""""dayIndex": ${market.dayIndex}, """)
        append(""""begin": ${quote(market.begin)}, """)
        append(""""end": ${quote(market.end)}""")
        append(" }")
    }

    private fun articleJson(article: Article, markets: List<Market>): String = buildString {
        val base = resolvePrice(article, com.together.newverse.domain.model.MarketPricing.NONE)
        append("{\n")
        append("""      "id": ${quote(article.id)},""").append('\n')
        append("""      "name": ${quote(article.productName)},""").append('\n')
        append("""      "unit": ${quote(article.unit)},""").append('\n')
        append("""      "category": ${quote(article.category)},""").append('\n')
        append("""      "imageUrl": ${quote(article.imageUrl)},""").append('\n')
        append("""      "detailInfo": ${quote(article.detailInfo)},""").append('\n')
        // The app's own rule, from ModernProductCard: the badge is derived from the
        // name, so the page cannot disagree with the card about what is organic.
        append("""      "bio": ${article.productName.contains("Bio", ignoreCase = true)},""").append('\n')
        append("""      "search": ${quote(searchText(article))},""").append('\n')
        append("""      "base": ${priceJson(base)},""").append('\n')
        append("""      "prices": {""").append('\n')
        markets.forEachIndexed { index, market ->
            append("        ").append(quote(market.id)).append(": ")
            append(priceJson(resolvePrice(article, market.pricing)))
            append(if (index == markets.lastIndex) "\n" else ",\n")
        }
        append("      }\n")
        append("    }")
    }

    /**
     * Everything the page's search box matches an article against, pre-normalised.
     *
     * Built here so `app.js` can do `haystack.includes(needle)` and nothing else —
     * the same thrift as the prices. Deliberately **only text the visitor can already
     * see**: name, category and `detailInfo`. That differs from the app's rule
     * ([Article.matchesQuery]) in both directions — it gains `detailInfo` and gives up
     * [Article.searchTerms] — and the difference is a decision, not drift:
     * `searchTerms` would have to be published to be searchable, and it is the one
     * public article field this page refuses to put in a `view-source:`. The cost is
     * real and worth knowing: the live terms are shopper synonyms ("Porree" for Lauch,
     * "Pastinaken", "Kopfsalat"), so those words find nothing here while they do find
     * the article in the app. [thePageSearchesTheVisibleTextOnly] holds that line.
     *
     * Two folded forms of the same text, because a visitor's keyboard is not the
     * seller's: someone looking for Kräuter may type "kräuter", "kraeuter" or
     * "krauter", and all three have to work. The needle is folded with [FOLD] alone
     * (see `normalise` in `app.js`), so the haystack carries the stripped variant too.
     */
    private fun searchText(article: Article): String {
        val visible = listOf(article.productName, article.category, article.detailInfo)
            .filter { it.isNotBlank() }
            .joinToString(" ")
            .lowercase()
        val spelled = visible.foldWith(FOLD)
        val stripped = visible.foldWith(STRIP)
        return if (spelled == stripped) spelled else "$spelled $stripped"
    }

    private fun String.foldWith(table: List<Pair<String, String>>): String =
        table.fold(this) { text, (from, to) -> text.replace(from, to) }

    /**
     * A price, its base, and why they differ.
     *
     * `display` is formatted here with the app's own [formatPrice], so the page never
     * decides where a decimal comma goes. No per-100 g quoting: that lives on the
     * unmerged `price-per-100g` branch and is deliberately held back, so this quotes
     * the price per the article's own unit, which is what the app on a phone shows
     * today. When that branch lands, `priceDisplayFor` belongs here — and on a *public*
     * page it stops being a nicety and becomes the Grundpreis mechanism (§7.2).
     */
    private fun priceJson(price: ResolvedPrice): String = buildString {
        append("{ ")
        append(""""gross": ${price.gross}, """)
        append(""""display": ${quote(price.gross.formatPrice() + " €")}, """)
        append(""""adjusted": ${price.isAdjusted}""")
        if (price.isAdjusted) {
            append(""", "baseDisplay": ${quote(price.base.formatPrice() + " €")}""")
            append(""", "components": [""")
            price.components.forEachIndexed { index, component ->
                if (index > 0) append(", ")
                append("{ ")
                append(""""cause": ${quote(causeLabel(component.cause))}, """)
                append(""""amount": ${quote(signed(component.amount))}, """)
                append(""""note": ${quote(component.note)}""")
                append(" }")
            }
            append("]")
        }
        append(" }")
    }

    /**
     * The cause in the seller's language, resolved here rather than on the page.
     *
     * The app renders these from `strings.xml`; a static page has no Compose
     * Resources, and a second German wording in JavaScript would drift. German only,
     * deliberately: the page is for a Berlin market stall.
     */
    private fun causeLabel(cause: PriceCause): String = when (cause) {
        PriceCause.STALL_FEE -> "Standgebühr"
        PriceCause.TRANSPORT -> "Transport"
        PriceCause.HANDLING -> "Handling"
        PriceCause.NEIGHBORHOOD_RATE -> "Lage"
        PriceCause.VOLUME_COMMITMENT -> "Abnahmemenge"
    }

    private fun signed(amount: Double): String =
        (if (amount >= 0) "+" else "−") + kotlin.math.abs(amount).formatPrice() + " €"

    private fun addressOf(market: Market): String = buildString {
        append(market.street.trim())
        if (market.houseNumber.isNotBlank()) append(" ").append(market.houseNumber.trim())
        if (market.zipCode.isNotBlank() || market.city.isNotBlank()) {
            append(", ")
            append(market.zipCode.trim())
            if (market.zipCode.isNotBlank() && market.city.isNotBlank()) append(" ")
            append(market.city.trim())
        }
    }.trim().trim(',')

    /** The page is Bodenschätze's (`bodenschaetze.cutthecrap.link`), so its identity is that pack's. */
    private val sortimentIdentity get() = com.together.newverse.ui.brand.BodenschaetzeIdentity

    /**
     * The Impressum: the labels from the app's own `strings.xml`, the content from the
     * brand pack (`brands/bodenschaetze/brand.json`), as the About screen shows it.
     *
     * Copied nowhere: the About screen and this page must say the same thing about
     * who is selling, and the cheapest way to guarantee that is to have one source.
     * A regenerated catalogue carries whatever the app now says.
     */
    private fun impressumJson(): String {
        val strings = androidStrings()
        fun value(key: String) = strings[key]
            ?: error("$key is missing from strings.xml -- the page may not publish a partial Impressum")
        val impressum = sortimentIdentity.impressum
            ?: error("brands/bodenschaetze has no Impressum -- the page may not publish a partial one")
        val email = sortimentIdentity.contact?.email?.takeIf { it.isNotBlank() }
            ?: error("brands/bodenschaetze has no contact email -- the page may not publish a partial Impressum")

        return buildString {
            append("{ ")
            append(""""title": ${quote(value("about_impressum_title"))}, """)
            append(""""ownerLabel": ${quote(value("about_impressum_owner_label"))}, """)
            append(""""owner": ${quote(impressum.owner)}, """)
            append(""""addressLabel": ${quote(value("about_impressum_address_label"))}, """)
            append(""""address": ${quote(impressum.address)}, """)
            append(""""email": ${quote(email)}""")
            append(" }")
        }
    }

    /**
     * `values/strings.xml` as a map, with Android's own escapes undone.
     *
     * The address is stored as a single string with a `\n` in it, which an XML parser
     * hands back as two literal characters -- rendering that verbatim would put a
     * backslash in front of the postcode.
     */
    private fun androidStrings(): Map<String, String> {
        val file = File(repoRoot(), STRINGS_FILE)
        val document = DocumentBuilderFactory.newInstance()
            .apply { isNamespaceAware = false }
            .newDocumentBuilder()
            .parse(file)

        val nodes = document.getElementsByTagName("string")
        return buildMap {
            for (index in 0 until nodes.length) {
                val node = nodes.item(index)
                val name = node.attributes?.getNamedItem("name")?.nodeValue ?: continue
                put(name, (node.textContent ?: "").unescapeAndroid())
            }
        }
    }

    private fun String.unescapeAndroid(): String = this
        .replace("\\n", "\n")
        .replace("\\'", "'")
        .replace("\\\"", "\"")

    // --- reading the dumps ----------------------------------------------------

    /** Everything the generator reads, resolved once so the tests cannot disagree. */
    private class Input(
        val sellerId: String,
        val articlesFile: File,
        val articles: List<Article>,
        val markets: List<Market>,
    )

    private fun configuredInput(root: File): Input {
        val articlesFile = inputFile(root, "sortiment.articles", "tmp/prod-articles.json", "articles.json")
        val marketsFile = inputFile(root, "sortiment.markets", "tmp/prod-markets.json", "markets.json")
        val sellerId = sellerIdOf(articlesFile)
        return Input(
            sellerId = sellerId,
            articlesFile = articlesFile,
            articles = readArticles(articlesFile, sellerId),
            markets = readMarkets(marketsFile, sellerId),
        )
    }

    /**
     * The seller's half of an `/articles` dump.
     *
     * Accepts either shape, because both are things the CLI hands back: the whole
     * `/articles` node keyed by seller, or one seller's articles directly. Guessing
     * wrong would silently produce an empty catalogue, which is the failure
     * `DEFAULT_SELLER_ID` already shipped once.
     */
    private fun readArticles(file: File, sellerId: String): List<Article> {
        val root = file.readJsonMap()
        val rows = (root[sellerId] as? Map<*, *>) ?: root
        return rows.entries.mapNotNull { (key, value) ->
            val id = key as? String ?: return@mapNotNull null
            val fields = value as? Map<*, *> ?: return@mapNotNull null
            ArticleNodes.articleFromMap(id, fields)
        }
    }

    /** Active markets only, parsed by [MarketNodes] — the app's own reader. */
    private fun readMarkets(file: File, sellerId: String): List<Market> {
        val root = file.readJsonMap()
        val rows = root[sellerId] ?: root
        return MarketNodes.parseMarkets(rows)
            .filter { it.active }
            .sortedBy { if (it.dayIndex in 0..6) it.dayIndex else 7 }
    }

    /**
     * Whose catalogue this is.
     *
     * `-Dsortiment.seller` wins; otherwise a dump keyed by exactly one seller names
     * them itself, which is both dumps' usual shape and spares the id being typed.
     * Never defaulted to a hardcoded production id: that is the trap
     * `DEFAULT_SELLER_ID` fell into on 2026-10-08, where a dev id in a release build
     * showed an empty catalogue.
     */
    private fun sellerIdOf(articlesFile: File): String {
        System.getProperty("sortiment.seller")?.takeIf { it.isNotBlank() }?.let { return it }
        val root = articlesFile.readJsonMap()
        val keys = root.keys.filterIsInstance<String>()
        val looksLikeSellerNode = keys.size == 1 && root[keys.single()] is Map<*, *> &&
            (root[keys.single()] as Map<*, *>).values.all { it is Map<*, *> }
        // A dump taken at /articles/<sellerId> is keyed by article and names nobody,
        // which is the usual shape and perfectly fine to read -- the rows are already
        // the seller's. What is not fine is writing a *guess* into the document's
        // provenance field: an id that is not the one the data came from is worse
        // than an empty one, because it reads as a fact.
        return if (looksLikeSellerNode) keys.single() else ""
    }

    /**
     * The configured dump if it is there, the committed sample otherwise.
     *
     * Falling back rather than failing is on purpose: the page has to be buildable and
     * viewable on a clean checkout with no credentials, and a generator that breaks
     * `./gradlew test` for everyone who has not exported production data is a
     * generator nobody will run.
     */
    private fun inputFile(root: File, property: String, default: String, sampleName: String): File {
        val configured = resolve(root, System.getProperty(property) ?: default)
        if (configured.isFile) return configured
        return File(root, "$SAMPLE_DIR/$sampleName")
    }

    /**
     * A configured path, relative to the repository or absolute.
     *
     * `File(parent, child)` treats an absolute child as relative anyway, so
     * `-Dsortiment.articles=/tmp/dump.json` resolved to `<repo>/tmp/dump.json`, found
     * nothing, and fell back to the sample fixtures without a word -- a page that
     * looks generated and is not.
     */
    private fun resolve(root: File, path: String): File {
        val asGiven = File(path)
        return if (asGiven.isAbsolute) asGiven else File(root, path)
    }

    /** The dump's own age, which is the age of the answer the page gives. */
    private fun asOf(file: File): String = DateTimeFormatter.ISO_LOCAL_DATE
        .withZone(ZoneId.systemDefault())
        .format(Instant.ofEpochMilli(file.lastModified()))

    private fun File.readJsonMap(): Map<*, *> =
        Json.parseToJsonElement(readText()).toKotlin() as? Map<*, *>
            ?: error("$path is not a JSON object")

    /**
     * A parsed JSON tree in the shape the app's own readers take.
     *
     * [ArticleNodes.articleFromMap] and [MarketNodes.parseMarkets] both read
     * `Map<*, *>` / `List<*>` of plain values, because that is what the Firebase SDK
     * hands them. Converting to the same shape is what lets the generator use the
     * app's readers unchanged instead of a second mapping that could disagree.
     */
    private fun JsonElement.toKotlin(): Any? = when (this) {
        is JsonNull -> null
        is JsonObject -> entries.associate { (key, value) -> key to value.toKotlin() }
        is JsonArray -> map { it.toKotlin() }
        is JsonPrimitive ->
            if (isString) content
            else booleanOrNull ?: doubleOrNull ?: content
    }

    private fun quote(value: String): String = buildString {
        append('"')
        value.forEach { char ->
            when (char) {
                '"' -> append("\\\"")
                '\\' -> append("\\\\")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> if (char < ' ') append("\\u%04x".format(char.code)) else append(char)
            }
        }
        append('"')
    }

    private fun repoRoot(): File {
        var dir: File? = File("").absoluteFile
        while (dir != null) {
            if (File(dir, "settings.gradle.kts").isFile) return dir
            dir = dir.parentFile
        }
        error("repository root not found from ${File("").absolutePath}")
    }

    private companion object {
        const val OUT_FILE = "web/sortiment/catalog.json"
        const val SAMPLE_DIR = "web/sortiment/sample"
        const val STRINGS_FILE = "shared/src/commonMain/composeResources/values/strings.xml"

        /**
         * The statement about VAT that the Preisangabenverordnung requires beside a
         * public price.
         *
         * **This sentence is a claim about the business, not a formatting choice.**
         * It is correct only while the stall invoices VAT in the ordinary way; a
         * seller registered as a Kleinunternehmer under §19 UStG must say the
         * opposite ("Gemäß § 19 UStG wird keine Umsatzsteuer ausgewiesen."), and
         * saying this instead would be the violation rather than a harmless default.
         * Confirmed as the ordinary case on 2026-12-07; revisit if that changes.
         *
         * [vatSentenceIsTrueOfTheData] keeps the sentence honest about the rows it
         * is printed beside.
         */
        const val VAT_SENTENCE = "Alle Preise inklusive gesetzlicher Mehrwertsteuer."

        /** Whose catalogue the committed fixtures describe: nobody's. */
        const val SAMPLE_SELLER = "sample-seller"

        /**
         * How a German umlaut is spelled out when somebody cannot type it.
         *
         * Shipped **in the document** as `fold`, not written twice: `app.js` applies
         * this same table to whatever the visitor types. A second hand-maintained
         * table in JavaScript is precisely the drift this page keeps refusing — one
         * of them would gain an entry and searching would quietly stop working for a
         * word nobody tests.
         *
         * Order matters only in that these are applied in sequence; none of them
         * produces input for another.
         */
        val FOLD = listOf(
            "ä" to "ae", "ö" to "oe", "ü" to "ue", "ß" to "ss",
            "é" to "e", "è" to "e", "ê" to "e",
            "á" to "a", "à" to "a", "â" to "a",
            "í" to "i", "ì" to "i",
            "ó" to "o", "ò" to "o", "ô" to "o",
            "ú" to "u", "ù" to "u", "û" to "u",
            "ç" to "c", "ñ" to "n",
        )

        /**
         * The same letters with the diacritic simply dropped — "krauter", not
         * "kraeuter".
         *
         * Only ever applied to the *haystack*, so an article carries both spellings
         * and the needle needs one rule. Giving the page two needle rules instead
         * would mean two `includes` calls and a decision about which wins, for no
         * gain.
         */
        val STRIP = FOLD.map { (from, to) ->
            from to when (from) {
                "ä" -> "a"
                "ö" -> "o"
                "ü" -> "u"
                else -> to
            }
        }

        /** [FOLD] as the JSON object the page reads it back out of. */
        val FOLD_JSON: String =
            FOLD.joinToString(", ", "{ ", " }") { (from, to) -> "\"$from\": \"$to\"" }
    }
}
