package dev.anilbeesetti.nextplayer.core.media.watched

import android.util.Log
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.koin.core.annotation.Single

/** Kids mode: notes "watched by" as a file comment in the `descript.ion` next to a video. */
@Single
class WatchedMarkerWriter {

    private val mutex = Mutex()

    /**
     * Adds `<marker>✓` to the comment of the video at [videoPath]. Idempotent.
     *
     * @return false if it could not be done now (e.g. missing permission) and may be retried.
     */
    suspend fun markWatched(videoPath: String, marker: String): Boolean {
        if (marker.isBlank()) return false
        return withContext(Dispatchers.IO) {
            mutex.withLock {
                try {
                    val video = File(videoPath)
                    val directory = video.parentFile
                    if (directory == null || !video.isFile) return@withLock false

                    val target = File(
                        directory,
                        FILE_NAME,
                    )
                    val current = if (target.exists()) target.readBytes() else null
                    val updated = DescriptIon.addMark(
                        content = current,
                        fileName = video.name,
                        mark = "${marker.trim()}✓",
                    ) ?: return@withLock true

                    val temp = File(
                        directory,
                        ".$FILE_NAME.tmp",
                    )
                    temp.writeBytes(updated)
                    if (!temp.renameTo(target)) {
                        target.writeBytes(updated)
                        temp.delete()
                    }
                    true
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(
                        TAG,
                        "Could not mark $videoPath as watched",
                        e,
                    )
                    false
                }
            }
        }
    }

    private companion object {
        const val TAG = "WatchedMarkerWriter"
        const val FILE_NAME = "descript.ion"
    }
}
