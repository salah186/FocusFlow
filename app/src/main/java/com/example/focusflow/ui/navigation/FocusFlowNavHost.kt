package com.example.focusflow.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.focusflow.AppContainer
import com.example.focusflow.ui.pomodoro.PomodoroScreen
import com.example.focusflow.ui.pomodoro.PomodoroViewModel
import com.example.focusflow.ui.settings.SettingsScreen
import com.example.focusflow.ui.settings.SettingsViewModel
import com.example.focusflow.ui.stats.StatsScreen
import com.example.focusflow.ui.stats.StatsViewModel
import com.example.focusflow.ui.tasks.TasksScreen
import com.example.focusflow.ui.tasks.TasksViewModel
import com.example.focusflow.ui.theme.LocalFocusPalette
import kotlinx.coroutines.launch

@Composable
fun FocusFlowAppShell(
    container: AppContainer,
    modifier: Modifier = Modifier
) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: AppTab.TASKS.route
    val palette = LocalFocusPalette.current
    val scope = rememberCoroutineScope()

    val tasksViewModel: TasksViewModel = viewModel(
        factory = TasksViewModel.factory(container.repository)
    )
    val pomodoroViewModel: PomodoroViewModel = viewModel(
        factory = PomodoroViewModel.factory(container.repository, container.timerCoordinator)
    )
    val statsViewModel: StatsViewModel = viewModel(
        factory = StatsViewModel.factory(container.repository)
    )
    val settingsViewModel: SettingsViewModel = viewModel(
        factory = SettingsViewModel.factory(container.repository)
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.background)
    ) {
        Scaffold(
            containerColor = Color.Transparent,
            bottomBar = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalDivider(color = palette.cardBorder, thickness = 1.dp)
                    NavigationBar(
                        containerColor = palette.cardSurfaceStrong,
                        tonalElevation = 0.dp
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(tab.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = tab.icon,
                                        contentDescription = tab.label,
                                        modifier = Modifier.clip(RoundedCornerShape(12.dp))
                                    )
                                },
                                label = {
                                    Text(
                                        text = tab.label,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = palette.textPrimary,
                                    selectedTextColor = palette.textPrimary,
                                    indicatorColor = palette.accentSoft,
                                    unselectedIconColor = palette.textSecondary,
                                    unselectedTextColor = palette.textSecondary
                                )
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            NavHost(
                navController = navController,
                startDestination = AppTab.TASKS.route,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                composable(AppTab.TASKS.route) {
                    TasksScreen(
                        viewModel = tasksViewModel,
                        onPlayTaskInPomodoro = { taskId ->
                            scope.launch {
                                val task = container.repository.getTaskWithDetails(taskId)
                                container.timerCoordinator.linkTaskAndOpenFocus(
                                    taskId = taskId,
                                    categoryId = task?.task?.categoryId
                                )
                                navController.navigate(AppTab.POMODORO.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        }
                    )
                }

                composable(AppTab.POMODORO.route) {
                    PomodoroScreen(viewModel = pomodoroViewModel)
                }

                composable(AppTab.STATS.route) {
                    StatsScreen(viewModel = statsViewModel)
                }

                composable(AppTab.SETTINGS.route) {
                    SettingsScreen(viewModel = settingsViewModel)
                }
            }
        }
    }
}
