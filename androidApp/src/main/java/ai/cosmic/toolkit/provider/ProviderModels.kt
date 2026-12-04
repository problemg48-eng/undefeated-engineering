package ai.cosmic.toolkit.provider

enum class ModelCapability(val label: String) {
    TEXT("Text"),
    REASONING("Reasoning"),
    CODING("Coding"),
    IMAGE("Image"),
    VIDEO("Video"),
    AUDIO("Audio"),
    VISION("Vision"),
    TOOL_CALLING("Tool Calling")
}

enum class ToolCapability(val label: String) {
    IMAGE_GENERATION_TOOL("Image Generation"),
    IMAGE_EDITING_TOOL("Image Editing"),
    VIDEO_PROCESSING_TOOL("Video Processing"),
    AUDIO_PROCESSING_TOOL("Audio Processing"),
    WEB_SEARCH("Web Search"),
    FILE_SYSTEM("File System"),
    CODE_EXECUTION("Code Execution")
}

enum class AuthMethod(val label: String, val description: String) {
    API_KEY("API Key", "Encrypted locally with Android Keystore AES-GCM"),
    OAUTH("OAuth 2.0", "Browser authorization handoff")
}

enum class ProviderConnectionStatus(val label: String) {
    NOT_CONFIGURED("Not connected"),
    CREDENTIAL_SAVED_UNVERIFIED("Key saved · Unverified"),
    VALIDATING("Validating…"),
    CONNECTED_VALIDATED("Connected · Validated"),
    VALIDATION_FAILED("Validation failed"),
    ADAPTER_NOT_IMPLEMENTED("Key saved · Adapter pending")
}

data class ProviderDirectoryEntry(
    val id: String,
    val displayName: String,
    val shortCode: String,
    val summary: String,
    val declaredCapabilities: Set<ModelCapability>,
    val supportedAuthMethods: Set<AuthMethod>,
    val oauthConfigured: Boolean,
    val adapterImplemented: Boolean,
    val requiresBaseUrl: Boolean = false,
    val defaultBaseUrl: String? = null,
    val docsHint: String
)

data class ProviderConnectionState(
    val entry: ProviderDirectoryEntry,
    val hasStoredCredential: Boolean,
    val customBaseUrl: String? = null,
    val status: ProviderConnectionStatus,
    val validatedModelCount: Int? = null,
    val lastError: String? = null
)

data class ModelProfile(
    val modelId: String,
    val providerId: String,
    val displayName: String,
    val capabilities: Set<ModelCapability>,
    val maxContextTokens: Int?,
    val maxOutputTokens: Int?,
    val supportsStreaming: Boolean,
    val supportsJsonMode: Boolean,
    val supportsParallelToolCalls: Boolean,
    val inputModalities: Set<String>,
    val outputModalities: Set<String>,
    val requestAdapterAvailable: Boolean,
    val registryNote: String? = null
)

data class ToolProfile(
    val toolId: String,
    val displayName: String,
    val capabilities: Set<ToolCapability>,
    val requiresApproval: Boolean,
    val engineName: String,
    val localExecution: Boolean,
    val connectedInCurrentBuild: Boolean,
    val description: String
)
