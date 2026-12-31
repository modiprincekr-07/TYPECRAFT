package com.typewriter.notes.app.data.local

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.typewriter.notes.app.studio.garden.GardenMode
import com.typewriter.notes.app.studio.paper.PaperStyleRegistry
import com.typewriter.notes.app.studio.typography.VintageTypographyCatalog
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private val Context.studioSettingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "typecraft_studio_settings"
)

enum class TypecraftFontVariant(
    val storageKey: String,
    val displayName: String,
    val subtitle: String
) {
    CLASSIC_TYPEWRITER(
        storageKey = "classic_mono",
        displayName = "Classic Mono",
        subtitle = "Balanced vintage typewriter carriage spacing"
    ),
    CRISP_TECHNICAL(
        storageKey = "technical_mono",
        displayName = "Crisp Technical",
        subtitle = "Medium-weight precision monospace telemetry"
    ),
    EDITORIAL_SERIF(
        storageKey = "editorial_serif",
        displayName = "Editorial Serif",
        subtitle = "Warm literary serif pairing for long essays"
    );

    companion object {
        fun fromStorageKey(key: String?): TypecraftFontVariant =
            entries.firstOrNull { it.storageKey == key } ?: CLASSIC_TYPEWRITER
    }
}

enum class PhysicsFeelPreset(
    val storageKey: String,
    val displayName: String,
    val description: String,
    val stiffnessMultiplier: Float,
    val bounceMultiplier: Float,
    val gravityMultiplier: Float,
    val sparkMultiplier: Float
) {
    CRISP_ESCAPEMENT(
        storageKey = "crisp_escapement",
        displayName = "Crisp Escapement",
        description = "Tight mechanical snap with subtle bounce",
        stiffnessMultiplier = 1.08f,
        bounceMultiplier = 0.94f,
        gravityMultiplier = 1.0f,
        sparkMultiplier = 1.0f
    ),
    HEAVY_VINTAGE(
        storageKey = "heavy_vintage",
        displayName = "Heavy Vintage",
        description = "Weighted brass carriage inertia and deeper recoil",
        stiffnessMultiplier = 0.74f,
        bounceMultiplier = 1.28f,
        gravityMultiplier = 1.35f,
        sparkMultiplier = 1.25f
    ),
    ULTRA_SMOOTH(
        storageKey = "ultra_smooth",
        displayName = "Ultra Smooth",
        description = "Critically damped glide with calm particle wake",
        stiffnessMultiplier = 0.90f,
        bounceMultiplier = 0.56f,
        gravityMultiplier = 0.75f,
        sparkMultiplier = 0.65f
    );

    companion object {
        fun fromStorageKey(key: String?): PhysicsFeelPreset =
            entries.firstOrNull { it.storageKey == key } ?: CRISP_ESCAPEMENT
    }
}

@Immutable
data class StudioPreferences(
    val fontVariant: TypecraftFontVariant = TypecraftFontVariant.CLASSIC_TYPEWRITER,
    val fontScale: Float = 1.0f,
    val paperStyleId: String? = PaperStyleRegistry.DEFAULT_STYLE_ID,
    val fontPresetId: String = TypecraftFontVariant.CLASSIC_TYPEWRITER.storageKey,
    val inkColorId: String = VintageTypographyCatalog.DEFAULT_INK_ID,
    val fontSizeSp: Float = VintageTypographyCatalog.BASE_BODY_SIZE_SP,
    val letterSpacingSp: Float = 0.0f,
    val lineHeightMultiplier: Float = 1.0f,
    val gardenModeId: String = GardenMode.DEFAULT_MODE_ID,
    val defaultCategoryId: Long? = null,
    val hapticsEnabled: Boolean = true,
    val soundEnabled: Boolean = true,
    val soundVolume: Float = 0.88f,
    val physicsPreset: PhysicsFeelPreset = PhysicsFeelPreset.CRISP_ESCAPEMENT,
    val reducedMotion: Boolean = false,
    val minimalMode: Boolean = false,
    val typingAnimationEnabled: Boolean = false
) {
    companion object {
        const val MIN_FONT_SCALE = 0.85f
        const val MAX_FONT_SCALE = 1.35f

        internal fun mapPreferences(prefs: Preferences): StudioPreferences {
            val variant = TypecraftFontVariant.fromStorageKey(prefs[Keys.FONT_VARIANT])
            val scale = (prefs[Keys.FONT_SCALE] ?: 1.0f).coerceIn(MIN_FONT_SCALE, MAX_FONT_SCALE)
            val fontPreset = prefs[Keys.FONT_PRESET_ID]?.takeIf { it.isNotBlank() } ?: variant.storageKey
            val sizeSp = (prefs[Keys.FONT_SIZE_SP] ?: (VintageTypographyCatalog.BASE_BODY_SIZE_SP * scale))
                .coerceIn(VintageTypographyCatalog.MIN_FONT_SIZE_SP, VintageTypographyCatalog.MAX_FONT_SIZE_SP)
            val letterSp = (prefs[Keys.LETTER_SPACING_SP] ?: 0.0f)
                .coerceIn(VintageTypographyCatalog.MIN_LETTER_SPACING_SP, VintageTypographyCatalog.MAX_LETTER_SPACING_SP)
            val lineMult = (prefs[Keys.LINE_HEIGHT_MULT] ?: 1.0f)
                .coerceIn(VintageTypographyCatalog.MIN_LINE_HEIGHT_MULT, VintageTypographyCatalog.MAX_LINE_HEIGHT_MULT)
            val paperId = PaperStyleRegistry.migrateId(prefs[Keys.PAPER_STYLE_ID])
            val inkId = prefs[Keys.INK_COLOR_ID]?.takeIf { it.isNotBlank() }
                ?: VintageTypographyCatalog.DEFAULT_INK_ID
            val gardenId = GardenMode.fromId(prefs[Keys.GARDEN_MODE_ID]).id

            return StudioPreferences(
                fontVariant = variant,
                fontScale = scale,
                paperStyleId = paperId,
                fontPresetId = fontPreset,
                inkColorId = inkId,
                fontSizeSp = sizeSp,
                letterSpacingSp = letterSp,
                lineHeightMultiplier = lineMult,
                gardenModeId = gardenId,
                defaultCategoryId = prefs[Keys.DEFAULT_CATEGORY_ID]?.takeIf { it > 0L },
                hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true,
                soundEnabled = prefs[Keys.SOUND_ENABLED] ?: true,
                soundVolume = (prefs[Keys.SOUND_VOLUME] ?: 0.88f).coerceIn(0f, 1f),
                physicsPreset = PhysicsFeelPreset.fromStorageKey(prefs[Keys.PHYSICS_PRESET]),
                reducedMotion = prefs[Keys.REDUCED_MOTION] ?: false,
                minimalMode = prefs[Keys.MINIMAL_MODE] ?: false,
                typingAnimationEnabled = prefs[Keys.TYPING_ANIMATION_ENABLED] ?: false
            )
        }
    }

    internal object Keys {
        val FONT_VARIANT = stringPreferencesKey("font_variant")
        val FONT_SCALE = floatPreferencesKey("font_scale")
        val PAPER_STYLE_ID = stringPreferencesKey("paper_style_id")
        val FONT_PRESET_ID = stringPreferencesKey("font_preset_id")
        val INK_COLOR_ID = stringPreferencesKey("ink_color_id")
        val FONT_SIZE_SP = floatPreferencesKey("font_size_sp")
        val LETTER_SPACING_SP = floatPreferencesKey("letter_spacing_sp")
        val LINE_HEIGHT_MULT = floatPreferencesKey("line_height_multiplier")
        val GARDEN_MODE_ID = stringPreferencesKey("garden_mode_id")
        val DEFAULT_CATEGORY_ID = longPreferencesKey("default_category_id")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
        val SOUND_VOLUME = floatPreferencesKey("sound_volume")
        val PHYSICS_PRESET = stringPreferencesKey("physics_preset")
        val REDUCED_MOTION = booleanPreferencesKey("reduced_motion")
        val MINIMAL_MODE = booleanPreferencesKey("minimal_mode")
        val TYPING_ANIMATION_ENABLED = booleanPreferencesKey("typing_animation_enabled")
    }
}

/**
 * DataStore-backed persistence for paper style, typography, ink preset, physics preset,
 * haptics, reduced motion, and default draft category preferences.
 */
class StudioSettingsDataStore(private val context: Context) {

    val preferencesFlow: Flow<StudioPreferences> = context.studioSettingsDataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map(StudioPreferences::mapPreferences)

    suspend fun setFontVariant(variant: TypecraftFontVariant) {
        context.studioSettingsDataStore.edit { prefs ->
            prefs[StudioPreferences.Keys.FONT_VARIANT] = variant.storageKey
            prefs[StudioPreferences.Keys.FONT_PRESET_ID] = variant.storageKey
        }
    }

    suspend fun setFontScale(scale: Float) {
        val clamped = scale.coerceIn(StudioPreferences.MIN_FONT_SCALE, StudioPreferences.MAX_FONT_SCALE)
        val sizeSp = (VintageTypographyCatalog.BASE_BODY_SIZE_SP * clamped)
            .coerceIn(VintageTypographyCatalog.MIN_FONT_SIZE_SP, VintageTypographyCatalog.MAX_FONT_SIZE_SP)
        context.studioSettingsDataStore.edit { prefs ->
            prefs[StudioPreferences.Keys.FONT_SCALE] = clamped
            prefs[StudioPreferences.Keys.FONT_SIZE_SP] = sizeSp
        }
    }

    suspend fun setPaperStyleId(styleId: String?) {
        val migrated = PaperStyleRegistry.migrateId(styleId)
        context.studioSettingsDataStore.edit { prefs ->
            prefs[StudioPreferences.Keys.PAPER_STYLE_ID] = migrated
        }
    }

    suspend fun setFontPresetId(presetId: String) {
        val spec = VintageTypographyCatalog.fontSpecById(presetId)
        context.studioSettingsDataStore.edit { prefs ->
            prefs[StudioPreferences.Keys.FONT_PRESET_ID] = spec.id
            prefs[StudioPreferences.Keys.FONT_VARIANT] = spec.variant.storageKey
        }
    }

    suspend fun setInkColorId(inkId: String?) {
        context.studioSettingsDataStore.edit { prefs ->
            if (inkId.isNullOrBlank() || inkId == VintageTypographyCatalog.DEFAULT_INK_ID) {
                prefs.remove(StudioPreferences.Keys.INK_COLOR_ID)
            } else {
                prefs[StudioPreferences.Keys.INK_COLOR_ID] = inkId
            }
        }
    }

    suspend fun setFontSizeSp(sizeSp: Float) {
        val clampedSp = sizeSp.coerceIn(
            VintageTypographyCatalog.MIN_FONT_SIZE_SP,
            VintageTypographyCatalog.MAX_FONT_SIZE_SP
        )
        val mappedScale = (clampedSp / VintageTypographyCatalog.BASE_BODY_SIZE_SP)
            .coerceIn(StudioPreferences.MIN_FONT_SCALE, StudioPreferences.MAX_FONT_SCALE)
        context.studioSettingsDataStore.edit { prefs ->
            prefs[StudioPreferences.Keys.FONT_SIZE_SP] = clampedSp
            prefs[StudioPreferences.Keys.FONT_SCALE] = mappedScale
        }
    }

    suspend fun setLetterSpacingSp(spacingSp: Float) {
        val clamped = spacingSp.coerceIn(
            VintageTypographyCatalog.MIN_LETTER_SPACING_SP,
            VintageTypographyCatalog.MAX_LETTER_SPACING_SP
        )
        context.studioSettingsDataStore.edit { prefs ->
            prefs[StudioPreferences.Keys.LETTER_SPACING_SP] = clamped
        }
    }

    suspend fun setLineHeightMultiplier(multiplier: Float) {
        val clamped = multiplier.coerceIn(
            VintageTypographyCatalog.MIN_LINE_HEIGHT_MULT,
            VintageTypographyCatalog.MAX_LINE_HEIGHT_MULT
        )
        context.studioSettingsDataStore.edit { prefs ->
            prefs[StudioPreferences.Keys.LINE_HEIGHT_MULT] = clamped
        }
    }

    suspend fun setGardenModeId(modeId: String?) {
        val normalized = GardenMode.fromId(modeId).id
        context.studioSettingsDataStore.edit { prefs ->
            if (normalized == GardenMode.DEFAULT_MODE_ID) {
                prefs.remove(StudioPreferences.Keys.GARDEN_MODE_ID)
            } else {
                prefs[StudioPreferences.Keys.GARDEN_MODE_ID] = normalized
            }
        }
    }

    suspend fun setDefaultCategoryId(categoryId: Long?) {
        context.studioSettingsDataStore.edit { prefs ->
            if (categoryId == null || categoryId <= 0L) {
                prefs.remove(StudioPreferences.Keys.DEFAULT_CATEGORY_ID)
            } else {
                prefs[StudioPreferences.Keys.DEFAULT_CATEGORY_ID] = categoryId
            }
        }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        context.studioSettingsDataStore.edit { prefs ->
            prefs[StudioPreferences.Keys.HAPTICS_ENABLED] = enabled
        }
    }

    suspend fun setSoundEnabled(enabled: Boolean) {
        context.studioSettingsDataStore.edit { prefs ->
            prefs[StudioPreferences.Keys.SOUND_ENABLED] = enabled
        }
    }

    suspend fun setSoundVolume(volume: Float) {
        context.studioSettingsDataStore.edit { prefs ->
            prefs[StudioPreferences.Keys.SOUND_VOLUME] = volume.coerceIn(0f, 1f)
        }
    }

    suspend fun setPhysicsPreset(preset: PhysicsFeelPreset) {
        context.studioSettingsDataStore.edit { prefs ->
            prefs[StudioPreferences.Keys.PHYSICS_PRESET] = preset.storageKey
        }
    }

    suspend fun setReducedMotion(enabled: Boolean) {
        context.studioSettingsDataStore.edit { prefs ->
            prefs[StudioPreferences.Keys.REDUCED_MOTION] = enabled
        }
    }

    suspend fun setMinimalMode(enabled: Boolean) {
        context.studioSettingsDataStore.edit { prefs ->
            prefs[StudioPreferences.Keys.MINIMAL_MODE] = enabled
        }
    }

    suspend fun setTypingAnimationEnabled(enabled: Boolean) {
        context.studioSettingsDataStore.edit { prefs ->
            prefs[StudioPreferences.Keys.TYPING_ANIMATION_ENABLED] = enabled
        }
    }
}
