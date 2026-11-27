package com.bridge2phone.app.feature.connect

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.res.painterResource
import com.bridge2phone.app.R
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.bridge2phone.app.BridgeUiState
import com.bridge2phone.app.core.design.AnthropicCard
import com.bridge2phone.app.core.design.AnthropicShapes
import com.bridge2phone.app.core.design.BouncyPillButton
import com.bridge2phone.app.core.design.LocalAnthropicColors
import com.bridge2phone.app.core.design.ThemeMode
import com.bridge2phone.app.core.design.ThemeSegmentedControl
import com.bridge2phone.app.core.haptics.LocalHapticEngine
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions

@Composable
fun ConnectScreen(
    state: BridgeUiState,
    onPair: (host: String, port: Int, code: String) -> Unit,
    onPairFromQrUri: (String) -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onSelectSavedHost: (String) -> Unit = {},
    onCancelAddHost: (() -> Unit)? = null,
) {
    val colors = LocalAnthropicColors.current
    val haptics = LocalHapticEngine.current

    var hostInput by remember(state.host) { mutableStateOf(state.host) }
    var portInput by remember(state.port) { mutableStateOf(state.port.toString()) }
    var codeInput by remember { mutableStateOf("") }
    var showPasteUri by remember { mutableStateOf(false) }
    var uriInput by remember { mutableStateOf("") }

    androidx.compose.runtime.LaunchedEffect(state.connectionError) {
        if (!state.connectionError.isNullOrBlank()) {
            haptics.warning()
        }
    }

    val qrLauncher = rememberLauncherForActivityResult(ScanContract()) { result ->
        val contents = result.contents
        if (!contents.isNullOrBlank()) {
            haptics.success()
            onPairFromQrUri(contents)
        }
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = colors.accent,
        unfocusedBorderColor = colors.border,
        focusedTextColor = colors.textPrimary,
        unfocusedTextColor = colors.textPrimary,
        focusedLabelColor = colors.accent,
        unfocusedLabelColor = colors.textSecondary,
        cursorColor = colors.accent,
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (onCancelAddHost != null) {
                IconButton(onClick = {
                    haptics.tick()
                    onCancelAddHost()
                }) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回", tint = colors.textPrimary)
                }
            }
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(AnthropicShapes.Dropdown)
                    .background(colors.accent),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_launcher_foreground),
                    contentDescription = "Bridge2Phone",
                    modifier = Modifier.size(56.dp),
                )
            }
            Column {
                Text(
                    text = if (onCancelAddHost != null) "添加电脑" else "Bridge2Phone",
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.textPrimary,
                )
                Text(
                    text = "连接 PC 端 Antigravity",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                )
            }
        }

        if (state.savedHosts.isNotEmpty() && onCancelAddHost == null) {
            AnthropicCard {
                Text(
                    text = "已保存的电脑",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary,
                )
                Spacer(modifier = Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    state.savedHosts.forEach { profile ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(AnthropicShapes.Dropdown)
                                .background(colors.surfaceSubtle)
                                .border(1.dp, colors.border, AnthropicShapes.Dropdown)
                                .clickable {
                                    haptics.confirm()
                                    onSelectSavedHost(profile.id)
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.Computer, contentDescription = null, tint = colors.accent, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(profile.serverName, style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
                                Text("${profile.host}:${profile.port}", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                            }
                            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }

        ThemeSegmentedControl(selected = state.themeMode, onSelect = onThemeModeChange)

        AnthropicCard {
            Text(
                text = "扫码配对",
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "扫描 PC 控制面板二维码",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
            )
            Spacer(modifier = Modifier.height(12.dp))
            BouncyPillButton(
                text = "扫码连接",
                onClick = {
                    val options = ScanOptions().apply {
                        setDesiredBarcodeFormats(ScanOptions.QR_CODE)
                        setPrompt("对准 PC 控制面板二维码")
                        setBeepEnabled(false)
                        setOrientationLocked(false)
                    }
                    qrLauncher.launch(options)
                },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                TextButton(onClick = {
                    haptics.tick()
                    hostInput = "10.0.2.2"
                    portInput = "8765"
                }) {
                    Text("模拟器直连", color = colors.accent)
                }
                TextButton(onClick = {
                    haptics.softExpand()
                    showPasteUri = !showPasteUri
                }) {
                    Text(if (showPasteUri) "收起" else "粘贴链接", color = colors.textSecondary)
                }
            }

            AnimatedVisibility(visible = showPasteUri) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = uriInput,
                        onValueChange = { uriInput = it },
                        label = { Text("bridge2phone://pair?...") },
                        shape = AnthropicShapes.Dropdown,
                        colors = fieldColors,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    BouncyPillButton(
                        text = "连接",
                        onClick = { onPairFromQrUri(uriInput) },
                        isPrimary = false,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        AnthropicCard {
            Text(
                text = "IP 配对",
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary,
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = hostInput,
                    onValueChange = { hostInput = it },
                    label = { Text("IP 地址") },
                    placeholder = { Text("192.168.1.x") },
                    shape = AnthropicShapes.Dropdown,
                    colors = fieldColors,
                    singleLine = true,
                    modifier = Modifier.weight(2f),
                )
                OutlinedTextField(
                    value = portInput,
                    onValueChange = { portInput = it.filter(Char::isDigit) },
                    label = { Text("端口") },
                    shape = AnthropicShapes.Dropdown,
                    colors = fieldColors,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = codeInput,
                onValueChange = { codeInput = it.filter(Char::isDigit).take(6) },
                label = { Text("配对码") },
                shape = AnthropicShapes.Dropdown,
                colors = fieldColors,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(modifier = Modifier.height(14.dp))

            if (!state.connectionError.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(AnthropicShapes.Dropdown)
                        .background(colors.danger.copy(alpha = 0.12f))
                        .border(1.dp, colors.danger.copy(alpha = 0.4f), AnthropicShapes.Dropdown)
                        .padding(12.dp),
                ) {
                    Text(
                        text = state.connectionError,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.danger,
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
            }

            if (state.isConnecting) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(
                        color = colors.accent,
                        modifier = Modifier.size(22.dp),
                        strokeWidth = 2.5.dp,
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("连接中…", color = colors.textSecondary)
                }
            } else {
                BouncyPillButton(
                    text = "连接",
                    onClick = {
                        val port = portInput.toIntOrNull() ?: 8765
                        onPair(hostInput, port, codeInput)
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
