package com.example.focusflow.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.focusflow.ui.components.FocusCard
import com.example.focusflow.ui.theme.FocusThemeOption
import com.example.focusflow.ui.theme.LocalFocusPalette
import com.example.focusflow.ui.theme.ThemeToneGroup

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val palette = LocalFocusPalette.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "Appearance",
                style = MaterialTheme.typography.labelLarge,
                color = palette.textSecondary
            )
            Text(
                text = "Settings",
                style = MaterialTheme.typography.headlineMedium,
                color = palette.textPrimary
            )
        }

        state.enabledSections.forEach { section ->
            when (section) {
                SettingsSectionType.BACKGROUND_COLOR -> {
                    BackgroundColorSection(
                        activeTheme = state.activeTheme,
                        onSelectTheme = viewModel::openThemePreview
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
    }

    val previewTheme = state.previewCandidateTheme
    if (previewTheme != null) {
        ThemePreviewDialog(
            candidateTheme = previewTheme,
            onCancel = viewModel::dismissThemePreview,
            onConfirm = viewModel::confirmThemePreview
        )
    }
}

@Composable
private fun BackgroundColorSection(
    activeTheme: FocusThemeOption,
    onSelectTheme: (FocusThemeOption) -> Unit
) {
    val palette = LocalFocusPalette.current

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = "Background Color",
                style = MaterialTheme.typography.titleMedium,
                color = palette.textPrimary
            )
            Text(
                text = "Choose a calm palette for your workspace. Tap a swatch to preview.",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary
            )
        }

        ThemeToneGroup.entries.forEach { group ->
            val options = FocusThemeOption.entries.filter { it.toneGroup == group }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = group.label,
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.textSecondary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    options.forEach { option ->
                        ThemeSwatchCard(
                            option = option,
                            isActive = activeTheme == option,
                            onClick = { onSelectTheme(option) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ThemeSwatchCard(
    option: FocusThemeOption,
    isActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalFocusPalette.current
    FocusCard(
        modifier = modifier,
        cornerRadius = 18.dp,
        containerColor = palette.cardSurfaceStrong,
        borderColor = if (isActive) palette.accent else palette.cardBorder,
        contentPadding = PaddingValues(14.dp),
        onClick = onClick
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                // Dual swatch preview (background + accent dot)
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(option.backgroundColor)
                        .border(1.dp, palette.cardBorder, RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.BottomEnd
                ) {
                    Box(
                        modifier = Modifier
                            .padding(5.dp)
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(option.accentColor)
                    )
                }

                if (isActive) {
                    Surface(
                        shape = CircleShape,
                        color = palette.accent,
                        border = BorderStroke(1.dp, palette.accent)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "Active theme",
                            tint = palette.onAccent,
                            modifier = Modifier
                                .padding(4.dp)
                                .size(14.dp)
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = option.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary
                )
                Text(
                    text = option.subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary
                )
            }
        }
    }
}
