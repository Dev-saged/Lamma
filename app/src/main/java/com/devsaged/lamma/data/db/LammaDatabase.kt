package com.devsaged.lamma.data.db

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [PlayerEntity::class, SessionEntity::class, RoundEntity::class, RuleSetEntity::class],
    version = 2,
    autoMigrations = [AutoMigration(from = 1, to = 2)],
    exportSchema = true,
)
abstract class LammaDatabase : RoomDatabase() {
    abstract fun players(): PlayerDao
    abstract fun sessions(): SessionDao
    abstract fun rounds(): RoundDao
    abstract fun ruleSets(): RuleSetDao

    companion object {
        @Volatile private var instance: LammaDatabase? = null

        fun get(context: Context): LammaDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext, LammaDatabase::class.java, "lamma.db"
                ).build().also { instance = it }
            }
    }
}
