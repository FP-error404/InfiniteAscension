package com.infiniteascension.core.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Additive only: version 2 adds the player position table. No existing table, row,
 * or trigger is touched. There is deliberately no destructive fallback.
 */
internal val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `player_base_state` (" +
                "`id` TEXT NOT NULL, `worldX` REAL NOT NULL, `worldY` REAL NOT NULL, " +
                "`facing` TEXT NOT NULL, PRIMARY KEY(`id`))"
        )
    }
}

/** Additive only: version 3 adds one position row per interior. */
internal val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `interior_player_positions` (" +
                "`roomType` TEXT NOT NULL, `worldX` REAL NOT NULL, `worldY` REAL NOT NULL, " +
                "`facing` TEXT NOT NULL, PRIMARY KEY(`roomType`))"
        )
    }
}

/**
 * Additive only: version 4 adds expeditions, floor progress, recovery timers, hero attributes
 * and equipment. Heroes saved earlier get their attributes from class and level until their
 * next save writes a row.
 */
internal val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        VERSION_4_SQL.forEach(db::execSQL)
    }
}

internal val VERSION_4_SQL = listOf(
    "CREATE TABLE IF NOT EXISTS `hero_stats` (`heroId` TEXT NOT NULL, `attack` INTEGER NOT NULL, " +
        "`defense` INTEGER NOT NULL, `speed` INTEGER NOT NULL, PRIMARY KEY(`heroId`), " +
        "FOREIGN KEY(`heroId`) REFERENCES `heroes`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
    "CREATE TABLE IF NOT EXISTS `hero_recovery` (`heroId` TEXT NOT NULL, `readyAt` INTEGER NOT NULL, " +
        "PRIMARY KEY(`heroId`), " +
        "FOREIGN KEY(`heroId`) REFERENCES `heroes`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
    "CREATE TABLE IF NOT EXISTS `floor_progress` (`floorId` TEXT NOT NULL, `floorNumber` INTEGER NOT NULL, " +
        "`clears` INTEGER NOT NULL, `firstClearedAt` INTEGER NOT NULL, PRIMARY KEY(`floorId`))",
    "CREATE TABLE IF NOT EXISTS `equipment_items` (`id` TEXT NOT NULL, `templateId` TEXT NOT NULL, " +
        "`equippedHeroId` TEXT, `slot` TEXT NOT NULL, PRIMARY KEY(`id`))",
    "CREATE UNIQUE INDEX IF NOT EXISTS `index_equipment_items_equippedHeroId_slot` " +
        "ON `equipment_items` (`equippedHeroId`, `slot`)",
    "CREATE TABLE IF NOT EXISTS `expeditions` (`id` TEXT NOT NULL, `floorId` TEXT NOT NULL, " +
        "`status` TEXT NOT NULL, `round` INTEGER NOT NULL, `seed` INTEGER NOT NULL, " +
        "`enemyHp` INTEGER NOT NULL, `startedAt` INTEGER NOT NULL, `acknowledged` INTEGER NOT NULL, " +
        "`rewardExperience` INTEGER NOT NULL, `rewardGold` INTEGER NOT NULL, " +
        "`rewardMaterial` INTEGER NOT NULL, `rewardEquipment` TEXT NOT NULL, " +
        "`firstClear` INTEGER NOT NULL, `unlockedRooms` TEXT NOT NULL, `levelBefore` INTEGER NOT NULL, " +
        "`experienceBefore` INTEGER NOT NULL, `levelAfter` INTEGER NOT NULL, " +
        "`experienceAfter` INTEGER NOT NULL, PRIMARY KEY(`id`))",
    "CREATE INDEX IF NOT EXISTS `index_expeditions_status` ON `expeditions` (`status`)",
    "CREATE TABLE IF NOT EXISTS `expedition_members` (`expeditionId` TEXT NOT NULL, " +
        "`position` INTEGER NOT NULL, `heroId` TEXT NOT NULL, `name` TEXT NOT NULL, `hp` INTEGER NOT NULL, " +
        "`maxHp` INTEGER NOT NULL, `attack` INTEGER NOT NULL, `defense` INTEGER NOT NULL, " +
        "`speed` INTEGER NOT NULL, `skillCooldown` INTEGER NOT NULL, " +
        "PRIMARY KEY(`expeditionId`, `position`), " +
        "FOREIGN KEY(`expeditionId`) REFERENCES `expeditions`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )"
)

/**
 * Additive only: version 5 gives every Hero one location, derived from what the Hero was doing.
 * Idle Heroes start in the Lobby, and so do resting ones while the Recreation Room is closed.
 */
internal val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        VERSION_5_SQL.forEach(db::execSQL)
    }
}

internal val VERSION_5_SQL = listOf(
    "ALTER TABLE `heroes` ADD COLUMN `location` TEXT NOT NULL DEFAULT 'LOBBY'",
    "UPDATE `heroes` SET `location` = 'TRAINING_ROOM' WHERE `activityState` = 'TRAINING'",
    "UPDATE `heroes` SET `location` = 'RECREATION_ROOM' WHERE `activityState` = 'RESTING' " +
        "AND EXISTS (SELECT 1 FROM `base_rooms` WHERE `type` = 'RECREATION' " +
        "AND `status` IN ('ACTIVE', 'UPGRADING'))",
    "UPDATE `heroes` SET `location` = 'EXPEDITION' WHERE `activityState` = 'EXPEDITION'",
    "UPDATE `heroes` SET `location` = 'NONE' WHERE `lifeState` = 'DEAD'"
)

/** Additive only: version 6 remembers where each Hero stands. */
internal val MIGRATION_5_6 = object : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
        VERSION_6_SQL.forEach(db::execSQL)
    }
}

internal val VERSION_6_SQL = listOf(
    "CREATE TABLE IF NOT EXISTS `hero_positions` (`heroId` TEXT NOT NULL, `location` TEXT NOT NULL, " +
        "`worldX` REAL NOT NULL, `worldY` REAL NOT NULL, `facingLeft` INTEGER NOT NULL, " +
        "PRIMARY KEY(`heroId`), FOREIGN KEY(`heroId`) REFERENCES `heroes`(`id`) " +
        "ON UPDATE NO ACTION ON DELETE CASCADE )"
)

/** Additive only: version 7 adds training sessions and relationships between Heroes. */
internal val MIGRATION_6_7 = object : Migration(6, 7) {
    override fun migrate(db: SupportSQLiteDatabase) {
        VERSION_7_SQL.forEach(db::execSQL)
    }
}

internal val VERSION_7_SQL = listOf(
    "CREATE TABLE IF NOT EXISTS `hero_training` (`heroId` TEXT NOT NULL, `program` TEXT NOT NULL, " +
        "`startedAt` INTEGER NOT NULL, `endsAt` INTEGER NOT NULL, PRIMARY KEY(`heroId`), " +
        "FOREIGN KEY(`heroId`) REFERENCES `heroes`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
    "CREATE TABLE IF NOT EXISTS `hero_relationships` (`heroA` TEXT NOT NULL, `heroB` TEXT NOT NULL, " +
        "`friendship` INTEGER NOT NULL, `trust` INTEGER NOT NULL, `respect` INTEGER NOT NULL, " +
        "`rivalry` INTEGER NOT NULL, `lastSharedTimeAt` INTEGER, PRIMARY KEY(`heroA`, `heroB`), " +
        "FOREIGN KEY(`heroA`) REFERENCES `heroes`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE , " +
        "FOREIGN KEY(`heroB`) REFERENCES `heroes`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
    "CREATE INDEX IF NOT EXISTS `index_hero_relationships_heroB` ON `hero_relationships` (`heroB`)"
)
