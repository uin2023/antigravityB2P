package com.bridge2phone.app.feature.chat

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bridge2phone.app.BridgeUiState
import com.bridge2phone.app.R
import com.bridge2phone.app.core.design.AnchoredRoundedDropdown
import com.bridge2phone.app.core.design.BouncyPillButton
import com.bridge2phone.app.core.design.ClayIcon
import com.bridge2phone.app.core.design.ContextUsageMiniRing
import com.bridge2phone.app.core.design.DropdownOption
import com.bridge2phone.app.core.design.EditorialMotion
import com.bridge2phone.app.core.design.EditorialShapes
import com.bridge2phone.app.core.design.EditorialTextStyles
import com.bridge2phone.app.core.design.LocalEditorialClay
import com.bridge2phone.app.core.haptics.LocalHapticEngine
import com.bridge2phone.app.core.network.ApprovalAnswerDto
import com.bridge2phone.app.core.network.ConversationModelConfig
import com.bridge2phone.app.core.network.ConversationPermissions
import com.bridge2phone.app.core.network.PendingApprovalDto

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    state: BridgeUiState,
    onOpenDrawer: () -> Unit,
    onSendMessage: (String) -> Unit,
    onCancelRun: () -> Unit,
    onRespondApproval: (
        approvalId: String,
        decision: String,
        answers: List<ApprovalAnswerDto>?,
        comment: String?,
    ) -> Unit,
    onUpdateModelConfig: (String, ConversationModelConfig) -> Unit,
    onUpdatePermissions: (String, ConversationPermissions) -> Unit,
    onNewConversation: () -> Unit,
    onClearBanner: () -> Unit,
) {
    val p = LocalEditorialClay.current
    val haptics = LocalHapticEngine.current

    val activeConv = state.conversations.firstOrNull { it.id == state.activeConversationId }
    val activeModelCfg = activeConv?.modelConfig ?: state.defaultModelConfig
    val activePerms = activeConv?.permissions ?: ConversationPermissions()

    var showModelBar by remember { mutableStateOf(false) }
    var showPermsSheet by remember { mutableStateOf(false) }
    var draftText by remember { mutableStateOf("") }
    var inspectingPlanApproval by remember { mutableStateOf<PendingApprovalDto?>(null) }

    val listState = rememberLazyListState()
    LaunchedEffect(state.messages.size) {
        if (state.messages.isNotEmpty()) {
            listState.animateScrollToItem(state.messages.lastIndex)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(p.bg)
            .safeDrawingPadding()
            .imePadding(),
    ) {
        // Consolidated Top Header (Model + Effort + Context % in single Mono subtitle)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = {
                haptics.tick()
                onOpenDrawer()
            }) {
                ClayIcon(
                    id = R.drawable.ic_menu,
                    contentDescription = "打开对话列表",
                    tint = p.text,
                    modifier = Modifier.size(20.dp),
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = activeConv?.title ?: "Antigravity",
                    style = MaterialTheme.typography.titleMedium,
                    color = p.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (activeConv != null) {
                    val modelLabel = state.models.firstOrNull { it.id == activeModelCfg.modelId }?.displayName
                        ?: activeModelCfg.modelId
                    val ratio = (state.contextUsage.usedTokens.toFloat() /
                        state.contextUsage.contextWindowTokens.coerceAtLeast(1)).coerceIn(0f, 1f)
                    val remainingPct = ((1f - ratio) * 100).toInt()

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        ContextUsageMiniRing(
                            usedTokens = state.contextUsage.usedTokens,
                            contextWindowTokens = state.contextUsage.contextWindowTokens,
                        )
                        Text(
                            text = "$modelLabel · ${activeModelCfg.effort} · $remainingPct% ctx",
                            style = EditorialTextStyles.MonoMeta,
                            color = p.muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            IconButton(onClick = {
                haptics.softExpand()
                showModelBar = !showModelBar
            }) {
                ClayIcon(
                    id = R.drawable.ic_sliders,
                    contentDescription = "模型与强度",
                    tint = if (showModelBar) p.clay else p.muted,
                    modifier = Modifier.size(19.dp),
                )
            }

            IconButton(onClick = {
                haptics.softExpand()
                showPermsSheet = true
            }) {
                ClayIcon(
                    id = R.drawable.ic_shield,
                    contentDescription = "本地权限",
                    tint = p.muted,
                    modifier = Modifier.size(19.dp),
                )
            }
        }

        HorizontalDivider(thickness = 1.dp, color = p.divider)

        // Expandable Model & Effort Dropdowns
        AnimatedVisibility(visible = showModelBar && activeConv != null) {
            val selectedModelInfo = state.models.firstOrNull { it.id == activeModelCfg.modelId }
            val effortOptions = (selectedModelInfo?.supportedEfforts?.takeIf { it.isNotEmpty() }
                ?: listOf("low", "medium", "high"))
                .map { DropdownOption(it, it.replaceFirstChar(Char::uppercase)) }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                AnchoredRoundedDropdown(
                    label = "模型",
                    selectedValue = activeModelCfg.modelId,
                    options = state.models.map { m ->
                        val ctxText = if (m.contextWindowTokens >= 1_000_000) {
                            "${m.contextWindowTokens / 1_000_000}M"
                        } else {
                            "${m.contextWindowTokens / 1000}K"
                        }
                        DropdownOption(m.id, m.displayName, ctxText)
                    },
                    onSelect = { nextModelId ->
                        activeConv?.let { conv ->
                            val nextInfo = state.models.firstOrNull { it.id == nextModelId }
                            val nextEffort = nextInfo?.defaultEffort ?: activeModelCfg.effort
                            onUpdateModelConfig(conv.id, ConversationModelConfig(nextModelId, nextEffort))
                        }
                    },
                    modifier = Modifier.weight(1.45f),
                )
                AnchoredRoundedDropdown(
                    label = "强度",
                    selectedValue = activeModelCfg.effort,
                    options = effortOptions,
                    onSelect = { nextEffort ->
                        activeConv?.let { conv ->
                            onUpdateModelConfig(conv.id, activeModelCfg.copy(effort = nextEffort))
                        }
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // Action banner
        if (!state.actionBanner.isNullOrBlank()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .clip(EditorialShapes.ToolRow)
                    .background(p.clayBg)
                    .border(1.dp, p.permBorder, EditorialShapes.ToolRow)
                    .clickable {
                        haptics.tick()
                        onClearBanner()
                    }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = state.actionBanner,
                    style = MaterialTheme.typography.labelMedium,
                    color = p.clayPill,
                    modifier = Modifier.weight(1f),
                )
                ClayIcon(
                    id = R.drawable.ic_x,
                    contentDescription = "关闭",
                    tint = p.clayPill,
                    modifier = Modifier.size(14.dp),
                )
            }
        }

        // Message Timeline
        Box(modifier = Modifier.weight(1f)) {
            when {
                activeConv == null -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        EmptyBridgeIllustration(
                            inkColor = p.text,
                            mutedColor = p.muted,
                            bgColor = p.bg,
                            accentColor = p.clay,
                        )
                        Spacer(modifier = Modifier.height(18.dp))
                        Text(
                            text = "开始新对话",
                            style = EditorialTextStyles.SubHeroSerif,
                            color = p.text,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "从侧边栏选择或新建对话",
                            style = EditorialTextStyles.SecondaryBody,
                            color = p.muted,
                        )
                        Spacer(modifier = Modifier.height(18.dp))
                        BouncyPillButton(
                            text = "新建对话",
                            onClick = onNewConversation,
                            isPrimary = true,
                        )
                    }
                }
                state.isLoadingMessages && state.messages.isEmpty() -> {
                    CircularProgressIndicator(
                        color = p.clay,
                        modifier = Modifier.align(Alignment.Center),
                        strokeWidth = 2.dp,
                    )
                }
                else -> {
                    val uniqueMessages = state.messages.distinctBy { it.id }
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        items(uniqueMessages.size, key = { idx -> uniqueMessages[idx].id }) { idx ->
                            val msg = uniqueMessages[idx]
                            val prev = uniqueMessages.getOrNull(idx - 1)
                            val showModel = prev == null || prev.role != msg.role || prev.modelId != msg.modelId
                            ChatMessageItem(message = msg, showModelLabel = showModel)
                        }
                    }
                }
            }
        }

        // Pending Approval / Ask Question / Plan Review Polymorphic Bottom Dock
        AnimatedVisibility(visible = activeConv != null && state.pendingApprovals.isNotEmpty()) {
            val approval = state.pendingApprovals.firstOrNull()
            if (approval != null) {
                PendingApprovalCard(
                    approval = approval,
                    busy = state.respondingApprovalId == approval.id,
                    onRespondApproval = onRespondApproval,
                    onInspectPlan = { inspectingPlanApproval = it },
                )
            }
        }

        // Composer Capsule
        if (activeConv != null) {
            val isRunning = activeConv.runState == "RUN_STATE_RUNNING"
            val canSend = draftText.isNotBlank() && !state.isSending
            val sendScale by animateFloatAsState(
                targetValue = if (canSend || isRunning) 1f else 0.94f,
                animationSpec = EditorialMotion.settle(),
                label = "sendScale",
            )

            val inputTextStyle = EditorialTextStyles.ComposerInput.copy(color = p.text)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp)
                    .clip(EditorialShapes.Composer)
                    .background(p.card)
                    .border(1.dp, p.border, EditorialShapes.Composer)
                    .padding(start = 16.dp, end = 7.dp, top = 7.dp, bottom = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 38.dp)
                        .padding(vertical = 4.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (draftText.isEmpty()) {
                        Text(
                            text = if (isRunning) "生成中，可补充…" else "发送消息…",
                            style = inputTextStyle.copy(color = p.faint),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    BasicTextField(
                        value = draftText,
                        onValueChange = { draftText = it },
                        textStyle = inputTextStyle,
                        cursorBrush = SolidColor(p.clay),
                        maxLines = 5,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                if (isRunning && draftText.isBlank()) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(p.surface2)
                            .border(1.dp, p.borderStrong, CircleShape)
                            .clickable {
                                haptics.warning()
                                onCancelRun()
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        ClayIcon(
                            id = R.drawable.ic_square_stop,
                            contentDescription = "停止生成",
                            tint = p.text,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .graphicsLayer {
                                scaleX = sendScale
                                scaleY = sendScale
                            }
                            .clip(CircleShape)
                            .background(if (canSend) p.clay else p.surface)
                            .clickable(enabled = canSend) {
                                haptics.confirm()
                                val toSend = draftText
                                draftText = ""
                                onSendMessage(toSend)
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (state.isSending) {
                            CircularProgressIndicator(
                                color = p.onClay,
                                modifier = Modifier.size(17.dp),
                                strokeWidth = 1.8.dp,
                            )
                        } else {
                            ClayIcon(
                                id = R.drawable.ic_arrow_up,
                                contentDescription = "发送",
                                tint = if (canSend) p.onClay else p.faint,
                                modifier = Modifier.size(17.dp),
                            )
                        }
                    }
                }
            }
        }
    }

    if (showPermsSheet && activeConv != null) {
        ModalBottomSheet(
            onDismissRequest = { showPermsSheet = false },
            containerColor = p.bg,
            shape = EditorialShapes.DockCard,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    text = "本地权限",
                    style = EditorialTextStyles.SubHeroSerif,
                    color = p.text,
                )

                AnchoredRoundedDropdown(
                    label = "执行策略",
                    selectedValue = activePerms.toolExecutionPolicy,
                    options = listOf(
                        DropdownOption("always-proceed", "自动执行"),
                        DropdownOption("request-review", "询问审批"),
                        DropdownOption("proceed-in-sandbox", "沙箱执行"),
                        DropdownOption("strict", "严格限制"),
                    ),
                    onSelect = {
                        onUpdatePermissions(activeConv.id, activePerms.copy(toolExecutionPolicy = it))
                    },
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(EditorialShapes.Card)
                        .background(p.card)
                        .border(1.dp, p.border, EditorialShapes.Card)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "终端沙箱",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = p.text,
                        )
                        Text(
                            text = "命令在沙箱内运行",
                            style = MaterialTheme.typography.labelSmall,
                            color = p.muted,
                        )
                    }
                    Switch(
                        checked = activePerms.sandboxEnabled,
                        onCheckedChange = { checked ->
                            haptics.tick()
                            onUpdatePermissions(activeConv.id, activePerms.copy(sandboxEnabled = checked))
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = p.onClay,
                            checkedTrackColor = p.clay,
                            uncheckedThumbColor = p.muted,
                            uncheckedTrackColor = p.surface2,
                            uncheckedBorderColor = p.borderStrong,
                        ),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    AnchoredRoundedDropdown(
                        label = "外部文件",
                        selectedValue = activePerms.nonWorkspaceFileAccess,
                        options = listOf(
                            DropdownOption("allow", "允许"),
                            DropdownOption("ask", "询问"),
                            DropdownOption("deny", "拒绝"),
                        ),
                        onSelect = {
                            onUpdatePermissions(activeConv.id, activePerms.copy(nonWorkspaceFileAccess = it))
                        },
                        modifier = Modifier.weight(1f),
                    )
                    AnchoredRoundedDropdown(
                        label = "联网访问",
                        selectedValue = activePerms.internetAccessPolicy,
                        options = listOf(
                            DropdownOption("allow", "允许"),
                            DropdownOption("ask", "询问"),
                            DropdownOption("deny", "拒绝"),
                        ),
                        onSelect = {
                            onUpdatePermissions(activeConv.id, activePerms.copy(internetAccessPolicy = it))
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }

    val planToInspect = inspectingPlanApproval
    if (planToInspect != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { inspectingPlanApproval = null },
            sheetState = sheetState,
            containerColor = p.bg,
            shape = EditorialShapes.DockCard,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 620.dp)
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = planToInspect.planTitle ?: "实施计划",
                        style = EditorialTextStyles.SubHeroSerif,
                        color = p.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { inspectingPlanApproval = null }) {
                        ClayIcon(
                            id = R.drawable.ic_x,
                            contentDescription = "关闭",
                            tint = p.muted,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = 16.dp),
                ) {
                    RichMarkdownText(
                        markdown = planToInspect.planContent?.takeIf { it.isNotBlank() }
                            ?: planToInspect.description.ifBlank { "暂无计划正文内容" },
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyBridgeIllustration(
    inkColor: Color,
    mutedColor: Color,
    bgColor: Color,
    accentColor: Color,
) {
    Canvas(modifier = Modifier.size(72.dp)) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)

        // Back-left desk folio
        drawRoundRect(
            color = inkColor,
            topLeft = Offset(w * 0.14f, h * 0.18f),
            size = Size(w * 0.46f, h * 0.36f),
            cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx()),
            style = stroke,
        )
        drawLine(
            color = mutedColor,
            start = Offset(w * 0.23f, h * 0.30f),
            end = Offset(w * 0.42f, h * 0.30f),
            strokeWidth = 1.5.dp.toPx(),
            cap = StrokeCap.Round,
        )
        drawLine(
            color = mutedColor,
            start = Offset(w * 0.23f, h * 0.38f),
            end = Offset(w * 0.35f, h * 0.38f),
            strokeWidth = 1.5.dp.toPx(),
            cap = StrokeCap.Round,
        )

        // Front-right mobile card masking back folio
        drawRoundRect(
            color = bgColor,
            topLeft = Offset(w * 0.44f, h * 0.33f),
            size = Size(w * 0.40f, h * 0.49f),
            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
        )
        drawRoundRect(
            color = inkColor,
            topLeft = Offset(w * 0.44f, h * 0.33f),
            size = Size(w * 0.40f, h * 0.49f),
            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
            style = stroke,
        )
        drawLine(
            color = mutedColor,
            start = Offset(w * 0.59f, h * 0.74f),
            end = Offset(w * 0.69f, h * 0.74f),
            strokeWidth = 1.5.dp.toPx(),
            cap = StrokeCap.Round,
        )

        // Terracotta relay thread + spark node
        val relay = Path().apply {
            moveTo(w * 0.37f, h * 0.47f)
            cubicTo(w * 0.49f, h * 0.47f, w * 0.49f, h * 0.56f, w * 0.61f, h * 0.56f)
        }
        drawPath(
            path = relay,
            color = accentColor,
            style = Stroke(width = 1.75.dp.toPx(), cap = StrokeCap.Round),
        )
        drawCircle(
            color = accentColor,
            radius = 3.dp.toPx(),
            center = Offset(w * 0.64f, h * 0.56f),
        )
    }
}

@Composable
private fun PendingApprovalCard(
    approval: PendingApprovalDto,
    busy: Boolean,
    onRespondApproval: (
        approvalId: String,
        decision: String,
        answers: List<ApprovalAnswerDto>?,
        comment: String?,
    ) -> Unit,
    onInspectPlan: (PendingApprovalDto) -> Unit,
) {
    val p = LocalEditorialClay.current
    val haptics = LocalHapticEngine.current

    when (approval.kind) {
        "ask_question" -> {
            val selectedByIndex = remember(approval.id) { mutableStateMapOf<Int, Set<String>>() }
            val customByIndex = remember(approval.id) { mutableStateMapOf<Int, String>() }
            val hasAnyInput = approval.questions.indices.any { idx ->
                !selectedByIndex[idx].isNullOrEmpty() || !customByIndex[idx].isNullOrBlank()
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 4.dp)
                    .clip(EditorialShapes.DockCard)
                    .background(p.permBg)
                    .border(1.dp, p.permBorder, EditorialShapes.DockCard)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ClayIcon(
                            id = R.drawable.ic_help_circle,
                            contentDescription = null,
                            tint = p.clay,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "需要选择",
                            style = MaterialTheme.typography.titleMedium,
                            color = p.text,
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        val multiAny = approval.questions.any { it.isMultiSelect }
                        Box(
                            modifier = Modifier
                                .clip(EditorialShapes.Pill)
                                .background(p.clayBg)
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = if (multiAny) "可多选" else "单选",
                                style = MaterialTheme.typography.labelSmall,
                                color = p.clayPill,
                            )
                        }
                        if (approval.canRespond) {
                            Box(
                                modifier = Modifier
                                    .clip(EditorialShapes.Pill)
                                    .background(p.surface)
                                    .border(1.dp, p.border, EditorialShapes.Pill)
                                    .clickable(enabled = !busy) {
                                        haptics.tick()
                                        onRespondApproval(approval.id, "pass", null, null)
                                    }
                                    .padding(horizontal = 8.dp, vertical = 2.dp),
                            ) {
                                Text(
                                    text = "转电脑",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = p.muted,
                                )
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 300.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    approval.questions.forEachIndexed { qIndex, q ->
                        val selectedSet = selectedByIndex[qIndex] ?: emptySet()
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = if (approval.questions.size > 1) "${qIndex + 1}. ${q.question}" else q.question,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                color = p.text,
                            )
                            q.options.forEach { rawOption ->
                                val isRecommended = rawOption.startsWith("(Recommended)", ignoreCase = true)
                                val displayLabel = if (isRecommended) {
                                    rawOption.replaceFirst(Regex("^\\(Recommended\\)\\s*", RegexOption.IGNORE_CASE), "")
                                } else {
                                    rawOption
                                }
                                val checked = rawOption in selectedSet
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(EditorialShapes.ToolRow)
                                        .background(if (checked) p.clayBg else p.card)
                                        .border(
                                            width = 1.dp,
                                            color = if (checked) p.clay else p.border,
                                            shape = EditorialShapes.ToolRow,
                                        )
                                        .clickable(enabled = approval.canRespond && !busy) {
                                            haptics.tick()
                                            val next = if (q.isMultiSelect) {
                                                if (checked) selectedSet - rawOption else selectedSet + rawOption
                                            } else {
                                                setOf(rawOption)
                                            }
                                            selectedByIndex[qIndex] = next
                                        }
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(18.dp)
                                            .clip(if (q.isMultiSelect) RoundedCornerShape(5.dp) else CircleShape)
                                            .background(if (checked) p.clay else p.card)
                                            .border(
                                                1.5.dp,
                                                if (checked) p.clay else p.borderStrong,
                                                if (q.isMultiSelect) RoundedCornerShape(5.dp) else CircleShape,
                                            ),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (checked) {
                                            ClayIcon(
                                                id = R.drawable.ic_check,
                                                contentDescription = null,
                                                tint = p.onClay,
                                                modifier = Modifier.size(12.dp),
                                            )
                                        }
                                    }
                                    Text(
                                        text = displayLabel,
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontWeight = if (checked) FontWeight.Medium else FontWeight.Normal,
                                        ),
                                        color = p.text,
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (isRecommended) {
                                        Box(
                                            modifier = Modifier
                                                .clip(EditorialShapes.Pill)
                                                .background(p.clayBg)
                                                .padding(horizontal = 6.dp, vertical = 2.dp),
                                        ) {
                                            Text(
                                                text = "推荐",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = p.clayPill,
                                            )
                                        }
                                    }
                                }
                            }

                            if (approval.canRespond) {
                                val customVal = customByIndex[qIndex] ?: ""
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(EditorialShapes.ToolRow)
                                        .background(p.card)
                                        .border(1.dp, p.border, EditorialShapes.ToolRow)
                                        .padding(horizontal = 12.dp, vertical = 9.dp),
                                ) {
                                    if (customVal.isEmpty()) {
                                        Text(
                                            text = "其他回答或补充说明（选填）…",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = p.faint,
                                        )
                                    }
                                    BasicTextField(
                                        value = customVal,
                                        onValueChange = { customByIndex[qIndex] = it },
                                        textStyle = MaterialTheme.typography.bodySmall.copy(color = p.text),
                                        cursorBrush = SolidColor(p.clay),
                                        maxLines = 2,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }
                        }
                    }
                }

                if (approval.canRespond) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(EditorialShapes.ActionButton)
                                .background(p.surface)
                                .border(1.dp, p.border, EditorialShapes.ActionButton)
                                .clickable(enabled = !busy) {
                                    haptics.warning()
                                    onRespondApproval(approval.id, "deny", null, null)
                                }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "取消",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = p.muted,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .weight(1.6f)
                                .clip(EditorialShapes.ActionButton)
                                .background(if (hasAnyInput) p.clay else p.surface2)
                                .clickable(enabled = !busy && hasAnyInput) {
                                    haptics.success()
                                    val answers = approval.questions.mapIndexed { idx, q ->
                                        ApprovalAnswerDto(
                                            question = q.question,
                                            selectedOptions = (selectedByIndex[idx] ?: emptySet()).toList(),
                                            customText = customByIndex[idx]?.trim()?.takeIf { it.isNotEmpty() },
                                        )
                                    }
                                    onRespondApproval(approval.id, "allow_once", answers, null)
                                }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = if (busy) "提交中…" else "提交选择",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = if (hasAnyInput) p.onClay else p.muted,
                            )
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(EditorialShapes.ToolRow)
                            .background(p.surface)
                            .border(1.dp, p.border, EditorialShapes.ToolRow)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "请在电脑端 Antigravity 窗口选择",
                            style = MaterialTheme.typography.labelMedium,
                            color = p.muted,
                        )
                    }
                }
            }
        }

        "plan_review" -> {
            var planComment by remember(approval.id) { mutableStateOf("") }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 4.dp)
                    .clip(EditorialShapes.DockCard)
                    .background(p.permBg)
                    .border(1.dp, p.permBorder, EditorialShapes.DockCard)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ClayIcon(
                            id = R.drawable.ic_file_text,
                            contentDescription = null,
                            tint = p.clay,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "计划待批准",
                            style = MaterialTheme.typography.titleMedium,
                            color = p.text,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(EditorialShapes.Pill)
                            .background(p.surface)
                            .border(1.dp, p.border, EditorialShapes.Pill)
                            .clickable {
                                haptics.tick()
                                onInspectPlan(approval)
                            }
                            .padding(horizontal = 9.dp, vertical = 3.dp),
                    ) {
                        Text(
                            text = "查看全文",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = p.clay,
                        )
                    }
                }

                if (!approval.planTitle.isNullOrBlank()) {
                    Text(
                        text = approval.planTitle,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = p.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Text(
                    text = approval.description.ifBlank { "请审阅实施计划后确认是否执行。" },
                    style = MaterialTheme.typography.bodySmall,
                    color = p.muted,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(EditorialShapes.ToolRow)
                        .background(p.card)
                        .border(1.dp, p.border, EditorialShapes.ToolRow)
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                ) {
                    if (planComment.isEmpty()) {
                        Text(
                            text = "修改建议或补充说明（选填）…",
                            style = MaterialTheme.typography.bodySmall,
                            color = p.faint,
                        )
                    }
                    BasicTextField(
                        value = planComment,
                        onValueChange = { planComment = it },
                        textStyle = MaterialTheme.typography.bodySmall.copy(color = p.text),
                        cursorBrush = SolidColor(p.clay),
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(EditorialShapes.ActionButton)
                            .background(p.surface)
                            .border(1.dp, p.border, EditorialShapes.ActionButton)
                            .clickable(enabled = !busy) {
                                haptics.warning()
                                onRespondApproval(
                                    approval.id,
                                    "deny",
                                    null,
                                    planComment.trim().takeIf { it.isNotEmpty() },
                                )
                            }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "退回修改",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = p.text,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(1.3f)
                            .clip(EditorialShapes.ActionButton)
                            .background(p.clay)
                            .clickable(enabled = !busy) {
                                haptics.success()
                                onRespondApproval(
                                    approval.id,
                                    "allow_once",
                                    null,
                                    planComment.trim().takeIf { it.isNotEmpty() },
                                )
                            }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (busy) "提交中…" else "批准执行",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = p.onClay,
                        )
                    }
                }
            }
        }

        else -> {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 4.dp)
                    .clip(EditorialShapes.DockCard)
                    .background(p.permBg)
                    .border(1.dp, p.permBorder, EditorialShapes.DockCard)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ClayIcon(
                            id = R.drawable.ic_shield_check,
                            contentDescription = null,
                            tint = p.clay,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "待批准",
                            style = MaterialTheme.typography.titleMedium,
                            color = p.text,
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (approval.action.isNotBlank()) {
                            Box(
                                modifier = Modifier
                                    .clip(EditorialShapes.Pill)
                                    .background(p.clayBg)
                                    .padding(horizontal = 8.dp, vertical = 2.dp),
                            ) {
                                Text(
                                    text = approval.action,
                                    style = EditorialTextStyles.MonoMeta.copy(fontSize = 11.sp),
                                    color = p.clayPill,
                                )
                            }
                        }
                        if (approval.canRespond) {
                            Box(
                                modifier = Modifier
                                    .clip(EditorialShapes.Pill)
                                    .background(p.surface)
                                    .border(1.dp, p.border, EditorialShapes.Pill)
                                    .clickable(enabled = !busy) {
                                        haptics.tick()
                                        onRespondApproval(approval.id, "pass", null, null)
                                    }
                                    .padding(horizontal = 8.dp, vertical = 2.dp),
                            ) {
                                Text(
                                    text = "转电脑",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = p.muted,
                                )
                            }
                        }
                    }
                }

                Text(
                    text = approval.description.ifBlank { approval.target },
                    style = MaterialTheme.typography.bodyMedium,
                    color = p.text,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )

                if (approval.target.isNotBlank() && approval.target != approval.description) {
                    Text(
                        text = approval.target,
                        style = EditorialTextStyles.MonoMeta,
                        color = p.muted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (approval.canRespond) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(EditorialShapes.ActionButton)
                                .background(p.surface)
                                .border(1.dp, p.border, EditorialShapes.ActionButton)
                                .clickable(enabled = !busy) {
                                    haptics.warning()
                                    onRespondApproval(approval.id, "deny", null, null)
                                }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "拒绝",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = p.red,
                            )
                        }

                        if (!approval.suggestedPersistPattern.isNullOrBlank()) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(EditorialShapes.ActionButton)
                                    .background(p.surface)
                                    .border(1.dp, p.border, EditorialShapes.ActionButton)
                                    .clickable(enabled = !busy) {
                                        haptics.confirm()
                                        onRespondApproval(approval.id, "allow_always", null, null)
                                    }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "始终允许",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = p.text,
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .weight(1.1f)
                                .clip(EditorialShapes.ActionButton)
                                .background(p.clay)
                                .clickable(enabled = !busy) {
                                    haptics.success()
                                    onRespondApproval(approval.id, "allow_once", null, null)
                                }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = if (busy) "提交中…" else "允许",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = p.onClay,
                            )
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(EditorialShapes.ToolRow)
                            .background(p.surface)
                            .border(1.dp, p.border, EditorialShapes.ToolRow)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "请在电脑端 Antigravity 窗口确认此操作",
                            style = MaterialTheme.typography.labelMedium,
                            color = p.muted,
                        )
                    }
                }
            }
        }
    }
}
