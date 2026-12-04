package ai.cosmic.toolkit.provider

/** Provider-neutral turn shape used between the agent, provider adapters, and Android UI. */
data class ChatTurn(val role: String, val content: String)
data class ChatResult(val content: String, val providerId: String, val modelId: String)

/** Implementations must report only capabilities they can actually execute. */
interface ProviderAdapter {
    val providerId: String
    suspend fun validateCredential(apiKey: String): Result<Unit>
    suspend fun complete(apiKey: String, modelId: String, history: List<ChatTurn>): Result<String>
}

data class AgentRequest(
    val sessionId: String,
    val content: String,
    val environment: ExecutionEnvironment,
    val providerId: String,
    val modelId: String
)

enum class ExecutionEnvironment { DEVICE, REMOTE }
