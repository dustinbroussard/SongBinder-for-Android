package com.example.ui

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.SongBinderApp
import com.example.data.ExternalServices
import com.example.data.model.AppAccent
import com.example.data.model.AppThemeMode
import com.example.data.model.BackupImportSummary
import com.example.data.model.ParsedBackup
import com.example.data.model.PerformanceFallbackSettings
import com.example.data.model.PerformanceGlobalSettings
import com.example.data.model.Setlist
import com.example.data.model.Song
import com.example.data.model.SyncStateSnapshot
import com.example.data.model.SyncStatus
import com.example.data.model.UserSession
import com.example.domain.DocumentHelpers
import com.example.domain.SongNormalization
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

data class ToastEvent(val message: String, val isError: Boolean = false)

class SongBinderViewModel(application: Application) : AndroidViewModel(application) {

    private val container = (application as SongBinderApp).container
    private val repo = container.repository
    private val prefs = container.preferences

    val songs: StateFlow<List<Song>> = repo.songsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val setlists: StateFlow<List<Setlist>> = repo.setlistsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val pendingCount: StateFlow<Int> = repo.pendingCountFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    val themeMode: StateFlow<AppThemeMode> = prefs.themeMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppThemeMode.DARK)

    val accent: StateFlow<AppAccent> = prefs.accent
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppAccent.GREEN)

    val editorFontSize: StateFlow<Int> = prefs.editorFontSize
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 24)

    val editorAdvancedMode: StateFlow<Boolean> = prefs.editorAdvancedMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    val perfGlobal: StateFlow<PerformanceGlobalSettings> = prefs.performanceGlobal
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PerformanceGlobalSettings())

    val perfFallback: StateFlow<PerformanceFallbackSettings> = prefs.performanceFallback
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PerformanceFallbackSettings())

    val userSession: StateFlow<UserSession?> = prefs.userSession
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _syncState = MutableStateFlow(
        SyncStateSnapshot(
            status = if (ExternalServices.isSupabaseConfigured) SyncStatus.IDLE else SyncStatus.OFFLINE
        )
    )
    val syncState: StateFlow<SyncStateSnapshot> = _syncState.asStateFlow()

    private val _toast = MutableStateFlow<ToastEvent?>(null)
    val toast: StateFlow<ToastEvent?> = _toast.asStateFlow()

    private val _pendingImport = MutableStateFlow<ParsedBackup?>(null)
    val pendingImport: StateFlow<ParsedBackup?> = _pendingImport.asStateFlow()

    fun observeSong(id: String): Flow<Song?> = repo.observeSong(id)
    fun observeSetlist(id: String): Flow<Setlist?> = repo.observeSetlist(id)
    fun observeSetlistProgress(key: String): Flow<Int> = prefs.observeSetlistProgress(key)

    fun showToast(message: String, isError: Boolean = false) {
        _toast.value = ToastEvent(message, isError)
    }

    fun clearToast() {
        _toast.value = null
    }

    // --- Theme & Prefs ---

    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch { prefs.setThemeMode(mode) }
    }

    fun toggleQuickTheme() {
        viewModelScope.launch {
            val next = if (themeMode.value == AppThemeMode.LIGHT) AppThemeMode.DARK else AppThemeMode.LIGHT
            prefs.setThemeMode(next)
        }
    }

    fun setAccent(accent: AppAccent) {
        viewModelScope.launch { prefs.setAccent(accent) }
    }

    fun setEditorFontSize(size: Int) {
        viewModelScope.launch { prefs.setEditorFontSize(size) }
    }

    fun setEditorAdvancedMode(enabled: Boolean) {
        viewModelScope.launch { prefs.setEditorAdvancedMode(enabled) }
    }

    fun updatePerfGlobal(transform: (PerformanceGlobalSettings) -> PerformanceGlobalSettings) {
        viewModelScope.launch { prefs.updatePerformanceGlobal(transform) }
    }

    fun updatePerfFallback(transform: (PerformanceFallbackSettings) -> PerformanceFallbackSettings) {
        viewModelScope.launch { prefs.updatePerformanceFallback(transform) }
    }

    fun saveSetlistProgress(key: String, index: Int) {
        viewModelScope.launch { prefs.saveSetlistProgress(key, index) }
    }

    // --- Songs CRUD ---

    fun createSong(title: String, lyrics: String = "", onCreated: (Song) -> Unit) {
        val cleanTitle = SongNormalization.normalizeSongTitleValue(SongNormalization.normalizeSmartQuotes(title))
        if (cleanTitle.isBlank()) return
        viewModelScope.launch {
            val song = repo.createSongLocal(cleanTitle, lyrics)
            onCreated(song)
        }
    }

    fun updateSong(id: String, updater: (Song) -> Song) {
        viewModelScope.launch {
            repo.updateSongLocal(id, updater)
        }
    }

    suspend fun saveSongDraftNormalized(
        songId: String,
        title: String,
        lyrics: String,
        performanceNotes: String
    ): String {
        val processedLyrics = SongNormalization.normalizeSectionLabels(
            SongNormalization.normalizeLyricsBlock(
                SongNormalization.normalizeSmartQuotes(lyrics),
                title
            )
        )
        repo.updateSongLocal(songId) { current ->
            current.copy(
                title = title,
                lyrics = processedLyrics,
                metadata = current.metadata.copy(performanceNotes = performanceNotes)
            )
        }
        return processedLyrics
    }

    fun deleteSong(id: String) {
        viewModelScope.launch {
            repo.deleteSongLocal(id)
            showToast("Song deleted")
        }
    }

    fun clearAllSongs() {
        viewModelScope.launch {
            repo.clearAllSongsLocal()
            showToast("All songs deleted locally")
        }
    }

    fun importSongFromUri(context: Context, uri: Uri, onImported: (Song) -> Unit) {
        viewModelScope.launch {
            runCatching {
                val (fileName, content) = DocumentHelpers.readTextFromUri(context, uri)
                val baseTitle = fileName.substringBeforeLast('.')
                val normTitle = SongNormalization.normalizeSongTitleValue(SongNormalization.normalizeSmartQuotes(baseTitle))
                    .ifBlank { "Untitled Song" }
                repo.createSongLocal(normTitle, content)
            }.onSuccess { song ->
                showToast("Imported \"${song.title}\"")
                onImported(song)
            }.onFailure {
                showToast("Failed to import file. Please check format.", isError = true)
            }
        }
    }

    // --- Setlists CRUD ---

    fun createSetlist(name: String, onCreated: (Setlist) -> Unit) {
        val cleanName = SongNormalization.normalizeSetlistName(SongNormalization.normalizeSmartQuotes(name))
        if (cleanName.isBlank()) return
        viewModelScope.launch {
            val sl = repo.createSetlistLocal(cleanName)
            onCreated(sl)
        }
    }

    fun duplicateSetlist(id: String, newName: String) {
        viewModelScope.launch {
            repo.duplicateSetlist(id, newName)
            showToast("Duplicated \"$newName\"")
        }
    }

    fun updateSetlist(id: String, updater: (Setlist) -> Setlist) {
        viewModelScope.launch { repo.updateSetlistLocal(id, updater) }
    }

    fun toggleSongInSetlist(setlistId: String, songId: String) {
        viewModelScope.launch {
            repo.updateSetlistLocal(setlistId) { current ->
                val nextIds = if (songId in current.songIds) {
                    current.songIds.filterNot { it == songId }
                } else {
                    current.songIds + songId
                }
                current.copy(songIds = nextIds)
            }
        }
    }

    fun deleteSetlist(id: String, onDeleted: (() -> Unit)? = null) {
        viewModelScope.launch {
            repo.deleteSetlistLocal(id)
            showToast("Setlist deleted")
            onDeleted?.invoke()
        }
    }

    fun clearAllSetlists() {
        viewModelScope.launch {
            repo.clearAllSetlistsLocal()
            showToast("All setlists deleted locally")
        }
    }

    suspend fun importSetlistFromLines(lines: List<String>, sourceName: String): Setlist {
        val allSongs = repo.getAllSongs()
        val now = System.currentTimeMillis()
        val matchedIds = mutableListOf<String>()
        val newSongs = mutableListOf<Song>()

        for (rawLine in lines) {
            val clean = SongNormalization.normalizeSongTitleValue(
                SongNormalization.normalizeSmartQuotes(
                    rawLine.trim().replace(Regex("""^[\d.\-*]+\s*"""), "")
                )
            )
            if (clean.length <= 2) continue
            val match = SongNormalization.findBestSongMatch(allSongs, clean)
            if (match != null) {
                if (matchedIds.lastOrNull() != match.id) {
                    matchedIds.add(match.id)
                }
            } else {
                val created = Song(
                    id = UUID.randomUUID().toString(),
                    title = clean,
                    lyrics = "",
                    createdAt = now,
                    updatedAt = now,
                    dirty = 1
                )
                newSongs.add(created)
                matchedIds.add(created.id)
            }
        }

        val setlistName = SongNormalization.normalizeSetlistName(sourceName)
        val setlist = Setlist(
            id = UUID.randomUUID().toString(),
            name = setlistName,
            songIds = matchedIds,
            createdAt = now,
            updatedAt = now,
            dirty = 1
        )
        repo.createSetlistWithNewSongsLocal(newSongs, setlist)
        return setlist
    }

    // --- Backup & Export ---

    fun exportAllBackup(context: Context) {
        viewModelScope.launch {
            runCatching {
                val json = repo.exportBackupJson()
                val date = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())
                DocumentHelpers.shareTextFile(context, "songbinder_backup_$date.json", json, "application/json")
            }.onFailure {
                showToast("Failed to export backup", isError = true)
            }
        }
    }

    fun exportAllSetlists(context: Context) {
        viewModelScope.launch {
            runCatching {
                val json = repo.exportSetlistsJson()
                val date = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())
                DocumentHelpers.shareTextFile(context, "songbinder_setlists_$date.json", json, "application/json")
            }.onFailure {
                showToast("Failed to export setlists", isError = true)
            }
        }
    }

    fun exportSingleSetlistJson(context: Context, setlist: Setlist) {
        runCatching {
            val json = repo.exportSetlistJson(setlist)
            DocumentHelpers.shareTextFile(context, "${setlist.name}.json", json, "application/json")
            showToast("Exported setlist JSON")
        }.onFailure {
            showToast("Failed to export JSON", isError = true)
        }
    }

    fun previewBackupFromUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val (_, rawText) = DocumentHelpers.readTextFromUri(context, uri)
                repo.parseAndPreviewBackup(rawText)
            }.onSuccess { parsed ->
                _pendingImport.value = parsed
                val s = parsed.summary
                showToast("Backup inspected: ${s.added} new, ${s.matched} matched, ${s.updated} updated.")
            }.onFailure { err ->
                showToast(err.message ?: "Could not read this backup.", isError = true)
            }
        }
    }

    fun confirmPendingImport(onDone: (BackupImportSummary) -> Unit = {}) {
        val pending = _pendingImport.value ?: return
        viewModelScope.launch {
            runCatching {
                repo.bulkImportBackupLocal(pending.songs, pending.setlists)
            }.onSuccess { summary ->
                _pendingImport.value = null
                showToast("Import complete: ${summary.added} added, ${summary.matched} matched, ${summary.updated} updated.")
                onDone(summary)
            }.onFailure {
                showToast("Failed to import backup.", isError = true)
            }
        }
    }

    fun dismissPendingImport() {
        _pendingImport.value = null
    }

    // --- Cloud Sync / Auth ---

    fun triggerSync() {
        if (!ExternalServices.isSupabaseConfigured) {
            _syncState.value = _syncState.value.copy(
                status = SyncStatus.OFFLINE,
                lastError = "Supabase is not configured. Add SUPABASE_URL and SUPABASE_ANON_KEY in Secrets to enable cloud sync."
            )
            showToast("Offline mode — configure Supabase keys for cloud sync")
            return
        }
        if (userSession.value == null) {
            _syncState.value = _syncState.value.copy(status = SyncStatus.AUTH_REQUIRED)
            showToast("Sign in to sync with cloud")
            return
        }
        showToast("All changes saved locally (${pendingCount.value} queued for sync)")
    }

    fun signOut() {
        viewModelScope.launch {
            prefs.clearSession()
            showToast("Signed out — local library preserved")
        }
    }
}
