package com.bridge2phone.app

import android.app.Application
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.bridge2phone.app.core.design.ThemeMode
import com.bridge2phone.app.core.haptics.HapticIntensity
import com.bridge2phone.app.core.network.ApprovalAnswerDto
import com.bridge2phone.app.core.network.BridgeApiClient
import com.bridge2phone.app.core.network.BridgeApiException
import com.bridge2phone.app.core.network.BridgeWsClient
import com.bridge2phone.app.core.network.ChatMessageDto
import com.bridge2phone.app.core.network.ContentBlockDto
import com.bridge2phone.app.core.network.ContextUsage
import com.bridge2phone.app.core.network.ConversationModelConfig
import com.bridge2phone.app.core.network.ConversationPermissions
import com.bridge2phone.app.core.network.ConversationSummary
import com.bridge2phone.app.core.network.CreateConversationRequest
import com.bridge2phone.app.core.network.CreateWorkspaceRequest
import com.bridge2phone.app.core.network.FsListResponse
import com.bridge2phone.app.core.network.FsRootEntry
import com.bridge2phone.app.core.network.ModelInfo
import com.bridge2phone.app.core.network.PairRequest
import com.bridge2phone.app.core.network.PairedDeviceDto
import com.bridge2phone.app.core.network.PairingUriParser
import com.bridge2phone.app.core.network.PendingApprovalDto
import com.bridge2phone.app.core.network.QuotaStatus
import com.bridge2phone.app.core.network.SavedHostProfile
import com.bridge2phone.app.core.network.SendMessageRequest
import com.bridge2phone.app.core.network.ServerCapabilities
import com.bridge2phone.app.core.network.SessionStore
import com.bridge2phone.app.core.network.UpdateConversationRequest
import com.bridge2phone.app.core.network.UpdateConversationSettingsRequest
import com.bridge2phone.app.core.network.WorkspaceSummary
import com.bridge2phone.app.core.network.WsConnectionState
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonPrimitive
import java.time.Instant

data class BridgeUiState(
    val isPaired: Boolean = false,
    val isAddingHost: Boolean = false,
    val isConnecting: Boolean = false,
    val savedHosts: List<SavedHostProfile> = emptyList(),
    val activeHostId: String? = null,
    val activeDeviceId: String = "",
    val peerDevices: List<PairedDeviceDto> = emptyList(),
    val host: String = "10.0.2.2",
    val port: Int = 8765,
    val serverName: String = "",
    val connectionError: String? = null,
    val wsState: WsConnectionState = WsConnectionState.DISCONNECTED,
    val capabilities: ServerCapabilities = ServerCapabilities(),
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val hapticsEnabled: Boolean = true,
    val hapticIntensity: HapticIntensity = HapticIntensity.MEDIUM,
    val conversations: List<ConversationSummary> = emptyList(),
    val workspaces: List<WorkspaceSummary> = emptyList(),
    val models: List<ModelInfo> = emptyList(),
    val defaultModelConfig: ConversationModelConfig = ConversationModelConfig("gemini-4-neon", "medium"),
    val quota: QuotaStatus = QuotaStatus(),
    val activeConversationId: String? = null,
    val messages: List<ChatMessageDto> = emptyList(),
    val pendingApprovals: List<PendingApprovalDto> = emptyList(),
    val respondingApprovalId: String? = null,
    val contextUsage: ContextUsage = ContextUsage(),
    val isLoadingMessages: Boolean = false,
    val isSending: Boolean = false,
    val actionBanner: String? = null,
    val fsRoots: List<FsRootEntry> = emptyList(),
    val fsListing: FsListResponse? = null,
    val fsIncludeHidden: Boolean = false,
    val isLoadingFs: Boolean = false,
    val fsError: String? = null,
)

class BridgeViewModel(application: Application) : AndroidViewModel(application) {
    private val sessionStore = SessionStore(application)
    private val api = BridgeApiClient()
    private val wsClient = BridgeWsClient(api.httpClient, viewModelScope)

    private var activeProfile: SavedHostProfile? = sessionStore.loadActiveHost()

    private val _uiState = MutableStateFlow(
        BridgeUiState(
            isPaired = activeProfile != null,
            savedHosts = sessionStore.loadHosts(),
            activeHostId = activeProfile?.id,
            activeDeviceId = activeProfile?.deviceId.orEmpty(),
            host = activeProfile?.host ?: sessionStore.loadLastHost(),
            port = activeProfile?.port ?: sessionStore.loadLastPort(),
            serverName = activeProfile?.serverName.orEmpty(),
            themeMode = sessionStore.loadThemeMode(),
            hapticsEnabled = sessionStore.loadHapticsEnabled(),
            hapticIntensity = sessionStore.loadHapticIntensity(),
        ),
    )
    val uiState: StateFlow<BridgeUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            wsClient.connectionState.collect { wsState ->
                _uiState.update { it.copy(wsState = wsState) }
            }
        }
        viewModelScope.launch {
            wsClient.events.collect { event ->
                handleWsEvent(event)
            }
        }
        viewModelScope.launch {
            while (true) {
                delay(30_000)
                if (activeProfile != null) {
                    _uiState.update { state ->
                        val resetAt = state.quota.resetAt
                        val nextSec = if (!resetAt.isNullOrBlank()) {
                            runCatching {
                                val resetEpoch = Instant.parse(resetAt).epochSecond
                                val nowEpoch = Instant.now().epochSecond
                                (resetEpoch - nowEpoch).coerceAtLeast(0L).toInt()
                            }.getOrNull()
                        } else {
                            state.quota.refreshInSeconds?.let { (it - 30).coerceAtLeast(0) }
                        }
                        if (nextSec != null) {
                            state.copy(quota = state.quota.copy(refreshInSeconds = nextSec))
                        } else {
                            state
                        }
                    }
                    refreshQuota()
                }
            }
        }
        activeProfile?.let { profile ->
            wsClient.connect(profile.host, profile.port, profile.token)
            refreshAll()
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        sessionStore.saveThemeMode(mode)
        _uiState.update { it.copy(themeMode = mode) }
    }

    fun setHapticsEnabled(enabled: Boolean) {
        sessionStore.saveHapticsEnabled(enabled)
        _uiState.update { it.copy(hapticsEnabled = enabled) }
    }

    fun setHapticIntensity(intensity: HapticIntensity) {
        sessionStore.saveHapticIntensity(intensity)
        _uiState.update { it.copy(hapticIntensity = intensity) }
    }

    fun clearBanner() {
        _uiState.update { it.copy(actionBanner = null, connectionError = null) }
    }

    fun openAddHost() {
        _uiState.update { it.copy(isAddingHost = true, connectionError = null) }
    }

    fun closeAddHost() {
        _uiState.update { it.copy(isAddingHost = false, connectionError = null) }
    }

    fun pair(host: String, port: Int, code: String, onSuccess: () -> Unit = {}) {
        val cleanHost = host.trim()
        val cleanCode = code.trim()
        if (cleanHost.isEmpty() || port !in 1..65535 || cleanCode.isEmpty()) {
            _uiState.update { it.copy(connectionError = "请填写有效的 IP、端口与配对码") }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isConnecting = true, connectionError = null) }
            try {
                val res = api.pair(
                    cleanHost,
                    port,
                    PairRequest(
                        code = cleanCode,
                        deviceName = "${Build.MANUFACTURER} ${Build.MODEL}".trim(),
                    ),
                )
                val profile = SavedHostProfile(
                    id = "$cleanHost:$port",
                    host = cleanHost,
                    port = port,
                    token = res.token,
                    serverName = res.serverName,
                    deviceId = res.deviceId,
                    lastConnectedAt = System.currentTimeMillis(),
                )
                val hosts = sessionStore.upsertHost(profile, makeActive = true)
                activeProfile = profile
                wsClient.disconnect()
                _uiState.update {
                    it.copy(
                        isPaired = true,
                        isAddingHost = false,
                        isConnecting = false,
                        savedHosts = hosts,
                        activeHostId = profile.id,
                        activeDeviceId = profile.deviceId,
                        host = cleanHost,
                        port = port,
                        serverName = res.serverName,
                        capabilities = res.capabilities,
                        conversations = emptyList(),
                        messages = emptyList(),
                        pendingApprovals = emptyList(),
                        activeConversationId = null,
                        connectionError = null,
                    )
                }
                wsClient.connect(cleanHost, port, res.token)
                refreshAll()
                onSuccess()
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isConnecting = false,
                        connectionError = e.message ?: "连接失败，请检查 IP 与配对码",
                    )
                }
            }
        }
    }

    fun pairFromQrUri(rawUri: String, onSuccess: () -> Unit = {}) {
        val parsed = PairingUriParser.parse(rawUri)
        if (parsed == null) {
            _uiState.update { it.copy(connectionError = "无效的二维码或配对链接") }
            return
        }
        pair(parsed.host, parsed.port, parsed.code, onSuccess)
    }

    fun switchHost(profileId: String) {
        val target = _uiState.value.savedHosts.firstOrNull { it.id == profileId } ?: return
        if (activeProfile?.id == target.id && _uiState.value.isPaired && !_uiState.value.isAddingHost) {
            return
        }
        val updatedProfile = target.copy(lastConnectedAt = System.currentTimeMillis())
        val hosts = sessionStore.upsertHost(updatedProfile, makeActive = true)
        activeProfile = updatedProfile
        wsClient.disconnect()
        _uiState.update {
            it.copy(
                isPaired = true,
                isAddingHost = false,
                savedHosts = hosts,
                activeHostId = updatedProfile.id,
                activeDeviceId = updatedProfile.deviceId,
                host = updatedProfile.host,
                port = updatedProfile.port,
                serverName = updatedProfile.serverName,
                conversations = emptyList(),
                messages = emptyList(),
                pendingApprovals = emptyList(),
                peerDevices = emptyList(),
                activeConversationId = null,
                connectionError = null,
            )
        }
        wsClient.connect(updatedProfile.host, updatedProfile.port, updatedProfile.token)
        refreshAll()
    }

    fun removeSavedHost(profileId: String) {
        val wasActive = activeProfile?.id == profileId
        val remaining = sessionStore.removeHost(profileId)
        if (!wasActive) {
            _uiState.update { it.copy(savedHosts = remaining) }
            return
        }
        wsClient.disconnect()
        val next = remaining.firstOrNull()
        activeProfile = next
        if (next != null) {
            sessionStore.setActiveHostId(next.id)
            _uiState.update {
                it.copy(
                    isPaired = true,
                    savedHosts = remaining,
                    activeHostId = next.id,
                    activeDeviceId = next.deviceId,
                    host = next.host,
                    port = next.port,
                    serverName = next.serverName,
                    conversations = emptyList(),
                    messages = emptyList(),
                    pendingApprovals = emptyList(),
                    activeConversationId = null,
                )
            }
            wsClient.connect(next.host, next.port, next.token)
            refreshAll()
        } else {
            _uiState.update {
                it.copy(
                    isPaired = false,
                    isAddingHost = false,
                    savedHosts = emptyList(),
                    activeHostId = null,
                    activeDeviceId = "",
                    peerDevices = emptyList(),
                    conversations = emptyList(),
                    messages = emptyList(),
                    pendingApprovals = emptyList(),
                    activeConversationId = null,
                    wsState = WsConnectionState.DISCONNECTED,
                )
            }
        }
    }

    fun disconnect() {
        val id = activeProfile?.id
        if (id != null) {
            removeSavedHost(id)
        } else {
            wsClient.disconnect()
            _uiState.update { it.copy(isPaired = false, wsState = WsConnectionState.DISCONNECTED) }
        }
    }

    fun loadPeerDevices() {
        val profile = activeProfile ?: return
        viewModelScope.launch {
            runCatching { api.listDevices(profile.host, profile.port, profile.token) }
                .onSuccess { res -> _uiState.update { it.copy(peerDevices = res.devices) } }
        }
    }

    fun revokePeerDevice(deviceId: String) {
        val profile = activeProfile ?: return
        viewModelScope.launch {
            runCatching { api.revokeDevice(profile.host, profile.port, profile.token, deviceId) }
                .onSuccess {
                    if (deviceId == profile.deviceId) {
                        removeSavedHost(profile.id)
                    } else {
                        loadPeerDevices()
                    }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(actionBanner = err.message ?: "移除设备失败") }
                }
        }
    }

    fun refreshAll() {
        val profile = activeProfile ?: return
        viewModelScope.launch {
            try {
                val capsDef = async { runCatching { api.capabilities(profile.host, profile.port, profile.token) }.getOrNull() }
                val modelsDef = async { runCatching { api.models(profile.host, profile.port, profile.token) }.getOrNull() }
                val quotaDef = async { runCatching { api.quota(profile.host, profile.port, profile.token) }.getOrNull() }
                val wsDef = async { runCatching { api.workspaces(profile.host, profile.port, profile.token) }.getOrNull() }
                val convDef = async { runCatching { api.listConversations(profile.host, profile.port, profile.token) }.getOrNull() }
                val devDef = async { runCatching { api.listDevices(profile.host, profile.port, profile.token) }.getOrNull() }

                val caps = capsDef.await()
                val models = modelsDef.await()
                val quota = quotaDef.await()
                val workspaces = wsDef.await()
                val convs = convDef.await()
                val devices = devDef.await()

                _uiState.update { state ->
                    val nextActive = state.activeConversationId
                        ?.takeIf { id -> convs?.conversations?.any { it.id == id } == true }
                        ?: convs?.conversations?.firstOrNull()?.id

                    state.copy(
                        capabilities = caps ?: state.capabilities,
                        models = models?.models ?: state.models,
                        defaultModelConfig = models?.defaultModelConfig ?: state.defaultModelConfig,
                        quota = quota?.quota ?: state.quota,
                        workspaces = (workspaces?.workspaces ?: state.workspaces).distinctBy { it.id },
                        conversations = (convs?.conversations ?: state.conversations).distinctBy { it.id },
                        peerDevices = devices?.devices ?: state.peerDevices,
                        activeConversationId = nextActive,
                    )
                }

                _uiState.value.activeConversationId?.let { selectConversation(it) }
            } catch (e: BridgeApiException) {
                if (e.statusCode == 401) {
                    disconnect()
                    _uiState.update { it.copy(connectionError = "设备授权已失效，请重新配对") }
                }
            }
        }
    }

    fun refreshQuota() {
        val profile = activeProfile ?: return
        viewModelScope.launch {
            runCatching { api.quota(profile.host, profile.port, profile.token) }
                .onSuccess { res -> _uiState.update { it.copy(quota = res.quota) } }
        }
    }

    fun selectConversation(conversationId: String) {
        val profile = activeProfile ?: return
        _uiState.update {
            it.copy(
                activeConversationId = conversationId,
                isLoadingMessages = true,
                pendingApprovals = emptyList(),
            )
        }
        wsClient.subscribeConversation(conversationId)
        viewModelScope.launch {
            val msgsDef = async {
                runCatching { api.getMessages(profile.host, profile.port, profile.token, conversationId) }
            }
            val approvalsDef = async {
                runCatching { api.getApprovals(profile.host, profile.port, profile.token, conversationId) }.getOrNull()
            }

            val msgsRes = msgsDef.await()
            val approvalsRes = approvalsDef.await()

            msgsRes.onSuccess { res ->
                if (_uiState.value.activeConversationId == conversationId) {
                    _uiState.update {
                        it.copy(
                            messages = res.messages.distinctBy { m -> m.id },
                            contextUsage = res.contextUsage,
                            pendingApprovals = approvalsRes?.approvals ?: it.pendingApprovals,
                            isLoadingMessages = false,
                        )
                    }
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isLoadingMessages = false,
                        actionBanner = err.message ?: "读取对话失败",
                    )
                }
            }
        }
    }

    fun respondApproval(
        approvalId: String,
        decision: String,
        answers: List<ApprovalAnswerDto>? = null,
        comment: String? = null,
    ) {
        val profile = activeProfile ?: return
        val convId = _uiState.value.activeConversationId ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(respondingApprovalId = approvalId, actionBanner = null) }
            runCatching {
                api.respondApproval(
                    profile.host,
                    profile.port,
                    profile.token,
                    convId,
                    approvalId,
                    decision,
                    answers,
                    comment,
                )
            }.onSuccess {
                _uiState.update { state ->
                    state.copy(
                        respondingApprovalId = null,
                        actionBanner = null,
                        pendingApprovals = state.pendingApprovals.filterNot { it.id == approvalId },
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        respondingApprovalId = null,
                        actionBanner = err.message ?: "审批提交失败",
                    )
                }
            }
        }
    }

    fun createConversation(title: String? = null, prompt: String? = null, projectId: String? = null) {
        val profile = activeProfile ?: return
        viewModelScope.launch {
            runCatching {
                api.createConversation(
                    profile.host,
                    profile.port,
                    profile.token,
                    CreateConversationRequest(
                        projectId = projectId,
                        title = title?.takeIf { it.isNotBlank() },
                        prompt = prompt?.takeIf { it.isNotBlank() },
                        modelConfig = _uiState.value.defaultModelConfig,
                    ),
                )
            }.onSuccess { env ->
                _uiState.update { state ->
                    state.copy(conversations = (listOf(env.conversation) + state.conversations).distinctBy { it.id })
                }
                selectConversation(env.conversation.id)
            }.onFailure { err ->
                _uiState.update { it.copy(actionBanner = err.message ?: "创建对话失败") }
            }
        }
    }

    fun updateConversation(
        id: String,
        title: String? = null,
        pinned: Boolean? = null,
        starred: Boolean? = null,
        archived: Boolean? = null,
    ) {
        val profile = activeProfile ?: return
        viewModelScope.launch {
            runCatching {
                api.updateConversation(
                    profile.host,
                    profile.port,
                    profile.token,
                    id,
                    UpdateConversationRequest(title = title, pinned = pinned, starred = starred, archived = archived),
                )
            }.onSuccess { env ->
                _uiState.update { state ->
                    val updated = state.conversations
                        .map { if (it.id == id) env.conversation else it }
                        .filterNot { it.archived }
                        .distinctBy { it.id }
                    state.copy(conversations = updated)
                }
            }.onFailure { err ->
                _uiState.update { it.copy(actionBanner = err.message ?: "更新对话失败") }
            }
        }
    }

    fun deleteConversation(id: String) {
        val profile = activeProfile ?: return
        viewModelScope.launch {
            runCatching { api.deleteConversation(profile.host, profile.port, profile.token, id) }
                .onSuccess {
                    _uiState.update { state ->
                        val remaining = state.conversations.filterNot { it.id == id }
                        val nextActive = if (state.activeConversationId == id) remaining.firstOrNull()?.id else state.activeConversationId
                        state.copy(
                            conversations = remaining,
                            activeConversationId = nextActive,
                            messages = if (state.activeConversationId == id) emptyList() else state.messages,
                            pendingApprovals = if (state.activeConversationId == id) emptyList() else state.pendingApprovals,
                        )
                    }
                    _uiState.value.activeConversationId?.let { selectConversation(it) }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(actionBanner = err.message ?: "删除对话失败") }
                }
        }
    }

    fun sendMessage(text: String) {
        val cleanText = text.trim()
        val profile = activeProfile ?: return
        val convId = _uiState.value.activeConversationId ?: return
        if (cleanText.isEmpty()) return

        val optimisticId = "optimistic-${System.currentTimeMillis()}"
        val optimisticMsg = ChatMessageDto(
            id = optimisticId,
            conversationId = convId,
            stepIndex = Int.MAX_VALUE,
            role = "user",
            status = "done",
            blocks = listOf(
                ContentBlockDto(
                    kind = "markdown",
                    id = "$optimisticId-md",
                    text = cleanText,
                ),
            ),
        )

        viewModelScope.launch {
            _uiState.update { state ->
                state.copy(
                    isSending = true,
                    actionBanner = null,
                    messages = state.messages + optimisticMsg,
                    conversations = state.conversations.map { c ->
                        if (c.id == convId) c.copy(runState = "RUN_STATE_RUNNING") else c
                    },
                )
            }
            val activeConv = _uiState.value.conversations.firstOrNull { it.id == convId }
            runCatching {
                api.sendMessage(
                    profile.host,
                    profile.port,
                    profile.token,
                    convId,
                    SendMessageRequest(
                        text = cleanText,
                        modelConfig = activeConv?.modelConfig,
                    ),
                )
            }.onSuccess {
                _uiState.update { it.copy(isSending = false) }
                wsClient.subscribeConversation(convId)
                for (waitMs in listOf(500L, 1500L)) {
                    delay(waitMs)
                    if (_uiState.value.activeConversationId != convId) break
                    runCatching { api.getMessages(profile.host, profile.port, profile.token, convId) }
                        .onSuccess { res ->
                            if (_uiState.value.activeConversationId == convId && res.messages.isNotEmpty()) {
                                _uiState.update {
                                    it.copy(
                                        messages = res.messages.distinctBy { m -> m.id },
                                        contextUsage = res.contextUsage,
                                    )
                                }
                            }
                        }
                }
            }.onFailure { err ->
                _uiState.update { state ->
                    state.copy(
                        isSending = false,
                        messages = state.messages.filterNot { it.id == optimisticId },
                        actionBanner = err.message ?: "发送消息失败",
                    )
                }
            }
        }
    }

    fun cancelRun() {
        val profile = activeProfile ?: return
        val convId = _uiState.value.activeConversationId ?: return
        _uiState.update { state ->
            state.copy(
                conversations = state.conversations.map { c ->
                    if (c.id == convId) c.copy(runState = "RUN_STATE_CANCELLING") else c
                },
            )
        }
        viewModelScope.launch {
            runCatching { api.cancelRun(profile.host, profile.port, profile.token, convId) }
                .onFailure { err ->
                    _uiState.update { it.copy(actionBanner = err.message ?: "停止生成失败") }
                }
        }
    }

    fun updateConversationSettings(
        conversationId: String,
        modelConfig: ConversationModelConfig? = null,
        permissions: ConversationPermissions? = null,
    ) {
        val profile = activeProfile ?: return
        viewModelScope.launch {
            runCatching {
                api.updateConversationSettings(
                    profile.host,
                    profile.port,
                    profile.token,
                    conversationId,
                    UpdateConversationSettingsRequest(modelConfig, permissions),
                )
            }.onSuccess { res ->
                _uiState.update { state ->
                    state.copy(
                        conversations = state.conversations.map { conv ->
                            if (conv.id == conversationId) {
                                conv.copy(modelConfig = res.modelConfig, permissions = res.permissions)
                            } else {
                                conv
                            }
                        },
                    )
                }
            }.onFailure { err ->
                _uiState.update { it.copy(actionBanner = err.message ?: "更新设置失败") }
            }
        }
    }

    fun openWorkspaceBrowser() {
        val profile = activeProfile ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingFs = true, fsError = null) }
            runCatching { api.fsRoots(profile.host, profile.port, profile.token) }
                .onSuccess { res ->
                    _uiState.update { it.copy(fsRoots = res.roots) }
                    val initialPath = res.roots.firstOrNull()?.path
                    if (initialPath != null) {
                        browseDirectory(initialPath)
                    } else {
                        _uiState.update { it.copy(isLoadingFs = false) }
                    }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isLoadingFs = false, fsError = err.message ?: "无法读取目录") }
                }
        }
    }

    fun browseDirectory(path: String, includeHidden: Boolean = _uiState.value.fsIncludeHidden) {
        val profile = activeProfile ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingFs = true, fsError = null, fsIncludeHidden = includeHidden) }
            runCatching { api.fsList(profile.host, profile.port, profile.token, path, includeHidden) }
                .onSuccess { listing ->
                    _uiState.update { it.copy(fsListing = listing, isLoadingFs = false) }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isLoadingFs = false, fsError = err.message ?: "读取目录失败") }
                }
        }
    }

    fun createFolder(parentPath: String, folderName: String) {
        val profile = activeProfile ?: return
        viewModelScope.launch {
            runCatching { api.fsMkdir(profile.host, profile.port, profile.token, parentPath, folderName) }
                .onSuccess { browseDirectory(parentPath) }
                .onFailure { err ->
                    _uiState.update { it.copy(fsError = err.message ?: "新建文件夹失败") }
                }
        }
    }

    fun createWorkspace(rootPath: String, name: String?, initialPrompt: String?, onDone: () -> Unit) {
        val profile = activeProfile ?: return
        viewModelScope.launch {
            runCatching {
                api.createWorkspace(
                    profile.host,
                    profile.port,
                    profile.token,
                    CreateWorkspaceRequest(
                        rootPath = rootPath,
                        name = name?.takeIf { it.isNotBlank() },
                        initialPrompt = initialPrompt?.takeIf { it.isNotBlank() },
                        modelConfig = _uiState.value.defaultModelConfig,
                    ),
                )
            }.onSuccess { res ->
                _uiState.update { state ->
                    val updatedWs = (listOf(res.workspace) + state.workspaces).distinctBy { it.id }
                    val updatedConvs = if (res.conversation != null) {
                        (listOf(res.conversation) + state.conversations).distinctBy { it.id }
                    } else {
                        state.conversations
                    }
                    state.copy(
                        workspaces = updatedWs,
                        conversations = updatedConvs,
                        activeConversationId = res.conversation?.id ?: state.activeConversationId,
                    )
                }
                res.conversation?.let { selectConversation(it.id) }
                onDone()
            }.onFailure { err ->
                _uiState.update { it.copy(fsError = err.message ?: "创建工作区失败") }
            }
        }
    }

    private fun handleWsEvent(event: JsonObject) {
        val type = event["type"]?.jsonPrimitive?.content ?: return
        when (type) {
            "connected" -> {
                val devId = event["deviceId"]?.jsonPrimitive?.content
                if (!devId.isNullOrBlank() && _uiState.value.activeDeviceId.isBlank()) {
                    _uiState.update { it.copy(activeDeviceId = devId) }
                }
            }
            "conversation_list_updated" -> {
                val listEl = event["conversations"] ?: return
                val list = runCatching { api.json.decodeFromJsonElement<List<ConversationSummary>>(listEl) }.getOrNull() ?: return
                _uiState.update { it.copy(conversations = list.distinctBy { c -> c.id }) }
            }
            "conversation_updated" -> {
                val convEl = event["conversation"] ?: return
                val conv = runCatching { api.json.decodeFromJsonElement<ConversationSummary>(convEl) }.getOrNull() ?: return
                _uiState.update { state ->
                    val exists = state.conversations.any { it.id == conv.id }
                    val updated = if (exists) {
                        state.conversations.map { if (it.id == conv.id) conv else it }
                    } else {
                        listOf(conv) + state.conversations
                    }
                    state.copy(conversations = updated.distinctBy { it.id })
                }
            }
            "conversation_deleted" -> {
                val id = event["conversationId"]?.jsonPrimitive?.content ?: return
                _uiState.update { state ->
                    state.copy(conversations = state.conversations.filterNot { it.id == id })
                }
            }
            "message_step_upsert" -> {
                val convId = event["conversationId"]?.jsonPrimitive?.content ?: return
                if (convId != _uiState.value.activeConversationId) return
                val msgEl = event["message"] ?: return
                val msg = runCatching { api.json.decodeFromJsonElement<ChatMessageDto>(msgEl) }.getOrNull() ?: return
                _uiState.update { state ->
                    val cleaned = state.messages.filterNot { it.id.startsWith("optimistic-") }
                    val exists = cleaned.any { it.id == msg.id }
                    val next = if (exists) {
                        cleaned.map { if (it.id == msg.id) msg else it }
                    } else {
                        (cleaned + msg).sortedBy { it.stepIndex }
                    }
                    state.copy(messages = next.distinctBy { it.id })
                }
            }
            "context_usage_updated" -> {
                val convId = event["conversationId"]?.jsonPrimitive?.content ?: return
                if (convId != _uiState.value.activeConversationId) return
                val usageEl = event["contextUsage"] ?: return
                val usage = runCatching { api.json.decodeFromJsonElement<ContextUsage>(usageEl) }.getOrNull() ?: return
                _uiState.update { it.copy(contextUsage = usage) }
            }
            "quota_updated" -> {
                val quotaEl = event["quota"] ?: return
                val quota = runCatching { api.json.decodeFromJsonElement<QuotaStatus>(quotaEl) }.getOrNull() ?: return
                _uiState.update { it.copy(quota = quota) }
            }
            "models_updated" -> {
                val modelsEl = event["models"] ?: return
                val models = runCatching { api.json.decodeFromJsonElement<List<ModelInfo>>(modelsEl) }.getOrNull() ?: return
                _uiState.update { it.copy(models = models) }
            }
            "devices_updated" -> {
                val devicesEl = event["devices"] ?: return
                val list = runCatching { api.json.decodeFromJsonElement<List<PairedDeviceDto>>(devicesEl) }.getOrNull() ?: return
                _uiState.update { it.copy(peerDevices = list) }
            }
            "workspaces_updated" -> {
                val wsEl = event["workspaces"] ?: return
                val list = runCatching { api.json.decodeFromJsonElement<List<WorkspaceSummary>>(wsEl) }.getOrNull() ?: return
                _uiState.update { it.copy(workspaces = list.distinctBy { w -> w.id }) }
            }
            "pending_approvals_updated" -> {
                val convId = event["conversationId"]?.jsonPrimitive?.content ?: return
                if (convId != _uiState.value.activeConversationId) return
                val appEl = event["approvals"] ?: return
                val list = runCatching { api.json.decodeFromJsonElement<List<PendingApprovalDto>>(appEl) }.getOrNull() ?: return
                _uiState.update { it.copy(pendingApprovals = list) }
            }
        }
    }

    override fun onCleared() {
        wsClient.disconnect()
        super.onCleared()
    }
}
