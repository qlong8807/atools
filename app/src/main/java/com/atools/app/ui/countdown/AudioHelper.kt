package com.atools.app.ui.countdown

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import androidx.annotation.RawRes
import com.atools.app.R

enum class AudioStatus {
    READY,
    UNAVAILABLE,
}

/**
 * Plays one short, pre-recorded syllable per countdown tick.
 *
 * SoundPool keeps every clip decoded in memory, so play() fires immediately
 * on the exact second instead of waiting for a MediaPlayer to initialize.
 */
class AudioHelper(
    context: Context,
    private val onStatus: (AudioStatus) -> Unit,
) {
    private val soundPool: SoundPool = SoundPool.Builder()
        .setMaxStreams(4)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build(),
        )
        .build()

    private val soundIds = mutableMapOf<Int, Int>()
    private var loadFailures = 0

    init {
        soundPool.setOnLoadCompleteListener { _, _, status ->
            if (status != 0) {
                loadFailures++
                onStatus(AudioStatus.UNAVAILABLE)
            }
        }
        SOUND_RES_IDS.forEach { resId ->
            try {
                soundIds[resId] = soundPool.load(context, resId, 1)
            } catch (_: Exception) {
                loadFailures++
                onStatus(AudioStatus.UNAVAILABLE)
            }
        }
        if (loadFailures == 0) onStatus(AudioStatus.READY)
    }

    fun play(@RawRes resId: Int) {
        val soundId = soundIds[resId] ?: return
        try {
            soundPool.play(soundId, 1f, 1f, 1, 0, 1f)
        } catch (_: Exception) {
            onStatus(AudioStatus.UNAVAILABLE)
        }
    }

    fun release() {
        soundPool.release()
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
