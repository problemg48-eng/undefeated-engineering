package ai.cosmic.toolkit.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore by preferencesDataStore(name = "cosmic-settings")

class SettingsStore(private val context: Context) {
    private val stageKey = intPreferencesKey("onboarding_stage")
    private val environmentKey = stringPreferencesKey("execution_environment")
    private val defaultModelKey = stringPreferencesKey("default_model")
    private val remoteEndpointKey = stringPreferencesKey("remote_agent_endpoint")

    val onboardingStage: Flow<Int> = context.settingsDataStore.data.map { it[stageKey] ?: 0 }
    val environment: Flow<String> = context.settingsDataStore.data.map { it[environmentKey] ?: "device" }
    val defaultModel: Flow<String> = context.settingsDataStore.data.map { it[defaultModelKey] ?: "gpt-4o-mini" }
    val remoteEndpoint: Flow<String> = context.settingsDataStore.data.map { it[remoteEndpointKey].orEmpty() }

    suspend fun setOnboardingStage(value: Int) { context.settingsDataStore.edit { it[stageKey] = value } }
    suspend fun setEnvironment(value: String) { context.settingsDataStore.edit { it[environmentKey] = value } }
    suspend fun setDefaultModel(value: String) { context.settingsDataStore.edit { it[defaultModelKey] = value } }
    suspend fun setRemoteEndpoint(value: String) { context.settingsDataStore.edit { it[remoteEndpointKey] = value } }
}
