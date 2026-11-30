package com.atools.app.ui.countdown

import android.content.Context
import android.media.MediaPlayer
import androidx.annotation.RawRes

enum class AudioStatus {
    READY,
    UNAVAILABLE,
}

/**
 * Plays the pre-recorded countdown clips from res/raw.
 *
 * Two clips are used in total:
 *  - countdown_finish: "5 4 3 2 1 完成", one word per second
 *  - countdown_start:  "3 2 1 开始", one word per second
 *
 * No per-second recording is generated at runtime and no TTS engine is needed.
 */
class AudioHelper(
    private val context: Context,
    private val onStatus: (AudioStatus) -> Unit,
) {
    private var player: MediaPlayer? = null

    fun play(@RawRes resId: Int) {
        stop()
        val mediaPlayer = try {
            MediaPlayer.create(context, resId)
        } catch (_: Exception) {
            null
        }
        if (mediaPlayer == null) {
            onStatus(AudioStatus.UNAVAILABLE)
            return
        }
        mediaPlayer.setOnCompletionListener { mp ->
            mp.reset()
            mp.release()
            if (player === mp) player = null
        }
        player = mediaPlayer
        onStatus(AudioStatus.READY)
        try {
            mediaPlayer.start()
        } catch (_: Exception) {
            onStatus(AudioStatus.UNAVAILABLE)
        }
    }

    fun pause() {
        try {
            player?.takeIf { it.isPlaying }?.pause()
        } catch (_: Exception) {
            // MediaPlayer may already be released after completion.
        }
    }

    fun resume() {
        try {
            player?.takeIf { !it.isPlaying }?.start()
        } catch (_: Exception) {
            onStatus(AudioStatus.UNAVAILABLE)
        }
    }

    fun stop() {
        player?.let { mp ->
            try {
                if (mp.isPlaying) mp.stop()
            } catch (_: Exception) {
                // Ignore state errors while tearing down.
            }
            try {
                mp.release()
            } catch (_: Exception) {
                // Ignore state errors while tearing down.
            }
        }
        player = null
    }

    fun release() {
        stop()
    }
}
