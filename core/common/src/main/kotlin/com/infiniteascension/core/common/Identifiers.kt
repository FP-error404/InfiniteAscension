package com.infiniteascension.core.common

/**
 * Strongly typed identifiers prevent accidentally mixing IDs from different domains.
 * Values are opaque and must be supplied by the application/data layer.
 */
@JvmInline
value class PlayerId(val value: String) {
    init { require(value.isNotBlank()) { "PlayerId must not be blank" } }
}

@JvmInline
value class HeroId(val value: String) {
    init { require(value.isNotBlank()) { "HeroId must not be blank" } }
}

@JvmInline
value class HeroTemplateId(val value: String) {
    init { require(value.isNotBlank()) { "HeroTemplateId must not be blank" } }
}

@JvmInline
value class SkillId(val value: String) {
    init { require(value.isNotBlank()) { "SkillId must not be blank" } }
}

@JvmInline
value class BaseId(val value: String) {
    init { require(value.isNotBlank()) { "BaseId must not be blank" } }
}

@JvmInline
value class RoomId(val value: String) {
    init { require(value.isNotBlank()) { "RoomId must not be blank" } }
}

@JvmInline
value class EquipmentId(val value: String) {
    init { require(value.isNotBlank()) { "EquipmentId must not be blank" } }
}

@JvmInline
value class ItemId(val value: String) {
    init { require(value.isNotBlank()) { "ItemId must not be blank" } }
}

@JvmInline
value class DungeonId(val value: String) {
    init { require(value.isNotBlank()) { "DungeonId must not be blank" } }
}

@JvmInline
value class ExpeditionId(val value: String) {
    init { require(value.isNotBlank()) { "ExpeditionId must not be blank" } }
}

@JvmInline
value class BannerId(val value: String) {
    init { require(value.isNotBlank()) { "BannerId must not be blank" } }
}

@JvmInline
value class ResourceTransactionId(val value: String) {
    init { require(value.isNotBlank()) { "ResourceTransactionId must not be blank" } }
}
