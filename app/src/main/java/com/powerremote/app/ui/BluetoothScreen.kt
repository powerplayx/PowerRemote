package com.powerremote.app.ui

import android.app.Activity
import android.bluetooth.BluetoothAdapter
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.VolumeDown
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.powerremote.app.bt.BluetoothAccess
import com.powerremote.app.bt.BluetoothRemoteKey
import com.powerremote.app.bt.BluetoothRemoteStage
import com.powerremote.app.bt.BluetoothRemoteState

@Composable
fun BluetoothRemoteScreen(
    ui: UiState,
    viewModel: AppViewModel,
) {
    val context = LocalContext.current
    val bluetooth = ui.bluetooth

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
            )
        }
        if (bluetooth.stage == BluetoothRemoteStage.CONNECTED) {
            item {
                BluetoothRemoteControls(onKey = viewModel::sendBluetoothKey)
            }
        }
        item {
            BluetoothHelpCard(state = bluetooth)
        }
    }
}

@Composable
private fun BluetoothStatusCard(
    state: BluetoothRemoteState,
    primaryLabel: String,
    primaryAction: (() -> Unit)?,
    showStop: Boolean,
    onStop: () -> Unit,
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
            description = "Connected to ${state.hostName.ifBlank { "Bluetooth host" }}. Use the buttons below."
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
            if (showLocalName && state.localName.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "This phone's Bluetooth name: ${state.localName}",
                    style = MaterialTheme.typography.labelSmall,
                    color = PrColors.TextMuted,
                )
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
                    text = "The TV or computer now sees this phone as a Bluetooth HID keyboard and media remote. The connection stays up until you tap Stop remote, Bluetooth turns off, or PowerRemote closes.",
                    style = MaterialTheme.typography.bodySmall,
                    color = PrColors.TextSecondary,
                )
            } else {
                Text(
                    text = "1  Start Bluetooth remote.\n2  Make this phone discoverable.\n3  Pair it from the TV/PC's Bluetooth settings.\n4  Use the on-screen buttons.",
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
