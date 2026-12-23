package com.nuvio.app.core.auth

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class SignInProblemTest {
    private suspend fun problem(error: Throwable, offline: Boolean = false) = signInProblem(error) { offline }

    @Test
    fun theServersAnswerNamesTheProblem() = runTest {
        assertEquals(SignInProblem.WrongCredentials, problem(AuthHttpFailure(400, false, "invalid_credentials")))
        assertEquals(SignInProblem.EmailNotConfirmed, problem(AuthHttpFailure(400, false, "email_not_confirmed")))
        assertEquals(SignInProblem.AlreadyRegistered, problem(AuthHttpFailure(422, false, "user_already_exists")))
        assertEquals(SignInProblem.TooManyTries, problem(AuthHttpFailure(429, false, "over_request_rate_limit")))
        assertEquals(SignInProblem.ServerTrouble, problem(AuthHttpFailure(503, false)))
    }

    @Test
    fun anAnswerNobodyRecognisesClaimsNothing() = runTest {
        assertEquals(SignInProblem.Unknown, problem(AuthHttpFailure(400, false, "captcha_failed"), offline = true))
        assertEquals(SignInProblem.Unknown, problem(IllegalStateException("Invalid auth response"), offline = true))
    }

    @Test
    fun noAnswerIsTheConnectionOrTheServer() = runTest {
        assertEquals(SignInProblem.Offline, problem(RuntimeException("connect"), offline = true))
        assertEquals(SignInProblem.ServerUnreachable, problem(RuntimeException("connect"), offline = false))
    }
}
