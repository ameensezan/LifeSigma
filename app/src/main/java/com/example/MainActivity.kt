package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.feature.blackbelt.BlackBeltScreen
import com.example.feature.blackbelt.BlackBeltViewModel
import com.example.feature.home.HomeScreen
import com.example.feature.home.HomeViewModel
import com.example.feature.improve.ImproveScreen
import com.example.feature.improve.ImproveViewModel
import com.example.feature.insights.InsightsScreen
import com.example.feature.insights.InsightsViewModel
import com.example.feature.settings.SettingsScreen
import com.example.feature.track.TrackScreen
import com.example.feature.track.TrackViewModel
import com.example.ui.presentation.UiPresentation
import com.example.ui.theme.LifeSigmaTheme

enum class AppDestination(
    val title: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    HOME(UiPresentation.Navigation.HOME, Icons.Filled.Home, Icons.Outlined.Home, "nav_item_home"),
    GOALS(UiPresentation.Navigation.GOALS, Icons.Filled.Flag, Icons.Outlined.Flag, "nav_item_goals"),
    PROGRESS(UiPresentation.Navigation.PROGRESS, Icons.Filled.Timeline, Icons.Outlined.Timeline, "nav_item_progress"),
    INSIGHTS(UiPresentation.Navigation.INSIGHTS, Icons.Filled.BarChart, Icons.Outlined.BarChart, "nav_item_insights"),
    AASHAN(UiPresentation.Navigation.AASHAN, Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome, "nav_item_aashan"),
    SETTINGS(UiPresentation.Navigation.SETTINGS, Icons.Filled.Settings, Icons.Outlined.Settings, "nav_item_settings")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as LifeSigmaApplication
        val repository = app.repository

        setContent {
            LifeSigmaTheme {
                val homeViewModel = remember { HomeViewModel(repository) }
                val improveViewModel = remember { ImproveViewModel(repository) }
                val trackViewModel = remember { TrackViewModel(repository) }
                val insightsViewModel = remember { InsightsViewModel(repository) }
                val blackBeltViewModel = remember { BlackBeltViewModel(repository) }

                var currentDestination by remember { mutableStateOf(AppDestination.HOME) }
                var showAashanModal by remember { mutableStateOf(false) }

                Scaffold(
                    bottomBar = {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            tonalElevation = 0.dp,
                            modifier = Modifier.testTag("app_navigation_bar")
                        ) {
                            AppDestination.values().forEach { destination ->
                                val isSelected = currentDestination == destination
                                NavigationBarItem(
                                    selected = isSelected,
                                    onClick = {
                                        if (destination == AppDestination.AASHAN) {
                                            showAashanModal = true
                                        } else {
                                            currentDestination = destination
                                        }
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = if (isSelected) destination.selectedIcon else destination.unselectedIcon,
                                            contentDescription = destination.title
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = destination.title,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                            fontSize = 10.sp,
                                            maxLines = 1
                                        )
                                    },
                                    modifier = Modifier.testTag(destination.testTag)
                                )
                            }
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        when (currentDestination) {
                            AppDestination.HOME -> {
                                HomeScreen(
                                    viewModel = homeViewModel,
                                    onNavigateToImprove = { currentDestination = AppDestination.PROGRESS },
                                    onNavigateToTrack = { currentDestination = AppDestination.GOALS },
                                    onNavigateToInsights = { currentDestination = AppDestination.INSIGHTS },
                                    onOpenBlackBelt = { showAashanModal = true }
                                )
                            }
                            AppDestination.GOALS -> {
                                TrackScreen(
                                    viewModel = trackViewModel,
                                    onOpenBlackBelt = { showAashanModal = true }
                                )
                            }
                            AppDestination.PROGRESS -> {
                                ImproveScreen(
                                    viewModel = improveViewModel,
                                    onOpenBlackBelt = { showAashanModal = true }
                                )
                            }
                            AppDestination.INSIGHTS -> {
                                InsightsScreen(
                                    viewModel = insightsViewModel,
                                    onOpenBlackBelt = { showAashanModal = true }
                                )
                            }
                            AppDestination.AASHAN -> {
                                BlackBeltScreen(
                                    viewModel = blackBeltViewModel,
                                    onBack = { currentDestination = AppDestination.HOME }
                                )
                            }
                            AppDestination.SETTINGS -> {
                                SettingsScreen(
                                    viewModel = blackBeltViewModel,
                                    onOpenAashan = { showAashanModal = true }
                                )
                            }
                        }

                        // Aashan AI Companion Full Modal Overlay
                        AnimatedVisibility(
                            visible = showAashanModal,
                            enter = slideInVertically(initialOffsetY = { it }),
                            exit = slideOutVertically(targetOffsetY = { it })
                        ) {
                            BlackBeltScreen(
                                viewModel = blackBeltViewModel,
                                onBack = { showAashanModal = false }
                            )
                        }
                    }
                }
            }
        }
    }
}
