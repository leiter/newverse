package com.together.newverse.data.fake

import com.together.newverse.domain.model.SectionKind
import com.together.newverse.domain.model.FeedSection
import com.together.newverse.domain.model.ScreenSpec
import com.together.newverse.domain.model.ActionLocation
import com.together.newverse.domain.model.ActionKind
import com.together.newverse.domain.model.SellerUiAction
import com.together.newverse.domain.model.AccessStatus
import com.together.newverse.domain.model.SellerArticle
import com.together.newverse.domain.repository.StoredDocument
import com.together.newverse.ui.brand.BrandIdentity
import com.together.newverse.data.brand.BundledBrands
import com.together.newverse.util.OrderDateUtils
import kotlin.time.Instant

/**
 * A named starting state for the apps in fake mode (doc/plans/humus-branch.md,
 * Phase 0b). Chosen at launch, e.g. `-backend fake -scenario sample`.
 *
 * These are small and built on [TestData]. The richer `firebase/fixtures/` trees
 * (busy week, legacy edges) come in with the snapshot import, which reads an RTDB
 * export into the fakes instead of restating it in Kotlin.
 */
enum class FakeScenario(val key: String) {
    /** The seller's catalogue and markets exist; nobody is signed in. */
    COLD_START("cold-start"),

    /**
     * Signed in and ready: the buy app as an approved buyer with a past order,
     * the sell app as the seller. Catalogue, markets and orders from [TestData].
     */
    SAMPLE("sample"),

    /**
     * [SAMPLE] under a second brand: its theme turns the brand green blue
     * ([FakeBackend.THEMED_PRIMARY]) and its identity renames the app
     * ([FakeBackend.THEMED_NAME]). Shows a brand switch end to end without writing
     * to Firebase.
     */
    THEMED("themed"),

    /**
     * [SAMPLE] with the seller's published rows in the buyer's bar
     * ([FakeBackend.PUBLISHED_ROWS]): a home announcement, a home message box under
     * it, a choice picker and two links (so they fold into a menu), and a composed
     * home ([FakeBackend.PUBLISHED_HOME]). Shows the bar's frame (`TopBarFrame`) and
     * the feed (`ScreenSpec`) without publishing anything to Firebase.
     */
    PUBLISHED("published"),

    /**
     * Seeded from an RTDB export instead of [TestData] ([SnapshotImport]): a
     * `/humus` capture or a `firebase/fixtures/` file, so a state seen in dev can be
     * replayed exactly. Chosen by the `snapshot` launch argument, not by its key.
     */
    SNAPSHOT("snapshot");

    companion object {
        val DEFAULT = SAMPLE
        fun of(key: String?): FakeScenario = entries.firstOrNull { it.key == key && it != SNAPSHOT } ?: DEFAULT
    }
}

/**
 * Every repository the apps read through, as fakes, seeded from one [FakeScenario].
 * Nothing in here talks to Firebase; what the app writes stays in memory until the
 * process ends.
 */
class FakeBackend private constructor(val scenario: FakeScenario) {

    val auth = FakeAuthRepository()
    val articles = FakeArticleRepository().apply { replayStored = true }
    val sellerArticles = FakeSellerArticleRepository()
    val sales = FakeSaleRepository()
    val stock = FakeStockRepository()
    val orders = FakeOrderRepository()
    val markets = FakeMarketRepository()
    val uiActions = FakeSellerUiActionRepository()
    val inbox = FakeSellerInboxRepository()
    val profiles = FakeProfileRepository()
    val storage = FakeStorageRepository()
    val invitations = FakeInvitationRepository()
    val events = FakeSellerEventRepository()
    val messages = FakeMessageRepository()
    val contacts = FakeBuyerContactRepository()
    val brand = FakeBrandRepository()
    val screens = FakeScreenSpecRepository()

    /** Faults put on chosen repositories at launch; see [Faults]. */
    var faults: Faults = Faults.NONE

    /** The file a [FakeScenario.SNAPSHOT] backend was seeded from. */
    var source: String? = null
        private set

    /** What the on-screen marker says, so a screenshot can't pass for real data. */
    val label: String
        get() = "FAKE · " + (source ?: scenario.key) + if (faults.isEmpty) "" else " · $faults"

    companion object {
        const val BUYER_ID = "fake-buyer"

        /** The [FakeScenario.THEMED] primary: a blue with the same contrast job as the green. */
        const val THEMED_PRIMARY = "#0B4F8A"

        /** The [FakeScenario.THEMED] brand name. */
        const val THEMED_NAME = "Probehof"

        /** The home [FakeScenario.PUBLISHED] has the seller compose: a note, the season's products, the catalogue. */
        val PUBLISHED_HOME = ScreenSpec(
            sections = listOf(
                FeedSection(id = "note", kind = SectionKind.NOTICE.name, title = "Hofladen am Samstag zu", body = "Diese Woche gibt es alles nur am Marktstand."),
                FeedSection(id = "season", kind = SectionKind.PRODUCTS.name, title = "Jetzt in Saison", source = "badge:SEASON", limit = 4),
                FeedSection(id = ScreenSpec.CATALOGUE_ID, kind = SectionKind.CATALOGUE.name),
            ),
        )

        /** What [FakeScenario.PUBLISHED] has the seller publish. */
        val PUBLISHED_ROWS: List<SellerUiAction> = listOf(
            SellerUiAction(
                id = "fake-announcement", kind = ActionKind.ANNOUNCE,
                value = "Diese Woche: erster Spargel vom Hof", location = ActionLocation.TOPBAR_HOME_TITLE,
            ),
            SellerUiAction(
                id = "fake-wishbox", kind = ActionKind.QUICK_MESSAGE,
                value = "Was soll nächste Woche dabei sein?", location = ActionLocation.TOPBAR_HOME_INPUT,
            ),
            SellerUiAction(
                id = "fake-choice", kind = ActionKind.CHOICE, value = "Welche Äpfel magst du?",
                location = ActionLocation.TOPBAR_HOME_CHOICE, options = listOf("Elstar", "Boskoop", "Topaz"),
            ),
            SellerUiAction(id = "fake-link-1", label = "Wünsche", value = "example.org/wuensche", location = ActionLocation.TOPBAR_HOME),
            SellerUiAction(id = "fake-link-2", label = "Rezepte", value = "example.org/rezepte", location = ActionLocation.TOPBAR_HOME),
        )

        /**
         * @param sellerId the seller this build is bound to, so the buy app finds
         *   the scenario's catalogue where it looks for it.
         * @param asSeller who [FakeScenario.SAMPLE] signs in: the seller in the sell
         *   app, a buyer in the buy app.
         */
        fun build(scenario: FakeScenario, sellerId: String, asSeller: Boolean): FakeBackend {
            require(scenario != FakeScenario.SNAPSHOT) { "a snapshot backend is built with fromSnapshot" }
            return FakeBackend(scenario).apply { seed(sellerId, asSeller) }
        }

        /**
         * A backend seeded from the RTDB export [json] ([SnapshotImport]).
         * @param name shown in the fake-mode label, e.g. the file name.
         * @param userId who is signed in; see [SnapshotImport.seed].
         */
        fun fromSnapshot(json: String, name: String, sellerId: String, asSeller: Boolean, userId: String? = null): FakeBackend =
            FakeBackend(FakeScenario.SNAPSHOT).apply {
                source = name
                val summary = SnapshotImport.seed(this, SnapshotImport.parse(json), sellerId, asSeller, userId)
                com.together.newverse.util.Log.w("FakeBackend") { "snapshot $name: $summary" }
            }
    }

    private fun seed(sellerId: String, asSeller: Boolean) {
        // No image URLs: TestData's point at example.com, and fake mode needs no network.
        val catalogue = TestData.sampleArticles.map { it.copy(imageUrl = "") }
        catalogue.forEach(articles::addStoredArticle)
        sellerArticles.setArticles(catalogue.map { SellerArticle(it) })
        markets.seed(sellerId, *TestData.sampleMarkets.toTypedArray())
        profiles.setSellerProfile(TestData.sampleSellerProfile.copy(id = sellerId))

        if (scenario == FakeScenario.THEMED) {
            val palette = BundledBrands.active.theme.palette.toMutableMap()
            palette["primary"] = palette.getValue("primary") + ("t40" to THEMED_PRIMARY)
            brand.theme.value = StoredDocument.Found(BundledBrands.active.theme.copy(id = "themed", palette = palette))
            brand.identity.value = StoredDocument.Found(
                BrandIdentity(
                    displayName = THEMED_NAME,
                    tagline = mapOf("de" to "Ein zweiter Hof, nur zur Probe", "en" to "A second farm, for trying out"),
                ),
            )
        }

        if (scenario == FakeScenario.COLD_START) return

        if (scenario == FakeScenario.PUBLISHED) {
            uiActions.seed(sellerId, *PUBLISHED_ROWS.toTypedArray())
            screens.screens.value = mapOf(ScreenSpec.HOME to StoredDocument.Found(PUBLISHED_HOME))
        }

        val orders = TestData.sampleOrders.map { order ->
            order.copy(
                sellerId = sellerId,
                buyerProfile = order.buyerProfile.copy(
                    id = if (order.buyerProfile.id == "buyer_1") BUYER_ID else order.buyerProfile.id,
                ),
            )
        }
        this.orders.setOrders(orders)

        if (asSeller) {
            auth.setCurrentUserId(sellerId)
            TestData.sampleBuyerProfiles.forEach { buyer ->
                profiles.setAccessStatus(sellerId, buyer.id, AccessStatus.APPROVED, buyer.displayName)
            }
        } else {
            auth.setCurrentUserId(BUYER_ID)
            profiles.currentBuyerId = BUYER_ID
            profiles.setAccessStatus(sellerId, BUYER_ID, AccessStatus.APPROVED, "Marco")
            profiles.setBuyerProfile(
                TestData.sampleBuyerProfiles[0].copy(
                    id = BUYER_ID,
                    placedOrderIds = orders
                        .filter { it.buyerProfile.id == BUYER_ID }
                        .associate {
                            OrderDateUtils.formatDateKey(Instant.fromEpochMilliseconds(it.pickUpDate)) to it.id
                        },
                ),
            )
        }
    }
}

/**
 * The fake backend this process runs on, or null for the real one. Set once, at
 * launch, before anything resolves a repository; debug builds only.
 */
object FakeBackendSession {
    var current: FakeBackend? = null
        private set

    fun start(backend: FakeBackend) {
        check(current == null) { "fake backend already selected for this process" }
        current = backend
    }
}
