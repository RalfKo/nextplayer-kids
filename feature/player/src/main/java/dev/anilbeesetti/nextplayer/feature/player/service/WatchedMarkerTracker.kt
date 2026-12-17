package dev.anilbeesetti.nextplayer.feature.player.service

import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import dev.anilbeesetti.nextplayer.core.data.repository.MediaRepository
import dev.anilbeesetti.nextplayer.core.media.watched.WatchedMarkerWriter
import dev.anilbeesetti.nextplayer.core.model.WATCHED_THRESHOLD
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Kids mode: notices when a video has been watched far enough and hands it to
 * [WatchedMarkerWriter]. Does nothing as long as no marker is configured.
 */
internal class WatchedMarkerTracker(
    private val pollingScope: CoroutineScope,
    private val writeScope: () -> CoroutineScope,
    private val marker: () -> String,
    private val mediaRepository: () -> MediaRepository,
    private val writer: () -> WatchedMarkerWriter,
) {
    private val handled = ConcurrentHashMap.newKeySet<String>()
    private var pollingJob: Job? = null

    fun onIsPlayingChanged(player: Player, isPlaying: Boolean) {
        pollingJob?.cancel()
        pollingJob = null
        if (marker().isBlank()) return
        check(player)
        if (!isPlaying) return
        pollingJob = pollingScope.launch {
            while (isActive) {
                delay(timeMillis = POLL_INTERVAL_MS)
                check(player)
            }
        }
    }

    fun check(player: Player) {
        onPosition(
            mediaItem = player.currentMediaItem,
            positionMs = player.currentPosition,
            durationMs = player.duration,
        )
    }

    fun onPosition(mediaItem: MediaItem?, positionMs: Long, durationMs: Long?) {
        if (mediaItem == null || durationMs == null || durationMs <= 0) return
        if (positionMs.toFloat() / durationMs.toFloat() < WATCHED_THRESHOLD) return
        onFinished(mediaItem = mediaItem)
    }

    fun onFinished(mediaItem: MediaItem) {
        val currentMarker = marker()
        if (currentMarker.isBlank()) return
        val uri = mediaItem.mediaId
        val key = "$currentMarker|$uri"
        if (!handled.add(key)) return
        writeScope().launch {
            val path = mediaRepository().getVideoByUri(uri = uri)?.path
            val done = path != null &&
                writer().markWatched(
                    videoPath = path,
                    marker = currentMarker,
                )
            if (!done) handled.remove(key)
        }
    }

    private companion object {
        const val POLL_INTERVAL_MS = 5_000L
    }
}
