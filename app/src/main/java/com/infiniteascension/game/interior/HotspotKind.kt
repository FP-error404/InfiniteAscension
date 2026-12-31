package com.infiniteascension.game.interior

import com.infiniteascension.core.domain.base.RoomType

/** Every object that can be interacted with, the room it belongs to and its name on screen. */
enum class HotspotKind(val room: RoomType, val title: String) {
    RECEPTION(RoomType.LOBBY, "Reception desk"),
    ROSTER_BOARD(RoomType.LOBBY, "Hero roster board"),
    TRAINING_DUMMY(RoomType.TRAINING, "Training dummy"),
    TRAINING_AREA(RoomType.TRAINING, "Sparring ring"),
    SYNTHESIS_ALTAR(RoomType.SYNTHESIS, "Synthesis altar"),
    MATERIAL_TABLE(RoomType.SYNTHESIS, "Material table"),
    FORGE(RoomType.BLACKSMITH, "Forge"),
    EQUIPMENT_WORKBENCH(RoomType.BLACKSMITH, "Equipment workbench"),
    RESTING_AREA(RoomType.RECREATION, "Resting beds"),
    LOUNGE(RoomType.RECREATION, "Lounge"),
    SUMMONING_CIRCLE(RoomType.SUMMONING, "Summoning circle"),
    SUMMONING_ALTAR(RoomType.SUMMONING, "Summoning altar")
}
