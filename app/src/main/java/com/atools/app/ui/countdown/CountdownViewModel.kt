package com.atools.app.ui.countdown

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.atools.app.R
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class CountdownPhase {
    IDLE,
    WORK,
    REST,
    FINISHED,
}

data class CountdownUiState(
    val repeatCount: String = "3",
    val isInfinite: Boolean = true,
    val workSeconds: String = "30",
    val restSeconds: String = "10",
    val phase: CountdownPhase = CountdownPhase.IDLE,
    val currentRound: Int = 0,
    val remainingSeconds: Int = 0,
    val elapsedMs: Long = 0L,
    val isRunning: Boolean = false,
    val isPaused: Boolean = false,
    val audioStatus: AudioStatus = AudioStatus.READY,
    val messageRes: Int? = null,
)

class CountdownViewModel(
    application: Application,
) : AndroidViewModel(application) {
    private val _uiState = MutableStateFlow(CountdownUiState())
    val uiState: StateFlow<CountdownUiState> = _uiState.asStateFlow()

    private val audio = AudioHelper(application) { status ->
        _uiState.update { it.copy(audioStatus = status) }
    }

    private var job: Job? = null

    // Wall-clock accounting that freezes while paused, unlike tick counting.
    private var accumulatedRunMs = 0L
    private var segmentStartMs = 0L
    private var clockRunning = false

    fun onRepeatCountChange(value: String) {
        _uiState.update { it.copy(repeatCount = value) }
    }

    fun onInfiniteChange(value: Boolean) {
        _uiState.update { it.copy(isInfinite = value) }
    }

    fun onWorkSecondsChange(value: String) {
        _uiState.update { it.copy(workSeconds = value) }
    }

    fun onRestSecondsChange(value: String) {
        _uiState.update { it.copy(restSeconds = value) }
    }

    fun onMessageShown() {
        _uiState.update { it.copy(messageRes = null) }
    }

    fun testAudio() {
        audio.play(R.raw.countdown_finish)
    }

    fun start() {
        val state = _uiState.value
        val count = if (state.isInfinite) Int.MAX_VALUE else state.repeatCount.toIntOrNull()
        val work = state.workSeconds.toIntOrNull()
        val rest = state.restSeconds.toIntOrNull()
        if (count == null || count <= 0 || work == null || work <= 0 || rest == null || rest <= 0) {
            _uiState.update { it.copy(messageRes = R.string.invalid_input) }
            return
        }

        job?.cancel()
        accumulatedRunMs = 0L
        segmentStartMs = SystemClock.elapsedRealtime()
        clockRunning = true
        _uiState.update {
            it.copy(
                phase = CountdownPhase.WORK,
                currentRound = 1,
                remainingSeconds = work,
                elapsedMs = 0L,
                isRunning = true,
                isPaused = false,
                messageRes = null,
            )
        }

        job = viewModelScope.launch {
            for (round in 1..count) {
                runPhase(seconds = work, isWork = true)
                if (round == count) break
                runPhase(seconds = rest, isWork = false)
                _uiState.update { it.copy(currentRound = round + 1) }
            }
            val total = elapsedMs()
            clockRunning = false
            accumulatedRunMs = total
            _uiState.update {
                it.copy(
                    phase = CountdownPhase.FINISHED,
                    isRunning = false,
                    isPaused = false,
                    remainingSeconds = 0,
                    elapsedMs = total,
                )
            }
        }
    }

    /**
     * Runs one countdown phase. The clip itself keeps the one-word-per-second
     * rhythm, so it is started exactly once when the phase enters its final
     * 5 seconds (work) or final 3 seconds (rest).
     */
    private suspend fun runPhase(seconds: Int, isWork: Boolean) {
        _uiState.update {
            it.copy(
                phase = if (isWork) CountdownPhase.WORK else CountdownPhase.REST,
                remainingSeconds = seconds,
            )
        }
        val announceAt = minOf(if (isWork) FINISH_ANNOUNCE_AT else START_ANNOUNCE_AT, seconds)
        var announced = false

        for (remaining in seconds downTo 1) {
            while (_uiState.value.isPaused) {
                delay(PAUSE_POLL_MS)
            }
            _uiState.update {
                it.copy(
                    remainingSeconds = remaining,
                    elapsedMs = elapsedMs(),
                )
            }
            if (!announced && remaining == announceAt) {
                audio.play(if (isWork) R.raw.countdown_finish else R.raw.countdown_start)
                announced = true
            }
            delay(TICK_MS)
        }
    }

    fun togglePause() {
        val paused = !_uiState.value.isPaused
        if (paused) {
            accumulatedRunMs += SystemClock.elapsedRealtime() - segmentStartMs
            clockRunning = false
            audio.pause()
        } else {
            segmentStartMs = SystemClock.elapsedRealtime()
            clockRunning = true
            audio.resume()
        }
        _uiState.update {
            it.copy(
                isPaused = paused,
                elapsedMs = elapsedMs(),
            )
        }
    }

    fun stopAndReset() {
        job?.cancel()
        job = null
        clockRunning = false
        accumulatedRunMs = 0L
        audio.stop()
        _uiState.update {
            it.copy(
                phase = CountdownPhase.IDLE,
                currentRound = 0,
                remainingSeconds = 0,
                elapsedMs = 0L,
                isRunning = false,
                isPaused = false,
            )
        }
    }

    private fun elapsedMs(): Long =
        accumulatedRunMs + if (clockRunning) SystemClock.elapsedRealtime() - segmentStartMs else 0L

    override fun onCleared() {
        super.onCleared()
        job?.cancel()
        audio.release()
    }

    private companion object {
        const val TICK_MS = 1000L
        const val PAUSE_POLL_MS = 100L
        const val FINISH_ANNOUNCE_AT = 5
        const val START_ANNOUNCE_AT = 3
    }
}
