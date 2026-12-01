package com.example.vocards.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthMessagesTest {
    @Test
    fun networkWinsOverEverything() =
        assertTrue(authErrorMessageFor("ERROR_WRONG_PASSWORD", "x", true).contains("internet"))

    @Test
    fun wrongPasswordAndUnknownUserShareOneMessage() {
        val a = authErrorMessageFor("ERROR_WRONG_PASSWORD", null, false)
        assertEquals(a, authErrorMessageFor("ERROR_INVALID_CREDENTIAL", null, false))
        assertEquals(a, authErrorMessageFor("ERROR_USER_NOT_FOUND", null, false))
    }

    @Test
    fun existingEmailPointsToSignIn() =
        assertTrue(authErrorMessageFor("ERROR_EMAIL_ALREADY_IN_USE", null, false).contains("Sign in"))

    @Test
    fun missingConfigurationIsExplained() =
        assertTrue(authErrorMessageFor(null, "CONFIGURATION_NOT_FOUND", false).contains("not enabled"))

    @Test
    fun unknownErrorFallsBackToRawOrGeneric() {
        assertEquals("boom", authErrorMessageFor(null, "boom", false))
        assertTrue(authErrorMessageFor(null, null, false).contains("try again"))
    }
}
