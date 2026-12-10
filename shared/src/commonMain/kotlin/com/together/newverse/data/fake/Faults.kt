package com.together.newverse.data.fake

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onStart

/** How a faulted area answers (doc/guides/testing.md, "Fault injection"). */
enum class FaultKind(val key: String) {
    /** As a read or write the rules refuse. */
    DENIED("denied"),

    /** As a device without a connection: the call fails. */
    OFFLINE("offline"),

    /** Answers, but only after [Faults.SLOW_MS]: for loading states. */
    SLOW("slow"),
}

/** The repositories a fault can be put on. [ALL] covers every area not named on its own. */
enum class FaultArea(val key: String) {
    ARTICLES("articles"),
    ORDERS("orders"),
    PROFILE("profile"),
    MARKETS("markets"),
    BRAND("brand"),
    ALL("all"),
}

/** What a faulted call fails with. The messages are the ones Firebase gives. */
class FakeFaultException(val kind: FaultKind, val area: FaultArea) : Exception(
    when (kind) {
        FaultKind.DENIED -> "Permission denied (fake fault on ${area.key})"
        else -> "Client is offline (fake fault on ${area.key})"
    }
)

/**
 * Faults put on the fake backend at launch, for error analysis that cannot be
 * forced reliably against Firebase: `fault=orders:denied,articles:slow`. Applied by
 * the decorators in `FaultyRepositories.kt`; the fakes themselves stay unaware.
 */
class Faults(val rules: Map<FaultArea, FaultKind>) {

    fun kindFor(area: FaultArea): FaultKind? = rules[area] ?: rules[FaultArea.ALL]

    val isEmpty: Boolean get() = rules.isEmpty()

    /** A one-shot call in [area]: fails or waits as the fault says, else runs [block]. */
    suspend fun <T> call(area: FaultArea, block: suspend () -> Result<T>): Result<T> =
        when (val kind = kindFor(area)) {
            null -> block()
            FaultKind.SLOW -> { delay(SLOW_MS); block() }
            else -> Result.failure(FakeFaultException(kind, area))
        }

    /** A live read in [area]: ends with the fault's exception, or starts late. */
    fun <T> flow(area: FaultArea, source: Flow<T>): Flow<T> =
        when (val kind = kindFor(area)) {
            null -> source
            FaultKind.SLOW -> source.onStart { delay(SLOW_MS) }
            else -> flow { throw FakeFaultException(kind, area) }
        }

    /** As written on the launch line, for the fake-mode frame. */
    override fun toString(): String = rules.entries.joinToString(",") { (area, kind) -> "${area.key}:${kind.key}" }

    companion object {
        /** Long enough to see and screenshot a loading state, short enough to wait out. */
        const val SLOW_MS = 4_000L

        val NONE = Faults(emptyMap())

        /** Reads `area:kind[,area:kind…]`. Parts it does not understand are dropped. */
        fun parse(text: String?): Faults {
            if (text.isNullOrBlank()) return NONE
            val rules = text.split(',').mapNotNull { part ->
                val (areaKey, kindKey) = part.trim().split(':').takeIf { it.size == 2 } ?: return@mapNotNull null
                val area = FaultArea.entries.firstOrNull { it.key == areaKey.trim().lowercase() }
                val kind = FaultKind.entries.firstOrNull { it.key == kindKey.trim().lowercase() }
                if (area == null || kind == null) null else area to kind
            }.toMap()
            return Faults(rules)
        }
    }
}
