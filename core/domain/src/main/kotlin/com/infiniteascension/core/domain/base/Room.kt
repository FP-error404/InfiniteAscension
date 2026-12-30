package com.infiniteascension.core.domain.base

import com.infiniteascension.core.common.RoomId

enum class RoomType {
    LOBBY,
    TRAINING,
    SYNTHESIS,
    BLACKSMITH,
    RECREATION,
    SUMMONING
}

enum class RoomStatus {
    LOCKED,
    BUILDING,
    ACTIVE,
    UPGRADING,
    DISABLED
}

data class Room(
    val id: RoomId,
    val type: RoomType,
    val level: Int = 1,
    val capacity: Int,
    val status: RoomStatus,
    val occupantCount: Int = 0
) {
    init {
        require(level >= 1) { "Room level must be at least 1" }
        require(capacity >= 0) { "Room capacity cannot be negative" }
        require(occupantCount in 0..capacity) { "Room occupants cannot exceed capacity" }
        if (status == RoomStatus.LOCKED || status == RoomStatus.BUILDING || status == RoomStatus.DISABLED) {
            require(occupantCount == 0) { "Locked, building, or disabled rooms cannot contain occupants" }
        }
    }

    val availableCapacity: Int
        get() = capacity - occupantCount

    fun canAcceptOccupants(count: Int = 1): Boolean =
        count > 0 && status == RoomStatus.ACTIVE && count <= availableCapacity

    fun assignOccupants(count: Int): Room {
        require(count > 0) { "Assigned occupant count must be positive" }
        require(status == RoomStatus.ACTIVE) { "Only ACTIVE rooms can accept occupants" }
        require(count <= availableCapacity) { "Room capacity exceeded" }
        return copy(occupantCount = occupantCount + count)
    }

    fun releaseOccupants(count: Int): Room {
        require(count > 0) { "Released occupant count must be positive" }
        require(count <= occupantCount) { "Cannot release more occupants than assigned" }
        return copy(occupantCount = occupantCount - count)
    }
}
