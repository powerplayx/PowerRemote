package com.powerremote.app.ui

import android.bluetooth.BluetoothAdapter
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BluetoothDisabled
import androidx.compose.material.icons.rounded.BluetoothSearching
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.core.content.ContextCompat
import com.powerremote.app.bt.BleAnalyzerController
import com.powerremote.app.bt.BleDevice
import com.powerremote.app.bt.BleScanState
import com.powerremote.app.bt.BluetoothAccess
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun BleAnalyzerScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val activity = context as? ComponentActivity
    val controller = remember { BleAnalyzerController(context.applicationContext) }
    val state by controller.state.collectAsState()
    var expandedAddress by rememberSaveable { mutableStateOf<String?>(null) }
    var supported by remember { mutableStateOf(BluetoothAccess.hasBluetoothLe(context)) }
    var hasPermission by remember { mutableStateOf(BluetoothAccess.hasBleScanPermissions(context)) }
    var bluetoothOn by remember { mutableStateOf(BluetoothAccess.isBluetoothEnabled(context)) }
    var locationReady by remember { mutableStateOf(BluetoothAccess.isLocationReadyForBleScan(context)) }

    fun refreshReadiness() {
        supported = BluetoothAccess.hasBluetoothLe(context)
        hasPermission = BluetoothAccess.hasBleScanPermissions(context)
        bluetoothOn = BluetoothAccess.isBluetoothEnabled(context)
        locationReady = BluetoothAccess.isLocationReadyForBleScan(context)
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        refreshReadiness()
    }
    val enableLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) {
        refreshReadiness()
    }
    val locationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) {
        refreshReadiness()
    }

    DisposableEffect(activity, controller) {
        val lifecycle = activity?.lifecycle
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> refreshReadiness()
                Lifecycle.Event.ON_STOP -> controller.stopScan()
                else -> Unit
            }
        }
        lifecycle?.addObserver(observer)
        onDispose {
            lifecycle?.removeObserver(observer)
            controller.close()
        }
    }

    DisposableEffect(context, controller) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                refreshReadiness()
                if (!BluetoothAccess.isBluetoothEnabled(context ?: return)) {
                    controller.stopScan()
                }
            }
        }
        runCatching {
            ContextCompat.registerReceiver(
                context,
                receiver,
                IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED),
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
        }
        onDispose {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }

    LaunchedEffect(supported, hasPermission, bluetoothOn, locationReady) {
        if (!supported || !hasPermission || !bluetoothOn || !locationReady) {
            controller.stopScan()
        }
    }

    val openAppSettings: () -> Unit = {
        runCatching {
            context.startActivity(
                Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:${context.packageName}"),
                ),
            )
        }
    }
    val openLocationSettings: () -> Unit = {
        runCatching { context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)) }
    }
    val permissionLabel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        "Allow nearby devices"
    } else {
        "Allow location access"
    }
    val permissionExplanation = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        "Android 12 and newer show this as Nearby devices. PowerRemote uses it only to scan BLE advertisements and read their advertised details."
    } else {
        "Android 11 and older require Location access to return BLE scan results. PowerRemote does not use your location."
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        item {
            ScreenHeader(
                title = "BLE analyzer",
                subtitle = "Nearby Bluetooth Low Energy advertisements",
                onBack = onBack,
            )
        }

        if (!supported) {
            item {
                InfoBanner(
                    text = "Bluetooth Low Energy is not available on this phone.",
                    icon = Icons.Rounded.BluetoothDisabled,
                )
            }
        } else if (!hasPermission) {
            item {
                AnalyzerActionCard(
                    icon = Icons.Rounded.BluetoothSearching,
                    title = "Bluetooth LE permission",
                    description = permissionExplanation,
                    primaryLabel = permissionLabel,
                    onPrimary = { permissionLauncher.launch(BluetoothAccess.bleScanPermissions()) },
                    secondaryLabel = "App settings",
                    onSecondary = openAppSettings,
                )
            }
        } else if (!bluetoothOn) {
            item {
                AnalyzerActionCard(
                    icon = Icons.Rounded.BluetoothDisabled,
                    title = "Bluetooth is off",
                    description = "Turn Bluetooth on to scan for nearby BLE advertisements.",
                    primaryLabel = "Turn on Bluetooth",
                    onPrimary = {
                        enableLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
                    },
                )
            }
        } else if (!locationReady) {
            item {
                AnalyzerActionCard(
                    icon = Icons.Rounded.BluetoothSearching,
                    title = "Location services are off",
                    description = "Android 11 and older need location services switched on to return BLE scan results. PowerRemote does not use your location.",
                    primaryLabel = "Open location settings",
                    onPrimary = openLocationSettings,
                )
            }
        } else {
            item {
                ScanControlCard(
                    state = state,
                    onToggleScan = {
                        if (state.scanning) controller.stopScan() else controller.startScan()
                    },
                    onClear = {
                        controller.clear()
                        expandedAddress = null
                    },
                )
            }
            state.error?.let { error ->
                item {
                    ErrorBanner(
                        text = error,
                        actionLabel = "Retry",
                        onAction = { controller.startScan() },
                    )
                }
            }
            if (state.devices.isEmpty()) {
                item {
                    EmptyScanCard(scanning = state.scanning)
                }
            } else {
                item {
                    SectionHeader(
                        title = "Nearby devices",
                        subtitle = "${deviceCountText(state.devices.size)} · sorted by signal strength",
                    )
                }
                items(state.devices) { device ->
                    BleDeviceCard(
                        device = device,
                        expanded = expandedAddress == device.address,
                        onToggle = {
                            expandedAddress = if (expandedAddress == device.address) null else device.address
                        },
                    )
                }
            }
        }

        item {
            InfoBanner(
                text = "RSSI is the signal strength of the most recent advertisement. It changes with distance, orientation and obstacles.",
                color = PrColors.Cyan,
                background = PrColors.CyanSoft.copy(alpha = 0.55f),
            )
        }
    }
}

@Composable
private fun AnalyzerActionCard(
    icon: ImageVector,
    title: String,
    description: String,
    primaryLabel: String,
    onPrimary: () -> Unit,
    secondaryLabel: String? = null,
    onSecondary: (() -> Unit)? = null,
) {
    GlowCard {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(PrColors.CyanSoft.copy(alpha = 0.6f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = PrColors.Cyan,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = PrColors.TextPrimary,
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = description,
                        style = MaterialTheme.typography.bodySmall,
                        color = PrColors.TextSecondary,
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            PrimaryButton(
                text = primaryLabel,
                onClick = onPrimary,
                modifier = Modifier.fillMaxWidth(),
            )
            if (secondaryLabel != null && onSecondary != null) {
                Spacer(Modifier.height(8.dp))
                SecondaryButton(
                    text = secondaryLabel,
                    onClick = onSecondary,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun ScanControlCard(
    state: BleScanState,
    onToggleScan: () -> Unit,
    onClear: () -> Unit,
) {
    GlowCard {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                StatusDot(
                    color = if (state.scanning) PrColors.Cyan else PrColors.TextMuted,
                    pulsing = state.scanning,
                )
                Spacer(Modifier.width(9.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (state.scanning) "Scanning" else "Scan stopped",
                        style = MaterialTheme.typography.titleMedium,
                        color = PrColors.TextPrimary,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = if (state.scanning) {
                            "Listening for BLE advertisements."
                        } else {
                            "Start a scan to list nearby BLE devices."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = PrColors.TextSecondary,
                    )
                }
                Pill(
                    text = deviceCountText(state.devices.size),
                    color = if (state.scanning) PrColors.Cyan else PrColors.TextSecondary,
                )
            }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PrimaryButton(
                    text = if (state.scanning) "Stop scan" else "Start scan",
                    onClick = onToggleScan,
                    modifier = Modifier.weight(1f),
                )
                SecondaryButton(
                    text = "Clear",
                    onClick = onClear,
                    enabled = state.devices.isNotEmpty(),
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Scanning stops when you leave this screen or the app is not visible.",
                style = MaterialTheme.typography.bodySmall,
                color = PrColors.TextMuted,
            )
        }
    }
}

@Composable
private fun EmptyScanCard(scanning: Boolean) {
    GlowCard {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                imageVector = Icons.Rounded.BluetoothSearching,
                contentDescription = null,
                tint = PrColors.TextMuted,
                modifier = Modifier.size(34.dp),
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = if (scanning) "No BLE advertisements yet" else "Ready to scan",
                style = MaterialTheme.typography.titleMedium,
                color = PrColors.TextPrimary,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (scanning) {
                    "Keep the screen open and move closer to a BLE device."
                } else {
                    "Tap Start scan to discover nearby BLE devices."
                },
                style = MaterialTheme.typography.bodySmall,
                color = PrColors.TextSecondary,
            )
        }
    }
}

@Composable
private fun BleDeviceCard(
    device: BleDevice,
    expanded: Boolean,
    onToggle: () -> Unit,
) {
    val signalColor = when {
        device.rssi >= -60 -> PrColors.Cyan
        device.rssi >= -80 -> PrColors.Amber
        else -> PrColors.Red
    }
    GlowCard(
        modifier = Modifier.fillMaxWidth(),
        borderColor = if (expanded) PrColors.Cyan.copy(alpha = 0.35f) else PrColors.Border,
        onClick = onToggle,
        contentPadding = PaddingValues(16.dp),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                RssiBars(rssi = device.rssi)
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = device.name ?: "Unnamed device",
                        style = MaterialTheme.typography.titleMedium,
                        color = PrColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = device.address,
                        style = MaterialTheme.typography.bodySmall,
                        color = PrColors.TextMuted,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(8.dp))
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "${device.rssi} dBm",
                        style = MaterialTheme.typography.labelLarge,
                        color = signalColor,
                    )
                    Text(
                        text = if (device.seenCount == 1) "1 packet" else "${device.seenCount} packets",
                        style = MaterialTheme.typography.bodySmall,
                        color = PrColors.TextMuted,
                    )
                }
                Spacer(Modifier.width(4.dp))
                Icon(
                    imageVector = if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                    contentDescription = if (expanded) "Hide details" else "Show details",
                    tint = PrColors.TextMuted,
                    modifier = Modifier.size(22.dp),
                )
            }
            if (expanded) {
                Spacer(Modifier.height(14.dp))
                DetailLine(
                    label = "Connectable",
                    value = when (device.connectable) {
                        true -> "Yes"
                        false -> "No"
                        null -> "Unknown"
                    },
                )
                DetailLine(
                    label = "TX power",
                    value = device.txPower?.let { "$it dBm" } ?: "Not advertised",
                )
                DetailLine(label = "First seen", value = formatClock(device.firstSeenAt))
                DetailLine(label = "Last seen", value = formatClock(device.lastSeenAt))
                Spacer(Modifier.height(10.dp))
                DetailSection(
                    title = "Service UUIDs",
                    entries = device.serviceUuids,
                    emptyText = "No service UUIDs advertised.",
                )
                Spacer(Modifier.height(10.dp))
                DetailSection(
                    title = "Manufacturer data",
                    entries = device.manufacturerData.map {
                        "${companyIdText(it.companyId)}  ${it.dataHex}".trimEnd()
                    },
                    emptyText = "No manufacturer-specific data advertised.",
                )
                Spacer(Modifier.height(10.dp))
                DetailSection(
                    title = "Service data",
                    entries = device.serviceData.map { "${it.uuid}  ${it.dataHex}".trimEnd() },
                    emptyText = "No service data advertised.",
                )
                Spacer(Modifier.height(10.dp))
                DetailSection(
                    title = "AD structures",
                    entries = device.adStructures.map {
                        String.format(
                            Locale.US,
                            "0x%02X %s  %s",
                            it.type,
                            it.name,
                            it.dataHex,
                        ).trimEnd()
                    },
                    emptyText = "No AD structures parsed.",
                )
                if (device.rawHex.isNotBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Raw advertisement",
                        style = MaterialTheme.typography.labelLarge,
                        color = PrColors.TextSecondary,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = device.rawHex,
                        style = MaterialTheme.typography.bodySmall,
                        color = PrColors.TextMuted,
                        fontFamily = FontFamily.Monospace,
                    )
                }
            }
        }
    }
}

@Composable
private fun RssiBars(
    rssi: Int,
    modifier: Modifier = Modifier,
) {
    val level = when {
        rssi >= -50 -> 5
        rssi >= -60 -> 4
        rssi >= -70 -> 3
        rssi >= -80 -> 2
        else -> 1
    }
    val color = when {
        level >= 4 -> PrColors.Cyan
        level >= 2 -> PrColors.Amber
        else -> PrColors.Red
    }
    Row(
        modifier = modifier.height(20.dp),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        for (index in 0 until 5) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height((6 + index * 3).dp)
                    .clip(RoundedCornerShape(1.dp))
                    .background(if (index < level) color else PrColors.Border),
            )
        }
    }
}

@Composable
private fun DetailLine(
    label: String,
    value: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = PrColors.TextMuted,
            modifier = Modifier.width(96.dp),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = PrColors.TextPrimary,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun DetailSection(
    title: String,
    entries: List<String>,
    emptyText: String,
) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        color = PrColors.TextSecondary,
    )
    Spacer(Modifier.height(3.dp))
    if (entries.isEmpty()) {
        Text(
            text = emptyText,
            style = MaterialTheme.typography.bodySmall,
            color = PrColors.TextMuted,
        )
    } else {
        entries.forEach { entry ->
            Text(
                text = entry,
                style = MaterialTheme.typography.bodySmall,
                color = PrColors.TextPrimary,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier.padding(vertical = 1.dp),
            )
        }
    }
}

private fun deviceCountText(count: Int): String =
    if (count == 1) "1 device" else "$count devices"

private fun companyIdText(companyId: Int): String =
    String.format(Locale.US, "0x%04X", companyId)

private fun formatClock(millis: Long): String =
    SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(millis))
