package com.typecraft.app.ui.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.typecraft.app.ui.theme.TypecraftTheme
import com.typecraft.app.ui.theme.TypecraftThemeMode

/**
 * Page 3 (Swipe Right from Archive / Top Studio Gear Icon): Preferences & Studio Controls shell.
 * Full physics presets, reduced motion, font selection, and backup controls will be wired in Part 8.
 */
@Composable
fun SettingsScreen(
    themeMode: TypecraftThemeMode,
    onSelectTheme: (TypecraftThemeMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = TypecraftTheme.colors
    val typography = TypecraftTheme.typography

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        BasicText(
            text = "STUDIO // CALIBRATION",
            style = typography.metadata.copy(color = colors.inkSecondary)
        )
        BasicText(
            text = "Studio Controls",
            style = typography.title.copy(color = colors.inkPrimary)
        )
        BasicText(
            text = "Lighting theme, spring physics presets, reduced motion, typography, and backup.",
            style = typography.subtitle.copy(color = colors.inkSecondary)
        )

        Box(
            modifier = Modifier
                .fillMaxWidth(0.32f)
                .height(1.dp)
                .background(colors.hairlineBorder.copy(alpha = 0.7f))
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(colors.surfaceElevated.copy(alpha = 0.62f))
                .border(1.dp, colors.hairlineBorder.copy(alpha = 0.75f), RoundedCornerShape(12.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            BasicText(
                text = "APPEARANCE THEME",
                style = typography.controlLabel.copy(color = colors.capsuleAccent)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TypecraftThemeMode.entries.forEach { mode ->
                    val selected = mode == themeMode
                    val interaction = remember { MutableInteractionSource() }
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (selected) colors.railMetalBase else colors.surfaceInset.copy(alpha = 0.6f)
                            )
                            .border(
                                width = 1.dp,
                                color = if (selected) colors.capsuleAccent else colors.hairlineBorder,
                                shape = RoundedCornerShape(10.dp)
                            )
                            .clickable(
                                interactionSource = interaction,
                                indication = null,
                                role = Role.RadioButton,
                                onClick = { onSelectTheme(mode) }
                            )
                            .semantics {
                                contentDescription = "Select ${mode.displayName} theme"
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(
                                    if (selected) colors.capsuleAccent else colors.inkMuted.copy(alpha = 0.4f)
                                )
                        )
                        BasicText(
                            text = mode.displayName,
                            style = typography.h3.copy(
                                color = if (selected) colors.inkPrimary else colors.inkSecondary
                            )
                        )
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(colors.surfaceElevated.copy(alpha = 0.62f))
                .border(1.dp, colors.hairlineBorder.copy(alpha = 0.75f), RoundedCornerShape(12.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            BasicText(
                text = "MECHANICS · MOTION · BACKUP",
                style = typography.controlLabel.copy(color = colors.inkSecondary)
            )
            BasicText(
                text = "Spring presets, reduced-motion mode, font pairing, and JSON export controls dock here.",
                style = typography.body.copy(color = colors.inkSecondary)
            )
        }

        Spacer(modifier = Modifier.weight(1f))

        BasicText(
            text = "← SWIPE LEFT TO RETURN TO ARCHIVE",
            style = typography.controlLabel.copy(color = colors.inkMuted)
        )
    }
}
