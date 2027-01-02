package com.infiniteascension.core.application.usecase

import com.infiniteascension.core.domain.hero.HeroLocation
import com.infiniteascension.core.domain.relationship.HeroPair
import com.infiniteascension.core.domain.relationship.Relationship
import com.infiniteascension.core.domain.relationship.RelationshipEvent
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RelationshipUseCaseTest {
    private val world = FakeWorld()

    @Test
    fun sharedTimeCountsOnlyInTheSamePlaceAndOncePerCooldown() = runBlocking {
        val a = world.add("a")
        val b = world.add("b")
        world.add("c", location = HeroLocation.BASE_WORLD)
        val pair = HeroPair.of(a, b)

        world.relationships.sharedTime()
        world.relationships.sharedTime()
        assertEquals(setOf(pair), world.relationshipRows.value.keys)
        assertEquals(1, world.relationshipRows.value.getValue(pair).friendship)

        world.now += Relationship.SHARED_TIME_COOLDOWN_MS
        world.relationships.sharedTime()
        assertEquals(2, world.relationshipRows.value.getValue(pair).friendship)
    }

    @Test
    fun oneHeroNeverHasARelationship() = runBlocking {
        val a = world.add("a")
        world.relationships.sharedTime()
        world.relationships(listOf(a, a), RelationshipEvent.EXPEDITION_VICTORY)
        assertTrue(world.relationshipRows.value.isEmpty())
    }

    @Test
    fun aPartyEventReachesEveryPair() = runBlocking {
        val party = listOf(world.add("a"), world.add("b"), world.add("c"))
        world.relationships(party, RelationshipEvent.EXPEDITION_VICTORY)
        assertEquals(3, world.relationshipRows.value.size)
        assertTrue(world.relationshipRows.value.values.all { it.trust == 5 })
    }
}
