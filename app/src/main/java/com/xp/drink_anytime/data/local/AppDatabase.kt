package com.xp.drink_anytime.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [HydrationRecordEntity::class],
    version = 2,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun hydrationDao(): HydrationDao

    companion object {
        const val DB_NAME = "drink_anytime_db"

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE hydration_records ADD COLUMN drinkType TEXT NOT NULL DEFAULT 'water'")
                db.execSQL("ALTER TABLE hydration_records ADD COLUMN effectiveAmountMl INTEGER NOT NULL DEFAULT 0")
                db.execSQL("UPDATE hydration_records SET effectiveAmountMl = amountMl WHERE effectiveAmountMl = 0")
            }
        }
    }
}
