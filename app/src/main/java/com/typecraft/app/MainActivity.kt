package com.typecraft.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.typecraft.app.ui.components.TypecraftAtmosphereSurface
import com.typecraft.app.ui.theme.TypecraftTheme
import com.typecraft.app.ui.theme.TypecraftThemeMode

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        val app = application as TypecraftApplication
        val themeManager = app.themeManager

        setContent {
            val themeMode by themeManager.themeMode.collectAsStateWithLifecycle()
            val isInitialized by themeManager.isInitialized.collectAsStateWithLifecycle()

            if (isInitialized) {
                TypecraftTheme(themeMode = themeMode) {
                    Part1DesignSystemHost(
                        themeMode = themeMode,
                        onToggleTheme = themeManager::toggleTheme
                    )
                }
            }
        }
    }
}

/**
 * Part 1 launch verification surface for inspecting the dual theme palette,
 * procedural paper grain, tungsten spotlight atmosphere, and typography hierarchy.
 */
@Composable
private fun Part1DesignSystemHost(
    themeMode: TypecraftThemeMode,
    onToggleTheme: () -> Unit
) {
    val colors = TypecraftTheme.colors
    val typography = TypecraftTheme.typography

    TypecraftAtmosphereSurface {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    BasicText(
                        text = "TYPECRAFT // PART 1",
                        style = typography.metadata.copy(color = colors.inkSecondary)
                    )
                    BasicText(
                        text = themeMode.displayName.uppercase(),
                        style = typography.controlLabel.copy(color = colors.capsuleAccent)
                    )
                }

                ThemeSwitchPill(
                    themeMode = themeMode,
                    onClick = onToggleTheme
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(colors.hairlineBorder)
            )

            BasicText(
                text = "Mechanical Studio Ink",
                style = typography.title.copy(color = colors.inkPrimary)
            )
            BasicText(
                text = "Precision tungsten illumination and tactile aged paper calibration.",
                style = typography.subtitle.copy(color = colors.inkSecondary)
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.surfaceElevated.copy(alpha = 0.72f))
                    .border(1.dp, colors.hairlineBorder, RoundedCornerShape(12.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                BasicText(
                    text = "H1 · CARRIAGE ASSEMBLY",
                    style = typography.h1.copy(color = colors.inkPrimary)
                )
                BasicText(
                    text = "H2 · ESCAPEMENT SPRING",
                    style = typography.h2.copy(color = colors.inkPrimary)
                )
                BasicText(
                    text = "H3 · RIBBON TENSION",
                    style = typography.h3.copy(color = colors.inkSecondary)
                )
                BasicText(
                    text = "Body · Every keystroke drives physical carriage travel, tungsten bloom, and crisp typewriter ink onto cotton paper.",
                    style = typography.body.copy(color = colors.inkPrimary)
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.railMetalBase)
                    .border(1.dp, colors.railMetalHighlight, RoundedCornerShape(10.dp))
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                MetricReadout(label = "LIGHT", value = "0.78")
                MetricReadout(label = "BOUNCE", value = "0.42")
                MetricReadout(label = "GRAVITY", value = "9.81")
                MetricReadout(label = "SPARK", value = "128")
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun ThemeSwitchPill(
    themeMode: TypecraftThemeMode,
    onClick: () -> Unit
) {
    val colors = TypecraftTheme.colors
    val typography = TypecraftTheme.typography
    val interactionSource = remember { MutableInteractionSource() }

    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(colors.railMetalBase)
            .border(1.dp, colors.railMetalHighlight, RoundedCornerShape(999.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Switch,
                onClick = onClick
            )
            .semantics {
                contentDescription = "Switch theme from ${themeMode.displayName}"
            }
            .padding(horizontal = 14.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(colors.capsuleAccent)
        )
        BasicText(
            text = if (themeMode == TypecraftThemeMode.CINEMATIC_DARK) "PAPER" else "DARK",
            style = typography.controlLabel.copy(color = colors.inkPrimary)
        )
    }
}

@Composable
private fun MetricReadout(
    label: String,
    value: String
) {
    val colors = TypecraftTheme.colors
    val typography = TypecraftTheme.typography

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        BasicText(
            text = label,
            style = typography.controlLabel.copy(color = colors.inkSecondary)
        )
        BasicText(
            text = value,
            style = typography.numericValue.copy(color = colors.capsuleAccent)
        )
    }
}
