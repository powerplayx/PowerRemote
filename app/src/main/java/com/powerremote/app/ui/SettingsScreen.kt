package com.powerremote.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SettingsRemote
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.powerremote.app.BuildConfig
import com.powerremote.app.data.AppTheme
import com.powerremote.app.bt.BluetoothRemoteStage

@Composable
fun SettingsScreen(
    ui: UiState,
    viewModel: AppViewModel,
    onRequestLocalNetwork: () -> Unit,
) {
    var bridgeUrl by rememberSaveable { mutableStateOf(ui.app.bridgeUrl) }
    var preferBridge by rememberSaveable { mutableStateOf(ui.app.preferBridge) }
    LaunchedEffect(ui.app.bridgeUrl) {
        if (ui.app.bridgeUrl.isNotBlank()) bridgeUrl = ui.app.bridgeUrl
    }
    LaunchedEffect(ui.app.preferBridge) {
        preferBridge = ui.app.preferBridge
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            ScreenHeader(
                title = "Settings",
                subtitle = "Hardware, bridge and privacy",
                onBack = viewModel::back,
            )
        }
        item {
            AppearancePicker(
                selected = ui.app.theme,
                onSelect = viewModel::setTheme,
            )
        }
        item {
            SectionHeader(title = "On this phone", subtitle = "What PowerRemote has to work with")
        }
        item {
            GlowCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HardwareRow(
                        icon = Icons.Rounded.SettingsRemote,
                        title = "Built-in IR emitter",
                        subtitle = if (ui.emitterAvailable) {
                            "Ready. Point the top edge of the phone at the device."
                        } else {
                            "Not detected on this phone. Use a Wi-Fi IR bridge for real sends."
                        },
                        statusText = if (ui.emitterAvailable) "Available" else "Not detected",
                        statusColor = if (ui.emitterAvailable) PrColors.Green else PrColors.Amber,
                    )
                    Spacer(Modifier.height(12.dp))
                    val bluetooth = ui.bluetooth
                    HardwareRow(
                        icon = Icons.Rounded.Bluetooth,
                        title = "Bluetooth remote",
                        subtitle = when (bluetooth.stage) {
                            BluetoothRemoteStage.CHECKING -> "Checking Bluetooth HID support…"
                            BluetoothRemoteStage.UNSUPPORTED -> bluetooth.message.ifBlank { "Needs Android 9 or newer." }
                            BluetoothRemoteStage.PERMISSION_REQUIRED -> "Open the Bluetooth tab and allow Nearby devices."
                            BluetoothRemoteStage.BLUETOOTH_OFF -> "Turn on Bluetooth in the Bluetooth tab."
                            BluetoothRemoteStage.IDLE -> "Ready to act as a Bluetooth HID remote."
                            BluetoothRemoteStage.STARTING -> "Registering the Bluetooth HID profile…"
                            BluetoothRemoteStage.WAITING_FOR_HOST -> "Waiting for a TV or computer to pair."
                            BluetoothRemoteStage.CONNECTED -> "Connected to ${bluetooth.hostName.ifBlank { "Bluetooth host" }}."
                            BluetoothRemoteStage.ERROR -> bluetooth.message.ifBlank { "Bluetooth HID couldn't start." }
                        },
                        statusText = when (bluetooth.stage) {
                            BluetoothRemoteStage.CHECKING -> "Checking"
                            BluetoothRemoteStage.UNSUPPORTED -> "Unsupported"
                            BluetoothRemoteStage.PERMISSION_REQUIRED -> "Needs permission"
                            BluetoothRemoteStage.BLUETOOTH_OFF -> "Bluetooth off"
                            BluetoothRemoteStage.IDLE -> "Ready"
                            BluetoothRemoteStage.STARTING -> "Starting"
                            BluetoothRemoteStage.WAITING_FOR_HOST -> "Waiting"
                            BluetoothRemoteStage.CONNECTED -> "Connected"
                            BluetoothRemoteStage.ERROR -> "Unavailable"
                        },
                        statusColor = when (bluetooth.stage) {
                            BluetoothRemoteStage.CONNECTED, BluetoothRemoteStage.IDLE -> PrColors.Green
                            BluetoothRemoteStage.UNSUPPORTED -> PrColors.TextMuted
                            BluetoothRemoteStage.ERROR -> PrColors.Red
                            else -> PrColors.Amber
                        },
                    )
                    Spacer(Modifier.height(12.dp))
                    BridgeStatusRow(bridge = ui.bridge, bridgeUrl = ui.app.bridgeUrl)
                    if (ui.localNetworkRequired) {
                        Spacer(Modifier.height(12.dp))
                        HardwareRow(
                            icon = Icons.Rounded.WifiTethering,
                            title = "Local network access",
                            subtitle = if (ui.localNetworkGranted) {
                                "Allowed. Discovery and pairing can reach devices on your Wi-Fi."
                            } else {
                                "Needed to discover and pair Android TVs on your Wi-Fi."
                            },
                            statusText = if (ui.localNetworkGranted) "Allowed" else "Not allowed",
                            statusColor = if (ui.localNetworkGranted) PrColors.Green else PrColors.Amber,
                            actionLabel = if (ui.localNetworkGranted) null else "Allow",
                            onAction = onRequestLocalNetwork,
                        )
                    }
                }
            }
        }
        item {
            SectionHeader(
                title = "Wi-Fi IR bridge",
                subtitle = "Send infrared through an ESP32 or IR receiver on your network",
            )
        }
        item {
            GlowCard(
                modifier = Modifier.fillMaxWidth(),
                borderColor = PrColors.Cyan.copy(alpha = 0.24f),
                contentPadding = PaddingValues(18.dp),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = bridgeUrl,
                        onValueChange = { bridgeUrl = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("Bridge address") },
                        placeholder = { Text("192.168.1.50:8080") },
                        shape = RoundedCornerShape(16.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Enter an IP address or URL. Cleartext HTTP is used only for this local bridge.",
                        style = MaterialTheme.typography.bodySmall,
                        color = PrColors.TextMuted,
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Prefer the bridge", style = MaterialTheme.typography.titleMedium, color = PrColors.TextPrimary)
                            Text(
                                "Send every IR signal through the bridge even if this phone has an emitter.",
                                style = MaterialTheme.typography.bodySmall,
                                color = PrColors.TextMuted,
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Switch(
                            checked = preferBridge,
                            onCheckedChange = { preferBridge = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = PrColors.OnAccent,
                                checkedTrackColor = PrColors.Cyan,
                                uncheckedThumbColor = PrColors.TextMuted,
                                uncheckedTrackColor = PrColors.SurfaceRaised,
                                uncheckedBorderColor = PrColors.BorderStrong,
                            ),
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        PrimaryButton(
                            text = "Save & test",
                            onClick = { viewModel.saveBridgeSettings(bridgeUrl, preferBridge) },
                            icon = Icons.Rounded.Refresh,
                            modifier = Modifier.weight(1f),
                        )
                        if (ui.app.bridgeUrl.isNotBlank()) {
                            SecondaryButton(
                                text = "Remove",
                                onClick = {
                                    bridgeUrl = ""
                                    preferBridge = false
                                    viewModel.saveBridgeSettings("", false)
                                },
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    when (val bridge = ui.bridge) {
                        BridgeUi.NotConfigured -> BridgeHint(
                            "Bridge API: GET /ir/status · POST /ir/transmit · GET /ir/learn?timeout=15. Firmware and wiring notes are in firmware/ir-bridge.",
                            PrColors.TextMuted,
                        )
                        BridgeUi.Checking -> BridgeHint("Contacting the bridge…", PrColors.Amber)
                        is BridgeUi.Online -> {
                            val flags = buildList {
                                if (bridge.info.emitter) add("emitter")
                                if (bridge.info.learner) add("learner")
                            }.joinToString(" + ").ifBlank { "status only" }
                            BridgeHint("Bridge is online · $flags", PrColors.Green)
                        }
                        is BridgeUi.Offline -> BridgeHint(bridge.message, PrColors.Red)
                    }
                }
            }
        }
        item {
            SectionHeader(title = "Android TV", subtitle = "Wi-Fi remote essentials")
        }
        item {
            GlowCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
                Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    InfoLine(
                        icon = Icons.Rounded.Tv,
                        text = "Pair from the Android TV tab. The TV shows a 6-character code; enter it in PowerRemote to finish.",
                    )
                    InfoLine(
                        icon = Icons.Rounded.WifiTethering,
                        text = "The phone and TV must be on the same Wi-Fi. For the remote to work, Android TV Remote Service must be enabled on the TV.",
                    )
                    InfoLine(
                        icon = Icons.Rounded.Info,
                        text = "Remote sessions are direct TLS connections on the local network. PowerRemote never routes TV input through a cloud.",
                    )
                }
            }
        }
        item {
            SectionHeader(title = "Privacy & storage", subtitle = "Private by default")
        }
        item {
            GlowCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
                Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    InfoLine(
                        icon = Icons.Rounded.Lock,
                        text = "No account and no telemetry. Paired TVs, the client key, IR remotes and learned signals live in this app's private storage.",
                    )
                    InfoLine(
                        icon = Icons.Rounded.SettingsRemote,
                        text = "${ui.app.tvs.size} paired TV(s) · ${ui.app.remotes.size} IR remote(s) · ${ui.app.learnedButtonCount} learned signal(s) stored on this phone.",
                    )
                }
            }
        }
        item {
            SectionHeader(title = "About", subtitle = "PowerRemote ${BuildConfig.VERSION_NAME}")
        }
        item {
            GlowCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
                Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "PowerRemote",
                        style = MaterialTheme.typography.titleLarge,
                        color = PrColors.TextPrimary,
                    )
                    Text(
                        text = "One dark, focused hub for Android TV over Wi-Fi and universal infrared. Built with Kotlin, Jetpack Compose and Material 3.",
                        style = MaterialTheme.typography.bodySmall,
                        color = PrColors.TextSecondary,
                    )
                    Text(
                        text = "Android TV Remote v2 protocol is a community reverse-engineered specification. Air-conditioner raw-state captures come from the Flipper Zero universal AC asset (GPL-3.0); protocol tables for Samsung, LG and Sony TVs follow widely published IR codes.",
                        style = MaterialTheme.typography.labelSmall,
                        color = PrColors.TextMuted,
                    )
                    Text(
                        text = "Version ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                        style = MaterialTheme.typography.labelSmall,
                        color = PrColors.TextMuted,
                    )
                }
            }
        }
    }
}

@Composable
private fun AppearancePicker(
    selected: AppTheme,
    onSelect: (AppTheme) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        SectionHeader(
            title = "Appearance",
            subtitle = "Blue or Dark — both stay easy on the eyes in low light",
        )
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            AppTheme.entries.forEach { theme ->
                ThemeOptionCard(
                    theme = theme,
                    selected = selected == theme,
                    onClick = { onSelect(theme) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun ThemeOptionCard(
    theme: AppTheme,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val preview = paletteFor(theme)
    GlowCard(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        borderColor = if (selected) PrColors.Cyan.copy(alpha = 0.7f) else PrColors.Border,
        brush = Brush.verticalGradient(
            listOf(
                if (selected) PrColors.CyanSoft.copy(alpha = 0.55f) else PrColors.SurfaceAlt,
                PrColors.Surface,
            ),
        ),
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    ThemeSwatch(preview.ink)
                    ThemeSwatch(preview.cyan)
                    ThemeSwatch(preview.violet)
                }
                Spacer(Modifier.weight(1f))
                if (selected) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "Selected",
                        tint = PrColors.Cyan,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Spacer(Modifier.height(9.dp))
            Text(
                text = theme.label,
                style = MaterialTheme.typography.titleMedium,
                color = PrColors.TextPrimary,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = theme.description,
                style = MaterialTheme.typography.bodySmall,
                color = PrColors.TextSecondary,
            )
        }
    }
}

@Composable
private fun ThemeSwatch(color: Color) {
    Box(
        modifier = Modifier
            .size(17.dp)
            .clip(CircleShape)
            .background(color),
    )
}

@Composable
private fun HardwareRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    statusText: String,
    statusColor: Color,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Row(verticalAlignment = Alignment.Top) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(statusColor.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = statusColor, modifier = Modifier.size(19.dp))
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = PrColors.TextPrimary, modifier = Modifier.weight(1f))
                if (actionLabel != null && onAction != null) {
                    TextButton(onClick = onAction, contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)) {
                        Text(actionLabel, color = statusColor, style = MaterialTheme.typography.labelLarge)
                    }
                } else {
                    Pill(text = statusText, color = statusColor, background = statusColor.copy(alpha = 0.12f))
                }
            }
            Spacer(Modifier.height(2.dp))
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = PrColors.TextMuted)
        }
    }
}

@Composable
private fun BridgeStatusRow(bridge: BridgeUi, bridgeUrl: String) {
    val (title, subtitle, status, color) = when (bridge) {
        BridgeUi.NotConfigured -> Quad(
            "Wi-Fi IR bridge",
            "Not configured. Add one below to send IR without a phone emitter.",
            "Not set",
            PrColors.TextMuted,
        )
        BridgeUi.Checking -> Quad(
            "Wi-Fi IR bridge",
            "Checking ${bridgeUrl.ifBlank { "the bridge" }}…",
            "Checking",
            PrColors.Amber,
        )
        is BridgeUi.Online -> Quad(
            "Wi-Fi IR bridge",
            bridgeUrl,
            "Online",
            PrColors.Green,
        )
        is BridgeUi.Offline -> Quad(
            "Wi-Fi IR bridge",
            bridge.message,
            "Offline",
            PrColors.Red,
        )
    }
    HardwareRow(
        icon = Icons.Rounded.WifiTethering,
        title = title,
        subtitle = subtitle,
        statusText = status,
        statusColor = color,
    )
}

private data class Quad(val title: String, val subtitle: String, val status: String, val color: Color)

@Composable
private fun BridgeHint(text: String, color: Color) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = color,
    )
}

@Composable
private fun InfoLine(icon: ImageVector, text: String) {
    Row(verticalAlignment = Alignment.Top) {
        Icon(icon, contentDescription = null, tint = PrColors.TextMuted, modifier = Modifier.size(17.dp))
        Spacer(Modifier.width(9.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = PrColors.TextSecondary,
            modifier = Modifier.weight(1f),
        )
    }
}
