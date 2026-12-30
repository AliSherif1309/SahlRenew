package com.sahl.renew.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [RenewalItemEntity::class, RenewalHistoryEntity::class],
    version = 1,
    exportSchema = false
)
abstract class SahlRenewDatabase : RoomDatabase() {
    abstract fun renewDao(): RenewDao

    companion object {
        private const val DB_NAME = "sahl_renew.db"

        @Volatile
        private var INSTANCE: SahlRenewDatabase? = null

        fun getInstance(context: Context): SahlRenewDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    SahlRenewDatabase::class.java,
                    DB_NAME
                ).build().also { INSTANCE = it }
            }
        }
    }
}
