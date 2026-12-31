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
