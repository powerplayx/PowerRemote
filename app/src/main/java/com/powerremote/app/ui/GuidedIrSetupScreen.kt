package com.powerremote.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.SettingsRemote
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.powerremote.app.data.DeviceCategory
import com.powerremote.app.data.guidedIrSourceKey
import com.powerremote.app.data.guidedTestButton
import com.powerremote.app.ir.TransmitMode
import com.powerremote.app.ir.TransmitOutcome

private enum class GuidedStep { DEVICE, BRAND, TEST, NOT_FOUND }

@Composable
fun GuidedIrSetupScreen(
    ui: UiState,
    viewModel: AppViewModel,
) {
    var stepName by rememberSaveable { mutableStateOf(GuidedStep.DEVICE.name) }
    var categoryName by rememberSaveable { mutableStateOf<String?>(null) }
    var brand by rememberSaveable { mutableStateOf<String?>(null) }
    var candidateIndex by rememberSaveable { mutableStateOf(0) }
    var testedPresetId by rememberSaveable { mutableStateOf<String?>(null) }

    val step = GuidedStep.valueOf(stepName)
    val allTestable = remember(ui.presets) {
        ui.presets.filter { it.guidedTestButton() != null }
    }
    val categories = remember(allTestable) {
        allTestable.map { it.category }.distinct().sortedBy { it.ordinal }
    }
    val category = DeviceCategory.entries.firstOrNull { it.name == categoryName }
    val categoryCandidates = remember(allTestable, category) {
        if (category == null) emptyList() else allTestable.filter { it.category == category }
    }
    val brands = remember(categoryCandidates) {
        categoryCandidates.map { it.brand }.filter { it.isNotBlank() }.distinct().sorted()
    }
    val candidates = remember(categoryCandidates, brand) {
        if (brand == null) categoryCandidates else categoryCandidates.filter { it.brand == brand }
    }
    val currentIndex = if (candidates.isEmpty()) 0 else candidateIndex.coerceIn(0, candidates.lastIndex)
    val current = candidates.getOrNull(currentIndex)
    val currentTestKey = current?.let { guidedIrSourceKey(it.id) }
    val testResult = ui.transmission?.takeIf {
        testedPresetId == current?.id && it.sourceKey == currentTestKey
    }

    fun goBack() {
        when (step) {
            GuidedStep.DEVICE -> viewModel.back()
            GuidedStep.BRAND -> stepName = GuidedStep.DEVICE.name
            GuidedStep.TEST, GuidedStep.NOT_FOUND -> stepName = GuidedStep.BRAND.name
        }
    }

    fun chooseBrand(value: String?) {
        brand = value
        candidateIndex = 0
        testedPresetId = null
        stepName = GuidedStep.TEST.name
    }

    fun tryNext() {
        testedPresetId = null
        if (currentIndex + 1 < candidates.size) {
            candidateIndex = currentIndex + 1
        } else {
            stepName = GuidedStep.NOT_FOUND.name
        }
    }

    BackHandler(enabled = step != GuidedStep.DEVICE) {
        goBack()
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            ScreenHeader(
                title = "Find my remote",
                subtitle = "Guided IR setup",
                onBack = ::goBack,
            )
        }

        when (step) {
            GuidedStep.DEVICE -> {
                item {
                    StepPill("STEP 1 OF 3")
                }
                item {
                    InfoBanner(
                        text = "This wizard sends real IR test signals and asks if your device responded. Point the phone at your TV or air conditioner when testing.",
                    )
                }
                item {
                    SectionHeader(
                        title = "What are you setting up?",
                        subtitle = "The built-in library will test candidate signals one by one",
                    )
                }
                if (categories.isEmpty()) {
                    item {
                        GlowCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "The remote library is still loading. Try again in a moment.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = PrColors.TextSecondary,
                            )
                        }
                    }
                } else {
                    items(categories, key = { "guided_category_${it.name}" }) { deviceCategory ->
                        val count = allTestable.count { it.category == deviceCategory }
                        GlowCard(
                            modifier = Modifier.fillMaxWidth(),
                            borderColor = categoryAccent(deviceCategory).copy(alpha = 0.3f),
                            onClick = {
                                categoryName = deviceCategory.name
                                brand = null
                                candidateIndex = 0
                                testedPresetId = null
                                stepName = GuidedStep.BRAND.name
                            },
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CategoryIcon(category = deviceCategory, size = 44.dp)
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = deviceCategory.label,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = PrColors.TextPrimary,
                                    )
                                    Text(
                                        text = "$count test ${if (count == 1) "signal" else "signals"}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = PrColors.TextMuted,
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Rounded.ChevronRight,
                                    contentDescription = null,
                                    tint = PrColors.TextMuted,
                                )
                            }
                        }
                    }
                }
                item {
                    Spacer(Modifier.height(2.dp))
                    SectionHeader(
                        title = "Not in the library?",
                        subtitle = "Capture a new signal with the advanced tools",
                    )
                }
                item {
                    SecondaryButton(
                        text = "Advanced capture",
                        onClick = { viewModel.navigate(Screen.Learn) },
                        icon = Icons.Rounded.SettingsRemote,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            GuidedStep.BRAND -> {
                item {
                    StepPill("STEP 2 OF 3")
                }
                item {
                    SectionHeader(
                        title = "Which brand is your ${deviceName(category)}?",
                        subtitle = "Pick a brand to narrow the test signals, or try every signal",
                    )
                }
                if (brands.isEmpty()) {
                    item {
                        GlowCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "No testable presets are available for this device type yet.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = PrColors.TextSecondary,
                            )
                        }
                    }
                } else {
                    items(brands, key = { "guided_brand_$it" }) { brandName ->
                        val count = categoryCandidates.count { it.brand == brandName }
                        GlowCard(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { chooseBrand(brandName) },
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = brandName,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = PrColors.TextPrimary,
                                    )
                                    Text(
                                        text = "$count test ${if (count == 1) "signal" else "signals"}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = PrColors.TextMuted,
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Rounded.ChevronRight,
                                    contentDescription = null,
                                    tint = PrColors.TextMuted,
                                )
                            }
                        }
                    }
                }
                item {
                    val total = categoryCandidates.size
                    GlowCard(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { chooseBrand(null) },
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "I'm not sure",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = PrColors.TextPrimary,
                                )
                                Text(
                                    text = "Try all $total signals one by one",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = PrColors.TextMuted,
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = PrColors.TextMuted,
                            )
                        }
                    }
                }
            }

            GuidedStep.TEST -> {
                if (current == null) {
                    item {
                        GlowCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "No test signal is ready. Go back and choose another brand.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = PrColors.TextSecondary,
                            )
                        }
                    }
                } else {
                    item {
                        StepPill("STEP 3 OF 3")
                    }
                    item {
                        SectionHeader(
                            title = "Test signal ${currentIndex + 1} of ${candidates.size}",
                            subtitle = "Point the phone at your ${deviceName(current.category)} and press Test signal",
                        )
                    }
                    item {
                        GlowCard(
                            modifier = Modifier.fillMaxWidth(),
                            borderColor = categoryAccent(current.category).copy(alpha = 0.3f),
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    CategoryIcon(category = current.category, size = 44.dp)
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = current.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = PrColors.TextPrimary,
                                        )
                                        Text(
                                            text = current.subtitle,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = PrColors.TextMuted,
                                        )
                                    }
                                }
                                Spacer(Modifier.height(12.dp))
                                Text(
                                    text = testInstruction(current.category),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = PrColors.TextSecondary,
                                )
                                current.guidedTestButton()?.let { button ->
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = "Test button: ${button.label}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = PrColors.TextMuted,
                                    )
                                }
                                Spacer(Modifier.height(14.dp))
                                PrimaryButton(
                                    text = "Test signal",
                                    onClick = {
                                        testedPresetId = current.id
                                        viewModel.testGuidedPreset(current.id)
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                    testResult?.let { result ->
                        item {
                            GuidedTestOutcome(
                                result = result,
                                deviceLabel = deviceName(current.category),
                                onYes = { viewModel.addPresetToRemotes(current.id) },
                                onNo = ::tryNext,
                            )
                        }
                    }
                }
            }

            GuidedStep.NOT_FOUND -> {
                item {
                    StepPill("NO MATCH")
                }
                item {
                    GlowCard(
                        modifier = Modifier.fillMaxWidth(),
                        borderColor = PrColors.Amber.copy(alpha = 0.3f),
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "No signal worked",
                                style = MaterialTheme.typography.titleLarge,
                                color = PrColors.TextPrimary,
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "We tried every matching signal in the built-in library. This library covers Samsung, LG and Sony TVs, plus 15 air-conditioner models. You can capture or paste a new signal with the advanced tools.",
                                style = MaterialTheme.typography.bodySmall,
                                color = PrColors.TextSecondary,
                            )
                            Spacer(Modifier.height(14.dp))
                            PrimaryButton(
                                text = "Open advanced capture",
                                onClick = { viewModel.navigate(Screen.Learn) },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Spacer(Modifier.height(10.dp))
                            SecondaryButton(
                                text = "Try another brand",
                                onClick = {
                                    testedPresetId = null
                                    candidateIndex = 0
                                    stepName = GuidedStep.BRAND.name
                                },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Spacer(Modifier.height(10.dp))
                            SecondaryButton(
                                text = "Choose another device",
                                onClick = {
                                    categoryName = null
                                    brand = null
                                    candidateIndex = 0
                                    testedPresetId = null
                                    stepName = GuidedStep.DEVICE.name
                                },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StepPill(text: String) {
    Pill(
        text = text,
        color = PrColors.Cyan,
        background = PrColors.CyanSoft,
    )
}

@Composable
private fun GuidedTestOutcome(
    result: TransmissionUi,
    deviceLabel: String,
    onYes: () -> Unit,
    onNo: () -> Unit,
) {
    val outcome = result.outcome
    val (pillText, pillColor, pillBackground) = when (outcome) {
        is TransmitOutcome.Sent -> when (outcome.mode) {
            TransmitMode.BUILT_IN -> Triple("Sent · blaster", PrColors.Green, PrColors.GreenSoft)
            TransmitMode.BRIDGE -> Triple("Sent · bridge", PrColors.Cyan, PrColors.CyanSoft)
        }
        is TransmitOutcome.Preview -> Triple("Preview only", PrColors.Amber, PrColors.AmberSoft)
        is TransmitOutcome.Failed -> Triple("Not sent", PrColors.Red, PrColors.RedSoft)
    }
    val message = when (outcome) {
        is TransmitOutcome.Sent -> when (outcome.mode) {
            TransmitMode.BUILT_IN -> "Sent through the phone's IR blaster."
            TransmitMode.BRIDGE -> "Sent through the Wi-Fi IR bridge."
        }
        is TransmitOutcome.Preview -> outcome.reason
        is TransmitOutcome.Failed -> outcome.message
    }

    GlowCard(
        modifier = Modifier.fillMaxWidth(),
        borderColor = pillColor.copy(alpha = 0.3f),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Pill(text = pillText, color = pillColor, background = pillBackground)
            Spacer(Modifier.height(8.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = PrColors.TextSecondary,
            )
            if (outcome is TransmitOutcome.Sent) {
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "Did your $deviceLabel respond?",
                    style = MaterialTheme.typography.titleMedium,
                    color = PrColors.TextPrimary,
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    PrimaryButton(
                        text = "Yes, save",
                        onClick = onYes,
                        modifier = Modifier.weight(1f),
                    )
                    SecondaryButton(
                        text = "No, try next",
                        onClick = onNo,
                        modifier = Modifier.weight(1f),
                    )
                }
            } else {
                Spacer(Modifier.height(12.dp))
                SecondaryButton(
                    text = "No, try next",
                    onClick = onNo,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

private fun deviceName(category: DeviceCategory?): String = when (category) {
    DeviceCategory.TV -> "TV"
    DeviceCategory.AC -> "air conditioner"
    DeviceCategory.AUDIO -> "audio device"
    DeviceCategory.PROJECTOR -> "projector"
    DeviceCategory.FAN -> "fan"
    else -> "device"
}

private fun testInstruction(category: DeviceCategory): String = when (category) {
    DeviceCategory.TV -> "Point the phone at your TV, send the test signal, and watch for the TV to turn on or off."
    DeviceCategory.AC -> "Make sure the air conditioner is on first. Point the phone at it and send the test signal; it should beep and then turn off. A beep alone does not mean the remote is matched."
    else -> "Point the phone at the device and watch for a response."
}
