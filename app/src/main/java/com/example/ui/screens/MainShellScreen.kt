package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.AppThemeMode
import com.example.data.model.SyncStatus
import com.example.ui.SongBinderViewModel
import com.example.ui.components.HeaderIconBox
import com.example.ui.components.SongBinderBrandMark
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SongBinderTheme

enum class MainTab { SONGS, SETLISTS }

@Composable
fun MainShellScreen(
    viewModel: SongBinderViewModel,
    activeTab: MainTab,
    onSelectTab: (MainTab) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenSignIn: () -> Unit,
    onOpenSong: (String) -> Unit,
    onOpenSetlist: (String) -> Unit,
    onPerformSetlist: (String) -> Unit
) {
    val p = SongBinderTheme.palette
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val userSession by viewModel.userSession.collectAsStateWithLifecycle()
    val syncState by viewModel.syncState.collectAsStateWithLifecycle()
    val pendingCount by viewModel.pendingCount.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(p.bgPrimary)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        // Header mirroring MainLayout.tsx
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SongBinderBrandMark(sizeDp = 34)
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "SongBinder",
                            color = p.textPrimary,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 19.sp,
                            letterSpacing = (-0.5).sp
                        )
                        Text(
                            text = "PRO DIGITAL GIG BAG",
                            color = p.textMuted,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.6.sp
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (userSession != null) {
                        val (syncIcon, syncTint) = when (syncState.status) {
                            SyncStatus.OFFLINE -> Icons.Filled.CloudOff to p.textMuted
                            SyncStatus.ERROR, SyncStatus.AUTH_REQUIRED -> Icons.Filled.Warning to p.danger
                            else -> Icons.Filled.Cloud to (if (pendingCount > 0) p.warning else p.accent)
                        }
                        HeaderIconBox(
                            icon = syncIcon,
                            contentDescription = "Sync library with cloud",
                            onClick = { viewModel.triggerSync() },
                            tint = syncTint,
                            badgeCount = pendingCount,
                            testTag = "header_sync_button"
                        )
                        HeaderIconBox(
                            icon = Icons.AutoMirrored.Filled.Logout,
                            contentDescription = "Sign out",
                            onClick = { viewModel.signOut() },
                            testTag = "header_signout_button"
                        )
                    } else {
                        HeaderIconBox(
                            icon = Icons.AutoMirrored.Filled.Login,
                            contentDescription = "Sign in",
                            onClick = onOpenSignIn,
                            testTag = "header_signin_button"
                        )
                    }

                    HeaderIconBox(
                        icon = if (themeMode == AppThemeMode.LIGHT) Icons.Filled.DarkMode else Icons.Filled.LightMode,
                        contentDescription = "Toggle theme",
                        onClick = { viewModel.toggleQuickTheme() },
                        testTag = "header_theme_button"
                    )

                    HeaderIconBox(
                        icon = Icons.Filled.Settings,
                        contentDescription = "Open settings",
                        onClick = onOpenSettings,
                        testTag = "header_settings_button"
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            // Segmented Pill Tabs: Songs | Setlists
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(p.bgSecondary)
                    .border(1.dp, p.border, RoundedCornerShape(12.dp))
                    .padding(4.dp)
            ) {
                SegmentedTabButton(
                    label = "Songs",
                    selected = activeTab == MainTab.SONGS,
                    onClick = { onSelectTab(MainTab.SONGS) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("tab_songs")
                )
                SegmentedTabButton(
                    label = "Setlists",
                    selected = activeTab == MainTab.SETLISTS,
                    onClick = { onSelectTab(MainTab.SETLISTS) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("tab_setlists")
                )
            }
        }

        // Main Tab Content
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .navigationBarsPadding()
        ) {
            when (activeTab) {
                MainTab.SONGS -> SongsLibraryScreen(
                    viewModel = viewModel,
                    onOpenSong = onOpenSong
                )
                MainTab.SETLISTS -> SetlistsManagerScreen(
                    viewModel = viewModel,
                    onOpenSetlist = onOpenSetlist,
                    onPerformSetlist = onPerformSetlist
                )
            }
        }
    }
}

@Composable
private fun SegmentedTabButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val p = SongBinderTheme.palette
    val bg by animateColorAsState(
        targetValue = if (selected) p.bgTertiary else Color.Transparent,
        label = "tab_bg"
    )
    val textColor by animateColorAsState(
        targetValue = if (selected) p.textPrimary else p.textMuted,
        label = "tab_text"
    )
    Box(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(bg)
            .then(
                if (selected) Modifier.border(1.dp, p.border, RoundedCornerShape(9.dp))
                else Modifier
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = textColor,
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp
        )
    }
}
