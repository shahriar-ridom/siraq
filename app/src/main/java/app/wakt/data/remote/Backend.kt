package app.wakt.data.remote

import app.wakt.BuildConfig
import app.wakt.data.preferences.UserPreferencesRepository
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.annotations.SupabaseInternal
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.status.SessionStatus
import io.github.jan.supabase.auth.user.UserInfo
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest
import io.ktor.client.plugins.HttpResponseValidator
import io.ktor.client.statement.request
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.ExperimentalTime

class BackendNotConfiguredException : IllegalStateException("Squads server isn't configured in this build")

/** The account on this phone is fine, but the server couldn't renew it just now. Worth another try. */
class SessionUnavailableException : IOException("The session couldn't be renewed")

/** The server ended a Google sign-in for good; only the person can start a new one. */
class SignInNeededException : IllegalStateException("Signed out by the server")

/**
 * The Supabase client, or nothing when the build has no project configured. Everything that
 * isn't squads works without it; Room stays the source of truth either way.
 */
@Singleton
class Backend @Inject constructor(private val preferences: UserPreferencesRepository) {
    @OptIn(SupabaseInternal::class)
    val client: SupabaseClient? =
        if (BuildConfig.SUPABASE_URL.isBlank() || BuildConfig.SUPABASE_PUBLISHABLE_KEY.isBlank()) null
        else createSupabaseClient(BuildConfig.SUPABASE_URL, BuildConfig.SUPABASE_PUBLISHABLE_KEY) {
            install(Auth)
            install(Postgrest)
            httpConfig {
                // The library drops the session on any refusal below 500. "Too many requests" is
                // about the network the phone is on, not the account: treat it as a bad connection.
                HttpResponseValidator {
                    validateResponse { r ->
                        if (r.status.value == 429 && r.request.url.encodedPath.endsWith("/token")) throw IOException("Too many requests")
                    }
                }
            }
        }

    val isConfigured: Boolean get() = client != null

    fun requireClient(): SupabaseClient = client ?: throw BackendNotConfiguredException()

    private val mutex = Mutex()

    /**
     * The account this phone syncs to. An anonymous one is created on first use; no email or phone
     * is ever asked for. It is only ever created when the phone has no account at all: a session
     * that can't be renewed right now (no signal, a slow server) stays, and this throws instead.
     */
    suspend fun userId(): String = mutex.withLock {
        val auth = requireClient().auth
        currentUser()?.let { return it.id }
        if (auth.sessionManager.loadSession() != null) throw SessionUnavailableException()
        if (preferences.hasGoogleAccount()) throw SignInNeededException()
        auth.signInAnonymously()
        return checkNotNull(auth.currentUserOrNull()).id
    }

    /** The account in use, renewed if it had run out, or null when there is none to use right now. */
    @OptIn(ExperimentalTime::class)
    suspend fun currentUser(): UserInfo? {
        val auth = client?.auth ?: return null
        withTimeoutOrNull(LOAD_MS) { auth.awaitInitialization() }
        // Leaving the app puts the library back to "initializing" until the next time it is opened,
        // so background work has to load the session itself.
        if (auth.sessionStatus.value is SessionStatus.Initializing && !auth.isAutoRefreshRunning) auth.loadFromStorage()
        withTimeoutOrNull(RENEW_MS) { auth.awaitInitialization() }
        val session = auth.currentSessionOrNull() ?: return null
        // The renewal timer stands still while the phone sleeps, so it can be late.
        if (session.expiresAt.toEpochMilliseconds() <= System.currentTimeMillis()) {
            try {
                auth.refreshCurrentSession()
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                return null
            }
        }
        return auth.currentUserOrNull()
    }

    /** Whose phone this is, connection or not: the account in use or the one stored here. */
    suspend fun userIdOrNull(): String? {
        val auth = client?.auth ?: return null
        return (auth.currentUserOrNull() ?: auth.sessionManager.loadSession()?.user)?.id
    }

    private companion object {
        const val LOAD_MS = 2_000L
        const val RENEW_MS = 25_000L
    }
}
