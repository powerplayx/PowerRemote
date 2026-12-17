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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SettingsRemote
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.powerremote.app.data.DiscoveredTv
import com.powerremote.app.data.TvDevice
import com.powerremote.app.tv.TvConnectionStatus

@Composable
fun TvListScreen(
    ui: UiState,
    viewModel: AppViewModel,
    onRequestLocalNetwork: () -> Unit,
) {
    val permissionMissing = ui.localNetworkRequired && !ui.localNetworkGranted
    val discovery = ui.discovery
    var manualHost by rememberSaveable { mutableStateOf("") }
    var pendingForget by remember { mutableStateOf<TvDevice?>(null) }
    val pairedHosts = ui.app.tvs.map { it.host }.toSet()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            ScreenHeader(
                title = "Android TV",
                subtitle = "Wi-Fi remote · Android TV Remote v2",
            )
        }
        if (permissionMissing) {
            item {
                InfoBanner(
                    text = "Local network access is off. PowerRemote needs it to discover and pair with TVs.",
                    icon = Icons.Rounded.Wifi,
                    actionLabel = "Allow",
                    onAction = onRequestLocalNetwork,
                )
            }
        }
        item {
            SectionHeader(
                title = "Paired TVs",
                subtitle = if (ui.app.tvs.isEmpty()) {
                    "Nothing paired yet"
                } else {
                    "${ui.app.tvs.size} paired · tap a card to open its remote"
                },
            )
        }
        if (ui.app.tvs.isEmpty()) {
            item {
                GlowCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CategoryIcon(category = com.powerremote.app.data.DeviceCategory.TV, size = 46.dp, emphasized = true)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("No TVs paired yet", style = MaterialTheme.typography.titleMedium, color = PrColors.TextPrimary)
                            Text(
                                "Turn the TV on, connect it to this Wi-Fi, then scan below.",
                                style = MaterialTheme.typography.bodySmall,
                                color = PrColors.TextSecondary,
                            )
                        }
                    }
                }
            }
        } else {
            items(ui.app.tvs, key = { it.id }) { tv ->
                PairedTvCard(
                    tv = tv,
                    ui = ui,
                    onOpen = { viewModel.openTvRemote(tv.id) },
                    onReconnect = { viewModel.reconnectTv(tv.id) },
                    onForget = { pendingForget = tv },
                )
            }
        }
        item {
            Spacer(Modifier.height(2.dp))
            SectionHeader(
                title = "Nearby TVs",
                subtitle = if (discovery.scanned && !discovery.scanning) {
                    if (discovery.results.isEmpty()) "No TVs answered" else "${discovery.results.size} found on this network"
                } else {
                    "Scans this Wi-Fi with mDNS"
                },
                actionLabel = when {
                    discovery.scanning -> "Stop"
                    else -> "Scan"
                },
                onAction = {
                    when {
                        permissionMissing -> onRequestLocalNetwork()
                        discovery.scanning -> viewModel.cancelDiscovery()
                        else -> viewModel.discoverTvs()
                    }
                },
            )
        }
        if (discovery.scanning) {
            item { ScanningCard() }
        } else if (discovery.scanned && discovery.results.isEmpty()) {
            item {
                GlowCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Search, contentDescription = null, tint = PrColors.TextMuted, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(10.dp))
                        Text(
                            "No TVs found. Check that the TV is on and on the same Wi-Fi, allow multicast on your router, or pair with its IP address below.",
                            style = MaterialTheme.typography.bodySmall,
                            color = PrColors.TextSecondary,
                        )
                    }
                }
            }
        }
        if (!discovery.scanning && discovery.results.isNotEmpty()) {
            items(discovery.results, key = { "found_${it.host}" }) { found ->
                DiscoveredTvCard(
                    found = found,
                    alreadyPaired = found.host in pairedHosts,
                    onPair = { viewModel.startPairing(found.host, found.name) },
                )
            }
        }
        item {
            Spacer(Modifier.height(2.dp))
            ManualAddCard(
                host = manualHost,
                onHostChange = { manualHost = it },
                onPair = { viewModel.startPairing(manualHost, "Android TV") },
            )
        }
        item { HowPairingWorksCard() }
    }

    pendingForget?.let { tv ->
        AlertDialog(
            onDismissRequest = { pendingForget = null },
            containerColor = PrColors.SurfaceAlt,
            titleContentColor = PrColors.TextPrimary,
            textContentColor = PrColors.TextSecondary,
            shape = RoundedCornerShape(24.dp),
            title = { Text("Remove ${tv.name}?") },
            text = { Text("The phone will forget this TV. You can pair it again at any time; the TV's own pairing list may still show PowerRemote.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.forgetTv(tv.id)
                    pendingForget = null
                }) {
                    Text("Remove", color = PrColors.Red, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingForget = null }) {
                    Text("Cancel", color = PrColors.TextSecondary)
                }
            },
        )
    }
}

@Composable
private fun PairedTvCard(
    tv: TvDevice,
    ui: UiState,
    onOpen: () -> Unit,
    onReconnect: () -> Unit,
    onForget: () -> Unit,
) {
    val (statusLabel, statusColor) = tvStatusLabel(ui, tv.id)
    val sessionHere = ui.tvSession.tvId == tv.id
    val connecting = sessionHere && ui.tvSession.status == TvConnectionStatus.CONNECTING
    val failed = sessionHere && ui.tvSession.status == TvConnectionStatus.ERROR
    GlowCard(
        modifier = Modifier.fillMaxWidth(),
        borderColor = statusColor.copy(alpha = if (statusColor == PrColors.TextMuted) 0.25f else 0.4f),
        onClick = onOpen,
        contentPadding = PaddingValues(16.dp),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CategoryIcon(category = com.powerremote.app.data.DeviceCategory.TV, size = 46.dp)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = tv.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = PrColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = listOf(tv.vendor, tv.model).filter { it.isNotBlank() }
                            .joinToString(" ").ifBlank { tv.host },
                        style = MaterialTheme.typography.bodySmall,
                        color = PrColors.TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        StatusDot(color = statusColor, pulsing = connecting)
                        Spacer(Modifier.width(6.dp))
                        Text(statusLabel, style = MaterialTheme.typography.labelMedium, color = statusColor)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(tv.host, style = MaterialTheme.typography.labelSmall, color = PrColors.TextMuted)
                }
            }
            if (failed) {
                Spacer(Modifier.height(10.dp))
                ErrorBanner(
                    text = ui.tvSession.error ?: "The TV didn't answer.",
                    actionLabel = "Retry",
                    onAction = onReconnect,
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Tv,
                    contentDescription = null,
                    tint = PrColors.Cyan,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = if (statusLabel == "Connected") "Remote ready" else "Open Android TV remote",
                    style = MaterialTheme.typography.labelLarge,
                    color = PrColors.Cyan,
                    modifier = Modifier.weight(1f),
                )
                CircleIconButton(
                    icon = Icons.Rounded.DeleteOutline,
                    contentDescription = "Remove TV",
                    onClick = onForget,
                    tint = PrColors.TextSecondary,
                    size = 38.dp,
                    iconSize = 18.dp,
                )
            }
        }
    }
}

@Composable
private fun ScanningCard() {
    GlowCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(
                modifier = Modifier.size(24.dp),
                color = PrColors.Cyan,
                strokeWidth = 2.5.dp,
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("Looking for Android TVs…", style = MaterialTheme.typography.titleMedium, color = PrColors.TextPrimary)
                Text("Listening for _androidtvremote2._tcp on this Wi-Fi", style = MaterialTheme.typography.bodySmall, color = PrColors.TextMuted)
            }
        }
    }
}

@Composable
private fun DiscoveredTvCard(
    found: DiscoveredTv,
    alreadyPaired: Boolean,
    onPair: () -> Unit,
) {
    GlowCard(
        modifier = Modifier.fillMaxWidth(),
        borderColor = PrColors.Cyan.copy(alpha = 0.22f),
        contentPadding = PaddingValues(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CategoryIcon(category = com.powerremote.app.data.DeviceCategory.TV, size = 42.dp)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = found.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = PrColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(found.host, style = MaterialTheme.typography.bodySmall, color = PrColors.TextMuted)
            }
            if (alreadyPaired) {
                Pill(text = "Paired", color = PrColors.Green, background = PrColors.GreenSoft)
            } else {
                PrimaryButton(
                    text = "Pair",
                    onClick = onPair,
                    icon = Icons.Rounded.SettingsRemote,
                )
            }
        }
    }
}

@Composable
private fun ManualAddCard(
    host: String,
    onHostChange: (String) -> Unit,
    onPair: () -> Unit,
) {
    GlowCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(18.dp)) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Wifi, contentDescription = null, tint = PrColors.Amber, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("Pair by IP address", style = MaterialTheme.typography.titleMedium, color = PrColors.TextPrimary)
            }
            Spacer(Modifier.height(4.dp))
            Text(
                "Use this when multicast discovery is blocked. Find the address under Settings → Network on the TV.",
                style = MaterialTheme.typography.bodySmall,
                color = PrColors.TextSecondary,
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = host,
                onValueChange = onHostChange,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("TV IP address") },
                placeholder = { Text("192.168.1.42") },
                shape = RoundedCornerShape(16.dp),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Uri,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(onDone = { onPair() }),
            )
            Spacer(Modifier.height(12.dp))
            PrimaryButton(
                text = "Pair with this address",
                onClick = onPair,
                icon = Icons.Rounded.SettingsRemote,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun HowPairingWorksCard() {
    GlowCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(18.dp)) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Lock, contentDescription = null, tint = PrColors.TextSecondary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("How pairing works", style = MaterialTheme.typography.titleMedium, color = PrColors.TextPrimary)
            }
            Spacer(Modifier.height(8.dp))
            PairingTip("1", "The TV must be on and on the same Wi-Fi as this phone.")
            PairingTip("2", "Android TV Remote Service (Google TV) must be enabled on the TV.")
            PairingTip("3", "A 6-character code appears on the TV. Enter it here to finish pairing.")
            Spacer(Modifier.height(6.dp))
            Text(
                "PowerRemote connects directly to the TV on your local network. Nothing is sent to a cloud service.",
                style = MaterialTheme.typography.bodySmall,
                color = PrColors.TextMuted,
            )
        }
    }
}

@Composable
private fun PairingTip(number: String, text: String) {
    Row(modifier = Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.Top) {
        Box(
            modifier = Modifier
                .size(20.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(PrColors.CyanSoft),
            contentAlignment = Alignment.Center,
        ) {
            Text(number, style = MaterialTheme.typography.labelSmall, color = PrColors.Cyan)
        }
        Spacer(Modifier.width(8.dp))
        Text(text, style = MaterialTheme.typography.bodySmall, color = PrColors.TextSecondary)
    }
}

@Composable
fun PairingDialog(
    pairing: PairingUi,
    onSubmit: (String) -> Unit,
    onCancel: () -> Unit,
    onRetry: () -> Unit,
) {
    var code by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(pairing.host, pairing.stage) {
        if (pairing.stage == PairingStage.CONNECTING) code = ""
    }
    val submitting = pairing.stage == PairingStage.SUBMITTING
    Dialog(
        onDismissRequest = { if (!submitting) onCancel() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = !submitting,
            dismissOnClickOutside = false,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .padding(20.dp),
            contentAlignment = Alignment.Center,
        ) {
            GlowCard(
                modifier = Modifier
                    .widthIn(max = 460.dp)
                    .fillMaxWidth(),
                shape = RoundedCornerShape(28.dp),
                borderColor = PrColors.Cyan.copy(alpha = 0.28f),
                contentPadding = PaddingValues(22.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                ) {
                    when (pairing.stage) {
                        PairingStage.CONNECTING -> PairingConnecting(pairing, onCancel)
                        PairingStage.AWAITING_CODE, PairingStage.SUBMITTING -> PairingCodeEntry(
                            pairing = pairing,
                            code = code,
                            submitting = submitting,
                            onCodeChange = { value ->
                                code = value.uppercase().filter { it in '0'..'9' || it in 'A'..'F' }.take(6)
                            },
                            onSubmit = { onSubmit(code) },
                            onCancel = onCancel,
                        )
                        PairingStage.ERROR -> PairingError(pairing, onCancel, onRetry)
                    }
                }
            }
        }
    }
}

@Composable
private fun PairingConnecting(pairing: PairingUi, onCancel: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(RoundedCornerShape(15.dp))
                .background(PrColors.CyanSoft),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.Tv, contentDescription = null, tint = PrColors.Cyan, modifier = Modifier.size(24.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text("Pair with your TV", style = MaterialTheme.typography.titleLarge, color = PrColors.TextPrimary)
            Text(pairing.host, style = MaterialTheme.typography.bodySmall, color = PrColors.TextMuted)
        }
        CircularProgressIndicator(modifier = Modifier.size(22.dp), color = PrColors.Cyan, strokeWidth = 2.5.dp)
    }
    Spacer(Modifier.height(16.dp))
    Text(
        "PowerRemote is opening a secure pairing connection to the Android TV Remote Service. Keep the TV on and on this Wi-Fi network.",
        style = MaterialTheme.typography.bodyMedium,
        color = PrColors.TextSecondary,
    )
    Spacer(Modifier.height(8.dp))
    Text(
        "A code will appear on the TV in a moment.",
        style = MaterialTheme.typography.bodySmall,
        color = PrColors.Amber,
    )
    Spacer(Modifier.height(20.dp))
    SecondaryButton(
        text = "Cancel",
        onClick = onCancel,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun PairingCodeEntry(
    pairing: PairingUi,
    code: String,
    submitting: Boolean,
    onCodeChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onCancel: () -> Unit,
) {
    Text("Enter the TV code", style = MaterialTheme.typography.titleLarge, color = PrColors.TextPrimary)
    Spacer(Modifier.height(4.dp))
    Text(
        "A 6-character code is showing on ${pairing.tvName} (${pairing.host}). Type it exactly as shown.",
        style = MaterialTheme.typography.bodySmall,
        color = PrColors.TextSecondary,
    )
    Spacer(Modifier.height(16.dp))
    OutlinedTextField(
        value = code,
        onValueChange = onCodeChange,
        modifier = Modifier.fillMaxWidth(),
        enabled = !submitting,
        singleLine = true,
        label = { Text("Pairing code") },
        placeholder = { Text("A1B2C3", textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()) },
        textStyle = MaterialTheme.typography.headlineSmall.copy(
            letterSpacing = 6.sp,
            textAlign = TextAlign.Center,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
        ),
        shape = RoundedCornerShape(16.dp),
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Characters,
            keyboardType = KeyboardType.Ascii,
            imeAction = ImeAction.Done,
        ),
        keyboardActions = KeyboardActions(onDone = { if (code.length == 6 && !submitting) onSubmit() }),
        supportingText = {
            Text(
                pairing.codeError ?: "Numbers 0–9 and letters A–F.",
                color = if (pairing.codeError != null) PrColors.Red else PrColors.TextMuted,
            )
        },
        isError = pairing.codeError != null,
    )
    Spacer(Modifier.height(12.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
    ) {
        SecondaryButton(
            text = "Cancel",
            onClick = onCancel,
            enabled = !submitting,
            modifier = Modifier.weight(1f),
        )
        PrimaryButton(
            text = if (submitting) "Pairing…" else "Pair",
            onClick = onSubmit,
            enabled = code.length == 6 && !submitting,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun PairingError(pairing: PairingUi, onCancel: () -> Unit, onRetry: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(RoundedCornerShape(15.dp))
                .background(PrColors.RedSoft),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = PrColors.Red, modifier = Modifier.size(24.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text("Couldn't pair", style = MaterialTheme.typography.titleLarge, color = PrColors.TextPrimary)
            Text(pairing.host, style = MaterialTheme.typography.bodySmall, color = PrColors.TextMuted)
        }
    }
    Spacer(Modifier.height(14.dp))
    Text(
        pairing.error ?: "Something interrupted the pairing. Check the TV and try again.",
        style = MaterialTheme.typography.bodyMedium,
        color = PrColors.TextSecondary,
    )
    Spacer(Modifier.height(8.dp))
    Text(
        "Tip: the TV must be powered on, the phone and TV must be on the same Wi-Fi, and the code must be entered within a couple of minutes.",
        style = MaterialTheme.typography.bodySmall,
        color = PrColors.TextMuted,
    )
    Spacer(Modifier.height(18.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        SecondaryButton(
            text = "Close",
            onClick = onCancel,
            modifier = Modifier.weight(1f),
        )
        PrimaryButton(
            text = "Try again",
            onClick = onRetry,
            icon = Icons.Rounded.Refresh,
            modifier = Modifier.weight(1f),
        )
    }
}
