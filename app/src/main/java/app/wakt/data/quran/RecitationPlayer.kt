package app.wakt.data.quran

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import app.wakt.playback.RecitationService
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * What the recitation service is doing. [surah] is 0 and [index] -1 when nothing is loaded;
 * [index] is the ayah's position in the surah (0-based).
 */
data class PlaybackState(
    val surah: Int = 0,
    val surahName: String = "",
    val index: Int = -1,
    val total: Int = 0,
    val playing: Boolean = false,
    val buffering: Boolean = false,
    val failed: Boolean = false,
) {
    val active: Boolean get() = index >= 0
}

/**
 * Drives [RecitationService] through a MediaController. Playback lives in the service, so it
 * outlasts screens and view models; this only sends commands and mirrors the state.
 */
@Singleton
class RecitationPlayer @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val files: QuranFiles,
) {
    private val _state = MutableStateFlow(PlaybackState())
    val state: StateFlow<PlaybackState> = _state.asStateFlow()
    private var controller: MediaController? = null
    private var connecting = false
    private val pending = mutableListOf<(MediaController) -> Unit>()

    /** Connects early so the screen shows what is already playing (after the app was closed, say). */
    fun connect() = withController { }

    private fun withController(action: (MediaController) -> Unit) {
        controller?.let { action(it); return }
        pending += action
        if (connecting) return
        connecting = true
        val future = MediaController.Builder(context, SessionToken(context, ComponentName(context, RecitationService::class.java))).buildAsync()
        future.addListener({
            connecting = false
            val c = runCatching { future.get() }.getOrNull() ?: run { pending.clear(); return@addListener }
            controller = c
            c.addListener(object : Player.Listener {
                override fun onEvents(player: Player, events: Player.Events) = publish(player)
            })
            publish(c)
            pending.toList().also { pending.clear() }.forEach { it(c) }
        }, ContextCompat.getMainExecutor(context))
    }

    private fun publish(p: Player) {
        val item = p.currentMediaItem
        if (item == null || p.mediaItemCount == 0) {
            _state.value = PlaybackState()
            return
        }
        val surah = item.mediaId.substringBefore(':').toIntOrNull() ?: 0
        _state.value = PlaybackState(
            surah = surah,
            surahName = item.mediaMetadata.albumTitle?.toString().orEmpty(),
            index = p.currentMediaItemIndex,
            total = p.mediaItemCount,
            playing = p.playWhenReady && p.playerError == null,
            buffering = p.playbackState == Player.STATE_BUFFERING,
            failed = p.playerError != null,
        )
    }

    /**
     * Plays [ayahs] of [surah] from [startIndex]. If that surah is already loaded it only jumps,
     * so the queue (and any downloaded files it uses) stays as it is.
     */
    fun play(
        surah: Int,
        surahName: String,
        ayahs: List<Ayah>,
        startIndex: Int,
        reciter: String,
        /** Notification title for an ayah number, in the app language. */
        title: (Int) -> String,
    ) = withController { c ->
        if (_state.value.surah == surah && c.mediaItemCount == ayahs.size && c.playerError == null) {
            c.seekTo(startIndex, 0)
        } else {
            val items = ayahs.map { a ->
                val local = files.audioFile(surah, a.numberInSurah)
                MediaItem.Builder()
                    .setMediaId("$surah:${a.numberInSurah}")
                    .setUri(if (local.exists()) Uri.fromFile(local) else Uri.parse(a.audioUrl))
                    .setMediaMetadata(
                        MediaMetadata.Builder()
                            .setTitle(title(a.numberInSurah))
                            .setArtist(reciter)
                            .setAlbumTitle(surahName)
                            .setTrackNumber(a.numberInSurah)
                            .setTotalTrackCount(ayahs.size)
                            .build(),
                    )
                    .build()
            }
            c.setMediaItems(items, startIndex, 0)
            c.prepare()
        }
        c.play()
    }

    fun toggle() = withController { c ->
        if (c.playerError != null) { c.prepare(); c.play(); return@withController }
        if (c.playWhenReady) c.pause() else c.play()
    }

    fun next() = withController { if (it.hasNextMediaItem()) it.seekToNextMediaItem() }
    fun previous() = withController { if (it.hasPreviousMediaItem()) it.seekToPreviousMediaItem() }

    fun stop() = withController { c ->
        c.stop()
        c.clearMediaItems()
        _state.value = PlaybackState()
    }
}
