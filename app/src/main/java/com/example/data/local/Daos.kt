package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SongDao {
    @Query("SELECT * FROM songs ORDER BY title COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<SongEntity>>

    @Query("SELECT * FROM songs WHERE id = :id LIMIT 1")
    fun observeById(id: String): Flow<SongEntity?>

    @Query("SELECT * FROM songs")
    suspend fun getAll(): List<SongEntity>

    @Query("SELECT * FROM songs WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): SongEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(song: SongEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(songs: List<SongEntity>)

    @Query("DELETE FROM songs WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM songs")
    suspend fun clearAll()
}

@Dao
interface SetlistDao {
    @Query("SELECT * FROM setlists ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<SetlistEntity>>

    @Query("SELECT * FROM setlists WHERE id = :id LIMIT 1")
    fun observeById(id: String): Flow<SetlistEntity?>

    @Query("SELECT * FROM setlists")
    suspend fun getAll(): List<SetlistEntity>

    @Query("SELECT * FROM setlists WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): SetlistEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(setlist: SetlistEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(setlists: List<SetlistEntity>)

    @Query("DELETE FROM setlists WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM setlists")
    suspend fun clearAll()
}

@Dao
interface SyncDao {
    @Query("SELECT COUNT(*) FROM sync_outbox")
    fun observeOutboxCount(): Flow<Int>

    @Query("SELECT * FROM sync_outbox ORDER BY queuedAt ASC")
    suspend fun getOutbox(): List<SyncOutboxEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putOutbox(item: SyncOutboxEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putOutboxAll(items: List<SyncOutboxEntity>)

    @Query("DELETE FROM sync_outbox WHERE `key` = :key")
    suspend fun deleteOutbox(key: String)

    @Query("DELETE FROM sync_outbox")
    suspend fun clearOutbox()

    @Query("SELECT * FROM tombstones WHERE id = :id LIMIT 1")
    suspend fun getTombstone(id: String): TombstoneEntity?

    @Query("SELECT * FROM tombstones")
    suspend fun getTombstones(): List<TombstoneEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putTombstone(item: TombstoneEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putTombstones(items: List<TombstoneEntity>)

    @Query("DELETE FROM tombstones WHERE id = :id")
    suspend fun deleteTombstone(id: String)

    @Query("DELETE FROM tombstones WHERE id IN (:ids)")
    suspend fun deleteTombstones(ids: List<String>)

    @Query("DELETE FROM tombstones")
    suspend fun clearTombstones()

    @Query("SELECT * FROM sync_meta WHERE id = 'state' LIMIT 1")
    fun observeMeta(): Flow<SyncMetaEntity?>

    @Query("SELECT * FROM sync_meta WHERE id = 'state' LIMIT 1")
    suspend fun getMeta(): SyncMetaEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putMeta(meta: SyncMetaEntity)
}
