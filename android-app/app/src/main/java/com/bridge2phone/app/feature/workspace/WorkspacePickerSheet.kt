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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import com.bridge2phone.app.R
import com.bridge2phone.app.core.design.BouncyPillButton
import com.bridge2phone.app.core.design.ClayIcon
import com.bridge2phone.app.core.design.EditorialShapes
import com.bridge2phone.app.core.design.EditorialTextStyles
import com.bridge2phone.app.core.design.LocalEditorialClay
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
    val p = LocalEditorialClay.current
    val haptics = LocalHapticEngine.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var showMkdirDialog by remember { mutableStateOf(false) }
    var newFolderName by remember { mutableStateOf("") }
    var showConfirmWorkspaceDialog by remember { mutableStateOf(false) }
    var wsNameInput by remember { mutableStateOf("") }
    var wsPromptInput by remember { mutableStateOf("") }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = p.clay,
        unfocusedBorderColor = p.border,
        focusedTextColor = p.text,
        unfocusedTextColor = p.text,
        focusedLabelColor = p.clay,
        unfocusedLabelColor = p.muted,
        cursorColor = p.clay,
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = p.bg,
        shape = EditorialShapes.DockCard,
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
                    style = EditorialTextStyles.SubHeroSerif,
                    color = p.text,
                )
                Row {
                    IconButton(onClick = {
                        haptics.tick()
                        state.fsListing?.currentPath?.let { path ->
                            onBrowsePath(path, !state.fsIncludeHidden)
                        }
                    }) {
                        ClayIcon(
                            id = if (state.fsIncludeHidden) R.drawable.ic_eye else R.drawable.ic_eye_off,
                            contentDescription = "隐藏文件",
                            tint = p.muted,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                    IconButton(onClick = {
                        haptics.softExpand()
                        newFolderName = ""
                        showMkdirDialog = true
                    }) {
                        ClayIcon(
                            id = R.drawable.ic_folder_plus,
                            contentDescription = "新建文件夹",
                            tint = p.clay,
                            modifier = Modifier.size(19.dp),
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
                                .clip(EditorialShapes.Pill)
                                .background(if (active) p.surface2 else p.surface)
                                .border(
                                    1.dp,
                                    if (active) p.borderStrong else p.border,
                                    EditorialShapes.Pill,
                                )
                                .clickable {
                                    haptics.tick()
                                    onBrowsePath(root.path, state.fsIncludeHidden)
                                }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Text(
                                text = shortLabel,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                ),
                                color = if (active) p.text else p.muted,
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
                        .clip(EditorialShapes.ToolRow)
                        .background(p.surface)
                        .border(1.dp, p.border, EditorialShapes.ToolRow)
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
                            ClayIcon(
                                id = R.drawable.ic_arrow_up,
                                contentDescription = "上级目录",
                                tint = p.clay,
                                modifier = Modifier.size(16.dp),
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
                                ClayIcon(
                                    id = R.drawable.ic_chevron_right,
                                    contentDescription = null,
                                    tint = p.faint,
                                    modifier = Modifier.size(14.dp),
                                )
                            }
                            Text(
                                text = crumb.label,
                                style = EditorialTextStyles.MonoMeta.copy(
                                    fontWeight = if (idx == listing.breadcrumbs.lastIndex) FontWeight.SemiBold else FontWeight.Normal,
                                ),
                                color = if (idx == listing.breadcrumbs.lastIndex) p.text else p.muted,
                                modifier = Modifier
                                    .clip(EditorialShapes.Code)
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
                    style = EditorialTextStyles.SecondaryBody,
                    color = p.red,
                )
            }

            // De-boxed Directory entries
            Box(modifier = Modifier.weight(1f)) {
                if (state.isLoadingFs) {
                    CircularProgressIndicator(
                        color = p.clay,
                        modifier = Modifier.align(Alignment.Center),
                        strokeWidth = 2.dp,
                    )
                } else {
                    val entries = state.fsListing?.entries.orEmpty().distinctBy { it.path }
                    LazyColumn {
                        itemsIndexed(entries, key = { _, e -> e.path }) { idx, entry ->
                            if (idx > 0) {
                                HorizontalDivider(thickness = 1.dp, color = p.divider)
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(EditorialShapes.ToolRow)
                                    .clickable(enabled = entry.isDirectory) {
                                        haptics.tick()
                                        onBrowsePath(entry.path, state.fsIncludeHidden)
                                    }
                                    .padding(horizontal = 8.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                ClayIcon(
                                    id = if (entry.isDirectory) R.drawable.ic_folder else R.drawable.ic_file_text,
                                    contentDescription = null,
                                    tint = if (entry.isDirectory) p.clay else p.muted,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = entry.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (entry.isDirectory) p.text else p.muted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                if (entry.isDirectory) {
                                    ClayIcon(
                                        id = R.drawable.ic_chevron_right,
                                        contentDescription = null,
                                        tint = p.faint,
                                        modifier = Modifier.size(16.dp),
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
                isPrimary = true,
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
            containerColor = p.card,
            shape = EditorialShapes.DockCard,
            title = { Text("新建文件夹", style = EditorialTextStyles.SubHeroSerif, color = p.text) },
            text = {
                OutlinedTextField(
                    value = newFolderName,
                    onValueChange = { newFolderName = it },
                    label = { Text("文件夹名称") },
                    singleLine = true,
                    shape = EditorialShapes.ToolRow,
                    colors = fieldColors,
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
                    Text("创建", color = p.clay, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showMkdirDialog = false }) {
                    Text("取消", color = p.muted)
                }
            },
        )
    }

    if (showConfirmWorkspaceDialog) {
        val currentPath = state.fsListing?.currentPath ?: ""
        AlertDialog(
            onDismissRequest = { showConfirmWorkspaceDialog = false },
            containerColor = p.card,
            shape = EditorialShapes.DockCard,
            title = { Text("创建工作区", style = EditorialTextStyles.SubHeroSerif, color = p.text) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = currentPath,
                        style = EditorialTextStyles.MonoMeta,
                        color = p.muted,
                    )
                    OutlinedTextField(
                        value = wsNameInput,
                        onValueChange = { wsNameInput = it },
                        label = { Text("名称") },
                        singleLine = true,
                        shape = EditorialShapes.ToolRow,
                        colors = fieldColors,
                    )
                    OutlinedTextField(
                        value = wsPromptInput,
                        onValueChange = { wsPromptInput = it },
                        label = { Text("初始指令（可选）") },
                        shape = EditorialShapes.ToolRow,
                        colors = fieldColors,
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
                    Text("创建", color = p.clay, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmWorkspaceDialog = false }) {
                    Text("取消", color = p.muted)
                }
            },
        )
    }
}
