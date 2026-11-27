package com.bridge2phone.app.core.network

import kotlinx.serialization.Serializable

@Serializable
data class ApiErrorResponse(
    val code: String = "UNKNOWN",
    val message: String = "Request failed",
)

@Serializable
data class PairingStatus(
    val pairedCount: Int = 0,
    val pairingEnabled: Boolean = true,
    val codeExpiresAt: String? = null,
)

@Serializable
data class ServerCapabilities(
    val canListConversations: Boolean = false,
    val canCreateConversation: Boolean = false,
    val canContinueConversation: Boolean = false,
    val canCancelRun: Boolean = false,
    val canStreamTranscript: Boolean = true,
    val canSwitchModel: Boolean = true,
    val canSwitchPermissions: Boolean = true,
    val canBrowseFilesystem: Boolean = true,
    val hasLiveQuotaRefresh: Boolean = false,
    val canRespondApproval: Boolean = false,
)

@Serializable
data class PairedDeviceDto(
    val deviceId: String,
    val deviceName: String,
    val platform: String = "android",
    val pairedAt: String = "",
    val lastSeenAt: String = "",
    val remoteAddress: String? = null,
    val online: Boolean = false,
)

@Serializable
data class DevicesListResponse(
    val devices: List<PairedDeviceDto> = emptyList(),
)

@Serializable
data class ApprovalQuestionDto(
    val question: String,
    val options: List<String> = emptyList(),
    val isMultiSelect: Boolean = false,
)

@Serializable
data class ApprovalAnswerDto(
    val question: String,
    val selectedOptions: List<String> = emptyList(),
    val customText: String? = null,
)

@Serializable
data class PendingApprovalDto(
    val id: String,
    val conversationId: String,
    val trajectoryId: String = "",
    val stepIndex: Int = 0,
    val kind: String = "permission",
    val action: String = "",
    val target: String = "",
    val description: String = "",
    val suggestedPersistPattern: String? = null,
    val source: String = "hook",
    val canRespond: Boolean = true,
    val questions: List<ApprovalQuestionDto> = emptyList(),
    val artifactPath: String? = null,
    val planTitle: String? = null,
    val planContent: String? = null,
)

@Serializable
data class PendingApprovalsResponse(
    val conversationId: String,
    val approvals: List<PendingApprovalDto> = emptyList(),
)

@Serializable
data class RespondApprovalRequest(
    val decision: String,
    val answers: List<ApprovalAnswerDto>? = null,
    val comment: String? = null,
)

@Serializable
data class RespondApprovalResponse(
    val resolved: Boolean = true,
    val conversationId: String = "",
    val approvalId: String = "",
)

@Serializable
data class PairRequest(
    val code: String,
    val deviceName: String,
    val platform: String = "android",
    val appVersion: String = "0.1.0",
)

@Serializable
data class PairResponse(
    val deviceId: String,
    val token: String,
    val serverName: String,
    val protocolVersion: Int,
    val capabilities: ServerCapabilities,
)

@Serializable
data class HealthResponse(
    val ok: Boolean,
    val serverName: String,
    val version: String,
    val protocolVersion: Int,
    val antigravityConnected: Boolean,
    val pairing: PairingStatus,
    val timestamp: String,
)

@Serializable
data class ModelInfo(
    val id: String,
    val displayName: String,
    val provider: String,
    val contextWindowTokens: Int,
    val supportedEfforts: List<String> = emptyList(),
    val defaultEffort: String = "medium",
    val available: Boolean = true,
)

@Serializable
data class ConversationModelConfig(
    val modelId: String,
    val effort: String,
)

@Serializable
data class ModelsListResponse(
    val models: List<ModelInfo> = emptyList(),
    val defaultModelConfig: ConversationModelConfig,
)

@Serializable
data class ConversationPermissions(
    val toolExecutionPolicy: String = "request-review",
    val sandboxEnabled: Boolean = true,
    val nonWorkspaceFileAccess: String = "ask",
    val internetAccessPolicy: String = "ask",
    val scope: String = "conversation",
)

@Serializable
data class ContextUsage(
    val usedTokens: Int = 0,
    val inputTokens: Int = 0,
    val cacheReadTokens: Int = 0,
    val outputTokens: Int = 0,
    val contextWindowTokens: Int = 1_000_000,
    val remainingTokens: Int = 1_000_000,
    val usageRatio: Float = 0f,
    val source: String = "unavailable",
)

@Serializable
data class QuotaStatus(
    val remainingPercent: Float? = null,
    val usedTokens: Long? = null,
    val limitTokens: Long? = null,
    val resetAt: String? = null,
    val refreshInSeconds: Int? = null,
    val planLabel: String? = null,
    val source: String = "unavailable",
    val updatedAt: String = "",
)

@Serializable
data class QuotaResponse(
    val quota: QuotaStatus,
)

@Serializable
data class WorkspaceSummary(
    val id: String,
    val name: String,
    val rootPath: String,
    val conversationCount: Int = 0,
    val lastActiveAt: String? = null,
)

@Serializable
data class WorkspacesListResponse(
    val workspaces: List<WorkspaceSummary> = emptyList(),
)

@Serializable
data class FsRootEntry(
    val name: String,
    val path: String,
    val kind: String,
)

@Serializable
data class FsRootsResponse(
    val roots: List<FsRootEntry> = emptyList(),
)

@Serializable
data class FsBreadcrumb(
    val label: String,
    val path: String,
)

@Serializable
data class FsEntry(
    val name: String,
    val path: String,
    val isDirectory: Boolean,
    val isHidden: Boolean = false,
    val sizeBytes: Long? = null,
    val modifiedAt: String? = null,
)

@Serializable
data class FsListResponse(
    val currentPath: String,
    val parentPath: String? = null,
    val breadcrumbs: List<FsBreadcrumb> = emptyList(),
    val entries: List<FsEntry> = emptyList(),
)

@Serializable
data class FsMkdirRequest(
    val parentPath: String,
    val name: String,
)

@Serializable
data class CreateWorkspaceRequest(
    val rootPath: String,
    val name: String? = null,
    val initialPrompt: String? = null,
    val modelConfig: ConversationModelConfig? = null,
)

@Serializable
data class CreateWorkspaceResponse(
    val workspace: WorkspaceSummary,
    val conversation: ConversationSummary? = null,
)

@Serializable
data class ConversationSummary(
    val id: String,
    val title: String,
    val summary: String = "",
    val projectId: String = "outside-of-project",
    val workspaceName: String? = null,
    val workspacePath: String? = null,
    val runState: String = "RUN_STATE_IDLE",
    val createTime: String = "",
    val updateTime: String = "",
    val pinned: Boolean = false,
    val starred: Boolean = false,
    val archived: Boolean = false,
    val tags: List<String> = emptyList(),
    val modelConfig: ConversationModelConfig? = null,
    val permissions: ConversationPermissions? = null,
    val contextUsage: ContextUsage? = null,
)

@Serializable
data class ListConversationsResponse(
    val conversations: List<ConversationSummary> = emptyList(),
    val nextPageToken: String? = null,
)

@Serializable
data class CreateConversationRequest(
    val projectId: String? = null,
    val workspacePath: String? = null,
    val title: String? = null,
    val prompt: String? = null,
    val modelConfig: ConversationModelConfig? = null,
    val permissions: ConversationPermissions? = null,
    val tags: List<String>? = null,
)

@Serializable
data class ConversationEnvelope(
    val conversation: ConversationSummary,
)

@Serializable
data class UpdateConversationRequest(
    val title: String? = null,
    val pinned: Boolean? = null,
    val starred: Boolean? = null,
    val archived: Boolean? = null,
    val tags: List<String>? = null,
)

@Serializable
data class DeleteConversationResponse(
    val deleted: Boolean,
    val conversationId: String,
)

@Serializable
data class UpdateConversationSettingsRequest(
    val modelConfig: ConversationModelConfig? = null,
    val permissions: ConversationPermissions? = null,
)

@Serializable
data class UpdateConversationSettingsResponse(
    val conversationId: String,
    val modelConfig: ConversationModelConfig,
    val permissions: ConversationPermissions,
)

@Serializable
data class ContentBlockDto(
    val kind: String,
    val id: String,
    val text: String? = null,
    val isStreaming: Boolean? = null,
    val durationMs: Long? = null,
    val toolName: String? = null,
    val argsSummary: String? = null,
    val argsJson: String? = null,
    val status: String? = null,
    val output: String? = null,
    val title: String? = null,
    val path: String? = null,
    val summary: String? = null,
    val content: String? = null,
    val actionLabel: String? = null,
    val detail: String? = null,
)

@Serializable
data class MessageUsageDto(
    val inputTokens: Int = 0,
    val cacheReadTokens: Int = 0,
    val outputTokens: Int = 0,
)

@Serializable
data class ChatMessageDto(
    val id: String,
    val conversationId: String,
    val stepIndex: Int,
    val role: String,
    val status: String,
    val createdAt: String = "",
    val modelId: String? = null,
    val blocks: List<ContentBlockDto> = emptyList(),
    val usage: MessageUsageDto? = null,
)

@Serializable
data class GetMessagesResponse(
    val conversationId: String,
    val messages: List<ChatMessageDto> = emptyList(),
    val contextUsage: ContextUsage = ContextUsage(),
)

@Serializable
data class SendMessageRequest(
    val text: String,
    val clientMessageId: String? = null,
    val modelConfig: ConversationModelConfig? = null,
)

@Serializable
data class SendMessageResponse(
    val accepted: Boolean,
    val conversationId: String,
    val stepIndex: Int? = null,
)
