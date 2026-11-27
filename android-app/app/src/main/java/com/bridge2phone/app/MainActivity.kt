package com.bridge2phone.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bridge2phone.app.core.design.AnchoredRoundedDropdown
import com.bridge2phone.app.core.design.BouncyPillButton
import com.bridge2phone.app.core.design.Bridge2PhoneTheme
import com.bridge2phone.app.core.design.DropdownOption
import com.bridge2phone.app.core.design.EditorialShapes
import com.bridge2phone.app.core.design.EditorialTextStyles
import com.bridge2phone.app.core.design.LocalEditorialClay
import com.bridge2phone.app.core.design.ThemeSegmentedControl
import com.bridge2phone.app.core.haptics.HapticIntensity
import com.bridge2phone.app.core.haptics.LocalHapticEngine
import com.bridge2phone.app.core.haptics.rememberHapticEngine
import com.bridge2phone.app.feature.chat.ChatScreen
import com.bridge2phone.app.feature.connect.ConnectScreen
import com.bridge2phone.app.feature.devices.DeviceManagerSheet
import com.bridge2phone.app.feature.sidebar.ConversationDrawer
import com.bridge2phone.app.feature.workspace.WorkspacePickerSheet
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: BridgeViewModel = viewModel()
            val state by viewModel.uiState.collectAsState()
            val haptics = rememberHapticEngine()

            LaunchedEffect(state.hapticsEnabled, state.hapticIntensity) {
                haptics.enabled = state.hapticsEnabled
                haptics.intensity = state.hapticIntensity
            }

            CompositionLocalProvider(LocalHapticEngine provides haptics) {
                Bridge2PhoneTheme(themeMode = state.themeMode) {
                    Bridge2PhoneRoot(state = state, viewModel = viewModel)
                }
            }
        }
    }
}

@Composable
private fun Bridge2PhoneRoot(
    state: BridgeUiState,
    viewModel: BridgeViewModel,
) {
    val haptics = LocalHapticEngine.current
    if (!state.isPaired || state.isAddingHost) {
        ConnectScreen(
            state = state,
            onPair = { host, port, code -> viewModel.pair(host, port, code) { haptics.success() } },
            onPairFromQrUri = { uri -> viewModel.pairFromQrUri(uri) { haptics.success() } },
            onThemeModeChange = { viewModel.setThemeMode(it) },
            onSelectSavedHost = { id -> viewModel.switchHost(id) },
            onCancelAddHost = if (state.isPaired && state.isAddingHost) {
                { viewModel.closeAddHost() }
            } else {
                null
            },
        )
        return
    }

    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    var showWorkspacePicker by remember { mutableStateOf(false) }
    var showDeviceManager by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ConversationDrawer(
                state = state,
                onSelectConversation = { id ->
                    viewModel.selectConversation(id)
                    scope.launch { drawerState.close() }
                },
                onNewConversation = {
                    viewModel.createConversation()
                    scope.launch { drawerState.close() }
                },
                onOpenWorkspacePicker = {
                    scope.launch { drawerState.close() }
                    viewModel.openWorkspaceBrowser()
                    showWorkspacePicker = true
                },
                onRenameConversation = { id, title ->
                    viewModel.updateConversation(id = id, title = title)
                },
                onTogglePin = { conv ->
                    viewModel.updateConversation(id = conv.id, pinned = !conv.pinned)
                },
                onToggleStar = { conv ->
                    viewModel.updateConversation(id = conv.id, starred = !conv.starred)
                },
                onArchiveConversation = { id ->
                    viewModel.updateConversation(id = id, archived = true)
                },
                onDeleteConversation = { id ->
                    viewModel.deleteConversation(id)
                },
                onRefreshQuota = { viewModel.refreshQuota() },
                onOpenDeviceManager = {
                    scope.launch { drawerState.close() }
                    viewModel.loadPeerDevices()
                    showDeviceManager = true
                },
                onOpenSettings = { showSettings = true },
            )
        },
    ) {
        ChatScreen(
            state = state,
            onOpenDrawer = { scope.launch { drawerState.open() } },
            onSendMessage = { text -> viewModel.sendMessage(text) },
            onCancelRun = { viewModel.cancelRun() },
            onRespondApproval = { approvalId, decision, answers, comment ->
                viewModel.respondApproval(approvalId, decision, answers, comment)
            },
            onUpdateModelConfig = { convId, cfg ->
                viewModel.updateConversationSettings(convId, modelConfig = cfg)
            },
            onUpdatePermissions = { convId, perms ->
                viewModel.updateConversationSettings(convId, permissions = perms)
            },
            onNewConversation = { viewModel.createConversation() },
            onClearBanner = { viewModel.clearBanner() },
        )
    }

    if (showDeviceManager) {
        DeviceManagerSheet(
            state = state,
            onDismiss = { showDeviceManager = false },
            onSwitchHost = { id -> viewModel.switchHost(id) },
            onAddHost = {
                showDeviceManager = false
                viewModel.openAddHost()
            },
            onRemoveHost = { id -> viewModel.removeSavedHost(id) },
            onRevokePeerDevice = { deviceId -> viewModel.revokePeerDevice(deviceId) },
        )
    }

    if (showWorkspacePicker) {
        WorkspacePickerSheet(
            state = state,
            onDismiss = { showWorkspacePicker = false },
            onBrowsePath = { path, includeHidden -> viewModel.browseDirectory(path, includeHidden) },
            onCreateFolder = { parent, name -> viewModel.createFolder(parent, name) },
            onConfirmWorkspace = { rootPath, name, prompt ->
                viewModel.createWorkspace(rootPath, name, prompt) {
                    showWorkspacePicker = false
                }
            },
        )
    }

    if (showSettings) {
        SettingsDialog(
            state = state,
            onDismiss = { showSettings = false },
            onThemeChange = { viewModel.setThemeMode(it) },
            onHapticsToggle = { viewModel.setHapticsEnabled(it) },
            onHapticIntensityChange = { viewModel.setHapticIntensity(it) },
            onDisconnect = {
                showSettings = false
                viewModel.disconnect()
            },
        )
    }
}

@Composable
private fun SettingsDialog(
    state: BridgeUiState,
    onDismiss: () -> Unit,
    onThemeChange: (com.bridge2phone.app.core.design.ThemeMode) -> Unit,
    onHapticsToggle: (Boolean) -> Unit,
    onHapticIntensityChange: (HapticIntensity) -> Unit,
    onDisconnect: () -> Unit,
) {
    val p = LocalEditorialClay.current
    val haptics = LocalHapticEngine.current

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = p.card,
        shape = EditorialShapes.DockCard,
        title = {
            Text(
                text = "设置",
                style = EditorialTextStyles.SubHeroSerif,
                color = p.text,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                ThemeSegmentedControl(selected = state.themeMode, onSelect = onThemeChange)

                Row(
                    modifier = androidx.compose.ui.Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("触感反馈", color = p.text, style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = state.hapticsEnabled,
                        onCheckedChange = {
                            onHapticsToggle(it)
                            if (it) haptics.confirm()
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

                AnchoredRoundedDropdown(
                    label = "强度",
                    selectedValue = state.hapticIntensity,
                    options = HapticIntensity.entries.map { DropdownOption(it, it.label) },
                    onSelect = onHapticIntensityChange,
                    enabled = state.hapticsEnabled,
                )

                BouncyPillButton(
                    text = "断开连接",
                    onClick = onDisconnect,
                    isPrimary = false,
                    modifier = androidx.compose.ui.Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("完成", color = p.clay)
            }
        },
    )
}
