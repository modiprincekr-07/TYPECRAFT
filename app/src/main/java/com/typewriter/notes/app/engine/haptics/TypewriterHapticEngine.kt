package com.typewriter.notes.app.engine.haptics

import android.content.Context
import android.os.Build
import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView

/**
 * Discrete tactile haptic feedback categories for the studio hardware.
 * Haptics fire strictly on committed user input events or discrete UI detents—never per animation frame.
 */
enum class TypewriterHapticEvent {
    KEY_CLICK,
    SPACE_THUMP,
    BACKSPACE_DETENT,
    CARRIAGE_RETURN_BELL,
    CONTROL_DETENT
}

/**
 * System-aware haptic controller honoring both the user's in-app preference toggle and
 * Android system haptic feedback settings.
 */
class TypewriterHapticEngine(
    private val view: View? = null,
    private val composeHaptic: HapticFeedback? = null,
    private val context: Context? = null,
    initialEnabled: Boolean = true
) {
    @Volatile
    var isEnabled: Boolean = initialEnabled

    fun trigger(event: TypewriterHapticEvent) {
        if (!isEnabled) return
        if (!isSystemHapticEnabled()) return

        val hostView = view
        if (hostView != null) {
            if (!hostView.isHapticFeedbackEnabled) return
            val constant = when (event) {
                TypewriterHapticEvent.KEY_CLICK -> HapticFeedbackConstants.KEYBOARD_TAP
                TypewriterHapticEvent.SPACE_THUMP -> HapticFeedbackConstants.KEYBOARD_TAP
                TypewriterHapticEvent.BACKSPACE_DETENT -> HapticFeedbackConstants.CLOCK_TICK
                TypewriterHapticEvent.CONTROL_DETENT -> HapticFeedbackConstants.CLOCK_TICK
                TypewriterHapticEvent.CARRIAGE_RETURN_BELL -> {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        HapticFeedbackConstants.CONFIRM
                    } else {
                        HapticFeedbackConstants.CONTEXT_CLICK
                    }
                }
            }
            // Deliberately avoid FLAG_IGNORE_GLOBAL_SETTING so system touch-feedback toggle is honored
            if (hostView.performHapticFeedback(constant)) return
        }

        // Compose HapticFeedback fallback when no host View is attached (e.g., tests/previews)
        val fallback = when (event) {
            TypewriterHapticEvent.CARRIAGE_RETURN_BELL -> HapticFeedbackType.LongPress
            else -> HapticFeedbackType.TextHandleMove
        }
        composeHaptic?.performHapticFeedback(fallback)
    }

    internal fun isSystemHapticEnabled(): Boolean {
        val ctx = context ?: return true
        return runCatching {
            Settings.System.getInt(
                ctx.contentResolver,
                Settings.System.HAPTIC_FEEDBACK_ENABLED,
                1
            ) == 1
        }.getOrDefault(true)
    }
}

@Composable
fun rememberTypewriterHapticEngine(enabled: Boolean): TypewriterHapticEngine {
    val view = LocalView.current
    val composeHaptic = LocalHapticFeedback.current
    val context = LocalContext.current
    return remember(view, composeHaptic, context) {
        TypewriterHapticEngine(
            view = view,
            composeHaptic = composeHaptic,
            context = context,
            initialEnabled = enabled
        )
    }.apply {
        isEnabled = enabled
    }
}
