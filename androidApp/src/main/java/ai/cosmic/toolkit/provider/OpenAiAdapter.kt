package ai.cosmic.toolkit.provider

import ai.cosmic.toolkit.data.MessageEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class OpenAiValidationResult(
    val validated: Boolean,
    val modelCount: Int,
    val discoveredModelIds: List<String>
)

/**
 * Direct OpenAI HTTP adapter using Android's standard HttpURLConnection.
 * Zero simulated responses: every validation and chat call communicates with the live endpoint.
 */
class OpenAiAdapter(
    private val baseUrl: String = "https://api.openai.com/v1"
) : ProviderAdapter {

    override val providerId: String = "openai"

    override suspend fun validateCredential(apiKey: String): Result<Unit> =
        runCatching { validateApiKey(apiKey) }.map { }

    override suspend fun complete(
        apiKey: String,
        modelId: String,
        history: List<ChatTurn>
    ): Result<String> = runCatching {
        withContext(Dispatchers.IO) {
            val trimmed = apiKey.trim()
            require(trimmed.isNotEmpty()) { "OpenAI API key is not configured." }
            val messagesJson = JSONArray()
            for (turn in history.takeLast(20)) {
                messagesJson.put(
                    JSONObject()
                        .put("role", turn.role)
                        .put("content", turn.content)
                )
            }
            val body = JSONObject()
                .put("model", modelId)
                .put("messages", messagesJson)
                .toString()
            val responseText = executeRequest(
                endpoint = "$baseUrl/chat/completions",
                method = "POST",
                apiKey = trimmed,
                payload = body,
                timeoutMs = 90_000
            )
            val parsed = JSONObject(responseText)
            val choices = parsed.optJSONArray("choices")
                ?: throw IOException("Provider response did not contain choices.")
            if (choices.length() == 0) throw IOException("Provider returned an empty response.")
            choices.getJSONObject(0)
                .optJSONObject("message")
                ?.optString("content")
                ?.takeIf { it.isNotBlank() }
                ?: throw IOException("Provider returned blank message content.")
        }
    }

    suspend fun validateApiKey(apiKey: String): OpenAiValidationResult = withContext(Dispatchers.IO) {
        val trimmed = apiKey.trim()
        require(trimmed.isNotEmpty()) { "API key is required." }

        val responseText = executeRequest(
            endpoint = "$baseUrl/models",
            method = "GET",
            apiKey = trimmed,
            payload = null,
            timeoutMs = 25_000
        )

        val json = JSONObject(responseText)
        val data = json.optJSONArray("data") ?: JSONArray()
        val ids = buildList {
            for (index in 0 until data.length()) {
                val id = data.optJSONObject(index)?.optString("id").orEmpty()
                if (id.isNotBlank()) add(id)
            }
        }
        OpenAiValidationResult(
            validated = true,
            modelCount = ids.size,
            discoveredModelIds = ids
        )
    }

    suspend fun sendChatCompletion(
        apiKey: String,
        modelId: String,
        history: List<MessageEntity>,
        prompt: String
    ): String = withContext(Dispatchers.IO) {
        val trimmed = apiKey.trim()
        require(trimmed.isNotEmpty()) { "OpenAI API key is not configured." }

        val recentHistory = history
            .filter { !it.error && (it.role == "user" || it.role == "assistant") }
            .takeLast(20)
            .let { list ->
                if (list.lastOrNull()?.role == "user" && list.lastOrNull()?.content == prompt) {
                    list.dropLast(1)
                } else {
                    list
                }
            }

        val messagesJson = JSONArray()
        for (item in recentHistory) {
            messagesJson.put(
                JSONObject()
                    .put("role", item.role)
                    .put("content", item.content)
            )
        }
        messagesJson.put(
            JSONObject()
                .put("role", "user")
                .put("content", prompt)
        )

        val body = JSONObject()
            .put("model", modelId)
            .put("messages", messagesJson)
            .toString()

        val responseText = executeRequest(
            endpoint = "$baseUrl/chat/completions",
            method = "POST",
            apiKey = trimmed,
            payload = body,
            timeoutMs = 90_000
        )

        val parsed = JSONObject(responseText)
        val choices = parsed.optJSONArray("choices")
            ?: throw IOException("Provider response did not contain choices.")
        if (choices.length() == 0) {
            throw IOException("Provider returned an empty response.")
        }
        val content = choices.getJSONObject(0)
            .optJSONObject("message")
            ?.optString("content")
            .orEmpty()
        if (content.isBlank()) {
            throw IOException("Provider returned blank message content.")
        }
        content
    }

    suspend fun pingLocalServer(serverBaseUrl: String): String = withContext(Dispatchers.IO) {
        val cleanUrl = serverBaseUrl.trimEnd('/')
        val conn = (URL("$cleanUrl/api/health").openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 5_000
            readTimeout = 5_000
        }
        try {
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                throw IOException("Server returned HTTP $code")
            }
            val workspace = JSONObject(body).optString("workspace", cleanUrl)
            workspace
        } finally {
            conn.disconnect()
        }
    }

    suspend fun pingRemoteAgent(serverBaseUrl: String, accessToken: String?): String = withContext(Dispatchers.IO) {
        val cleanUrl = normalizeServerUrl(serverBaseUrl)
        val body = executeRequest(
            endpoint = "$cleanUrl/api/agent/ping",
            method = "GET",
            apiKey = accessToken?.trim().orEmpty(),
            payload = null,
            timeoutMs = 8_000
        )
        JSONObject(body).optString("agent", "COSMIC Python Agent")
    }

    suspend fun sendRemoteAgentMessage(
        serverBaseUrl: String,
        accessToken: String?,
        sessionId: String,
        prompt: String,
        providerId: String,
        modelId: String,
        history: List<MessageEntity>
    ): JSONObject = withContext(Dispatchers.IO) {
        val cleanUrl = normalizeServerUrl(serverBaseUrl)
        val turns = JSONArray()
        history.filter { it.role == "user" || it.role == "assistant" }.takeLast(40).forEach {
            turns.put(JSONObject().put("role", it.role).put("content", it.content))
        }
        val payload = JSONObject()
            .put("session_id", sessionId)
            .put("content", prompt)
            .put("provider", providerId)
            .put("model", modelId)
            .put("messages", turns)
        JSONObject(executeRequest(
            endpoint = "$cleanUrl/api/agent/message",
            method = "POST",
            apiKey = accessToken?.trim().orEmpty(),
            payload = payload.toString(),
            timeoutMs = 90_000
        ))
    }

    private fun normalizeServerUrl(serverBaseUrl: String): String {
        val clean = serverBaseUrl.trim().trimEnd('/')
        val uri = runCatching { java.net.URI(clean) }.getOrElse { throw IOException("Enter a valid remote server URL.") }
        if (uri.scheme !in setOf("http", "https") || uri.host.isNullOrBlank()) throw IOException("Remote server URL must start with http:// or https:// and include a host.")
        val localHost = uri.host in setOf("localhost", "127.0.0.1", "::1")
        if (!localHost && uri.scheme != "https") throw IOException("Use HTTPS for a remote agent server. Plain HTTP is allowed only for localhost.")
        return clean
    }

    private suspend fun executeRequest(
        endpoint: String,
        method: String,
        apiKey: String,
        payload: String?,
        timeoutMs: Int
    ): String = suspendCancellableCoroutine { continuation ->
        val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = timeoutMs
            readTimeout = timeoutMs
            if (apiKey.isNotBlank()) setRequestProperty("Authorization", "Bearer $apiKey")
            setRequestProperty("Accept", "application/json")
            if (payload != null) {
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
        }

        continuation.invokeOnCancellation {
            runCatching { connection.disconnect() }
        }

        try {
            if (payload != null) {
                connection.outputStream.use { out ->
                    out.write(payload.toByteArray(Charsets.UTF_8))
                }
            }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val responseBody = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code in 200..299) {
                if (continuation.isActive) {
                    continuation.resume(responseBody)
                }
            } else {
                val message = parseApiError(code, responseBody)
                if (continuation.isActive) {
                    continuation.resumeWithException(IOException(message))
                }
            }
        } catch (t: Throwable) {
            if (continuation.isActive) {
                val message = when (t) {
                    is IOException -> t.message ?: "Network error contacting provider."
                    else -> t.message ?: "Unexpected request failure."
                }
                continuation.resumeWithException(IOException(message, t))
            }
        } finally {
            runCatching { connection.disconnect() }
        }
    }

    private fun parseApiError(statusCode: Int, responseBody: String): String {
        val providerMsg = runCatching {
            JSONObject(responseBody).optJSONObject("error")?.optString("message")
        }.getOrNull()?.takeIf { it.isNotBlank() }

        return when (statusCode) {
            401 -> providerMsg ?: "Authentication rejected (401). Check your API key."
            403 -> providerMsg ?: "Access denied (403). Verify key permissions."
            429 -> providerMsg ?: "Rate limit or quota reached (429). Retry shortly."
            else -> providerMsg ?: "OpenAI request failed (HTTP $statusCode)."
        }
    }
}
