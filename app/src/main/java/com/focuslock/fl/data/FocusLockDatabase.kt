package com.focuslock.fl.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        WhitelistProfileEntity::class,
        FocusScheduleEntity::class,
        QuickCaptureNoteEntity::class,
        BlockedNotificationEntity::class,
        FocusSessionRecordEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class FocusLockDatabase : RoomDatabase() {

    abstract fun dao(): FocusLockDao

    companion object {
        @Volatile
        private var INSTANCE: FocusLockDatabase? = null

        fun getInstance(context: Context): FocusLockDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.createDeviceProtectedStorageContext(),
                    FocusLockDatabase::class.java,
                    "focuslock_fl.db"
                )
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
