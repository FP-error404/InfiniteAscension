package com.infiniteascension.core.domain.relationship

import com.infiniteascension.core.common.HeroId
import com.infiniteascension.core.domain.hero.PersonalityTrait
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class RelationshipTest {
    private val a = HeroId("a")
    private val b = HeroId("b")
    private val fresh = Relationship(HeroPair.of(b, a))
    private val none = emptySet<PersonalityTrait>()

    private fun Relationship.values() = listOf(friendship, trust, respect, rivalry)

    @Test
    fun aPairIsTwoDifferentHeroesInOneOrder() {
        assertEquals(HeroPair.of(a, b), HeroPair.of(b, a))
        assertThrows(IllegalArgumentException::class.java) { HeroPair.of(a, a) }
        assertThrows(IllegalArgumentException::class.java) { HeroPair(a, a) }
        assertThrows(IllegalArgumentException::class.java) { HeroPair(b, a) }
        assertThrows(IllegalArgumentException::class.java) { fresh.copy(trust = 101) }
        assertThrows(IllegalArgumentException::class.java) { fresh.copy(rivalry = -1) }
    }

    @Test
    fun eventsMoveValuesInsideTheirBounds() {
        val won = fresh.after(RelationshipEvent.EXPEDITION_VICTORY, none, none)
        assertEquals(listOf(3, 5, 3, 0), won.values())
        assertEquals(listOf(4, 2, 3, 3), won.after(RelationshipEvent.EXPEDITION_DEFEAT, none, none).values())
        var many = fresh
        repeat(60) { many = many.after(RelationshipEvent.EXPEDITION_VICTORY, none, none) }
        assertEquals(listOf(100, 100, 100, 0), many.values())
        assertEquals(0, fresh.after(RelationshipEvent.EXPEDITION_RETREAT, none, none).trust)
    }

    @Test
    fun loyaltyBuildsTrustAndAmbitionBreedsRivalry() {
        val loyal = setOf(PersonalityTrait.LOYAL)
        val ambitious = setOf(PersonalityTrait.AMBITIOUS)
        assertEquals(6, fresh.after(RelationshipEvent.EXPEDITION_VICTORY, loyal, none).trust)
        assertEquals(3, fresh.after(RelationshipEvent.TRAINED_TOGETHER, ambitious, none).rivalry)
        assertEquals(5, fresh.after(RelationshipEvent.TRAINED_TOGETHER, ambitious, ambitious).rivalry)
    }
}
