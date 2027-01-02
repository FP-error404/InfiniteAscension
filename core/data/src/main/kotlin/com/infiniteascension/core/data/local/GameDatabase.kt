package com.infiniteascension.core.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.infiniteascension.core.data.local.dao.BaseRoomDao
import com.infiniteascension.core.data.local.dao.ExpeditionDao
import com.infiniteascension.core.data.local.dao.InventoryDao
import com.infiniteascension.core.data.local.dao.ProgressDao
import com.infiniteascension.core.data.local.dao.RelationshipDao
import com.infiniteascension.core.data.local.dao.TrainingDao
import com.infiniteascension.core.data.local.dao.HeroDao
import com.infiniteascension.core.data.local.dao.HeroPositionDao
import com.infiniteascension.core.data.local.dao.InteriorPositionDao
import com.infiniteascension.core.data.local.dao.PlayerBaseDao
import com.infiniteascension.core.data.local.dao.ResourceBalanceDao
import com.infiniteascension.core.data.local.entity.BaseRoomEntity
import com.infiniteascension.core.data.local.entity.EquipmentEntity
import com.infiniteascension.core.data.local.entity.ExpeditionEntity
import com.infiniteascension.core.data.local.entity.ExpeditionMemberEntity
import com.infiniteascension.core.data.local.entity.FloorProgressEntity
import com.infiniteascension.core.data.local.entity.HeroRecoveryEntity
import com.infiniteascension.core.data.local.entity.HeroRelationshipEntity
import com.infiniteascension.core.data.local.entity.HeroTrainingEntity
import com.infiniteascension.core.data.local.entity.HeroStatsEntity
import com.infiniteascension.core.data.local.entity.HeroEntity
import com.infiniteascension.core.data.local.entity.HeroPositionEntity
import com.infiniteascension.core.data.local.entity.HeroSkillEntity
import com.infiniteascension.core.data.local.entity.HeroTraitEntity
import com.infiniteascension.core.data.local.entity.InteriorPositionEntity
import com.infiniteascension.core.data.local.entity.PlayerBaseEntity
import com.infiniteascension.core.data.local.entity.ResourceBalanceEntity

@Database(
    entities = [
        HeroEntity::class,
        HeroTraitEntity::class,
        HeroSkillEntity::class,
        BaseRoomEntity::class,
        ResourceBalanceEntity::class,
        PlayerBaseEntity::class,
        InteriorPositionEntity::class,
        HeroStatsEntity::class,
        HeroRecoveryEntity::class,
        FloorProgressEntity::class,
        EquipmentEntity::class,
        ExpeditionEntity::class,
        ExpeditionMemberEntity::class,
        HeroPositionEntity::class,
        HeroTrainingEntity::class,
        HeroRelationshipEntity::class
    ],
    version = 7,
    exportSchema = true
)
abstract class GameDatabase : RoomDatabase() {
    abstract fun heroDao(): HeroDao
    abstract fun baseRoomDao(): BaseRoomDao
    abstract fun resourceBalanceDao(): ResourceBalanceDao
    abstract fun playerBaseDao(): PlayerBaseDao
    abstract fun interiorPositionDao(): InteriorPositionDao
    abstract fun progressDao(): ProgressDao
    abstract fun inventoryDao(): InventoryDao
    abstract fun expeditionDao(): ExpeditionDao
    abstract fun heroPositionDao(): HeroPositionDao
    abstract fun trainingDao(): TrainingDao
    abstract fun relationshipDao(): RelationshipDao

    companion object {
        const val DATABASE_NAME = "infinite_ascension.db"

        internal fun invariantsCallback() = object : RoomDatabase.Callback() {
            override fun onCreate(db: SupportSQLiteDatabase) {
                super.onCreate(db)
                db.execSQL(
                    """CREATE TRIGGER IF NOT EXISTS resource_balance_non_negative_insert
                       BEFORE INSERT ON resource_balances
                       WHEN NEW.amount < 0
                       BEGIN
                           SELECT RAISE(ABORT, 'resource balance cannot be negative');
                       END""".trimIndent()
                )
                db.execSQL(
                    """CREATE TRIGGER IF NOT EXISTS resource_balance_non_negative_update
                       BEFORE UPDATE OF amount ON resource_balances
                       WHEN NEW.amount < 0
                       BEGIN
                           SELECT RAISE(ABORT, 'resource balance cannot be negative');
                       END""".trimIndent()
                )
            }
        }

        fun create(context: Context): GameDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                GameDatabase::class.java,
                DATABASE_NAME
            )
                .addMigrations(
                    MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7
                )
                .addCallback(invariantsCallback())
                .build()
    }
}
