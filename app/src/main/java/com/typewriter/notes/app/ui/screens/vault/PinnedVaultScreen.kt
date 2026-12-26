package com.typewriter.notes.app.ui.screens.vault

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.typewriter.notes.app.data.local.NoteWithRelations
import com.typewriter.notes.app.data.repository.NotesRepository
import com.typewriter.notes.app.notifications.PinnedNoteNotificationManager
import com.typewriter.notes.app.ui.theme.TypecraftTheme
import java.util.Locale
import kotlinx.coroutines.launch

/**
 * Page 0 (Swipe Left from Editor): Borderless Pinned Notification Vault managing active
 * status-tray notes, Android 13+ notification permissions, and 1-tap Restore All Pinned.
 */
@Composable
fun PinnedVaultScreen(
    notesRepository: NotesRepository? = null,
    onOpenNote: (Long) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = TypecraftTheme.colors
    val typography = TypecraftTheme.typography
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    val pinnedNotes by (
        notesRepository?.notificationPinnedNotes?.collectAsStateWithLifecycle(initialValue = emptyList())
            ?: remember { mutableStateOf(emptyList()) }
        )

    var hasPermission by remember {
        mutableStateOf(PinnedNoteNotificationManager.hasNotificationPermission(context))
    }
    var statusNotice by remember { mutableStateOf<String?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasPermission = granted || PinnedNoteNotificationManager.hasNotificationPermission(context)
        if (hasPermission && notesRepository != null) {
            scope.launch {
                val restored = notesRepository.restoreAllPinnedNotifications(allowForegroundStart = true)
                statusNotice = if (restored > 0) "RESTORED $restored PINNED" else "NOTIFICATIONS READY"
            }
        } else if (!hasPermission) {
            statusNotice = "PERMISSION DENIED BY SYSTEM"
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasPermission = PinnedNoteNotificationManager.hasNotificationPermission(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                BasicText(
                    text = String.format(Locale.US, "VAULT // %02d PINNED", pinnedNotes.size),
                    style = typography.metadata.copy(color = colors.inkSecondary)
                )
                BasicText(
                    text = "Pinned Vault",
                    style = typography.h1.copy(color = colors.inkPrimary)
                )
            }

            // 1-Tap "Restore All Pinned" button with light-on-dark contrast
            val restoreEnabled = pinnedNotes.isNotEmpty()
            val restoreInteraction = remember { MutableInteractionSource() }
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(9.dp))
                    .background(if (restoreEnabled) colors.controlSelectedSurface else colors.controlSurface)
                    .clickable(
                        interactionSource = restoreInteraction,
                        indication = null,
                        enabled = restoreEnabled,
                        role = Role.Button,
                        onClick = {
                            if (!hasPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else if (notesRepository != null) {
                                scope.launch {
                                    val count = notesRepository.restoreAllPinnedNotifications(
                                        allowForegroundStart = true
                                    )
                                    statusNotice = "RESTORED $count PINNED"
                                }
                            }
                        }
                    )
                    .padding(horizontal = 11.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = null,
                    tint = if (restoreEnabled) colors.onSelectedControlSurface else colors.inkMuted,
                    modifier = Modifier.size(14.dp)
                )
                BasicText(
                    text = "RESTORE ALL",
                    style = typography.controlLabel.copy(
                        color = if (restoreEnabled) colors.onSelectedControlSurface else colors.inkMuted
                    )
                )
            }
        }

        if (!hasPermission) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.surfaceElevated)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BasicText(
                    text = "NOTIFICATION PERMISSION REQUIRED",
                    style = typography.controlLabel.copy(color = colors.capsuleAccent)
                )
                BasicText(
                    text = "Android 13+ requires notification permission to keep pinned typewriter notes anchored in your status tray.",
                    style = typography.body.copy(color = colors.inkPrimary)
                )
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val grantInteraction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(colors.controlSelectedSurface)
                            .clickable(
                                interactionSource = grantInteraction,
                                indication = null,
                                role = Role.Button,
                                onClick = {
                                    permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            )
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                    ) {
                        BasicText(
                            text = "ENABLE NOTIFICATIONS",
                            style = typography.controlLabel.copy(color = colors.onSelectedControlSurface)
                        )
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(colors.surfaceElevated.copy(alpha = 0.72f))
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            BasicText(
                text = "OS force-stop or strict battery rules can clear status-tray notifications. Use Restore All anytime to re-post active dispatches.",
                style = typography.metadata.copy(color = colors.inkSecondary)
            )
            if (statusNotice != null) {
                BasicText(
                    text = statusNotice!!,
                    style = typography.controlLabel.copy(color = colors.capsuleAccent)
                )
            }
        }

        if (pinnedNotes.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.surfaceElevated.copy(alpha = 0.65f))
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BasicText(
                        text = "00 ACTIVE NOTIFICATIONS",
                        style = typography.controlLabel.copy(color = colors.capsuleAccent)
                    )
                    BasicText(
                        text = "Pin any note from the Editor (PIN·TRAY) or Archive (⋯ → Pin to Notification) to keep it anchored in Android's status shade.",
                        style = typography.body.copy(color = colors.inkSecondary)
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(pinnedNotes, key = { it.note.id }) { item ->
                    PinnedVaultCard(
                        item = item,
                        hasPermission = hasPermission,
                        onOpen = { onOpenNote(item.note.id) },
                        onUnpin = {
                            if (notesRepository != null) {
                                scope.launch {
                                    notesRepository.unpinNotification(item.note.id)
                                }
                            }
                        }
                    )
                }
            }
        }

        BasicText(
            text = "SWIPE RIGHT TO RETURN TO TYPEWRITER →",
            style = typography.controlLabel.copy(color = colors.inkMuted)
        )
    }
}

@Composable
private fun PinnedVaultCard(
    item: NoteWithRelations,
    hasPermission: Boolean,
    onOpen: () -> Unit,
    onUnpin: () -> Unit
) {
    val colors = TypecraftTheme.colors
    val typography = TypecraftTheme.typography
    val note = item.note
    val preview = note.notificationPreview.ifBlank { note.contentPlain }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = if (colors.isDark) 6.dp else 3.dp,
                shape = RoundedCornerShape(13.dp),
                ambientColor = colors.paperSheetEdgeShadow,
                spotColor = colors.paperSheetEdgeShadow
            )
            .clip(RoundedCornerShape(13.dp))
            .background(colors.surfaceElevated)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(if (hasPermission) colors.capsuleAccent else colors.inkMuted)
                )
                Icon(
                    imageVector = Icons.Rounded.NotificationsActive,
                    contentDescription = null,
                    tint = if (hasPermission) colors.capsuleAccent else colors.inkSecondary,
                    modifier = Modifier.size(13.dp)
                )
                BasicText(
                    text = if (hasPermission) "LIVE IN TRAY" else "AWAITING PERMISSION",
                    style = typography.controlLabel.copy(
                        color = if (hasPermission) colors.capsuleAccent else colors.inkSecondary
                    )
                )
            }

            BasicText(
                text = "ID #${note.id}",
                style = typography.numericValue.copy(color = colors.inkMuted)
            )
        }

        BasicText(
            text = note.title.ifBlank { "Untitled Note" },
            style = typography.h2.copy(color = colors.inkPrimary),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        if (preview.isNotBlank()) {
            BasicText(
                text = preview,
                style = typography.body.copy(color = colors.inkSecondary),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.height(2.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val openInteraction = remember { MutableInteractionSource() }
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(colors.controlSelectedSurface)
                    .clickable(
                        interactionSource = openInteraction,
                        indication = null,
                        role = Role.Button,
                        onClick = onOpen
                    )
                    .padding(horizontal = 10.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                    contentDescription = null,
                    tint = colors.onSelectedControlSurface,
                    modifier = Modifier.size(14.dp)
                )
                Box(modifier = Modifier.size(6.dp))
                BasicText(
                    text = "OPEN IN EDITOR",
                    style = typography.controlLabel.copy(color = colors.onSelectedControlSurface)
                )
            }

            val unpinInteraction = remember { MutableInteractionSource() }
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(colors.controlSurface)
                    .clickable(
                        interactionSource = unpinInteraction,
                        indication = null,
                        role = Role.Button,
                        onClick = onUnpin
                    )
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.NotificationsOff,
                    contentDescription = null,
                    tint = colors.dangerInk,
                    modifier = Modifier.size(14.dp)
                )
                Box(modifier = Modifier.size(5.dp))
                BasicText(
                    text = "UNPIN",
                    style = typography.controlLabel.copy(color = colors.dangerInk)
                )
            }
        }
    }
}
