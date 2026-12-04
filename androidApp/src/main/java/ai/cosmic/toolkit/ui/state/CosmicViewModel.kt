package ai.cosmic.toolkit.ui.state

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import ai.cosmic.toolkit.data.BackgroundTaskItem
import ai.cosmic.toolkit.data.ChatAttachment
import ai.cosmic.toolkit.data.MessageEntity
import ai.cosmic.toolkit.data.SessionEntity
import ai.cosmic.toolkit.data.ToolkitRepository
import ai.cosmic.toolkit.permissions.AndroidPermissionSnapshot
import ai.cosmic.toolkit.permissions.PermissionInspector
import ai.cosmic.toolkit.provider.ModelCapability
import ai.cosmic.toolkit.provider.ModelProfile
import ai.cosmic.toolkit.provider.ProviderConnectionState
import ai.cosmic.toolkit.provider.ProviderConnectionStatus
import ai.cosmic.toolkit.provider.ToolProfile
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DashboardUiState(
    val sessions: List<SessionEntity> = emptyList(),
    val providers: List<ProviderConnectionState> = emptyList(),
    val backgroundTasks: List<BackgroundTaskItem> = emptyList(),
    val environment: String = "device",
    val defaultModelId: String = "gpt-4o-mini",
    val autoModelSelection: Boolean = true,
    val onboardingStage: Int = -1
) {
    val connectedProviderCount: Int
        get() = providers.count { it.status == ProviderConnectionStatus.CONNECTED_VALIDATED }

    val configuredProviderCount: Int
        get() = providers.count { it.hasStoredCredential }
}

data class MediaWorkspaceUiState(
    val isRunning: Boolean = false,
    val statusMessage: String = "Configure parameters and tap Generate.",
    val hasResult: Boolean = false,
    val lastError: String? = null
)

class CosmicViewModel(
    private val repository: ToolkitRepository
) : ViewModel() {

    val dashboardState: StateFlow<DashboardUiState> = combine(
        repository.sessions,
        repository.providers,
        repository.backgroundTasks,
        repository.environment,
        repository.defaultModel,
        repository.autoModelSelection,
        repository.onboardingStage
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        DashboardUiState(
            sessions = values[0] as List<SessionEntity>,
            providers = values[1] as List<ProviderConnectionState>,
            backgroundTasks = values[2] as List<BackgroundTaskItem>,
            environment = values[3] as String,
            defaultModelId = values[4] as String,
            autoModelSelection = values[5] as Boolean,
            onboardingStage = values[6] as Int
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DashboardUiState()
    )

    val models: List<ModelProfile> = repository.models
    val tools: List<ToolProfile> = repository.tools
    val discoveredOpenAiModels: StateFlow<List<String>> = repository.discoveredOpenAiModels
    val remoteEndpointUrl: StateFlow<String> = repository.remoteEndpointUrl
    val remoteAgentReady: StateFlow<Boolean> = repository.remoteAgentReady

    init {
        viewModelScope.launch { repository.restoreRemoteEndpoint() }
    }

    private val _isGeneratingChat = MutableStateFlow(false)
    val isGeneratingChat: StateFlow<Boolean> = _isGeneratingChat.asStateFlow()

    private val _chatAttachments = MutableStateFlow<List<ChatAttachment>>(emptyList())
    val chatAttachments: StateFlow<List<ChatAttachment>> = _chatAttachments.asStateFlow()

    private val _providerAuthBusy = MutableStateFlow(false)
    val providerAuthBusy: StateFlow<Boolean> = _providerAuthBusy.asStateFlow()

    private val _providerAuthMessage = MutableStateFlow<String?>(null)
    val providerAuthMessage: StateFlow<String?> = _providerAuthMessage.asStateFlow()

    private val _remoteCheckStatus = MutableStateFlow<String?>(null)
    val remoteCheckStatus: StateFlow<String?> = _remoteCheckStatus.asStateFlow()

    private val _imageWorkspaceState = MutableStateFlow(MediaWorkspaceUiState())
    val imageWorkspaceState: StateFlow<MediaWorkspaceUiState> = _imageWorkspaceState.asStateFlow()

    private val _videoWorkspaceState = MutableStateFlow(MediaWorkspaceUiState())
    val videoWorkspaceState: StateFlow<MediaWorkspaceUiState> = _videoWorkspaceState.asStateFlow()

    private val _permissionSnapshot = MutableStateFlow<AndroidPermissionSnapshot?>(null)
    val permissionSnapshot: StateFlow<AndroidPermissionSnapshot?> = _permissionSnapshot.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _customFolders = MutableStateFlow<List<String>>(
        listOf("My Projects", "Creative Work", "Research", "Development")
    )
    val customFolders: StateFlow<List<String>> = _customFolders.asStateFlow()

    private var activeChatJob: Job? = null
    private var activeProviderJob: Job? = null

    fun refreshPermissions(context: Context) {
        _permissionSnapshot.value = PermissionInspector.inspect(context)
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    fun showToast(message: String) {
        _toastMessage.value = message
    }

    fun setOnboardingStage(stage: Int) {
        viewModelScope.launch { repository.setOnboardingStage(stage) }
    }

    fun setEnvironment(environment: String) {
        viewModelScope.launch { repository.setEnvironment(environment) }
    }

    fun testRemoteEndpoint(url: String) = testRemoteEndpoint(url, "")

    fun testRemoteEndpoint(url: String, accessToken: String) {
        viewModelScope.launch {
            _remoteCheckStatus.value = "Checking server at $url…"
            val result = repository.testRemoteEndpoint(url, accessToken)
            _remoteCheckStatus.value = result.fold(
                onSuccess = { agent -> "Connected to $agent" },
                onFailure = { err -> "Unreachable: ${err.message}" }
            )
        }
    }

    fun addFolderOption(folderName: String) {
        val clean = folderName.trim().take(80)
        if (clean.isNotEmpty() && clean !in _customFolders.value) {
            _customFolders.value = _customFolders.value + clean
        }
    }

    fun createSession(
        name: String,
        folder: String,
        onCreated: (SessionEntity) -> Unit
    ) {
        viewModelScope.launch {
            runCatching { repository.createSession(name, folder) }
                .onSuccess { session ->
                    addFolderOption(folder)
                    onCreated(session)
                }
                .onFailure { err ->
                    _toastMessage.value = err.message ?: "Could not create session."
                }
        }
    }

    fun deleteSession(sessionId: String, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteSession(sessionId)
            _toastMessage.value = "Session deleted."
            onDeleted()
        }
    }

    fun renameSession(sessionId: String, name: String, folder: String) {
        viewModelScope.launch {
            runCatching { repository.renameSession(sessionId, name, folder) }
                .onFailure { _toastMessage.value = it.message ?: "Could not rename session." }
        }
    }

    fun observeMessages(sessionId: String): Flow<List<MessageEntity>> =
        repository.observeMessages(sessionId)

    fun addChatAttachment(attachment: ChatAttachment) {
        _chatAttachments.value = _chatAttachments.value + attachment
    }

    fun removeChatAttachment(id: String) {
        _chatAttachments.value = _chatAttachments.value.filterNot { it.id == id }
    }

    fun sendChatMessage(
        sessionId: String,
        prompt: String,
        providerId: String,
        modelId: String,
        modeLabel: String
    ) {
        if (_isGeneratingChat.value) return
        val attachments = _chatAttachments.value
        _chatAttachments.value = emptyList()
        _isGeneratingChat.value = true
        activeChatJob = viewModelScope.launch {
            try {
                val result = repository.sendChatMessage(
                    sessionId = sessionId,
                    prompt = prompt,
                    selectedProviderId = providerId,
                    selectedModelId = modelId,
                    modeLabel = modeLabel,
                    attachments = attachments
                )
                result.onFailure { err ->
                    if (err !is kotlinx.coroutines.CancellationException) {
                        _toastMessage.value = err.message
                    }
                }
            } finally {
                _isGeneratingChat.value = false
            }
        }
    }

    fun stopChatGeneration() {
        activeChatJob?.cancel()
        activeChatJob = null
        _isGeneratingChat.value = false
    }

    fun saveAndValidateProvider(
        providerId: String,
        apiKey: String,
        customBaseUrl: String?,
        onNavigateWaiting: () -> Unit,
        onValidated: () -> Unit,
        onFailed: (String) -> Unit
    ) {
        _providerAuthBusy.value = true
        _providerAuthMessage.value = "Encrypting credential and validating connection…"
        onNavigateWaiting()

        activeProviderJob?.cancel()
        activeProviderJob = viewModelScope.launch {
            try {
                val result = repository.saveAndValidateProvider(providerId, apiKey, customBaseUrl)
                result.fold(
                    onSuccess = { state ->
                        _providerAuthMessage.value = state.lastError ?: "Provider validated."
                        onValidated()
                    },
                    onFailure = { err ->
                        val msg = err.message ?: "Validation failed."
                        _providerAuthMessage.value = msg
                        onFailed(msg)
                    }
                )
            } finally {
                _providerAuthBusy.value = false
            }
        }
    }

    fun cancelProviderAuth() {
        activeProviderJob?.cancel()
        activeProviderJob = null
        _providerAuthBusy.value = false
        _providerAuthMessage.value = "Validation cancelled."
    }

    fun revalidateProvider(providerId: String) {
        viewModelScope.launch {
            _providerAuthBusy.value = true
            val result = repository.validateStoredProvider(providerId)
            _providerAuthBusy.value = false
            result.fold(
                onSuccess = { state ->
                    _toastMessage.value = state.lastError ?: "${state.entry.displayName} validated."
                },
                onFailure = { err ->
                    _toastMessage.value = err.message ?: "Validation failed."
                }
            )
        }
    }

    fun disconnectProvider(providerId: String) {
        repository.disconnectProvider(providerId)
        _toastMessage.value = "Provider credential removed."
    }

    fun clearAllCredentials() {
        repository.clearAllCredentials()
        _toastMessage.value = "All encrypted provider keys cleared."
    }

    fun setDefaultModel(modelId: String) {
        viewModelScope.launch {
            repository.setDefaultModel(modelId)
            _toastMessage.value = "Default model set to $modelId"
        }
    }

    fun setAutoModelSelection(enabled: Boolean) {
        repository.setAutoModelSelection(enabled)
    }

    fun filterModels(
        query: String,
        providerId: String?,
        capability: ModelCapability?
    ): List<ModelProfile> {
        val q = query.trim().lowercase()
        return models.filter { model ->
            val matchesProvider = providerId == null || model.providerId == providerId
            val matchesCap = capability == null || capability in model.capabilities
            val matchesQuery = q.isEmpty() ||
                model.displayName.lowercase().contains(q) ||
                model.modelId.lowercase().contains(q) ||
                model.providerId.lowercase().contains(q)
            matchesProvider && matchesCap && matchesQuery
        }
    }

    fun requestImageGeneration(prompt: String, modelId: String) {
        if (prompt.isBlank()) {
            _toastMessage.value = "Enter a prompt first."
            return
        }
        viewModelScope.launch {
            _imageWorkspaceState.value = MediaWorkspaceUiState(
                isRunning = true,
                statusMessage = "Checking image generation engine for $modelId…"
            )
            val reason = repository.requestMediaGenerationUnavailable("Image", modelId)
            _imageWorkspaceState.value = MediaWorkspaceUiState(
                isRunning = false,
                statusMessage = "No image engine connected",
                hasResult = false,
                lastError = reason
            )
        }
    }

    fun requestVideoGeneration(prompt: String, modelId: String) {
        if (prompt.isBlank()) {
            _toastMessage.value = "Enter a video prompt first."
            return
        }
        viewModelScope.launch {
            _videoWorkspaceState.value = MediaWorkspaceUiState(
                isRunning = true,
                statusMessage = "Checking video generation engine for $modelId…"
            )
            val reason = repository.requestMediaGenerationUnavailable("Video", modelId)
            _videoWorkspaceState.value = MediaWorkspaceUiState(
                isRunning = false,
                statusMessage = "No video engine connected",
                hasResult = false,
                lastError = reason
            )
        }
    }

    class Factory(private val repository: ToolkitRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return CosmicViewModel(repository) as T
        }
    }
}
