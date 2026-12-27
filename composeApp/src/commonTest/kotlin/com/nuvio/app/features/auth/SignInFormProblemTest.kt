package com.nuvio.app.features.auth

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class SignInFormProblemTest {
    @Test
    fun aShortPasswordStopsOnlyANewAccount() {
        assertNull(signInFormProblem(isSignUp = false, email = "a@b.c", password = "12345"))
        assertNotNull(signInFormProblem(isSignUp = true, email = "a@b.c", password = "12345"))
        assertNull(signInFormProblem(isSignUp = true, email = "a@b.c", password = "123456"))
    }

    @Test
    fun anEmptyFieldIsAlwaysSaid() {
        val nothing = assertNotNull(signInFormProblem(isSignUp = false, email = " ", password = "123456"))
        assertEquals(nothing, signInFormProblem(isSignUp = true, email = "a@b.c", password = ""))
        assertNotEquals(nothing, signInFormProblem(isSignUp = true, email = "a@b.c", password = "123"))
    }
}
