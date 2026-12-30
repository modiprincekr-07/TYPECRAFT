package com.typewriter.notes.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.typewriter.notes.app.ui.theme.TypecraftTheme
import com.typewriter.notes.app.ui.theme.TypecraftThemeMode

enum class TypecraftPage(
    val index: Int,
    val indicatorLabel: String
) {
    PINNED(index = 0, indicatorLabel = "PINNED"),
    TYPE(index = 1, indicatorLabel = "TYPE"),
    ARCHIVE(index = 2, indicatorLabel = "ARCHIVE"),
    SETTINGS(index = 3, indicatorLabel = "STUDIO");

    companion object {
        val primaryPages: List<TypecraftPage> = listOf(PINNED, TYPE, ARCHIVE)
    }
}

/**
 * Minimal, borderless vintage page indicator bar (`PINNED  •  TYPE  •  ARCHIVE`) paired with
 * a compact theme toggle and Studio Settings trigger.
 */
@Composable
fun VintagePageIndicatorBar(
    currentPage: Int,
    themeMode: TypecraftThemeMode,
    onSelectPage: (TypecraftPage) -> Unit,
    onToggleTheme: () -> Unit,
    isMinimal: Boolean = false,
    modifier: Modifier = Modifier
) {
    val colors = TypecraftTheme.colors
    val typography = TypecraftTheme.typography

    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(if (isMinimal) Modifier.alpha(0.74f) else Modifier)
            .padding(horizontal = 20.dp, vertical = if (isMinimal) 4.dp else 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TypecraftPage.primaryPages.forEachIndexed { idx, page ->
                if (idx > 0) {
                    BasicText(
                        text = "•",
                        style = typography.controlLabel.copy(color = colors.inkMuted)
                    )
                }

                val isSelected = currentPage == page.index
                val labelColor by animateColorAsState(
                    targetValue = if (isSelected) colors.capsuleAccent else colors.inkSecondary,
                    animationSpec = tween(durationMillis = 220),
                    label = "pageIndicatorColor"
                )
                val interaction = remember(page) { MutableInteractionSource() }

                BasicText(
                    text = page.indicatorLabel,
                    style = typography.controlLabel.copy(color = labelColor),
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(
                            interactionSource = interaction,
                            indication = null,
                            role = Role.Tab,
                            onClick = { onSelectPage(page) }
                        )
                        .semantics {
                            contentDescription = "Navigate to ${page.indicatorLabel}"
                        }
                        .padding(horizontal = 6.dp, vertical = 8.dp)
                )
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val themeInteraction = remember { MutableInteractionSource() }
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(colors.controlSurface)
                    .clickable(
                        interactionSource = themeInteraction,
                        indication = null,
                        role = Role.Switch,
                        onClick = onToggleTheme
                    )
                    .semantics {
                        contentDescription = "Switch theme from ${themeMode.displayName}"
                    }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(colors.capsuleAccent)
                )
                BasicText(
                    text = if (themeMode == TypecraftThemeMode.CINEMATIC_DARK) "DARK" else "PAPER",
                    style = typography.controlLabel.copy(color = colors.onControlSurface)
                )
            }

            val isSettingsActive = currentPage == TypecraftPage.SETTINGS.index
            val settingsInteraction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(
                        if (isSettingsActive) colors.controlSelectedSurface else colors.controlSurface
                    )
                    .clickable(
                        interactionSource = settingsInteraction,
                        indication = null,
                        role = Role.Button,
                        onClick = {
                            val target = if (isSettingsActive) TypecraftPage.TYPE else TypecraftPage.SETTINGS
                            onSelectPage(target)
                        }
                    )
                    .semantics {
                        contentDescription = if (isSettingsActive) {
                            "Return to typewriter"
                        } else {
                            "Open studio settings"
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = null,
                    tint = if (isSettingsActive) colors.onSelectedControlSurface else colors.onControlSurface,
                    modifier = Modifier.size(13.dp)
                )
            }
        }
    }
}
