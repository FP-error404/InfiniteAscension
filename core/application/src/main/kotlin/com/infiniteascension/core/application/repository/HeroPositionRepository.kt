package com.infiniteascension.core.application.repository

import com.infiniteascension.core.domain.life.HeroPosition

/** Remembered standing places, at most one per Hero. */
interface HeroPositionRepository {
    suspend fun all(): List<HeroPosition>
    suspend fun saveAll(positions: List<HeroPosition>)
}
