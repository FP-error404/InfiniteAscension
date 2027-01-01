package com.infiniteascension.core.domain.hero

/** The one word shown for a Hero, derived from life and activity state. */
enum class HeroStatus { IDLE, DEPLOYED, INJURED, RECOVERING, TRAINING, CRITICAL, FALLEN }

/** [resting] is true while a recovery timer runs for an injured Hero. */
fun Hero.status(resting: Boolean): HeroStatus = when (lifeState) {
    HeroLifeState.DEAD -> HeroStatus.FALLEN
    HeroLifeState.CRITICAL -> HeroStatus.CRITICAL
    HeroLifeState.INJURED -> when {
        activityState == HeroActivityState.EXPEDITION -> HeroStatus.DEPLOYED
        resting -> HeroStatus.RECOVERING
        else -> HeroStatus.INJURED
    }
    HeroLifeState.ALIVE -> when (activityState) {
        HeroActivityState.EXPEDITION -> HeroStatus.DEPLOYED
        HeroActivityState.RESTING -> HeroStatus.RECOVERING
        HeroActivityState.TRAINING -> HeroStatus.TRAINING
        HeroActivityState.AVAILABLE, HeroActivityState.NONE -> HeroStatus.IDLE
    }
}
