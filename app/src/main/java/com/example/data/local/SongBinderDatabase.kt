package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        SongEntity::class,
        SetlistEntity::class,
        TombstoneEntity::class,
        SyncOutboxEntity::class,
        SyncMetaEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class SongBinderDatabase : RoomDatabase() {
    abstract fun songDao(): SongDao
    abstract fun setlistDao(): SetlistDao
    abstract fun syncDao(): SyncDao

    companion object {
        @Volatile
        private var instance: SongBinderDatabase? = null

        fun getInstance(context: Context): SongBinderDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    SongBinderDatabase::class.java,
                    "songbinder.db"
                ).build().also { instance = it }
            }
        }
    }
}
