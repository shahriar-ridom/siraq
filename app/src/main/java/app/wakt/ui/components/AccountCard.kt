package app.wakt.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.wakt.R
import app.wakt.core.designsystem.motion.bouncy
import app.wakt.core.i18n.L10n
import app.wakt.data.remote.Account
import app.wakt.data.remote.AccountRepository
import app.wakt.data.remote.SignInOutcome
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AccountUiState(
    val account: Account = Account(),
    val available: Boolean = false,
    val busy: Boolean = false,
    /** Result of the last action, shown inline under the card's text. */
    val message: String? = null,
    val error: Boolean = false,
)

@HiltViewModel
class AccountViewModel @Inject constructor(private val accounts: AccountRepository) : ViewModel() {
    private val local = MutableStateFlow(AccountUiState(available = accounts.googleConfigured))

    val state: StateFlow<AccountUiState> = combine(local, accounts.account) { s, a -> s.copy(account = a) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), local.value.copy(account = accounts.account.value))

    fun signIn(activity: Context) = viewModelScope.launch {
        local.update { it.copy(busy = true, message = null) }
        val outcome = accounts.signInWithGoogle(activity)
        local.update {
            when (outcome) {
                SignInOutcome.Linked -> it.copy(busy = false, message = L10n.str(R.string.account_linked), error = false)
                SignInOutcome.Restored -> it.copy(busy = false, message = L10n.str(R.string.account_restored), error = false)
                SignInOutcome.Cancelled -> it.copy(busy = false)
                is SignInOutcome.Failed -> it.copy(busy = false, message = outcome.message, error = true)
            }
        }
    }

    fun signOut() = viewModelScope.launch {
        local.update { it.copy(busy = true, message = null) }
        accounts.signOut()
        local.update { it.copy(busy = false, message = L10n.str(R.string.account_signed_out), error = false) }
    }
}

/**
 * Google account status with sign-in / sign-out. [compact] is the Squads banner: shown only
 * while signed out, one line and a button.
 */
@Composable
fun AccountCard(modifier: Modifier = Modifier, compact: Boolean = false, vm: AccountViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    if (!state.available) return
    val context = LocalContext.current
    val signedIn = state.account.google
    if (compact && signedIn && state.message == null) return
    val scheme = MaterialTheme.colorScheme

    Card(
        modifier.fillMaxWidth().animateContentSize(),
        shape = MaterialTheme.shapes.extraLarge,
        border = rimBorder(),
        elevation = sheetElevation(),
        colors = CardDefaults.cardColors(containerColor = scheme.surfaceContainerLow),
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(
                    when {
                        signedIn -> Icons.Rounded.CloudDone
                        compact -> Icons.Rounded.CloudOff
                        else -> Icons.Rounded.AccountCircle
                    },
                    null,
                    tint = if (signedIn) scheme.primary else scheme.onSurfaceVariant,
                    modifier = Modifier.size(28.dp),
                )
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    if (compact && !signedIn) {
                        Text(stringResource(if (state.account.ended) R.string.account_ended_body else R.string.account_banner), style = MaterialTheme.typography.bodyMedium)
                    } else {
                        Text(
                            if (signedIn) state.account.name ?: stringResource(R.string.account_signed_in) else stringResource(if (state.account.ended) R.string.account_ended else R.string.account_guest),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            if (signedIn) state.account.email ?: stringResource(R.string.account_signed_in) else stringResource(if (state.account.ended) R.string.account_ended_body else R.string.account_guest_body),
                            style = MaterialTheme.typography.bodyMedium,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                }
            }
            state.message?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = if (state.error) scheme.error else scheme.primary)
            }
            if (signedIn) {
                if (!compact) {
                    Text(stringResource(R.string.account_sign_out_body), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                    OutlinedButton(onClick = vm::signOut, enabled = !state.busy, modifier = Modifier.heightIn(min = 48.dp).bouncy()) {
                        Text(stringResource(R.string.account_sign_out))
                    }
                }
            } else {
                GoogleSignInButton(busy = state.busy, onClick = { vm.signIn(context.findActivity() ?: context) })
            }
        }
    }
}

/** Google's sign-in button spec: neutral surface, the four-colour G, no brand tint. */
@Composable
fun GoogleSignInButton(busy: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val ink = if (dark) Color(0xFFE3E3E3) else Color(0xFF1F1F1F)
    val surface = if (dark) Color(0xFF131314) else Color.White
    Button(
        onClick = onClick,
        enabled = !busy,
        modifier = modifier.fillMaxWidth().heightIn(min = 52.dp).bouncy(),
        colors = ButtonDefaults.buttonColors(
            containerColor = surface, contentColor = ink,
            disabledContainerColor = surface, disabledContentColor = ink.copy(alpha = 0.6f),
        ),
        border = BorderStroke(1.dp, if (dark) Color(0xFF8E918F) else Color(0xFF747775)),
    ) {
        if (busy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = ink)
        else GoogleMark(Modifier.size(18.dp))
        Text(stringResource(R.string.account_google), Modifier.padding(start = 10.dp))
    }
}

/** Credential Manager needs the Activity, not a themed or locale wrapper around it. */
internal tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/** The four-colour "G", drawn so the app doesn't ship a bitmap for it. */
@Composable
private fun GoogleMark(modifier: Modifier) {
    androidx.compose.foundation.Canvas(modifier) {
        val stroke = size.minDimension * 0.22f
        val inset = stroke / 2
        val arc = androidx.compose.ui.geometry.Size(size.width - stroke, size.height - stroke)
        val tl = androidx.compose.ui.geometry.Offset(inset, inset)
        val style = androidx.compose.ui.graphics.drawscope.Stroke(stroke)
        fun seg(color: Long, start: Float, sweep: Float) =
            drawArc(androidx.compose.ui.graphics.Color(color), start, sweep, false, tl, arc, style = style)
        seg(0xFFEA4335, 200f, 110f)  // red, top
        seg(0xFFFBBC05, 145f, 55f)   // yellow, left
        seg(0xFF34A853, 45f, 100f)   // green, bottom
        seg(0xFF4285F4, -5f, 50f)    // blue, right
        drawRect(
            androidx.compose.ui.graphics.Color(0xFF4285F4),
            topLeft = androidx.compose.ui.geometry.Offset(size.width / 2, size.height / 2 - stroke / 2),
            size = androidx.compose.ui.geometry.Size(size.width / 2 - inset / 2, stroke),
        )
    }
}

