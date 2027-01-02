package com.infiniteascension.core.domain.life

import com.infiniteascension.core.common.HeroId
import com.infiniteascension.core.domain.condition.ConditionRules
import com.infiniteascension.core.domain.hero.HeroLocation
import com.infiniteascension.core.domain.player.WorldPosition
import com.infiniteascension.core.domain.world.CollisionWorld
import kotlin.math.abs

enum class HeroAction { IDLE, LOOKING, WALKING, RESTING, TRAINING, INTERACTING }

enum class SpotKind { FLOOR, FACILITY, TRAINING, REST }

/** The floor of one place in the base. [doors] leads to the places next to it. */
class Scene(
    val collision: CollisionWorld,
    /** Where Heroes with no remembered position are first placed. */
    val slots: List<WorldPosition>,
    private val spots: Map<SpotKind, List<WorldPosition>>,
    val doors: Map<HeroLocation, WorldPosition>
) {
    fun spots(kind: SpotKind): List<WorldPosition> = spots[kind].orEmpty()
}

data class AmbientActor(
    val heroId: HeroId,
    val location: HeroLocation,
    val position: WorldPosition,
    val facingLeft: Boolean,
    val action: HeroAction
)

/** A remembered standing place. It counts only while the Hero is still at [location]. */
data class HeroPosition(
    val heroId: HeroId,
    val location: HeroLocation,
    val position: WorldPosition,
    val facingLeft: Boolean
)

/** The simulation asks; only a use case may actually move a Hero, and only from [origin]. */
data class TravelRequest(val heroId: HeroId, val destination: HeroLocation, val origin: HeroLocation)

object AmbientRules {
    const val TICKS_PER_SECOND = 30
    const val WALK_PER_TICK = 1f
    const val EXHAUSTED_FATIGUE = ConditionRules.EXHAUSTED_FATIGUE
    const val PLAYER_CHOICE_SECONDS = 180
    const val SPACE_X = 24f
    const val SPACE_Y = 36f

    /** Two standing Heroes closer than this would be drawn on top of each other. */
    fun crowds(a: WorldPosition, b: WorldPosition): Boolean =
        abs(a.x - b.x) < SPACE_X && abs(a.y - b.y) <= SPACE_Y
}
