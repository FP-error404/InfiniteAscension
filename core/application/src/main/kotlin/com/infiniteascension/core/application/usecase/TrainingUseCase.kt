package com.infiniteascension.core.application.usecase

import com.infiniteascension.core.application.repository.BaseRepository
import com.infiniteascension.core.application.repository.HeroRepository
import com.infiniteascension.core.application.repository.ProgressRepository
import com.infiniteascension.core.application.repository.TrainingRepository
import com.infiniteascension.core.application.repository.TransactionRunner
import com.infiniteascension.core.common.HeroId
import com.infiniteascension.core.domain.base.RoomType
import com.infiniteascension.core.domain.condition.ConditionEvent
import com.infiniteascension.core.domain.condition.applyCondition
import com.infiniteascension.core.domain.hero.HeroActivityState
import com.infiniteascension.core.domain.hero.HeroLocation
import com.infiniteascension.core.domain.hero.gainExperience
import com.infiniteascension.core.domain.hero.isOpenToHeroes
import com.infiniteascension.core.domain.relationship.RelationshipEvent
import com.infiniteascension.core.domain.training.TrainingBlock
import com.infiniteascension.core.domain.training.TrainingProgram
import com.infiniteascension.core.domain.training.TrainingSession
import com.infiniteascension.core.domain.training.trainingBlock
import com.infiniteascension.core.domain.training.trainingExperience
import kotlinx.coroutines.flow.first

sealed interface TrainingStartResult {
    data class Started(val session: TrainingSession) : TrainingStartResult
    data class Blocked(val reason: TrainingBlock) : TrainingStartResult
    data object RoomClosed : TrainingStartResult
    data object UnknownHero : TrainingStartResult
}

/**
 * The whole life of a training session. Experience is granted only when the full duration has
 * passed, in the same transaction that removes the session, so it can never be granted twice.
 */
class TrainingUseCase(
    private val transaction: TransactionRunner,
    private val heroes: HeroRepository,
    private val rooms: BaseRepository,
    private val training: TrainingRepository,
    private val progress: ProgressRepository,
    private val relationships: RecordRelationshipUseCase,
    private val clock: () -> Long
) {
    suspend fun start(id: HeroId, program: TrainingProgram): TrainingStartResult = transaction.inTransaction {
        val hero = heroes.findById(id)
        val block = hero?.trainingBlock(program)
        when {
            hero == null -> TrainingStartResult.UnknownHero
            block != null -> TrainingStartResult.Blocked(block)
            rooms.all().none { it.type == RoomType.TRAINING && it.isOpenToHeroes() } -> TrainingStartResult.RoomClosed
            else -> {
                val now = clock()
                val session = TrainingSession(id, program, now, now + program.durationMs)
                heroes.save(hero.startActivity(HeroActivityState.TRAINING, HeroLocation.TRAINING_ROOM))
                training.save(session)
                TrainingStartResult.Started(session)
            }
        }
    }

    /**
     * Ends a session on the player's order. Leaving early costs the fatigue of the time spent
     * and gives no experience; a session that is already over counts as completed.
     * False when there was nothing to stop.
     */
    suspend fun stop(id: HeroId): Boolean = transaction.inTransaction {
        val session = training.find(id)
        if (session == null) {
            false
        } else {
            val now = clock()
            val hero = heroes.findById(id)
            if (session.isFinished(now)) {
                complete(session)
            } else if (hero != null && hero.activityState == HeroActivityState.TRAINING) {
                val duration = session.endsAtEpochMs - session.startedAtEpochMs
                val percent = ((now - session.startedAtEpochMs).coerceAtLeast(0L) * 100 / duration).toInt()
                val stopped = hero.startActivity(HeroActivityState.AVAILABLE, hero.location)
                    .applyCondition(ConditionEvent.TrainingStopped(session.program, percent))
                heroes.save(forceRestIfSpent(stopped, now, progress, rooms))
                training.delete(id)
            } else {
                training.delete(id)
            }
            true
        }
    }

    /** Completes every finished session and frees a Hero whose session no longer exists. */
    suspend fun resolve() {
        // Read outside the transaction: a Room flow must not be collected inside one.
        val busy = heroes.observeAll().first().filter { it.activityState == HeroActivityState.TRAINING }
        transaction.inTransaction<Unit> {
            val now = clock()
            training.all().filter { it.isFinished(now) }.sortedBy { it.endsAtEpochMs }.forEach { complete(it) }
            for (candidate in busy) {
                val hero = heroes.findById(candidate.id) ?: continue
                if (hero.activityState == HeroActivityState.TRAINING && training.find(hero.id) == null) {
                    heroes.save(hero.startActivity(HeroActivityState.AVAILABLE, hero.location))
                }
            }
        }
    }

    private suspend fun complete(session: TrainingSession) {
        val hero = heroes.findById(session.heroId)
        if (hero != null && hero.activityState == HeroActivityState.TRAINING) {
            val experience = trainingExperience(
                session.program, hero.identity.personalityTraits, hero.condition.stress
            )
            val done = hero.gainExperience(experience).hero
                .startActivity(HeroActivityState.AVAILABLE, hero.location)
                .applyCondition(ConditionEvent.TrainingCompleted(session.program))
            heroes.save(forceRestIfSpent(done, session.endsAtEpochMs, progress, rooms))
            // Partners still have their session here, and this one is removed right after,
            // so each shared session is counted once.
            training.all()
                .filter { it.heroId != session.heroId && it.overlapMs(session) >= MIN_SHARED_MILLIS }
                .forEach { relationships(listOf(session.heroId, it.heroId), RelationshipEvent.TRAINED_TOGETHER) }
        }
        training.delete(session.heroId)
    }

    companion object {
        const val MIN_SHARED_MILLIS = 30_000L
    }
}
