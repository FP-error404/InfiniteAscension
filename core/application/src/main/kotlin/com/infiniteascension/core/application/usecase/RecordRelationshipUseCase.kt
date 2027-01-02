package com.infiniteascension.core.application.usecase

import com.infiniteascension.core.application.repository.HeroRepository
import com.infiniteascension.core.application.repository.RelationshipRepository
import com.infiniteascension.core.application.repository.TransactionRunner
import com.infiniteascension.core.common.HeroId
import com.infiniteascension.core.domain.hero.Hero
import com.infiniteascension.core.domain.hero.HeroLifeState
import com.infiniteascension.core.domain.relationship.HeroPair
import com.infiniteascension.core.domain.relationship.Relationship
import com.infiniteascension.core.domain.relationship.RelationshipEvent
import kotlinx.coroutines.flow.first

/** The only way relationships change. With fewer than two Heroes nothing is ever written. */
class RecordRelationshipUseCase(
    private val transaction: TransactionRunner,
    private val heroes: HeroRepository,
    private val relationships: RelationshipRepository,
    private val clock: () -> Long
) {
    /** [event] happened to all of [party] together. */
    suspend operator fun invoke(party: List<HeroId>, event: RelationshipEvent) {
        transaction.inTransaction<Unit> {
            val members = party.distinct().mapNotNull { heroes.findById(it) }
                .filter { it.lifeState != HeroLifeState.DEAD }
            forEachPair(members) { a, b -> update(a, b, event) }
        }
    }

    /** Heroes standing in the same place of the base slowly warm to each other. */
    suspend fun sharedTime() {
        // Read outside the transaction: a Room flow must not be collected inside one.
        val present = heroes.observeAll().first()
            .filter { it.lifeState != HeroLifeState.DEAD && it.location.isAtBase }
        if (present.size < 2) return
        transaction.inTransaction<Unit> {
            present.groupBy { it.location }.values.forEach { together ->
                forEachPair(together) { a, b -> update(a, b, RelationshipEvent.SHARED_TIME) }
            }
        }
    }

    private suspend fun update(a: Hero, b: Hero, event: RelationshipEvent) {
        val pair = HeroPair.of(a.id, b.id)
        var current = relationships.find(pair) ?: Relationship(pair)
        if (event == RelationshipEvent.SHARED_TIME) {
            val now = clock()
            val last = current.lastSharedTimeAtEpochMs
            if (last != null && now - last < Relationship.SHARED_TIME_COOLDOWN_MS) return
            current = current.copy(lastSharedTimeAtEpochMs = now)
        }
        val first = if (a.id == pair.first) a else b
        val second = if (first === a) b else a
        relationships.save(
            current.after(event, first.identity.personalityTraits, second.identity.personalityTraits)
        )
    }

    private suspend fun forEachPair(members: List<Hero>, block: suspend (Hero, Hero) -> Unit) {
        for (i in members.indices) {
            for (j in i + 1 until members.size) block(members[i], members[j])
        }
    }
}
