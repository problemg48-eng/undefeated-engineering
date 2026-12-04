package ai.cosmic.toolkit.data

import ai.cosmic.toolkit.provider.ModelProfile
import ai.cosmic.toolkit.provider.OpenAiAdapter
import ai.cosmic.toolkit.provider.OpenAiValidationResult
import ai.cosmic.toolkit.provider.ProviderConnectionState
import ai.cosmic.toolkit.provider.ProviderConnectionStatus
import ai.cosmic.toolkit.provider.ProviderRegistry
import ai.cosmic.toolkit.provider.ToolProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import java.util.UUID

data class ChatAttachment(
    val id: String = UUID.randomUUID().toString(),
    val displayName: String,
    val mimeType: String,
    val sizeBytes: Long?,
    val uriString: String
)

data class BackgroundTaskItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val status: TaskStatus,
    val timestampMs: Long
)

enum class TaskStatus {
    RUNNING,
    COMPLETED,
    FAILED,
    CANCELLED
}

class ToolkitRepository(
    private val sessionDao: SessionDao,
    private val messageDao: MessageDao,
    private val settingsStore: SettingsStore,
    private val secretStore: SecretStore,
    private val openAiAdapter: OpenAiAdapter = OpenAiAdapter()
) {
    val sessions: Flow<List<SessionEntity>> = sessionDao.observeAll()
    val onboardingStage: Flow<Int> = settingsStore.onboardingStage
    val environment: Flow<String> = settingsStore.environment
    val defaultModel: Flow<String> = settingsStore.defaultModel

    private val _providers = MutableStateFlow(buildInitialProviderStates())
    val providers: StateFlow<List<ProviderConnectionState>> = _providers.asStateFlow()

    private val _discoveredOpenAiModels = MutableStateFlow<List<String>>(emptyList())
    val discoveredOpenAiModels: StateFlow<List<String>> = _discoveredOpenAiModels.asStateFlow()

    private val _backgroundTasks = MutableStateFlow<List<BackgroundTaskItem>>(emptyList())
    val backgroundTasks: StateFlow<List<BackgroundTaskItem>> = _backgroundTasks.asStateFlow()

    private val _autoModelSelection = MutableStateFlow(true)
    val autoModelSelection: StateFlow<Boolean> = _autoModelSelection.asStateFlow()

    private val _remoteEndpointUrl = MutableStateFlow("http://127.0.0.1:8000")
    val remoteEndpointUrl: StateFlow<String> = _remoteEndpointUrl.asStateFlow()

    private val _remoteAgentReady = MutableStateFlow(false)
    val remoteAgentReady: StateFlow<Boolean> = _remoteAgentReady.asStateFlow()

    val models: List<ModelProfile> = ProviderRegistry.models
    val tools: List<ToolProfile> = ProviderRegistry.tools

    private fun buildInitialProviderStates(): List<ProviderConnectionState> {
        return ProviderRegistry.providers.map { entry ->
            val hasSecret = runCatching { secretStore.has(entry.id) }.getOrDefault(false)
            val baseUrl = if (entry.requiresBaseUrl) {
                runCatching { secretStore.read("${entry.id}_base_url") }.getOrNull()
            } else {
                entry.defaultBaseUrl
            }
            val status = when {
                !hasSecret -> ProviderConnectionStatus.NOT_CONFIGURED
                entry.adapterImplemented -> ProviderConnectionStatus.CREDENTIAL_SAVED_UNVERIFIED
                else -> ProviderConnectionStatus.ADAPTER_NOT_IMPLEMENTED
            }
            ProviderConnectionState(
                entry = entry,
                hasStoredCredential = hasSecret,
                customBaseUrl = baseUrl,
                status = status
            )
        }
    }

    fun refreshProviderStates() {
        val currentMap = _providers.value.associateBy { it.entry.id }
        _providers.value = ProviderRegistry.providers.map { entry ->
            val prev = currentMap[entry.id]
            val hasSecret = runCatching { secretStore.has(entry.id) }.getOrDefault(false)
            val status = when {
                !hasSecret -> ProviderConnectionStatus.NOT_CONFIGURED
                prev?.status == ProviderConnectionStatus.CONNECTED_VALIDATED -> ProviderConnectionStatus.CONNECTED_VALIDATED
                entry.adapterImplemented -> ProviderConnectionStatus.CREDENTIAL_SAVED_UNVERIFIED
                else -> ProviderConnectionStatus.ADAPTER_NOT_IMPLEMENTED
            }
            ProviderConnectionState(
                entry = entry,
                hasStoredCredential = hasSecret,
                customBaseUrl = prev?.customBaseUrl ?: entry.defaultBaseUrl,
                status = status,
                validatedModelCount = if (hasSecret) prev?.validatedModelCount else null,
                lastError = prev?.lastError
            )
        }
    }

    fun observeMessages(sessionId: String): Flow<List<MessageEntity>> =
        messageDao.observeForSession(sessionId)

    suspend fun findSession(sessionId: String): SessionEntity? = sessionDao.find(sessionId)

    suspend fun createSession(name: String, folder: String): SessionEntity {
        val cleanName = name.trim().take(80)
        val cleanFolder = folder.trim().take(80).ifEmpty { "My Projects" }
        require(cleanName.isNotEmpty()) { "Session name is required." }
        val now = System.currentTimeMillis()
        val entity = SessionEntity(
            id = UUID.randomUUID().toString(),
            name = cleanName,
            folder = cleanFolder,
            createdAt = now,
            updatedAt = now
        )
        sessionDao.insert(entity)
        return entity
    }

    suspend fun renameSession(sessionId: String, name: String, folder: String) {
        val cleanName = name.trim().take(80)
        val cleanFolder = folder.trim().take(80).ifEmpty { "My Projects" }
        require(cleanName.isNotEmpty()) { "Session name is required." }
        sessionDao.rename(sessionId, cleanName, cleanFolder, System.currentTimeMillis())
    }

    suspend fun deleteSession(sessionId: String) {
        messageDao.deleteForSession(sessionId)
        sessionDao.delete(sessionId)
    }

    suspend fun setOnboardingStage(stage: Int) {
        settingsStore.setOnboardingStage(stage)
    }

    suspend fun setEnvironment(environment: String) {
        settingsStore.setEnvironment(environment)
    }

    suspend fun setDefaultModel(modelId: String) {
        settingsStore.setDefaultModel(modelId)
    }

    fun setAutoModelSelection(enabled: Boolean) {
        _autoModelSelection.value = enabled
    }

    suspend fun restoreRemoteEndpoint() {
        val saved = settingsStore.remoteEndpoint.first()
        if (saved.isNotBlank()) _remoteEndpointUrl.value = saved
    }

    suspend fun testRemoteEndpoint(url: String, accessToken: String = ""): Result<String> {
        return runCatching {
            val savedToken = if (accessToken.isBlank()) runCatching { secretStore.read("remote-agent") }.getOrNull() else accessToken
            val agent = openAiAdapter.pingRemoteAgent(url, savedToken)
            val endpoint = url.trim().trimEnd('/')
            if (accessToken.isNotBlank()) secretStore.save("remote-agent", accessToken.trim())
            settingsStore.setRemoteEndpoint(endpoint)
            _remoteEndpointUrl.value = endpoint
            _remoteAgentReady.value = true
            agent
        }
    }

    fun disconnectRemoteAgent() {
        secretStore.delete("remote-agent")
        _remoteAgentReady.value = false
    }

    suspend fun saveAndValidateProvider(
        providerId: String,
        apiKey: String,
        customBaseUrl: String? = null
    ): Result<ProviderConnectionState> {
        val entry = ProviderRegistry.findProvider(providerId)
            ?: return Result.failure(IllegalArgumentException("Unknown provider: $providerId"))

        val trimmedKey = apiKey.trim()
        if (trimmedKey.isEmpty()) {
            return Result.failure(IllegalArgumentException("API key is required."))
        }
        if (entry.requiresBaseUrl && customBaseUrl.isNullOrBlank()) {
            return Result.failure(IllegalArgumentException("Base URL is required for custom providers."))
        }

        val taskId = recordTask(
            title = "Validating ${entry.displayName}",
            subtitle = "Encrypting key & checking connection",
            status = TaskStatus.RUNNING
        )

        return try {
            secretStore.save(providerId, trimmedKey)
            if (!customBaseUrl.isNullOrBlank()) {
                secretStore.save("${providerId}_base_url", customBaseUrl.trim())
            }

            if (!entry.adapterImplemented) {
                val state = ProviderConnectionState(
                    entry = entry,
                    hasStoredCredential = true,
                    customBaseUrl = customBaseUrl?.trim() ?: entry.defaultBaseUrl,
                    status = ProviderConnectionStatus.ADAPTER_NOT_IMPLEMENTED,
                    lastError = "Credential encrypted locally. Direct request adapter for ${entry.displayName} is not yet implemented in this build."
                )
                updateProviderState(state)
                updateTask(taskId, TaskStatus.COMPLETED, "Key encrypted · Adapter pending")
                return Result.success(state)
            }

            updateProviderState(
                ProviderConnectionState(
                    entry = entry,
                    hasStoredCredential = true,
                    customBaseUrl = entry.defaultBaseUrl,
                    status = ProviderConnectionStatus.VALIDATING
                )
            )

            val validation: OpenAiValidationResult = openAiAdapter.validateApiKey(trimmedKey)
            _discoveredOpenAiModels.value = validation.discoveredModelIds
            val connectedState = ProviderConnectionState(
                entry = entry,
                hasStoredCredential = true,
                customBaseUrl = entry.defaultBaseUrl,
                status = ProviderConnectionStatus.CONNECTED_VALIDATED,
                validatedModelCount = validation.modelCount,
                lastError = null
            )
            updateProviderState(connectedState)
            updateTask(taskId, TaskStatus.COMPLETED, "Validated (${validation.modelCount} models)")
            Result.success(connectedState)
        } catch (t: Throwable) {
            val failedState = ProviderConnectionState(
                entry = entry,
                hasStoredCredential = runCatching { secretStore.has(providerId) }.getOrDefault(false),
                customBaseUrl = customBaseUrl?.trim() ?: entry.defaultBaseUrl,
                status = ProviderConnectionStatus.VALIDATION_FAILED,
                lastError = t.message ?: "Validation failed."
            )
            updateProviderState(failedState)
            updateTask(taskId, TaskStatus.FAILED, t.message ?: "Validation failed")
            Result.failure(t)
        }
    }

    suspend fun validateStoredProvider(providerId: String): Result<ProviderConnectionState> {
        val entry = ProviderRegistry.findProvider(providerId)
            ?: return Result.failure(IllegalArgumentException("Unknown provider: $providerId"))
        val saved = runCatching { secretStore.read(providerId) }.getOrNull()
        if (saved.isNullOrBlank()) {
            return Result.failure(IllegalStateException("No stored credential found for ${entry.displayName}."))
        }
        return saveAndValidateProvider(providerId, saved)
    }

    fun disconnectProvider(providerId: String) {
        secretStore.delete(providerId)
        secretStore.delete("${providerId}_base_url")
        val entry = ProviderRegistry.findProvider(providerId) ?: return
        updateProviderState(
            ProviderConnectionState(
                entry = entry,
                hasStoredCredential = false,
                customBaseUrl = entry.defaultBaseUrl,
                status = ProviderConnectionStatus.NOT_CONFIGURED,
                validatedModelCount = null,
                lastError = null
            )
        )
        if (providerId == "openai") {
            _discoveredOpenAiModels.value = emptyList()
        }
    }

    fun clearAllCredentials() {
        ProviderRegistry.providers.forEach { disconnectProvider(it.id) }
    }

    suspend fun sendChatMessage(
        sessionId: String,
        prompt: String,
        selectedProviderId: String,
        selectedModelId: String,
        modeLabel: String,
        attachments: List<ChatAttachment>
    ): Result<MessageEntity> {
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.isEmpty()) {
            return Result.failure(IllegalArgumentException("Enter a message before sending."))
        }

        val now = System.currentTimeMillis()
        val displayContent = if (attachments.isEmpty()) {
            cleanPrompt
        } else {
            val filesLine = attachments.joinToString(", ") { it.displayName }
            "$cleanPrompt\n\n[Attached: $filesLine]"
        }

        val userMsg = MessageEntity(
            id = UUID.randomUUID().toString(),
            sessionId = sessionId,
            role = "user",
            content = displayContent,
            providerId = if (selectedProviderId == "auto") null else selectedProviderId,
            modelId = selectedModelId,
            createdAt = now,
            error = false
        )
        messageDao.insert(userMsg)
        sessionDao.touch(sessionId, now)

        val resolvedProvider = if (selectedProviderId == "auto") "openai" else selectedProviderId
        val providerEntry = ProviderRegistry.findProvider(resolvedProvider)

        // Honest capability guard matching backend apps/api/ue/core.py
        if (attachments.isNotEmpty()) {
            val msg = insertStatusMessage(
                sessionId = sessionId,
                content = "Attachments were selected (${attachments.joinToString { it.displayName }}), " +
                    "but the current chat adapter supports text prompts only and does not upload binary files yet.",
                providerId = "agent",
                modelId = "capability-resolver",
                isError = false
            )
            return Result.success(msg)
        }

        val lower = cleanPrompt.lowercase()
        val wantsVideo = Regex("\\b(generate|create|make|render|produce)\\b.{0,80}\\b(video|clip|animation)\\b").containsMatchIn(lower)
        val wantsImage = Regex("\\b(generate|create|make|draw|render|produce)\\b.{0,80}\\b(image|picture|artwork|illustration)\\b").containsMatchIn(lower)
        if (wantsVideo || wantsImage) {
            val medium = if (wantsVideo) "video" else "image"
            val msg = insertStatusMessage(
                sessionId = sessionId,
                content = "I can help plan a $medium workflow, but no $medium-generation engine is connected in this workspace yet. " +
                    "The active OpenAI chat adapter returns text only, so no $medium was generated.",
                providerId = "agent",
                modelId = "capability-resolver",
                isError = false
            )
            return Result.success(msg)
        }

        val executionEnvironment = settingsStore.environment.first()
        if (executionEnvironment == "device") {
            val msg = insertStatusMessage(
                sessionId = sessionId,
                content = "No local language model runtime is installed on this device. Switch to Remote and connect a provider or agent server to process this request.",
                providerId = "agent", modelId = "capability-resolver", isError = false
            )
            return Result.success(msg)
        }

        if (providerEntry == null || (!_remoteAgentReady.value && !providerEntry.adapterImplemented)) {
            val name = providerEntry?.displayName ?: resolvedProvider
            val errMsg = insertStatusMessage(
                sessionId = sessionId,
                content = "No request adapter is implemented for $name in this build. Connect OpenAI in Settings -> Providers for live chat.",
                providerId = resolvedProvider,
                modelId = selectedModelId,
                isError = true
            )
            return Result.failure(IllegalStateException(errMsg.content))
        }

        val apiKey = if (_remoteAgentReady.value) null else runCatching { secretStore.read(resolvedProvider) }.getOrNull()
        if (!_remoteAgentReady.value && apiKey.isNullOrBlank()) {
            val errMsg = insertStatusMessage(
                sessionId = sessionId,
                content = "${providerEntry.displayName} is not connected. Add and validate your API key in Settings -> Providers.",
                providerId = resolvedProvider,
                modelId = selectedModelId,
                isError = true
            )
            return Result.failure(IllegalStateException(errMsg.content))
        }

        val taskId = recordTask(
            title = "$modeLabel request ($selectedModelId)",
            subtitle = "Waiting for ${providerEntry.displayName} response",
            status = TaskStatus.RUNNING
        )

        return try {
            val history = messageDao.observeForSession(sessionId).first()
            val effectivePrompt = if (modeLabel == "Code") {
                "Focus on clean, production-grade code and engineering clarity.\n\n$cleanPrompt"
            } else {
                cleanPrompt
            }
            val reply = if (_remoteAgentReady.value) {
                val remoteToken = runCatching { secretStore.read("remote-agent") }.getOrNull()
                val remote = openAiAdapter.sendRemoteAgentMessage(
                    serverBaseUrl = _remoteEndpointUrl.value,
                    accessToken = remoteToken,
                    sessionId = sessionId,
                    prompt = effectivePrompt,
                    providerId = selectedProviderId,
                    modelId = selectedModelId,
                    history = history
                )
                remote.optString("content").ifBlank { throw IllegalStateException("Remote agent returned no response content.") }
            } else {
                openAiAdapter.sendChatCompletion(
                    apiKey = checkNotNull(apiKey) { "OpenAI API key is not configured." },
                    modelId = selectedModelId,
                    history = history,
                    prompt = effectivePrompt
                )
            }
            val assistantMsg = insertStatusMessage(
                sessionId = sessionId,
                content = reply,
                providerId = resolvedProvider,
                modelId = selectedModelId,
                isError = false
            )
            updateTask(taskId, TaskStatus.COMPLETED, "Response received")
            Result.success(assistantMsg)
        } catch (t: Throwable) {
            val isCancelled = t is kotlinx.coroutines.CancellationException
            updateTask(
                taskId,
                if (isCancelled) TaskStatus.CANCELLED else TaskStatus.FAILED,
                if (isCancelled) "Stopped by user" else (t.message ?: "Request failed")
            )
            if (isCancelled) {
                insertStatusMessage(
                    sessionId = sessionId,
                    content = "Generation stopped.",
                    providerId = resolvedProvider,
                    modelId = selectedModelId,
                    isError = false
                )
            } else {
                insertStatusMessage(
                    sessionId = sessionId,
                    content = t.message ?: "Request failed contacting ${providerEntry.displayName}.",
                    providerId = resolvedProvider,
                    modelId = selectedModelId,
                    isError = true
                )
            }
            Result.failure(t)
        }
    }

    suspend fun requestMediaGenerationUnavailable(
        medium: String,
        modelId: String
    ): String {
        val taskId = recordTask(
            title = "$medium generation check ($modelId)",
            subtitle = "Verifying connected execution engine",
            status = TaskStatus.RUNNING
        )
        val reason = "No $medium generation engine or provider media endpoint is connected in this build. " +
            "Directory model '$modelId' cannot execute $medium synthesis without an active media backend."
        updateTask(taskId, TaskStatus.FAILED, "No $medium backend connected")
        return reason
    }

    private suspend fun insertStatusMessage(
        sessionId: String,
        content: String,
        providerId: String?,
        modelId: String?,
        isError: Boolean
    ): MessageEntity {
        val stamp = System.currentTimeMillis()
        val entity = MessageEntity(
            id = UUID.randomUUID().toString(),
            sessionId = sessionId,
            role = "assistant",
            content = content,
            providerId = providerId,
            modelId = modelId,
            createdAt = stamp,
            error = isError
        )
        messageDao.insert(entity)
        sessionDao.touch(sessionId, stamp)
        return entity
    }

    private fun updateProviderState(updated: ProviderConnectionState) {
        _providers.value = _providers.value.map {
            if (it.entry.id == updated.entry.id) updated else it
        }
    }

    private fun recordTask(title: String, subtitle: String, status: TaskStatus): String {
        val id = UUID.randomUUID().toString()
        val item = BackgroundTaskItem(id, title, subtitle, status, System.currentTimeMillis())
        _backgroundTasks.value = (listOf(item) + _backgroundTasks.value).take(20)
        return id
    }

    private fun updateTask(id: String, status: TaskStatus, subtitle: String) {
        _backgroundTasks.value = _backgroundTasks.value.map {
            if (it.id == id) it.copy(status = status, subtitle = subtitle) else it
        }
    }
}
