package com.example.data.model

import kotlinx.serialization.Serializable

@Serializable
data class SongMetadata(
    val key: String? = null,
    val tempo: Int? = null,
    val timeSignature: String? = null,
    val notes: String? = null,
    val tags: List<String>? = null,
    val fontSize: Int? = null,
    val scrollSpeed: Float? = null,
    val autoScroll: Boolean? = null,
    val autoScrollDelay: Int? = null,
    val textAlign: String? = null,
    val performanceNotes: String? = null,
    val productionNotes: String? = null,
    val layoutMode: String? = null,
    val fontFamily: String? = null,
    val syncConflictStatus: String? = null
)

@Serializable
data class Song(
    val id: String,
    val title: String,
    val lyrics: String = "",
    val createdAt: Long,
    val updatedAt: Long,
    val bpm: Int? = null,
    val metadata: SongMetadata = SongMetadata(),
    val remoteId: String? = null,
    val baseVersion: Int? = null,
    val serverUpdatedAt: String? = null,
    val dirty: Int = 0,
    val syncConflictKey: String? = null
)

@Serializable
data class Setlist(
    val id: String,
    val name: String,
    val songIds: List<String> = emptyList(),
    val createdAt: Long,
    val updatedAt: Long,
    val remoteId: String? = null,
    val baseVersion: Int? = null,
    val serverUpdatedAt: String? = null,
    val dirty: Int = 0,
    val syncConflictKey: String? = null
)

enum class SyncStatus {
    IDLE,
    SYNCING,
    SYNCED,
    OFFLINE,
    ERROR,
    AUTH_REQUIRED,
    ACCOUNT_MISMATCH,
    CONFLICT
}

data class AccountMismatchInfo(
    val previousUserId: String,
    val newUserId: String,
    val localSongCount: Int,
    val localSetlistCount: Int,
    val pendingCount: Int
)

data class SyncStateSnapshot(
    val status: SyncStatus = SyncStatus.OFFLINE,
    val isSyncing: Boolean = false,
    val pendingCount: Int = 0,
    val lastSyncedAt: Long? = null,
    val lastSyncVersion: Int = 0,
    val lastError: String? = null,
    val lastConflictCount: Int = 0,
    val schemaWarning: String? = null,
    val accountMismatch: AccountMismatchInfo? = null
)

data class BackupImportSummary(
    val added: Int = 0,
    val matched: Int = 0,
    val updated: Int = 0,
    val sameTitleDifferentContent: Int = 0,
    val setlists: Int = 0
)

data class ParsedBackup(
    val songs: List<Song>,
    val setlists: List<Setlist>,
    val summary: BackupImportSummary
)

enum class AppThemeMode(val id: String, val label: String) {
    DARK("dark", "Dark"),
    LIGHT("light", "Light"),
    SYSTEM("system", "System"),
    AMOLED("amoled", "AMOLED")
}

enum class AppAccent(val id: String, val label: String, val darkHex: Long, val lightHex: Long) {
    GREEN("green", "Green", 0xFF22C55E, 0xFF16A34A),
    BLUE("blue", "Blue", 0xFF3B82F6, 0xFF2563EB),
    RED("red", "Red", 0xFFEF4444, 0xFFDC2626),
    PURPLE("purple", "Purple", 0xFFA855F7, 0xFF9333EA),
    ORANGE("orange", "Orange", 0xFFF97316, 0xFFEA580C),
    GOLD("gold", "Gold", 0xFFFDD023, 0xFFEAB308),
    OLD_GOLD("old-gold", "Old Gold", 0xFFD3BC8D, 0xFFB49B6D)
}

data class PerformanceGlobalSettings(
    val lineHeight: Float = 1.5f,
    val sectionSpacing: Float = 2.0f,
    val isBold: Boolean = false,
    val textAlign: String = "center",
    val showPerformanceNotes: Boolean = false
)

data class PerformanceFallbackSettings(
    val fontSize: Int = 28,
    val layoutMode: String = "standard",
    val scrollSpeed: Float = 1.0f,
    val autoScrollDelay: Int = 3,
    val fontFamily: String = "sans"
)

data class UserSession(
    val userId: String,
    val email: String,
    val accessToken: String? = null
)

data class SectionNotes(
    val sectionName: String,
    val notes: List<String>
)
