package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.Setlist
import com.example.data.model.Song
import com.example.domain.DocumentHelpers
import com.example.ui.SongBinderViewModel
import com.example.ui.components.ConfirmDestructiveDialog
import com.example.ui.components.HeaderIconBox
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.SongBinderTheme
import kotlin.math.roundToInt

@Composable
fun SetlistDetailScreen(
    setlistId: String,
    viewModel: SongBinderViewModel,
    onBack: () -> Unit,
    onPerformSetlist: (String) -> Unit,
    onPerformSong: (String) -> Unit
) {
    val p = SongBinderTheme.palette
    val context = LocalContext.current
    val setlist by viewModel.observeSetlist(setlistId).collectAsStateWithLifecycle(initialValue = null)
    val allSongs by viewModel.songs.collectAsStateWithLifecycle()

    var nameDraft by remember { mutableStateOf("") }
    var searchQuery by remember { mutableStateOf("") }
    var showExportMenu by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var mobileTab by remember { mutableStateOf(0) } // 0 = Current Setlist, 1 = Add Songs

    LaunchedEffect(setlist?.id, setlist?.name) {
        if (setlist != null && nameDraft.isEmpty()) {
            nameDraft = setlist!!.name
        }
    }

    val currentSetlist = setlist
    if (currentSetlist == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(p.bgPrimary)
                .windowInsetsPadding(WindowInsets.safeDrawing),
            contentAlignment = Alignment.Center
        ) {
            Text("Loading setlist...", color = p.textMuted, fontWeight = FontWeight.Medium)
        }
        return
    }

    val setlistSongs = remember(currentSetlist.songIds, allSongs) {
        val byId = allSongs.associateBy { it.id }
        currentSetlist.songIds.mapNotNull { byId[it] }
    }

    val availableSongs = remember(currentSetlist.songIds, allSongs, searchQuery) {
        val included = currentSetlist.songIds.toSet()
        allSongs
            .filter { it.id !in included }
            .filter { s ->
                if (searchQuery.isBlank()) true
                else {
                    val q = searchQuery.lowercase()
                    s.title.lowercase().contains(q) || s.lyrics.lowercase().contains(q)
                }
            }
            .sortedBy { it.title.lowercase() }
    }

    val estMins = (setlistSongs.size * 3.5).roundToInt()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(p.bgPrimary)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            HeaderIconBox(
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back to setlists",
                onClick = {
                    val trimmed = nameDraft.trim()
                    if (trimmed.isNotEmpty() && trimmed != currentSetlist.name) {
                        viewModel.updateSetlist(currentSetlist.id) { it.copy(name = trimmed) }
                    }
                    onBack()
                },
                testTag = "setlist_back_button"
            )
            Column(modifier = Modifier.weight(1f)) {
                BasicTextField(
                    value = nameDraft,
                    onValueChange = {
                        nameDraft = it
                        val trimmed = it.trim()
                        if (trimmed.isNotEmpty() && trimmed != currentSetlist.name) {
                            viewModel.updateSetlist(currentSetlist.id) { cur -> cur.copy(name = trimmed) }
                        }
                    },
                    singleLine = true,
                    textStyle = TextStyle(
                        color = p.textPrimary,
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp
                    ),
                    cursorBrush = SolidColor(p.accent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("setlist_name_input")
                )
                Text(
                    text = "${setlistSongs.size} SONGS  •  $estMins MINS",
                    color = p.textMuted,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.sp
                )
            }
            HeaderIconBox(
                icon = Icons.Filled.Delete,
                contentDescription = "Delete setlist",
                tint = p.danger,
                onClick = { showDeleteConfirm = true },
                testTag = "setlist_delete_button"
            )
            Box {
                HeaderIconBox(
                    icon = Icons.Filled.Download,
                    contentDescription = "Export options",
                    tint = p.textPrimary,
                    onClick = { showExportMenu = true },
                    testTag = "setlist_export_button"
                )
                DropdownMenu(
                    expanded = showExportMenu,
                    onDismissRequest = { showExportMenu = false },
                    modifier = Modifier.background(p.bgTertiary)
                ) {
                    DropdownMenuItem(
                        text = { Text("List TXT", color = p.textPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp) },
                        leadingIcon = { Icon(Icons.Filled.TextFields, null, tint = p.accent) },
                        onClick = {
                            showExportMenu = false
                            val text = currentSetlist.name + "\n\n" +
                                setlistSongs.mapIndexed { i, s -> "${i + 1}. ${s.title}" }.joinToString("\n")
                            DocumentHelpers.shareTextFile(context, "${currentSetlist.name}.txt", text)
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Full TXT", color = p.textPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp) },
                        leadingIcon = { Icon(Icons.Filled.TextFields, null, tint = p.accent) },
                        onClick = {
                            showExportMenu = false
                            val text = currentSetlist.name + "\n\n" +
                                setlistSongs.mapIndexed { i, s ->
                                    "${i + 1}. ${s.title}\n\n${s.lyrics.ifBlank { "(No lyrics)" }}\n\n-------------------\n"
                                }.joinToString("\n")
                            DocumentHelpers.shareTextFile(context, "${currentSetlist.name}_Full.txt", text)
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("JSON", color = p.textPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp) },
                        leadingIcon = { Icon(Icons.Filled.Code, null, tint = p.secondaryText) },
                        onClick = {
                            showExportMenu = false
                            viewModel.exportSingleSetlistJson(context, currentSetlist)
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("List PDF", color = p.textPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp) },
                        leadingIcon = { Icon(Icons.Filled.PictureAsPdf, null, tint = p.tertiaryAccent) },
                        onClick = {
                            showExportMenu = false
                            runCatching {
                                DocumentHelpers.shareSetlistPdf(context, currentSetlist, setlistSongs, includeLyrics = false)
                            }.onFailure {
                                viewModel.showToast("Failed to export PDF", isError = true)
                            }
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Lyrics PDF", color = p.textPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp) },
                        leadingIcon = { Icon(Icons.Filled.PictureAsPdf, null, tint = p.tertiaryAccent) },
                        onClick = {
                            showExportMenu = false
                            runCatching {
                                DocumentHelpers.shareSetlistPdf(context, currentSetlist, setlistSongs, includeLyrics = true)
                            }.onFailure {
                                viewModel.showToast("Failed to export Lyrics PDF", isError = true)
                            }
                        }
                    )
                }
            }
            Button(
                onClick = { onPerformSetlist(currentSetlist.id) },
                enabled = setlistSongs.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = p.accent, contentColor = p.onAccent),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 12.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("setlist_perform_button")
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = "Perform setlist", modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("PLAY", fontWeight = FontWeight.Black, fontSize = 11.sp, letterSpacing = 1.sp)
            }
        }

        Spacer(Modifier.height(14.dp))

        // Responsive Split View (tablets/expanded) vs Tabbed Pane (phones)
        BoxWithConstraints(modifier = Modifier.weight(1f)) {
            val isWide = maxWidth >= 680.dp
            if (isWide) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    AvailableSongsPane(
                        availableSongs = availableSongs,
                        searchQuery = searchQuery,
                        onSearchChange = { searchQuery = it },
                        onAddSong = { songId ->
                            viewModel.updateSetlist(currentSetlist.id) { cur ->
                                cur.copy(songIds = cur.songIds + songId)
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                    CurrentSetlistPane(
                        setlist = currentSetlist,
                        setlistSongs = setlistSongs,
                        viewModel = viewModel,
                        onPerformSong = onPerformSong,
                        modifier = Modifier
                            .weight(1.2f)
                            .fillMaxHeight()
                    )
                }
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(p.bgSecondary)
                            .border(1.dp, p.border, RoundedCornerShape(12.dp))
                            .padding(4.dp)
                    ) {
                        Surface(
                            onClick = { mobileTab = 0 },
                            shape = RoundedCornerShape(9.dp),
                            color = if (mobileTab == 0) p.bgTertiary else androidx.compose.ui.graphics.Color.Transparent,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    "Current (${setlistSongs.size})",
                                    color = if (mobileTab == 0) p.textPrimary else p.textMuted,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                            }
                        }
                        Surface(
                            onClick = { mobileTab = 1 },
                            shape = RoundedCornerShape(9.dp),
                            color = if (mobileTab == 1) p.bgTertiary else androidx.compose.ui.graphics.Color.Transparent,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    "Add Songs (${availableSongs.size})",
                                    color = if (mobileTab == 1) p.textPrimary else p.textMuted,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    if (mobileTab == 0) {
                        CurrentSetlistPane(
                            setlist = currentSetlist,
                            setlistSongs = setlistSongs,
                            viewModel = viewModel,
                            onPerformSong = onPerformSong,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                        )
                    } else {
                        AvailableSongsPane(
                            availableSongs = availableSongs,
                            searchQuery = searchQuery,
                            onSearchChange = { searchQuery = it },
                            onAddSong = { songId ->
                                viewModel.updateSetlist(currentSetlist.id) { cur ->
                                    cur.copy(songIds = cur.songIds + songId)
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                        )
                    }
                }
            }
        }
    }

    if (showDeleteConfirm) {
        ConfirmDestructiveDialog(
            title = "Delete Setlist?",
            message = "Are you sure you want to delete \"${currentSetlist.name}\"? The songs themselves will stay in your library.",
            confirmLabel = "Delete Setlist",
            onConfirm = {
                showDeleteConfirm = false
                viewModel.deleteSetlist(currentSetlist.id) { onBack() }
            },
            onDismiss = { showDeleteConfirm = false }
        )
    }
}

@Composable
private fun AvailableSongsPane(
    availableSongs: List<Song>,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    onAddSong: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val p = SongBinderTheme.palette
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(p.bgSecondary.copy(alpha = 0.5f))
            .border(1.dp, p.border, RoundedCornerShape(22.dp))
            .padding(12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(p.bgPrimary)
                .border(1.dp, p.border, RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Filled.Search, contentDescription = null, tint = p.textMuted, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (searchQuery.isEmpty()) {
                    Text("Search library...", color = p.textMuted, fontSize = 13.sp)
                }
                BasicTextField(
                    value = searchQuery,
                    onValueChange = onSearchChange,
                    singleLine = true,
                    textStyle = TextStyle(color = p.textPrimary, fontSize = 13.sp, fontFamily = InterFontFamily),
                    cursorBrush = SolidColor(p.accent),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = "AVAILABLE SONGS",
            color = p.textMuted,
            fontSize = 10.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 1.5.sp,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
        )
        if (availableSongs.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Filled.MusicNote, null, tint = p.textMuted.copy(alpha = 0.4f), modifier = Modifier.size(28.dp))
                    Spacer(Modifier.height(8.dp))
                    Text("NO MATCHING SONGS", color = p.textMuted, fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 1.5.sp)
                }
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(availableSongs, key = { _, s -> s.id }) { _, song ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(p.bgTertiary)
                            .border(1.dp, p.border, RoundedCornerShape(12.dp))
                            .clickable { onAddSong(song.id) }
                            .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = song.title,
                            color = p.textPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(p.accent.copy(alpha = 0.12f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = "Add ${song.title}", tint = p.accent, modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CurrentSetlistPane(
    setlist: Setlist,
    setlistSongs: List<Song>,
    viewModel: SongBinderViewModel,
    onPerformSong: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val p = SongBinderTheme.palette
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(p.bgSecondary.copy(alpha = 0.5f))
            .border(1.dp, p.border, RoundedCornerShape(22.dp))
            .padding(12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "CURRENT SETLIST",
                color = p.textMuted,
                fontSize = 10.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 1.5.sp
            )
            if (setlistSongs.size > 1) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        onClick = {
                            val sortedIds = setlistSongs.sortedBy { it.title.lowercase() }.map { it.id }
                            viewModel.updateSetlist(setlist.id) { it.copy(songIds = sortedIds) }
                            viewModel.showToast("Setlist sorted alphabetically")
                        },
                        shape = RoundedCornerShape(8.dp),
                        color = p.bgSecondary,
                        border = BorderStroke(1.dp, p.border),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
                            Text("A-Z", color = p.textSecondary, fontSize = 10.sp, fontWeight = FontWeight.Black)
                        }
                    }
                    Surface(
                        onClick = {
                            val sortedIds = setlistSongs.sortedBy { it.metadata.key.orEmpty().lowercase() }.map { it.id }
                            viewModel.updateSetlist(setlist.id) { it.copy(songIds = sortedIds) }
                            viewModel.showToast("Setlist sorted by key")
                        },
                        shape = RoundedCornerShape(8.dp),
                        color = p.bgSecondary,
                        border = BorderStroke(1.dp, p.border),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
                            Text("KEY", color = p.textSecondary, fontSize = 10.sp, fontWeight = FontWeight.Black)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        if (setlistSongs.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Filled.Add, null, tint = p.textMuted.copy(alpha = 0.5f), modifier = Modifier.size(32.dp))
                    Spacer(Modifier.height(6.dp))
                    Text("ADD SONGS TO START", color = p.textMuted, fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 1.5.sp)
                }
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(setlistSongs, key = { idx, s -> "${s.id}_$idx" }) { index, song ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(p.bgTertiary)
                            .border(1.dp, p.border, RoundedCornerShape(12.dp))
                            .clickable { onPerformSong(song.id) }
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            enabled = index > 0,
                            onClick = {
                                viewModel.updateSetlist(setlist.id) { cur ->
                                    val list = cur.songIds.toMutableList()
                                    if (index in 1 until list.size) {
                                        val tmp = list[index - 1]
                                        list[index - 1] = list[index]
                                        list[index] = tmp
                                    }
                                    cur.copy(songIds = list)
                                }
                            }
                        ) {
                            Icon(
                                Icons.Filled.KeyboardArrowUp,
                                contentDescription = "Move ${song.title} up",
                                tint = if (index > 0) p.textSecondary else p.textMuted.copy(alpha = 0.25f)
                            )
                        }
                        IconButton(
                            enabled = index < setlistSongs.lastIndex,
                            onClick = {
                                viewModel.updateSetlist(setlist.id) { cur ->
                                    val list = cur.songIds.toMutableList()
                                    if (index in 0 until list.lastIndex) {
                                        val tmp = list[index + 1]
                                        list[index + 1] = list[index]
                                        list[index] = tmp
                                    }
                                    cur.copy(songIds = list)
                                }
                            }
                        ) {
                            Icon(
                                Icons.Filled.KeyboardArrowDown,
                                contentDescription = "Move ${song.title} down",
                                tint = if (index < setlistSongs.lastIndex) p.textSecondary else p.textMuted.copy(alpha = 0.25f)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${index + 1}. ${song.title}",
                                color = p.textPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = {
                                viewModel.updateSetlist(setlist.id) { cur ->
                                    val next = cur.songIds.toMutableList()
                                    if (index in next.indices) next.removeAt(index)
                                    cur.copy(songIds = next)
                                }
                            }
                        ) {
                            Icon(
                                Icons.Filled.Delete,
                                contentDescription = "Remove ${song.title} from setlist",
                                tint = p.danger,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
