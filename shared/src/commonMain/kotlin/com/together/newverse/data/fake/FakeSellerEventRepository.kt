package com.together.newverse.data.fake

import com.together.newverse.domain.model.SellerEvent
import com.together.newverse.domain.model.SellerEventType
import com.together.newverse.domain.repository.SellerEventRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlin.time.Clock

/**
 * Fake SellerEventRepository, for unit tests and the apps in fake mode. Keeps the
 * log in memory, newest last, like the real node's push order.
 */
class FakeSellerEventRepository : SellerEventRepository {

    private val events = MutableStateFlow<List<SellerEvent>>(emptyList())
    private var nextId = 0

    var shouldFailLogEvent = false
    var failureMessage = "Test error"

    /** Everything logged so far, for assertions. */
    val logged: List<SellerEvent> get() = events.value

    fun setEvents(list: List<SellerEvent>) {
        events.value = list
    }

    override suspend fun logEvent(
        sellerId: String,
        type: SellerEventType,
        buyerId: String,
        firebaseUserId: String,
        buyerName: String,
        buyerEmail: String,
        cancelledOrderCount: Int,
        details: String,
    ): Result<SellerEvent> {
        if (shouldFailLogEvent) return Result.failure(Exception(failureMessage))
        val now = Clock.System.now()
        val event = SellerEvent(
            id = "event-${nextId++}",
            sellerId = sellerId,
            type = type,
            buyerId = buyerId,
            firebaseUserId = firebaseUserId,
            buyerName = buyerName,
            buyerEmail = buyerEmail,
            timestamp = now.toEpochMilliseconds(),
            timestampIso = now.toString(),
            cancelledOrderCount = cancelledOrderCount,
            details = details,
        )
        events.update { it + event }
        return Result.success(event)
    }

    override fun observeEvents(sellerId: String, limit: Int): Flow<List<SellerEvent>> =
        events.map { all -> all.filter { it.sellerId == sellerId }.takeLast(limit) }
}
