package com.powerremote.app.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.powerremote.app.data.DeviceCategory
import com.powerremote.app.data.IrButton
import com.powerremote.app.data.IrRemote
import com.powerremote.app.ir.IrProtocols
import com.powerremote.app.ir.TransmitMode
import com.powerremote.app.ir.TransmitOutcome

private data class LearnedEntry(val remote: IrRemote, val button: IrButton)

@Composable
fun LearnScreen(
    ui: UiState,
    viewModel: AppViewModel,
    onOpenSettings: () -> Unit,
    onBack: (() -> Unit)? = null,
) {
    var rawInput by rememberSaveable { mutableStateOf("") }
    var targetId by rememberSaveable { mutableStateOf("new") }
    var newRemoteName by rememberSaveable { mutableStateOf("My remote") }
    var categoryName by rememberSaveable { mutableStateOf(DeviceCategory.CUSTOM.name) }
    var buttonLabel by rememberSaveable { mutableStateOf("") }
    var pendingDelete by remember { mutableStateOf<LearnedEntry?>(null) }

    val customRemotes = ui.app.remotes.filter { it.custom }
    val learnedEntries = remember(ui.app.remotes) {
        customRemotes.flatMap { remote -> remote.buttons.map { LearnedEntry(remote, it) } }
    }
    val captured = ui.learn as? LearnUi.Captured
    val listening = ui.learn is LearnUi.Listening
    val category = DeviceCategory.entries.firstOrNull { it.name == categoryName } ?: DeviceCategory.CUSTOM
    val sampleText = remember {
        val signal = IrProtocols.nec(address = 0x04, command = 0x08)
        "frequency: ${signal.carrierHz}\ndata: ${signal.pattern.joinToString(" ")}"
    }

    LaunchedEffect(customRemotes.map { it.id }) {
        if (targetId != "new" && customRemotes.none { it.id == targetId }) {
            targetId = "new"
        }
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
                title = "IR Signal Lab",
                subtitle = "Advanced capture, raw timings and saved signals",
                onBack = onBack,
            )
        }
        if (captured == null) {
            item {
                when (val learn = ui.learn) {
                    LearnUi.Idle -> LearnIntroCard()
                    LearnUi.Listening -> ListeningCard(onCancel = viewModel::cancelLearning)
                    is LearnUi.Error -> ErrorBanner(
                        text = learn.message,
                        actionLabel = "Dismiss",
                        onAction = viewModel::clearLearnCapture,
                    )
                    is LearnUi.Captured -> Unit
                }
            }
        } else {
            item {
                CapturedSignalCard(
                    capture = captured,
                    testResult = ui.transmission?.takeIf { it.sourceKey == CAPTURE_TEST_KEY },
                    onTest = {
                        viewModel.testSignal(
                            label = "Captured signal",
                            signal = captured.signal,
                            sourceKey = CAPTURE_TEST_KEY,
                        )
                    },
                    onDiscard = viewModel::clearLearnCapture,
                )
            }
        }
        item {
            BridgeLearnCard(
                ui = ui,
                listening = listening,
                onLearn = viewModel::learnFromBridge,
                onCancel = viewModel::cancelLearning,
                onOpenSettings = onOpenSettings,
            )
        }
        item {
            ManualEntryCard(
                value = rawInput,
                onValueChange = { rawInput = it },
                onUseSample = { rawInput = sampleText },
                onRead = { viewModel.useManualSignal(rawInput) },
            )
        }
        if (captured != null) {
            item {
                SaveSignalCard(
                    customRemotes = customRemotes,
                    targetId = targetId,
                    onTargetChange = { targetId = it },
                    newRemoteName = newRemoteName,
                    onNewRemoteNameChange = { newRemoteName = it },
                    category = category,
                    onCategoryChange = { categoryName = it.name },
                    buttonLabel = buttonLabel,
                    onButtonLabelChange = { buttonLabel = it },
                    onSave = {
                        val saved = viewModel.saveCapturedSignal(
                            targetRemoteId = targetId.takeIf { it != "new" },
                            newRemoteName = newRemoteName,
                            category = category,
                            buttonLabel = buttonLabel,
                        )
                        if (saved) {
                            buttonLabel = ""
                            targetId = "new"
                            newRemoteName = "My remote"
                            categoryName = DeviceCategory.CUSTOM.name
                        }
                    },
                )
            }
        }
        item {
            Spacer(Modifier.height(2.dp))
            SectionHeader(
                title = "Saved learned signals",
                subtitle = if (learnedEntries.isEmpty()) {
                    "Nothing learned yet"
                } else {
                    "${learnedEntries.size} signal(s) in ${customRemotes.size} custom remote(s)"
                },
            )
        }
        if (learnedEntries.isEmpty()) {
            item {
                GlowCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Sensors, contentDescription = null, tint = PrColors.Violet, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(10.dp))
                        Text(
                            "Captured signals you save will appear here. Test each one, then open its remote from the IR tab.",
                            style = MaterialTheme.typography.bodySmall,
                            color = PrColors.TextSecondary,
                        )
                    }
                }
            }
        } else {
            items(learnedEntries, key = { "learned_${it.remote.id}_${it.button.id}" }) { entry ->
                val key = savedSignalKey(entry.remote.id, entry.button.id)
                LearnedSignalCard(
                    entry = entry,
                    result = ui.transmission?.takeIf { it.sourceKey == key },
                    onTest = {
                        viewModel.testSignal(
                            label = "${entry.remote.name} · ${entry.button.label}",
                            signal = entry.button.signal,
                            sourceKey = key,
                        )
                    },
                    onDelete = { pendingDelete = entry },
                )
            }
        }
        item {
            Text(
                text = "Learning needs an IR receiver. Phones do not expose theirs, so PowerRemote captures through a Wi-Fi IR bridge or from raw timings you paste in. The companion ESP32 sketch lives in the project's firmware/ir-bridge folder.",
                style = MaterialTheme.typography.labelSmall,
                color = PrColors.TextMuted,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }

    pendingDelete?.let { entry ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = PrColors.SurfaceAlt,
            titleContentColor = PrColors.TextPrimary,
            textContentColor = PrColors.TextSecondary,
            shape = RoundedCornerShape(24.dp),
            title = { Text("Delete \"${entry.button.label}\"?") },
            text = {
                Text(
                    if (entry.remote.buttons.size == 1) {
                        "This is the last learned signal in ${entry.remote.name}; the custom remote will be removed too."
                    } else {
                        "The signal will be removed from ${entry.remote.name}. You can always capture it again."
                    },
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val delete = pendingDelete
                    pendingDelete = null
                    if (delete != null) viewModel.deleteLearnedButton(delete.remote.id, delete.button.id)
                }) {
                    Text("Delete", color = PrColors.Red, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text("Cancel", color = PrColors.TextSecondary)
                }
            },
        )
    }
}

private const val CAPTURE_TEST_KEY = "capture"

private fun savedSignalKey(remoteId: String, buttonId: String): String = "saved:$remoteId:$buttonId"

@Composable
private fun LearnIntroCard() {
    GlowCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        borderColor = PrColors.Violet.copy(alpha = 0.28f),
        brush = Brush.linearGradient(listOf(PrColors.VioletSoft, PrColors.SurfaceAlt, PrColors.Surface)),
        contentPadding = PaddingValues(20.dp),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(PrColors.VioletSoft),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Sensors, contentDescription = null, tint = PrColors.Violet, modifier = Modifier.size(25.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Point. Press. Captured.", style = MaterialTheme.typography.titleLarge, color = PrColors.TextPrimary)
                    Text("Any remote, any button.", style = MaterialTheme.typography.bodySmall, color = PrColors.TextMuted)
                }
                Pill(text = "IR LAB", color = PrColors.Violet, background = PrColors.VioletSoft)
            }
            Spacer(Modifier.height(12.dp))
            Text(
                "Infrared is invisible, but PowerRemote can learn it. Use a Wi-Fi IR bridge to listen for a signal, or paste raw timings you already have. You can test the signal, inspect its pulse train, and replay it from My remotes.",
                style = MaterialTheme.typography.bodySmall,
                color = PrColors.TextSecondary,
            )
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Pill(text = "1  Capture", color = PrColors.Cyan, background = PrColors.CyanSoft)
                Pill(text = "2  Test", color = PrColors.Amber, background = PrColors.AmberSoft)
                Pill(text = "3  Replay", color = PrColors.Violet, background = PrColors.VioletSoft)
            }
        }
    }
}

@Composable
private fun ListeningCard(onCancel: () -> Unit) {
    GlowCard(
        modifier = Modifier.fillMaxWidth(),
        borderColor = PrColors.Violet.copy(alpha = 0.4f),
        contentPadding = PaddingValues(20.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier.size(112.dp),
                contentAlignment = Alignment.Center,
            ) {
                val transition = rememberInfiniteTransition(label = "listening")
                val first by transition.animateFloat(
                    initialValue = 0f,
                    targetValue = 1f,
                    animationSpec = infiniteRepeatable(tween(1_700), RepeatMode.Restart),
                    label = "listen-wave-1",
                )
                val second by transition.animateFloat(
                    initialValue = 0f,
                    targetValue = 1f,
                    animationSpec = infiniteRepeatable(tween(1_700, delayMillis = 850), RepeatMode.Restart),
                    label = "listen-wave-2",
                )
                val pulseColor = PrColors.Violet
                Canvas(modifier = Modifier.fillMaxSize()) {
                    listOf(first, second).forEach { progress ->
                        drawCircle(
                            color = pulseColor.copy(alpha = (1f - progress) * 0.45f),
                            radius = size.minDimension * 0.17f + size.minDimension * 0.33f * progress,
                            style = Stroke(width = 2.dp.toPx()),
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(PrColors.VioletSoft),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Sensors, contentDescription = null, tint = PrColors.Violet, modifier = Modifier.size(25.dp))
                }
            }
            Spacer(Modifier.height(8.dp))
            Text("Listening for a signal…", style = MaterialTheme.typography.titleLarge, color = PrColors.TextPrimary)
            Spacer(Modifier.height(4.dp))
            Text(
                "Point the remote at the bridge receiver and press the button you want to teach. PowerRemote listens for up to 15 seconds.",
                style = MaterialTheme.typography.bodySmall,
                color = PrColors.TextSecondary,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(14.dp))
            SecondaryButton(
                text = "Stop listening",
                onClick = onCancel,
                icon = Icons.Rounded.Close,
            )
        }
    }
}

@Composable
private fun CapturedSignalCard(
    capture: LearnUi.Captured,
    testResult: TransmissionUi?,
    onTest: () -> Unit,
    onDiscard: () -> Unit,
) {
    val signal = capture.signal
    GlowCard(
        modifier = Modifier.fillMaxWidth(),
        borderColor = PrColors.Cyan.copy(alpha = 0.34f),
        contentPadding = PaddingValues(18.dp),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Pill(
                    text = if (capture.source == "Wi-Fi bridge") "Wi-Fi bridge" else "Manual entry",
                    color = if (capture.source == "Wi-Fi bridge") PrColors.Green else PrColors.Cyan,
                    background = if (capture.source == "Wi-Fi bridge") PrColors.GreenSoft else PrColors.CyanSoft,
                )
                Spacer(Modifier.weight(1f))
                Text("CAPTURED", style = MaterialTheme.typography.labelSmall, color = PrColors.TextMuted, letterSpacing = 1.3.sp)
            }
            Spacer(Modifier.height(12.dp))
            Text("Signal captured", style = MaterialTheme.typography.titleLarge, color = PrColors.TextPrimary)
            Spacer(Modifier.height(10.dp))
            IrWaveform(
                pattern = signal.pattern,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(74.dp),
                activeColor = if (testResult?.outcome is TransmitOutcome.Failed) PrColors.Red else PrColors.Cyan,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = "${signal.protocol} · ${formatCarrier(signal.carrierHz)} · ${signal.pattern.size} segments · ${signal.durationMs} ms",
                style = MaterialTheme.typography.bodySmall,
                color = PrColors.TextMuted,
            )
            if (testResult != null) {
                Spacer(Modifier.height(10.dp))
                TestOutcomeBlock(result = testResult)
            }
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                PrimaryButton(
                    text = "Test signal",
                    onClick = onTest,
                    icon = Icons.Rounded.PlayArrow,
                    modifier = Modifier.weight(1f),
                )
                SecondaryButton(
                    text = "Discard",
                    onClick = onDiscard,
                    icon = Icons.Rounded.Close,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun TestOutcomeBlock(result: TransmissionUi) {
    val outcome = result.outcome
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        OutcomePill(outcome)
        when (outcome) {
            is TransmitOutcome.Preview -> Text(
                text = outcome.reason,
                style = MaterialTheme.typography.bodySmall,
                color = PrColors.Amber,
            )
            is TransmitOutcome.Failed -> Text(
                text = outcome.message,
                style = MaterialTheme.typography.bodySmall,
                color = PrColors.Red,
            )
            is TransmitOutcome.Sent -> Text(
                text = if (outcome.mode == TransmitMode.BUILT_IN) "Sent through the phone's IR blaster." else "Sent through the Wi-Fi IR bridge.",
                style = MaterialTheme.typography.bodySmall,
                color = PrColors.TextSecondary,
            )
        }
    }
}

@Composable
private fun OutcomePill(outcome: TransmitOutcome) {
    when (outcome) {
        is TransmitOutcome.Sent -> when (outcome.mode) {
            TransmitMode.BUILT_IN -> Pill(text = "Sent · blaster", color = PrColors.Green, background = PrColors.GreenSoft)
            TransmitMode.BRIDGE -> Pill(text = "Sent · bridge", color = PrColors.Cyan, background = PrColors.CyanSoft)
        }
        is TransmitOutcome.Preview -> Pill(text = "Preview only", color = PrColors.Amber, background = PrColors.AmberSoft)
        is TransmitOutcome.Failed -> Pill(text = "Not sent", color = PrColors.Red, background = PrColors.RedSoft)
    }
}

@Composable
private fun BridgeLearnCard(
    ui: UiState,
    listening: Boolean,
    onLearn: () -> Unit,
    onCancel: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    GlowCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(18.dp)) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(PrColors.GreenSoft),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.WifiTethering, contentDescription = null, tint = PrColors.Green, modifier = Modifier.size(21.dp))
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Learn with a Wi-Fi bridge", style = MaterialTheme.typography.titleMedium, color = PrColors.TextPrimary)
                    Text("Hear a real remote through an IR receiver", style = MaterialTheme.typography.bodySmall, color = PrColors.TextMuted)
                }
            }
            Spacer(Modifier.height(12.dp))
            if (ui.app.bridgeUrl.isBlank()) {
                InfoBanner(
                    text = "No bridge configured yet. Add the address of an ESP32 or IR receiver running the PowerRemote bridge sketch.",
                    actionLabel = "Setup",
                    onAction = onOpenSettings,
                )
            } else {
                when (val bridge = ui.bridge) {
                    BridgeUi.Checking -> Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), color = PrColors.Cyan, strokeWidth = 2.dp)
                        Spacer(Modifier.width(10.dp))
                        Text("Checking ${ui.app.bridgeUrl}…", style = MaterialTheme.typography.bodySmall, color = PrColors.TextSecondary)
                    }
                    BridgeUi.NotConfigured -> InfoBanner(
                        text = "Bridge status unknown. Check it from Settings.",
                        actionLabel = "Setup",
                        onAction = onOpenSettings,
                    )
                    is BridgeUi.Offline -> ErrorBanner(
                        text = bridge.message,
                        actionLabel = "Retry",
                        onAction = { onOpenSettings() },
                    )
                    is BridgeUi.Online -> {
                        if (bridge.info.learner) {
                            Text(
                                "Bridge online at ${ui.app.bridgeUrl}. Start listening, then press the button on your remote within 15 seconds.",
                                style = MaterialTheme.typography.bodySmall,
                                color = PrColors.TextSecondary,
                            )
                            Spacer(Modifier.height(12.dp))
                            if (listening) {
                                SecondaryButton(
                                    text = "Stop listening",
                                    onClick = onCancel,
                                    icon = Icons.Rounded.Close,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            } else {
                                PrimaryButton(
                                    text = "Start listening",
                                    onClick = onLearn,
                                    icon = Icons.Rounded.Sensors,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        } else {
                            InfoBanner(
                                text = "The bridge answered but doesn't advertise an IR receiver. Add a learner or enter timings manually below.",
                                color = PrColors.Amber,
                                background = PrColors.AmberSoft.copy(alpha = 0.6f),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ManualEntryCard(
    value: String,
    onValueChange: (String) -> Unit,
    onUseSample: () -> Unit,
    onRead: () -> Unit,
) {
    GlowCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(18.dp)) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(PrColors.CyanSoft),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.ContentPaste, contentDescription = null, tint = PrColors.Cyan, modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Paste raw timings", style = MaterialTheme.typography.titleMedium, color = PrColors.TextPrimary)
                    Text("Mark/space microseconds or a Flipper raw block", style = MaterialTheme.typography.bodySmall, color = PrColors.TextMuted)
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "Enter alternating on/off durations. If you leave out the frequency, 38 kHz is assumed; an odd-length capture gets a 30 ms trailing gap.",
                style = MaterialTheme.typography.bodySmall,
                color = PrColors.TextSecondary,
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = value,
                onValueChange = onValueChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(132.dp),
                textStyle = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = FontFamily.Monospace,
                    lineHeight = 18.sp,
                    color = PrColors.TextPrimary,
                ),
                shape = RoundedCornerShape(16.dp),
                placeholder = {
                    Text(
                        "frequency: 38000\ndata: 9000 4500 560 560 …",
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        color = PrColors.TextMuted,
                    )
                },
            )
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SecondaryButton(
                    text = "Use sample",
                    onClick = onUseSample,
                    icon = Icons.Rounded.AutoAwesome,
                    modifier = Modifier.weight(1f),
                )
                PrimaryButton(
                    text = "Read signal",
                    onClick = onRead,
                    icon = Icons.Rounded.Check,
                    enabled = value.isNotBlank(),
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun SaveSignalCard(
    customRemotes: List<IrRemote>,
    targetId: String,
    onTargetChange: (String) -> Unit,
    newRemoteName: String,
    onNewRemoteNameChange: (String) -> Unit,
    category: DeviceCategory,
    onCategoryChange: (DeviceCategory) -> Unit,
    buttonLabel: String,
    onButtonLabelChange: (String) -> Unit,
    onSave: () -> Unit,
) {
    val targetOptions = buildList {
        add("new" to "Create a new remote")
        customRemotes.forEach { add(it.id to it.name) }
    }
    val targetLabel = targetOptions.firstOrNull { it.first == targetId }?.second ?: "Create a new remote"
    val categoryOptions = DeviceCategory.entries.map { it to it.label }
    GlowCard(
        modifier = Modifier.fillMaxWidth(),
        borderColor = PrColors.Violet.copy(alpha = 0.3f),
        brush = Brush.verticalGradient(listOf(PrColors.VioletSoft, PrColors.Surface)),
        contentPadding = PaddingValues(18.dp),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text("Keep this signal", style = MaterialTheme.typography.titleLarge, color = PrColors.TextPrimary)
            Spacer(Modifier.height(3.dp))
            Text(
                "Save it into a new custom remote, or add it as a button on one you already learned.",
                style = MaterialTheme.typography.bodySmall,
                color = PrColors.TextSecondary,
            )
            Spacer(Modifier.height(14.dp))
            DropdownField(
                label = "Save to",
                selectedText = targetLabel,
                options = targetOptions,
                onSelect = onTargetChange,
            )
            if (targetId == "new") {
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = newRemoteName,
                    onValueChange = onNewRemoteNameChange,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("Remote name") },
                    placeholder = { Text("My remote") },
                    shape = RoundedCornerShape(16.dp),
                )
                Spacer(Modifier.height(10.dp))
                DropdownField(
                    label = "Device type",
                    selectedText = category.label,
                    options = categoryOptions,
                    onSelect = onCategoryChange,
                )
            }
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = buttonLabel,
                onValueChange = onButtonLabelChange,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("Button label") },
                placeholder = { Text("Power, Volume up, Cool…") },
                shape = RoundedCornerShape(16.dp),
            )
            Spacer(Modifier.height(14.dp))
            PrimaryButton(
                text = "Save signal",
                onClick = onSave,
                icon = Icons.Rounded.Check,
                containerColor = PrColors.Violet,
                contentColor = Color(0xFF170E36),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun <T> DropdownField(
    label: String,
    selectedText: String,
    options: List<Pair<T, String>>,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(PrColors.SurfaceAlt)
                .border(1.dp, PrColors.Border, RoundedCornerShape(16.dp))
                .clickable { expanded = true }
                .padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = PrColors.TextMuted)
            Spacer(Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = selectedText,
                    style = MaterialTheme.typography.titleMedium,
                    color = PrColors.TextPrimary,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Icon(Icons.Rounded.ArrowDropDown, contentDescription = "Choose $label", tint = PrColors.TextSecondary)
            }
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            containerColor = PrColors.SurfaceRaised,
        ) {
            options.forEach { (value, text) ->
                DropdownMenuItem(
                    text = { Text(text, color = PrColors.TextPrimary) },
                    onClick = {
                        expanded = false
                        onSelect(value)
                    },
                )
            }
        }
    }
}

@Composable
private fun LearnedSignalCard(
    entry: LearnedEntry,
    result: TransmissionUi?,
    onTest: () -> Unit,
    onDelete: () -> Unit,
) {
    val signal = entry.button.signal
    GlowCard(
        modifier = Modifier.fillMaxWidth(),
        borderColor = PrColors.Violet.copy(alpha = 0.2f),
        contentPadding = PaddingValues(14.dp),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CategoryIcon(category = entry.remote.category, size = 42.dp)
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = entry.button.label,
                        style = MaterialTheme.typography.titleMedium,
                        color = PrColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = entry.remote.name,
                        style = MaterialTheme.typography.bodySmall,
                        color = PrColors.TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (result != null) {
                    Spacer(Modifier.width(8.dp))
                    OutcomePill(result.outcome)
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "${signal.protocol} · ${formatCarrier(signal.carrierHz)} · ${signal.pattern.size} segments · ${signal.durationMs} ms",
                    style = MaterialTheme.typography.labelSmall,
                    color = PrColors.TextMuted,
                    modifier = Modifier.weight(1f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.width(8.dp))
                SecondaryButton(
                    text = "Test",
                    onClick = onTest,
                    icon = Icons.Rounded.PlayArrow,
                    contentColor = PrColors.Cyan,
                )
                Spacer(Modifier.width(6.dp))
                CircleIconButton(
                    icon = Icons.Rounded.DeleteOutline,
                    contentDescription = "Delete learned signal",
                    onClick = onDelete,
                    tint = PrColors.TextSecondary,
                    size = 40.dp,
                    iconSize = 18.dp,
                )
            }
        }
    }
}
