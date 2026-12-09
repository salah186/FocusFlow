package com.example.focusflow.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.ui.graphics.vector.ImageVector

enum class AppTab(
    val route: String,
    val label: String,
    val icon: ImageVector
) {
    TASKS("tasks", "Tasks", Icons.Rounded.CheckCircleOutline),
    POMODORO("pomodoro", "Pomodoro", Icons.Rounded.Timer),
    STATS("stats", "Stats", Icons.Rounded.BarChart),
    SETTINGS("settings", "Settings", Icons.Rounded.Settings)
}
