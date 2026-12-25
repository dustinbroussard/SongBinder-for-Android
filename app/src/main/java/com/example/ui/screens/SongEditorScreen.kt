package com.example.ui.screens

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ExternalServices
import com.example.data.model.AppThemeMode
import com.example.domain.SongNormalization
import com.example.ui.SongBinderViewModel
import com.example.ui.components.FloatingFontSizeTool
import com.example.ui.components.HeaderIconBox
import com.example.ui.components.LyricsRenderBlock
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SongBinderTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SongEditorScreen(
    songId: String,
    viewModel: SongBinderViewModel,
    onBack: () -> Unit,
    onPerformSong: (String) -> Unit
) {
    val p = SongBinderTheme.palette
    val scope = rememberCoroutineScope()
    val song by viewModel.observeSong(songId).collectAsStateWithLifecycle(initialValue = null)
    val setlists by viewModel.setlists.collectAsStateWithLifecycle()
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val editorFontSize by viewModel.editorFontSize.collectAsStateWithLifecycle()
    val advancedMode by viewModel.editorAdvancedMode.collectAsStateWithLifecycle()
    val perfGlobal by viewModel.perfGlobal.collectAsStateWithLifecycle()
    val perfFallback by viewModel.perfFallback.collectAsStateWithLifecycle()

    var initialized by remember(songId) { mutableStateOf(false) }
    var title by remember(songId) { mutableStateOf("") }
    var lyrics by remember(songId) { mutableStateOf("") }
    var performanceNotes by remember(songId) { mutableStateOf("") }
    var mode by remember { mutableStateOf(0) } // 0 = LYRICS, 1 = PREVIEW
    var showSavedBadge by remember { mutableStateOf(false) }
    var showFontControls by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showSetlistDialog by remember { mutableStateOf(false) }
    var showAiDialog by remember { mutableStateOf(false) }

    // AI Assistant state
    var aiTargetSection by remember { mutableStateOf("") }
    var aiActionType by remember { mutableStateOf("generate") }
    var aiPrompt by remember { mutableStateOf("") }
    var aiResult by remember { mutableStateOf("") }
    var aiError by remember { mutableStateOf<String?>(null) }
    var aiLoading by remember { mutableStateOf(false) }

    LaunchedEffect(song) {
        val s = song ?: return@LaunchedEffect
        if (!initialized) {
            title = s.title
            lyrics = s.lyrics
            performanceNotes = s.metadata.performanceNotes ?: s.metadata.productionNotes.orEmpty()
            initialized = true
        }
    }

    // Debounced auto-save matching SongEditor.tsx (1500ms)
    LaunchedEffect(title, lyrics, performanceNotes, initialized) {
        if (!initialized) return@LaunchedEffect
        val cur = song ?: return@LaunchedEffect
        val existingNotes = cur.metadata.performanceNotes ?: cur.metadata.productionNotes.orEmpty()
        if (title == cur.title && lyrics == cur.lyrics && performanceNotes == existingNotes) return@LaunchedEffect
        delay(1_500)
        val normalized = viewModel.saveSongDraftNormalized(songId, title, lyrics, performanceNotes)
        if (lyrics != normalized) lyrics = normalized
        showSavedBadge = true
        delay(2_000)
        showSavedBadge = false
    }

    DisposableEffect(songId) {
        onDispose {
            if (initialized) {
                scope.launch {
                    viewModel.saveSongDraftNormalized(songId, title, lyrics, performanceNotes)
                }
            }
        }
    }

    val dictationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                lyrics = if (lyrics.isBlank()) spoken else "$lyrics\n$spoken"
            }
        }
    }

    val currentSong = song
    if (currentSong == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(p.bgPrimary)
                .windowInsetsPadding(WindowInsets.safeDrawing),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "OPENING NOTEBOOK...",
                color = p.textMuted,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Black,
                letterSpacing = 2.sp,
                fontSize = 12.sp
            )
        }
        return
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(p.bgPrimary)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(p.bgSecondary.copy(alpha = 0.85f))
                    .border(width = 1.dp, color = p.border)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HeaderIconBox(
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back to library",
                    onClick = {
                        scope.launch {
                            viewModel.saveSongDraftNormalized(songId, title, lyrics, performanceNotes)
                            onBack()
                        }
                    },
                    testTag = "editor_back_button"
                )
                Column(modifier = Modifier.weight(1f)) {
                    BasicTextField(
                        value = title,
                        onValueChange = { title = it },
                        singleLine = true,
                        textStyle = TextStyle(
                            color = p.textPrimary,
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        ),
                        cursorBrush = SolidColor(p.accent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("editor_title_input")
                    )
                    AnimatedVisibility(visible = showSavedBadge) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = p.secondaryText,
                                modifier = Modifier.size(11.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                "AUTO-SAVED",
                                color = p.secondaryText,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 1.sp
                            )
                        }
                    }
                }
                HeaderIconBox(
                    icon = if (themeMode == AppThemeMode.LIGHT) Icons.Filled.DarkMode else Icons.Filled.LightMode,
                    contentDescription = "Toggle theme",
                    onClick = { viewModel.toggleQuickTheme() }
                )
                Button(
                    onClick = {
                        scope.launch {
                            viewModel.saveSongDraftNormalized(songId, title, lyrics, performanceNotes)
                            onPerformSong(songId)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = p.accent, contentColor = p.onAccent),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("editor_perform_button")
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = "Perform song", modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("PLAY", fontWeight = FontWeight.Black, fontSize = 11.sp, letterSpacing = 0.8.sp)
                }
            }

            // Sub-toolbar: Lyrics/Preview + Advanced actions + Settings
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(p.bgSecondary.copy(alpha = 0.35f))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(p.bgPrimary)
                        .border(1.dp, p.border, RoundedCornerShape(12.dp))
                        .padding(3.dp)
                ) {
                    listOf("LYRICS", "PREVIEW").forEachIndexed { idx, label ->
                        Surface(
                            onClick = { mode = idx },
                            shape = RoundedCornerShape(9.dp),
                            color = if (mode == idx) p.textPrimary else Color.Transparent,
                            modifier = Modifier.height(48.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 16.dp)) {
                                Text(
                                    text = label,
                                    color = if (mode == idx) p.bgPrimary else p.textMuted,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Black,
                                    letterSpacing = 1.sp
                                )
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (advancedMode) {
                        HeaderIconBox(
                            icon = Icons.Filled.AutoAwesome,
                            contentDescription = "AI songwriting assistant",
                            tint = p.accent,
                            onClick = { showAiDialog = true },
                            testTag = "editor_ai_button"
                        )
                        HeaderIconBox(
                            icon = Icons.Filled.Mic,
                            contentDescription = "Voice dictation",
                            onClick = {
                                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-US")
                                }
                                runCatching { dictationLauncher.launch(intent) }
                                    .onFailure { viewModel.showToast("Voice dictation is unavailable on this device", isError = true) }
                            },
                            testTag = "editor_mic_button"
                        )
                    }
                    HeaderIconBox(
                        icon = Icons.Filled.Settings,
                        contentDescription = "Song settings",
                        onClick = { showSettingsSheet = true },
                        testTag = "editor_settings_button"
                    )
                }
            }

            // Content Area
            val scrollState = rememberScrollState()
            if (mode == 1) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(scrollState)
                        .padding(horizontal = 20.dp, vertical = 20.dp)
                ) {
                    LyricsRenderBlock(
                        song = currentSong.copy(
                            title = title,
                            lyrics = lyrics,
                            metadata = currentSong.metadata.copy(performanceNotes = performanceNotes)
                        ),
                        globalSettings = perfGlobal,
                        fallbackSettings = perfFallback
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(scrollState)
                        .padding(horizontal = 16.dp, vertical = 16.dp)
                ) {
                    if (advancedMode) {
                        val lines = remember(lyrics) { lyrics.split("\n") }
                        Row(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier
                                    .width(34.dp)
                                    .padding(top = 2.dp),
                                horizontalAlignment = Alignment.End
                            ) {
                                lines.forEach { line ->
                                    val count = SongNormalization.getSyllablesCount(line)
                                    Box(
                                        modifier = Modifier.height((editorFontSize * 1.5f).dp),
                                        contentAlignment = Alignment.TopEnd
                                    ) {
                                        if (count > 0) {
                                            Text(
                                                text = "$count",
                                                color = p.secondaryText.copy(alpha = 0.7f),
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontSize = (editorFontSize * 0.42f).coerceIn(10f, 16f).sp
                                            )
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.width(10.dp))
                            BasicTextField(
                                value = lyrics,
                                onValueChange = { lyrics = it },
                                textStyle = TextStyle(
                                    color = p.textPrimary,
                                    fontFamily = InterFontFamily,
                                    fontSize = editorFontSize.sp,
                                    lineHeight = (editorFontSize * 1.5f).sp
                                ),
                                cursorBrush = SolidColor(p.accent),
                                decorationBox = { inner ->
                                    if (lyrics.isEmpty()) {
                                        Text(
                                            "Begin writing lyrics here...",
                                            color = p.textMuted,
                                            fontSize = editorFontSize.sp
                                        )
                                    }
                                    inner()
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(bottom = 120.dp)
                                    .testTag("editor_lyrics_input")
                            )
                        }
                    } else {
                        BasicTextField(
                            value = lyrics,
                            onValueChange = { lyrics = it },
                            textStyle = TextStyle(
                                color = p.textPrimary,
                                fontFamily = InterFontFamily,
                                fontSize = editorFontSize.sp,
                                lineHeight = (editorFontSize * 1.55f).sp
                            ),
                            cursorBrush = SolidColor(p.accent),
                            decorationBox = { inner ->
                                if (lyrics.isEmpty()) {
                                    Text(
                                        "Begin writing lyrics here...",
                                        color = p.textMuted,
                                        fontSize = editorFontSize.sp
                                    )
                                }
                                inner()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 120.dp)
                                .testTag("editor_lyrics_input")
                        )
                    }
                }
            }
        }

        // Persistent Floating Font Size Tool
        FloatingFontSizeTool(
            fontSize = editorFontSize,
            expanded = showFontControls,
            onToggleExpanded = { showFontControls = !showFontControls },
            onChangeFontSize = { viewModel.setEditorFontSize(it) },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 22.dp)
        )
    }

    if (showSettingsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showSettingsSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = p.bgSecondary
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Song Settings", color = p.textPrimary, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                    IconButton(onClick = { showSettingsSheet = false }) {
                        Icon(Icons.Filled.Close, contentDescription = "Close settings", tint = p.textSecondary)
                    }
                }

                // Key & BPM
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(p.bgTertiary)
                        .border(1.dp, p.border, RoundedCornerShape(16.dp))
                        .padding(14.dp)
                ) {
                    Text("KEY & TEMPO", color = p.accent, fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 1.5.sp)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = currentSong.metadata.key.orEmpty(),
                            onValueChange = { valKey ->
                                viewModel.updateSong(songId) { cur ->
                                    cur.copy(metadata = cur.metadata.copy(key = valKey))
                                }
                            },
                            label = { Text("Key") },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = p.accent,
                                unfocusedBorderColor = p.border,
                                focusedTextColor = p.textPrimary,
                                unfocusedTextColor = p.textPrimary
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = currentSong.metadata.tempo?.takeIf { it > 0 }?.toString().orEmpty(),
                            onValueChange = { raw ->
                                val num = raw.filter { it.isDigit() }.toIntOrNull()
                                viewModel.updateSong(songId) { cur ->
                                    cur.copy(
                                        bpm = num?.takeIf { it > 0 },
                                        metadata = cur.metadata.copy(tempo = num)
                                    )
                                }
                            },
                            label = { Text("BPM") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = p.accent,
                                unfocusedBorderColor = p.border,
                                focusedTextColor = p.textPrimary,
                                unfocusedTextColor = p.textPrimary
                            ),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Toggles
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(p.bgTertiary)
                        .border(1.dp, p.border, RoundedCornerShape(16.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Advanced Mode", color = p.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        Text("Syllable counts, dictation & AI tools", color = p.textMuted, fontSize = 11.sp)
                    }
                    Switch(
                        checked = advancedMode,
                        onCheckedChange = { viewModel.setEditorAdvancedMode(it) },
                        colors = SwitchDefaults.colors(checkedTrackColor = p.accent, checkedThumbColor = p.onAccent)
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(p.bgTertiary)
                        .border(1.dp, p.border, RoundedCornerShape(16.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Auto-Scroll Default", color = p.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    Switch(
                        checked = currentSong.metadata.autoScroll == true,
                        onCheckedChange = { enabled ->
                            viewModel.updateSong(songId) { cur ->
                                cur.copy(metadata = cur.metadata.copy(autoScroll = enabled))
                            }
                        },
                        colors = SwitchDefaults.colors(checkedTrackColor = p.accent, checkedThumbColor = p.onAccent)
                    )
                }

                // Add to Setlist
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(p.bgTertiary)
                        .border(1.dp, p.border, RoundedCornerShape(16.dp))
                        .clickable {
                            showSettingsSheet = false
                            showSetlistDialog = true
                        }
                        .padding(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.QueueMusic, null, tint = p.accent, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(10.dp))
                        Text("Add to Setlist", color = p.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    }
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = p.textMuted)
                }

                // Performance Notes
                OutlinedTextField(
                    value = performanceNotes,
                    onValueChange = { performanceNotes = it },
                    label = { Text("Performance Notes") },
                    placeholder = { Text("Style, mood, synth patches...", color = p.textMuted) },
                    minLines = 3,
                    maxLines = 5,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = p.accent,
                        unfocusedBorderColor = p.border,
                        focusedTextColor = p.textPrimary,
                        unfocusedTextColor = p.textPrimary,
                        focusedContainerColor = p.bgPrimary,
                        unfocusedContainerColor = p.bgPrimary
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Button(
                    onClick = { showSettingsSheet = false },
                    colors = ButtonDefaults.buttonColors(containerColor = p.accent, contentColor = p.onAccent),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                ) {
                    Text("Close Settings", fontWeight = FontWeight.Black)
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    if (showSetlistDialog) {
        Dialog(
            onDismissRequest = { showSetlistDialog = false },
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
                        Text("Add to Setlist", color = p.textPrimary, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                        IconButton(onClick = { showSetlistDialog = false }) {
                            Icon(Icons.Filled.Close, contentDescription = "Close", tint = p.textSecondary)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    if (setlists.isEmpty()) {
                        Text("No setlists created yet.", color = p.textMuted, fontSize = 13.sp)
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            setlists.forEach { sl ->
                                val isMember = songId in sl.songIds
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(if (isMember) p.accent.copy(alpha = 0.12f) else p.bgPrimary)
                                        .border(
                                            1.dp,
                                            if (isMember) p.accent.copy(alpha = 0.4f) else p.border,
                                            RoundedCornerShape(14.dp)
                                        )
                                        .clickable { viewModel.toggleSongInSetlist(sl.id, songId) }
                                        .padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(sl.name, color = if (isMember) p.accent else p.textPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                        Text("${sl.songIds.size} SONGS", color = p.textMuted, fontSize = 10.sp)
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(24.dp)
                                            .clip(CircleShape)
                                            .background(if (isMember) p.accent else Color.Transparent)
                                            .border(2.dp, if (isMember) p.accent else p.textMuted, CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (isMember) {
                                            Icon(Icons.Filled.CheckCircle, null, tint = p.onAccent, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(18.dp))
                    Button(
                        onClick = { showSetlistDialog = false },
                        colors = ButtonDefaults.buttonColors(containerColor = p.bgTertiary, contentColor = p.textPrimary),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Text("Done", fontWeight = FontWeight.Black)
                    }
                }
            }
        }
    }

    if (showAiDialog) {
        Dialog(
            onDismissRequest = { if (!aiLoading) { showAiDialog = false; aiResult = ""; aiError = null } },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                color = p.bgSecondary,
                shape = RoundedCornerShape(28.dp),
                border = BorderStroke(1.dp, p.border),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
            ) {
                Column(modifier = Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("AI Songwriting Assistant", color = p.textPrimary, fontWeight = FontWeight.Bold, fontSize = 19.sp)
                        IconButton(onClick = { showAiDialog = false; aiResult = ""; aiError = null }) {
                            Icon(Icons.Filled.Close, contentDescription = "Close", tint = p.textSecondary)
                        }
                    }

                    if (!ExternalServices.isGeminiConfigured) {
                        Text(
                            text = "Gemini API key is not configured. Add GEMINI_API_KEY in the Secrets panel to enable songwriting ideas.",
                            color = p.warning,
                            fontSize = 12.sp
                        )
                    }

                    OutlinedTextField(
                        value = aiTargetSection,
                        onValueChange = { aiTargetSection = it },
                        label = { Text("Target Section (e.g. Verse 2, Bridge)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("generate" to "New", "rephrase" to "Rephrase").forEach { (key, label) ->
                            Surface(
                                onClick = { aiActionType = key },
                                shape = RoundedCornerShape(10.dp),
                                color = if (aiActionType == key) p.accent else p.bgTertiary,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        label,
                                        color = if (aiActionType == key) p.onAccent else p.textSecondary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = aiPrompt,
                        onValueChange = { aiPrompt = it },
                        label = { Text("Style, mood, or rhyme scheme...") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )

                    aiError?.let {
                        Text(it, color = p.danger, fontSize = 12.sp)
                    }

                    if (aiLoading) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(color = p.accent, modifier = Modifier.size(22.dp))
                            Spacer(Modifier.width(10.dp))
                            Text("Consulting Muse...", color = p.accent, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    } else if (aiResult.isNotBlank()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(p.bgPrimary)
                                .border(1.dp, p.border, RoundedCornerShape(14.dp))
                                .padding(12.dp)
                        ) {
                            Text(aiResult, color = p.textPrimary, fontSize = 14.sp)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(
                                onClick = { aiResult = "" },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) { Text("Reject", color = p.textSecondary, fontWeight = FontWeight.Bold) }
                            Button(
                                onClick = {
                                    lyrics = if (lyrics.isBlank()) aiResult else "$lyrics\n$aiResult"
                                    aiResult = ""
                                    aiPrompt = ""
                                    showAiDialog = false
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = p.accent, contentColor = p.onAccent),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) { Text("Approve & Apply", fontWeight = FontWeight.Black) }
                        }
                    } else {
                        Button(
                            onClick = {
                                scope.launch {
                                    aiLoading = true
                                    aiError = null
                                    val res = ExternalServices.generateSongwritingIdea(
                                        mode = "lyrics",
                                        title = title,
                                        lyrics = lyrics,
                                        targetSection = aiTargetSection,
                                        actionType = aiActionType,
                                        userPrompt = aiPrompt
                                    )
                                    res.onSuccess { aiResult = it }
                                        .onFailure { aiError = it.message ?: "Failed to contact AI assistant." }
                                    aiLoading = false
                                }
                            },
                            enabled = aiPrompt.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(containerColor = p.accent, contentColor = p.onAccent),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            Text("Generate Ideas", fontWeight = FontWeight.Black)
                        }
                    }
                }
            }
        }
    }
}
