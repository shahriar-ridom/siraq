package app.wakt.ui.update

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.text.format.Formatter
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.wakt.BuildConfig
import app.wakt.R
import app.wakt.data.update.ReleaseInfo
import app.wakt.data.update.UpdateRepository
import app.wakt.data.update.UpdateState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Result of a check the user asked for in Settings. */
enum class ManualCheck { IDLE, CHECKING, LATEST, FOUND }

@HiltViewModel
class UpdateViewModel @Inject constructor(private val updates: UpdateRepository) : ViewModel() {
    val state: StateFlow<UpdateState> = updates.state
    val enabled get() = updates.enabled

    private val _manual = MutableStateFlow(ManualCheck.IDLE)
    val manual: StateFlow<ManualCheck> = _manual.asStateFlow()

    private var work: Job? = null

    fun checkQuietly() { viewModelScope.launch { updates.check() } }

    fun checkNow() {
        if (_manual.value == ManualCheck.CHECKING) return
        _manual.value = ManualCheck.CHECKING
        viewModelScope.launch {
            _manual.value = if (updates.check(manual = true) != null) ManualCheck.FOUND else ManualCheck.LATEST
        }
    }

    /** "Update": download, then go straight on to installing if Android already allows it. */
    fun update(release: ReleaseInfo) {
        work?.cancel()
        work = viewModelScope.launch {
            updates.download(release)
            val s = updates.state.value
            if (s is UpdateState.ReadyToInstall && !s.needsPermission) updates.install(release)
        }
    }

    fun cancel() { work?.cancel() }

    /** Back from the system setting: carry on by itself once installs are allowed. */
    fun onResume() {
        updates.refreshPermission()
        val s = updates.state.value
        if (s is UpdateState.ReadyToInstall && !s.needsPermission) {
            work = viewModelScope.launch { updates.install(s.release) }
        }
    }

    fun install(release: ReleaseInfo) { work = viewModelScope.launch { updates.install(release) } }
    fun later() = updates.snooze()
    fun confirmShown() = updates.confirmShown()
}

/**
 * Checks for a new version when the app opens and walks through updating it in a dialog:
 * what's new, download progress, then Android's own install confirmation.
 */
@Composable
fun UpdateHost(suppressed: Boolean, vm: UpdateViewModel = hiltViewModel()) {
    if (!vm.enabled) return
    val state by vm.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { vm.checkQuietly() }
    LifecycleResumeEffect(Unit) { vm.onResume(); onPauseOrDispose { } }

    val context = LocalContext.current
    // Android's confirmation is an activity of its own; open it from ours.
    LaunchedEffect(state) {
        val s = state
        if (s is UpdateState.Confirm) {
            runCatching { context.startActivity(s.intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            vm.confirmShown()
        }
    }
    if (suppressed || state is UpdateState.Idle) return
    UpdateDialog(state, vm)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun UpdateDialog(state: UpdateState, vm: UpdateViewModel) {
    val release = when (state) {
        is UpdateState.Available -> state.release
        is UpdateState.Downloading -> state.release
        is UpdateState.ReadyToInstall -> state.release
        is UpdateState.Installing -> state.release
        is UpdateState.Confirm -> state.release
        is UpdateState.Failed -> state.release
        UpdateState.Idle -> return
    }
    val context = LocalContext.current
    // Only a choice point can be dismissed by tapping outside; a running download is cancelled
    // with its own button.
    val dismissable = state is UpdateState.Available || state is UpdateState.Failed
    BasicAlertDialog(
        onDismissRequest = { if (dismissable) vm.later() },
        properties = DialogProperties(dismissOnClickOutside = dismissable, dismissOnBackPress = dismissable),
    ) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 6.dp,
            modifier = Modifier.widthIn(max = 440.dp),
        ) {
            Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Box(
                        Modifier.size(52.dp).clip(CircleShape).background(colorResource(R.color.wakt_launcher_bg)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Image(painterResource(R.drawable.siraq_mark), contentDescription = null, modifier = Modifier.size(34.dp))
                    }
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.update_title), style = MaterialTheme.typography.titleLarge)
                        val size = release.size.takeIf { it > 0 }?.let { Formatter.formatShortFileSize(context, it) }
                        Text(
                            stringResource(R.string.update_version, BuildConfig.VERSION_NAME, release.versionName) +
                                (size?.let { " · $it" } ?: ""),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                AnimatedContent(
                    targetState = state::class,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "updateBody",
                ) { _ ->
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        when (state) {
                            is UpdateState.Available -> if (release.notes.isNotBlank()) {
                                Text(stringResource(R.string.update_whats_new), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                Text(
                                    release.notes.trim(),
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.heightIn(max = 260.dp).verticalScroll(rememberScrollState()),
                                )
                            }
                            is UpdateState.Downloading -> {
                                val p = state.progress
                                Text(
                                    if (p == null) stringResource(R.string.update_downloading_plain)
                                    else stringResource(R.string.update_downloading, (p * 100).toInt()),
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                                if (p == null) LinearProgressIndicator(Modifier.fillMaxWidth())
                                else {
                                    val shown by animateFloatAsState(p, label = "updateProgress")
                                    LinearProgressIndicator(progress = { shown }, modifier = Modifier.fillMaxWidth())
                                }
                            }
                            is UpdateState.ReadyToInstall -> Text(
                                stringResource(if (state.needsPermission) R.string.update_permission_body else R.string.update_ready_body),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            is UpdateState.Installing, is UpdateState.Confirm -> {
                                Text(stringResource(R.string.update_installing), style = MaterialTheme.typography.bodyMedium)
                                LinearProgressIndicator(Modifier.fillMaxWidth())
                            }
                            is UpdateState.Failed -> Text(
                                stringResource(
                                    when (state.reason) {
                                        UpdateState.Reason.DOWNLOAD -> R.string.update_failed_download
                                        UpdateState.Reason.CORRUPT -> R.string.update_failed_corrupt
                                        UpdateState.Reason.INSTALL -> R.string.update_failed_install
                                    },
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error,
                            )
                            UpdateState.Idle -> Unit
                        }
                    }
                }

                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Spacer(Modifier.weight(1f))
                    when (state) {
                        is UpdateState.Available -> {
                            TextButton(onClick = vm::later) { Text(stringResource(R.string.update_later)) }
                            Button(onClick = { vm.update(release) }, modifier = Modifier.padding(start = 8.dp)) { Text(stringResource(R.string.update_now)) }
                        }
                        is UpdateState.Downloading -> TextButton(onClick = vm::cancel) { Text(stringResource(R.string.update_cancel)) }
                        is UpdateState.ReadyToInstall -> Button(
                            onClick = {
                                if (state.needsPermission) {
                                    // The one step Android keeps in Settings: allow installs from Siraq.
                                    context.startActivity(
                                        Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}")),
                                    )
                                } else vm.install(release)
                            },
                        ) { Text(stringResource(if (state.needsPermission) R.string.update_allow else R.string.update_install)) }
                        is UpdateState.Failed -> {
                            TextButton(onClick = vm::later) { Text(stringResource(R.string.update_later)) }
                            Button(onClick = { vm.update(release) }, modifier = Modifier.padding(start = 8.dp)) { Text(stringResource(R.string.update_retry)) }
                        }
                        else -> Unit
                    }
                }
            }
        }
    }
}
