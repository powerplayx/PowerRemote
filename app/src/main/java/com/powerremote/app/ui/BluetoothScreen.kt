package com.powerremote.app.ui

import android.app.Activity
import android.bluetooth.BluetoothAdapter
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothConnected
import androidx.compose.material.icons.rounded.BluetoothDisabled
import androidx.compose.material.icons.rounded.BluetoothSearching
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Mouse
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.SettingsRemote
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.VolumeDown
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.powerremote.app.bt.BluetoothAccess
import com.powerremote.app.bt.BluetoothMouseButton
import com.powerremote.app.bt.BluetoothRemoteKey
import com.powerremote.app.bt.BluetoothRemoteStage
import com.powerremote.app.bt.BluetoothRemoteState
import kotlin.math.abs

private const val BLUETOOTH_MODE_REMOTE = 0
private const val BLUETOOTH_MODE_TOUCHPAD = 1
private const val HID_UNITS_PER_DP = 2.0f
private const val SCROLL_STEP_DP = 22.0f

@Composable
fun BluetoothRemoteScreen(
    ui: UiState,
    viewModel: AppViewModel,
) {
    val context = LocalContext.current
    val bluetooth = ui.bluetooth
    var controlMode by rememberSaveable { mutableIntStateOf(BLUETOOTH_MODE_REMOTE) }
    var showDeviceNameDialog by rememberSaveable { mutableStateOf(false) }
    var deviceNameDraft by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(Unit) {
        viewModel.refreshBluetooth()
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        viewModel.refreshBluetooth()
        if (BluetoothAccess.hasRuntimePermissions(context) && BluetoothAccess.isEnabled(context)) {
            viewModel.startBluetoothRemote()
        }
    }

    val enableLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        viewModel.refreshBluetooth()
        if (result.resultCode == Activity.RESULT_OK) {
            viewModel.startBluetoothRemote()
        }
    }

    val discoverableLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) {
        // The system dialog handles the result; the status card remains available
        // if the phone needs to be made discoverable again.
    }

    val startDiscoverable: () -> Unit = {
        val intent = Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE).apply {
            putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION, 300)
        }
        discoverableLauncher.launch(intent)
    }

    val primaryLabel: String = when (bluetooth.stage) {
        BluetoothRemoteStage.CHECKING -> "Checking Bluetooth…"
        BluetoothRemoteStage.UNSUPPORTED -> "Unsupported"
        BluetoothRemoteStage.PERMISSION_REQUIRED -> "Allow Bluetooth access"
        BluetoothRemoteStage.BLUETOOTH_OFF -> "Turn on Bluetooth"
        BluetoothRemoteStage.IDLE -> "Start Bluetooth remote"
        BluetoothRemoteStage.STARTING -> "Starting…"
        BluetoothRemoteStage.WAITING_FOR_HOST -> "Make discoverable"
        BluetoothRemoteStage.CONNECTED -> "Connected"
        BluetoothRemoteStage.ERROR -> "Try again"
    }

    val primaryAction: (() -> Unit)? = when (bluetooth.stage) {
        BluetoothRemoteStage.PERMISSION_REQUIRED -> {
            { permissionLauncher.launch(BluetoothAccess.requiredPermissions()) }
        }
        BluetoothRemoteStage.BLUETOOTH_OFF -> {
            { enableLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)) }
        }
        BluetoothRemoteStage.IDLE, BluetoothRemoteStage.ERROR -> {
            { viewModel.startBluetoothRemote() }
        }
        BluetoothRemoteStage.WAITING_FOR_HOST -> startDiscoverable
        else -> null
    }

    val showStop = bluetooth.stage == BluetoothRemoteStage.WAITING_FOR_HOST ||
        bluetooth.stage == BluetoothRemoteStage.CONNECTED ||
        bluetooth.stage == BluetoothRemoteStage.STARTING

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        item {
            ScreenHeader(
                title = "Bluetooth remote",
                subtitle = "D-pad · media keys · TV and PC",
            )
        }
        item {
            BluetoothStatusCard(
                state = bluetooth,
                primaryLabel = primaryLabel,
                primaryAction = primaryAction,
                showStop = showStop,
                onStop = viewModel::stopBluetoothRemote,
                onSetName = {
                    deviceNameDraft = bluetooth.localName.take(BluetoothAccess.MAX_DEVICE_NAME_LENGTH)
                    showDeviceNameDialog = true
                },
            )
        }
        item {
            GlowCard(
                onClick = { viewModel.navigate(Screen.BluetoothAnalyzer) },
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(PrColors.CyanSoft.copy(alpha = 0.6f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.BluetoothSearching,
                            contentDescription = null,
                            tint = PrColors.Cyan,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Bluetooth LE analyzer",
                            style = MaterialTheme.typography.titleMedium,
                            color = PrColors.TextPrimary,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "Scan nearby BLE advertisements and inspect raw data.",
                            style = MaterialTheme.typography.bodySmall,
                            color = PrColors.TextMuted,
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = PrColors.TextMuted,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }
        if (bluetooth.stage == BluetoothRemoteStage.CONNECTED) {
            item {
                BluetoothModeSwitcher(
                    selected = controlMode,
                    onSelect = { controlMode = it },
                )
            }
            item {
                if (controlMode == BLUETOOTH_MODE_REMOTE) {
                    BluetoothRemoteControls(onKey = viewModel::sendBluetoothKey)
                } else {
                    BluetoothTouchpadControls(
                        onMove = viewModel::sendBluetoothMouseMove,
                        onClick = viewModel::sendBluetoothMouseClick,
                        onScroll = viewModel::sendBluetoothMouseScroll,
                    )
                }
            }
        }
        item {
            BluetoothHelpCard(state = bluetooth)
        }
    }

    if (showDeviceNameDialog) {
        AlertDialog(
            onDismissRequest = { showDeviceNameDialog = false },
            containerColor = PrColors.SurfaceAlt,
            titleContentColor = PrColors.TextPrimary,
            textContentColor = PrColors.TextSecondary,
            shape = RoundedCornerShape(24.dp),
            title = { Text("Device name") },
            text = {
                Column {
                    OutlinedTextField(
                        value = deviceNameDraft,
                        onValueChange = { value ->
                            if (value.length <= BluetoothAccess.MAX_DEVICE_NAME_LENGTH) {
                                deviceNameDraft = value
                            }
                        },
                        singleLine = true,
                        label = { Text("Name shown to PC/TV") },
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.None,
                            autoCorrectEnabled = false,
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "This is the name a PC or TV shows while pairing. Up to ${BluetoothAccess.MAX_DEVICE_NAME_LENGTH} characters. Changing it requires restarting the Bluetooth remote.",
                        style = MaterialTheme.typography.bodySmall,
                        color = PrColors.TextMuted,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (viewModel.setBluetoothDeviceName(deviceNameDraft)) {
                            showDeviceNameDialog = false
                        }
                    },
                    enabled = deviceNameDraft.isNotBlank(),
                ) {
                    Text("Apply", color = PrColors.Cyan, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeviceNameDialog = false }) {
                    Text("Cancel", color = PrColors.TextSecondary)
                }
            },
        )
    }
}

@Composable
private fun BluetoothStatusCard(
    state: BluetoothRemoteState,
    primaryLabel: String,
    primaryAction: (() -> Unit)?,
    showStop: Boolean,
    onStop: () -> Unit,
    onSetName: () -> Unit,
) {
    val accent: Color
    val icon: ImageVector
    val pillLabel: String
    val description: String
    when (state.stage) {
        BluetoothRemoteStage.CHECKING -> {
            accent = PrColors.Cyan
            icon = Icons.Rounded.Bluetooth
            pillLabel = "Checking"
            description = "Checking Bluetooth support…"
        }
        BluetoothRemoteStage.UNSUPPORTED -> {
            accent = PrColors.Amber
            icon = Icons.Rounded.BluetoothDisabled
            pillLabel = "Unsupported"
            description = state.message.ifBlank { "Bluetooth remote isn't available on this device." }
        }
        BluetoothRemoteStage.PERMISSION_REQUIRED -> {
            accent = PrColors.Amber
            icon = Icons.Rounded.BluetoothDisabled
            pillLabel = "Permission needed"
            description = "Allow Nearby devices so PowerRemote can register as a Bluetooth keyboard and media remote."
        }
        BluetoothRemoteStage.BLUETOOTH_OFF -> {
            accent = PrColors.Amber
            icon = Icons.Rounded.BluetoothDisabled
            pillLabel = "Bluetooth off"
            description = "Turn on Bluetooth, then start the remote."
        }
        BluetoothRemoteStage.IDLE -> {
            accent = PrColors.Cyan
            icon = Icons.Rounded.Bluetooth
            pillLabel = "Ready"
            description = "Pair this phone from your TV, console or computer's Bluetooth settings, then use it as a standard HID remote."
        }
        BluetoothRemoteStage.STARTING -> {
            accent = PrColors.Cyan
            icon = Icons.Rounded.Bluetooth
            pillLabel = "Starting"
            description = "Registering the HID keyboard and media profile…"
        }
        BluetoothRemoteStage.WAITING_FOR_HOST -> {
            accent = PrColors.Amber
            icon = Icons.Rounded.BluetoothSearching
            pillLabel = "Waiting"
            description = "On the TV/PC, open Bluetooth settings and pair with this phone. Tap Make discoverable if it isn't listed."
        }
        BluetoothRemoteStage.CONNECTED -> {
            accent = PrColors.Green
            icon = Icons.Rounded.BluetoothConnected
            pillLabel = "Connected"
            description = "Connected to ${state.hostName.ifBlank { "Bluetooth host" }}. Use the remote or touchpad below."
        }
        BluetoothRemoteStage.ERROR -> {
            accent = PrColors.Red
            icon = Icons.Rounded.BluetoothDisabled
            pillLabel = "Unavailable"
            description = state.message.ifBlank { "Bluetooth HID couldn't start." }
        }
    }
    val showLocalName = state.stage == BluetoothRemoteStage.IDLE ||
        state.stage == BluetoothRemoteStage.WAITING_FOR_HOST ||
        state.stage == BluetoothRemoteStage.CONNECTED ||
        state.stage == BluetoothRemoteStage.STARTING

    GlowCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        borderColor = accent.copy(alpha = 0.3f),
        contentPadding = PaddingValues(20.dp),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(50.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(26.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Pill(text = pillLabel, color = accent, background = accent.copy(alpha = 0.13f))
                    Spacer(Modifier.height(5.dp))
                    Text(
                        text = when (state.stage) {
                            BluetoothRemoteStage.CONNECTED -> state.hostName.ifBlank { "Bluetooth host" }
                            BluetoothRemoteStage.WAITING_FOR_HOST -> "Waiting for a TV or PC"
                            BluetoothRemoteStage.UNSUPPORTED -> "Bluetooth HID unavailable"
                            BluetoothRemoteStage.ERROR -> "Couldn't start Bluetooth HID"
                            BluetoothRemoteStage.BLUETOOTH_OFF -> "Bluetooth is off"
                            BluetoothRemoteStage.PERMISSION_REQUIRED -> "Nearby devices permission"
                            BluetoothRemoteStage.STARTING -> "Starting Bluetooth remote"
                            BluetoothRemoteStage.IDLE -> "Bluetooth remote is off"
                            BluetoothRemoteStage.CHECKING -> "Checking Bluetooth"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = PrColors.TextPrimary,
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = PrColors.TextSecondary,
            )
            if (showLocalName) {
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Device name: ${state.localName.ifBlank { "Unknown" }}",
                        style = MaterialTheme.typography.labelSmall,
                        color = PrColors.TextMuted,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "Set name",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = PrColors.Cyan,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onSetName)
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }
            if (primaryAction != null || showStop) {
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (primaryAction != null) {
                        PrimaryButton(
                            text = primaryLabel,
                            onClick = primaryAction,
                            enabled = state.stage != BluetoothRemoteStage.STARTING &&
                                state.stage != BluetoothRemoteStage.CHECKING &&
                                state.stage != BluetoothRemoteStage.UNSUPPORTED,
                            icon = when (state.stage) {
                                BluetoothRemoteStage.PERMISSION_REQUIRED -> Icons.Rounded.BluetoothDisabled
                                BluetoothRemoteStage.BLUETOOTH_OFF -> Icons.Rounded.Bluetooth
                                BluetoothRemoteStage.WAITING_FOR_HOST -> Icons.Rounded.BluetoothSearching
                                BluetoothRemoteStage.IDLE, BluetoothRemoteStage.ERROR -> Icons.Rounded.BluetoothSearching
                                else -> null
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (showStop) {
                        SecondaryButton(
                            text = "Stop remote",
                            onClick = onStop,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BluetoothRemoteControls(
    onKey: (BluetoothRemoteKey) -> Unit,
) {
    GlowCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        borderColor = PrColors.Cyan.copy(alpha = 0.25f),
        contentPadding = PaddingValues(16.dp),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Remote",
                    style = MaterialTheme.typography.titleLarge,
                    color = PrColors.TextPrimary,
                    modifier = Modifier.weight(1f),
                )
                Pill(text = "HID keyboard + media", color = PrColors.Cyan, background = PrColors.CyanSoft)
            }
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                HidLabeledKey(Icons.Rounded.PowerSettingsNew, "Power", tint = PrColors.Red) {
                    onKey(BluetoothRemoteKey.POWER)
                }
                HidLabeledKey(Icons.Rounded.Home, "Home", tint = PrColors.Cyan) {
                    onKey(BluetoothRemoteKey.HOME)
                }
                HidLabeledKey(Icons.Rounded.ArrowBack, "Back") {
                    onKey(BluetoothRemoteKey.BACK)
                }
                HidLabeledKey(Icons.Rounded.Menu, "Menu") {
                    onKey(BluetoothRemoteKey.MENU)
                }
            }
            Spacer(Modifier.height(14.dp))
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val padSize = (maxWidth - 124.dp).coerceIn(150.dp, 214.dp)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    HidRocker(
                        label = "VOL",
                        topIcon = Icons.Rounded.VolumeUp,
                        topDescription = "Volume up",
                        onTop = { onKey(BluetoothRemoteKey.VOLUME_UP) },
                        bottomIcon = Icons.Rounded.VolumeDown,
                        bottomDescription = "Volume down",
                        onBottom = { onKey(BluetoothRemoteKey.VOLUME_DOWN) },
                    )
                    Spacer(Modifier.width(12.dp))
                    HidDPad(size = padSize, onKey = onKey)
                    Spacer(Modifier.width(12.dp))
                    HidRocker(
                        label = "CH",
                        topIcon = Icons.Rounded.KeyboardArrowUp,
                        topDescription = "Channel up",
                        onTop = { onKey(BluetoothRemoteKey.CHANNEL_UP) },
                        bottomIcon = Icons.Rounded.KeyboardArrowDown,
                        bottomDescription = "Channel down",
                        onBottom = { onKey(BluetoothRemoteKey.CHANNEL_DOWN) },
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                HidMediaButton(Icons.Rounded.FastRewind, "Rewind") { onKey(BluetoothRemoteKey.REWIND) }
                HidMediaButton(Icons.Rounded.PlayArrow, "Play or pause") { onKey(BluetoothRemoteKey.PLAY_PAUSE) }
                HidMediaButton(Icons.Rounded.FastForward, "Fast forward") { onKey(BluetoothRemoteKey.FAST_FORWARD) }
                HidMediaButton(Icons.Rounded.VolumeOff, "Mute") { onKey(BluetoothRemoteKey.MUTE) }
                HidMediaButton(Icons.Rounded.SkipPrevious, "Previous") { onKey(BluetoothRemoteKey.PREVIOUS) }
                HidMediaButton(Icons.Rounded.SkipNext, "Next") { onKey(BluetoothRemoteKey.NEXT) }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = "Standard Bluetooth HID keys. Works with TVs, consoles and computers that accept Bluetooth keyboards or remotes.",
                style = MaterialTheme.typography.bodySmall,
                color = PrColors.TextMuted,
            )
        }
    }
}

@Composable
private fun BluetoothModeSwitcher(
    selected: Int,
    onSelect: (Int) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(PrColors.SurfaceRaised.copy(alpha = 0.75f))
            .border(1.dp, PrColors.Border, RoundedCornerShape(18.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        BluetoothModeTab(
            icon = Icons.Rounded.SettingsRemote,
            label = "Remote",
            selected = selected == BLUETOOTH_MODE_REMOTE,
            onClick = { onSelect(BLUETOOTH_MODE_REMOTE) },
            modifier = Modifier.weight(1f),
        )
        BluetoothModeTab(
            icon = Icons.Rounded.Mouse,
            label = "Touchpad",
            selected = selected == BLUETOOTH_MODE_TOUCHPAD,
            onClick = { onSelect(BLUETOOTH_MODE_TOUCHPAD) },
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun BluetoothModeTab(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) PrColors.Cyan else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) PrColors.OnAccent else PrColors.TextSecondary,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = if (selected) PrColors.OnAccent else PrColors.TextSecondary,
        )
    }
}

@Composable
private fun BluetoothTouchpadControls(
    onMove: (Int, Int) -> Unit,
    onClick: (BluetoothMouseButton) -> Unit,
    onScroll: (Int) -> Unit,
) {
    GlowCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        borderColor = PrColors.Cyan.copy(alpha = 0.25f),
        contentPadding = PaddingValues(16.dp),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Bluetooth Touchpad mode",
                    style = MaterialTheme.typography.titleLarge,
                    color = PrColors.TextPrimary,
                    modifier = Modifier.weight(1f),
                )
                Pill(text = "HID mouse", color = PrColors.Cyan, background = PrColors.CyanSoft)
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Drag to move. Tap to left-click. Two-finger tap for right-click, two-finger drag to scroll.",
                style = MaterialTheme.typography.bodySmall,
                color = PrColors.TextSecondary,
            )
            Spacer(Modifier.height(14.dp))
            BluetoothTouchpadSurface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(260.dp),
                onMove = onMove,
                onClick = onClick,
                onScroll = onScroll,
            )
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SecondaryButton(
                    text = "Left",
                    onClick = { onClick(BluetoothMouseButton.LEFT) },
                    modifier = Modifier.weight(1f),
                )
                SecondaryButton(
                    text = "Middle",
                    onClick = { onClick(BluetoothMouseButton.MIDDLE) },
                    modifier = Modifier.weight(1f),
                )
                SecondaryButton(
                    text = "Right",
                    onClick = { onClick(BluetoothMouseButton.RIGHT) },
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Uses standard Bluetooth HID mouse reports, so it works with computers, Android TV boxes, consoles and tablets that accept a Bluetooth mouse.",
                style = MaterialTheme.typography.bodySmall,
                color = PrColors.TextMuted,
            )
        }
    }
}

@Composable
private fun BluetoothTouchpadSurface(
    modifier: Modifier,
    onMove: (Int, Int) -> Unit,
    onClick: (BluetoothMouseButton) -> Unit,
    onScroll: (Int) -> Unit,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .background(Brush.verticalGradient(listOf(PrColors.PadStart, PrColors.PadEnd)))
            .border(1.dp, PrColors.BorderStrong, RoundedCornerShape(24.dp))
            .bluetoothTouchpadInput(
                onMove = onMove,
                onLeftClick = { onClick(BluetoothMouseButton.LEFT) },
                onRightClick = { onClick(BluetoothMouseButton.RIGHT) },
                onScroll = onScroll,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = Icons.Rounded.TouchApp,
                contentDescription = null,
                tint = PrColors.Cyan,
                modifier = Modifier.size(42.dp),
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Touchpad",
                style = MaterialTheme.typography.titleMedium,
                color = PrColors.TextPrimary,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Drag to move / tap to click",
                style = MaterialTheme.typography.labelSmall,
                color = PrColors.TextMuted,
            )
        }
    }
}

private fun Modifier.bluetoothTouchpadInput(
    onMove: (Int, Int) -> Unit,
    onLeftClick: () -> Unit,
    onRightClick: () -> Unit,
    onScroll: (Int) -> Unit,
): Modifier = pointerInput(Unit) {
    val touchSlop = viewConfiguration.touchSlop
    val hidUnitsPerPixel = HID_UNITS_PER_DP / density
    val scrollStep = SCROLL_STEP_DP * density
    awaitEachGesture {
        val firstDown = awaitFirstDown(requireUnconsumed = false)
        firstDown.consume()
        var lastSingle = firstDown.position
        var maxPointers = 1
        var singleMoved = false
        var scrolled = false
        var multiTouch = false
        var lastCentroid: Offset? = null
        var scrollAccumulator = 0f
        var moveAccumulatorX = 0f
        var moveAccumulatorY = 0f

        while (true) {
            val event = awaitPointerEvent()
            val pressed = event.changes.filter { it.pressed }
            if (pressed.isEmpty()) {
                event.changes.forEach { it.consume() }
                break
            }

            maxPointers = maxOf(maxPointers, pressed.size)
            if (pressed.size >= 2) {
                multiTouch = true
                var centroid = Offset.Zero
                pressed.forEach { centroid += it.position }
                centroid /= pressed.size.toFloat()
                val previous = lastCentroid
                if (previous != null) {
                    scrollAccumulator += centroid.y - previous.y
                    val ticks = (scrollAccumulator / scrollStep).toInt()
                    if (ticks != 0) {
                        scrollAccumulator -= ticks * scrollStep
                        scrolled = true
                        onScroll(ticks)
                    }
                }
                lastCentroid = centroid
            } else if (!multiTouch) {
                val change = pressed.first()
                val dx = change.position.x - lastSingle.x
                val dy = change.position.y - lastSingle.y
                if (!singleMoved) {
                    val total = change.position - firstDown.position
                    if (abs(total.x) > touchSlop || abs(total.y) > touchSlop) {
                        singleMoved = true
                    }
                }
                if (singleMoved) {
                    moveAccumulatorX += dx * hidUnitsPerPixel
                    moveAccumulatorY += dy * hidUnitsPerPixel
                    val hidX = moveAccumulatorX.toInt()
                    val hidY = moveAccumulatorY.toInt()
                    moveAccumulatorX -= hidX
                    moveAccumulatorY -= hidY
                    if (hidX != 0 || hidY != 0) onMove(hidX, hidY)
                }
                lastSingle = change.position
            }
            event.changes.forEach { it.consume() }
        }

        if (!singleMoved && !scrolled) {
            if (maxPointers >= 2) {
                onRightClick()
            } else {
                onLeftClick()
            }
        }
    }
}

@Composable
private fun HidLabeledKey(
    icon: ImageVector,
    label: String,
    tint: Color = PrColors.TextPrimary,
    onClick: () -> Unit,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        CircleIconButton(
            icon = icon,
            contentDescription = label,
            onClick = onClick,
            tint = tint,
            size = 48.dp,
            iconSize = 22.dp,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = PrColors.TextMuted,
        )
    }
}

@Composable
private fun HidDPad(
    size: Dp,
    onKey: (BluetoothRemoteKey) -> Unit,
) {
    val dirSize = size * 0.28f
    val edge = size * 0.03f
    val iconSize = dirSize * 0.62f
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(Brush.radialGradient(listOf(PrColors.DpadStart, PrColors.DpadEnd)))
            .border(1.dp, PrColors.BorderStrong, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        HidDpadArrow(Icons.Rounded.KeyboardArrowUp, "Up", iconSize,
            Modifier.align(Alignment.TopCenter).padding(top = edge).size(dirSize)) { onKey(BluetoothRemoteKey.UP) }
        HidDpadArrow(Icons.Rounded.KeyboardArrowDown, "Down", iconSize,
            Modifier.align(Alignment.BottomCenter).padding(bottom = edge).size(dirSize)) { onKey(BluetoothRemoteKey.DOWN) }
        HidDpadArrow(Icons.Rounded.KeyboardArrowLeft, "Left", iconSize,
            Modifier.align(Alignment.CenterStart).padding(start = edge).size(dirSize)) { onKey(BluetoothRemoteKey.LEFT) }
        HidDpadArrow(Icons.Rounded.KeyboardArrowRight, "Right", iconSize,
            Modifier.align(Alignment.CenterEnd).padding(end = edge).size(dirSize)) { onKey(BluetoothRemoteKey.RIGHT) }
        Box(
            modifier = Modifier
                .size(size * 0.37f)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(PrColors.Cyan, PrColors.CyanDeep)))
                .clickable(role = androidx.compose.ui.semantics.Role.Button) { onKey(BluetoothRemoteKey.OK) },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "OK",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = PrColors.OnAccent,
            )
        }
    }
}

@Composable
private fun HidDpadArrow(
    icon: ImageVector,
    description: String,
    iconSize: Dp,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .clip(CircleShape)
            .clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = description, tint = PrColors.TextPrimary, modifier = Modifier.size(iconSize))
    }
}

@Composable
private fun HidRocker(
    label: String,
    topIcon: ImageVector,
    topDescription: String,
    onTop: () -> Unit,
    bottomIcon: ImageVector,
    bottomDescription: String,
    onBottom: () -> Unit,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        CircleIconButton(
            icon = topIcon,
            contentDescription = topDescription,
            onClick = onTop,
            size = 44.dp,
            iconSize = 20.dp,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = PrColors.TextMuted,
            letterSpacing = 1.sp,
            modifier = Modifier.padding(vertical = 6.dp),
        )
        CircleIconButton(
            icon = bottomIcon,
            contentDescription = bottomDescription,
            onClick = onBottom,
            size = 44.dp,
            iconSize = 20.dp,
        )
    }
}

@Composable
private fun HidMediaButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
) {
    CircleIconButton(
        icon = icon,
        contentDescription = description,
        onClick = onClick,
        size = 40.dp,
        iconSize = 19.dp,
    )
}

@Composable
private fun BluetoothHelpCard(state: BluetoothRemoteState) {
    GlowCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(18.dp),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "How Bluetooth remote works",
                style = MaterialTheme.typography.titleMedium,
                color = PrColors.TextPrimary,
            )
            Spacer(Modifier.height(8.dp))
            if (state.stage == BluetoothRemoteStage.CONNECTED) {
                Text(
                    text = "The TV or computer now sees this phone as a Bluetooth HID keyboard, media remote and mouse. Use Remote for keys and Touchpad for pointer control. The connection stays up until you tap Stop remote, Bluetooth turns off, or PowerRemote closes.",
                    style = MaterialTheme.typography.bodySmall,
                    color = PrColors.TextSecondary,
                )
            } else {
                Text(
                    text = "1  Start Bluetooth remote.\n2  Make this phone discoverable.\n3  Pair it from the TV/PC's Bluetooth settings.\n4  Choose Remote or Touchpad mode and control the connected device.",
                    style = MaterialTheme.typography.bodySmall,
                    color = PrColors.TextSecondary,
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = "This uses standard Bluetooth HID reports, so nothing needs to be installed on the TV or computer. Some TVs only accept their own brand's Bluetooth remote; use Android TV over Wi-Fi or IR for those.",
                style = MaterialTheme.typography.bodySmall,
                color = PrColors.TextMuted,
            )
        }
    }
}
