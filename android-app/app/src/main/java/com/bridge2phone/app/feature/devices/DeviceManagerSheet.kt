package com.bridge2phone.app.feature.devices

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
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
import com.bridge2phone.app.core.design.AnthropicShapes
import com.bridge2phone.app.core.design.LocalAnthropicColors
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
    val colors = LocalAnthropicColors.current
    val haptics = LocalHapticEngine.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.background,
        shape = AnthropicShapes.Sheet,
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
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.textPrimary,
                )
                Row(
                    modifier = Modifier
                        .clip(AnthropicShapes.Badge)
                        .background(colors.accentSoft)
                        .clickable {
                            haptics.confirm()
                            onAddHost()
                        }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Rounded.Add,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "添加电脑",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.accent,
                    )
                }
            }

            Text(
                text = "我的电脑",
                style = MaterialTheme.typography.labelMedium,
                color = colors.textSecondary,
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                state.savedHosts.forEach { profile ->
                    val isActive = profile.id == state.activeHostId
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(AnthropicShapes.Dropdown)
                            .background(if (isActive) colors.accentSoft else colors.card)
                            .border(
                                1.dp,
                                if (isActive) colors.accent else colors.border,
                                AnthropicShapes.Dropdown,
                            )
                            .clickable {
                                if (!isActive) {
                                    haptics.confirm()
                                    onSwitchHost(profile.id)
                                    onDismiss()
                                }
                            }
                            .padding(start = 14.dp, end = 6.dp, top = 11.dp, bottom = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Rounded.Computer,
                            contentDescription = null,
                            tint = if (isActive) colors.accent else colors.textSecondary,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = profile.serverName.ifBlank { profile.host },
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium,
                                ),
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${profile.host}:${profile.port}",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary,
                            )
                        }
                        if (isActive) {
                            Icon(
                                Icons.Rounded.Check,
                                contentDescription = "当前",
                                tint = colors.accent,
                                modifier = Modifier.size(18.dp),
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
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                contentDescription = "移除",
                                tint = colors.textSecondary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(2.dp))
            val onlineCount = state.peerDevices.count { it.online }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "当前电脑已连设备",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textSecondary,
                )
                Text(
                    text = "$onlineCount/${state.peerDevices.size} 在线",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.success,
                )
            }

            if (state.peerDevices.isEmpty()) {
                Text(
                    text = "暂无其他设备",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    state.peerDevices.forEach { dev ->
                        val isSelf = dev.deviceId == state.activeDeviceId
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(AnthropicShapes.Dropdown)
                                .background(colors.card)
                                .border(1.dp, colors.border, AnthropicShapes.Dropdown)
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(if (dev.online) colors.success else colors.border),
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Icon(
                                Icons.Rounded.PhoneAndroid,
                                contentDescription = null,
                                tint = colors.textSecondary,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = dev.deviceName,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                        color = colors.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (isSelf) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Box(
                                            modifier = Modifier
                                                .clip(AnthropicShapes.Badge)
                                                .background(colors.accentSoft)
                                                .padding(horizontal = 6.dp, vertical = 1.dp),
                                        ) {
                                            Text(
                                                text = "本机",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = colors.accent,
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = if (dev.online) "在线" else "离线",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (dev.online) colors.success else colors.textSecondary,
                                )
                            }
                            if (!isSelf) {
                                TextButton(onClick = {
                                    haptics.warning()
                                    onRevokePeerDevice(dev.deviceId)
                                }) {
                                    Text("踢出", color = colors.danger, style = MaterialTheme.typography.labelMedium)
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
