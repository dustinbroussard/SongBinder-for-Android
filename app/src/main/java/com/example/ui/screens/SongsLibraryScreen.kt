package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.Song
import com.example.domain.DocumentHelpers
import com.example.domain.SongNormalization
import com.example.ui.SongBinderViewModel
import com.example.ui.components.ConfirmDestructiveDialog
import com.example.ui.components.SectionLabelBadge
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.SongBinderTheme
import kotlinx.coroutines.delay
import java.text.DateFormat
import java.util.Date

@Composable
fun SongsLibraryScreen(
    viewModel: SongBinderViewModel,
    onOpenSong: (String) -> Unit
) {
    val p = SongBinderTheme.palette
    val context = LocalContext.current
    val allSongs by viewModel.songs.collectAsStateWithLifecycle()

    var searchQuery by remember { mutableStateOf("") }
    var sortByTitle by remember { mutableStateOf(true) }
    var showAddDialog by remember { mutableStateOf(false) }
    var newTitle by remember { mutableStateOf("") }
    var songToDelete by remember { mutableStateOf<Song?>(null) }
    var copiedId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(copiedId) {
        if (copiedId != null) {
            delay(2_000)
            copiedId = null
        }
    }

    val importFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importSongFromUri(context, uri) { song ->
                onOpenSong(song.id)
            }
        }
    }

    val displayedSongs = remember(allSongs, searchQuery, sortByTitle) {
        if (searchQuery.isNotBlank()) {
            SongNormalization.tieredSongSearch(allSongs, searchQuery)
        } else if (sortByTitle) {
            allSongs.sortedBy { it.title.lowercase() }
        } else {
            allSongs.sortedByDescending { it.updatedAt }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        // Search + Import + Add Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp, bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clip(CircleShape)
                    .background(p.bgSecondary)
                    .border(1.dp, p.border, CircleShape)
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Filled.Search,
                    contentDescription = null,
                    tint = p.textMuted,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (searchQuery.isEmpty()) {
                        Text(
                            text = "Search library...",
                            color = p.textMuted,
                            fontSize = 14.sp
                        )
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        singleLine = true,
                        textStyle = TextStyle(
                            color = p.textPrimary,
                            fontFamily = InterFontFamily,
                            fontSize = 14.sp
                        ),
                        cursorBrush = SolidColor(p.accent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("songs_search_input")
                    )
                }
                if (searchQuery.isNotEmpty()) {
                    IconButton(
                        onClick = { searchQuery = "" },
                        modifier = Modifier.testTag("clear_search_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Clear search",
                            tint = p.textMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                IconButton(
                    onClick = { sortByTitle = !sortByTitle },
                    modifier = Modifier.testTag("songs_sort_toggle")
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Filled.FormatListNumbered,
                            contentDescription = if (sortByTitle) "Sorted A to Z" else "Sorted by date",
                            tint = p.textSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (sortByTitle) "A-Z" else "DATE",
                            color = p.textMuted,
                            fontSize = 7.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Surface(
                onClick = {
                    importFileLauncher.launch(
                        arrayOf(
                            "text/plain",
                            "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
                        )
                    )
                },
                shape = RoundedCornerShape(12.dp),
                color = p.bgTertiary,
                border = BorderStroke(1.dp, p.border),
                modifier = Modifier
                    .size(48.dp)
                    .testTag("import_song_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.Upload,
                        contentDescription = "Import song file",
                        tint = p.accent,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Surface(
                onClick = { showAddDialog = true },
                shape = RoundedCornerShape(12.dp),
                color = p.accent,
                shadowElevation = 4.dp,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("add_song_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = "Add new song",
                        tint = p.onAccent,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        if (displayedSongs.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(24.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(80.dp)
                            .clip(CircleShape)
                            .background(p.bgSecondary)
                            .border(1.dp, p.border, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Upload,
                            contentDescription = null,
                            tint = p.accent.copy(alpha = 0.55f),
                            modifier = Modifier.size(32.dp)
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = if (searchQuery.isNotBlank()) "No matching songs found" else "Your library is empty",
                        color = p.textPrimary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 16.sp
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Start by adding a new song or importing .txt / .docx.",
                        color = p.textMuted,
                        fontSize = 13.sp
                    )
                    if (searchQuery.isBlank()) {
                        Spacer(Modifier.height(18.dp))
                        Button(
                            onClick = { showAddDialog = true },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = p.bgTertiary,
                                contentColor = p.accent
                            ),
                            border = BorderStroke(1.dp, p.border),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("create_first_song_button")
                        ) {
                            Text("Create your first song", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(displayedSongs, key = { it.id }) { song ->
                    SongRowCard(
                        song = song,
                        copied = copiedId == song.id,
                        onOpen = { onOpenSong(song.id) },
                        onCopy = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            val text = "${song.title}\n\n${song.lyrics.ifBlank { "No content" }}"
                            cm.setPrimaryClip(ClipData.newPlainText(song.title, text))
                            copiedId = song.id
                            viewModel.showToast("Copied \"${song.title}\" to clipboard")
                        },
                        onDownload = {
                            runCatching {
                                DocumentHelpers.shareTextFile(
                                    context,
                                    "${song.title}.txt",
                                    "${song.title}\n\n${song.lyrics}"
                                )
                            }.onFailure {
                                viewModel.showToast("Failed to share text file", isError = true)
                            }
                        },
                        onDelete = { songToDelete = song }
                    )
                }
            }
        }
    }

    if (showAddDialog) {
        Dialog(
            onDismissRequest = { showAddDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                color = p.bgSecondary,
                shape = RoundedCornerShape(28.dp),
                border = BorderStroke(1.dp, p.border),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
            ) {
                Column(modifier = Modifier.padding(24.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Add New Song",
                            color = p.textPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp
                        )
                        IconButton(onClick = { showAddDialog = false }) {
                            Icon(Icons.Filled.Close, contentDescription = "Close modal", tint = p.textSecondary)
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = "SONG TITLE",
                        color = p.textMuted,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.5.sp
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = newTitle,
                        onValueChange = { newTitle = it },
                        placeholder = { Text("e.g. Bohemian Rhapsody", color = p.textMuted) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = p.accent,
                            unfocusedBorderColor = p.border,
                            focusedTextColor = p.textPrimary,
                            unfocusedTextColor = p.textPrimary,
                            focusedContainerColor = p.bgPrimary,
                            unfocusedContainerColor = p.bgPrimary,
                            cursorColor = p.accent
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("new_song_title_input")
                    )
                    Spacer(Modifier.height(20.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(
                            onClick = { showAddDialog = false },
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text("Cancel", color = p.textSecondary, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = {
                                val title = newTitle
                                showAddDialog = false
                                newTitle = ""
                                viewModel.createSong(title) { onOpenSong(it.id) }
                            },
                            enabled = newTitle.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = p.accent,
                                contentColor = p.onAccent
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("create_song_confirm_button")
                        ) {
                            Text("Create", fontWeight = FontWeight.Black)
                        }
                    }
                }
            }
        }
    }

    songToDelete?.let { target ->
        ConfirmDestructiveDialog(
            title = "Delete Song?",
            message = "Are you sure you want to delete \"${target.title}\"? This action cannot be undone.",
            confirmLabel = "Delete Permanently",
            onConfirm = {
                viewModel.deleteSong(target.id)
                songToDelete = null
            },
            onDismiss = { songToDelete = null }
        )
    }
}

@Composable
private fun SongRowCard(
    song: Song,
    copied: Boolean,
    onOpen: () -> Unit,
    onCopy: () -> Unit,
    onDownload: () -> Unit,
    onDelete: () -> Unit
) {
    val p = SongBinderTheme.palette
    val formattedDate = remember(song.updatedAt) {
        DateFormat.getDateInstance(DateFormat.SHORT).format(Date(song.updatedAt))
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(p.bgSecondary)
            .border(1.dp, p.border, RoundedCornerShape(14.dp))
            .clickable(onClick = onOpen)
            .padding(start = 14.dp, end = 4.dp, top = 8.dp, bottom = 8.dp)
            .testTag("song_card_${song.id}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.title,
                color = p.textPrimary,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                song.metadata.key?.takeIf { it.isNotBlank() }?.let { key ->
                    SectionLabelBadge(label = key)
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    text = "Updated $formattedDate",
                    color = p.textMuted,
                    fontSize = 11.sp
                )
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onCopy) {
                Icon(
                    imageVector = if (copied) Icons.Filled.Check else Icons.Filled.ContentCopy,
                    contentDescription = "Copy lyrics for ${song.title}",
                    tint = if (copied) p.accent else p.textSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
            IconButton(onClick = onDownload) {
                Icon(
                    imageVector = Icons.Filled.Download,
                    contentDescription = "Share ${song.title} as text file",
                    tint = p.textSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Filled.Delete,
                    contentDescription = "Delete ${song.title}",
                    tint = p.danger,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
