package com.atools.app.ui.countdown

import android.content.Context
import android.media.MediaPlayer
import androidx.annotation.RawRes
import com.atools.app.R

/**
 * Plays one short, pre-recorded syllable per countdown tick.
 *
 * Each clip owns one dedicated MediaPlayer. The opening syllable used to
 * disappear intermittently because play() called seekTo(0) and start()
 * back-to-back: seekTo is asynchronous, so start() could fire before the
 * rewind completed and the first sample was dropped. The rewind now happens
 * only while the player is idle (right after warm-up / playback completion),
 * a full second before the next play. play() itself never seeks -- start()
 * resumes from position 0 in both the Prepared and PlaybackCompleted states.
 */
class AudioHelper(context: Context) {
    private val appContext = context.applicationContext
    private val players = mutableMapOf<Int, MediaPlayer>()
    private var activePlayer: MediaPlayer? = null

    init {
        SOUND_RES_IDS.forEach { resId ->
            createAndWarmUp(resId)?.let { players[resId] = it }
        }
    }

    private fun completionListener() = MediaPlayer.OnCompletionListener { mp ->
        // Rewind while idle. A full one-second tick separates this from the
        // next start(), so the asynchronous seek always finishes in time.
        try {
            mp.seekTo(0)
        } catch (_: Exception) {
            // Ignore invalid-state errors.
        }
    }

    private fun bind(player: MediaPlayer, @RawRes resId: Int) {
        val afd = appContext.resources.openRawResourceFd(resId)
        try {
            player.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
        } finally {
            afd.close()
        }
    }

    private fun createAndWarmUp(@RawRes resId: Int): MediaPlayer? {
        val player = try {
            MediaPlayer.create(appContext, resId)
        } catch (_: Exception) {
            null
        } ?: return null

        player.setOnCompletionListener(completionListener())
        try {
            // Silent warm-up primes the decoder and AudioTrack so the first
            // real announcement is instant. It ends in seekTo(0) via the
            // completion listener, leaving the clip ready at position 0.
            player.setVolume(0f, 0f)
            player.start()
        } catch (_: Exception) {
            // Best effort; normal playback still works if warm-up fails.
        }
        return player
    }

    fun play(@RawRes resId: Int) {
        val player = players[resId] ?: return
        try {
            // Silence any other clip that is still sounding, and rewind it
            // so a later replay always starts from the beginning.
            activePlayer?.let { other ->
                if (other !== player && other.isPlaying) {
                    other.pause()
                    other.seekTo(0)
                }
            }

            if (player.isPlaying) {
                // Rare: a previous pass is still running. Use reset + prepare
                // (synchronous) instead of seekTo so there is no rewind race.
                player.reset()
                player.setOnCompletionListener(completionListener())
                bind(player, resId)
                player.setVolume(1f, 1f)
                player.prepare()
            }

            player.setVolume(1f, 1f)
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
        players.values.forEach { player ->
            try {
                if (player.isPlaying) player.pause()
                player.seekTo(0)
            } catch (_: Exception) {
                // Ignore invalid-state errors.
            }
        }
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
