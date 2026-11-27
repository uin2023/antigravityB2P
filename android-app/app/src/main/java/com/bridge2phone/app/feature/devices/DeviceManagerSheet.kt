package com.bridge2phone.app.feature.devices

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bridge2phone.app.BridgeUiState
import com.bridge2phone.app.R
import com.bridge2phone.app.core.design.ClayIcon
import com.bridge2phone.app.core.design.EditorialShapes
import com.bridge2phone.app.core.design.EditorialTextStyles
import com.bridge2phone.app.core.design.LocalEditorialClay
import com.bridge2phone.app.core.haptics.LocalHapticEngine

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeviceManagerSheet(
    state: BridgeUiState,
    onDismiss: () -> Unit,
    onSwitchHost: (String) -> Unit,
    onAddHost: () -> Unit,
    onRemoveHost: (String) -> Unit,
    onRevokePeerDevice: (String) -> Unit,
) {
    val p = LocalEditorialClay.current
    val haptics = LocalHapticEngine.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = p.bg,
        shape = EditorialShapes.DockCard,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "设备管理",
                    style = EditorialTextStyles.SubHeroSerif,
                    color = p.text,
                )
                Row(
                    modifier = Modifier
                        .clip(EditorialShapes.Pill)
                        .background(p.clay)
                        .clickable {
                            haptics.confirm()
                            onAddHost()
                        }
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ClayIcon(
                        id = R.drawable.ic_plus,
                        contentDescription = null,
                        tint = p.onClay,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "添加电脑",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = p.onClay,
                    )
                }
            }

            Text(
                text = "HOSTS · 我的电脑",
                style = EditorialTextStyles.SectionEyebrow,
                color = p.muted,
            )

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                state.savedHosts.forEach { profile ->
                    val isActive = profile.id == state.activeHostId
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(EditorialShapes.ToolRow)
                            .then(
                                if (isActive) {
                                    Modifier.background(p.surface)
                                } else {
                                    Modifier
                                },
                            )
                            .clickable {
                                if (!isActive) {
                                    haptics.confirm()
                                    onSwitchHost(profile.id)
                                    onDismiss()
                                }
                            }
                            .padding(start = 12.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ClayIcon(
                            id = R.drawable.ic_monitor,
                            contentDescription = null,
                            tint = if (isActive) p.clay else p.muted,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = profile.serverName.ifBlank { profile.host },
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium,
                                ),
                                color = p.text,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${profile.host}:${profile.port}",
                                style = EditorialTextStyles.MonoMeta,
                                color = p.muted,
                            )
                        }
                        if (isActive) {
                            ClayIcon(
                                id = R.drawable.ic_check,
                                contentDescription = "当前",
                                tint = p.clay,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                        }
                        IconButton(
                            onClick = {
                                haptics.warning()
                                onRemoveHost(profile.id)
                            },
                            modifier = Modifier.size(32.dp),
                        ) {
                            ClayIcon(
                                id = R.drawable.ic_trash,
                                contentDescription = "移除",
                                tint = p.muted,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }

            HorizontalDivider(thickness = 1.dp, color = p.divider)

            val onlineCount = state.peerDevices.count { it.online }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "PEERS · 已连设备",
                    style = EditorialTextStyles.SectionEyebrow,
                    color = p.muted,
                )
                Text(
                    text = "$onlineCount/${state.peerDevices.size} 在线",
                    style = EditorialTextStyles.MonoMeta,
                    color = if (onlineCount > 0) p.green else p.muted,
                )
            }

            if (state.peerDevices.isEmpty()) {
                Text(
                    text = "暂无其他设备",
                    style = EditorialTextStyles.SecondaryBody,
                    color = p.muted,
                )
            } else {
                Column {
                    state.peerDevices.forEachIndexed { idx, dev ->
                        val isSelf = dev.deviceId == state.activeDeviceId
                        if (idx > 0) {
                            HorizontalDivider(thickness = 1.dp, color = p.divider)
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(if (dev.online) p.green else p.faint),
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            ClayIcon(
                                id = R.drawable.ic_smartphone,
                                contentDescription = null,
                                tint = p.muted,
                                modifier = Modifier.size(17.dp),
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = dev.deviceName,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                        color = p.text,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (isSelf) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Box(
                                            modifier = Modifier
                                                .clip(EditorialShapes.Pill)
                                                .background(p.surface2)
                                                .padding(horizontal = 7.dp, vertical = 1.dp),
                                        ) {
                                            Text(
                                                text = "本机",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = p.textSoft,
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = if (dev.online) "在线" else "离线",
                                    style = EditorialTextStyles.MonoMeta,
                                    color = if (dev.online) p.green else p.muted,
                                )
                            }
                            if (!isSelf) {
                                TextButton(onClick = {
                                    haptics.warning()
                                    onRevokePeerDevice(dev.deviceId)
                                }) {
                                    Text("踢出", color = p.red, style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
