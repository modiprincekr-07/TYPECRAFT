package com.typewriter.notes.app.data.local

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private val Context.editorControlsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "typecraft_editor_controls"
)

enum class EditorControlParam(
    val label: String,
    val min: Float,
    val max: Float,
    val defaultValue: Float
) {
    LIGHT(label = "Light", min = 0.0f, max = 1.0f, defaultValue = 0.78f),
    LOW(label = "Low", min = 0.0f, max = 1.0f, defaultValue = 0.58f),
    SPREAD(label = "Spread", min = 0.2f, max = 1.5f, defaultValue = 0.85f),
    FALL(label = "Fall", min = 0.2f, max = 2.0f, defaultValue = 1.00f),
    REACH(label = "Reach", min = 0.3f, max = 2.0f, defaultValue = 1.15f),
    SIZE(label = "Size", min = 0.6f, max = 1.6f, defaultValue = 1.00f);

    fun clamp(value: Float): Float = value.coerceIn(min, max)
}

@Immutable
data class EditorControlSettings(
    val light: Float = EditorControlParam.LIGHT.defaultValue,
    val low: Float = EditorControlParam.LOW.defaultValue,
    val spread: Float = EditorControlParam.SPREAD.defaultValue,
    val fall: Float = EditorControlParam.FALL.defaultValue,
    val reach: Float = EditorControlParam.REACH.defaultValue,
    val size: Float = EditorControlParam.SIZE.defaultValue,
    val isPanelExpanded: Boolean = true,
    val isTorchLightOnDark: Boolean = true,
    val isTorchLightOnPaper: Boolean = false
) {
    fun isTorchEnabledFor(isDark: Boolean): Boolean =
        if (isDark) isTorchLightOnDark else isTorchLightOnPaper

    fun withTorchEnabledFor(isDark: Boolean, enabled: Boolean): EditorControlSettings =
        if (isDark) copy(isTorchLightOnDark = enabled) else copy(isTorchLightOnPaper = enabled)

    fun valueFor(param: EditorControlParam): Float = when (param) {
        EditorControlParam.LIGHT -> light
        EditorControlParam.LOW -> low
        EditorControlParam.SPREAD -> spread
        EditorControlParam.FALL -> fall
        EditorControlParam.REACH -> reach
        EditorControlParam.SIZE -> size
    }

    fun withValue(param: EditorControlParam, rawValue: Float): EditorControlSettings {
        val clamped = param.clamp(rawValue)
        return when (param) {
            EditorControlParam.LIGHT -> copy(light = clamped)
            EditorControlParam.LOW -> copy(low = clamped)
            EditorControlParam.SPREAD -> copy(spread = clamped)
            EditorControlParam.FALL -> copy(fall = clamped)
            EditorControlParam.REACH -> copy(reach = clamped)
            EditorControlParam.SIZE -> copy(size = clamped)
        }
    }

    fun isDefault(param: EditorControlParam): Boolean =
        kotlin.math.abs(valueFor(param) - param.defaultValue) < 0.005f
}

/**
 * DataStore-backed persistence for the 6 mechanical spotlight/indicator studio controls.
 */
class EditorControlsDataStore(private val context: Context) {

    private object Keys {
        val LIGHT = floatPreferencesKey("control_light")
        val LOW = floatPreferencesKey("control_low")
        val SPREAD = floatPreferencesKey("control_spread")
        val FALL = floatPreferencesKey("control_fall")
        val REACH = floatPreferencesKey("control_reach")
        val SIZE = floatPreferencesKey("control_size")
        val PANEL_EXPANDED = booleanPreferencesKey("control_panel_expanded")
        val TORCH_LIGHT_DARK = booleanPreferencesKey("torch_light_dark")
        val TORCH_LIGHT_PAPER = booleanPreferencesKey("torch_light_paper")
    }

    val settingsFlow: Flow<EditorControlSettings> = context.editorControlsDataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            EditorControlSettings(
                light = EditorControlParam.LIGHT.clamp(
                    prefs[Keys.LIGHT] ?: EditorControlParam.LIGHT.defaultValue
                ),
                low = EditorControlParam.LOW.clamp(
                    prefs[Keys.LOW] ?: EditorControlParam.LOW.defaultValue
                ),
                spread = EditorControlParam.SPREAD.clamp(
                    prefs[Keys.SPREAD] ?: EditorControlParam.SPREAD.defaultValue
                ),
                fall = EditorControlParam.FALL.clamp(
                    prefs[Keys.FALL] ?: EditorControlParam.FALL.defaultValue
                ),
                reach = EditorControlParam.REACH.clamp(
                    prefs[Keys.REACH] ?: EditorControlParam.REACH.defaultValue
                ),
                size = EditorControlParam.SIZE.clamp(
                    prefs[Keys.SIZE] ?: EditorControlParam.SIZE.defaultValue
                ),
                isPanelExpanded = prefs[Keys.PANEL_EXPANDED] ?: true,
                isTorchLightOnDark = prefs[Keys.TORCH_LIGHT_DARK] ?: true,
                isTorchLightOnPaper = prefs[Keys.TORCH_LIGHT_PAPER] ?: false
            )
        }

    suspend fun saveTorchLightEnabled(isDark: Boolean, enabled: Boolean) {
        context.editorControlsDataStore.edit { prefs ->
            val key = if (isDark) Keys.TORCH_LIGHT_DARK else Keys.TORCH_LIGHT_PAPER
            prefs[key] = enabled
        }
    }

    suspend fun saveParameter(param: EditorControlParam, value: Float) {
        val clamped = param.clamp(value)
        context.editorControlsDataStore.edit { prefs ->
            prefs[keyFor(param)] = clamped
        }
    }

    suspend fun savePanelExpanded(expanded: Boolean) {
        context.editorControlsDataStore.edit { prefs ->
            prefs[Keys.PANEL_EXPANDED] = expanded
        }
    }

    suspend fun resetAllToDefaults() {
        context.editorControlsDataStore.edit { prefs ->
            EditorControlParam.entries.forEach { param ->
                prefs[keyFor(param)] = param.defaultValue
            }
        }
    }

    private fun keyFor(param: EditorControlParam): Preferences.Key<Float> = when (param) {
        EditorControlParam.LIGHT -> Keys.LIGHT
        EditorControlParam.LOW -> Keys.LOW
        EditorControlParam.SPREAD -> Keys.SPREAD
        EditorControlParam.FALL -> Keys.FALL
        EditorControlParam.REACH -> Keys.REACH
        EditorControlParam.SIZE -> Keys.SIZE
    }
}
