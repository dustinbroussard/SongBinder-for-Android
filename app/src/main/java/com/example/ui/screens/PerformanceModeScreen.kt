package com.example.ui.screens

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.FormatAlignLeft
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.FormatAlignCenter
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.AppThemeMode
import com.example.data.model.Song
import com.example.domain.MetronomeEngine
import com.example.domain.SongNormalization
import com.example.domain.performHaptic
import com.example.ui.SongBinderViewModel
import com.example.ui.components.FloatingFontSizeTool
import com.example.ui.components.LyricsRenderBlock
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SongBinderTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private data class SongSectionAnchor(val label: String, val lineIndex: Int, val fraction: Float)

@Composable
fun PerformanceModeScreen(
    mode: String,
    id: String,
    viewModel: SongBinderViewModel,
    onExit: () -> Unit
) {
    val p = SongBinderTheme.palette
    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()

    val allSongs by viewModel.songs.collectAsState()
    val allSetlists by viewModel.setlists.collectAsState()
    val themeMode by viewModel.themeMode.collectAsState()
    val perfGlobal by viewModel.perfGlobal.collectAsState()
    val perfFallback by viewModel.perfFallback.collectAsState()

    val progressKey = remember(mode, id) {
        if (mode == "library") "library" else "${mode}_$id"
    }

    // Keep screen awake on stage
    DisposableEffect(view) {
        val prev = view.keepScreenOn
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = prev }
    }

    val manualInjections = remember { mutableStateListOf<Song>() }
    val basePlaylist by remember(mode, id, allSongs, allSetlists) {
        derivedStateOf {
            when (mode) {
                "song" -> listOfNotNull(allSongs.find { it.id == id })
                "setlist" -> {
                    val sl = allSetlists.find { it.id == id }
                    if (sl == null) emptyList()
                    else sl.songIds.mapNotNull { sid -> allSongs.find { it.id == sid } }
                }
                else -> allSongs.sortedBy { it.title.lowercase() }
            }
        }
    }

    val playlist = remember(basePlaylist, manualInjections.toList()) {
        if (manualInjections.isEmpty()) basePlaylist
        else {
            val injectedIds = manualInjections.map { it.id }.toSet()
            basePlaylist.filterNot { it.id in injectedIds } + manualInjections
        }
    }

    // Track current index using a mutable inserted list so inserted songs appear right after current
    val orderedPlaylist = remember { mutableStateListOf<Song>() }
    LaunchedEffect(basePlaylist) {
        if (orderedPlaylist.isEmpty() && basePlaylist.isNotEmpty()) {
            orderedPlaylist.addAll(basePlaylist)
        } else if (basePlaylist.isNotEmpty()) {
            // Sync updated song contents while preserving manual insertions
            val byId = allSongs.associateBy { it.id }
            for (i in orderedPlaylist.indices) {
                val updated = byId[orderedPlaylist[i].id]
                if (updated != null && updated != orderedPlaylist[i]) {
                    orderedPlaylist[i] = updated
                }
            }
            // Append any newly added base songs only if base mode is library/setlist without manual reordering
            if (manualInjections.isEmpty() && orderedPlaylist.map { it.id } != basePlaylist.map { it.id }) {
                orderedPlaylist.clear()
                orderedPlaylist.addAll(basePlaylist)
            }
        }
    }

    var currentIndex by remember { mutableIntStateOf(0) }
    var progressRestored by remember(progressKey) { mutableStateOf(false) }

    LaunchedEffect(progressKey, orderedPlaylist.size) {
        if (!progressRestored && orderedPlaylist.isNotEmpty()) {
            val saved = runCatching { viewModel.observeSetlistProgress(progressKey).first() }.getOrDefault(0)
            currentIndex = saved.coerceIn(0, (orderedPlaylist.size - 1).coerceAtLeast(0))
            progressRestored = true
        }
    }

    LaunchedEffect(currentIndex, progressRestored, progressKey) {
        if (progressRestored) {
            viewModel.saveSetlistProgress(progressKey, currentIndex)
        }
    }

    val currentSong = orderedPlaylist.getOrNull(currentIndex)
    val scrollState = rememberScrollState()

    var isPlaying by remember { mutableStateOf(false) }
    var countdownRemaining by remember { mutableFloatStateOf(0f) }
    var showSettings by remember { mutableStateOf(false) }
    var showSections by remember { mutableStateOf(false) }
    var showInsertSong by remember { mutableStateOf(false) }
    var fontToolExpanded by remember { mutableStateOf(false) }
    var metronomeEnabled by remember { mutableStateOf(false) }
    var metronomeVolume by remember { mutableFloatStateOf(0.8f) }
    var beatPulse by remember { mutableStateOf(false) }

    // Effective per-song settings
    val fontSize = currentSong?.metadata?.fontSize ?: perfFallback.fontSize
    val layoutMode = currentSong?.metadata?.layoutMode ?: perfFallback.layoutMode
    val fontFamily = currentSong?.metadata?.fontFamily ?: perfFallback.fontFamily
    val scrollSpeed = (currentSong?.metadata?.scrollSpeed ?: perfFallback.scrollSpeed).coerceIn(1f, 20f)
    val autoScrollDelay = (currentSong?.metadata?.autoScrollDelay ?: perfFallback.autoScrollDelay).coerceIn(0, 15)
    val autoScrollEnabled = currentSong?.metadata?.autoScroll ?: true
    val bpm = (currentSong?.metadata?.tempo ?: currentSong?.bpm ?: 120).coerceIn(40, 250)

    // Metronome lifecycle
    val metronome = remember { MetronomeEngine() }
    var currentBpmRef by remember { mutableIntStateOf(bpm) }
    var currentVolRef by remember { mutableFloatStateOf(metronomeVolume) }
    LaunchedEffect(bpm) { currentBpmRef = bpm }
    LaunchedEffect(metronomeVolume) { currentVolRef = metronomeVolume }

    DisposableEffect(Unit) {
        onDispose { metronome.stop() }
    }

    LaunchedEffect(isPlaying, metronomeEnabled) {
        if (isPlaying && metronomeEnabled) {
            metronome.start(
                scope = scope,
                bpmProvider = { currentBpmRef },
                volumeProvider = { currentVolRef },
                onBeat = {
                    scope.launch {
                        beatPulse = true
                        delay(110L)
                        beatPulse = false
                    }
                }
            )
        } else {
            metronome.stop()
            beatPulse = false
        }
    }

    // Reset scroll & playback delay when changing song
    LaunchedEffect(currentSong?.id) {
        scrollState.scrollTo(0)
        countdownRemaining = 0f
    }

    // Auto-scroll loop with delay countdown
    LaunchedEffect(isPlaying, autoScrollEnabled, currentSong?.id, scrollSpeed, autoScrollDelay) {
        if (!isPlaying || !autoScrollEnabled || currentSong == null) {
            countdownRemaining = 0f
            return@LaunchedEffect
        }
        if (scrollState.value == 0 && autoScrollDelay > 0) {
            countdownRemaining = autoScrollDelay.toFloat()
            val stepMs = 50L
            while (isActive && countdownRemaining > 0f) {
                delay(stepMs)
                countdownRemaining = (countdownRemaining - stepMs / 1000f).coerceAtLeast(0f)
            }
        }
        countdownRemaining = 0f
        var lastFrameNanos = withFrameNanos { it }
        while (isActive) {
            val nowNanos = withFrameNanos { it }
            val dtSec = ((nowNanos - lastFrameNanos) / 1_000_000_000f).coerceIn(0f, 0.1f)
            lastFrameNanos = nowNanos
            // Slow calibrated scroll rate (px/sec) scaled nicely across 1..20
            val pxPerSec = 10f + (scrollSpeed - 1f) * 9.5f
            if (scrollState.value < scrollState.maxValue) {
                scrollState.scrollBy(pxPerSec * dtSec)
            } else if (scrollState.maxValue > 0) {
                isPlaying = false
                break
            }
        }
    }

    fun goPrevSong() {
        if (orderedPlaylist.isEmpty()) return
        if (currentIndex > 0) {
            currentIndex -= 1
            isPlaying = false
            performHaptic(context)
        }
    }

    fun goNextSong() {
        if (orderedPlaylist.isEmpty()) return
        if (currentIndex < orderedPlaylist.lastIndex) {
            currentIndex += 1
            isPlaying = false
            performHaptic(context)
        }
    }

    fun updateCurrentSongMeta(
        newFontSize: Int? = null,
        newScrollSpeed: Float? = null,
        newDelay: Int? = null,
        newLayoutMode: String? = null,
        newFontFamily: String? = null,
        newAutoScroll: Boolean? = null,
        newBpm: Int? = null
    ) {
        val song = currentSong ?: return
        viewModel.updateSong(song.id) { current ->
            current.copy(
                bpm = newBpm ?: current.bpm,
                metadata = current.metadata.copy(
                    fontSize = newFontSize ?: current.metadata.fontSize,
                    scrollSpeed = newScrollSpeed ?: current.metadata.scrollSpeed,
                    autoScrollDelay = newDelay ?: current.metadata.autoScrollDelay,
                    layoutMode = newLayoutMode ?: current.metadata.layoutMode,
                    fontFamily = newFontFamily ?: current.metadata.fontFamily,
                    autoScroll = newAutoScroll ?: current.metadata.autoScroll,
                    tempo = newBpm ?: current.metadata.tempo
                )
            )
        }
        viewModel.updatePerfFallback { fb ->
            fb.copy(
                fontSize = newFontSize ?: fb.fontSize,
                scrollSpeed = newScrollSpeed ?: fb.scrollSpeed,
                autoScrollDelay = newDelay ?: fb.autoScrollDelay,
                layoutMode = newLayoutMode ?: fb.layoutMode,
                fontFamily = newFontFamily ?: fb.fontFamily
            )
        }
    }

    val firstSection = remember(currentSong?.lyrics) {
        val lines = currentSong?.lyrics.orEmpty().split("\n")
        SongNormalization.findFirstLyricalSection(lines)?.let { SongNormalization.cleanSectionLabel(it) ?: it }
    }

    val sectionAnchors = remember(currentSong?.lyrics) {
        val lines = currentSong?.lyrics.orEmpty().split("\n")
        if (lines.isEmpty()) emptyList()
        else lines.mapIndexedNotNull { idx, line ->
            val label = SongNormalization.cleanSectionLabel(line)
            if (label != null) {
                SongSectionAnchor(
                    label = label,
                    lineIndex = idx,
                    fraction = (idx.toFloat() / lines.size.coerceAtLeast(1)).coerceIn(0f, 1f)
                )
            } else null
        }
    }

    BackHandler { onExit() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(p.bgPrimary)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        if (currentSong == null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = if (playlist.isEmpty()) "No songs available to perform." else "Loading performance...",
                    color = p.textSecondary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium
                )
                Spacer(Modifier.height(16.dp))
                Surface(
                    onClick = onExit,
                    shape = RoundedCornerShape(12.dp),
                    color = p.accent,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("perf_empty_exit")
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 24.dp)) {
                        Text("Back to Library", color = p.onAccent, fontWeight = FontWeight.Bold)
                    }
                }
            }
            return@Box
        }

        Column(modifier = Modifier.fillMaxSize()) {
            // Top Visual Metronome Bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .background(
                        if (beatPulse) p.accent
                        else if (metronomeEnabled && isPlaying) p.accent.copy(alpha = 0.25f)
                        else Color.Transparent
                    )
            )

            // Auto-scroll delay countdown progress
            if (countdownRemaining > 0f && autoScrollDelay > 0) {
                LinearProgressIndicator(
                    progress = { (countdownRemaining / autoScrollDelay.toFloat()).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp),
                    color = p.warning,
                    trackColor = p.bgTertiary
                )
            }

            // Stage HUD Header
            Surface(
                color = p.bgSecondary,
                shadowElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onExit,
                            modifier = Modifier.testTag("perf_exit_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Exit performance mode",
                                tint = p.textPrimary
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = currentSong.title,
                                color = p.textPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "${currentIndex + 1} / ${orderedPlaylist.size}",
                                    color = p.accent,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp
                                )
                                if (!firstSection.isNullOrBlank()) {
                                    Text(
                                        text = "Starts: $firstSection",
                                        color = p.textMuted,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                currentSong.metadata.key?.takeIf { it.isNotBlank() }?.let { keyVal ->
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(p.bgTertiary)
                                            .padding(horizontal = 5.dp, vertical = 1.dp)
                                    ) {
                                        Text(
                                            text = "KEY $keyVal",
                                            color = p.secondaryText,
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 9.sp
                                        )
                                    }
                                }
                            }
                        }

                        IconButton(
                            onClick = { showInsertSong = true },
                            modifier = Modifier.testTag("perf_insert_song_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.PlaylistAdd,
                                contentDescription = "Insert song",
                                tint = p.textSecondary
                            )
                        }

                        IconButton(
                            onClick = { viewModel.toggleQuickTheme() },
                            modifier = Modifier.testTag("perf_theme_toggle")
                        ) {
                            Icon(
                                imageVector = if (themeMode == AppThemeMode.LIGHT) Icons.Filled.DarkMode else Icons.Filled.LightMode,
                                contentDescription = "Toggle theme",
                                tint = p.textSecondary
                            )
                        }

                        IconButton(
                            onClick = { showSections = true },
                            modifier = Modifier.testTag("perf_sections_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.List,
                                contentDescription = "Jump to section",
                                tint = p.textSecondary
                            )
                        }

                        IconButton(
                            onClick = { showSettings = true },
                            modifier = Modifier.testTag("perf_settings_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Tune,
                                contentDescription = "Performance settings",
                                tint = p.textSecondary
                            )
                        }

                        IconButton(
                            onClick = {
                                isPlaying = !isPlaying
                                performHaptic(context, 15L)
                            },
                            modifier = Modifier.testTag("perf_play_pause_button")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(if (isPlaying) p.warning else p.accent),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                    contentDescription = if (isPlaying) "Pause" else "Play",
                                    tint = p.onAccent,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                    HorizontalDivider(color = p.border)
                }
            }

            // Main Stage Canvas with Swipe & Tap Zones
            var totalDragX by remember { mutableFloatStateOf(0f) }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .pointerInput(currentIndex, orderedPlaylist.size) {
                        detectHorizontalDragGestures(
                            onDragStart = { totalDragX = 0f },
                            onHorizontalDrag = { _, dragAmount -> totalDragX += dragAmount },
                            onDragEnd = {
                                if (totalDragX < -110f) goNextSong()
                                else if (totalDragX > 110f) goPrevSong()
                                totalDragX = 0f
                            }
                        )
                    }
                    .pointerInput(currentIndex, orderedPlaylist.size, isPlaying) {
                        detectTapGestures { offset ->
                            val w = size.width.toFloat().coerceAtLeast(1f)
                            when {
                                offset.x < w * 0.15f -> goPrevSong()
                                offset.x > w * 0.85f -> goNextSong()
                                else -> {
                                    isPlaying = !isPlaying
                                    performHaptic(context, 12L)
                                }
                            }
                        }
                    }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(scrollState)
                        .padding(horizontal = 20.dp)
                        .padding(top = 72.dp, bottom = 140.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    LyricsRenderBlock(
                        song = currentSong,
                        globalSettings = perfGlobal,
                        fallbackSettings = perfFallback,
                        overrideFontSize = fontSize,
                        overrideLayoutMode = layoutMode,
                        overrideFontFamily = fontFamily,
                        modifier = Modifier.widthIn(max = 820.dp)
                    )
                }

                // Floating Font Size Tool top-center below HUD
                FloatingFontSizeTool(
                    fontSize = fontSize,
                    expanded = fontToolExpanded,
                    onToggleExpanded = { fontToolExpanded = !fontToolExpanded },
                    onChangeFontSize = { next -> updateCurrentSongMeta(newFontSize = next) },
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 12.dp)
                )

                // Countdown pill when waiting for auto-scroll delay
                androidx.compose.animation.AnimatedVisibility(
                    visible = countdownRemaining > 0f,
                    enter = fadeIn() + slideInVertically(),
                    exit = fadeOut() + slideOutVertically(),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 16.dp)
                ) {
                    Surface(
                        color = p.bgSecondary.copy(alpha = 0.94f),
                        shape = CircleShape,
                        border = BorderStroke(1.dp, p.warning.copy(alpha = 0.5f)),
                        shadowElevation = 6.dp
                    ) {
                        Text(
                            text = "AUTO-SCROLL IN ${"%.1f".format(countdownRemaining)}s",
                            color = p.warning,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Black,
                            fontSize = 11.sp,
                            letterSpacing = 1.sp,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                    }
                }
            }

            // Bottom Navigation Strip (for multi-song setlists/library)
            if (orderedPlaylist.size > 1) {
                Surface(
                    color = p.bgSecondary,
                    border = BorderStroke(1.dp, p.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        val prevTitle = orderedPlaylist.getOrNull(currentIndex - 1)?.title
                        val nextTitle = orderedPlaylist.getOrNull(currentIndex + 1)?.title

                        Surface(
                            onClick = { goPrevSong() },
                            enabled = currentIndex > 0,
                            color = Color.Transparent,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .weight(1f)
                                .testTag("perf_prev_button")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.SkipPrevious,
                                    contentDescription = "Previous song",
                                    tint = if (currentIndex > 0) p.textPrimary else p.textMuted.copy(alpha = 0.4f)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = prevTitle ?: "Start",
                                    color = if (currentIndex > 0) p.textSecondary else p.textMuted.copy(alpha = 0.4f),
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        if (metronomeEnabled) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(p.bgTertiary)
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.GraphicEq,
                                    contentDescription = null,
                                    tint = if (beatPulse) p.accent else p.textMuted,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "$bpm",
                                    color = p.textPrimary,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp
                                )
                            }
                        }

                        Surface(
                            onClick = { goNextSong() },
                            enabled = currentIndex < orderedPlaylist.lastIndex,
                            color = Color.Transparent,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .weight(1f)
                                .testTag("perf_next_button")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.End,
                                modifier = Modifier.padding(horizontal = 8.dp)
                            ) {
                                Text(
                                    text = nextTitle ?: "End",
                                    color = if (currentIndex < orderedPlaylist.lastIndex) p.textSecondary else p.textMuted.copy(alpha = 0.4f),
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.width(6.dp))
                                Icon(
                                    imageVector = Icons.Filled.SkipNext,
                                    contentDescription = "Next song",
                                    tint = if (currentIndex < orderedPlaylist.lastIndex) p.textPrimary else p.textMuted.copy(alpha = 0.4f)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Jump to Section Dialog
        if (showSections) {
            JumpToSectionDialog(
                sections = sectionAnchors,
                onSelect = { anchor ->
                    showSections = false
                    scope.launch {
                        val targetY = (scrollState.maxValue * anchor.fraction).roundToInt()
                        scrollState.animateScrollTo(targetY)
                    }
                },
                onDismiss = { showSections = false }
            )
        }

        // Insert Song Dialog
        if (showInsertSong) {
            InsertSongDialog(
                allSongs = allSongs,
                onInsert = { song ->
                    val insertPos = (currentIndex + 1).coerceIn(0, orderedPlaylist.size)
                    orderedPlaylist.add(insertPos, song)
                    manualInjections.add(song)
                    currentIndex = insertPos
                    isPlaying = false
                    showInsertSong = false
                    viewModel.showToast("Inserted \"${song.title}\"")
                },
                onDismiss = { showInsertSong = false }
            )
        }

        // Performance Settings Dialog
        if (showSettings) {
            PerformanceSettingsDialog(
                autoScrollEnabled = autoScrollEnabled,
                autoScrollDelay = autoScrollDelay,
                scrollSpeed = scrollSpeed,
                textAlign = perfGlobal.textAlign,
                isBold = perfGlobal.isBold,
                fontFamily = fontFamily,
                lineHeight = perfGlobal.lineHeight,
                sectionSpacing = perfGlobal.sectionSpacing,
                layoutMode = layoutMode,
                showPerformanceNotes = perfGlobal.showPerformanceNotes,
                metronomeEnabled = metronomeEnabled,
                bpm = bpm,
                metronomeVolume = metronomeVolume,
                onUpdateSong = { enabled, delayVal, speed, layout, family, bpmVal ->
                    updateCurrentSongMeta(
                        newAutoScroll = enabled,
                        newDelay = delayVal,
                        newScrollSpeed = speed,
                        newLayoutMode = layout,
                        newFontFamily = family,
                        newBpm = bpmVal
                    )
                },
                onUpdateGlobal = { align, bold, lh, ss, showNotes ->
                    viewModel.updatePerfGlobal { curr ->
                        curr.copy(
                            textAlign = align ?: curr.textAlign,
                            isBold = bold ?: curr.isBold,
                            lineHeight = lh ?: curr.lineHeight,
                            sectionSpacing = ss ?: curr.sectionSpacing,
                            showPerformanceNotes = showNotes ?: curr.showPerformanceNotes
                        )
                    }
                },
                onToggleMetronome = { metronomeEnabled = it },
                onChangeVolume = { metronomeVolume = it },
                onDismiss = { showSettings = false }
            )
        }
    }
}

@Composable
private fun JumpToSectionDialog(
    sections: List<SongSectionAnchor>,
    onSelect: (SongSectionAnchor) -> Unit,
    onDismiss: () -> Unit
) {
    val p = SongBinderTheme.palette
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = p.bgSecondary,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, p.border),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp)
                .padding(horizontal = 20.dp)
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "JUMP TO SECTION",
                        color = p.textPrimary,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Black,
                        fontSize = 13.sp,
                        letterSpacing = 1.5.sp
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Close", tint = p.textSecondary)
                    }
                }
                Spacer(Modifier.height(8.dp))
                if (sections.isEmpty()) {
                    Text(
                        text = "No section headers like [Verse] or [Chorus] found.",
                        color = p.textMuted,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(vertical = 20.dp)
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.height((sections.size * 56).coerceAtMost(320).dp)
                    ) {
                        items(sections) { anchor ->
                            Surface(
                                onClick = { onSelect(anchor) },
                                color = p.bgTertiary,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, p.border),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.padding(horizontal = 14.dp)
                                ) {
                                    Text(
                                        text = anchor.label.uppercase(),
                                        color = p.accent,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp
                                    )
                                    Text(
                                        text = "${(anchor.fraction * 100).roundToInt()}%",
                                        color = p.textMuted,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InsertSongDialog(
    allSongs: List<Song>,
    onInsert: (Song) -> Unit,
    onDismiss: () -> Unit
) {
    val p = SongBinderTheme.palette
    var query by remember { mutableStateOf("") }
    val filtered = remember(allSongs, query) {
        if (query.isBlank()) allSongs.sortedBy { it.title.lowercase() }
        else SongNormalization.tieredSongSearch(allSongs, query)
    }

    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spoken.isNullOrBlank()) query = spoken
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = p.bgSecondary,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, p.border),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 500.dp)
                .fillMaxHeight(0.75f)
                .padding(horizontal = 20.dp)
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "INSERT SONG ON THE FLY",
                        color = p.textPrimary,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Black,
                        fontSize = 13.sp,
                        letterSpacing = 1.2.sp
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Close", tint = p.textSecondary)
                    }
                }
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search songs...", color = p.textMuted) },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = p.textMuted) },
                    trailingIcon = {
                        IconButton(
                            onClick = {
                                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                    putExtra(RecognizerIntent.EXTRA_PROMPT, "Say a song title")
                                }
                                runCatching { voiceLauncher.launch(intent) }
                            },
                            modifier = Modifier.testTag("perf_insert_voice_button")
                        ) {
                            Icon(Icons.Filled.Mic, contentDescription = "Voice search", tint = p.accent)
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = p.accent,
                        unfocusedBorderColor = p.border,
                        focusedTextColor = p.textPrimary,
                        unfocusedTextColor = p.textPrimary,
                        focusedContainerColor = p.bgTertiary,
                        unfocusedContainerColor = p.bgTertiary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("perf_insert_search_input")
                )
                Spacer(Modifier.height(12.dp))
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(filtered, key = { it.id }) { song ->
                        Surface(
                            onClick = { onInsert(song) },
                            color = p.bgTertiary,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, p.border),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 14.dp)
                            ) {
                                Text(
                                    text = song.title,
                                    color = p.textPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                song.metadata.key?.takeIf { it.isNotBlank() }?.let {
                                    Text(
                                        text = it,
                                        color = p.accent,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PerformanceSettingsDialog(
    autoScrollEnabled: Boolean,
    autoScrollDelay: Int,
    scrollSpeed: Float,
    textAlign: String,
    isBold: Boolean,
    fontFamily: String,
    lineHeight: Float,
    sectionSpacing: Float,
    layoutMode: String,
    showPerformanceNotes: Boolean,
    metronomeEnabled: Boolean,
    bpm: Int,
    metronomeVolume: Float,
    onUpdateSong: (
        autoScroll: Boolean?,
        delay: Int?,
        speed: Float?,
        layout: String?,
        family: String?,
        bpm: Int?
    ) -> Unit,
    onUpdateGlobal: (
        align: String?,
        bold: Boolean?,
        lineHeight: Float?,
        sectionSpacing: Float?,
        showNotes: Boolean?
    ) -> Unit,
    onToggleMetronome: (Boolean) -> Unit,
    onChangeVolume: (Float) -> Unit,
    onDismiss: () -> Unit
) {
    val p = SongBinderTheme.palette
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = p.bgSecondary,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, p.border),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .fillMaxHeight(0.84f)
                .padding(horizontal = 16.dp)
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "STAGE CONTROLS",
                        color = p.textPrimary,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Black,
                        fontSize = 14.sp,
                        letterSpacing = 1.5.sp
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Close", tint = p.textSecondary)
                    }
                }
                HorizontalDivider(color = p.border)
                Spacer(Modifier.height(12.dp))

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Auto-scroll section
                    SettingsSectionLabel("AUTO-SCROLL")
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Enable Auto-Scroll", color = p.textPrimary, fontSize = 14.sp)
                        Switch(
                            checked = autoScrollEnabled,
                            onCheckedChange = { onUpdateSong(it, null, null, null, null, null) },
                            colors = SwitchDefaults.colors(checkedTrackColor = p.accent)
                        )
                    }
                    LabeledSlider(
                        label = "Scroll Delay",
                        valueText = "${autoScrollDelay}s",
                        value = autoScrollDelay.toFloat(),
                        range = 0f..15f,
                        steps = 14,
                        onValueChange = { onUpdateSong(null, it.roundToInt(), null, null, null, null) }
                    )
                    LabeledSlider(
                        label = "Scroll Speed",
                        valueText = "${"%.1f".format(scrollSpeed)}x",
                        value = scrollSpeed,
                        range = 1f..20f,
                        onValueChange = { onUpdateSong(null, null, it, null, null, null) }
                    )

                    HorizontalDivider(color = p.border)

                    // Typography & Layout
                    SettingsSectionLabel("TYPOGRAPHY & LAYOUT")
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SegmentedChip(
                            label = "Left",
                            selected = textAlign == "left",
                            onClick = { onUpdateGlobal("left", null, null, null, null) },
                            icon = { Icon(Icons.AutoMirrored.Filled.FormatAlignLeft, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            modifier = Modifier.weight(1f)
                        )
                        SegmentedChip(
                            label = "Center",
                            selected = textAlign != "left",
                            onClick = { onUpdateGlobal("center", null, null, null, null) },
                            icon = { Icon(Icons.Filled.FormatAlignCenter, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            modifier = Modifier.weight(1f)
                        )
                        SegmentedChip(
                            label = "Bold",
                            selected = isBold,
                            onClick = { onUpdateGlobal(null, !isBold, null, null, null) },
                            icon = { Icon(Icons.Filled.FormatBold, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("sans" to "Sans", "serif" to "Serif", "mono" to "Mono").forEach { (key, label) ->
                            SegmentedChip(
                                label = label,
                                selected = fontFamily == key,
                                onClick = { onUpdateSong(null, null, null, null, key, null) }
                            )
                        }
                        listOf("standard" to "Standard", "split" to "Split").forEach { (key, label) ->
                            SegmentedChip(
                                label = label,
                                selected = layoutMode == key,
                                onClick = { onUpdateSong(null, null, null, key, null, null) }
                            )
                        }
                    }

                    LabeledSlider(
                        label = "Line Height",
                        valueText = "${"%.2f".format(lineHeight)}x",
                        value = lineHeight,
                        range = 1.1f..2.4f,
                        onValueChange = { onUpdateGlobal(null, null, it, null, null) }
                    )
                    LabeledSlider(
                        label = "Section Spacing",
                        valueText = "${"%.1f".format(sectionSpacing)}",
                        value = sectionSpacing,
                        range = 0.5f..4.0f,
                        onValueChange = { onUpdateGlobal(null, null, null, it, null) }
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Show Performance Notes", color = p.textPrimary, fontSize = 14.sp)
                        Switch(
                            checked = showPerformanceNotes,
                            onCheckedChange = { onUpdateGlobal(null, null, null, null, it) },
                            colors = SwitchDefaults.colors(checkedTrackColor = p.accent)
                        )
                    }

                    HorizontalDivider(color = p.border)

                    // Metronome
                    SettingsSectionLabel("METRONOME")
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Enable Metronome Click", color = p.textPrimary, fontSize = 14.sp)
                        Switch(
                            checked = metronomeEnabled,
                            onCheckedChange = onToggleMetronome,
                            colors = SwitchDefaults.colors(checkedTrackColor = p.accent)
                        )
                    }
                    LabeledSlider(
                        label = "Tempo (BPM)",
                        valueText = "$bpm BPM",
                        value = bpm.toFloat(),
                        range = 40f..250f,
                        onValueChange = { onUpdateSong(null, null, null, null, null, it.roundToInt()) }
                    )
                    LabeledSlider(
                        label = "Click Volume",
                        valueText = "${(metronomeVolume * 100).roundToInt()}%",
                        value = metronomeVolume,
                        range = 0f..1f,
                        onValueChange = onChangeVolume
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsSectionLabel(text: String) {
    val p = SongBinderTheme.palette
    Text(
        text = text,
        color = p.accent,
        fontFamily = JetBrainsMonoFontFamily,
        fontWeight = FontWeight.Black,
        fontSize = 11.sp,
        letterSpacing = 1.5.sp
    )
}

@Composable
private fun LabeledSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    steps: Int = 0,
    onValueChange: (Float) -> Unit
) {
    val p = SongBinderTheme.palette
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, color = p.textSecondary, fontSize = 13.sp)
            Text(
                valueText,
                color = p.textPrimary,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp
            )
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            steps = steps,
            colors = SliderDefaults.colors(
                thumbColor = p.accent,
                activeTrackColor = p.accent,
                inactiveTrackColor = p.bgQuaternary
            )
        )
    }
}

@Composable
private fun SegmentedChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: (@Composable () -> Unit)? = null
) {
    val p = SongBinderTheme.palette
    Surface(
        onClick = onClick,
        color = if (selected) p.accent.copy(alpha = 0.16f) else p.bgTertiary,
        contentColor = if (selected) p.accent else p.textSecondary,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, if (selected) p.accent else p.border),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .height(48.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 12.dp)
        ) {
            if (icon != null) {
                icon()
                Spacer(Modifier.width(6.dp))
            }
            Text(
                text = label,
                fontFamily = InterFontFamily,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                fontSize = 13.sp
            )
        }
    }
}
