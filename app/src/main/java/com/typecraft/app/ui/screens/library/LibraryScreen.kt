package com.typecraft.app.ui.screens.library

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
 * Page 2 (Swipe Right from Editor): Notes Archive, Search, Categories, and Labels shell.
 * Full Room-backed search, filtering, and note management will be wired in Part 6.
 */
@Composable
fun LibraryScreen(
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
            text = "LIBRARY // INDEX CABINET",
            style = typography.metadata.copy(color = colors.inkSecondary)
        )
        BasicText(
            text = "Notes Archive",
            style = typography.title.copy(color = colors.inkPrimary)
        )
        BasicText(
            text = "Indexed drafts, categories, labels, and instant full-text lookup.",
            style = typography.subtitle.copy(color = colors.inkSecondary)
        )

        Box(
            modifier = Modifier
                .fillMaxWidth(0.32f)
                .height(1.dp)
                .background(colors.hairlineBorder.copy(alpha = 0.7f))
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            listOf("ALL", "DRAFTS", "LABELS").forEach { tab ->
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(colors.railMetalBase.copy(alpha = 0.75f))
                        .border(1.dp, colors.hairlineBorder, RoundedCornerShape(999.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    BasicText(
                        text = tab,
                        style = typography.controlLabel.copy(color = colors.inkSecondary)
                    )
                }
            }
        }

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
                    text = "ARCHIVED SHEETS",
                    style = typography.controlLabel.copy(color = colors.capsuleAccent)
                )
                BasicText(
                    text = "00",
                    style = typography.numericValue.copy(color = colors.inkSecondary)
                )
            }
            BasicText(
                text = "Your filed notes, tags, and search index will appear here.",
                style = typography.body.copy(color = colors.inkSecondary)
            )
        }

        Spacer(modifier = Modifier.weight(1f))

        BasicText(
            text = "← SWIPE LEFT FOR TYPEWRITER  ·  RIGHT FOR STUDIO",
            style = typography.controlLabel.copy(color = colors.inkMuted)
        )
    }
}
