package com.example.focusflow

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.focusflow.data.local.UserPreferences
import com.example.focusflow.ui.navigation.FocusFlowAppShell
import com.example.focusflow.ui.theme.FocusFlowTheme
import com.example.focusflow.ui.theme.FocusThemeOption

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            ),
            navigationBarStyle = SystemBarStyle.light(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            )
        )

        val container = (application as FocusFlowApplication).container

        setContent {
            val prefs by container.repository.userPreferences
                .collectAsStateWithLifecycle(initialValue = UserPreferences())
            val activeTheme = FocusThemeOption.fromKey(prefs.selectedThemeKey)

            FocusFlowTheme(themeOption = activeTheme) {
                FocusFlowAppShell(container = container)
            }
        }
    }
}
