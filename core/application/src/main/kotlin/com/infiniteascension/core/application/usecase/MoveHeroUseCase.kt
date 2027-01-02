package com.infiniteascension.core.application.usecase

import com.infiniteascension.core.application.repository.BaseRepository
import com.infiniteascension.core.application.repository.HeroRepository
import com.infiniteascension.core.application.repository.TransactionRunner
import com.infiniteascension.core.common.HeroId
import com.infiniteascension.core.domain.hero.HeroActivityState
import com.infiniteascension.core.domain.hero.HeroLocation
import com.infiniteascension.core.domain.hero.isOpenToHeroes

enum class MoveResult { MOVED, UNKNOWN_HERO, HERO_BUSY, INVALID_DESTINATION, ROOM_CLOSED, HERO_ELSEWHERE }

/** The only way a player changes where a Hero stands. Read, check and write are one transaction. */
class MoveHeroUseCase(
    private val transaction: TransactionRunner,
    private val heroes: HeroRepository,
    private val rooms: BaseRepository
) {
    /** [from], when given, refuses a late request for a Hero who has since been moved elsewhere. */
    suspend operator fun invoke(id: HeroId, destination: HeroLocation, from: HeroLocation? = null): MoveResult =
        transaction.inTransaction {
            val hero = heroes.findById(id)
            val room = destination.room
            when {
                hero == null -> MoveResult.UNKNOWN_HERO
                hero.activityState != HeroActivityState.AVAILABLE -> MoveResult.HERO_BUSY
                from != null && hero.location != from -> MoveResult.HERO_ELSEWHERE
                !destination.isAtBase -> MoveResult.INVALID_DESTINATION
                room != null && rooms.all().none { it.type == room && it.isOpenToHeroes() } ->
                    MoveResult.ROOM_CLOSED
                else -> {
                    if (hero.location != destination) heroes.save(hero.moveTo(destination))
                    MoveResult.MOVED
                }
            }
        }
}
