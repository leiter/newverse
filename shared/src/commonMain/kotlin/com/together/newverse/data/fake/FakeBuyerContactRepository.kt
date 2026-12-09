package com.together.newverse.data.fake

import com.together.newverse.domain.model.BuyerContact
import com.together.newverse.domain.repository.BuyerContactRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/**
 * Fake BuyerContactRepository, for unit tests and the apps in fake mode. Contacts
 * and blocks are kept per buyer in memory.
 */
class FakeBuyerContactRepository : BuyerContactRepository {

    private val contacts = MutableStateFlow<Map<String, List<BuyerContact>>>(emptyMap())
    private val blocked = MutableStateFlow<Map<String, Set<String>>>(emptyMap())

    var shouldFail = false
    var failureMessage = "Test error"

    fun setContacts(buyerId: String, list: List<BuyerContact>) {
        contacts.update { it + (buyerId to list) }
    }

    private fun failOr(block: () -> Unit): Result<Unit> =
        if (shouldFail) Result.failure(Exception(failureMessage)) else Result.success(block())

    override fun observeContacts(buyerId: String): Flow<List<BuyerContact>> =
        contacts.map { it[buyerId].orEmpty() }

    override suspend fun addContact(buyerId: String, contact: BuyerContact): Result<Unit> = failOr {
        contacts.update { all ->
            val current = all[buyerId].orEmpty().filterNot { it.userId == contact.userId }
            all + (buyerId to current + contact)
        }
    }

    override suspend fun removeContact(buyerId: String, contactUserId: String): Result<Unit> = failOr {
        contacts.update { all -> all + (buyerId to all[buyerId].orEmpty().filterNot { it.userId == contactUserId }) }
    }

    override suspend fun blockContact(buyerId: String, contactUserId: String): Result<Unit> = failOr {
        blocked.update { all -> all + (buyerId to all[buyerId].orEmpty() + contactUserId) }
    }

    override suspend fun unblockContact(buyerId: String, contactUserId: String): Result<Unit> = failOr {
        blocked.update { all -> all + (buyerId to all[buyerId].orEmpty() - contactUserId) }
    }

    override fun observeBlockedContacts(buyerId: String): Flow<List<String>> =
        blocked.map { it[buyerId].orEmpty().toList() }
}
