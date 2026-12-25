package com.typecraft.app.ui.screens.vault

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.typecraft.app.ui.theme.TypecraftTheme

/**
 * Page 0 (Swipe Left from Editor): Pinned Notification Vault shell.
 * Notification pinning, live sync, and boot persistence will be wired in Part 7.
 */
@Composable
fun PinnedVaultScreen(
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
            text = "VAULT // STATUS TRAY",
            style = typography.metadata.copy(color = colors.inkSecondary)
        )
        BasicText(
            text = "Pinned Vault",
            style = typography.title.copy(color = colors.inkPrimary)
        )
        BasicText(
            text = "Persistent system-tray dispatches and instant-edit reminders.",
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
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                BasicText(
                    text = "ACTIVE PINS",
                    style = typography.controlLabel.copy(color = colors.capsuleAccent)
                )
                BasicText(
                    text = "00",
                    style = typography.numericValue.copy(color = colors.inkSecondary)
                )
            }
            BasicText(
                text = "No notes are currently pinned to the notification tray.",
                style = typography.body.copy(color = colors.inkSecondary)
            )
        }

        Spacer(modifier = Modifier.weight(1f))

        BasicText(
            text = "SWIPE RIGHT TO RETURN TO TYPEWRITER →",
            style = typography.controlLabel.copy(color = colors.inkMuted)
        )
    }
}
