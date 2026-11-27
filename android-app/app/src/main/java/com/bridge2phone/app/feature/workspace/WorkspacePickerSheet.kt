package com.bridge2phone.app.feature.workspace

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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import com.bridge2phone.app.core.design.AnthropicShapes
import com.bridge2phone.app.core.design.BouncyPillButton
import com.bridge2phone.app.core.design.LocalAnthropicColors
import com.bridge2phone.app.core.haptics.LocalHapticEngine

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkspacePickerSheet(
    state: BridgeUiState,
    onDismiss: () -> Unit,
    onBrowsePath: (path: String, includeHidden: Boolean) -> Unit,
    onCreateFolder: (parentPath: String, name: String) -> Unit,
    onConfirmWorkspace: (rootPath: String, name: String?, initialPrompt: String?) -> Unit,
) {
    val colors = LocalAnthropicColors.current
    val haptics = LocalHapticEngine.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var showMkdirDialog by remember { mutableStateOf(false) }
    var newFolderName by remember { mutableStateOf("") }
    var showConfirmWorkspaceDialog by remember { mutableStateOf(false) }
    var wsNameInput by remember { mutableStateOf("") }
    var wsPromptInput by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.background,
        shape = AnthropicShapes.Sheet,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.88f)
                .padding(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "选择工作区",
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.textPrimary,
                )
                Row {
                    IconButton(onClick = {
                        haptics.tick()
                        state.fsListing?.currentPath?.let { path ->
                            onBrowsePath(path, !state.fsIncludeHidden)
                        }
                    }) {
                        Icon(
                            imageVector = if (state.fsIncludeHidden) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                            contentDescription = "隐藏文件",
                            tint = colors.textSecondary,
                        )
                    }
                    IconButton(onClick = {
                        haptics.softExpand()
                        newFolderName = ""
                        showMkdirDialog = true
                    }) {
                        Icon(
                            imageVector = Icons.Rounded.CreateNewFolder,
                            contentDescription = "新建文件夹",
                            tint = colors.accent,
                        )
                    }
                }
            }

            // Roots row
            if (state.fsRoots.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    state.fsRoots.forEach { root ->
                        val active = state.fsListing?.currentPath?.startsWith(root.path, ignoreCase = true) == true
                        val shortLabel = when {
                            root.kind == "home" -> "主目录"
                            root.name.startsWith("Local Disk (") -> root.name.removePrefix("Local Disk (").removeSuffix(")")
                            else -> root.name
                        }
                        Box(
                            modifier = Modifier
                                .clip(AnthropicShapes.Badge)
                                .background(if (active) colors.accentSoft else colors.surfaceSubtle)
                                .border(1.dp, if (active) colors.accent else colors.border, AnthropicShapes.Badge)
                                .clickable {
                                    haptics.tick()
                                    onBrowsePath(root.path, state.fsIncludeHidden)
                                }
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                        ) {
                            Text(
                                text = shortLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (active) colors.accent else colors.textPrimary,
                            )
                        }
                    }
                }
            }

            // Breadcrumbs + Up button
            state.fsListing?.let { listing ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(AnthropicShapes.Dropdown)
                        .background(colors.surfaceSubtle)
                        .border(1.dp, colors.border, AnthropicShapes.Dropdown)
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (listing.parentPath != null) {
                        IconButton(
                            onClick = {
                                haptics.tick()
                                onBrowsePath(listing.parentPath, state.fsIncludeHidden)
                            },
                            modifier = Modifier.size(30.dp),
                        ) {
                            Icon(
                                Icons.Rounded.ArrowUpward,
                                contentDescription = "上级目录",
                                tint = colors.accent,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState()),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        listing.breadcrumbs.forEachIndexed { idx, crumb ->
                            if (idx > 0) {
                                Icon(
                                    Icons.Rounded.ChevronRight,
                                    contentDescription = null,
                                    tint = colors.textSecondary,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                            Text(
                                text = crumb.label,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (idx == listing.breadcrumbs.lastIndex) FontWeight.SemiBold else FontWeight.Normal,
                                ),
                                color = if (idx == listing.breadcrumbs.lastIndex) colors.textPrimary else colors.textSecondary,
                                modifier = Modifier
                                    .clip(AnthropicShapes.Dropdown)
                                    .clickable {
                                        haptics.tick()
                                        onBrowsePath(crumb.path, state.fsIncludeHidden)
                                    }
                                    .padding(horizontal = 6.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
            }

            if (!state.fsError.isNullOrBlank()) {
                Text(
                    text = state.fsError,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.danger,
                )
            }

            // Directory entries
            Box(modifier = Modifier.weight(1f)) {
                if (state.isLoadingFs) {
                    CircularProgressIndicator(
                        color = colors.accent,
                        modifier = Modifier.align(Alignment.Center),
                    )
                } else {
                    val entries = state.fsListing?.entries.orEmpty().distinctBy { it.path }
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(entries, key = { it.path }) { entry ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(AnthropicShapes.Dropdown)
                                    .background(colors.card)
                                    .border(1.dp, colors.border, AnthropicShapes.Dropdown)
                                    .clickable(enabled = entry.isDirectory) {
                                        haptics.tick()
                                        onBrowsePath(entry.path, state.fsIncludeHidden)
                                    }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = if (entry.isDirectory) Icons.Rounded.Folder else Icons.Rounded.Description,
                                    contentDescription = null,
                                    tint = if (entry.isDirectory) colors.accent else colors.textSecondary,
                                    modifier = Modifier.size(20.dp),
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = entry.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (entry.isDirectory) colors.textPrimary else colors.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                if (entry.isDirectory) {
                                    Icon(
                                        Icons.Rounded.ChevronRight,
                                        contentDescription = null,
                                        tint = colors.textSecondary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            val currentPath = state.fsListing?.currentPath
            BouncyPillButton(
                text = if (currentPath != null) "选定此目录" else "加载中…",
                onClick = {
                    if (currentPath != null) {
                        wsNameInput = currentPath.substringAfterLast('\\').substringAfterLast('/').ifBlank { currentPath }
                        wsPromptInput = ""
                        showConfirmWorkspaceDialog = true
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
            )
        }
    }

    if (showMkdirDialog) {
        val currentPath = state.fsListing?.currentPath
        AlertDialog(
            onDismissRequest = { showMkdirDialog = false },
            containerColor = colors.card,
            shape = AnthropicShapes.Sheet,
            title = { Text("新建文件夹", color = colors.textPrimary) },
            text = {
                OutlinedTextField(
                    value = newFolderName,
                    onValueChange = { newFolderName = it },
                    label = { Text("文件夹名称") },
                    singleLine = true,
                    shape = AnthropicShapes.Dropdown,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (currentPath != null && newFolderName.isNotBlank()) {
                        haptics.confirm()
                        onCreateFolder(currentPath, newFolderName.trim())
                        showMkdirDialog = false
                    }
                }) {
                    Text("创建", color = colors.accent, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showMkdirDialog = false }) {
                    Text("取消", color = colors.textSecondary)
                }
            },
        )
    }

    if (showConfirmWorkspaceDialog) {
        val currentPath = state.fsListing?.currentPath ?: ""
        AlertDialog(
            onDismissRequest = { showConfirmWorkspaceDialog = false },
            containerColor = colors.card,
            shape = AnthropicShapes.Sheet,
            title = { Text("创建工作区", color = colors.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = currentPath,
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textSecondary,
                    )
                    OutlinedTextField(
                        value = wsNameInput,
                        onValueChange = { wsNameInput = it },
                        label = { Text("名称") },
                        singleLine = true,
                        shape = AnthropicShapes.Dropdown,
                    )
                    OutlinedTextField(
                        value = wsPromptInput,
                        onValueChange = { wsPromptInput = it },
                        label = { Text("初始指令（可选）") },
                        shape = AnthropicShapes.Dropdown,
                        maxLines = 3,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    haptics.success()
                    showConfirmWorkspaceDialog = false
                    onConfirmWorkspace(currentPath, wsNameInput, wsPromptInput)
                }) {
                    Text("创建", color = colors.accent, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmWorkspaceDialog = false }) {
                    Text("取消", color = colors.textSecondary)
                }
            },
        )
    }
}
