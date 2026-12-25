package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.ui.SongBinderViewModel
import com.example.ui.screens.MainShellScreen
import com.example.ui.screens.MainTab
import com.example.ui.screens.PerformanceModeScreen
import com.example.ui.screens.SetlistDetailScreen
import com.example.ui.screens.SettingsDialog
import com.example.ui.screens.SignInScreen
import com.example.ui.screens.SongEditorScreen
import com.example.ui.theme.SongBinderTheme
import kotlinx.coroutines.delay
import kotlinx.serialization.Serializable

@Serializable
data object MainRoute

@Serializable
data object SignInRoute

@Serializable
data class SetlistDetailRoute(val id: String)

@Serializable
data class SongEditorRoute(val id: String)

@Serializable
data class PerformanceRoute(val mode: String, val id: String)

class MainActivity : ComponentActivity() {

    private val viewModel: SongBinderViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
            val accent by viewModel.accent.collectAsStateWithLifecycle()
            val toast by viewModel.toast.collectAsStateWithLifecycle()

            SongBinderTheme(themeMode = themeMode, accent = accent) {
                val navController = rememberNavController()
                var activeTab by rememberSaveable { mutableStateOf(MainTab.SONGS) }
                var showSettings by rememberSaveable { mutableStateOf(false) }
                val p = SongBinderTheme.palette

                LaunchedEffect(toast) {
                    if (toast != null) {
                        delay(2800L)
                        viewModel.clearToast()
                    }
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    NavHost(
                        navController = navController,
                        startDestination = MainRoute
                    ) {
                        composable<MainRoute> {
                            MainShellScreen(
                                viewModel = viewModel,
                                activeTab = activeTab,
                                onSelectTab = { activeTab = it },
                                onOpenSettings = { showSettings = true },
                                onOpenSignIn = { navController.navigate(SignInRoute) },
                                onOpenSong = { songId -> navController.navigate(SongEditorRoute(songId)) },
                                onOpenSetlist = { setlistId -> navController.navigate(SetlistDetailRoute(setlistId)) },
                                onPerformSetlist = { setlistId ->
                                    navController.navigate(PerformanceRoute(mode = "setlist", id = setlistId))
                                }
                            )
                        }

                        composable<SignInRoute> {
                            SignInScreen(
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable<SetlistDetailRoute> { entry ->
                            val route = entry.toRoute<SetlistDetailRoute>()
                            SetlistDetailScreen(
                                setlistId = route.id,
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() },
                                onPerformSetlist = { setlistId ->
                                    navController.navigate(PerformanceRoute(mode = "setlist", id = setlistId))
                                },
                                onPerformSong = { songId ->
                                    navController.navigate(PerformanceRoute(mode = "song", id = songId))
                                }
                            )
                        }

                        composable<SongEditorRoute> { entry ->
                            val route = entry.toRoute<SongEditorRoute>()
                            SongEditorScreen(
                                songId = route.id,
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() },
                                onPerformSong = { songId ->
                                    navController.navigate(PerformanceRoute(mode = "song", id = songId))
                                }
                            )
                        }

                        composable<PerformanceRoute> { entry ->
                            val route = entry.toRoute<PerformanceRoute>()
                            PerformanceModeScreen(
                                mode = route.mode,
                                id = route.id,
                                viewModel = viewModel,
                                onExit = { navController.popBackStack() }
                            )
                        }
                    }

                    if (showSettings) {
                        SettingsDialog(
                            viewModel = viewModel,
                            onOpenSignIn = { navController.navigate(SignInRoute) },
                            onDismiss = { showSettings = false }
                        )
                    }

                    // Toast overlay
                    AnimatedVisibility(
                        visible = toast != null,
                        enter = fadeIn() + slideInVertically(initialOffsetY = { it / 2 }),
                        exit = fadeOut() + slideOutVertically(targetOffsetY = { it / 2 }),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(horizontal = 20.dp, vertical = 24.dp)
                    ) {
                        toast?.let { event ->
                            Surface(
                                color = if (event.isError) p.danger else p.bgTertiary,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (event.isError) p.danger else p.accent.copy(alpha = 0.45f)
                                ),
                                shadowElevation = 10.dp
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                                ) {
                                    Icon(
                                        imageVector = if (event.isError) Icons.Filled.ErrorOutline else Icons.Filled.CheckCircle,
                                        contentDescription = null,
                                        tint = if (event.isError) androidx.compose.ui.graphics.Color.White else p.accent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = event.message,
                                        color = if (event.isError) androidx.compose.ui.graphics.Color.White else p.textPrimary,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 13.sp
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
