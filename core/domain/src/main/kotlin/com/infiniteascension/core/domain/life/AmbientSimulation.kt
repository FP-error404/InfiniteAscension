package com.infiniteascension.core.domain.life

import com.infiniteascension.core.common.HeroId
import com.infiniteascension.core.domain.hero.Hero
import com.infiniteascension.core.domain.hero.HeroActivityState
import com.infiniteascension.core.domain.hero.HeroLifeState
import com.infiniteascension.core.domain.hero.HeroLocation
import com.infiniteascension.core.domain.player.WorldPosition
import kotlin.math.abs
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Ambient life of the Heroes in the base, advanced in fixed ticks and independent of any
 * renderer. The same Heroes, seed and calls always give the same behaviour. It never changes
 * a Hero: leaving a place is only requested. Not thread safe.
 */
class AmbientSimulation(
    private val scenes: Map<HeroLocation, Scene>,
    private val seed: Long,
    saved: List<HeroPosition> = emptyList()
) {
    private val finders = scenes.mapValues { PathFinder(it.value.collision) }
    private val remembered = saved.associateBy { it.heroId.value }.toMutableMap()
    private val walkers = sortedMapOf<String, Walker>()
    private var open: Set<HeroLocation> = emptySet()

    /** Takes over the latest Hero state. [openLocations] are the places that may be visited. */
    fun sync(heroes: List<Hero>, openLocations: Set<HeroLocation>) {
        open = openLocations
        val present = heroes.filter { it.location in scenes }.associateBy { it.id.value }
        walkers.keys.retainAll(present.keys)
        for (key in present.keys.sorted()) {
            val hero = present.getValue(key)
            val walker = walkers[key]
            if (walker == null) {
                add(hero)
            } else {
                if (walker.location != hero.location) relocate(walker, hero.location)
                val condition = conditionOf(hero)
                if (walker.condition != condition) walker.interrupt()
                walker.condition = condition
                walker.temperament = temperamentOf(hero)
            }
        }
    }

    /** Advances one tick and returns the Heroes who reached a door and want to pass. */
    fun tick(): List<TravelRequest> {
        val requests = mutableListOf<TravelRequest>()
        for (walker in walkers.values) {
            if (walker.stayTicks > 0) walker.stayTicks--
            when {
                walker.path.isNotEmpty() -> {
                    step(walker)
                    if (walker.path.isEmpty()) arrive(walker, requests)
                }
                walker.ticksLeft > 0 -> {
                    walker.ticksLeft--
                    if (walker.action == HeroAction.LOOKING &&
                        walker.ticksLeft % AmbientRules.TICKS_PER_SECOND == 0
                    ) {
                        walker.facingLeft = !walker.facingLeft
                    }
                }
                else -> {
                    if (walker.travelTo != null) {
                        // The door did not open for this Hero; try again much later.
                        walker.travelTo = null
                        walker.stayTicks = stayTicks(walker)
                    }
                    decide(walker)
                }
            }
        }
        return requests
    }

    fun actors(): List<AmbientActor> = walkers.values.map {
        AmbientActor(it.id, it.location, it.position, it.facingLeft, it.action)
    }

    fun positions(): List<HeroPosition> = walkers.values.map {
        HeroPosition(it.id, it.location, it.position, it.facingLeft)
    }

    private fun add(hero: Hero) {
        val scene = scenes.getValue(hero.location)
        val walker = Walker(
            hero.id,
            hero.location,
            WorldPosition(0f, 0f),
            Random(seed * 31 + hero.id.value.hashCode()),
            conditionOf(hero),
            temperamentOf(hero)
        )
        val memory = remembered.remove(hero.id.value)?.takeIf {
            it.location == hero.location &&
                scene.collision.isFree(it.position.x, it.position.y) &&
                isVacant(walker, it.position)
        }
        walker.position = memory?.position ?: slotFor(walker, scene)
        walker.facingLeft = memory?.facingLeft ?: false
        walker.stayTicks = stayTicks(walker)
        walker.ticksLeft = seconds(walker, 1, 3)
        walkers[hero.id.value] = walker
    }

    private fun relocate(walker: Walker, destination: HeroLocation) {
        val requested = walker.travelTo == destination
        val previous = walker.location
        walker.interrupt()
        walker.location = destination
        val scene = scenes.getValue(destination)
        val door = scene.doors[previous]
        walker.position = if (door != null) near(walker, scene, door) else slotFor(walker, scene)
        walker.stayTicks = if (requested) {
            stayTicks(walker)
        } else {
            AmbientRules.PLAYER_CHOICE_SECONDS * AmbientRules.TICKS_PER_SECOND
        }
        walker.ticksLeft = seconds(walker, 1, 2)
    }

    private fun decide(walker: Walker) {
        val scene = scenes.getValue(walker.location)
        when {
            walker.condition == Condition.TRAINING ->
                settle(walker, scene.spots(SpotKind.TRAINING), HeroAction.TRAINING)
            walker.condition == Condition.RESTING ->
                settle(walker, scene.spots(SpotKind.REST), HeroAction.RESTING)
            walker.stayTicks == 0 && startTravel(walker, scene) -> Unit
            else -> pastime(walker, scene)
        }
    }

    /** Goes to a fitting spot once, then stays there doing [action]. */
    private fun settle(walker: Walker, spots: List<WorldPosition>, action: HeroAction) {
        val there = spots.any { distance(it, walker.position) <= SETTLED }
        if (there || !walkToAny(walker, scenes.getValue(walker.location), spots, action)) {
            act(walker, action)
        }
    }

    private fun startTravel(walker: Walker, scene: Scene): Boolean {
        val exits = scene.doors.keys.filter { it in open && it != walker.location }.sorted()
        if (exits.isEmpty()) return false
        val destination = weighted(walker.random, exits.map { it to walker.temperament.appeal(it) })
        val door = scene.doors.getValue(destination)
        // One Hero at a time in a doorway.
        if (!isVacant(walker, door) || !walkTo(walker, door, HeroAction.IDLE)) return false
        walker.travelTo = destination
        return true
    }

    private fun pastime(walker: Walker, scene: Scene) {
        val mood = walker.temperament
        val choice = weighted(
            walker.random,
            listOf(
                Pastime.IDLE to mood.idle,
                Pastime.LOOK to mood.look,
                Pastime.WALK to mood.walk,
                Pastime.FACILITY to mood.facility,
                Pastime.COMPANY to mood.company
            )
        )
        val moved = when (choice) {
            Pastime.IDLE, Pastime.LOOK -> false
            Pastime.WALK -> walkToAny(walker, scene, scene.spots(SpotKind.FLOOR), HeroAction.IDLE)
            Pastime.FACILITY ->
                walkToAny(walker, scene, scene.spots(SpotKind.FACILITY), HeroAction.INTERACTING)
            Pastime.COMPANY -> joinSomeone(walker, scene)
        }
        if (!moved) act(walker, if (choice == Pastime.LOOK) HeroAction.LOOKING else HeroAction.IDLE)
    }

    private fun joinSomeone(walker: Walker, scene: Scene): Boolean {
        val others = walkers.values.filter { it !== walker && it.location == walker.location }
        if (others.isEmpty()) return false
        val friend = others[walker.random.nextInt(others.size)]
        val beside = scene.spots(SpotKind.FLOOR)
            .filter { isVacant(walker, it) }
            .minByOrNull { distance(it, friend.position) }
            ?: return false
        return walkTo(walker, beside, HeroAction.IDLE)
    }

    private fun walkToAny(walker: Walker, scene: Scene, spots: List<WorldPosition>, then: HeroAction): Boolean {
        val vacant = spots.filter { isVacant(walker, it) && scene.collision.isFree(it.x, it.y) }
        if (vacant.isEmpty()) return false
        return walkTo(walker, vacant[walker.random.nextInt(vacant.size)], then)
    }

    private fun walkTo(walker: Walker, target: WorldPosition, then: HeroAction): Boolean {
        val path = finders.getValue(walker.location).find(walker.position, target) ?: return false
        walker.path.addAll(path)
        walker.action = HeroAction.WALKING
        walker.afterWalk = then
        return true
    }

    private fun step(walker: Walker) {
        val target = walker.path.first()
        val dx = target.x - walker.position.x
        val dy = target.y - walker.position.y
        val length = sqrt(dx * dx + dy * dy)
        if (abs(dx) > 0.5f) walker.facingLeft = dx < 0f
        val stride = AmbientRules.WALK_PER_TICK * walker.temperament.pace
        if (length <= stride) {
            walker.position = target
            walker.path.removeFirst()
        } else {
            val share = stride / length
            walker.position = WorldPosition(walker.position.x + dx * share, walker.position.y + dy * share)
        }
    }

    private fun arrive(walker: Walker, requests: MutableList<TravelRequest>) {
        val destination = walker.travelTo
        if (destination == null) {
            act(walker, walker.afterWalk)
            return
        }
        walker.action = HeroAction.IDLE
        walker.ticksLeft = DOOR_WAIT_SECONDS * AmbientRules.TICKS_PER_SECOND
        if (destination in open) requests += TravelRequest(walker.id, destination, walker.location)
    }

    private fun act(walker: Walker, action: HeroAction) {
        walker.action = action
        walker.ticksLeft = when (action) {
            HeroAction.IDLE -> seconds(walker, 2, 5)
            HeroAction.LOOKING -> seconds(walker, 2, 4)
            HeroAction.INTERACTING -> seconds(walker, 3, 6)
            HeroAction.TRAINING -> seconds(walker, 4, 8)
            HeroAction.RESTING -> seconds(walker, 5, 10)
            HeroAction.WALKING -> 0
        }
    }

    private fun seconds(walker: Walker, least: Int, most: Int): Int {
        val ticks = walker.random.nextInt(
            least * AmbientRules.TICKS_PER_SECOND, most * AmbientRules.TICKS_PER_SECOND + 1
        )
        return (ticks * walker.temperament.pauseFactor).toInt()
    }

    private fun stayTicks(walker: Walker): Int {
        val ticks = walker.random.nextInt(
            MIN_STAY_SECONDS * AmbientRules.TICKS_PER_SECOND,
            MAX_STAY_SECONDS * AmbientRules.TICKS_PER_SECOND + 1
        )
        return (ticks * walker.temperament.stayFactor).toInt()
    }

    /** Nobody else in the same place stands, or is heading to stand, on top of [spot]. */
    private fun isVacant(walker: Walker, spot: WorldPosition): Boolean = walkers.values.none {
        it !== walker && it.location == walker.location &&
            AmbientRules.crowds(it.path.lastOrNull() ?: it.position, spot)
    }

    private fun slotFor(walker: Walker, scene: Scene): WorldPosition =
        scene.slots.firstOrNull { isVacant(walker, it) }
            ?: scene.spots(SpotKind.FLOOR).firstOrNull { isVacant(walker, it) }
            // A full room stacks rather than losing a Hero.
            ?: scene.slots.firstOrNull()
            ?: scene.collision.nearestFree(WorldPosition(0f, 0f))

    private fun near(walker: Walker, scene: Scene, door: WorldPosition): WorldPosition =
        DOORSTEPS.asSequence()
            .map { (dx, dy) -> WorldPosition(door.x + dx, door.y + dy) }
            .firstOrNull { scene.collision.isFree(it.x, it.y) && isVacant(walker, it) }
            ?: scene.collision.nearestFree(door)

    private fun temperamentOf(hero: Hero) = Temperament.of(hero.identity.personalityTraits).under(hero)

    private fun conditionOf(hero: Hero): Condition = when {
        hero.activityState == HeroActivityState.TRAINING -> Condition.TRAINING
        hero.activityState == HeroActivityState.RESTING ||
            hero.lifeState == HeroLifeState.INJURED ||
            hero.condition.fatigue >= AmbientRules.EXHAUSTED_FATIGUE -> Condition.RESTING
        else -> Condition.FREE
    }

    private fun distance(a: WorldPosition, b: WorldPosition): Float {
        val dx = a.x - b.x
        val dy = a.y - b.y
        return sqrt(dx * dx + dy * dy)
    }

    private fun <T> weighted(random: Random, options: List<Pair<T, Int>>): T {
        var roll = random.nextInt(options.sumOf { it.second.coerceAtLeast(0) }.coerceAtLeast(1))
        for ((value, weight) in options) {
            roll -= weight.coerceAtLeast(0)
            if (roll < 0) return value
        }
        return options.first().first
    }

    private enum class Condition { FREE, TRAINING, RESTING }

    private enum class Pastime { IDLE, LOOK, WALK, FACILITY, COMPANY }

    private class Walker(
        val id: HeroId,
        var location: HeroLocation,
        var position: WorldPosition,
        val random: Random,
        var condition: Condition,
        var temperament: Temperament
    ) {
        var facingLeft = false
        var action = HeroAction.IDLE
        var afterWalk = HeroAction.IDLE
        var ticksLeft = 0
        var stayTicks = 0
        var travelTo: HeroLocation? = null
        val path = ArrayDeque<WorldPosition>()

        fun interrupt() {
            path.clear()
            travelTo = null
            ticksLeft = 0
            action = HeroAction.IDLE
        }
    }

    private companion object {
        const val SETTLED = 4f
        const val MIN_STAY_SECONDS = 45
        const val MAX_STAY_SECONDS = 90
        const val DOOR_WAIT_SECONDS = 2
        val DOORSTEPS = listOf(
            0f to 0f, -24f to 0f, 24f to 0f, 0f to -38f, -24f to -38f,
            24f to -38f, -48f to 0f, 48f to 0f, 0f to 38f
        )
    }
}
