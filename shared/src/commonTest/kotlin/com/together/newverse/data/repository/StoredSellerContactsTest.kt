package com.together.newverse.data.repository

import com.together.newverse.domain.model.ContactChannel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class StoredSellerContactsTest {

    private fun row(channel: String, value: String? = null, label: String = "") =
        buildMap<String, Any?> {
            put("channel", channel)
            if (value != null) put("value", value)
            put("label", label)
        }

    @Test
    fun `an in-app row survives the round trip although it stores no value`() {
        // The regression this file exists for. The row was written, accepted by the
        // rules, and then dropped on the way back in, so the seller added a contact
        // the buyer could never see.
        val parsed = parseStoredContacts(listOf(row("IN_APP_MESSAGE", value = "")))
        assertEquals(1, parsed.size)
        assertEquals(ContactChannel.IN_APP_MESSAGE, parsed.single().channel)
        assertTrue(parsed.single().isUsable)
    }

    @Test
    fun `an in-app row with no value field at all is still read`() {
        // Absent and blank are the same statement about a channel that has no value.
        val parsed = parseStoredContacts(listOf(row("IN_APP_MESSAGE")))
        assertEquals(1, parsed.size)
    }

    @Test
    fun `a blank value still drops every channel that is its value`() {
        for (channel in ContactChannel.entries.filterNot { it.opensInApp }) {
            assertEquals(
                emptyList(),
                parseStoredContacts(listOf(row(channel.name, value = ""))),
                "${channel.name} is unreachable with no value and must not be shown"
            )
        }
    }

    @Test
    fun `a channel this version does not know is dropped rather than guessed at`() {
        assertEquals(
            emptyList(),
            parseStoredContacts(listOf(row("CARRIER_PIGEON", value = "+49123")))
        )
    }

    @Test
    fun `a sparse list arrives from RTDB as a map keyed by index`() {
        val parsed = parseStoredContacts(
            mapOf("0" to row("PHONE", "+4930123"), "2" to row("IN_APP_MESSAGE", ""))
        )
        assertEquals(2, parsed.size)
    }

    @Test
    fun `anything that is not a list or a map reads as no contacts`() {
        assertEquals(emptyList(), parseStoredContacts(null))
        assertEquals(emptyList(), parseStoredContacts("not a list"))
        assertEquals(emptyList(), parseStoredContacts(listOf("not a row")))
    }

    @Test
    fun `the label is kept and defaults to empty rather than failing`() {
        assertEquals("Büro", parseStoredContacts(listOf(row("PHONE", "+4930123", "Büro"))).single().label)
        assertEquals(
            "",
            parseStoredContacts(listOf(mapOf("channel" to "PHONE", "value" to "+4930123")))
                .single().label
        )
    }
}
