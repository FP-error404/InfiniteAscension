package com.infiniteascension.core.domain.progression

import com.infiniteascension.core.domain.base.RoomType
import com.infiniteascension.core.domain.dungeon.FloorCatalog

sealed interface UnlockRequirement {
    data class ClearFloor(val floor: Int) : UnlockRequirement
    data class DefeatBoss(val floor: Int) : UnlockRequirement
    data class CompleteChapter(val chapter: Int) : UnlockRequirement
    /** No rule has been designed yet; such a facility stays sealed. */
    data object Unannounced : UnlockRequirement
}

/** What the player has achieved. */
data class ProgressSnapshot(
    val clearedFloors: Set<Int> = emptySet(),
    val defeatedBosses: Set<Int> = emptySet()
)

/** [reachable] is false while the content needed to meet the requirement is not in the game. */
data class RequirementProgress(val current: Int, val target: Int, val reachable: Boolean) {
    val met: Boolean get() = target > 0 && current >= target
}

object FacilityUnlocks {
    /** The Lobby is always open. RECREATION is the Infirmary. */
    val rules: Map<RoomType, UnlockRequirement> = mapOf(
        RoomType.TRAINING to UnlockRequirement.ClearFloor(1),
        RoomType.SUMMONING to UnlockRequirement.DefeatBoss(1),
        RoomType.RECREATION to UnlockRequirement.ClearFloor(2),
        RoomType.BLACKSMITH to UnlockRequirement.CompleteChapter(1),
        RoomType.SYNTHESIS to UnlockRequirement.Unannounced
    )

    fun title(type: RoomType): String = when (type) {
        RoomType.LOBBY -> "Lobby"
        RoomType.TRAINING -> "Training Room"
        RoomType.SUMMONING -> "Summoning Chamber"
        RoomType.RECREATION -> "Infirmary"
        RoomType.BLACKSMITH -> "Blacksmith"
        RoomType.SYNTHESIS -> "Synthesis Lab"
    }

    fun describe(requirement: UnlockRequirement): String = when (requirement) {
        is UnlockRequirement.ClearFloor -> "Clear Floor %02d".format(requirement.floor)
        is UnlockRequirement.DefeatBoss -> "Defeat the Floor %02d boss".format(requirement.floor)
        is UnlockRequirement.CompleteChapter -> "Complete Chapter %02d".format(requirement.chapter)
        UnlockRequirement.Unannounced -> "Requirement not announced yet"
    }

    fun progress(requirement: UnlockRequirement, snapshot: ProgressSnapshot): RequirementProgress {
        val floors = FloorCatalog.all.map { it.number }.toSet()
        return when (requirement) {
            is UnlockRequirement.ClearFloor -> RequirementProgress(
                if (requirement.floor in snapshot.clearedFloors) 1 else 0, 1, requirement.floor in floors
            )
            // No floor has a separate boss yet.
            is UnlockRequirement.DefeatBoss -> RequirementProgress(
                if (requirement.floor in snapshot.defeatedBosses) 1 else 0, 1, false
            )
            is UnlockRequirement.CompleteChapter -> {
                val first = (requirement.chapter - 1) * FloorCatalog.CHAPTER_LENGTH + 1
                val range = first until first + FloorCatalog.CHAPTER_LENGTH
                RequirementProgress(
                    snapshot.clearedFloors.count { it in range },
                    FloorCatalog.CHAPTER_LENGTH,
                    range.all { it in floors }
                )
            }
            UnlockRequirement.Unannounced -> RequirementProgress(0, 1, false)
        }
    }

    fun earned(snapshot: ProgressSnapshot): Set<RoomType> =
        rules.filterValues { progress(it, snapshot).met }.keys
}
