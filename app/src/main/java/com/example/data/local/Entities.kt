package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "songs")
data class SongEntity(
    @PrimaryKey val id: String,
    val title: String,
    val lyrics: String,
    val createdAt: Long,
    val updatedAt: Long,
    val bpm: Int? = null,
    val metadataJson: String = "{}",
    val remoteId: String? = null,
    val baseVersion: Int? = null,
    val serverUpdatedAt: String? = null,
    val dirty: Int = 1,
    val syncConflictKey: String? = null
)

@Entity(tableName = "setlists")
data class SetlistEntity(
    @PrimaryKey val id: String,
    val name: String,
    val songIdsJson: String = "[]",
    val createdAt: Long,
    val updatedAt: Long,
    val remoteId: String? = null,
    val baseVersion: Int? = null,
    val serverUpdatedAt: String? = null,
    val dirty: Int = 1,
    val syncConflictKey: String? = null
)

@Entity(tableName = "tombstones")
data class TombstoneEntity(
    @PrimaryKey val id: String,
    val type: String, // "song" | "setlist"
    val deletedAt: Long,
    val remoteId: String? = null,
    val baseVersion: Int? = null,
    val serverUpdatedAt: String? = null,
    val titleSnapshot: String? = null,
    val baselineStatus: String = "local_only",
    val conflictKey: String? = null,
    val lastError: String? = null
)

@Entity(tableName = "sync_outbox")
data class SyncOutboxEntity(
    @PrimaryKey val key: String, // "${entityType}:${entityId}"
    val entityType: String,
    val entityId: String,
    val op: String, // "upsert" | "delete"
    val queuedAt: Long,
    val attempts: Int = 0,
    val lastError: String? = null,
    val conflictKey: String? = null,
    val remoteId: String? = null,
    val baseVersion: Int? = null,
    val status: String = "pending"
)

@Entity(tableName = "sync_meta")
data class SyncMetaEntity(
    @PrimaryKey val id: String = "state",
    val activeUserId: String? = null,
    val lastSyncVersion: Int = 0,
    val lastSyncedAt: Long? = null,
    val lastReconciledAt: Long? = null
)
