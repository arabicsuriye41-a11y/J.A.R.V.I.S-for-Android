package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.ThemeAccentPreset
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.jarvisDataStore: DataStore<Preferences> by preferencesDataStore(name = "jarvis_settings")

enum class AnimationIntensity(val labelTr: String, val particleCount: Int, val speedMultiplier: Float) {
    LOW("Düşük (Pil Dostu)", 14, 0.55f),
    BALANCED("Dengeli", 32, 1.0f),
    MAX("Maksimum (Sinematik)", 56, 1.35f)
}

enum class AiModelOption(val modelId: String, val displayNameTr: String, val descriptionTr: String) {
    GEMINI_3_8_FLASH(
        "gemini-3.8-flash",
        "Gemini 3.8 Flash",
        "Günlük sohbet, komutlar ve görsel analiz için en dengeli model"
    ),
    GEMINI_3_5_FLASH_LITE(
        "gemini-3.5-flash-lite",
        "Gemini 3.5 Flash-Lite",
        "Ultra hızlı yanıtlar ve düşük gecikme"
    ),
    GEMINI_4_ARGON(
        "gemini-4-argon",
        "Gemini 4 Argon",
        "Karmaşık mantık, kodlama ve derin analiz (Blaze planı gerekebilir)"
    );

    companion object {
        fun fromId(id: String?): AiModelOption {
            return entries.firstOrNull { it.modelId == id } ?: GEMINI_3_8_FLASH
        }
    }
}

enum class UserGender(val labelTr: String) {
    UNSET("Belirtilmedi"),
    MALE("Erkek"),
    FEMALE("Kız")
}

data class JarvisSettings(
    val selectedModelId: String = AiModelOption.GEMINI_3_8_FLASH.modelId,
    val selectedVoiceName: String = "",
    val speechRate: Float = 1.02f,
    val speechPitch: Float = 0.84f,
    val speechVolume: Float = 1.0f,
    val isMuted: Boolean = false,
    val autoSpeakResponses: Boolean = true,
    val continuousVoiceMode: Boolean = false,
    val wakeWordEnabled: Boolean = false,
    val memoryEnabled: Boolean = true,
    val animationIntensity: AnimationIntensity = AnimationIntensity.BALANCED,
    val batterySaverMode: Boolean = false,
    val themeAccent: ThemeAccentPreset = ThemeAccentPreset.ELECTRIC_CYAN,
    val userGender: UserGender = UserGender.UNSET
)

class SettingsDataStore(private val context: Context) {
    private object Keys {
        val MODEL_ID = stringPreferencesKey("selected_model_id")
        val VOICE_NAME = stringPreferencesKey("selected_voice_name")
        val SPEECH_RATE = floatPreferencesKey("speech_rate")
        val SPEECH_PITCH = floatPreferencesKey("speech_pitch")
        val SPEECH_VOLUME = floatPreferencesKey("speech_volume")
        val IS_MUTED = booleanPreferencesKey("is_muted")
        val AUTO_SPEAK = booleanPreferencesKey("auto_speak_responses")
        val CONTINUOUS_VOICE = booleanPreferencesKey("continuous_voice_mode")
        val WAKE_WORD = booleanPreferencesKey("wake_word_enabled")
        val MEMORY_ENABLED = booleanPreferencesKey("memory_enabled")
        val ANIMATION_INTENSITY = stringPreferencesKey("animation_intensity")
        val BATTERY_SAVER = booleanPreferencesKey("battery_saver_mode")
        val THEME_ACCENT = stringPreferencesKey("theme_accent")
        val USER_GENDER = stringPreferencesKey("user_gender")
    }

    val settingsFlow: Flow<JarvisSettings> = context.jarvisDataStore.data.map { prefs ->
        JarvisSettings(
            selectedModelId = prefs[Keys.MODEL_ID] ?: AiModelOption.GEMINI_3_8_FLASH.modelId,
            selectedVoiceName = prefs[Keys.VOICE_NAME] ?: "",
            speechRate = prefs[Keys.SPEECH_RATE] ?: 1.02f,
            speechPitch = prefs[Keys.SPEECH_PITCH] ?: 0.84f,
            speechVolume = prefs[Keys.SPEECH_VOLUME] ?: 1.0f,
            isMuted = prefs[Keys.IS_MUTED] ?: false,
            autoSpeakResponses = prefs[Keys.AUTO_SPEAK] ?: true,
            continuousVoiceMode = prefs[Keys.CONTINUOUS_VOICE] ?: false,
            wakeWordEnabled = prefs[Keys.WAKE_WORD] ?: false,
            memoryEnabled = prefs[Keys.MEMORY_ENABLED] ?: true,
            animationIntensity = prefs[Keys.ANIMATION_INTENSITY]?.let { name ->
                AnimationIntensity.entries.firstOrNull { it.name == name }
            } ?: AnimationIntensity.BALANCED,
            batterySaverMode = prefs[Keys.BATTERY_SAVER] ?: false,
            themeAccent = prefs[Keys.THEME_ACCENT]?.let { name ->
                ThemeAccentPreset.entries.firstOrNull { it.name == name }
            } ?: ThemeAccentPreset.ELECTRIC_CYAN,
            userGender = prefs[Keys.USER_GENDER]?.let { name ->
                UserGender.entries.firstOrNull { it.name == name }
            } ?: UserGender.UNSET
        )
    }

    suspend fun updateSettings(transform: (JarvisSettings) -> JarvisSettings) {
        context.jarvisDataStore.edit { prefs ->
            val current = JarvisSettings(
                selectedModelId = prefs[Keys.MODEL_ID] ?: AiModelOption.GEMINI_3_8_FLASH.modelId,
                selectedVoiceName = prefs[Keys.VOICE_NAME] ?: "",
                speechRate = prefs[Keys.SPEECH_RATE] ?: 1.02f,
                speechPitch = prefs[Keys.SPEECH_PITCH] ?: 0.84f,
                speechVolume = prefs[Keys.SPEECH_VOLUME] ?: 1.0f,
                isMuted = prefs[Keys.IS_MUTED] ?: false,
                autoSpeakResponses = prefs[Keys.AUTO_SPEAK] ?: true,
                continuousVoiceMode = prefs[Keys.CONTINUOUS_VOICE] ?: false,
                wakeWordEnabled = prefs[Keys.WAKE_WORD] ?: false,
                memoryEnabled = prefs[Keys.MEMORY_ENABLED] ?: true,
                animationIntensity = prefs[Keys.ANIMATION_INTENSITY]?.let { name ->
                    AnimationIntensity.entries.firstOrNull { it.name == name }
                } ?: AnimationIntensity.BALANCED,
                batterySaverMode = prefs[Keys.BATTERY_SAVER] ?: false,
                themeAccent = prefs[Keys.THEME_ACCENT]?.let { name ->
                    ThemeAccentPreset.entries.firstOrNull { it.name == name }
                } ?: ThemeAccentPreset.ELECTRIC_CYAN,
                userGender = prefs[Keys.USER_GENDER]?.let { name ->
                    UserGender.entries.firstOrNull { it.name == name }
                } ?: UserGender.UNSET
            )
            val updated = transform(current)
            prefs[Keys.MODEL_ID] = updated.selectedModelId
            prefs[Keys.VOICE_NAME] = updated.selectedVoiceName
            prefs[Keys.SPEECH_RATE] = updated.speechRate
            prefs[Keys.SPEECH_PITCH] = updated.speechPitch
            prefs[Keys.SPEECH_VOLUME] = updated.speechVolume
            prefs[Keys.IS_MUTED] = updated.isMuted
            prefs[Keys.AUTO_SPEAK] = updated.autoSpeakResponses
            prefs[Keys.CONTINUOUS_VOICE] = updated.continuousVoiceMode
            prefs[Keys.WAKE_WORD] = updated.wakeWordEnabled
            prefs[Keys.MEMORY_ENABLED] = updated.memoryEnabled
            prefs[Keys.ANIMATION_INTENSITY] = updated.animationIntensity.name
            prefs[Keys.BATTERY_SAVER] = updated.batterySaverMode
            prefs[Keys.THEME_ACCENT] = updated.themeAccent.name
            prefs[Keys.USER_GENDER] = updated.userGender.name
        }
    }

    suspend fun clearAll() {
        context.jarvisDataStore.edit { it.clear() }
    }
}
