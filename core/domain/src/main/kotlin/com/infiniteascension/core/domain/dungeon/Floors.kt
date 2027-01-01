package com.infiniteascension.core.domain.dungeon

import com.infiniteascension.core.common.DungeonId
import com.infiniteascension.core.domain.combat.EnemyProfile
import com.infiniteascension.core.domain.hero.HeroStats

data class Reward(
    val experience: Long,
    val gold: Long,
    val material: Long,
    /** Equipment template ids. */
    val equipment: List<String> = emptyList()
)

/** Everything about one floor. A new floor is a new entry here, not new code. */
data class FloorDefinition(
    val id: DungeonId,
    val number: Int,
    val chapter: Int,
    val name: String,
    val summary: String,
    val difficulty: String,
    val recommendedLevel: Int,
    val enemy: EnemyProfile,
    val enemyDescription: String,
    val firstClearReward: Reward,
    val repeatReward: Reward,
    /** May drop on a repeat clear while the player does not own it. */
    val repeatDrop: String? = null,
    val repeatDropPercent: Int = 0,
    val requiredFloor: Int? = null,
    val partySize: Int = 1
)

object FloorCatalog {
    /** Floors per chapter, used by chapter based unlocks. */
    const val CHAPTER_LENGTH = 5

    val FLOOR_01 = FloorDefinition(
        id = DungeonId("floor-01"),
        number = 1,
        chapter = 1,
        name = "The Forgotten Passage",
        summary = "A collapsed corridor under the guild, lit by crystals nobody planted.",
        difficulty = "Novice",
        recommendedLevel = 1,
        enemy = EnemyProfile(
            id = "gloomshard-stalker",
            name = "Gloomshard Stalker",
            maxHp = 106,
            stats = HeroStats(attack = 18, defense = 4, speed = 6),
            heavyEvery = 3,
            heavyName = "Shard Rend"
        ),
        enemyDescription = "Stone and old bone held together by crystal. It crouches before " +
            "a heavy blow: guard then.",
        firstClearReward = Reward(experience = 60, gold = 120, material = 5, equipment = listOf("passage-blade")),
        repeatReward = Reward(experience = 30, gold = 40, material = 2),
        repeatDrop = "shardward-charm",
        repeatDropPercent = 25
    )

    val all: List<FloorDefinition> = listOf(FLOOR_01)

    fun find(id: DungeonId): FloorDefinition? = all.firstOrNull { it.id == id }
}

enum class MissionStatus { LOCKED, AVAILABLE, CLEARED }

fun missionStatus(floor: FloorDefinition, clearedFloors: Set<Int>): MissionStatus = when {
    floor.number in clearedFloors -> MissionStatus.CLEARED
    floor.requiredFloor != null && floor.requiredFloor !in clearedFloors -> MissionStatus.LOCKED
    else -> MissionStatus.AVAILABLE
}
