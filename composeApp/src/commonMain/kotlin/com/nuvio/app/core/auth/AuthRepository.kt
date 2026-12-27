package com.nuvio.app.core.auth

import co.touchlab.kermit.Logger
import com.nuvio.app.core.network.NetworkStatusRepository
import com.nuvio.app.core.network.SupabaseProvider
import com.nuvio.app.core.storage.LocalAccountDataCleaner
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.auth.status.SessionSource
import io.github.jan.supabase.auth.status.SessionStatus
import io.github.jan.supabase.auth.user.UserSession
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.functions.functions
import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withTimeout
import kotlin.time.Clock
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
import nuvio.composeapp.generated.resources.*
import org.jetbrains.compose.resources.getString

object AuthRepository {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val log = Logger.withTag("AuthRepository")
    private val lifecycleLock = SynchronizedObject()
    private var initialized = false
    private var sessionStatusJob: Job? = null
    private var refreshJob: Job? = null
    private var restorationJob: Job? = null
    private val coordinator = AuthSessionCoordinator(SupabaseAuthSessionPort) { message -> log.i { message } }
    val state = coordinator.state
    val error = coordinator.error
    /** See [AuthSessionCoordinator.signingOut]. */
    val signingOut = coordinator.signingOut

    fun initialize() = synchronized(lifecycleLock) {
        if (initialized) return
        initialized = true
        coordinator.initialize()
        restorationJob = scope.launch {
            try {
                coordinator.restoreStoredSession()
            } catch (error: CancellationException) {
                throw error
            } catch (_: Throwable) {
                log.i { "auth session restoration unavailable" }
            }
        }
        sessionStatusJob = scope.launch {
            SupabaseProvider.client.auth.sessionStatus.collect { status ->
                when (status) {
                    is SessionStatus.Authenticated -> {
                        val session = status.session.owned() ?: return@collect
                        val source = status.source
                        val external = source is SessionSource.External ||
                            (source is SessionSource.SignIn && source.provider != Email)
                        coordinator.authenticated(session, external)
                    }
                    is SessionStatus.NotAuthenticated -> coordinator.notAuthenticated(SupabaseAuthSessionPort.currentSession() != null)
                    is SessionStatus.Initializing -> coordinator.initializing()
                    is SessionStatus.RefreshFailure -> coordinator.refreshFailure()
                }
            }
        }
        refreshJob = scope.launch {
            while (isActive) {
                delay(30_000)
                try {
                    coordinator.refreshDue(Clock.System.now().toEpochMilliseconds())
                } catch (error: CancellationException) {
                    throw error
                } catch (_: Throwable) {
                    log.i { "auth scheduled refresh unavailable" }
                }
            }
        }
    }

    @OptIn(ExperimentalUuidApi::class)
    fun signInAnonymously() {
        val epoch = coordinator.beginAnonymous()
        scope.launch { coordinator.completeAnonymous(epoch, Uuid.random().toString()) }
    }

    suspend fun signUpWithEmail(email: String, password: String) =
        coordinator.login(email, password, true, getString(Res.string.auth_sign_up_failed), ::explainSignInFailure)

    suspend fun signInWithEmail(email: String, password: String) =
        coordinator.login(email, password, false, getString(Res.string.auth_sign_in_failed), ::explainSignInFailure)

    /** Null keeps the plain "Sign-in failed" for what cannot be told apart. */
    private suspend fun explainSignInFailure(error: Throwable): String? {
        val problem = signInProblem(error) { NetworkStatusRepository.isConnectionLost() }
        log.w { "sign-in problem=$problem status=${error.restStatus()}" }
        val message = when (problem) {
            SignInProblem.WrongCredentials -> Res.string.auth_problem_wrong_credentials
            SignInProblem.EmailNotConfirmed -> Res.string.auth_problem_email_not_confirmed
            SignInProblem.AlreadyRegistered -> Res.string.auth_problem_already_registered
            SignInProblem.WeakPassword -> Res.string.auth_problem_weak_password
            SignInProblem.TooManyTries -> Res.string.auth_problem_too_many_tries
            SignInProblem.ServerTrouble -> Res.string.auth_problem_server_trouble
            SignInProblem.Offline -> Res.string.auth_problem_offline
            SignInProblem.ServerUnreachable -> Res.string.auth_problem_server_unreachable
            SignInProblem.Unknown -> return null
        }
        return getString(message)
    }

    suspend fun signOut() = coordinator.signOut(getString(Res.string.auth_sign_out_failed))

    suspend fun prepareForServerSwitch() = coordinator.signOut(getString(Res.string.auth_sign_out_failed), serverSwitch = true)

    fun reinitialize() = synchronized(lifecycleLock) {
        sessionStatusJob?.cancel()
        refreshJob?.cancel()
        restorationJob?.cancel()
        sessionStatusJob = null
        refreshJob = null
        restorationJob = null
        initialized = false
        initialize()
    }

    suspend fun signOutIfSessionInvalid(error: Throwable, source: String): Boolean {
        if (!looksInvalidSession(error)) return false
        // A request failure has no session provenance. Revalidate our current captured token,
        // never refresh/clear whatever happens to be in the SDK using the old request's cause.
        coordinator.refreshFailure()
        return state.value is AuthState.Unauthenticated
    }

    internal suspend fun importExternalSession(session: UserSession): Result<Unit> {
        val owned = session.owned() ?: return Result.failure(IllegalArgumentException("External session has no identity"))
        return coordinator.importExternalSession(owned, getString(Res.string.auth_sign_in_failed))
    }

    internal suspend fun officialAccessToken(session: UserSession, refresh: Boolean): String? =
        session.owned()?.let { coordinator.accessToken(it, refresh) }

    suspend fun deleteAccount() = coordinator.deleteAccount(getString(Res.string.auth_account_deletion_failed))
    fun clearError() = coordinator.clearError()
}

private object SupabaseAuthSessionPort : AuthSessionPort {
    override fun currentSession() = SupabaseProvider.client.auth.currentSessionOrNull()?.owned()
    override suspend fun loadStoredSession() = SupabaseProvider.client.auth.sessionManager.loadSession()?.owned()
    override fun loadAnonymousId() = AuthStorage.loadAnonymousUserId()
    override fun saveAnonymousId(id: String) = AuthStorage.saveAnonymousUserId(id)
    override fun clearAnonymousId() = AuthStorage.clearAnonymousUserId()
    override fun wipeAccountData() = LocalAccountDataCleaner.wipe()
    override suspend fun login(email: String, password: String, signUp: Boolean): OwnedAuthSession? {
        return StatelessAuthRequests(SupabaseProvider.client).login(email, password, signUp)?.owned()
    }
    override suspend fun signOut() {
        val client = SupabaseProvider.client
        client.auth.currentSessionOrNull()?.accessToken?.let {
            withTimeout(10_000) { StatelessAuthRequests(client).signOut(it) }
        }
    }
    override suspend fun clearSession() = SupabaseProvider.client.auth.clearSession()
    override suspend fun deleteAccount() { SupabaseProvider.client.functions.invoke("delete-account") }
    override suspend fun validate(session: OwnedAuthSession): SessionValidation = try {
        val user = withTimeout(10_000) { StatelessAuthRequests(SupabaseProvider.client).user(session.accessToken) }
        if (user.id == session.userId) SessionValidation.Valid else SessionValidation.Unavailable
    } catch (error: Throwable) {
        if (error is CancellationException && error !is kotlinx.coroutines.TimeoutCancellationException) throw error
        if (looksInvalidSession(error)) SessionValidation.NeedsRefresh else SessionValidation.Unavailable
    }
    override suspend fun refresh(session: OwnedAuthSession): OwnedAuthSession =
        withTimeout(10_000) { StatelessAuthRequests(SupabaseProvider.client).refresh(session.refreshToken) }.owned()
            ?: throw IllegalStateException("Refresh has no identity")
    override suspend fun importSession(session: OwnedAuthSession) {
        SupabaseProvider.client.auth.importSession(session.payload as UserSession, autoRefresh = false)
    }
    override fun isDefinitiveRefreshRejection(error: Throwable): Boolean =
        refreshOutcomeForStatus(error.restStatus()) == OfficialRefreshOutcome.Rejected
}

private fun UserSession.owned(): OwnedAuthSession? {
    val user = user ?: return null
    if (user.id.isBlank() || accessToken.isBlank() || refreshToken.isBlank()) return null
    return OwnedAuthSession(user.id, user.email, accessToken, refreshToken, this, expiresAt.toEpochMilliseconds())
}

private fun Throwable.restStatus(): Int? =
    generateSequence(this as Throwable?) { it.cause }.mapNotNull {
        when (it) { is AuthHttpFailure -> it.status; is RestException -> it.statusCode; else -> null }
    }.firstOrNull()

private fun looksInvalidSession(error: Throwable): Boolean {
    if (error.restStatus() in listOf(401, 403)) return true
    if (generateSequence(error as Throwable?) { it.cause }.filterIsInstance<AuthHttpFailure>().any { it.invalidSession }) return true
    val rest = generateSequence(error as Throwable?) { it.cause }.filterIsInstance<RestException>().firstOrNull()
    val message = listOf(error.message, rest?.error, rest?.description).joinToString(" ").lowercase()
    return ("jwt" in message && listOf("invalid", "expired", "malformed").any { it in message }) ||
        ("user" in message && listOf("does not exist", "not found", "deleted").any { it in message })
}
