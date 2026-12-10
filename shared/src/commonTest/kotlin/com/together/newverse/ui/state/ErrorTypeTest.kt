package com.together.newverse.ui.state

import kotlin.test.Test
import kotlin.test.assertEquals

class ErrorTypeTest {
    @Test
    fun aRefusedReadIsAuthorisation() {
        assertEquals(ErrorType.AUTHORIZATION, ErrorType.of(Exception("Permission denied")))
        assertEquals(ErrorType.AUTHORIZATION, ErrorType.of(Exception("Firebase: PERMISSION_DENIED")))
    }

    @Test
    fun aMissingConnectionIsNetwork() {
        assertEquals(ErrorType.NETWORK, ErrorType.of(Exception("Client is offline")))
        assertEquals(ErrorType.NETWORK, ErrorType.of(RuntimeException("wrapped", Exception("Network error"))))
    }

    @Test
    fun anythingElseIsGeneral() {
        assertEquals(ErrorType.GENERAL, ErrorType.of(IllegalStateException()))
        assertEquals(ErrorType.GENERAL, ErrorType.of(Exception("boom")))
    }
}
