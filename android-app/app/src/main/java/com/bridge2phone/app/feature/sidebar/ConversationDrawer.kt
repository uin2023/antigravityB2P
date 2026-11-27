package com.bridge2phone.app.feature.sidebar

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bridge2phone.app.BridgeUiState
import com.bridge2phone.app.R
import com.bridge2phone.app.core.design.BouncyPillButton
import com.bridge2phone.app.core.design.ClayIcon
import com.bridge2phone.app.core.design.EditorialShapes
import com.bridge2phone.app.core.design.EditorialTextStyles
import com.bridge2phone.app.core.design.LocalEditorialClay
import com.bridge2phone.app.core.design.QuotaCountdownBadge
import com.bridge2phone.app.core.haptics.LocalHapticEngine
import com.bridge2phone.app.core.network.ConversationSummary
import com.bridge2phone.app.core.network.WsConnectionState

@Composable
fun ConversationDrawer(
    state: BridgeUiState,
    onSelectConversation: (String) -> Unit,
    onNewConversation: () -> Unit,
    onOpenWorkspacePicker: () -> Unit,
    onRenameConversation: (String, String) -> Unit,
    onTogglePin: (ConversationSummary) -> Unit,
    onToggleStar: (ConversationSummary) -> Unit,
    onArchiveConversation: (String) -> Unit,
    onDeleteConversation: (String) -> Unit,
    onRefreshQuota: () -> Unit,
    onOpenDeviceManager: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val p = LocalEditorialClay.current
    val haptics = LocalHapticEngine.current

    var query by remember { mutableStateOf("") }
    var selectedWorkspaceId by remember { mutableStateOf<String?>(null) }
    var deleteTarget by remember { mutableStateOf<ConversationSummary?>(null) }
    var renameTarget by remember { mutableStateOf<ConversationSummary?>(null) }
    var renameInput by remember { mutableStateOf("") }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = p.clay,
        unfocusedBorderColor = p.border,
        focusedTextColor = p.text,
        unfocusedTextColor = p.text,
        focusedContainerColor = p.surface,
        unfocusedContainerColor = p.surface,
        cursorColor = p.clay,
    )

    val filtered = remember(state.conversations, state.workspaces, query, selectedWorkspaceId) {
        val selectedWs = state.workspaces.firstOrNull { it.id == selectedWorkspaceId }
        state.conversations
            .distinctBy { it.id }
            .filter { conv ->
                val matchesQuery = query.isBlank() ||
                    conv.title.contains(query, ignoreCase = true) ||
                    conv.summary.contains(query, ignoreCase = true)
                val matchesWs = selectedWs == null ||
                    conv.projectId == selectedWs.id ||
                    conv.workspacePath.equals(selectedWs.rootPath, ignoreCase = true) ||
                    conv.tags.any { it.equals("workspace:${selectedWs.rootPath}", ignoreCase = true) }
                matchesQuery && matchesWs
            }
            .sortedWith(compareByDescending<ConversationSummary> { it.pinned }.thenByDescending { it.updateTime })
    }

    ModalDrawerSheet(
        drawerContainerColor = p.bg,
        drawerShape = RoundedCornerShape(topEnd = 22.dp, bottomEnd = 22.dp),
        modifier = Modifier.width(320.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .safeDrawingPadding()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(EditorialShapes.ToolRow)
                        .clickable {
                            haptics.softExpand()
                            onOpenDeviceManager()
                        }
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val statusColor = when (state.wsState) {
                        WsConnectionState.CONNECTED -> p.green
                        WsConnectionState.CONNECTING -> p.amber
                        WsConnectionState.DISCONNECTED -> p.red
                    }
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(statusColor),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = state.serverName.ifBlank { "PC Antigravity" },
                                style = MaterialTheme.typography.titleMedium,
                                color = p.text,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            ClayIcon(
                                id = R.drawable.ic_chevron_down,
                                contentDescription = "切换设备",
                                tint = p.muted,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                        val onlineCount = state.peerDevices.count { it.online }
                        val subText = if (onlineCount > 1) {
                            "${state.host}:${state.port} · ${onlineCount}台在线"
                        } else {
                            "${state.host}:${state.port}"
                        }
                        Text(
                            text = subText,
                            style = EditorialTextStyles.MonoMeta,
                            color = p.muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                IconButton(onClick = {
                    haptics.tick()
                    onOpenDeviceManager()
                }) {
                    ClayIcon(
                        id = R.drawable.ic_devices,
                        contentDescription = "设备管理",
                        tint = p.muted,
                        modifier = Modifier.size(19.dp),
                    )
                }
                IconButton(onClick = {
                    haptics.tick()
                    onOpenSettings()
                }) {
                    ClayIcon(
                        id = R.drawable.ic_settings,
                        contentDescription = "设置",
                        tint = p.muted,
                        modifier = Modifier.size(19.dp),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                BouncyPillButton(
                    text = "+ 新建对话",
                    onClick = onNewConversation,
                    isPrimary = true,
                    modifier = Modifier.weight(1f),
                )
                Box(
                    modifier = Modifier
                        .clip(EditorialShapes.ActionButton)
                        .background(p.surface)
                        .border(1.dp, p.border, EditorialShapes.ActionButton)
                        .clickable {
                            haptics.confirm()
                            onOpenWorkspacePicker()
                        }
                        .padding(horizontal = 13.dp, vertical = 11.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    ClayIcon(
                        id = R.drawable.ic_folder_plus,
                        contentDescription = "创建工作区",
                        tint = p.textSoft,
                        modifier = Modifier.size(19.dp),
                    )
                }
            }

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("搜索对话…", style = MaterialTheme.typography.bodyMedium, color = p.faint) },
                leadingIcon = {
                    ClayIcon(
                        id = R.drawable.ic_search,
                        contentDescription = null,
                        tint = p.muted,
                        modifier = Modifier.size(17.dp),
                    )
                },
                singleLine = true,
                shape = EditorialShapes.ToolRow,
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth(),
            )

            if (state.workspaces.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    WorkspaceFilterChip(
                        label = "全部",
                        selected = selectedWorkspaceId == null,
                        onClick = {
                            haptics.tick()
                            selectedWorkspaceId = null
                        },
                    )
                    state.workspaces.forEach { ws ->
                        WorkspaceFilterChip(
                            label = ws.name,
                            selected = selectedWorkspaceId == ws.id,
                            onClick = {
                                haptics.tick()
                                selectedWorkspaceId = ws.id
                            },
                        )
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                items(filtered, key = { it.id }) { conv ->
                    ConversationRow(
                        conversation = conv,
                        isSelected = conv.id == state.activeConversationId,
                        onClick = {
                            haptics.tick()
                            onSelectConversation(conv.id)
                        },
                        onRename = {
                            renameTarget = conv
                            renameInput = conv.title
                        },
                        onTogglePin = { onTogglePin(conv) },
                        onToggleStar = { onToggleStar(conv) },
                        onArchive = { onArchiveConversation(conv.id) },
                        onDelete = {
                            haptics.warning()
                            deleteTarget = conv
                        },
                    )
                }
            }

            val quotaHeader = state.quota.planLabel?.takeIf { it.isNotBlank() } ?: "配额"
            val quotaLabel = when {
                state.quota.remainingPercent != null -> "剩余 ${state.quota.remainingPercent.toInt()}%"
                state.quota.usedTokens != null -> "已用 ${state.quota.usedTokens} tokens"
                else -> "暂无数据"
            }
            val countdownLabel = when {
                state.quota.refreshInSeconds != null -> {
                    val mins = state.quota.refreshInSeconds / 60
                    val hrs = mins / 60
                    if (hrs > 0) "${hrs}h ${mins % 60}m" else "${mins}m"
                }
                else -> "刷新"
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                QuotaCountdownBadge(
                    headerLabel = quotaHeader,
                    remainingLabel = quotaLabel,
                    refreshCountdown = countdownLabel,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        haptics.tick()
                        onRefreshQuota()
                    },
                )
            }
        }
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            containerColor = p.card,
            shape = EditorialShapes.DockCard,
            title = { Text("删除对话", style = EditorialTextStyles.SubHeroSerif, color = p.text) },
            text = {
                Text(
                    "将同步删除「${target.title}」，无法恢复。",
                    style = EditorialTextStyles.SecondaryBody,
                    color = p.muted,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    haptics.warning()
                    onDeleteConversation(target.id)
                    deleteTarget = null
                }) {
                    Text("删除", color = p.red, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) {
                    Text("取消", color = p.muted)
                }
            },
        )
    }

    renameTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            containerColor = p.card,
            shape = EditorialShapes.DockCard,
            title = { Text("重命名对话", style = EditorialTextStyles.SubHeroSerif, color = p.text) },
            text = {
                OutlinedTextField(
                    value = renameInput,
                    onValueChange = { renameInput = it },
                    singleLine = true,
                    shape = EditorialShapes.ToolRow,
                    colors = fieldColors,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    haptics.confirm()
                    onRenameConversation(target.id, renameInput.trim())
                    renameTarget = null
                }) {
                    Text("保存", color = p.clay, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) {
                    Text("取消", color = p.muted)
                }
            },
        )
    }
}

@Composable
private fun WorkspaceFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val p = LocalEditorialClay.current
    Box(
        modifier = Modifier
            .clip(EditorialShapes.Pill)
            .background(if (selected) p.surface2 else p.surface)
            .border(1.dp, if (selected) p.borderStrong else p.border, EditorialShapes.Pill)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 5.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            ),
            color = if (selected) p.text else p.muted,
        )
    }
}

@Composable
private fun ConversationRow(
    conversation: ConversationSummary,
    isSelected: Boolean,
    onClick: () -> Unit,
    onRename: () -> Unit,
    onTogglePin: () -> Unit,
    onToggleStar: () -> Unit,
    onArchive: () -> Unit,
    onDelete: () -> Unit,
) {
    val p = LocalEditorialClay.current
    val haptics = LocalHapticEngine.current
    var menuOpen by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(EditorialShapes.ToolRow)
            .then(
                if (isSelected) {
                    Modifier.background(p.surface)
                } else {
                    Modifier
                },
            )
            .clickable(onClick = onClick)
            .padding(start = 10.dp, end = 4.dp, top = 9.dp, bottom = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (conversation.runState == "RUN_STATE_RUNNING") {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(p.clay),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }
                if (conversation.pinned) {
                    ClayIcon(
                        id = R.drawable.ic_pin,
                        contentDescription = null,
                        tint = p.clay,
                        modifier = Modifier.size(12.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                }
                if (conversation.starred) {
                    ClayIcon(
                        id = R.drawable.ic_star,
                        contentDescription = null,
                        tint = p.amber,
                        modifier = Modifier.size(12.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                }
                Text(
                    text = conversation.title,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                    ),
                    color = p.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (conversation.summary.isNotBlank()) {
                Text(
                    text = conversation.summary,
                    style = MaterialTheme.typography.labelMedium,
                    color = p.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Box {
            IconButton(
                onClick = {
                    haptics.softExpand()
                    menuOpen = true
                },
                modifier = Modifier.size(30.dp),
            ) {
                ClayIcon(
                    id = R.drawable.ic_more_vertical,
                    contentDescription = "操作",
                    tint = p.faint,
                    modifier = Modifier.size(16.dp),
                )
            }
            DropdownMenu(
                expanded = menuOpen,
                onDismissRequest = { menuOpen = false },
                containerColor = p.card,
                shape = EditorialShapes.Card,
            ) {
                DropdownMenuItem(
                    text = { Text("重命名", color = p.text) },
                    onClick = { menuOpen = false; onRename() },
                )
                DropdownMenuItem(
                    text = { Text(if (conversation.pinned) "取消置顶" else "置顶", color = p.text) },
                    onClick = { menuOpen = false; haptics.tick(); onTogglePin() },
                )
                DropdownMenuItem(
                    text = { Text(if (conversation.starred) "取消星标" else "星标", color = p.text) },
                    onClick = { menuOpen = false; haptics.tick(); onToggleStar() },
                )
                DropdownMenuItem(
                    text = { Text("归档", color = p.text) },
                    onClick = { menuOpen = false; haptics.tick(); onArchive() },
                )
                DropdownMenuItem(
                    text = { Text("删除", color = p.red) },
                    leadingIcon = {
                        ClayIcon(
                            id = R.drawable.ic_trash,
                            contentDescription = null,
                            tint = p.red,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                    onClick = { menuOpen = false; onDelete() },
                )
            }
        }
    }
}
