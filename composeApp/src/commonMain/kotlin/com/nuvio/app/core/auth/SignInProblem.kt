package com.nuvio.app.core.auth

/** Why signing in or up did not work, as far as it can be told apart for the person trying. */
internal enum class SignInProblem {
    WrongCredentials,
    EmailNotConfirmed,
    AlreadyRegistered,
    WeakPassword,
    TooManyTries,
    ServerTrouble,
    Offline,
    ServerUnreachable,
    Unknown,
}

/**
 * @param isOffline asked only when no answer came back from the server, because it takes a request of
 *   its own.
 */
internal suspend fun signInProblem(error: Throwable, isOffline: suspend () -> Boolean): SignInProblem {
    val http = generateSequence(error as Throwable?) { it.cause }.take(8).filterIsInstance<AuthHttpFailure>().firstOrNull()
    if (http != null) {
        return when {
            http.code == "email_not_confirmed" -> SignInProblem.EmailNotConfirmed
            http.code in setOf("user_already_exists", "email_exists") -> SignInProblem.AlreadyRegistered
            http.code == "weak_password" -> SignInProblem.WeakPassword
            http.code in setOf("invalid_credentials", "invalid_grant") -> SignInProblem.WrongCredentials
            http.status == 429 -> SignInProblem.TooManyTries
            http.status >= 500 -> SignInProblem.ServerTrouble
            else -> SignInProblem.Unknown
        }
    }
    // Our own checks on a reply that did arrive.
    if (error is IllegalStateException || error is IllegalArgumentException) return SignInProblem.Unknown
    return if (isOffline()) SignInProblem.Offline else SignInProblem.ServerUnreachable
}
