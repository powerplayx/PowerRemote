package com.powerremote.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SettingsRemote
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.VolumeDown
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import com.powerremote.app.data.IrRemote
import com.powerremote.app.data.TvDevice
import com.powerremote.app.tv.TvConnectionStatus
import com.powerremote.app.tv.TvKeys

@Composable
fun tvStatusLabel(ui: UiState, tvId: String): Pair<String, Color> {
    val session = ui.tvSession
    if (session.tvId != tvId) return "Paired" to PrColors.TextMuted
    return when (session.status) {
        TvConnectionStatus.CONNECTED -> "Connected" to PrColors.Green
        TvConnectionStatus.CONNECTING -> "Connecting" to PrColors.Amber
        TvConnectionStatus.ERROR -> "Offline" to PrColors.Red
        TvConnectionStatus.DISCONNECTED -> "Paired" to PrColors.TextMuted
    }
}

@Composable
fun HomeScreen(
    ui: UiState,
    viewModel: AppViewModel,
    onRequestLocalNetwork: () -> Unit,
) {
    val app = ui.app
    val showIr = ui.irAvailable
    val activeTvId = ui.tvSession.tvId
    val activeTv = activeTvId?.let { id -> app.tvs.firstOrNull { it.id == id } }
    val permissionMissing = ui.localNetworkRequired && !ui.localNetworkGranted
    val openTvTab: () -> Unit = {
        viewModel.selectTab(Screen.Tvs)
        if (permissionMissing) onRequestLocalNetwork() else viewModel.discoverTvs()
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        item {
            HomeHeader(onSettings = { viewModel.openSettings() })
        }
        item {
            HeroCard(
                app = app,
                onFindTv = openTvTab,
                onBrowseIr = { viewModel.selectTab(Screen.IrRemotes) },
                onLearn = { viewModel.navigate(Screen.GuidedIrSetup) },
            )
        }
        if (permissionMissing) {
            item {
                InfoBanner(
                    text = "Allow local network access so PowerRemote can discover and pair with TVs on your Wi-Fi.",
                    icon = Icons.Rounded.Bolt,
                    actionLabel = "Allow",
                    onAction = onRequestLocalNetwork,
                )
            }
        }
        item {
            QuickActions(
                onFindTv = openTvTab,
                onBrowseIr = { viewModel.selectTab(Screen.IrRemotes) },
                onLearn = { viewModel.navigate(Screen.GuidedIrSetup) },
                showIr = showIr,
            )
        }
        if (activeTv != null) {
            item {
                ActiveTvCard(
                    tv = activeTv,
                    ui = ui,
                    onOpen = { viewModel.openTvRemote(activeTv.id) },
                    onKey = { key -> viewModel.sendTvKey(key) },
                )
            }
        }
        item {
            SectionHeader(
                title = "Android TV",
                subtitle = "Wi-Fi remote, no extra hardware",
                actionLabel = if (app.tvs.isEmpty()) null else "Manage",
                onAction = { viewModel.selectTab(Screen.Tvs) },
            )
        }
        item {
            if (app.tvs.isEmpty()) {
                EmptyTvCard(onFindTv = openTvTab)
            } else {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(end = 4.dp),
                ) {
                    items(app.tvs, key = { it.id }) { tv ->
                        TvMiniCard(
                            tv = tv,
                            ui = ui,
                            onOpen = { viewModel.openTvRemote(tv.id) },
                        )
                    }
                }
            }
        }
        if (showIr) {
            item {
                SectionHeader(
                    title = "IR remotes",
                    subtitle = if (app.remotes.isEmpty()) "Universal presets and learned signals" else "${app.remotes.size} saved · ${app.learnedButtonCount} learned",
                    actionLabel = "Library",
                    onAction = { viewModel.selectTab(Screen.IrRemotes) },
                )
            }
            item {
                if (app.remotes.isEmpty()) {
                    EmptyIrCard(onBrowse = { viewModel.selectTab(Screen.IrRemotes) })
                } else {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(end = 4.dp),
                    ) {
                        items(app.remotes, key = { it.id }) { remote ->
                            IrMiniCard(remote = remote, onClick = { viewModel.navigate(Screen.IrRemoteDetail(remote.id)) })
                        }
                    }
                }
            }
        }
        item {
            Text(
                text = "Private by design · everything stays on this device",
                style = MaterialTheme.typography.labelSmall,
                color = PrColors.TextMuted,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
            )
        }
    }
}

@Composable
private fun HomeHeader(onSettings: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BrandMark(size = 46.dp)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "PowerRemote",
                style = MaterialTheme.typography.titleLarge,
                color = PrColors.TextPrimary,
            )
            Text(
                text = "Home control, simplified",
                style = MaterialTheme.typography.bodySmall,
                color = PrColors.TextMuted,
            )
        }
        CircleIconButton(
            icon = Icons.Rounded.Settings,
            contentDescription = "Settings",
            onClick = onSettings,
        )
    }
}

@Composable
private fun HeroCard(
    app: com.powerremote.app.data.AppState,
    onFindTv: () -> Unit,
    onBrowseIr: () -> Unit,
    onLearn: () -> Unit,
) {
    GlowCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(30.dp),
        borderColor = PrColors.Cyan.copy(alpha = 0.28f),
        brush = Brush.linearGradient(
            colors = listOf(PrColors.HeroStart, PrColors.HeroMid, PrColors.HeroEnd),
        ),
        contentPadding = PaddingValues(22.dp),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Pill(
                    text = "WI-FI + IR + BLUETOOTH",
                    color = PrColors.Cyan,
                    background = PrColors.Cyan.copy(alpha = 0.14f),
                    leadingIcon = Icons.Rounded.Bolt,
                )
                Spacer(Modifier.weight(1f))
                CategoryIcon(category = com.powerremote.app.data.DeviceCategory.TV, size = 38.dp, emphasized = true)
            }
            Spacer(Modifier.height(16.dp))
            Text(
                text = "One remote.\nEvery room.",
                style = MaterialTheme.typography.displaySmall,
                color = PrColors.TextPrimary,
                lineHeight = 40.sp,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Control Android TV over Wi-Fi, replace your infrared remotes, or turn this phone into a Bluetooth HID remote.",
                style = MaterialTheme.typography.bodyMedium,
                color = PrColors.TextSecondary,
            )
            Spacer(Modifier.height(18.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                StatBlock(value = app.tvs.size.toString(), label = "TVs paired", modifier = Modifier.weight(1f))
                StatBlock(value = app.remotes.size.toString(), label = "IR remotes", modifier = Modifier.weight(1f))
                StatBlock(value = app.learnedButtonCount.toString(), label = "Signals learned", modifier = Modifier.weight(1f))
            }
            Spacer(Modifier.height(16.dp))
            IrWaveform(
                pattern = heroPattern,
                activeColor = PrColors.Cyan.copy(alpha = 0.8f),
                idleColor = PrColors.BorderStrong.copy(alpha = 0.65f),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp),
            )
        }
    }
}

private val heroPattern = listOf(
    9000, 4500, 560, 560, 560, 1690, 560, 560, 560, 1690, 560, 560, 560, 560, 560, 1690,
    560, 560, 560, 560, 560, 1690, 560, 1690, 560, 560, 560, 1690, 560, 560, 560, 560,
    560, 1690, 560, 560, 560, 1690, 560, 1690, 560, 560, 560, 560, 560, 40000,
)

@Composable
private fun StatBlock(value: String, label: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineSmall,
            color = PrColors.TextPrimary,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = PrColors.TextMuted,
        )
    }
}

@Composable
private fun QuickActions(
    onFindTv: () -> Unit,
    onBrowseIr: () -> Unit,
    onLearn: () -> Unit,
    showIr: Boolean = true,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        QuickAction(
            label = "Pair TV",
            icon = Icons.Rounded.Tv,
            accent = PrColors.Cyan,
            onClick = onFindTv,
            modifier = Modifier.weight(1f),
        )
        QuickAction(
            label = "IR library",
            icon = Icons.Rounded.SettingsRemote,
            accent = PrColors.Amber,
            onClick = onBrowseIr,
            modifier = Modifier.weight(1f),
            enabled = showIr,
        )
        QuickAction(
            label = "Learn IR",
            icon = Icons.Rounded.Sensors,
            accent = PrColors.Violet,
            onClick = onLearn,
            modifier = Modifier.weight(1f),
            enabled = showIr,
        )
    }
}

@Composable
private fun QuickAction(
    label: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    GlowCard(
        modifier = modifier
            .alpha(if (enabled) 1f else 0.4f)
            .semantics { if (!enabled) disabled() },
        shape = RoundedCornerShape(20.dp),
        borderColor = accent.copy(alpha = 0.3f),
        onClick = if (enabled) onClick else null,
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 14.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = PrColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ActiveTvCard(
    tv: TvDevice,
    ui: UiState,
    onOpen: () -> Unit,
    onKey: (Int) -> Unit,
) {
    val (label, color) = tvStatusLabel(ui, tv.id)
    GlowCard(
        modifier = Modifier.fillMaxWidth(),
        borderColor = color.copy(alpha = 0.32f),
        onClick = onOpen,
        contentPadding = PaddingValues(16.dp),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CategoryIcon(category = com.powerremote.app.data.DeviceCategory.TV, size = 38.dp)
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(tv.name, style = MaterialTheme.typography.titleMedium, color = PrColors.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        StatusDot(color = color, pulsing = ui.tvSession.status == TvConnectionStatus.CONNECTING)
                        Spacer(Modifier.width(6.dp))
                        Text("$label · ${tv.host}", style = MaterialTheme.typography.bodySmall, color = PrColors.TextMuted)
                    }
                }
                Pill(text = "Quick controls", color = PrColors.Cyan, background = PrColors.CyanSoft)
            }
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                QuickKey(Icons.Rounded.PowerSettingsNew, "Power", tint = PrColors.Red) { onKey(TvKeys.POWER) }
                QuickKey(Icons.Rounded.Home, "Home", tint = PrColors.Cyan) { onKey(TvKeys.HOME) }
                QuickKey(Icons.Rounded.VolumeDown, "Volume down") { onKey(TvKeys.VOLUME_DOWN) }
                QuickKey(Icons.Rounded.VolumeUp, "Volume up") { onKey(TvKeys.VOLUME_UP) }
                QuickKey(Icons.Rounded.VolumeOff, "Mute") { onKey(TvKeys.MUTE) }
            }
        }
    }
}

@Composable
private fun QuickKey(
    icon: ImageVector,
    contentDescription: String,
    tint: Color = PrColors.TextPrimary,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(42.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(PrColors.SurfaceRaised)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun EmptyTvCard(onFindTv: () -> Unit) {
    GlowCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(18.dp)) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CategoryIcon(category = com.powerremote.app.data.DeviceCategory.TV, size = 44.dp, emphasized = true)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Add your first Android TV", style = MaterialTheme.typography.titleMedium, color = PrColors.TextPrimary)
                    Text("Same Wi-Fi, no extra box needed.", style = MaterialTheme.typography.bodySmall, color = PrColors.TextSecondary)
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = "PowerRemote talks to the Android TV Remote Service already built into Google TV and most Android TV devices.",
                style = MaterialTheme.typography.bodySmall,
                color = PrColors.TextSecondary,
            )
            Spacer(Modifier.height(14.dp))
            PrimaryButton(
                text = "Find a TV",
                onClick = onFindTv,
                icon = Icons.Rounded.Add,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun TvMiniCard(
    tv: TvDevice,
    ui: UiState,
    onOpen: () -> Unit,
) {
    val (label, color) = tvStatusLabel(ui, tv.id)
    GlowCard(
        modifier = Modifier.width(236.dp),
        borderColor = color.copy(alpha = 0.26f),
        onClick = onOpen,
        contentPadding = PaddingValues(16.dp),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CategoryIcon(category = com.powerremote.app.data.DeviceCategory.TV, size = 42.dp)
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(tv.name, style = MaterialTheme.typography.titleMedium, color = PrColors.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        listOf(tv.vendor, tv.model).filter { it.isNotBlank() }.joinToString(" ").ifBlank { tv.host },
                        style = MaterialTheme.typography.bodySmall,
                        color = PrColors.TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Pill(text = label, color = color, background = color.copy(alpha = 0.12f))
                Spacer(Modifier.weight(1f))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Remote", style = MaterialTheme.typography.labelLarge, color = PrColors.Cyan)
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = PrColors.Cyan, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
private fun EmptyIrCard(onBrowse: () -> Unit) {
    GlowCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(18.dp)) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CategoryIcon(category = com.powerremote.app.data.DeviceCategory.AC, size = 44.dp, emphasized = true)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Build a universal remote", style = MaterialTheme.typography.titleMedium, color = PrColors.TextPrimary)
                    Text("TVs, air conditioners and anything you teach it.", style = MaterialTheme.typography.bodySmall, color = PrColors.TextSecondary)
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = "Start with Samsung, LG or Sony TV presets and 14 full-state air-conditioner captures, then add your own learned signals.",
                style = MaterialTheme.typography.bodySmall,
                color = PrColors.TextSecondary,
            )
            Spacer(Modifier.height(14.dp))
            SecondaryButton(
                text = "Browse IR library",
                onClick = onBrowse,
                icon = Icons.Rounded.SettingsRemote,
                modifier = Modifier.fillMaxWidth(),
                contentColor = PrColors.Amber,
            )
        }
    }
}

@Composable
private fun IrMiniCard(remote: IrRemote, onClick: () -> Unit) {
    val accent = categoryAccent(remote.category)
    GlowCard(
        modifier = Modifier.width(176.dp),
        borderColor = accent.copy(alpha = 0.24f),
        onClick = onClick,
        contentPadding = PaddingValues(15.dp),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CategoryIcon(category = remote.category, size = 40.dp)
                Spacer(Modifier.weight(1f))
                if (remote.custom) {
                    Pill(text = "Custom", color = PrColors.Violet, background = PrColors.VioletSoft)
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(remote.name, style = MaterialTheme.typography.titleMedium, color = PrColors.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(2.dp))
            Text(remote.displaySubtitle(), style = MaterialTheme.typography.bodySmall, color = PrColors.TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
