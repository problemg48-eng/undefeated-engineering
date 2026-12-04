package ai.cosmic.toolkit.provider

/**
 * Authoritative Android-side directory matching apps/api/ue/core.py and apps/api/ue/capabilities.py.
 * Directory metadata describes provider/model families and never claims an unimplemented adapter is live.
 */
object ProviderRegistry {

    val providers: List<ProviderDirectoryEntry> = listOf(
        ProviderDirectoryEntry(
            id = "openai",
            displayName = "OpenAI",
            shortCode = "OA",
            summary = "GPT-4o, GPT-4o mini, reasoning and vision-capable models.",
            declaredCapabilities = setOf(
                ModelCapability.TEXT,
                ModelCapability.REASONING,
                ModelCapability.CODING,
                ModelCapability.IMAGE,
                ModelCapability.VISION,
                ModelCapability.TOOL_CALLING
            ),
            supportedAuthMethods = setOf(AuthMethod.API_KEY),
            oauthConfigured = false,
            adapterImplemented = true,
            defaultBaseUrl = "https://api.openai.com/v1",
            docsHint = "Create an API key in platform.openai.com/api-keys"
        ),
        ProviderDirectoryEntry(
            id = "deepseek",
            displayName = "DeepSeek",
            shortCode = "DS",
            summary = "DeepSeek V3 and DeepSeek R1 reasoning and coding models.",
            declaredCapabilities = setOf(
                ModelCapability.TEXT,
                ModelCapability.REASONING,
                ModelCapability.CODING,
                ModelCapability.TOOL_CALLING
            ),
            supportedAuthMethods = setOf(AuthMethod.API_KEY),
            oauthConfigured = false,
            adapterImplemented = false,
            defaultBaseUrl = "https://api.deepseek.com/v1",
            docsHint = "Direct Android adapter pending coordinator contract."
        ),
        ProviderDirectoryEntry(
            id = "anthropic",
            displayName = "Anthropic",
            shortCode = "AN",
            summary = "Claude 3.5 Sonnet and Haiku for coding, writing, and vision.",
            declaredCapabilities = setOf(
                ModelCapability.TEXT,
                ModelCapability.REASONING,
                ModelCapability.CODING,
                ModelCapability.VISION,
                ModelCapability.TOOL_CALLING
            ),
            supportedAuthMethods = setOf(AuthMethod.API_KEY),
            oauthConfigured = false,
            adapterImplemented = false,
            defaultBaseUrl = "https://api.anthropic.com/v1",
            docsHint = "Direct Android adapter pending coordinator contract."
        ),
        ProviderDirectoryEntry(
            id = "gemini",
            displayName = "Gemini",
            shortCode = "GM",
            summary = "Google Gemini multimodal models for text, audio, video, and image.",
            declaredCapabilities = setOf(
                ModelCapability.TEXT,
                ModelCapability.REASONING,
                ModelCapability.CODING,
                ModelCapability.IMAGE,
                ModelCapability.VIDEO,
                ModelCapability.AUDIO,
                ModelCapability.VISION,
                ModelCapability.TOOL_CALLING
            ),
            supportedAuthMethods = setOf(AuthMethod.API_KEY),
            oauthConfigured = false,
            adapterImplemented = false,
            defaultBaseUrl = "https://generativelanguage.googleapis.com/v1beta",
            docsHint = "Direct Android adapter pending coordinator contract."
        ),
        ProviderDirectoryEntry(
            id = "openrouter",
            displayName = "OpenRouter",
            shortCode = "OR",
            summary = "Unified routing gateway across multiple model families.",
            declaredCapabilities = setOf(
                ModelCapability.TEXT,
                ModelCapability.REASONING,
                ModelCapability.CODING,
                ModelCapability.VISION,
                ModelCapability.TOOL_CALLING
            ),
            supportedAuthMethods = setOf(AuthMethod.API_KEY),
            oauthConfigured = false,
            adapterImplemented = false,
            defaultBaseUrl = "https://openrouter.ai/api/v1",
            docsHint = "Direct Android adapter pending coordinator contract."
        ),
        ProviderDirectoryEntry(
            id = "xai",
            displayName = "xAI",
            shortCode = "XA",
            summary = "Grok models for real-time reasoning, coding, and vision.",
            declaredCapabilities = setOf(
                ModelCapability.TEXT,
                ModelCapability.REASONING,
                ModelCapability.CODING,
                ModelCapability.VISION
            ),
            supportedAuthMethods = setOf(AuthMethod.API_KEY),
            oauthConfigured = false,
            adapterImplemented = false,
            defaultBaseUrl = "https://api.x.ai/v1",
            docsHint = "Direct Android adapter pending coordinator contract."
        ),
        ProviderDirectoryEntry(
            id = "mistral",
            displayName = "Mistral",
            shortCode = "MS",
            summary = "Mistral Large and Codestral for multilingual text and code.",
            declaredCapabilities = setOf(
                ModelCapability.TEXT,
                ModelCapability.REASONING,
                ModelCapability.CODING,
                ModelCapability.VISION,
                ModelCapability.TOOL_CALLING
            ),
            supportedAuthMethods = setOf(AuthMethod.API_KEY),
            oauthConfigured = false,
            adapterImplemented = false,
            defaultBaseUrl = "https://api.mistral.ai/v1",
            docsHint = "Direct Android adapter pending coordinator contract."
        ),
        ProviderDirectoryEntry(
            id = "custom-openai-compatible",
            displayName = "Custom Provider",
            shortCode = "CP",
            summary = "Self-hosted or OpenAI-compatible custom endpoint (Ollama, vLLM, LM Studio).",
            declaredCapabilities = setOf(
                ModelCapability.TEXT,
                ModelCapability.CODING
            ),
            supportedAuthMethods = setOf(AuthMethod.API_KEY),
            oauthConfigured = false,
            adapterImplemented = false,
            requiresBaseUrl = true,
            docsHint = "Requires a custom HTTPS/local endpoint URL and API token."
        )
    )

    val models: List<ModelProfile> = listOf(
        ModelProfile(
            modelId = "gpt-4o-mini",
            providerId = "openai",
            displayName = "GPT-4o mini",
            capabilities = setOf(
                ModelCapability.TEXT,
                ModelCapability.REASONING,
                ModelCapability.CODING,
                ModelCapability.VISION,
                ModelCapability.TOOL_CALLING
            ),
            maxContextTokens = 128_000,
            maxOutputTokens = 16_384,
            supportsStreaming = true,
            supportsJsonMode = true,
            supportsParallelToolCalls = true,
            inputModalities = setOf("text", "image"),
            outputModalities = setOf("text"),
            requestAdapterAvailable = true,
            registryNote = "Default chat-completions adapter model."
        ),
        ModelProfile(
            modelId = "gpt-4o",
            providerId = "openai",
            displayName = "GPT-4o",
            capabilities = setOf(
                ModelCapability.TEXT,
                ModelCapability.REASONING,
                ModelCapability.CODING,
                ModelCapability.VISION,
                ModelCapability.TOOL_CALLING
            ),
            maxContextTokens = 128_000,
            maxOutputTokens = 16_384,
            supportsStreaming = true,
            supportsJsonMode = true,
            supportsParallelToolCalls = true,
            inputModalities = setOf("text", "image"),
            outputModalities = setOf("text"),
            requestAdapterAvailable = true,
            registryNote = "Chat-completions text adapter enabled."
        ),
        ModelProfile(
            modelId = "dall-e-3",
            providerId = "openai",
            displayName = "DALL-E 3",
            capabilities = setOf(ModelCapability.IMAGE),
            maxContextTokens = null,
            maxOutputTokens = null,
            supportsStreaming = false,
            supportsJsonMode = false,
            supportsParallelToolCalls = false,
            inputModalities = setOf("text"),
            outputModalities = setOf("image"),
            requestAdapterAvailable = false,
            registryNote = "Directory entry. Image endpoint adapter not connected in current build."
        ),
        ModelProfile(
            modelId = "claude-3-5-sonnet-20241022",
            providerId = "anthropic",
            displayName = "Claude 3.5 Sonnet",
            capabilities = setOf(
                ModelCapability.TEXT,
                ModelCapability.REASONING,
                ModelCapability.CODING,
                ModelCapability.VISION,
                ModelCapability.TOOL_CALLING
            ),
            maxContextTokens = 200_000,
            maxOutputTokens = 8_192,
            supportsStreaming = true,
            supportsJsonMode = true,
            supportsParallelToolCalls = true,
            inputModalities = setOf("text", "image"),
            outputModalities = setOf("text"),
            requestAdapterAvailable = false
        ),
        ModelProfile(
            modelId = "claude-3-5-haiku-20241022",
            providerId = "anthropic",
            displayName = "Claude 3.5 Haiku",
            capabilities = setOf(
                ModelCapability.TEXT,
                ModelCapability.REASONING,
                ModelCapability.CODING,
                ModelCapability.VISION,
                ModelCapability.TOOL_CALLING
            ),
            maxContextTokens = 200_000,
            maxOutputTokens = 8_192,
            supportsStreaming = true,
            supportsJsonMode = true,
            supportsParallelToolCalls = true,
            inputModalities = setOf("text", "image"),
            outputModalities = setOf("text"),
            requestAdapterAvailable = false
        ),
        ModelProfile(
            modelId = "gemini-1.5-pro",
            providerId = "gemini",
            displayName = "Gemini 1.5 Pro",
            capabilities = setOf(
                ModelCapability.TEXT,
                ModelCapability.REASONING,
                ModelCapability.CODING,
                ModelCapability.VIDEO,
                ModelCapability.AUDIO,
                ModelCapability.VISION,
                ModelCapability.TOOL_CALLING
            ),
            maxContextTokens = 2_000_000,
            maxOutputTokens = 8_192,
            supportsStreaming = true,
            supportsJsonMode = true,
            supportsParallelToolCalls = true,
            inputModalities = setOf("text", "image", "video", "audio", "pdf"),
            outputModalities = setOf("text"),
            requestAdapterAvailable = false
        ),
        ModelProfile(
            modelId = "gemini-1.5-flash",
            providerId = "gemini",
            displayName = "Gemini 1.5 Flash",
            capabilities = setOf(
                ModelCapability.TEXT,
                ModelCapability.REASONING,
                ModelCapability.CODING,
                ModelCapability.VIDEO,
                ModelCapability.AUDIO,
                ModelCapability.VISION,
                ModelCapability.TOOL_CALLING
            ),
            maxContextTokens = 1_000_000,
            maxOutputTokens = 8_192,
            supportsStreaming = true,
            supportsJsonMode = true,
            supportsParallelToolCalls = true,
            inputModalities = setOf("text", "image", "video", "audio", "pdf"),
            outputModalities = setOf("text"),
            requestAdapterAvailable = false
        ),
        ModelProfile(
            modelId = "gemini-2.0-flash-exp",
            providerId = "gemini",
            displayName = "Gemini 2.0 Flash",
            capabilities = setOf(
                ModelCapability.TEXT,
                ModelCapability.REASONING,
                ModelCapability.CODING,
                ModelCapability.IMAGE,
                ModelCapability.VIDEO,
                ModelCapability.AUDIO,
                ModelCapability.VISION,
                ModelCapability.TOOL_CALLING
            ),
            maxContextTokens = 1_000_000,
            maxOutputTokens = 8_192,
            supportsStreaming = true,
            supportsJsonMode = true,
            supportsParallelToolCalls = true,
            inputModalities = setOf("text", "image", "video", "audio", "pdf"),
            outputModalities = setOf("text", "image"),
            requestAdapterAvailable = false
        ),
        ModelProfile(
            modelId = "deepseek-chat",
            providerId = "deepseek",
            displayName = "DeepSeek V3",
            capabilities = setOf(
                ModelCapability.TEXT,
                ModelCapability.REASONING,
                ModelCapability.CODING,
                ModelCapability.TOOL_CALLING
            ),
            maxContextTokens = 64_000,
            maxOutputTokens = 8_192,
            supportsStreaming = true,
            supportsJsonMode = true,
            supportsParallelToolCalls = true,
            inputModalities = setOf("text"),
            outputModalities = setOf("text"),
            requestAdapterAvailable = false
        ),
        ModelProfile(
            modelId = "deepseek-reasoner",
            providerId = "deepseek",
            displayName = "DeepSeek R1",
            capabilities = setOf(
                ModelCapability.TEXT,
                ModelCapability.REASONING,
                ModelCapability.CODING
            ),
            maxContextTokens = 64_000,
            maxOutputTokens = 8_192,
            supportsStreaming = true,
            supportsJsonMode = false,
            supportsParallelToolCalls = false,
            inputModalities = setOf("text"),
            outputModalities = setOf("text"),
            requestAdapterAvailable = false
        ),
        ModelProfile(
            modelId = "openrouter/auto",
            providerId = "openrouter",
            displayName = "OpenRouter (Auto)",
            capabilities = setOf(
                ModelCapability.TEXT,
                ModelCapability.REASONING,
                ModelCapability.CODING
            ),
            maxContextTokens = null,
            maxOutputTokens = null,
            supportsStreaming = true,
            supportsJsonMode = true,
            supportsParallelToolCalls = false,
            inputModalities = setOf("text"),
            outputModalities = setOf("text"),
            requestAdapterAvailable = false,
            registryNote = "Capabilities depend on routed downstream model."
        ),
        ModelProfile(
            modelId = "grok-2-latest",
            providerId = "xai",
            displayName = "Grok 2",
            capabilities = setOf(
                ModelCapability.TEXT,
                ModelCapability.REASONING,
                ModelCapability.CODING,
                ModelCapability.VISION
            ),
            maxContextTokens = 131_072,
            maxOutputTokens = 8_192,
            supportsStreaming = true,
            supportsJsonMode = true,
            supportsParallelToolCalls = true,
            inputModalities = setOf("text", "image"),
            outputModalities = setOf("text"),
            requestAdapterAvailable = false
        ),
        ModelProfile(
            modelId = "mistral-large-latest",
            providerId = "mistral",
            displayName = "Mistral Large",
            capabilities = setOf(
                ModelCapability.TEXT,
                ModelCapability.REASONING,
                ModelCapability.CODING,
                ModelCapability.VISION,
                ModelCapability.TOOL_CALLING
            ),
            maxContextTokens = 128_000,
            maxOutputTokens = 8_192,
            supportsStreaming = true,
            supportsJsonMode = true,
            supportsParallelToolCalls = true,
            inputModalities = setOf("text", "image"),
            outputModalities = setOf("text"),
            requestAdapterAvailable = false
        )
    )

    val tools: List<ToolProfile> = listOf(
        ToolProfile(
            toolId = "stable-diffusion-xl",
            displayName = "Stable Diffusion XL",
            capabilities = setOf(ToolCapability.IMAGE_GENERATION_TOOL, ToolCapability.IMAGE_EDITING_TOOL),
            requiresApproval = true,
            engineName = "diffusers",
            localExecution = true,
            connectedInCurrentBuild = false,
            description = "External image generation & editing engine (requires connected tool backend)."
        ),
        ToolProfile(
            toolId = "flux",
            displayName = "FLUX.1",
            capabilities = setOf(ToolCapability.IMAGE_GENERATION_TOOL),
            requiresApproval = true,
            engineName = "diffusers",
            localExecution = true,
            connectedInCurrentBuild = false,
            description = "High-detail image generation pipeline (requires connected tool backend)."
        ),
        ToolProfile(
            toolId = "ffmpeg",
            displayName = "FFmpeg Video Processing",
            capabilities = setOf(ToolCapability.VIDEO_PROCESSING_TOOL, ToolCapability.AUDIO_PROCESSING_TOOL),
            requiresApproval = true,
            engineName = "ffmpeg",
            localExecution = true,
            connectedInCurrentBuild = false,
            description = "Media transcoding, clipping, and timeline assembly engine."
        ),
        ToolProfile(
            toolId = "python-executor",
            displayName = "Python Code Execution",
            capabilities = setOf(ToolCapability.CODE_EXECUTION, ToolCapability.FILE_SYSTEM),
            requiresApproval = true,
            engineName = "subprocess",
            localExecution = true,
            connectedInCurrentBuild = false,
            description = "Approval-gated local Python runner available via UE server."
        ),
        ToolProfile(
            toolId = "web-search",
            displayName = "Web Search",
            capabilities = setOf(ToolCapability.WEB_SEARCH),
            requiresApproval = false,
            engineName = "remote",
            localExecution = false,
            connectedInCurrentBuild = false,
            description = "Source-grounded research connector (not yet configured)."
        )
    )

    fun findProvider(id: String): ProviderDirectoryEntry? = providers.firstOrNull { it.id == id }

    fun findModel(modelId: String): ModelProfile? = models.firstOrNull { it.modelId == modelId }
}
