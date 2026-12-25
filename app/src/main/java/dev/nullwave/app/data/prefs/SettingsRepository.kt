package dev.nullwave.app.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dev.nullwave.app.data.model.AmbientSoundbed
import dev.nullwave.app.data.model.ModelCatalog
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "nullwave_settings")

data class AppSettings(
    val showVisualizer: Boolean = true,
    val autoReadReplies: Boolean = true,
    val activeVoiceModelId: String = ModelCatalog.DEFAULT_VOICE_MODEL_ID,
    val activeSoundbedId: String = AmbientSoundbed.SILENT.id,
    val noRepackRamSaver: Boolean = true,
    val cpuThreads: Int = 4,
    val contextLength: Int = 2048,
    val maxTokens: Int = 512
)

class SettingsRepository(private val context: Context) {
    private object Keys {
        val SHOW_VISUALIZER = booleanPreferencesKey("show_visualizer")
        val AUTO_READ = booleanPreferencesKey("auto_read_replies")
        val ACTIVE_VOICE_MODEL = stringPreferencesKey("active_voice_model_id")
        val ACTIVE_SOUNDBED = stringPreferencesKey("active_soundbed_id")
        val NO_REPACK = booleanPreferencesKey("no_repack_ram_saver")
        val CPU_THREADS = intPreferencesKey("cpu_threads")
        val CONTEXT_LENGTH = intPreferencesKey("context_length")
        val MAX_TOKENS = intPreferencesKey("max_tokens")
    }

    val settings: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        AppSettings(
            showVisualizer = prefs[Keys.SHOW_VISUALIZER] ?: true,
            autoReadReplies = prefs[Keys.AUTO_READ] ?: true,
            activeVoiceModelId = prefs[Keys.ACTIVE_VOICE_MODEL] ?: ModelCatalog.DEFAULT_VOICE_MODEL_ID,
            activeSoundbedId = prefs[Keys.ACTIVE_SOUNDBED] ?: AmbientSoundbed.SILENT.id,
            noRepackRamSaver = prefs[Keys.NO_REPACK] ?: true,
            cpuThreads = (prefs[Keys.CPU_THREADS] ?: 4).coerceIn(1, 6),
            contextLength = (prefs[Keys.CONTEXT_LENGTH] ?: 2048).coerceIn(1024, 4096),
            maxTokens = (prefs[Keys.MAX_TOKENS] ?: 512).coerceIn(128, 1024)
        )
    }

    suspend fun setShowVisualizer(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SHOW_VISUALIZER] = enabled }
    }

    suspend fun setAutoReadReplies(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_READ] = enabled }
    }

    suspend fun setActiveVoiceModelId(modelId: String) {
        context.dataStore.edit { it[Keys.ACTIVE_VOICE_MODEL] = modelId }
    }

    suspend fun setActiveSoundbedId(soundbedId: String) {
        context.dataStore.edit { it[Keys.ACTIVE_SOUNDBED] = soundbedId }
    }

    suspend fun setNoRepackRamSaver(enabled: Boolean) {
        context.dataStore.edit { it[Keys.NO_REPACK] = enabled }
    }

    suspend fun setCpuThreads(threads: Int) {
        context.dataStore.edit { it[Keys.CPU_THREADS] = threads.coerceIn(1, 6) }
    }

    suspend fun setContextLength(ctx: Int) {
        context.dataStore.edit { it[Keys.CONTEXT_LENGTH] = ctx.coerceIn(1024, 4096) }
    }

    suspend fun setMaxTokens(tokens: Int) {
        context.dataStore.edit { it[Keys.MAX_TOKENS] = tokens.coerceIn(128, 1024) }
    }
}
