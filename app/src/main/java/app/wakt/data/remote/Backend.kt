package app.wakt.data.remote

import app.wakt.BuildConfig
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest
import javax.inject.Inject
import javax.inject.Singleton

class BackendNotConfiguredException : IllegalStateException("Squads server isn't configured in this build")

/**
 * The Supabase client, or nothing when the build has no project configured. Everything that
 * isn't squads works without it; Room stays the source of truth either way.
 */
@Singleton
class Backend @Inject constructor() {
    val client: SupabaseClient? =
        if (BuildConfig.SUPABASE_URL.isBlank() || BuildConfig.SUPABASE_PUBLISHABLE_KEY.isBlank()) null
        else createSupabaseClient(BuildConfig.SUPABASE_URL, BuildConfig.SUPABASE_PUBLISHABLE_KEY) {
            install(Auth)
            install(Postgrest)
        }

    val isConfigured: Boolean get() = client != null

    fun requireClient(): SupabaseClient = client ?: throw BackendNotConfiguredException()

    /** Anonymous account, created on first use; no email or phone is ever asked for. */
    suspend fun userId(): String {
        val auth = requireClient().auth
        auth.awaitInitialization()
        auth.currentUserOrNull()?.let { return it.id }
        auth.signInAnonymously()
        return checkNotNull(auth.currentUserOrNull()).id
    }

    /** Id of the signed-in account without creating one. */
    suspend fun userIdOrNull(): String? {
        val auth = client?.auth ?: return null
        auth.awaitInitialization()
        return auth.currentUserOrNull()?.id
    }
}
