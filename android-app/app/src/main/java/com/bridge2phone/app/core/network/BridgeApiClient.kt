package com.bridge2phone.app.core.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

class BridgeApiException(val statusCode: Int, message: String) : Exception(message)

class BridgeApiClient {
    val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = false
    }

    val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()

    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    private fun baseUrl(host: String, port: Int): String = "http://$host:$port"

    private suspend inline fun <reified T> execute(
        method: String,
        url: String,
        token: String? = null,
        bodyJson: String? = null,
    ): T = withContext(Dispatchers.IO) {
        val builder = Request.Builder().url(url)
        if (!token.isNullOrBlank()) {
            builder.header("Authorization", "Bearer $token")
        }
        val reqBody = bodyJson?.toRequestBody(jsonMedia)
        when (method) {
            "GET" -> builder.get()
            "POST" -> builder.post(reqBody ?: "".toRequestBody(jsonMedia))
            "PATCH" -> builder.patch(reqBody ?: "".toRequestBody(jsonMedia))
            "DELETE" -> builder.delete(reqBody)
        }
        httpClient.newCall(builder.build()).execute().use { res ->
            val raw = res.body?.string().orEmpty()
            if (!res.isSuccessful) {
                val parsedErr = runCatching { json.decodeFromString<ApiErrorResponse>(raw) }.getOrNull()
                throw BridgeApiException(
                    res.code,
                    parsedErr?.message ?: "HTTP ${res.code}: ${raw.ifBlank { res.message }}",
                )
            }
            json.decodeFromString<T>(raw)
        }
    }

    suspend fun health(host: String, port: Int): HealthResponse =
        execute("GET", "${baseUrl(host, port)}/api/v1/health")

    suspend fun pair(host: String, port: Int, request: PairRequest): PairResponse =
        execute("POST", "${baseUrl(host, port)}/api/v1/auth/pair", bodyJson = json.encodeToString(request))

    suspend fun capabilities(host: String, port: Int, token: String): ServerCapabilities {
        @kotlinx.serialization.Serializable
        data class Wrapper(val capabilities: ServerCapabilities)
        return execute<Wrapper>("GET", "${baseUrl(host, port)}/api/v1/capabilities", token).capabilities
    }

    suspend fun listDevices(host: String, port: Int, token: String): DevicesListResponse =
        execute("GET", "${baseUrl(host, port)}/api/v1/auth/devices", token)

    suspend fun revokeDevice(host: String, port: Int, token: String, deviceId: String) {
        @kotlinx.serialization.Serializable
        data class Wrapper(val revoked: Boolean = true)
        execute<Wrapper>(
            "DELETE",
            "${baseUrl(host, port)}/api/v1/auth/devices/${URLEncoder.encode(deviceId, "UTF-8")}",
            token,
        )
    }

    suspend fun getApprovals(
        host: String,
        port: Int,
        token: String,
        conversationId: String,
    ): PendingApprovalsResponse =
        execute(
            "GET",
            "${baseUrl(host, port)}/api/v1/conversations/${URLEncoder.encode(conversationId, "UTF-8")}/approvals",
            token,
        )

    suspend fun respondApproval(
        host: String,
        port: Int,
        token: String,
        conversationId: String,
        approvalId: String,
        decision: String,
        answers: List<ApprovalAnswerDto>? = null,
        comment: String? = null,
    ): RespondApprovalResponse =
        execute(
            "POST",
            "${baseUrl(host, port)}/api/v1/conversations/${URLEncoder.encode(conversationId, "UTF-8")}/approvals/${URLEncoder.encode(approvalId, "UTF-8")}",
            token,
            json.encodeToString(RespondApprovalRequest(decision, answers, comment)),
        )

    suspend fun models(host: String, port: Int, token: String): ModelsListResponse =
        execute("GET", "${baseUrl(host, port)}/api/v1/models", token)

    suspend fun quota(host: String, port: Int, token: String): QuotaResponse =
        execute("GET", "${baseUrl(host, port)}/api/v1/quota", token)

    suspend fun workspaces(host: String, port: Int, token: String): WorkspacesListResponse =
        execute("GET", "${baseUrl(host, port)}/api/v1/workspaces", token)

    suspend fun createWorkspace(
        host: String,
        port: Int,
        token: String,
        request: CreateWorkspaceRequest,
    ): CreateWorkspaceResponse =
        execute("POST", "${baseUrl(host, port)}/api/v1/workspaces", token, json.encodeToString(request))

    suspend fun fsRoots(host: String, port: Int, token: String): FsRootsResponse =
        execute("GET", "${baseUrl(host, port)}/api/v1/fs/roots", token)

    suspend fun fsList(
        host: String,
        port: Int,
        token: String,
        path: String,
        includeHidden: Boolean,
    ): FsListResponse {
        val enc = URLEncoder.encode(path, "UTF-8")
        return execute(
            "GET",
            "${baseUrl(host, port)}/api/v1/fs/list?path=$enc&includeHidden=$includeHidden",
            token,
        )
    }

    suspend fun fsMkdir(
        host: String,
        port: Int,
        token: String,
        parentPath: String,
        name: String,
    ): FsEntry {
        @kotlinx.serialization.Serializable
        data class Wrapper(val entry: FsEntry)
        return execute<Wrapper>(
            "POST",
            "${baseUrl(host, port)}/api/v1/fs/mkdir",
            token,
            json.encodeToString(FsMkdirRequest(parentPath, name)),
        ).entry
    }

    suspend fun listConversations(
        host: String,
        port: Int,
        token: String,
        includeArchived: Boolean = false,
    ): ListConversationsResponse =
        execute("GET", "${baseUrl(host, port)}/api/v1/conversations?includeArchived=$includeArchived", token)

    suspend fun createConversation(
        host: String,
        port: Int,
        token: String,
        request: CreateConversationRequest,
    ): ConversationEnvelope =
        execute("POST", "${baseUrl(host, port)}/api/v1/conversations", token, json.encodeToString(request))

    suspend fun updateConversation(
        host: String,
        port: Int,
        token: String,
        id: String,
        request: UpdateConversationRequest,
    ): ConversationEnvelope =
        execute(
            "PATCH",
            "${baseUrl(host, port)}/api/v1/conversations/${URLEncoder.encode(id, "UTF-8")}",
            token,
            json.encodeToString(request),
        )

    suspend fun deleteConversation(
        host: String,
        port: Int,
        token: String,
        id: String,
    ): DeleteConversationResponse =
        execute(
            "DELETE",
            "${baseUrl(host, port)}/api/v1/conversations/${URLEncoder.encode(id, "UTF-8")}",
            token,
        )

    suspend fun getMessages(
        host: String,
        port: Int,
        token: String,
        id: String,
    ): GetMessagesResponse =
        execute(
            "GET",
            "${baseUrl(host, port)}/api/v1/conversations/${URLEncoder.encode(id, "UTF-8")}/messages",
            token,
        )

    suspend fun sendMessage(
        host: String,
        port: Int,
        token: String,
        id: String,
        request: SendMessageRequest,
    ): SendMessageResponse =
        execute(
            "POST",
            "${baseUrl(host, port)}/api/v1/conversations/${URLEncoder.encode(id, "UTF-8")}/messages",
            token,
            json.encodeToString(request),
        )

    suspend fun cancelRun(
        host: String,
        port: Int,
        token: String,
        id: String,
    ) {
        @kotlinx.serialization.Serializable
        data class Wrapper(val cancelled: Boolean = true)
        execute<Wrapper>(
            "POST",
            "${baseUrl(host, port)}/api/v1/conversations/${URLEncoder.encode(id, "UTF-8")}/cancel",
            token,
            "{}",
        )
    }

    suspend fun updateConversationSettings(
        host: String,
        port: Int,
        token: String,
        id: String,
        request: UpdateConversationSettingsRequest,
    ): UpdateConversationSettingsResponse =
        execute(
            "PATCH",
            "${baseUrl(host, port)}/api/v1/conversations/${URLEncoder.encode(id, "UTF-8")}/settings",
            token,
            json.encodeToString(request),
        )
}
