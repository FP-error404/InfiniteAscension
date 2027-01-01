package com.infiniteascension.core.domain.progression

import com.infiniteascension.core.common.DungeonId

/** One cleared floor. A floor without a record has never been cleared. */
data class FloorRecord(
    val floorId: DungeonId,
    val floorNumber: Int,
    val clears: Int,
    val firstClearedAtEpochMs: Long
) {
    init {
        require(floorNumber >= 1 && clears >= 1) { "A record needs a floor and at least one clear" }
    }
}
