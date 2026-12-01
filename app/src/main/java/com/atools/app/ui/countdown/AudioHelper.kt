package com.atools.app.ui.countdown

import android.content.Context
import android.media.MediaPlayer
import androidx.annotation.RawRes
import com.atools.app.R

/**
 * Plays one short, pre-recorded syllable per countdown tick.
 *
 * Every clip owns a MediaPlayer that is created AND warmed up when the
 * ViewModel is built. The warm-up (a silent start/pause/seek) primes the
 * decoder and AudioTrack, otherwise the first real play on the device is
 * silently dropped -- which used to swallow "五" and make the sequence
 * start at "四".
 */
class AudioHelper(context: Context) {
    private val players = mutableMapOf<Int, MediaPlayer>()
    private var activePlayer: MediaPlayer? = null

    init {
        SOUND_RES_IDS.forEach { resId ->
            createAndWarmUp(context, resId)?.let { players[resId] = it }
        }
    }

    private fun createAndWarmUp(context: Context, @RawRes resId: Int): MediaPlayer? {
        val player = try {
            MediaPlayer.create(context, resId)
        } catch (_: Exception) {
            null
        } ?: return null
        try {
            // Silent warm-up: the very first start() on this device drops
            // the opening syllable, so spend it here instead of on "五".
            player.setVolume(0f, 0f)
            player.start()
            player.pause()
            player.seekTo(0)
            player.setVolume(1f, 1f)
        } catch (_: Exception) {
            // Best effort; normal playback still works if warm-up fails.
        }
        return player
    }

    fun play(@RawRes resId: Int) {
        val player = players[resId] ?: return
        try {
            activePlayer?.let { if (it !== player) rewind(it) }
            player.seekTo(0)
            player.start()
            activePlayer = player
        } catch (_: Exception) {
            // Ignore invalid-state errors.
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
        val player = activePlayer ?: return
        try {
            if (!player.isPlaying) player.start()
        } catch (_: Exception) {
            // Ignore invalid-state errors.
        }
    }

    fun stop() {
        players.values.forEach(::rewind)
        activePlayer = null
    }

    fun release() {
        players.values.forEach { player ->
            try {
                player.release()
            } catch (_: Exception) {
                // Ignore invalid-state errors while tearing down.
            }
        }
        players.clear()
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

    companion object {
        val SOUND_RES_IDS = listOf(
            R.raw.count_5,
            R.raw.count_4,
            R.raw.count_3,
            R.raw.count_2,
            R.raw.count_1,
            R.raw.done,
            R.raw.begin,
        )

        /** Returns the clip for a countdown second, or 0 if out of range. */
        @RawRes
        fun digitRes(second: Int): Int = when (second) {
            5 -> R.raw.count_5
            4 -> R.raw.count_4
            3 -> R.raw.count_3
            2 -> R.raw.count_2
            1 -> R.raw.count_1
            else -> 0
        }
    }
}
