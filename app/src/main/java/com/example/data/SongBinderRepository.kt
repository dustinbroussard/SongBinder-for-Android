package com.example.data

import androidx.room.withTransaction
import com.example.data.local.SetlistEntity
import com.example.data.local.SongBinderDatabase
import com.example.data.local.SongEntity
import com.example.data.local.SyncOutboxEntity
import com.example.data.local.TombstoneEntity
import com.example.data.model.BackupImportSummary
import com.example.data.model.ParsedBackup
import com.example.data.model.Setlist
import com.example.data.model.Song
import com.example.data.model.SongMetadata
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import java.text.Normalizer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

class SongBinderRepository(private val db: SongBinderDatabase) {

    private val songDao = db.songDao()
    private val setlistDao = db.setlistDao()
    private val syncDao = db.syncDao()

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = false
        prettyPrint = true
    }

    val songsFlow: Flow<List<Song>> = songDao.observeAll().map { list -> list.map { it.toDomain() } }
    val setlistsFlow: Flow<List<Setlist>> = setlistDao.observeAll().map { list -> list.map { it.toDomain() } }
    val pendingCountFlow: Flow<Int> = syncDao.observeOutboxCount()
    val syncMetaFlow = syncDao.observeMeta()

    fun observeSong(id: String): Flow<Song?> = songDao.observeById(id).map { it?.toDomain() }
    fun observeSetlist(id: String): Flow<Setlist?> = setlistDao.observeById(id).map { it?.toDomain() }

    suspend fun getAllSongs(): List<Song> = songDao.getAll().map { it.toDomain() }
    suspend fun getAllSetlists(): List<Setlist> = setlistDao.getAll().map { it.toDomain() }
    suspend fun getSetlist(id: String): Setlist? = setlistDao.getById(id)?.toDomain()

    suspend fun createSongLocal(title: String, lyrics: String = ""): Song {
        val now = System.currentTimeMillis()
        val newSong = Song(
            id = UUID.randomUUID().toString(),
            title = title,
            lyrics = lyrics,
            createdAt = now,
            updatedAt = now,
            metadata = SongMetadata(),
            dirty = 1
        )
        db.withTransaction {
            songDao.upsert(newSong.toEntity())
            syncDao.deleteTombstone(newSong.id)
            syncDao.putOutbox(
                SyncOutboxEntity(
                    key = "song:${newSong.id}",
                    entityType = "song",
                    entityId = newSong.id,
                    op = "upsert",
                    queuedAt = now
                )
            )
        }
        return newSong
    }

    suspend fun updateSongLocal(id: String, updater: (Song) -> Song): Song? {
        val cleanId = id.trim()
        if (cleanId.isEmpty()) return null
        var result: Song? = null
        db.withTransaction {
            val existing = songDao.getById(cleanId)?.toDomain() ?: return@withTransaction
            val now = System.currentTimeMillis()
            val updated = updater(existing).copy(
                id = existing.id,
                updatedAt = now,
                dirty = 1
            )
            songDao.upsert(updated.toEntity())
            syncDao.deleteTombstone(cleanId)
            syncDao.putOutbox(
                SyncOutboxEntity(
                    key = "song:$cleanId",
                    entityType = "song",
                    entityId = cleanId,
                    op = "upsert",
                    queuedAt = now
                )
            )
            result = updated
        }
        return result
    }

    suspend fun deleteSongLocal(id: String) {
        val cleanId = id.trim()
        if (cleanId.isEmpty()) return
        db.withTransaction {
            val now = System.currentTimeMillis()
            val existing = songDao.getById(cleanId)
            val existingTomb = if (existing == null) syncDao.getTombstone(cleanId) else null

            val remoteId = existing?.remoteId?.trim()?.takeIf { it.isNotEmpty() } ?: existingTomb?.remoteId
            val baseVersion = (existing?.baseVersion ?: existingTomb?.baseVersion)?.takeIf { it > 0 }
            val baselineStatus = when {
                existing != null && remoteId != null && baseVersion != null -> "ready"
                existing != null && remoteId != null -> "missing_baseline"
                existing != null -> "local_only"
                else -> existingTomb?.baselineStatus ?: if (remoteId != null && baseVersion != null) "ready" else "missing_baseline"
            }

            songDao.deleteById(cleanId)
            syncDao.putTombstone(
                TombstoneEntity(
                    id = cleanId,
                    type = "song",
                    deletedAt = now,
                    remoteId = remoteId,
                    baseVersion = baseVersion,
                    serverUpdatedAt = existing?.serverUpdatedAt ?: existingTomb?.serverUpdatedAt,
                    titleSnapshot = existing?.title ?: existingTomb?.titleSnapshot,
                    baselineStatus = baselineStatus
                )
            )
            syncDao.putOutbox(
                SyncOutboxEntity(
                    key = "song:$cleanId",
                    entityType = "song",
                    entityId = cleanId,
                    op = "delete",
                    queuedAt = now,
                    remoteId = remoteId,
                    baseVersion = baseVersion,
                    status = "pending"
                )
            )

            setlistDao.getAll().forEach { slEntity ->
                val sl = slEntity.toDomain()
                if (cleanId in sl.songIds) {
                    val updatedSl = sl.copy(
                        songIds = sl.songIds.filterNot { it == cleanId },
                        updatedAt = now,
                        dirty = 1
                    )
                    setlistDao.upsert(updatedSl.toEntity())
                    syncDao.putOutbox(
                        SyncOutboxEntity(
                            key = "setlist:${sl.id}",
                            entityType = "setlist",
                            entityId = sl.id,
                            op = "upsert",
                            queuedAt = now
                        )
                    )
                }
            }
        }
    }

    suspend fun clearAllSongsLocal() {
        db.withTransaction {
            val now = System.currentTimeMillis()
            val allSongs = songDao.getAll()
            if (allSongs.isNotEmpty()) {
                syncDao.putTombstones(
                    allSongs.map { s ->
                        val remoteId = s.remoteId?.trim()?.takeIf { it.isNotEmpty() }
                        val baseVersion = s.baseVersion?.takeIf { it > 0 }
                        val status = when {
                            remoteId != null && baseVersion != null -> "ready"
                            remoteId != null -> "missing_baseline"
                            else -> "local_only"
                        }
                        TombstoneEntity(
                            id = s.id,
                            type = "song",
                            deletedAt = now,
                            remoteId = remoteId,
                            baseVersion = baseVersion,
                            serverUpdatedAt = s.serverUpdatedAt,
                            titleSnapshot = s.title,
                            baselineStatus = status
                        )
                    }
                )
                syncDao.putOutboxAll(
                    allSongs.map { s ->
                        SyncOutboxEntity(
                            key = "song:${s.id}",
                            entityType = "song",
                            entityId = s.id,
                            op = "delete",
                            queuedAt = now,
                            remoteId = s.remoteId?.trim()?.takeIf { it.isNotEmpty() },
                            baseVersion = s.baseVersion?.takeIf { it > 0 },
                            status = "pending"
                        )
                    }
                )
            }
            songDao.clearAll()

            setlistDao.getAll().forEach { slEntity ->
                val sl = slEntity.toDomain()
                if (sl.songIds.isNotEmpty()) {
                    setlistDao.upsert(sl.copy(songIds = emptyList(), updatedAt = now, dirty = 1).toEntity())
                    syncDao.putOutbox(
                        SyncOutboxEntity(
                            key = "setlist:${sl.id}",
                            entityType = "setlist",
                            entityId = sl.id,
                            op = "upsert",
                            queuedAt = now
                        )
                    )
                }
            }
        }
    }

    suspend fun createSetlistLocal(name: String, songIds: List<String> = emptyList()): Setlist {
        val now = System.currentTimeMillis()
        val setlist = Setlist(
            id = UUID.randomUUID().toString(),
            name = name,
            songIds = songIds,
            createdAt = now,
            updatedAt = now,
            dirty = 1
        )
        db.withTransaction {
            setlistDao.upsert(setlist.toEntity())
            syncDao.deleteTombstone(setlist.id)
            syncDao.putOutbox(
                SyncOutboxEntity(
                    key = "setlist:${setlist.id}",
                    entityType = "setlist",
                    entityId = setlist.id,
                    op = "upsert",
                    queuedAt = now
                )
            )
        }
        return setlist
    }

    suspend fun duplicateSetlist(id: String, newName: String): Setlist? {
        val existing = setlistDao.getById(id)?.toDomain() ?: return null
        return createSetlistLocal(newName, existing.songIds)
    }

    suspend fun updateSetlistLocal(id: String, updater: (Setlist) -> Setlist): Setlist? {
        val cleanId = id.trim()
        if (cleanId.isEmpty()) return null
        var result: Setlist? = null
        db.withTransaction {
            val existing = setlistDao.getById(cleanId)?.toDomain() ?: return@withTransaction
            val now = System.currentTimeMillis()
            val updated = updater(existing).copy(
                id = existing.id,
                updatedAt = now,
                dirty = 1
            )
            setlistDao.upsert(updated.toEntity())
            syncDao.deleteTombstone(cleanId)
            syncDao.putOutbox(
                SyncOutboxEntity(
                    key = "setlist:$cleanId",
                    entityType = "setlist",
                    entityId = cleanId,
                    op = "upsert",
                    queuedAt = now
                )
            )
            result = updated
        }
        return result
    }

    suspend fun deleteSetlistLocal(id: String) {
        val cleanId = id.trim()
        if (cleanId.isEmpty()) return
        db.withTransaction {
            val now = System.currentTimeMillis()
            val existing = setlistDao.getById(cleanId)
            val existingTomb = if (existing == null) syncDao.getTombstone(cleanId) else null
            val remoteId = existing?.remoteId?.trim()?.takeIf { it.isNotEmpty() } ?: existingTomb?.remoteId
            val baseVersion = (existing?.baseVersion ?: existingTomb?.baseVersion)?.takeIf { it > 0 }
            val status = when {
                existing != null && remoteId != null && baseVersion != null -> "ready"
                existing != null && remoteId != null -> "missing_baseline"
                existing != null -> "local_only"
                else -> existingTomb?.baselineStatus ?: if (remoteId != null && baseVersion != null) "ready" else "missing_baseline"
            }

            setlistDao.deleteById(cleanId)
            syncDao.putTombstone(
                TombstoneEntity(
                    id = cleanId,
                    type = "setlist",
                    deletedAt = now,
                    remoteId = remoteId,
                    baseVersion = baseVersion,
                    serverUpdatedAt = existing?.serverUpdatedAt ?: existingTomb?.serverUpdatedAt,
                    titleSnapshot = existing?.name ?: existingTomb?.titleSnapshot,
                    baselineStatus = status
                )
            )
            syncDao.putOutbox(
                SyncOutboxEntity(
                    key = "setlist:$cleanId",
                    entityType = "setlist",
                    entityId = cleanId,
                    op = "delete",
                    queuedAt = now,
                    remoteId = remoteId,
                    baseVersion = baseVersion,
                    status = "pending"
                )
            )
        }
    }

    suspend fun clearAllSetlistsLocal() {
        db.withTransaction {
            val now = System.currentTimeMillis()
            val all = setlistDao.getAll()
            if (all.isNotEmpty()) {
                syncDao.putTombstones(
                    all.map { sl ->
                        val remoteId = sl.remoteId?.trim()?.takeIf { it.isNotEmpty() }
                        val baseVersion = sl.baseVersion?.takeIf { it > 0 }
                        val status = when {
                            remoteId != null && baseVersion != null -> "ready"
                            remoteId != null -> "missing_baseline"
                            else -> "local_only"
                        }
                        TombstoneEntity(
                            id = sl.id,
                            type = "setlist",
                            deletedAt = now,
                            remoteId = remoteId,
                            baseVersion = baseVersion,
                            serverUpdatedAt = sl.serverUpdatedAt,
                            titleSnapshot = sl.name,
                            baselineStatus = status
                        )
                    }
                )
                syncDao.putOutboxAll(
                    all.map { sl ->
                        SyncOutboxEntity(
                            key = "setlist:${sl.id}",
                            entityType = "setlist",
                            entityId = sl.id,
                            op = "delete",
                            queuedAt = now,
                            remoteId = sl.remoteId?.trim()?.takeIf { it.isNotEmpty() },
                            baseVersion = sl.baseVersion?.takeIf { it > 0 },
                            status = "pending"
                        )
                    }
                )
            }
            setlistDao.clearAll()
        }
    }

    suspend fun createSetlistWithNewSongsLocal(newSongs: List<Song>, setlist: Setlist) {
        db.withTransaction {
            val now = System.currentTimeMillis()
            if (newSongs.isNotEmpty()) {
                val dirtySongs = newSongs.map { it.copy(dirty = 1) }
                songDao.upsertAll(dirtySongs.map { it.toEntity() })
                syncDao.deleteTombstones(dirtySongs.map { it.id })
                syncDao.putOutboxAll(
                    dirtySongs.map {
                        SyncOutboxEntity(
                            key = "song:${it.id}",
                            entityType = "song",
                            entityId = it.id,
                            op = "upsert",
                            queuedAt = now
                        )
                    }
                )
            }
            val dirtySetlist = setlist.copy(dirty = 1)
            setlistDao.upsert(dirtySetlist.toEntity())
            syncDao.deleteTombstone(dirtySetlist.id)
            syncDao.putOutbox(
                SyncOutboxEntity(
                    key = "setlist:${dirtySetlist.id}",
                    entityType = "setlist",
                    entityId = dirtySetlist.id,
                    op = "upsert",
                    queuedAt = now
                )
            )
        }
    }

    // --- Export / Import JSON Backups (Preserving db.ts fingerprint invariants) ---

    suspend fun exportBackupJson(): String {
        val songs = getAllSongs()
        val setlists = getAllSetlists()
        val obj = buildJsonObject {
            put("songs", buildJsonArray {
                songs.forEach { s ->
                    add(buildJsonObject {
                        put("id", s.id)
                        put("title", s.title)
                        put("lyrics", s.lyrics)
                        s.bpm?.let { put("bpm", it) }
                        put("metadata", json.encodeToJsonElement(SongMetadata.serializer(), s.metadata))
                        put("createdAt", formatIso(s.createdAt))
                        put("lastEditedAt", formatIso(s.updatedAt))
                    })
                }
            })
            put("setlists", buildJsonArray {
                setlists.forEach { sl ->
                    add(buildJsonObject {
                        put("id", sl.id)
                        put("name", sl.name)
                        put("songs", buildJsonArray { sl.songIds.forEach { add(JsonPrimitive(it)) } })
                        put("createdAt", formatIso(sl.createdAt))
                        put("updatedAt", formatIso(sl.updatedAt))
                    })
                }
            })
        }
        return json.encodeToString(JsonObject.serializer(), obj)
    }

    suspend fun exportSetlistsJson(): String {
        val setlists = getAllSetlists()
        val obj = buildJsonObject {
            put("setlists", buildJsonArray {
                setlists.forEach { sl ->
                    add(buildJsonObject {
                        put("id", sl.id)
                        put("name", sl.name)
                        put("songs", buildJsonArray { sl.songIds.forEach { add(JsonPrimitive(it)) } })
                        put("createdAt", formatIso(sl.createdAt))
                        put("updatedAt", formatIso(sl.updatedAt))
                    })
                }
            })
        }
        return json.encodeToString(JsonObject.serializer(), obj)
    }

    fun exportSetlistJson(setlist: Setlist): String {
        val obj = buildJsonObject {
            put("id", setlist.id)
            put("name", setlist.name)
            put("songs", buildJsonArray { setlist.songIds.forEach { add(JsonPrimitive(it)) } })
            put("createdAt", formatIso(setlist.createdAt))
            put("updatedAt", formatIso(setlist.updatedAt))
        }
        return json.encodeToString(JsonObject.serializer(), obj)
    }

    suspend fun parseAndPreviewBackup(rawJson: String): ParsedBackup {
        val parsed = json.parseToJsonElement(rawJson)
        require(parsed is JsonObject) { "Backup must contain a JSON object." }

        val dataObj = parsed["data"] as? JsonObject
        val libObj = parsed["library"] as? JsonObject

        val rawSongs = (parsed["songs"] ?: dataObj?.get("songs") ?: libObj?.get("songs") ?: JsonArray(emptyList()))
        val rawSetlists = (parsed["setlists"] ?: dataObj?.get("setlists") ?: libObj?.get("setlists") ?: JsonArray(emptyList()))

        require(rawSongs is JsonArray && rawSetlists is JsonArray) {
            "Backup songs and setlists must be arrays."
        }
        require(rawSongs.isNotEmpty() || rawSetlists.isNotEmpty()) {
            "This file contains no songs or setlists."
        }

        val songs = rawSongs.mapIndexed { index, elem ->
            val obj = elem as? JsonObject ?: throw IllegalArgumentException("Song record ${index + 1} is invalid.")
            val createdAt = parseDate(obj["createdAt"] ?: obj["created_at"])
            val updatedAt = parseDate(
                obj["updatedAt"] ?: obj["updated_at"] ?: obj["lastEditedAt"] ?: obj["last_edited_at"],
                createdAt
            )
            val id = (obj["id"] as? JsonPrimitive)?.content?.trim()?.takeIf { it.isNotEmpty() }
                ?: UUID.randomUUID().toString()
            val title = (obj["title"] ?: obj["name"])?.let { (it as? JsonPrimitive)?.content } ?: "Untitled Song"
            val lyrics = (obj["lyrics"] as? JsonPrimitive)?.content ?: ""
            val bpm = (obj["bpm"] as? JsonPrimitive)?.doubleOrNull?.toInt()
            val meta = obj["metadata"]?.takeIf { it is JsonObject }?.let {
                runCatching { json.decodeFromJsonElement(SongMetadata.serializer(), it) }.getOrNull()
            } ?: SongMetadata()

            Song(
                id = id,
                title = title,
                lyrics = lyrics,
                createdAt = createdAt,
                updatedAt = updatedAt,
                bpm = bpm,
                metadata = meta
            )
        }

        val setlists = rawSetlists.mapIndexed { index, elem ->
            val obj = elem as? JsonObject ?: throw IllegalArgumentException("Setlist record ${index + 1} is invalid.")
            val refs = obj["songIds"] ?: obj["song_ids"] ?: obj["songs"] ?: JsonArray(emptyList())
            require(refs is JsonArray) { "Setlist record ${index + 1} has invalid song references." }
            val songIds = refs.mapNotNull { ref ->
                (ref as? JsonPrimitive)?.content?.trim()?.takeIf { it.isNotEmpty() }
            }
            val id = (obj["id"] as? JsonPrimitive)?.content?.trim()?.takeIf { it.isNotEmpty() }
                ?: UUID.randomUUID().toString()
            val name = (obj["name"] ?: obj["title"])?.let { (it as? JsonPrimitive)?.content } ?: "Untitled Setlist"
            val createdAt = parseDate(obj["createdAt"] ?: obj["created_at"])
            val updatedAt = parseDate(
                obj["updatedAt"] ?: obj["updated_at"] ?: obj["lastEditedAt"] ?: obj["last_edited_at"],
                createdAt
            )
            Setlist(
                id = id,
                name = name,
                songIds = songIds,
                createdAt = createdAt,
                updatedAt = updatedAt
            )
        }

        val summary = computePreviewSummary(songs, setlists)
        return ParsedBackup(songs, setlists, summary)
    }

    private suspend fun computePreviewSummary(songs: List<Song>, setlists: List<Setlist>): BackupImportSummary {
        val existing = getAllSongs()
        val byId = existing.associateBy { it.id }
        val byFingerprint = mutableMapOf<String, Song>()
        val byTitle = mutableMapOf<String, MutableList<Song>>()

        for (s in existing) {
            val fp = songFingerprint(s)
            byFingerprint.putIfAbsent(fp, s)
            byTitle.getOrPut(normalizeSongText(s.title)) { mutableListOf() }.add(s)
        }

        val seenIncoming = mutableSetOf<String>()
        var added = 0
        var matched = 0
        var updated = 0
        var sameTitleDifferentContent = 0

        for (song in songs) {
            val existingById = byId[song.id]
            val fp = songFingerprint(song)
            if (existingById != null) {
                val prevFp = songFingerprint(existingById)
                if (prevFp == fp) {
                    matched++
                } else {
                    updated++
                    if (byFingerprint[prevFp]?.id == existingById.id) {
                        byFingerprint.remove(prevFp)
                    }
                    val prevTitle = normalizeSongText(existingById.title)
                    val nextTitle = normalizeSongText(song.title)
                    if (prevTitle != nextTitle) {
                        byTitle[prevTitle]?.removeAll { it.id == existingById.id }
                    }
                }
                byFingerprint[fp] = existingById
                val nextTitle = normalizeSongText(song.title)
                val list = byTitle.getOrPut(nextTitle) { mutableListOf() }
                if (list.none { it.id == existingById.id }) list.add(song)
                seenIncoming.add(fp)
                continue
            }
            if (fp in byFingerprint || fp in seenIncoming) {
                matched++
                continue
            }
            added++
            val normTitle = normalizeSongText(song.title)
            if (!byTitle[normTitle].isNullOrEmpty()) {
                sameTitleDifferentContent++
            }
            byTitle.getOrPut(normTitle) { mutableListOf() }.add(song)
            seenIncoming.add(fp)
        }

        return BackupImportSummary(
            added = added,
            matched = matched,
            updated = updated,
            sameTitleDifferentContent = sameTitleDifferentContent,
            setlists = setlists.size
        )
    }

    suspend fun bulkImportBackupLocal(songs: List<Song>, setlists: List<Setlist>): BackupImportSummary {
        var added = 0
        var matched = 0
        var updated = 0
        var sameTitleDifferentContent = 0

        db.withTransaction {
            val now = System.currentTimeMillis()
            val existingSongs = songDao.getAll().map { it.toDomain() }
            val existingById = existingSongs.associateBy { it.id }
            val existingByFingerprint = mutableMapOf<String, Song>()
            val existingByTitle = mutableMapOf<String, MutableList<Song>>()

            for (s in existingSongs) {
                val fp = songFingerprint(s)
                existingByFingerprint.putIfAbsent(fp, s)
                existingByTitle.getOrPut(normalizeSongText(s.title)) { mutableListOf() }.add(s)
            }

            val canonicalIdByImportedId = mutableMapOf<String, String>()
            val incomingByFingerprint = mutableMapOf<String, String>()
            val songsToWrite = mutableListOf<Song>()

            for (song in songs) {
                val existingSameId = existingById[song.id]
                val fp = songFingerprint(song)
                if (existingSameId != null) {
                    canonicalIdByImportedId[song.id] = existingSameId.id
                    val prevFp = songFingerprint(existingSameId)
                    if (prevFp == fp) {
                        matched++
                        existingByFingerprint[fp] = existingSameId
                        incomingByFingerprint[fp] = existingSameId.id
                    } else {
                        if (existingByFingerprint[prevFp]?.id == existingSameId.id) {
                            existingByFingerprint.remove(prevFp)
                        }
                        val mergedMeta = song.metadata.copy(
                            syncConflictStatus = song.metadata.syncConflictStatus
                                ?: existingSameId.metadata.syncConflictStatus
                        )
                        val updatedSong = song.copy(
                            metadata = mergedMeta,
                            syncConflictKey = existingSameId.syncConflictKey,
                            remoteId = existingSameId.remoteId,
                            baseVersion = existingSameId.baseVersion,
                            serverUpdatedAt = existingSameId.serverUpdatedAt,
                            dirty = 1
                        )
                        songsToWrite.add(updatedSong)
                        existingByFingerprint[fp] = updatedSong
                        incomingByFingerprint[fp] = updatedSong.id
                        updated++
                    }
                    continue
                }

                val exactExisting = existingByFingerprint[fp]
                if (exactExisting != null) {
                    canonicalIdByImportedId[song.id] = exactExisting.id
                    matched++
                    continue
                }

                val exactIncomingId = incomingByFingerprint[fp]
                if (exactIncomingId != null) {
                    canonicalIdByImportedId[song.id] = exactIncomingId
                    matched++
                    continue
                }

                val normTitle = normalizeSongText(song.title)
                if (!existingByTitle[normTitle].isNullOrEmpty()) {
                    sameTitleDifferentContent++
                }
                canonicalIdByImportedId[song.id] = song.id
                incomingByFingerprint[fp] = song.id
                songsToWrite.add(song.copy(dirty = 1))
                added++
                existingByTitle.getOrPut(normTitle) { mutableListOf() }.add(song)
            }

            if (songsToWrite.isNotEmpty()) {
                songDao.upsertAll(songsToWrite.map { it.toEntity() })
                syncDao.deleteTombstones(songsToWrite.map { it.id })
                syncDao.putOutboxAll(
                    songsToWrite.map {
                        SyncOutboxEntity(
                            key = "song:${it.id}",
                            entityType = "song",
                            entityId = it.id,
                            op = "upsert",
                            queuedAt = now
                        )
                    }
                )
            }

            if (setlists.isNotEmpty()) {
                val mergedSetlists = setlists.map { sl ->
                    val existing = setlistDao.getById(sl.id)
                    val remapped = sl.songIds.map { canonicalIdByImportedId[it] ?: it }.distinct()
                    sl.copy(
                        songIds = remapped,
                        remoteId = existing?.remoteId,
                        baseVersion = existing?.baseVersion,
                        serverUpdatedAt = existing?.serverUpdatedAt,
                        dirty = 1
                    )
                }
                setlistDao.upsertAll(mergedSetlists.map { it.toEntity() })
                syncDao.deleteTombstones(mergedSetlists.map { it.id })
                syncDao.putOutboxAll(
                    mergedSetlists.map {
                        SyncOutboxEntity(
                            key = "setlist:${it.id}",
                            entityType = "setlist",
                            entityId = it.id,
                            op = "upsert",
                            queuedAt = now
                        )
                    }
                )
            }
        }

        return BackupImportSummary(
            added = added,
            matched = matched,
            updated = updated,
            sameTitleDifferentContent = sameTitleDifferentContent,
            setlists = setlists.size
        )
    }

    private fun normalizeSongText(value: String): String =
        Normalizer.normalize(value, Normalizer.Form.NFKC)
            .trim()
            .replace(Regex("""\s+"""), " ")
            .lowercase(Locale.ROOT)

    private fun songFingerprint(song: Song): String {
        val normLyrics = Normalizer.normalize(song.lyrics, Normalizer.Form.NFKC)
            .replace("\r\n", "\n")
            .replace("\r", "\n")
        val cleanMeta = song.metadata.copy(syncConflictStatus = null)
        val metaElement = stableJson(json.encodeToJsonElement(SongMetadata.serializer(), cleanMeta))
        return json.encodeToString(
            JsonArray.serializer(),
            buildJsonArray {
                add(JsonPrimitive(normalizeSongText(song.title)))
                add(JsonPrimitive(normLyrics))
                add(song.bpm?.let { JsonPrimitive(it) } ?: JsonNull)
                add(metaElement)
            }
        )
    }

    private fun stableJson(element: JsonElement): JsonElement = when (element) {
        is JsonObject -> JsonObject(
            element.entries
                .filter { it.value !is JsonNull }
                .sortedBy { it.key }
                .associate { it.key to stableJson(it.value) }
        )
        is JsonArray -> JsonArray(element.map { stableJson(it) })
        is JsonPrimitive -> if (element.isString) {
            JsonPrimitive(Normalizer.normalize(element.content, Normalizer.Form.NFKC))
        } else {
            element
        }
    }

    private fun parseDate(element: JsonElement?, fallback: Long = System.currentTimeMillis()): Long {
        val prim = element as? JsonPrimitive ?: return fallback
        prim.longOrNull?.let { return it }
        val text = prim.content.trim()
        if (text.isEmpty()) return fallback
        val formats = listOf(
            "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd'T'HH:mm:ssXXX",
            "yyyy-MM-dd"
        )
        for (pattern in formats) {
            try {
                val sdf = SimpleDateFormat(pattern, Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }
                sdf.parse(text)?.time?.let { return it }
            } catch (_: Exception) {
            }
        }
        return fallback
    }

    private fun formatIso(ms: Long): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return sdf.format(Date(ms))
    }

    private fun SongEntity.toDomain(): Song {
        val meta = runCatching { json.decodeFromString(SongMetadata.serializer(), metadataJson) }
            .getOrDefault(SongMetadata())
        return Song(
            id = id,
            title = title,
            lyrics = lyrics,
            createdAt = createdAt,
            updatedAt = updatedAt,
            bpm = bpm,
            metadata = meta,
            remoteId = remoteId,
            baseVersion = baseVersion,
            serverUpdatedAt = serverUpdatedAt,
            dirty = dirty,
            syncConflictKey = syncConflictKey
        )
    }

    private fun Song.toEntity(): SongEntity = SongEntity(
        id = id,
        title = title,
        lyrics = lyrics,
        createdAt = createdAt,
        updatedAt = updatedAt,
        bpm = bpm,
        metadataJson = json.encodeToString(SongMetadata.serializer(), metadata),
        remoteId = remoteId,
        baseVersion = baseVersion,
        serverUpdatedAt = serverUpdatedAt,
        dirty = dirty,
        syncConflictKey = syncConflictKey
    )

    private fun SetlistEntity.toDomain(): Setlist {
        val ids = runCatching {
            json.parseToJsonElement(songIdsJson).jsonArray.map { it.jsonPrimitive.content }
        }.getOrDefault(emptyList())
        return Setlist(
            id = id,
            name = name,
            songIds = ids,
            createdAt = createdAt,
            updatedAt = updatedAt,
            remoteId = remoteId,
            baseVersion = baseVersion,
            serverUpdatedAt = serverUpdatedAt,
            dirty = dirty,
            syncConflictKey = syncConflictKey
        )
    }

    private fun Setlist.toEntity(): SetlistEntity = SetlistEntity(
        id = id,
        name = name,
        songIdsJson = json.encodeToString(JsonArray.serializer(), buildJsonArray {
            songIds.forEach { add(JsonPrimitive(it)) }
        }),
        createdAt = createdAt,
        updatedAt = updatedAt,
        remoteId = remoteId,
        baseVersion = baseVersion,
        serverUpdatedAt = serverUpdatedAt,
        dirty = dirty,
        syncConflictKey = syncConflictKey
    )
}
