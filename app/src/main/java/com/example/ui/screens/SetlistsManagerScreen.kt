package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.Setlist
import com.example.domain.DocumentHelpers
import com.example.ui.SongBinderViewModel
import com.example.ui.components.ConfirmDestructiveDialog
import com.example.ui.theme.SongBinderTheme
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

private enum class SetlistSort { NAME, UPDATED, CREATED }

@Composable
fun SetlistsManagerScreen(
    viewModel: SongBinderViewModel,
    onOpenSetlist: (String) -> Unit,
    onPerformSetlist: (String) -> Unit
) {
    val p = SongBinderTheme.palette
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val setlists by viewModel.setlists.collectAsStateWithLifecycle()

    var sortBy by remember { mutableStateOf(SetlistSort.UPDATED) }
    var sortAsc by remember { mutableStateOf(false) }
    var showAddDialog by remember { mutableStateOf(false) }
    var showImportDialog by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }
    var importTab by remember { mutableStateOf(0) } // 0 = Paste Text, 1 = OCR Photo/Doc
    var pastedText by remember { mutableStateOf("") }
    var isProcessing by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var statusText by remember { mutableStateOf("") }
    var setlistToDelete by remember { mutableStateOf<Setlist?>(null) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                isProcessing = true
                progress = 0.1f
                statusText = "Initializing OCR..."
                runCatching {
                    val text = DocumentHelpers.recognizeTextFromImage(context, uri) { prog, st ->
                        progress = prog
                        statusText = st
                    }
                    val lines = text.split("\n").map { it.trim() }.filter { it.length > 2 }
                    val created = viewModel.importSetlistFromLines(lines, "OCR Setlist")
                    viewModel.showToast("Setlist photo scanned successfully")
                    showImportDialog = false
                    onOpenSetlist(created.id)
                }.onFailure {
                    viewModel.showToast("Failed to process setlist photo", isError = true)
                }
                isProcessing = false
            }
        }
    }

    val docPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                isProcessing = true
                progress = 0.5f
                statusText = "Reading document..."
                runCatching {
                    val (fileName, text) = DocumentHelpers.readTextFromUri(context, uri)
                    val lines = text.split("\n").map { it.trim() }.filter { it.length > 2 }
                    val created = viewModel.importSetlistFromLines(lines, fileName)
                    viewModel.showToast("Document imported successfully")
                    showImportDialog = false
                    onOpenSetlist(created.id)
                }.onFailure {
                    viewModel.showToast("Failed to process document", isError = true)
                }
                isProcessing = false
            }
        }
    }

    val sortedSetlists = remember(setlists, sortBy, sortAsc) {
        val base = when (sortBy) {
            SetlistSort.NAME -> setlists.sortedBy { it.name.lowercase() }
            SetlistSort.UPDATED -> setlists.sortedBy { it.updatedAt }
            SetlistSort.CREATED -> setlists.sortedBy { it.createdAt }
        }
        if (sortAsc) base else base.reversed()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        // Header Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp, bottom = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "${setlists.size} Setlists Found",
                    color = p.textPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp
                )
                Text(
                    text = "Organize your repertoire for the stage.",
                    color = p.textMuted,
                    fontSize = 12.sp
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = { showImportDialog = true },
                    shape = RoundedCornerShape(12.dp),
                    color = p.bgSecondary,
                    border = BorderStroke(1.dp, p.border),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("import_setlist_button")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PhotoCamera,
                            contentDescription = "Import setlist from photo or text",
                            tint = p.accent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Import", color = p.textPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
                Surface(
                    onClick = { showAddDialog = true },
                    shape = CircleShape,
                    color = p.accent,
                    shadowElevation = 4.dp,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("add_setlist_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = "Create new setlist",
                            tint = p.onAccent,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }

        if (setlists.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .size(80.dp)
                            .clip(CircleShape)
                            .background(p.bgSecondary)
                            .border(1.dp, p.border, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.QueueMusic,
                            contentDescription = null,
                            tint = p.accent.copy(alpha = 0.55f),
                            modifier = Modifier.size(34.dp)
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = "No setlists created yet",
                        color = p.textPrimary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 16.sp
                    )
                    Spacer(Modifier.height(4.dp))
                    Text("Ready your show flow.", color = p.textMuted, fontSize = 13.sp)
                    Spacer(Modifier.height(18.dp))
                    Button(
                        onClick = { showAddDialog = true },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = p.bgTertiary,
                            contentColor = p.accent
                        ),
                        border = BorderStroke(1.dp, p.border),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text("Create blank setlist", fontWeight = FontWeight.Bold)
                    }
                }
            }
        } else {
            // Sort Chips
            Row(
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(bottom = 12.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(p.bgSecondary)
                    .border(1.dp, p.border, RoundedCornerShape(12.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                SortChip(
                    label = "NAME" + if (sortBy == SetlistSort.NAME) (if (sortAsc) " ↑" else " ↓") else "",
                    icon = Icons.AutoMirrored.Filled.Sort,
                    selected = sortBy == SetlistSort.NAME,
                    onClick = {
                        if (sortBy == SetlistSort.NAME) sortAsc = !sortAsc
                        else { sortBy = SetlistSort.NAME; sortAsc = true }
                    }
                )
                SortChip(
                    label = "UPDATED" + if (sortBy == SetlistSort.UPDATED) (if (sortAsc) " ↑" else " ↓") else "",
                    icon = Icons.Filled.Schedule,
                    selected = sortBy == SetlistSort.UPDATED,
                    onClick = {
                        if (sortBy == SetlistSort.UPDATED) sortAsc = !sortAsc
                        else { sortBy = SetlistSort.UPDATED; sortAsc = false }
                    }
                )
                SortChip(
                    label = "CREATED" + if (sortBy == SetlistSort.CREATED) (if (sortAsc) " ↑" else " ↓") else "",
                    icon = Icons.Filled.CalendarToday,
                    selected = sortBy == SetlistSort.CREATED,
                    onClick = {
                        if (sortBy == SetlistSort.CREATED) sortAsc = !sortAsc
                        else { sortBy = SetlistSort.CREATED; sortAsc = false }
                    }
                )
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(sortedSetlists, key = { it.id }) { sl ->
                    val dateStr = remember(sl.updatedAt) {
                        DateFormat.getDateInstance(DateFormat.SHORT).format(Date(sl.updatedAt))
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(p.bgSecondary)
                            .border(1.dp, p.border, RoundedCornerShape(14.dp))
                            .clickable { onOpenSetlist(sl.id) }
                            .padding(start = 10.dp, end = 4.dp, top = 8.dp, bottom = 8.dp)
                            .testTag("setlist_card_${sl.id}"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(42.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(p.accent.copy(alpha = 0.12f))
                                .border(1.dp, p.accent.copy(alpha = 0.25f), RoundedCornerShape(10.dp))
                                .clickable { onPerformSetlist(sl.id) },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PlayArrow,
                                contentDescription = "Play setlist ${sl.name}",
                                tint = p.accent,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = sl.name,
                                color = p.textPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "${sl.songIds.size} SONG${if (sl.songIds.size != 1) "S" else ""}  •  $dateStr",
                                color = p.textMuted,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium,
                                letterSpacing = 0.8.sp
                            )
                        }
                        IconButton(onClick = { viewModel.duplicateSetlist(sl.id, "${sl.name} (Copy)") }) {
                            Icon(
                                imageVector = Icons.Filled.ContentCopy,
                                contentDescription = "Duplicate ${sl.name}",
                                tint = p.textSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(onClick = { setlistToDelete = sl }) {
                            Icon(
                                imageVector = Icons.Filled.Delete,
                                contentDescription = "Delete ${sl.name}",
                                tint = p.danger,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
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
                        Text("New Setlist", color = p.textPrimary, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                        IconButton(onClick = { showAddDialog = false }) {
                            Icon(Icons.Filled.Close, contentDescription = "Close modal", tint = p.textSecondary)
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        placeholder = { Text("e.g. Acoustic Gig 2026", color = p.textMuted) },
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
                            .testTag("new_setlist_name_input")
                    )
                    Spacer(Modifier.height(20.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { showAddDialog = false }, modifier = Modifier.height(48.dp)) {
                            Text("Cancel", color = p.textSecondary, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = {
                                val name = newName
                                showAddDialog = false
                                newName = ""
                                viewModel.createSetlist(name) { onOpenSetlist(it.id) }
                            },
                            enabled = newName.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(containerColor = p.accent, contentColor = p.onAccent),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("create_setlist_confirm_button")
                        ) {
                            Text("Create", fontWeight = FontWeight.Black)
                        }
                    }
                }
            }
        }
    }

    if (showImportDialog) {
        Dialog(
            onDismissRequest = { if (!isProcessing) showImportDialog = false },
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
                Column(modifier = Modifier.padding(24.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Import Setlist", color = p.textPrimary, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                            Text("Smartly match text to your library.", color = p.textMuted, fontSize = 12.sp)
                        }
                        if (!isProcessing) {
                            IconButton(onClick = { showImportDialog = false }) {
                                Icon(Icons.Filled.Close, contentDescription = "Close modal", tint = p.textSecondary)
                            }
                        }
                    }
                    Spacer(Modifier.height(18.dp))

                    if (isProcessing) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            CircularProgressIndicator(color = p.accent, modifier = Modifier.size(44.dp))
                            Spacer(Modifier.height(16.dp))
                            Text("Processing Setlist", color = p.textPrimary, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                            Spacer(Modifier.height(6.dp))
                            Text(statusText, color = p.accent, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            if (progress > 0f) {
                                Spacer(Modifier.height(14.dp))
                                LinearProgressIndicator(
                                    progress = { progress.coerceIn(0f, 1f) },
                                    color = p.accent,
                                    trackColor = p.bgTertiary,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(CircleShape)
                                )
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(p.bgPrimary)
                                .border(1.dp, p.border, RoundedCornerShape(14.dp))
                                .padding(4.dp)
                        ) {
                            Surface(
                                onClick = { importTab = 0 },
                                shape = RoundedCornerShape(10.dp),
                                color = if (importTab == 0) p.bgTertiary else Color.Transparent,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(Icons.Filled.TextFields, contentDescription = null, tint = if (importTab == 0) p.textPrimary else p.textMuted, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Paste Text", color = if (importTab == 0) p.textPrimary else p.textMuted, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                }
                            }
                            Surface(
                                onClick = { importTab = 1 },
                                shape = RoundedCornerShape(10.dp),
                                color = if (importTab == 1) p.bgTertiary else Color.Transparent,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(Icons.Filled.Description, contentDescription = null, tint = if (importTab == 1) p.textPrimary else p.textMuted, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("OCR / File", color = if (importTab == 1) p.textPrimary else p.textMuted, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                }
                            }
                        }

                        Spacer(Modifier.height(16.dp))

                        if (importTab == 0) {
                            OutlinedTextField(
                                value = pastedText,
                                onValueChange = { pastedText = it },
                                placeholder = { Text("Paste songs here, one per line...\nHey Jude\nBohemian Rhapsody\nPurple Haze", color = p.textMuted) },
                                minLines = 5,
                                maxLines = 8,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = p.accent,
                                    unfocusedBorderColor = p.border,
                                    focusedTextColor = p.textPrimary,
                                    unfocusedTextColor = p.textPrimary,
                                    focusedContainerColor = p.bgPrimary,
                                    unfocusedContainerColor = p.bgPrimary,
                                    cursorColor = p.accent
                                ),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(16.dp))
                            Button(
                                onClick = {
                                    scope.launch {
                                        isProcessing = true
                                        progress = 0.5f
                                        statusText = "Matching songs..."
                                        val lines = pastedText.split("\n").map { it.trim() }.filter { it.length > 2 }
                                        val sl = viewModel.importSetlistFromLines(lines, "Pasted Setlist")
                                        pastedText = ""
                                        isProcessing = false
                                        showImportDialog = false
                                        onOpenSetlist(sl.id)
                                    }
                                },
                                enabled = pastedText.isNotBlank(),
                                colors = ButtonDefaults.buttonColors(containerColor = p.accent, contentColor = p.onAccent),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                            ) {
                                Text("Match & Import", fontWeight = FontWeight.Black)
                            }
                        } else {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(72.dp)
                                        .clip(RoundedCornerShape(20.dp))
                                        .background(p.bgTertiary)
                                        .border(1.dp, p.border, RoundedCornerShape(20.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Filled.PhotoCamera, contentDescription = null, tint = p.accent, modifier = Modifier.size(32.dp))
                                }
                                Spacer(Modifier.height(12.dp))
                                Text("Snap & Analyze", color = p.textPrimary, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = "Pick a photo of a setlist for on-device OCR or import a TXT / DOCX file.",
                                    color = p.textMuted,
                                    fontSize = 13.sp,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(Modifier.height(18.dp))
                                Button(
                                    onClick = {
                                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = p.accent, contentColor = p.onAccent),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                ) {
                                    Icon(Icons.Filled.PhotoCamera, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Scan Setlist Photo (OCR)", fontWeight = FontWeight.Black)
                                }
                                Spacer(Modifier.height(8.dp))
                                TextButton(
                                    onClick = {
                                        docPicker.launch(
                                            arrayOf(
                                                "text/plain",
                                                "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
                                            )
                                        )
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                ) {
                                    Text("Import TXT or DOCX File", color = p.textPrimary, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    setlistToDelete?.let { target ->
        ConfirmDestructiveDialog(
            title = "Delete Setlist?",
            message = "Are you sure you want to delete \"${target.name}\"? This will not delete the songs themselves.",
            confirmLabel = "Delete Setlist",
            onConfirm = {
                viewModel.deleteSetlist(target.id)
                setlistToDelete = null
            },
            onDismiss = { setlistToDelete = null }
        )
    }
}

@Composable
private fun SortChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit
) {
    val p = SongBinderTheme.palette
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(9.dp),
        color = if (selected) p.bgTertiary else Color.Transparent,
        modifier = Modifier.height(48.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) p.accent else p.textMuted,
                modifier = Modifier.size(14.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                color = if (selected) p.accent else p.textMuted,
                fontSize = 10.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 0.8.sp
            )
        }
    }
}
