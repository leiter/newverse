package com.together.newverse.ui.state

import com.together.newverse.ui.kit.PillTone
import kotlin.test.Test
import kotlin.test.assertEquals

class OrderStandingTest {
    @Test
    fun followsThePickupDayThenTheDeadline() {
        assertEquals(OrderStanding.PICKED_UP, OrderStanding.of(-1, canEdit = false))
        assertEquals(OrderStanding.TODAY, OrderStanding.of(0, canEdit = false))
        assertEquals(OrderStanding.TOMORROW, OrderStanding.of(1, canEdit = true))
        assertEquals(OrderStanding.SOON, OrderStanding.of(3, canEdit = true))
        assertEquals(OrderStanding.EDITABLE, OrderStanding.of(4, canEdit = true))
        assertEquals(OrderStanding.SCHEDULED, OrderStanding.of(4, canEdit = false))
    }

    @Test
    fun theToneMatchesWhatTheRowShowedBefore() {
        assertEquals(PillTone.Neutral, OrderStanding.PICKED_UP.tone)
        assertEquals(PillTone.Highlight, OrderStanding.TODAY.tone)
        assertEquals(PillTone.Urgent, OrderStanding.TOMORROW.tone)
        assertEquals(PillTone.Primary, OrderStanding.SCHEDULED.tone)
    }
}
