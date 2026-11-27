package com.bridge2phone.app.feature.connect

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.bridge2phone.app.BridgeUiState
import com.bridge2phone.app.R
import com.bridge2phone.app.core.design.AnthropicCard
import com.bridge2phone.app.core.design.BouncyPillButton
import com.bridge2phone.app.core.design.ClayIcon
import com.bridge2phone.app.core.design.EditorialShapes
import com.bridge2phone.app.core.design.EditorialTextStyles
import com.bridge2phone.app.core.design.LocalEditorialClay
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
    val p = LocalEditorialClay.current
    val haptics = LocalHapticEngine.current

    var hostInput by remember(state.host) { mutableStateOf(state.host) }
    var portInput by remember(state.port) { mutableStateOf(state.port.toString()) }
    var codeInput by remember { mutableStateOf("") }
    var showPasteUri by remember { mutableStateOf(false) }
    var uriInput by remember { mutableStateOf("") }

    LaunchedEffect(state.connectionError) {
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
        focusedBorderColor = p.clay,
        unfocusedBorderColor = p.border,
        focusedTextColor = p.text,
        unfocusedTextColor = p.text,
        focusedLabelColor = p.clay,
        unfocusedLabelColor = p.muted,
        cursorColor = p.clay,
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(p.bg)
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
                    ClayIcon(
                        id = R.drawable.ic_arrow_left,
                        contentDescription = "返回",
                        tint = p.text,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(EditorialShapes.Card)
                    .background(p.surface)
                    .border(1.dp, p.border, EditorialShapes.Card),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.size(24.dp)) {
                    val w = size.width
                    val h = size.height
                    val stroke = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    // Back-left desk folio
                    drawRoundRect(
                        color = p.card,
                        topLeft = Offset(w * 0.08f, h * 0.14f),
                        size = Size(w * 0.56f, h * 0.44f),
                        cornerRadius = CornerRadius(2.5.dp.toPx(), 2.5.dp.toPx()),
                    )
                    drawRoundRect(
                        color = p.text,
                        topLeft = Offset(w * 0.08f, h * 0.14f),
                        size = Size(w * 0.56f, h * 0.44f),
                        cornerRadius = CornerRadius(2.5.dp.toPx(), 2.5.dp.toPx()),
                        style = stroke,
                    )
                    // Front-right mobile card
                    drawRoundRect(
                        color = p.surface,
                        topLeft = Offset(w * 0.44f, h * 0.30f),
                        size = Size(w * 0.48f, h * 0.58f),
                        cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
                    )
                    drawRoundRect(
                        color = p.text,
                        topLeft = Offset(w * 0.44f, h * 0.30f),
                        size = Size(w * 0.48f, h * 0.58f),
                        cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
                        style = stroke,
                    )
                    // Terracotta relay curve + spark node
                    val relay = Path().apply {
                        moveTo(w * 0.36f, h * 0.46f)
                        cubicTo(w * 0.50f, h * 0.46f, w * 0.50f, h * 0.57f, w * 0.65f, h * 0.57f)
                    }
                    drawPath(
                        path = relay,
                        color = p.clay,
                        style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round),
                    )
                    drawCircle(
                        color = p.clay,
                        radius = 2.dp.toPx(),
                        center = Offset(w * 0.68f, h * 0.57f),
                    )
                }
            }
            Column {
                Text(
                    text = if (onCancelAddHost != null) "添加电脑" else "Bridge2Phone",
                    style = EditorialTextStyles.HeroSerif,
                    color = p.text,
                )
                Text(
                    text = "连接 PC 端 Antigravity",
                    style = EditorialTextStyles.SecondaryBody,
                    color = p.muted,
                )
            }
        }

        if (state.savedHosts.isNotEmpty() && onCancelAddHost == null) {
            AnthropicCard {
                Text(
                    text = "SAVED HOSTS · 已保存的电脑",
                    style = EditorialTextStyles.SectionEyebrow,
                    color = p.muted,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Column {
                    state.savedHosts.forEachIndexed { idx, profile ->
                        if (idx > 0) {
                            HorizontalDivider(thickness = 1.dp, color = p.divider)
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(EditorialShapes.ToolRow)
                                .clickable {
                                    haptics.confirm()
                                    onSelectSavedHost(profile.id)
                                }
                                .padding(horizontal = 4.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            ClayIcon(
                                id = R.drawable.ic_monitor,
                                contentDescription = null,
                                tint = p.clay,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = profile.serverName,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                    color = p.text,
                                )
                                Text(
                                    text = "${profile.host}:${profile.port}",
                                    style = EditorialTextStyles.MonoMeta,
                                    color = p.muted,
                                )
                            }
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

        ThemeSegmentedControl(selected = state.themeMode, onSelect = onThemeModeChange)

        AnthropicCard {
            Text(
                text = "PAIRING · 扫码配对",
                style = EditorialTextStyles.SectionEyebrow,
                color = p.muted,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "扫描 PC 控制面板二维码",
                style = EditorialTextStyles.SecondaryBody,
                color = p.textSoft,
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
                isPrimary = true,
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
                    Text("模拟器直连", color = p.clay)
                }
                TextButton(onClick = {
                    haptics.softExpand()
                    showPasteUri = !showPasteUri
                }) {
                    Text(if (showPasteUri) "收起" else "粘贴链接", color = p.muted)
                }
            }

            AnimatedVisibility(visible = showPasteUri) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = uriInput,
                        onValueChange = { uriInput = it },
                        label = { Text("bridge2phone://pair?...") },
                        textStyle = EditorialTextStyles.ToolSummary.copy(color = p.text),
                        shape = EditorialShapes.ToolRow,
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
                text = "MANUAL · IP 配对",
                style = EditorialTextStyles.SectionEyebrow,
                color = p.muted,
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
                    placeholder = { Text("192.168.1.x", style = EditorialTextStyles.ToolSummary) },
                    textStyle = EditorialTextStyles.ToolSummary.copy(color = p.text),
                    shape = EditorialShapes.ToolRow,
                    colors = fieldColors,
                    singleLine = true,
                    modifier = Modifier.weight(2f),
                )
                OutlinedTextField(
                    value = portInput,
                    onValueChange = { portInput = it.filter(Char::isDigit) },
                    label = { Text("端口") },
                    textStyle = EditorialTextStyles.ToolSummary.copy(color = p.text),
                    shape = EditorialShapes.ToolRow,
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
                label = { Text("6 位配对码") },
                textStyle = EditorialTextStyles.ToolSummary.copy(color = p.text),
                shape = EditorialShapes.ToolRow,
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
                        .clip(EditorialShapes.ToolRow)
                        .background(p.permBg)
                        .border(1.dp, p.permBorder, EditorialShapes.ToolRow)
                        .padding(12.dp),
                ) {
                    Text(
                        text = state.connectionError,
                        style = EditorialTextStyles.SecondaryBody,
                        color = p.red,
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
                        color = p.clay,
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("连接中…", style = EditorialTextStyles.SecondaryBody, color = p.muted)
                }
            } else {
                BouncyPillButton(
                    text = "手动连接",
                    onClick = {
                        val port = portInput.toIntOrNull() ?: 8765
                        onPair(hostInput, port, codeInput)
                    },
                    isPrimary = false,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
