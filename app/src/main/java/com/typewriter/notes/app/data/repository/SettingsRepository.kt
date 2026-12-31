package com.typewriter.notes.app.data.repository

import com.typewriter.notes.app.data.local.EditorControlSettings
import com.typewriter.notes.app.data.local.EditorControlsDataStore
import com.typewriter.notes.app.data.local.PhysicsFeelPreset
import com.typewriter.notes.app.data.local.StudioPreferences
import com.typewriter.notes.app.data.local.StudioSettingsDataStore
import com.typewriter.notes.app.data.local.TypecraftFontVariant
import com.typewriter.notes.app.ui.theme.ThemeManager
import com.typewriter.notes.app.ui.theme.TypecraftThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * Unified repository coordinating theme mode, typography scaling, physics presets,
 * accessibility toggles, and spotlight slider calibration.
 */
class SettingsRepository(
    private val themeManager: ThemeManager,
    private val studioSettingsDataStore: StudioSettingsDataStore,
    private val editorControlsDataStore: EditorControlsDataStore
) {
    val themeMode: StateFlow<TypecraftThemeMode> = themeManager.themeMode
    val studioPreferences: Flow<StudioPreferences> = studioSettingsDataStore.preferencesFlow
    val minimalMode: Flow<Boolean> = studioPreferences.map { it.minimalMode }.distinctUntilChanged()
    val editorControls: Flow<EditorControlSettings> = editorControlsDataStore.settingsFlow

    fun setThemeMode(mode: TypecraftThemeMode) = themeManager.setTheme(mode)
    fun toggleThemeMode() = themeManager.toggleTheme()

    suspend fun setFontVariant(variant: TypecraftFontVariant) =
        studioSettingsDataStore.setFontVariant(variant)

    suspend fun setFontScale(scale: Float) =
        studioSettingsDataStore.setFontScale(scale)

    suspend fun setPaperStyleId(styleId: String?) =
        studioSettingsDataStore.setPaperStyleId(styleId)

    suspend fun setFontPresetId(presetId: String) =
        studioSettingsDataStore.setFontPresetId(presetId)

    suspend fun setInkColorId(inkId: String?) =
        studioSettingsDataStore.setInkColorId(inkId)

    suspend fun setFontSizeSp(sizeSp: Float) =
        studioSettingsDataStore.setFontSizeSp(sizeSp)

    suspend fun setLetterSpacingSp(spacingSp: Float) =
        studioSettingsDataStore.setLetterSpacingSp(spacingSp)

    suspend fun setLineHeightMultiplier(multiplier: Float) =
        studioSettingsDataStore.setLineHeightMultiplier(multiplier)

    suspend fun setGardenModeId(modeId: String?) =
        studioSettingsDataStore.setGardenModeId(modeId)

    suspend fun setDefaultCategoryId(categoryId: Long?) =
        studioSettingsDataStore.setDefaultCategoryId(categoryId)

    suspend fun setHapticsEnabled(enabled: Boolean) =
        studioSettingsDataStore.setHapticsEnabled(enabled)

    suspend fun setSoundEnabled(enabled: Boolean) =
        studioSettingsDataStore.setSoundEnabled(enabled)

    suspend fun setSoundVolume(volume: Float) =
        studioSettingsDataStore.setSoundVolume(volume)

    suspend fun setPhysicsPreset(preset: PhysicsFeelPreset) =
        studioSettingsDataStore.setPhysicsPreset(preset)

    suspend fun setReducedMotion(enabled: Boolean) =
        studioSettingsDataStore.setReducedMotion(enabled)

    suspend fun setMinimalMode(enabled: Boolean) =
        studioSettingsDataStore.setMinimalMode(enabled)

    suspend fun setTypingAnimationEnabled(enabled: Boolean) =
        studioSettingsDataStore.setTypingAnimationEnabled(enabled)

    suspend fun resetAllSpotlightControls() =
        editorControlsDataStore.resetAllToDefaults()
}
