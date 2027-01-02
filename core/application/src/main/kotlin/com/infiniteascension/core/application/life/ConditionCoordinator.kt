package com.infiniteascension.core.application.life

import com.infiniteascension.core.application.repository.ProgressRepository
import com.infiniteascension.core.application.repository.TrainingRepository
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The earliest moment at which a stored rest or training ends; null when nothing is running. */
fun nextConditionDeadline(progress: ProgressRepository, training: TrainingRepository): Flow<Long?> =
    combine(progress.observeRecoveries(), training.observeAll()) { rests, sessions ->
        (rests.values + sessions.map { it.endsAtEpochMs }).minOrNull()
    }

/**
 * The one process-wide timer for rests and training. While the app is in front it sleeps until
 * the next stored deadline and then resolves; coming back to the front resolves at once. The
 * database is the source of truth, so no screen has to be open and nothing is lost when the
 * process ends.
 */
class ConditionCoordinator(
    private val deadlines: Flow<Long?>,
    private val resolve: suspend () -> Unit,
    private val sharedTime: suspend () -> Unit,
    private val clock: () -> Long,
    private val pause: suspend (Long) -> Unit = { delay(it) },
    private val onError: (Throwable) -> Unit = {}
) {
    private val foreground = MutableStateFlow(false)

    fun setForeground(value: Boolean) {
        foreground.value = value
    }

    /** Runs until cancelled. Call it once per process. */
    suspend fun run(): Unit = coroutineScope {
        launch {
            foreground.collectLatest { front ->
                while (front) {
                    guard(sharedTime)
                    pause(SHARED_TIME_CHECK_MILLIS)
                }
            }
        }
        foreground.collectLatest { front ->
            if (!front) return@collectLatest
            // Once per return to the front: catches up on whatever ended while nobody was looking.
            guard(resolve)
            deadlines.distinctUntilChanged().collectLatest { next -> if (next != null) waitFor(next) }
        }
    }

    private suspend fun waitFor(deadline: Long) {
        // A successful resolve changes the deadline, which cancels this wait.
        while (true) {
            val wait = deadline - clock()
            if (wait > 0) {
                // Bounded, so a changed device clock is noticed.
                pause(minOf(wait, MAX_SLEEP_MILLIS))
            } else {
                guard(resolve)
                pause(RETRY_MILLIS)
            }
        }
    }

    /** A write that has started is allowed to finish even if the app leaves the front. */
    private suspend fun guard(block: suspend () -> Unit) {
        try {
            withContext(NonCancellable) { block() }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            onError(error)
        }
    }

    companion object {
        const val MAX_SLEEP_MILLIS = 30_000L
        const val RETRY_MILLIS = 5_000L
        const val SHARED_TIME_CHECK_MILLIS = 60_000L
    }
}
