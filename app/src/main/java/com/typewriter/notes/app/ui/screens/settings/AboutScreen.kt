package com.typewriter.notes.app.ui.screens.settings

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import com.typewriter.notes.app.BuildConfig
import com.typewriter.notes.app.R
import com.typewriter.notes.app.ui.theme.TypecraftTheme
import com.typewriter.notes.app.update.GitHubReleaseInfo
import com.typewriter.notes.app.update.UpdateChecker
import com.typewriter.notes.app.update.UpdateDownloadOutcome
import com.typewriter.notes.app.update.UpdateStatus

/**
 * Dedicated About page accessible from [SettingsScreen].
 * Displays app identity, developer profile, Telegram & GitHub links, update checker, and other apps.
 */
@Composable
fun AboutScreen(
    updateStatus: UpdateStatus = UpdateStatus.Idle,
    onCheckForUpdates: () -> Unit = {},
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = TypecraftTheme.colors
    val typography = TypecraftTheme.typography
    val context = LocalContext.current
    val density = LocalDensity.current
    val iconPx = with(density) { 72.dp.roundToPx() }

    val appIconBitmap = remember(context, iconPx) {
        runCatching {
            ContextCompat.getDrawable(context, R.mipmap.ic_launcher)
                ?.toBitmap(width = iconPx, height = iconPx)
                ?.asImageBitmap()
        }.getOrNull()
    }

    var selectedReleaseForDialog by remember { mutableStateOf<GitHubReleaseInfo?>(null) }
    var downloadFeedback by remember { mutableStateOf<String?>(null) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(colors.backgroundPrimary, colors.backgroundSecondary)
                )
            )
            .safeDrawingPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val backInteraction = remember { MutableInteractionSource() }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.surfaceElevated)
                        .clickable(
                            interactionSource = backInteraction,
                            indication = null,
                            role = Role.Button,
                            onClick = onBack
                        )
                        .semantics { contentDescription = "Back to Settings" }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = null,
                        tint = colors.inkPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    BasicText(
                        text = "Settings",
                        style = typography.controlLabel.copy(color = colors.inkPrimary)
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                BasicText(
                    text = "TYPECRAFT STUDIO",
                    style = typography.controlLabel.copy(color = colors.inkSecondary)
                )
                BasicText(
                    text = "About",
                    style = typography.h1.copy(color = colors.inkPrimary)
                )
            }

            // App Identity Card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.surfaceElevated)
                    .padding(horizontal = 18.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (appIconBitmap != null) {
                    Image(
                        bitmap = appIconBitmap,
                        contentDescription = stringResource(R.string.app_name),
                        modifier = Modifier
                            .size(72.dp)
                            .clip(RoundedCornerShape(18.dp))
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(colors.controlSurface),
                        contentAlignment = Alignment.Center
                    ) {
                        BasicText(
                            text = "TN",
                            style = typography.h1.copy(color = colors.capsuleAccent)
                        )
                    }
                }

                BasicText(
                    text = stringResource(R.string.app_name),
                    style = typography.h2.copy(
                        color = colors.inkPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                )

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(colors.surfaceInset)
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    BasicText(
                        text = "v${BuildConfig.VERSION_NAME}",
                        style = typography.numericValue.copy(color = colors.capsuleAccent)
                    )
                }

                BasicText(
                    text = UpdateChecker.DEVELOPER_BIO,
                    style = typography.metadata.copy(color = colors.inkSecondary),
                    modifier = Modifier.padding(horizontal = 6.dp)
                )
            }

            // Developer Section
            IosSettingsSection(title = "DEVELOPER") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Image(
                        painter = painterResource(R.drawable.dev_avatar),
                        contentDescription = UpdateChecker.DEVELOPER_NAME,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .border(1.dp, colors.hairlineBorder, CircleShape)
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        BasicText(
                            text = UpdateChecker.DEVELOPER_NAME,
                            style = typography.h3.copy(
                                color = colors.inkPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                        )
                        BasicText(
                            text = UpdateChecker.DEVELOPER_HANDLE,
                            style = typography.metadata.copy(color = colors.capsuleAccent)
                        )
                        BasicText(
                            text = "Minimalist, privacy-first, open-source Android apps.",
                            style = typography.metadata.copy(color = colors.inkSecondary)
                        )
                    }
                }
                IosInsetDivider()
                IosNavigationRow(
                    title = "Contact on Telegram",
                    subtitle = UpdateChecker.TELEGRAM_URL,
                    onClick = {
                        UpdateChecker.openExternalUrl(context, UpdateChecker.TELEGRAM_URL)
                    }
                )
            }

            // Open Source Links Section
            IosSettingsSection(title = "OPEN SOURCE & LINKS") {
                IosNavigationRow(
                    title = "GitHub Repository",
                    subtitle = UpdateChecker.GITHUB_REPO_URL,
                    onClick = {
                        UpdateChecker.openExternalUrl(context, UpdateChecker.GITHUB_REPO_URL)
                    }
                )
                IosInsetDivider()
                IosNavigationRow(
                    title = "GitHub Releases",
                    subtitle = UpdateChecker.GITHUB_RELEASES_URL,
                    onClick = {
                        UpdateChecker.openExternalUrl(context, UpdateChecker.GITHUB_RELEASES_URL)
                    }
                )
            }

            // Updates Section
            IosSettingsSection(title = "SOFTWARE UPDATES") {
                val isChecking = updateStatus is UpdateStatus.Checking
                val interaction = remember { MutableInteractionSource() }
                val statusSubtitle = when (updateStatus) {
                    UpdateStatus.Idle -> "Check GitHub Releases for newer builds"
                    UpdateStatus.Checking -> "Checking GitHub Releases..."
                    is UpdateStatus.UpToDate -> "You're on the latest version"
                    is UpdateStatus.Available ->
                        "Update Available (v${updateStatus.release.normalizedVersion})"
                    is UpdateStatus.Error -> "Could not reach GitHub — tap to retry"
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(
                            interactionSource = interaction,
                            indication = null,
                            enabled = !isChecking,
                            role = Role.Button,
                            onClick = {
                                if (updateStatus is UpdateStatus.Available) {
                                    selectedReleaseForDialog = updateStatus.release
                                } else {
                                    onCheckForUpdates()
                                }
                            }
                        )
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        BasicText(
                            text = "Check for Updates",
                            style = typography.h3.copy(color = colors.inkPrimary)
                        )
                        BasicText(
                            text = statusSubtitle,
                            style = typography.metadata.copy(
                                color = when (updateStatus) {
                                    is UpdateStatus.Available -> colors.capsuleAccent
                                    is UpdateStatus.Error -> colors.dangerInk
                                    else -> colors.inkSecondary
                                }
                            )
                        )
                    }

                    if (isChecking) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = colors.capsuleAccent
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Check for Updates",
                            tint = colors.capsuleAccent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                if (updateStatus is UpdateStatus.Available) {
                    val release = updateStatus.release
                    IosInsetDivider()
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            BasicText(
                                text = "Update Available (v${release.normalizedVersion})",
                                style = typography.h3.copy(
                                    color = colors.capsuleAccent,
                                    fontWeight = FontWeight.SemiBold
                                )
                            )
                            val recheckInteraction = remember { MutableInteractionSource() }
                            BasicText(
                                text = "Recheck",
                                style = typography.controlLabel.copy(color = colors.inkSecondary),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable(
                                        interactionSource = recheckInteraction,
                                        indication = null,
                                        role = Role.Button,
                                        onClick = onCheckForUpdates
                                    )
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }

                        BasicText(
                            text = UpdateChecker.formatReleaseNotesSnippet(release.releaseNotes),
                            style = typography.metadata.copy(color = colors.inkSecondary)
                        )

                        if (downloadFeedback != null) {
                            BasicText(
                                text = downloadFeedback!!,
                                style = typography.metadata.copy(color = colors.capsuleAccent)
                            )
                        }

                        val downloadInteraction = remember { MutableInteractionSource() }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.controlSelectedSurface)
                                .clickable(
                                    interactionSource = downloadInteraction,
                                    indication = null,
                                    role = Role.Button,
                                    onClick = {
                                        downloadFeedback = when (
                                            val outcome = UpdateChecker.downloadAndInstallUpdate(context, release)
                                        ) {
                                            is UpdateDownloadOutcome.Enqueued ->
                                                "Downloading ${outcome.fileName} — check notification shade"
                                            is UpdateDownloadOutcome.OpenedExternally ->
                                                "Opening release download..."
                                            UpdateDownloadOutcome.Failed ->
                                                "Unable to start download"
                                        }
                                    }
                                )
                                .padding(horizontal = 14.dp, vertical = 11.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = null,
                                tint = colors.onSelectedControlSurface,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.size(8.dp))
                            BasicText(
                                text = "Download Update",
                                style = typography.controlLabel.copy(
                                    color = colors.onSelectedControlSurface,
                                    fontWeight = FontWeight.SemiBold
                                )
                            )
                        }
                    }
                }
            }

            // My Other Apps Section
            IosSettingsSection(title = "MY OTHER APPS") {
                IosNavigationRow(
                    title = "The Dialer",
                    subtitle = UpdateChecker.OTHER_APP_THE_DIALER_URL,
                    onClick = {
                        UpdateChecker.openExternalUrl(context, UpdateChecker.OTHER_APP_THE_DIALER_URL)
                    }
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
        }
    }

    val dialogRelease = selectedReleaseForDialog
    if (dialogRelease != null) {
        VintageUpdateDialog(
            release = dialogRelease,
            onDismiss = { selectedReleaseForDialog = null }
        )
    }
}

/**
 * Clean minimal update prompt dialog matching the studio visual tokens.
 */
@Composable
fun VintageUpdateDialog(
    release: GitHubReleaseInfo,
    onDismiss: () -> Unit
) {
    val colors = TypecraftTheme.colors
    val typography = TypecraftTheme.typography
    val context = LocalContext.current

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 460.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(colors.surfaceElevated)
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    BasicText(
                        text = "UPDATE AVAILABLE",
                        style = typography.controlLabel.copy(color = colors.capsuleAccent)
                    )
                    BasicText(
                        text = "Typewriter Notes v${release.normalizedVersion}",
                        style = typography.h2.copy(color = colors.inkPrimary)
                    )
                }
                val closeInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(colors.surfaceInset)
                        .clickable(
                            interactionSource = closeInteraction,
                            indication = null,
                            role = Role.Button,
                            onClick = onDismiss
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close",
                        tint = colors.inkSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.surfaceInset)
                    .padding(12.dp)
            ) {
                BasicText(
                    text = UpdateChecker.formatReleaseNotesSnippet(release.releaseNotes, maxChars = 600),
                    style = typography.metadata.copy(color = colors.inkSecondary)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val laterInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.controlSurface)
                        .clickable(
                            interactionSource = laterInteraction,
                            indication = null,
                            role = Role.Button,
                            onClick = onDismiss
                        )
                        .padding(vertical = 11.dp),
                    contentAlignment = Alignment.Center
                ) {
                    BasicText(
                        text = "Later",
                        style = typography.controlLabel.copy(color = colors.onControlSurface)
                    )
                }

                val downloadInteraction = remember { MutableInteractionSource() }
                Row(
                    modifier = Modifier
                        .weight(1.4f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.controlSelectedSurface)
                        .clickable(
                            interactionSource = downloadInteraction,
                            indication = null,
                            role = Role.Button,
                            onClick = {
                                UpdateChecker.downloadAndInstallUpdate(context, release)
                                onDismiss()
                            }
                        )
                        .padding(vertical = 11.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = null,
                        tint = colors.onSelectedControlSurface,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    BasicText(
                        text = "Download Update",
                        style = typography.controlLabel.copy(
                            color = colors.onSelectedControlSurface,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                }
            }
        }
    }
}
