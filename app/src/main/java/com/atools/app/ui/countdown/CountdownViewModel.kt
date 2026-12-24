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
    val messageRes: Int? = null,
)

class CountdownViewModel(
    application: Application,
) : AndroidViewModel(application) {
    private val _uiState = MutableStateFlow(CountdownUiState())
    val uiState: StateFlow<CountdownUiState> = _uiState.asStateFlow()

    private val audio = AudioHelper(application)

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
            // Logical time axis: each phase gets a fixed [start, end) window.
            // Remaining time is derived from elapsedRealtime, so after the
            // coroutine resumes from background throttling we jump straight
            // to the correct position instead of continuing a stale tick.
            var phaseStart = 0L
            for (round in 1..count) {
                runPhase(seconds = work, isWork = true, phaseStartMs = phaseStart)
                phaseStart += work * 1000L
                if (round == count) break
                runPhase(seconds = rest, isWork = false, phaseStartMs = phaseStart)
                phaseStart += rest * 1000L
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
     * Runs one countdown phase. A short clip is played on each announced
     * second so the voice stays in lockstep with the on-screen number:
     *   work:  5, 4, 3, 2, 1, then "完成" when the phase reaches zero
     *   rest:  3, 2, 1, then "开始" when the phase reaches zero
     *
     * Each announcement fires at its own exact logical deadline instead of
     * being sampled once per second. A "delay(1000) + UI refresh" loop drifts
     * slightly past 1000 ms; since a digit's window is only 1000 ms wide, a
     * drifting sample can land outside it and skip that digit entirely --
     * which is why the first digit of each phase ("5" and "3") kept vanishing.
     */
    private suspend fun runPhase(seconds: Int, isWork: Boolean, phaseStartMs: Long) {
        _uiState.update {
            it.copy(
                phase = if (isWork) CountdownPhase.WORK else CountdownPhase.REST,
                remainingSeconds = seconds,
            )
        }
        val announceFrom = minOf(if (isWork) FINISH_ANNOUNCE_AT else START_ANNOUNCE_AT, seconds)

        // Walk each second explicitly. waitUntil() targets an absolute point
        // on the logical clock, so drift can never skip a digit.
        for (sec in seconds downTo 1) {
            val deadline = phaseStartMs + (seconds - sec) * 1000L
            waitUntil(deadline)
            val now = elapsedMs()
            _uiState.update { it.copy(remainingSeconds = sec, elapsedMs = now) }
            // Skip digits whose window was blown past (e.g. returning from a
            // long background gap) so we never fire a burst of stale clips.
            if (sec <= announceFrom && now - deadline < ANNOUNCE_WINDOW_MS) {
                val resId = AudioHelper.digitRes(sec)
                if (resId != 0) audio.play(resId)
            }
        }

        // Fires as the phase hits zero.
        waitUntil(phaseStartMs + seconds * 1000L)
        _uiState.update { it.copy(remainingSeconds = 0, elapsedMs = elapsedMs()) }
        audio.play(if (isWork) R.raw.done else R.raw.begin)
    }

    /** Suspends until the logical clock reaches [target]; freezes while paused. */
    private suspend fun waitUntil(target: Long) {
        while (true) {
            if (_uiState.value.isPaused) {
                delay(PAUSE_POLL_MS)
                continue
            }
            val remaining = target - elapsedMs()
            if (remaining <= 0) return
            delay(minOf(remaining, PAUSE_POLL_MS.toLong()).coerceAtLeast(1L))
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
        const val PAUSE_POLL_MS = 100L
        const val FINISH_ANNOUNCE_AT = 5
        const val START_ANNOUNCE_AT = 3
        const val ANNOUNCE_WINDOW_MS = 900L
    }
}
