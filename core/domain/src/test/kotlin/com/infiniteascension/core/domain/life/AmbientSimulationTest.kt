package com.infiniteascension.core.domain.life

import com.infiniteascension.core.common.HeroId
import com.infiniteascension.core.common.HeroTemplateId
import com.infiniteascension.core.domain.hero.Hero
import com.infiniteascension.core.domain.hero.HeroActivityState
import com.infiniteascension.core.domain.hero.HeroClassType
import com.infiniteascension.core.domain.hero.HeroCondition
import com.infiniteascension.core.domain.hero.HeroIdentity
import com.infiniteascension.core.domain.hero.HeroLifeState
import com.infiniteascension.core.domain.hero.HeroLocation
import com.infiniteascension.core.domain.hero.HeroProgression
import com.infiniteascension.core.domain.hero.HeroRarity
import com.infiniteascension.core.domain.hero.PersonalityTrait
import com.infiniteascension.core.domain.player.WorldPosition
import com.infiniteascension.core.domain.world.BodyShape
import com.infiniteascension.core.domain.world.CollisionWorld
import com.infiniteascension.core.domain.world.WorldBox
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AmbientSimulationTest {
    private val wall = WorldBox(180f, 60f, 220f, 240f)

    private fun world(obstacle: WorldBox) =
        CollisionWorld(WorldBox(0f, 0f, 400f, 300f), listOf(obstacle), BodyShape(6f, 7f, 1f))

    private fun p(x: Float, y: Float) = WorldPosition(x, y)

    private fun scene(door: HeroLocation): Scene {
        val collision = world(wall)
        val floor = listOf(40, 100, 300, 360).flatMap { x -> listOf(60, 130, 200, 270).map { p(x.toFloat(), it.toFloat()) } }
        return Scene(
            collision,
            floor,
            mapOf(
                SpotKind.FLOOR to floor,
                SpotKind.FACILITY to listOf(p(40f, 280f), p(360f, 280f)),
                SpotKind.REST to listOf(p(360f, 40f)),
                SpotKind.TRAINING to listOf(p(40f, 40f))
            ),
            mapOf(door to p(100f, 290f))
        )
    }

    private val scenes = mapOf(
        HeroLocation.LOBBY to scene(HeroLocation.BASE_WORLD),
        HeroLocation.BASE_WORLD to scene(HeroLocation.LOBBY)
    )
    private val open = setOf(HeroLocation.LOBBY, HeroLocation.BASE_WORLD)

    private fun hero(
        id: String,
        location: HeroLocation = HeroLocation.LOBBY,
        activity: HeroActivityState = HeroActivityState.AVAILABLE,
        life: HeroLifeState = HeroLifeState.ALIVE,
        traits: Set<PersonalityTrait> = emptySet()
    ) = Hero(
        HeroIdentity(HeroId(id), HeroTemplateId("t"), id, HeroRarity.COMMON, HeroClassType.WARRIOR, traits),
        HeroProgression(),
        HeroCondition(currentHp = if (life == HeroLifeState.DEAD) 0 else 100, maxHp = 100),
        life,
        activity,
        location = location
    )

    private fun simulation(vararg heroes: Hero, seed: Long = 7L, saved: List<HeroPosition> = emptyList()) =
        AmbientSimulation(scenes, seed, saved).also { it.sync(heroes.toList(), open) }

    private fun AmbientSimulation.live(seconds: Int): List<TravelRequest> =
        (1..seconds * AmbientRules.TICKS_PER_SECOND).flatMap { tick() }

    private fun AmbientSimulation.secondsUntilTravel(limit: Int = 600): Int? =
        (1..limit * AmbientRules.TICKS_PER_SECOND).firstOrNull { tick().isNotEmpty() }
            ?.div(AmbientRules.TICKS_PER_SECOND)

    @Test
    fun thePathGoesAroundAWallInClearLegs() {
        val collision = world(wall)
        val from = p(60f, 150f)
        val path = requireNotNull(PathFinder(collision).find(from, p(340f, 150f)))

        assertFalse(collision.isClear(from, p(340f, 150f)))
        assertTrue(path.size > 1)
        (listOf(from) + path).zipWithNext().forEach { (a, b) -> assertTrue("$a $b", collision.isClear(a, b)) }
        assertEquals(p(340f, 150f), path.last())
        assertNull(PathFinder(collision).find(from, p(200f, 150f)))
    }

    @Test
    fun anIdleHeroWalksAndNeverEntersTheWall() {
        val simulation = simulation(hero("a"))
        // A hair smaller, so rounding while grazing a corner is not counted as entering.
        val inside = world(WorldBox(180.01f, 60.01f, 219.99f, 239.99f))
        val seen = mutableSetOf<HeroAction>()
        val places = mutableSetOf<WorldPosition>()
        repeat(120 * AmbientRules.TICKS_PER_SECOND) {
            simulation.tick()
            val actor = simulation.actors().single()
            assertTrue("${actor.position}", inside.isFree(actor.position.x, actor.position.y))
            seen += actor.action
            places += actor.position
        }
        assertTrue(HeroAction.WALKING in seen)
        assertTrue(seen.size >= 3)
        assertTrue(places.size > 30)
    }

    @Test
    fun theSameSeedGivesTheSameLife() {
        val first = simulation(hero("a"), hero("b"))
        val second = simulation(hero("b"), hero("a"))
        repeat(3_000) {
            assertEquals(first.tick(), second.tick())
            assertEquals(first.actors(), second.actors())
        }
    }

    @Test
    fun heroesDoNotStandOnEachOther() {
        val simulation = simulation(hero("a"), hero("b"), hero("c"), hero("d"))
        repeat(6_000) {
            simulation.tick()
            val standing = simulation.actors().filter { it.action != HeroAction.WALKING }
            standing.forEachIndexed { i, a ->
                standing.drop(i + 1).forEach { b ->
                    assertFalse("$a $b", AmbientRules.crowds(a.position, b.position))
                }
            }
        }
    }

    @Test
    fun anInjuredHeroRestsAndNeverLeaves() {
        val simulation = simulation(
            hero("a", activity = HeroActivityState.RESTING, life = HeroLifeState.INJURED)
        )
        assertTrue(simulation.live(400).isEmpty())
        val actor = simulation.actors().single()
        assertEquals(HeroAction.RESTING, actor.action)
        assertEquals(p(360f, 40f), actor.position)
    }

    @Test
    fun aTrainingHeroTrains() {
        val simulation = simulation(hero("a", activity = HeroActivityState.TRAINING))
        assertTrue(simulation.live(60).isEmpty())
        assertEquals(HeroAction.TRAINING, simulation.actors().single().action)
        assertEquals(p(40f, 40f), simulation.actors().single().position)
    }

    @Test
    fun anIdleHeroAsksToLeaveAndArrivesAtTheOtherDoor() {
        val simulation = simulation(hero("a"))
        var request: TravelRequest? = null
        repeat(200 * AmbientRules.TICKS_PER_SECOND) {
            if (request == null) request = simulation.tick().firstOrNull()
        }
        assertNotNull(request)
        assertEquals(HeroLocation.BASE_WORLD, request?.destination)

        simulation.sync(listOf(hero("a", HeroLocation.BASE_WORLD)), open)
        val actor = simulation.actors().single()
        assertEquals(HeroLocation.BASE_WORLD, actor.location)
        assertEquals(p(100f, 290f), actor.position)
    }

    @Test
    fun aHeroMovedByThePlayerStaysPut() {
        val simulation = simulation(hero("a"))
        simulation.sync(listOf(hero("a", HeroLocation.BASE_WORLD)), open)

        assertTrue(simulation.live(AmbientRules.PLAYER_CHOICE_SECONDS).isEmpty())
    }

    @Test
    fun closedPlacesAreNeverRequested() {
        val simulation = AmbientSimulation(scenes, 7L)
        simulation.sync(listOf(hero("a")), setOf(HeroLocation.LOBBY))

        assertTrue(simulation.live(400).isEmpty())
    }

    @Test
    fun impulsiveHeroesLeaveSoonerThanCautiousOnes() {
        fun total(trait: PersonalityTrait) = (1L..10L).sumOf {
            requireNotNull(simulation(hero("a", traits = setOf(trait)), seed = it).secondsUntilTravel())
        }
        val impulsive = total(PersonalityTrait.IMPULSIVE)
        val cautious = total(PersonalityTrait.CAUTIOUS)

        assertTrue("$impulsive $cautious", impulsive < cautious)
    }

    @Test
    fun awayAndDeadHeroesAreNotSimulated() {
        val simulation = simulation(
            hero("a", HeroLocation.EXPEDITION, HeroActivityState.EXPEDITION),
            hero("b", HeroLocation.NONE, HeroActivityState.NONE, HeroLifeState.DEAD)
        )
        assertTrue(simulation.actors().isEmpty())
    }

    @Test
    fun aRememberedPlaceCountsOnlyForTheSameLocationAndFreeFloor() {
        fun remembered(location: HeroLocation, at: WorldPosition) =
            simulation(hero("a"), saved = listOf(HeroPosition(HeroId("a"), location, at, true)))
                .actors().single()

        assertEquals(p(300f, 130f), remembered(HeroLocation.LOBBY, p(300f, 130f)).position)
        assertTrue(remembered(HeroLocation.LOBBY, p(300f, 130f)).facingLeft)
        assertEquals(p(40f, 60f), remembered(HeroLocation.BASE_WORLD, p(300f, 130f)).position)
        assertEquals(p(40f, 60f), remembered(HeroLocation.LOBBY, p(200f, 150f)).position)
    }
}
