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
    val defaultCategoryId: Long? = null,
    val hapticsEnabled: Boolean = true,
    val soundEnabled: Boolean = true,
    val soundVolume: Float = 0.88f,
    val physicsPreset: PhysicsFeelPreset = PhysicsFeelPreset.CRISP_ESCAPEMENT,
    val reducedMotion: Boolean = false
) {
    companion object {
        const val MIN_FONT_SCALE = 0.85f
        const val MAX_FONT_SCALE = 1.35f
    }
}

/**
 * DataStore-backed persistence for typography, physics preset, haptics, reduced motion,
 * and default draft category preferences.
 */
class StudioSettingsDataStore(private val context: Context) {

    private object Keys {
        val FONT_VARIANT = stringPreferencesKey("font_variant")
        val FONT_SCALE = floatPreferencesKey("font_scale")
        val DEFAULT_CATEGORY_ID = longPreferencesKey("default_category_id")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
        val SOUND_VOLUME = floatPreferencesKey("sound_volume")
        val PHYSICS_PRESET = stringPreferencesKey("physics_preset")
        val REDUCED_MOTION = booleanPreferencesKey("reduced_motion")
    }

    val preferencesFlow: Flow<StudioPreferences> = context.studioSettingsDataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            StudioPreferences(
                fontVariant = TypecraftFontVariant.fromStorageKey(prefs[Keys.FONT_VARIANT]),
                fontScale = (prefs[Keys.FONT_SCALE] ?: 1.0f).coerceIn(
                    StudioPreferences.MIN_FONT_SCALE,
                    StudioPreferences.MAX_FONT_SCALE
                ),
                defaultCategoryId = prefs[Keys.DEFAULT_CATEGORY_ID]?.takeIf { it > 0L },
                hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true,
                soundEnabled = prefs[Keys.SOUND_ENABLED] ?: true,
                soundVolume = (prefs[Keys.SOUND_VOLUME] ?: 0.88f).coerceIn(0f, 1f),
                physicsPreset = PhysicsFeelPreset.fromStorageKey(prefs[Keys.PHYSICS_PRESET]),
                reducedMotion = prefs[Keys.REDUCED_MOTION] ?: false
            )
        }

    suspend fun setFontVariant(variant: TypecraftFontVariant) {
        context.studioSettingsDataStore.edit { prefs ->
            prefs[Keys.FONT_VARIANT] = variant.storageKey
        }
    }

    suspend fun setFontScale(scale: Float) {
        val clamped = scale.coerceIn(StudioPreferences.MIN_FONT_SCALE, StudioPreferences.MAX_FONT_SCALE)
        context.studioSettingsDataStore.edit { prefs ->
            prefs[Keys.FONT_SCALE] = clamped
        }
    }

    suspend fun setDefaultCategoryId(categoryId: Long?) {
        context.studioSettingsDataStore.edit { prefs ->
            if (categoryId == null || categoryId <= 0L) {
                prefs.remove(Keys.DEFAULT_CATEGORY_ID)
            } else {
                prefs[Keys.DEFAULT_CATEGORY_ID] = categoryId
            }
        }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        context.studioSettingsDataStore.edit { prefs ->
            prefs[Keys.HAPTICS_ENABLED] = enabled
        }
    }

    suspend fun setSoundEnabled(enabled: Boolean) {
        context.studioSettingsDataStore.edit { prefs ->
            prefs[Keys.SOUND_ENABLED] = enabled
        }
    }

    suspend fun setSoundVolume(volume: Float) {
        context.studioSettingsDataStore.edit { prefs ->
            prefs[Keys.SOUND_VOLUME] = volume.coerceIn(0f, 1f)
        }
    }

    suspend fun setPhysicsPreset(preset: PhysicsFeelPreset) {
        context.studioSettingsDataStore.edit { prefs ->
            prefs[Keys.PHYSICS_PRESET] = preset.storageKey
        }
    }

    suspend fun setReducedMotion(enabled: Boolean) {
        context.studioSettingsDataStore.edit { prefs ->
            prefs[Keys.REDUCED_MOTION] = enabled
        }
    }
}
