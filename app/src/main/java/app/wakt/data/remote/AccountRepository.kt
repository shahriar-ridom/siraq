package app.wakt.data.remote

import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import app.wakt.BuildConfig
import app.wakt.R
import app.wakt.core.i18n.L10n
import app.wakt.data.preferences.UserPreferencesRepository
import app.wakt.di.ApplicationScope
import app.wakt.sync.SyncScheduler
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.exception.AuthErrorCode
import io.github.jan.supabase.auth.exception.AuthRestException
import io.github.jan.supabase.auth.providers.Google
import io.github.jan.supabase.auth.providers.builtin.IDToken
import io.github.jan.supabase.auth.status.SessionStatus
import io.github.jan.supabase.auth.user.UserInfo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonPrimitive
import java.security.MessageDigest
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/** Who this install is on the server. */
data class Account(
    /** False until the first sync creates the anonymous account (or with no backend). */
    val hasSession: Boolean = false,
    val google: Boolean = false,
    val email: String? = null,
    val name: String? = null,
    /** A Google sign-in the server no longer accepts: ask for it again rather than start over. */
    val ended: Boolean = false,
)

sealed interface SignInOutcome {
    /** The anonymous account now carries the Google identity: same id, squads and history kept. */
    data object Linked : SignInOutcome
    /** That Google account already had data (reinstall or second phone): switched to it and merged. */
    data object Restored : SignInOutcome
    data object Cancelled : SignInOutcome
    data class Failed(val message: String) : SignInOutcome
}

/**
 * Google sign-in on top of the anonymous account. Credential Manager returns a Google ID token
 * (bound to a nonce), which Supabase either links to the current anonymous user or, when that
 * Google identity already belongs to an account, signs in to that account.
 */
@Singleton
class AccountRepository @Inject constructor(
    private val backend: Backend,
    private val sync: SquadSync,
    private val syncScheduler: SyncScheduler,
    private val preferences: UserPreferencesRepository,
    @param:ApplicationScope scope: CoroutineScope,
) {
    val googleConfigured: Boolean get() = backend.isConfigured && BuildConfig.GOOGLE_WEB_CLIENT_ID.isNotBlank()

    /**
     * Who is signed in, as the person sees it. A session that is still loading, or can't be renewed
     * without a connection, is theirs all the same, so it is read from the phone and keeps showing.
     */
    val account: StateFlow<Account> = (backend.client?.auth?.let { auth ->
        combine(auth.sessionStatus, preferences.googleAccount) { status, google ->
            when (status) {
                is SessionStatus.Authenticated -> status.session.user.toAccount()
                is SessionStatus.NotAuthenticated -> Account(ended = google)
                SessionStatus.Initializing, is SessionStatus.RefreshFailure -> auth.sessionManager.loadSession()?.user.toAccount()
            }
        }
    } ?: flowOf(Account())).stateIn(scope, SharingStarted.Eagerly, Account())

    init {
        // Remembered beside the session, so losing one is never mistaken for a new phone.
        scope.launch { account.filter { it.google }.collect { preferences.setGoogleAccount(true) } }
    }

    /** [activityContext] must be an Activity: Credential Manager shows its sheet over it. */
    suspend fun signInWithGoogle(activityContext: Context): SignInOutcome {
        if (!googleConfigured) return SignInOutcome.Failed(L10n.str(R.string.account_unconfigured))
        val rawNonce = UUID.randomUUID().toString()
        val token = try {
            googleIdToken(activityContext, rawNonce)
        } catch (e: GetCredentialCancellationException) {
            return SignInOutcome.Cancelled
        } catch (e: NoCredentialException) {
            return SignInOutcome.Failed(L10n.str(R.string.account_no_google))
        } catch (e: GetCredentialException) {
            return SignInOutcome.Failed(e.errorMessage?.toString() ?: e.type)
        } ?: return SignInOutcome.Failed(L10n.str(R.string.account_failed))

        return try {
            val auth = backend.requireClient().auth
            val before = backend.currentUser()
            val outcome = if (before != null && !before.toAccount().google) {
                try {
                    auth.linkIdentityWithIdToken(Google, token) { nonce = rawNonce }
                    SignInOutcome.Linked
                } catch (e: AuthRestException) {
                    if (e.errorCode != AuthErrorCode.IdentityAlreadyExists) throw e
                    signIn(token, rawNonce)
                }
            } else {
                signIn(token, rawNonce)
            }
            // Only fills in the name and email; the sign-in itself has already worked.
            runCatching { auth.retrieveUserForCurrentSession(updateSession = true) }
            if (auth.currentUserOrNull()?.id != before?.id) sync.onAccountChanged()
            adoptGoogleName()
            syncScheduler.syncNow()
            if (outcome == SignInOutcome.Linked) SignInOutcome.Linked else SignInOutcome.Restored
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            SignInOutcome.Failed(describe(e))
        }
    }

    /** Back to a fresh anonymous account. Everything logged stays on the phone. */
    suspend fun signOut() {
        val auth = backend.client?.auth ?: return
        preferences.setGoogleAccount(false)
        runCatching { auth.signOut() }
        // signOut can fail offline; the local session is cleared either way.
        runCatching { auth.clearSession() }
        sync.onAccountChanged()
        syncScheduler.syncNow()
    }

    private suspend fun signIn(token: String, rawNonce: String): SignInOutcome {
        backend.requireClient().auth.signInWith(IDToken) {
            idToken = token
            provider = Google
            nonce = rawNonce
        }
        return SignInOutcome.Restored
    }

    private suspend fun googleIdToken(context: Context, rawNonce: String): String? {
        val hashedNonce = MessageDigest.getInstance("SHA-256").digest(rawNonce.toByteArray())
            .joinToString("") { "%02x".format(it) }
        val option = GetSignInWithGoogleOption.Builder(BuildConfig.GOOGLE_WEB_CLIENT_ID)
            .setNonce(hashedNonce)
            .build()
        val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
        val credential = CredentialManager.create(context).getCredential(context, request).credential
        if (credential !is CustomCredential || credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) return null
        return GoogleIdTokenCredential.createFrom(credential.data).idToken
    }

    /** Squadmates see the display name; if none was ever set, use the Google first name. */
    private suspend fun adoptGoogleName() {
        if (preferences.current().displayName.isNotBlank()) return
        val name = account.value.name ?: backend.client?.auth?.currentUserOrNull().toAccount().name ?: return
        preferences.setDisplayName(name.substringBefore(' '))
    }

    private fun describe(e: Exception): String = when {
        e is AuthRestException && e.errorCode == AuthErrorCode.ProviderDisabled -> L10n.str(R.string.account_provider_off)
        e is AuthRestException && e.errorCode == AuthErrorCode.ManualLinkingDisabled -> L10n.str(R.string.account_linking_off)
        e is AuthRestException -> e.errorDescription
        else -> SquadSync.describe(e)
    }
}

private fun UserInfo?.toAccount(): Account {
    if (this == null) return Account()
    // Some answers leave the identities out; the account's own record of its providers doesn't.
    val google = identities.orEmpty().any { it.provider == "google" } || appMetadata.toString().contains("\"google\"")
    fun meta(key: String) = (userMetadata?.get(key) as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() }
    return Account(
        hasSession = true,
        google = google,
        email = email?.takeIf { it.isNotBlank() },
        name = meta("full_name") ?: meta("name"),
    )
}
