package com.atools.app.ui.countdown

import android.content.Context
import android.media.MediaPlayer
import androidx.annotation.RawRes
import com.atools.app.R

enum class AudioStatus {
    READY,
    UNAVAILABLE,
}

/**
 * Plays the two pre-recorded countdown clips from res/raw.
 *
 * Both players are created and warmed up once, when the ViewModel is built.
 * Creating a MediaPlayer on demand used to add 1-2s of decoder/AudioTrack
 * warm-up on the device, which swallowed the first word ("五") and delayed
 * the whole announcement.
 */
class AudioHelper(
    context: Context,
    private val onStatus: (AudioStatus) -> Unit,
) {
    private val finishPlayer: MediaPlayer? = createAndWarmUp(context, R.raw.countdown_finish)
    private val startPlayer: MediaPlayer? = createAndWarmUp(context, R.raw.countdown_start)
    private var activePlayer: MediaPlayer? = null

    private fun createAndWarmUp(context: Context, @RawRes resId: Int): MediaPlayer? {
        val player = try {
            MediaPlayer.create(context, resId)
        } catch (_: Exception) {
            null
        }
        if (player == null) {
            onStatus(AudioStatus.UNAVAILABLE)
            return null
        }
        try {
            // Prime the audio output path once so the first real start()
            // is instant and does not drop the opening syllable.
            player.setVolume(0f, 0f)
            player.start()
            player.pause()
            player.seekTo(0)
            player.setVolume(1f, 1f)
        } catch (_: Exception) {
            // Warm-up is best effort; normal playback still works.
        }
        return player
    }

    fun play(@RawRes resId: Int) {
        val player = when (resId) {
            R.raw.countdown_finish -> finishPlayer
            R.raw.countdown_start -> startPlayer
            else -> null
        }
        if (player == null) {
            onStatus(AudioStatus.UNAVAILABLE)
            return
        }
        try {
            activePlayer?.let { if (it !== player) rewind(it) }
            player.seekTo(0)
            player.start()
            activePlayer = player
            onStatus(AudioStatus.READY)
        } catch (_: Exception) {
            onStatus(AudioStatus.UNAVAILABLE)
        }
    }

    fun pause() {
        try {
            activePlayer?.takeIf { it.isPlaying }?.pause()
        } catch (_: Exception) {
            // Player may already be released.
        }
    }

    fun resume() {
        try {
            activePlayer?.let { if (!it.isPlaying) it.start() }
        } catch (_: Exception) {
            onStatus(AudioStatus.UNAVAILABLE)
        }
    }

    fun stop() {
        activePlayer?.let(::rewind)
        activePlayer = null
    }

    fun release() {
        listOf(finishPlayer, startPlayer).forEach { player ->
            try {
                player?.release()
            } catch (_: Exception) {
                // Ignore invalid-state errors while tearing down.
            }
        }
        activePlayer = null
    }

    private fun rewind(player: MediaPlayer) {
        try {
            if (player.isPlaying) player.pause()
            player.seekTo(0)
        } catch (_: Exception) {
            // Ignore invalid-state errors.
        }
    }
}
