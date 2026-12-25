package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.ExternalServices
import com.example.data.model.AppAccent
import com.example.data.model.AppThemeMode
import com.example.ui.SongBinderViewModel
import com.example.ui.components.ConfirmDestructiveDialog
import com.example.ui.components.StyledOutlinedAction
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SongBinderTheme

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsDialog(
    viewModel: SongBinderViewModel,
    onOpenSignIn: () -> Unit,
    onDismiss: () -> Unit
) {
    val p = SongBinderTheme.palette
    val context = LocalContext.current
    val themeMode by viewModel.themeMode.collectAsState()
    val accent by viewModel.accent.collectAsState()
    val pendingCount by viewModel.pendingCount.collectAsState()
    val pendingImport by viewModel.pendingImport.collectAsState()
    val syncState by viewModel.syncState.collectAsState()
    val session by viewModel.userSession.collectAsState()

    var confirmClearSongs by remember { mutableStateOf(false) }
    var confirmClearSetlists by remember { mutableStateOf(false) }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.previewBackupFromUri(context, uri)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = p.bgSecondary,
            shape = RoundedCornerShape(28.dp),
            border = BorderStroke(1.dp, p.border),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 540.dp)
                .fillMaxHeight(0.88f)
                .padding(horizontal = 16.dp)
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "SETTINGS",
                        color = p.textPrimary,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Black,
                        fontSize = 16.sp,
                        letterSpacing = 1.5.sp
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("settings_close_button")
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "Close settings", tint = p.textSecondary)
                    }
                }
                HorizontalDivider(color = p.border)
                Spacer(Modifier.height(14.dp))

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    // APPEARANCE
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SectionHeading("APPEARANCE")
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AppThemeMode.entries.forEach { mode ->
                                val selected = mode == themeMode
                                Surface(
                                    onClick = { viewModel.setThemeMode(mode) },
                                    color = if (selected) p.accent.copy(alpha = 0.16f) else p.bgTertiary,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, if (selected) p.accent else p.border),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("theme_${mode.id}")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = mode.label,
                                            color = if (selected) p.accent else p.textSecondary,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            fontSize = 12.sp
                                        )
                                    }
                                }
                            }
                        }

                        Text("Accent Color", color = p.textSecondary, fontSize = 12.sp)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            AppAccent.entries.forEach { item ->
                                val swatchColor = Color(if (p.isDark) item.darkHex else item.lightHex)
                                val selected = item == accent
                                Box(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(swatchColor)
                                        .border(
                                            width = if (selected) 3.dp else 1.dp,
                                            color = if (selected) p.textPrimary else Color.Black.copy(alpha = 0.25f),
                                            shape = CircleShape
                                        )
                                        .clickable { viewModel.setAccent(item) }
                                        .testTag("accent_${item.id}"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (selected) {
                                        Icon(
                                            imageVector = Icons.Filled.Check,
                                            contentDescription = "${item.label} selected",
                                            tint = Color.Black,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = p.border)

                    // BACKUP & RESTORE
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SectionHeading("DATA BACKUP & RESTORE")
                        StyledOutlinedAction(
                            label = "Backup All Data (JSON)",
                            icon = Icons.Filled.Download,
                            onClick = { viewModel.exportAllBackup(context) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("backup_all_button")
                        )
                        StyledOutlinedAction(
                            label = "Export All Setlists (JSON)",
                            icon = Icons.Filled.Download,
                            onClick = { viewModel.exportAllSetlists(context) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("export_setlists_button")
                        )
                        StyledOutlinedAction(
                            label = "Import Backup File",
                            icon = Icons.Filled.FileUpload,
                            onClick = { importBackupLauncher.launch(arrayOf("application/json", "*/*")) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("import_backup_button")
                        )

                        pendingImport?.let { parsed ->
                            val s = parsed.summary
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(p.bgTertiary)
                                    .border(1.dp, p.accent.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "IMPORT PREVIEW",
                                    color = p.accent,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 11.sp,
                                    letterSpacing = 1.sp
                                )
                                Text(
                                    text = "${s.added} new songs, ${s.matched} matched, ${s.updated} updated, ${s.sameTitleDifferentContent} same title/different lyrics, ${s.setlists} setlists.",
                                    color = p.textPrimary,
                                    fontSize = 13.sp,
                                    lineHeight = 18.sp
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = { viewModel.confirmPendingImport() },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = p.accent,
                                            contentColor = p.onAccent
                                        ),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("confirm_import_button")
                                    ) {
                                        Text("Confirm Import", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    }
                                    OutlinedButton(
                                        onClick = { viewModel.dismissPendingImport() },
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, p.border),
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("cancel_import_button")
                                    ) {
                                        Text("Cancel", color = p.textSecondary, fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = p.border)

                    // CLOUD SYNC
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SectionHeading("CLOUD SYNC")
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(p.bgTertiary)
                                .border(1.dp, p.border, RoundedCornerShape(16.dp))
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (ExternalServices.isSupabaseConfigured) Icons.Filled.CloudSync else Icons.Filled.CloudOff,
                                    contentDescription = null,
                                    tint = if (ExternalServices.isSupabaseConfigured) p.accent else p.warning,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = if (ExternalServices.isSupabaseConfigured) "Supabase configured" else "Offline-first local mode",
                                    color = p.textPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp
                                )
                            }
                            Text(
                                text = syncState.lastError ?: if (ExternalServices.isSupabaseConfigured) {
                                    "Pending local changes queued: $pendingCount"
                                } else {
                                    "Your library is stored locally on device ($pendingCount changes queued). Add SUPABASE_URL and SUPABASE_ANON_KEY in AI Studio Secrets to enable cloud sync."
                                },
                                color = p.textSecondary,
                                fontSize = 12.sp,
                                lineHeight = 17.sp
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                StyledOutlinedAction(
                                    label = "Sync Library",
                                    icon = Icons.Filled.CloudSync,
                                    onClick = { viewModel.triggerSync() },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("sync_library_button")
                                )
                                if (session == null) {
                                    StyledOutlinedAction(
                                        label = "Sign In",
                                        icon = Icons.Filled.Login,
                                        onClick = {
                                            onDismiss()
                                            onOpenSignIn()
                                        },
                                        modifier = Modifier.testTag("settings_signin_button")
                                    )
                                } else {
                                    StyledOutlinedAction(
                                        label = "Sign Out",
                                        icon = Icons.Filled.Logout,
                                        onClick = { viewModel.signOut() },
                                        accentIcon = false,
                                        modifier = Modifier.testTag("settings_signout_button")
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = p.border)

                    // DANGER ZONE
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "DANGER ZONE",
                            color = p.danger,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Black,
                            fontSize = 11.sp,
                            letterSpacing = 1.5.sp
                        )
                        OutlinedButton(
                            onClick = { confirmClearSongs = true },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, p.danger.copy(alpha = 0.4f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = p.danger),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("danger_delete_songs")
                        ) {
                            Icon(Icons.Filled.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Delete All Songs", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        }
                        OutlinedButton(
                            onClick = { confirmClearSetlists = true },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, p.danger.copy(alpha = 0.4f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = p.danger),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("danger_delete_setlists")
                        ) {
                            Icon(Icons.Filled.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Delete All Setlists", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        }
                    }
                }
            }
        }
    }

    if (confirmClearSongs) {
        ConfirmDestructiveDialog(
            title = "Delete all songs?",
            message = "This will remove all songs from your local gig bag. Consider exporting a JSON backup first.",
            confirmLabel = "Delete All Songs",
            onConfirm = {
                viewModel.clearAllSongs()
                confirmClearSongs = false
            },
            onDismiss = { confirmClearSongs = false }
        )
    }

    if (confirmClearSetlists) {
        ConfirmDestructiveDialog(
            title = "Delete all setlists?",
            message = "This will remove all setlists from your device. Your individual songs will remain in your library.",
            confirmLabel = "Delete All Setlists",
            onConfirm = {
                viewModel.clearAllSetlists()
                confirmClearSetlists = false
            },
            onDismiss = { confirmClearSetlists = false }
        )
    }
}

@Composable
private fun SectionHeading(text: String) {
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
