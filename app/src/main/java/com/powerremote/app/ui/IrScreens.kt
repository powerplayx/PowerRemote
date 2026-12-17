package com.powerremote.app.ui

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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.SettingsRemote
import androidx.compose.material.icons.rounded.VolumeDown
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.powerremote.app.data.ButtonKind
import com.powerremote.app.data.DeviceCategory
import com.powerremote.app.data.IrButton
import com.powerremote.app.data.IrPreset
import com.powerremote.app.data.IrRemote
import com.powerremote.app.ir.TransmitMode
import com.powerremote.app.ir.TransmitOutcome
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun IrRemotesScreen(
    ui: UiState,
    viewModel: AppViewModel,
) {
    var selectedCategory by rememberSaveable { mutableStateOf("ALL") }
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri -> if (uri != null) viewModel.exportIrBackup(uri) }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri -> if (uri != null) viewModel.importIrBackup(uri) }
    val libraryCategories = remember(ui.presets) {
        ui.presets.map { it.category }.distinct().sortedBy { it.ordinal }
    }
    val visiblePresets = remember(ui.presets, selectedCategory) {
        if (selectedCategory == "ALL") ui.presets
        else ui.presets.filter { it.category.name == selectedCategory }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            ScreenHeader(
                title = "IR remotes",
                subtitle = "Universal library · learned signals · raw control",
                trailing = {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(100.dp))
                        .clickable(role = Role.Button) { viewModel.navigate(Screen.GuidedIrSetup) },
                    ) {
                        Pill(
                            text = "Learn",
                            color = PrColors.Violet,
                            background = PrColors.VioletSoft,
                            leadingIcon = Icons.Rounded.Sensors,
                        )
                    }
                },
            )
        }
        item {
            IrSourceCard(ui = ui, onClick = { viewModel.openSettings() })
        }
        item {
            SectionHeader(
                title = "My remotes",
                subtitle = if (ui.app.remotes.isEmpty()) {
                    "Nothing saved yet"
                } else {
                    "${ui.app.remotes.size} saved · ${ui.app.learnedButtonCount} learned signals"
                },
            )
        }
        item {
            GlowCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Backup or transfer IR remotes",
                        style = MaterialTheme.typography.titleMedium,
                        color = PrColors.TextPrimary,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Export saved remotes and learned buttons to a file, then import it on another phone with an IR blaster. Import adds new remotes and updates any with the same ID.",
                        style = MaterialTheme.typography.bodySmall,
                        color = PrColors.TextSecondary,
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        SecondaryButton(
                            text = "Export file",
                            onClick = { exportLauncher.launch(irBackupFileName()) },
                            icon = Icons.Rounded.FileDownload,
                            enabled = ui.app.remotes.isNotEmpty(),
                            modifier = Modifier.weight(1f),
                        )
                        SecondaryButton(
                            text = "Import file",
                            onClick = {
                                importLauncher.launch(
                                    arrayOf("application/json", "text/plain", "application/octet-stream"),
                                )
                            },
                            icon = Icons.Rounded.FileUpload,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "The file contains only saved IR remotes. TV pairing keys, Wi-Fi details and other settings stay on this phone.",
                        style = MaterialTheme.typography.labelSmall,
                        color = PrColors.TextMuted,
                    )
                }
            }
        }
        if (ui.app.remotes.isEmpty()) {
            item {
                GlowCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(18.dp)) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CategoryIcon(category = DeviceCategory.TV, size = 44.dp, emphasized = true)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("No IR remotes yet", style = MaterialTheme.typography.titleMedium, color = PrColors.TextPrimary)
                                Text(
                                    "Add a preset from the library, or capture a signal from any remote you own.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = PrColors.TextSecondary,
                                )
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        SecondaryButton(
                            text = "Find my remote",
                            onClick = { viewModel.navigate(Screen.GuidedIrSetup) },
                            icon = Icons.Rounded.Sensors,
                            modifier = Modifier.fillMaxWidth(),
                            contentColor = PrColors.Violet,
                        )
                    }
                }
            }
        } else {
            items(ui.app.remotes, key = { "saved_${it.id}" }) { remote ->
                SavedRemoteCard(
                    remote = remote,
                    onClick = { viewModel.navigate(Screen.IrRemoteDetail(remote.id)) },
                )
            }
        }
        item {
            Spacer(Modifier.height(4.dp))
            SectionHeader(
                title = "Universal library",
                subtitle = "Add a ready-to-use remote in one tap",
            )
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterPill(
                        text = "All",
                        selected = selectedCategory == "ALL",
                        onClick = { selectedCategory = "ALL" },
                    )
                }
                items(libraryCategories, key = { it.name }) { category ->
                    FilterPill(
                        text = category.label,
                        selected = selectedCategory == category.name,
                        onClick = { selectedCategory = category.name },
                    )
                }
            }
        }
        if (visiblePresets.isEmpty()) {
            item {
                GlowCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CategoryIcon(category = DeviceCategory.CUSTOM, size = 44.dp)
                        Spacer(Modifier.width(12.dp))
                        Text(
                            "Preset library is loading or empty for this category. Learned signals are always available in Advanced IR capture.",
                            style = MaterialTheme.typography.bodySmall,
                            color = PrColors.TextSecondary,
                        )
                    }
                }
            }
        } else {
            items(visiblePresets, key = { "preset_${it.id}" }) { preset ->
                PresetCard(
                    preset = preset,
                    onAdd = { viewModel.addPresetToRemotes(preset.id) },
                )
            }
        }
        item {
            Text(
                text = "TV presets: Samsung32, NEC and SIRC12 protocol tables. Air-conditioner presets: full-state protocol and captured signals, including the open Flipper universal AC asset.",
                style = MaterialTheme.typography.labelSmall,
                color = PrColors.TextMuted,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
    }
}

private fun irBackupFileName(): String {
    val stamp = SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date())
    return "PowerRemote-IR-$stamp.json"
}

@Composable
private fun IrSourceCard(ui: UiState, onClick: () -> Unit) {
    val bridge = ui.bridge
    val (title, subtitle, color, icon) = when {
        bridge is BridgeUi.Online && ui.app.preferBridge -> IrSourceInfo(
            "Wi-Fi IR bridge preferred",
            bridge.info.let { info ->
                val flags = buildList {
                    if (info.emitter) add("emitter")
                    if (info.learner) add("learner")
                }.joinToString(" + ")
                "${ui.app.bridgeUrl} · $flags"
            },
            PrColors.Green,
            Icons.Rounded.WifiTethering,
        )
        bridge is BridgeUi.Checking -> IrSourceInfo(
            "Checking Wi-Fi IR bridge…",
            ui.app.bridgeUrl,
            PrColors.Amber,
            Icons.Rounded.WifiTethering,
        )
        bridge is BridgeUi.Offline && ui.app.preferBridge -> IrSourceInfo(
            "Wi-Fi IR bridge unreachable",
            bridge.message,
            PrColors.Red,
            Icons.Rounded.WifiTethering,
        )
        bridge is BridgeUi.Offline && ui.emitterAvailable -> IrSourceInfo(
            "Built-in IR blaster ready",
            "Bridge offline · signals use the phone emitter",
            PrColors.Green,
            Icons.Rounded.SettingsRemote,
        )
        bridge is BridgeUi.Offline -> IrSourceInfo(
            "IR bridge unreachable",
            bridge.message,
            PrColors.Red,
            Icons.Rounded.WifiTethering,
        )
        bridge is BridgeUi.Online && !ui.emitterAvailable -> IrSourceInfo(
            "Wi-Fi IR bridge ready",
            "${ui.app.bridgeUrl} · no phone blaster needed",
            PrColors.Green,
            Icons.Rounded.WifiTethering,
        )
        ui.emitterAvailable && bridge is BridgeUi.Online -> IrSourceInfo(
            "Built-in IR blaster + bridge ready",
            "${ui.app.bridgeUrl} · using the phone emitter first",
            PrColors.Green,
            Icons.Rounded.SettingsRemote,
        )
        ui.emitterAvailable -> IrSourceInfo(
            "Built-in IR blaster ready",
            "Point the top edge of the phone at your device",
            PrColors.Green,
            Icons.Rounded.SettingsRemote,
        )
        bridge is BridgeUi.NotConfigured -> IrSourceInfo(
            "Preview mode · no IR hardware",
            "Connect a Wi-Fi IR bridge to send real signals from this phone",
            PrColors.Amber,
            Icons.Rounded.WifiTethering,
        )
        else -> IrSourceInfo(
            "Preview mode · no IR hardware",
            "Connect a Wi-Fi IR bridge to send real signals from this phone",
            PrColors.Amber,
            Icons.Rounded.WifiTethering,
        )
    }
    GlowCard(
        modifier = Modifier.fillMaxWidth(),
        borderColor = color.copy(alpha = 0.28f),
        onClick = onClick,
        contentPadding = PaddingValues(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(color.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(21.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = PrColors.TextPrimary)
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = PrColors.TextMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            Icon(Icons.Rounded.ChevronRight, contentDescription = "IR settings", tint = PrColors.TextMuted, modifier = Modifier.size(20.dp))
        }
    }
}

private data class IrSourceInfo(
    val title: String,
    val subtitle: String,
    val color: Color,
    val icon: ImageVector,
)

@Composable
private fun FilterPill(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(100.dp))
            .background(if (selected) PrColors.Cyan else PrColors.SurfaceAlt)
            .border(1.dp, if (selected) PrColors.Cyan else PrColors.Border, RoundedCornerShape(100.dp))
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) PrColors.OnAccent else PrColors.TextSecondary,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        )
    }
}

@Composable
private fun SavedRemoteCard(remote: IrRemote, onClick: () -> Unit) {
    val accent = categoryAccent(remote.category)
    GlowCard(
        modifier = Modifier.fillMaxWidth(),
        borderColor = accent.copy(alpha = 0.22f),
        onClick = onClick,
        contentPadding = PaddingValues(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CategoryIcon(category = remote.category, size = 46.dp)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    remote.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = PrColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    remote.displaySubtitle(),
                    style = MaterialTheme.typography.bodySmall,
                    color = PrColors.TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (remote.custom) {
                Pill(text = "Custom", color = PrColors.Violet, background = PrColors.VioletSoft)
                Spacer(Modifier.width(8.dp))
            }
            Icon(Icons.Rounded.ChevronRight, contentDescription = "Open remote", tint = PrColors.TextMuted, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun PresetCard(preset: IrPreset, onAdd: () -> Unit) {
    val accent = categoryAccent(preset.category)
    GlowCard(
        modifier = Modifier.fillMaxWidth(),
        borderColor = accent.copy(alpha = 0.2f),
        contentPadding = PaddingValues(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CategoryIcon(category = preset.category, size = 44.dp)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    preset.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = PrColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "${preset.category.label} · ${preset.subtitle}",
                    style = MaterialTheme.typography.bodySmall,
                    color = PrColors.TextMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(10.dp))
            SecondaryButton(
                text = "Add",
                onClick = onAdd,
                icon = Icons.Rounded.Add,
                contentColor = accent,
            )
        }
    }
}

@Composable
fun IrRemoteScreen(
    ui: UiState,
    remoteId: String,
    viewModel: AppViewModel,
) {
    val remote = ui.app.remotes.firstOrNull { it.id == remoteId }
    if (remote == null) {
        MissingRemoteScreen(onBack = viewModel::back)
        return
    }
    var menuOpen by remember { mutableStateOf(false) }
    var showRename by remember { mutableStateOf(false) }
    var showDelete by remember { mutableStateOf(false) }
    val transmission = ui.transmission?.takeIf { it.remoteId == remoteId }
    val onPress: (IrButton) -> Unit = { button ->
        viewModel.transmitButton(remote.id, button.id)
    }
    val byKind = remember(remote.buttons) { remote.buttons.associateBy { it.kind } }
    val usesTvPad = remote.category == DeviceCategory.TV && tvPadKinds.all { it in byKind }
    val acButtons = if (remote.category == DeviceCategory.AC) remote.buttons.filter { it.kind in acKinds } else emptyList()
    val usedTvKinds = if (usesTvPad) tvPadKinds + ButtonKind.SOURCE + ButtonKind.MUTE else emptySet()
    val extraButtons = when {
        usesTvPad -> remote.buttons.filterNot { it.kind in usedTvKinds }
        acButtons.isNotEmpty() -> remote.buttons.filterNot { it.kind in acKinds }
        else -> remote.buttons
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 26.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            ScreenHeader(
                title = remote.name,
                subtitle = remote.displaySubtitle() + " · " + remote.category.label,
                onBack = viewModel::back,
                trailing = {
                    Box {
                        CircleIconButton(
                            icon = Icons.Rounded.MoreVert,
                            contentDescription = "Remote options",
                            onClick = { menuOpen = true },
                        )
                        DropdownMenu(
                            expanded = menuOpen,
                            onDismissRequest = { menuOpen = false },
                            containerColor = PrColors.SurfaceRaised,
                        ) {
                            DropdownMenuItem(
                                text = { Text("Rename", color = PrColors.TextPrimary) },
                                leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null, tint = PrColors.TextSecondary) },
                                onClick = {
                                    menuOpen = false
                                    showRename = true
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Teach a new button", color = PrColors.TextPrimary) },
                                leadingIcon = { Icon(Icons.Rounded.Sensors, contentDescription = null, tint = PrColors.Violet) },
                                onClick = {
                                    menuOpen = false
                                    viewModel.navigate(Screen.Learn)
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Delete remote", color = PrColors.Red) },
                                leadingIcon = { Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = PrColors.Red) },
                                onClick = {
                                    menuOpen = false
                                    showDelete = true
                                },
                            )
                        }
                    }
                },
            )
        }
        item {
            TransmissionCard(
                transmission = transmission,
                placeholderTitle = "Ready to send",
                placeholderSubtitle = "Tap any button below. The generated infrared pulse train is shown here with its carrier frequency and timing.",
            )
        }
        if (usesTvPad) {
            item {
                IrTvPadCard(
                    buttons = byKind,
                    onPress = onPress,
                )
            }
            if (extraButtons.isNotEmpty()) {
                item {
                    SectionHeader(title = "More controls", subtitle = "${extraButtons.size} additional buttons")
                }
                item {
                    GenericButtonGrid(buttons = extraButtons, onPress = onPress)
                }
            }
        } else if (acButtons.isNotEmpty()) {
            item {
                AcPad(
                    buttons = acButtons,
                    onPress = onPress,
                )
            }
            if (extraButtons.isNotEmpty()) {
                item {
                    SectionHeader(title = "Learned buttons", subtitle = "${extraButtons.size} custom signals")
                }
                item {
                    GenericButtonGrid(buttons = extraButtons, onPress = onPress)
                }
            }
        } else {
            item {
                GenericButtonGrid(buttons = remote.buttons, onPress = onPress)
            }
        }
        item {
            IrRemoteFooter(remote = remote, ui = ui, onOpenSettings = { viewModel.openSettings() })
        }
    }

    if (showRename) {
        var newName by remember(remote.id) { mutableStateOf(remote.name) }
        AlertDialog(
            onDismissRequest = { showRename = false },
            containerColor = PrColors.SurfaceAlt,
            titleContentColor = PrColors.TextPrimary,
            textContentColor = PrColors.TextSecondary,
            shape = RoundedCornerShape(24.dp),
            title = { Text("Rename remote") },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    singleLine = true,
                    label = { Text("Remote name") },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (viewModel.renameRemote(remote.id, newName)) showRename = false
                }) {
                    Text("Save", color = PrColors.Cyan, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showRename = false }) {
                    Text("Cancel", color = PrColors.TextSecondary)
                }
            },
        )
    }
    if (showDelete) {
        AlertDialog(
            onDismissRequest = { showDelete = false },
            containerColor = PrColors.SurfaceAlt,
            titleContentColor = PrColors.TextPrimary,
            textContentColor = PrColors.TextSecondary,
            shape = RoundedCornerShape(24.dp),
            title = { Text("Delete ${remote.name}?") },
            text = {
                Text(
                    if (remote.custom) "This removes the remote and its ${remote.buttons.size} learned signal(s) from this phone."
                    else "This removes the saved remote. You can add it again from the library at any time.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showDelete = false
                    viewModel.deleteRemote(remote.id)
                }) {
                    Text("Delete", color = PrColors.Red, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDelete = false }) {
                    Text("Cancel", color = PrColors.TextSecondary)
                }
            },
        )
    }
}

@Composable
private fun MissingRemoteScreen(onBack: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(20.dp),
    ) {
        ScreenHeader(title = "Remote not found", onBack = onBack)
        Spacer(Modifier.height(24.dp))
        GlowCard(modifier = Modifier.fillMaxWidth()) {
            Text(
                "This IR remote was removed. Add it again from the library or learn a new signal.",
                style = MaterialTheme.typography.bodyMedium,
                color = PrColors.TextSecondary,
            )
        }
    }
}

private val tvPadKinds = setOf(
    ButtonKind.POWER,
    ButtonKind.VOL_UP,
    ButtonKind.VOL_DOWN,
    ButtonKind.CH_UP,
    ButtonKind.CH_DOWN,
    ButtonKind.DPAD_UP,
    ButtonKind.DPAD_DOWN,
    ButtonKind.DPAD_LEFT,
    ButtonKind.DPAD_RIGHT,
    ButtonKind.OK,
)

private val acKinds = setOf(
    ButtonKind.AC_OFF,
    ButtonKind.AC_DRY,
    ButtonKind.AC_COOL_HI,
    ButtonKind.AC_COOL_LO,
    ButtonKind.AC_HEAT_HI,
    ButtonKind.AC_HEAT_LO,
)

@Composable
private fun IrTvPadCard(
    buttons: Map<ButtonKind, IrButton>,
    onPress: (IrButton) -> Unit,
) {
    val power = buttons[ButtonKind.POWER]
    val source = buttons[ButtonKind.SOURCE]
    val mute = buttons[ButtonKind.MUTE]
    GlowCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(30.dp),
        brush = Brush.verticalGradient(listOf(PrColors.PadStart, PrColors.PadEnd)),
        contentPadding = PaddingValues(16.dp),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                if (power != null) {
                    IrLabeledKey(
                        button = power,
                        icon = Icons.Rounded.PowerSettingsNew,
                        tint = PrColors.Red,
                        background = PrColors.RedSoft,
                        onPress = onPress,
                    )
                }
                if (source != null) {
                    IrLabeledKey(button = source, icon = kindIcon(ButtonKind.SOURCE), onPress = onPress)
                }
                if (mute != null) {
                    IrLabeledKey(
                        button = mute,
                        icon = kindIcon(ButtonKind.MUTE),
                        tint = PrColors.Amber,
                        background = PrColors.AmberSoft,
                        onPress = onPress,
                    )
                }
            }
            Spacer(Modifier.height(18.dp))
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val sideWidth = 48.dp
                val spacing = 10.dp
                val padSize = (maxWidth - sideWidth * 2 - spacing * 2).coerceIn(128.dp, 208.dp)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IrRocker(
                        label = "VOL",
                        top = buttons[ButtonKind.VOL_UP],
                        topIcon = Icons.Rounded.VolumeUp,
                        bottom = buttons[ButtonKind.VOL_DOWN],
                        bottomIcon = Icons.Rounded.VolumeDown,
                        onPress = onPress,
                        modifier = Modifier.width(sideWidth),
                    )
                    Spacer(Modifier.width(spacing))
                    IrDPad(size = padSize, buttons = buttons, onPress = onPress)
                    Spacer(Modifier.width(spacing))
                    IrRocker(
                        label = "CH",
                        top = buttons[ButtonKind.CH_UP],
                        topIcon = Icons.Rounded.KeyboardArrowUp,
                        bottom = buttons[ButtonKind.CH_DOWN],
                        bottomIcon = Icons.Rounded.KeyboardArrowDown,
                        onPress = onPress,
                        modifier = Modifier.width(sideWidth),
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = "Infrared remote · point the emitter or bridge receiver at the TV",
                style = MaterialTheme.typography.labelSmall,
                color = PrColors.TextMuted,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun IrLabeledKey(
    button: IrButton,
    icon: ImageVector,
    onPress: (IrButton) -> Unit,
    tint: Color = PrColors.TextPrimary,
    background: Color = PrColors.SurfaceRaised,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(CircleShape)
                .background(background)
                .border(1.dp, tint.copy(alpha = 0.18f), CircleShape)
                .clickable(role = Role.Button) { onPress(button) },
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = button.label, tint = tint, modifier = Modifier.size(24.dp))
        }
        Spacer(Modifier.height(6.dp))
        Text(button.label, style = MaterialTheme.typography.labelSmall, color = PrColors.TextSecondary)
    }
}

@Composable
private fun IrRocker(
    label: String,
    top: IrButton?,
    topIcon: ImageVector,
    bottom: IrButton?,
    bottomIcon: ImageVector,
    onPress: (IrButton) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        if (top != null) {
            IrRoundKey(icon = topIcon, button = top, onPress = onPress)
        } else {
            Spacer(Modifier.size(48.dp))
        }
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = PrColors.TextMuted,
            letterSpacing = 1.sp,
            modifier = Modifier.padding(vertical = 6.dp),
        )
        if (bottom != null) {
            IrRoundKey(icon = bottomIcon, button = bottom, onPress = onPress)
        } else {
            Spacer(Modifier.size(48.dp))
        }
    }
}

@Composable
private fun IrRoundKey(
    icon: ImageVector,
    button: IrButton,
    onPress: (IrButton) -> Unit,
    tint: Color = PrColors.TextPrimary,
    background: Color = PrColors.SurfaceRaised,
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(background)
            .border(1.dp, PrColors.BorderStrong, CircleShape)
            .clickable(role = Role.Button) { onPress(button) },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = button.label, tint = tint, modifier = Modifier.size(26.dp))
    }
}

@Composable
private fun IrDPad(
    size: Dp,
    buttons: Map<ButtonKind, IrButton>,
    onPress: (IrButton) -> Unit,
) {
    val dirSize = size * 0.28f
    val edge = size * 0.03f
    val arrowIconSize = dirSize * 0.62f
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(Brush.radialGradient(listOf(PrColors.DpadStart, PrColors.DpadEnd)))
            .border(1.dp, PrColors.BorderStrong, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        IrDpadArrow(
            button = buttons.getValue(ButtonKind.DPAD_UP),
            icon = Icons.Rounded.KeyboardArrowUp,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = edge)
                .size(dirSize),
            iconSize = arrowIconSize,
            onPress = onPress,
        )
        IrDpadArrow(
            button = buttons.getValue(ButtonKind.DPAD_DOWN),
            icon = Icons.Rounded.KeyboardArrowDown,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = edge)
                .size(dirSize),
            iconSize = arrowIconSize,
            onPress = onPress,
        )
        IrDpadArrow(
            button = buttons.getValue(ButtonKind.DPAD_LEFT),
            icon = Icons.Rounded.KeyboardArrowLeft,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = edge)
                .size(dirSize),
            iconSize = arrowIconSize,
            onPress = onPress,
        )
        IrDpadArrow(
            button = buttons.getValue(ButtonKind.DPAD_RIGHT),
            icon = Icons.Rounded.KeyboardArrowRight,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = edge)
                .size(dirSize),
            iconSize = arrowIconSize,
            onPress = onPress,
        )
        val ok = buttons.getValue(ButtonKind.OK)
        Box(
            modifier = Modifier
                .size(size * 0.37f)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(PrColors.Amber, Color(0xFFF08B32))))
                .clickable(role = Role.Button) { onPress(ok) },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "OK",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = Color(0xFF2A1800),
            )
        }
    }
}

@Composable
private fun IrDpadArrow(
    button: IrButton,
    icon: ImageVector,
    iconSize: Dp,
    onPress: (IrButton) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(CircleShape)
            .clickable(role = Role.Button) { onPress(button) },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            contentDescription = button.label,
            tint = PrColors.TextPrimary,
            modifier = Modifier.size(iconSize),
        )
    }
}

@Composable
private fun AcPad(buttons: List<IrButton>, onPress: (IrButton) -> Unit) {
    val rows = buttons.chunked(2)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        GlowCard(
            modifier = Modifier.fillMaxWidth(),
            borderColor = PrColors.Cyan.copy(alpha = 0.2f),
            contentPadding = PaddingValues(16.dp),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .background(PrColors.CyanSoft),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.AcUnit, contentDescription = null, tint = PrColors.Cyan, modifier = Modifier.size(21.dp))
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Air conditioner states", style = MaterialTheme.typography.titleMedium, color = PrColors.TextPrimary)
                        Text(
                            "Each button sends the complete state. Give the unit a second between presses.",
                            style = MaterialTheme.typography.bodySmall,
                            color = PrColors.TextMuted,
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                rows.forEachIndexed { index, rowButtons ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        rowButtons.forEach { button ->
                            AcModeTile(
                                button = button,
                                onClick = { onPress(button) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (rowButtons.size == 1) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                    if (index != rows.lastIndex) {
                        Spacer(Modifier.height(10.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun AcModeTile(
    button: IrButton,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = when (button.kind) {
        ButtonKind.AC_OFF -> PrColors.Red
        ButtonKind.AC_DRY -> Color(0xFF7DD3FC)
        ButtonKind.AC_COOL_HI, ButtonKind.AC_COOL_LO -> PrColors.Cyan
        ButtonKind.AC_HEAT_HI, ButtonKind.AC_HEAT_LO -> PrColors.Amber
        else -> PrColors.TextSecondary
    }
    val icon = kindIcon(button.kind)
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(
                Brush.verticalGradient(
                    listOf(accent.copy(alpha = 0.20f), accent.copy(alpha = 0.06f)),
                ),
            )
            .border(1.dp, accent.copy(alpha = 0.3f), RoundedCornerShape(20.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 14.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(24.dp))
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = button.label,
                style = MaterialTheme.typography.titleSmall,
                color = PrColors.TextPrimary,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = when (button.kind) {
                    ButtonKind.AC_OFF -> "Send off state"
                    ButtonKind.AC_DRY -> "Dry mode"
                    ButtonKind.AC_COOL_HI -> "Cool preset"
                    ButtonKind.AC_COOL_LO -> "Cool preset"
                    ButtonKind.AC_HEAT_HI -> "Heat preset"
                    ButtonKind.AC_HEAT_LO -> "Heat preset"
                    else -> "Send state"
                },
                style = MaterialTheme.typography.labelSmall,
                color = accent.copy(alpha = 0.9f),
            )
        }
    }
}

@Composable
private fun GenericButtonGrid(
    buttons: List<IrButton>,
    onPress: (IrButton) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        buttons.chunked(3).forEach { rowButtons ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                rowButtons.forEach { button ->
                    GenericButtonTile(
                        button = button,
                        onClick = { onPress(button) },
                        modifier = Modifier.weight(1f),
                    )
                }
                repeat(3 - rowButtons.size) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun GenericButtonTile(
    button: IrButton,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = when (button.kind) {
        ButtonKind.POWER, ButtonKind.AC_OFF -> PrColors.Red
        ButtonKind.LEARNED -> PrColors.Violet
        ButtonKind.OK, ButtonKind.PLAY, ButtonKind.PLAY_PAUSE -> PrColors.Cyan
        ButtonKind.MUTE, ButtonKind.VOL_UP, ButtonKind.VOL_DOWN -> PrColors.Amber
        else -> PrColors.TextPrimary
    }
    val background = when (button.kind) {
        ButtonKind.POWER, ButtonKind.AC_OFF -> PrColors.RedSoft
        ButtonKind.LEARNED -> PrColors.VioletSoft
        ButtonKind.OK, ButtonKind.PLAY, ButtonKind.PLAY_PAUSE -> PrColors.CyanSoft
        else -> PrColors.SurfaceAlt
    }
    GlowCard(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        borderColor = accent.copy(alpha = if (button.kind == ButtonKind.LEARNED) 0.3f else 0.16f),
        brush = Brush.verticalGradient(listOf(background.copy(alpha = 0.9f), PrColors.Surface)),
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 12.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(kindIcon(button.kind), contentDescription = null, tint = accent, modifier = Modifier.size(23.dp))
            }
            Text(
                text = button.label,
                style = MaterialTheme.typography.labelSmall,
                color = PrColors.TextPrimary,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                lineHeight = 14.sp,
            )
        }
    }
}

@Composable
private fun IrRemoteFooter(
    remote: IrRemote,
    ui: UiState,
    onOpenSettings: () -> Unit,
) {
    val outcome = ui.transmission?.takeIf { it.remoteId == remote.id }?.outcome
    val text = when (outcome) {
        is TransmitOutcome.Sent -> when (outcome.mode) {
            TransmitMode.BUILT_IN -> "Last signal went out through the phone's built-in IR blaster. Keep the top edge pointed at the device."
            TransmitMode.BRIDGE -> "Last signal was sent through your Wi-Fi IR bridge at ${ui.app.bridgeUrl}."
        }
        is TransmitOutcome.Preview -> "Preview only: this phone has no IR blaster and no bridge is configured. The waveform and timings above are real and will transmit once hardware is available."
        is TransmitOutcome.Failed -> "The last signal wasn't sent. Check the IR emitter or bridge, then try again."
        null -> when {
            remote.custom -> "Learned signal${if (remote.buttons.size == 1) "" else "s"} stored on this phone. Test each button against the device, then rename the remote if you like."
            remote.category == DeviceCategory.AC -> "These buttons replay complete raw AC state captures from the bundled universal library (${remote.brand}). Every press sends one full state, not a single key code."
            else -> "Preset buttons are generated from published protocol tables (${remote.brand}). Signal timings are included with every press."
        }
    }
    GlowCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(16.dp),
        borderColor = if (outcome is TransmitOutcome.Preview) PrColors.Amber.copy(alpha = 0.3f) else PrColors.Border,
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Icon(
                imageVector = if (outcome is TransmitOutcome.Preview) Icons.Rounded.WifiTethering else Icons.Rounded.SettingsRemote,
                contentDescription = null,
                tint = if (outcome is TransmitOutcome.Preview) PrColors.Amber else PrColors.TextMuted,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodySmall,
                    color = PrColors.TextSecondary,
                )
                if (outcome is TransmitOutcome.Preview) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Set up an IR bridge →",
                        style = MaterialTheme.typography.labelLarge,
                        color = PrColors.Amber,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(role = Role.Button, onClick = onOpenSettings)
                            .padding(horizontal = 2.dp, vertical = 4.dp),
                    )
                }
            }
        }
    }
}
