package com.powerremote.app.ui

import android.app.Activity
import android.content.Intent
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.provider.Settings
import androidx.activity.ComponentActivity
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Nfc
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.powerremote.app.nfc.NfcAccess
import com.powerremote.app.nfc.NfcRecordPreview
import com.powerremote.app.nfc.NfcTagReader
import com.powerremote.app.nfc.NfcTagSummary

private const val NFC_READER_FLAGS =
    NfcAdapter.FLAG_READER_NFC_A or
        NfcAdapter.FLAG_READER_NFC_B or
        NfcAdapter.FLAG_READER_NFC_F or
        NfcAdapter.FLAG_READER_NFC_V or
        NfcAdapter.FLAG_READER_NFC_BARCODE

@Composable
fun NfcScreen(ui: UiState) {
    val context = LocalContext.current
    val activity = context as? ComponentActivity
    val adapter = remember { NfcAccess.adapter(context) }
    val hardwareAvailable = ui.nfcHardwareAvailable && adapter != null
    var nfcEnabled by remember { mutableStateOf(NfcAccess.isEnabled(adapter)) }
    var scannedTag by remember { mutableStateOf<NfcTagSummary?>(null) }
    var scanError by remember { mutableStateOf<String?>(null) }

    val readerCallback = remember(activity) {
        NfcAdapter.ReaderCallback { tag: Tag ->
            val result = runCatching { NfcTagReader.read(tag) }
            activity?.runOnUiThread {
                result
                    .onSuccess { summary ->
                        scannedTag = summary
                        scanError = null
                    }
                    .onFailure {
                        scanError = "Couldn't read that NFC tag. Try holding it still for a moment."
                    }
            }
        }
    }

    fun syncReaderMode() {
        val enabledNow = hardwareAvailable && NfcAccess.isEnabled(adapter)
        nfcEnabled = enabledNow
        val currentActivity = activity ?: return
        val currentAdapter = adapter ?: return
        runCatching {
            if (enabledNow) {
                currentAdapter.enableReaderMode(currentActivity, readerCallback, NFC_READER_FLAGS, null)
            } else {
                currentAdapter.disableReaderMode(currentActivity)
            }
        }.onFailure {
            scanError = "Couldn't start the NFC reader. Check NFC settings and try again."
        }
    }

    DisposableEffect(activity, adapter, hardwareAvailable, readerCallback) {
        val lifecycle = activity?.lifecycle
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> syncReaderMode()
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_DESTROY -> {
                    runCatching { activity?.let { adapter?.disableReaderMode(it) } }
                }
                else -> Unit
            }
        }
        lifecycle?.addObserver(observer)
        syncReaderMode()
        onDispose {
            lifecycle?.removeObserver(observer)
            runCatching { activity?.let { adapter?.disableReaderMode(it) } }
        }
    }

    val openNfcSettings: () -> Unit = {
        val nfcSettings = Intent(Settings.ACTION_NFC_SETTINGS)
        runCatching {
            context.startActivity(nfcSettings)
        }.onFailure {
            runCatching { context.startActivity(Intent(Settings.ACTION_WIRELESS_SETTINGS)) }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        item {
            ScreenHeader(
                title = "NFC",
                subtitle = "Read NFC tags and stickers",
            )
        }
        item {
            NfcStatusCard(
                hardwareAvailable = hardwareAvailable,
                enabled = nfcEnabled,
                onOpenSettings = openNfcSettings,
            )
        }
        scanError?.let { message ->
            item {
                ErrorBanner(
                    text = message,
                    actionLabel = "Dismiss",
                    onAction = { scanError = null },
                )
            }
        }
        scannedTag?.let { tag ->
            item {
                NfcTagCard(
                    tag = tag,
                    onClear = { scannedTag = null },
                )
            }
        }
        item {
            NfcHelpCard()
        }
    }
}

@Composable
private fun NfcStatusCard(
    hardwareAvailable: Boolean,
    enabled: Boolean,
    onOpenSettings: () -> Unit,
) {
    val accent = when {
        !hardwareAvailable -> PrColors.TextMuted
        !enabled -> PrColors.Amber
        else -> PrColors.Green
    }
    val pill = when {
        !hardwareAvailable -> "No hardware"
        !enabled -> "NFC off"
        else -> "Reader active"
    }
    val title = when {
        !hardwareAvailable -> "NFC hardware not available"
        !enabled -> "NFC is turned off"
        else -> "Ready to scan"
    }
    val description = when {
        !hardwareAvailable -> "This device doesn't have NFC hardware."
        !enabled -> "Turn on NFC to read tags. PowerRemote only reads NDEF text, links and MIME records."
        else -> "Hold an NFC tag near the back of the phone. The last tag you scan appears below."
    }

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
                    Icon(
                        imageVector = Icons.Rounded.Nfc,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(27.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Pill(text = pill, color = accent, background = accent.copy(alpha = 0.13f))
                    Spacer(Modifier.height(5.dp))
                    Text(
                        text = title,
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
            if (hardwareAvailable && !enabled) {
                Spacer(Modifier.height(14.dp))
                PrimaryButton(
                    text = "Open NFC settings",
                    onClick = onOpenSettings,
                    icon = Icons.Rounded.Nfc,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun NfcTagCard(
    tag: NfcTagSummary,
    onClear: () -> Unit,
) {
    GlowCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        borderColor = PrColors.Cyan.copy(alpha = 0.3f),
        contentPadding = PaddingValues(18.dp),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Tag scanned",
                    style = MaterialTheme.typography.titleLarge,
                    color = PrColors.TextPrimary,
                    modifier = Modifier.weight(1f),
                )
                Pill(
                    text = if (tag.hasNdefMessage) "NDEF" else "No NDEF",
                    color = if (tag.hasNdefMessage) PrColors.Cyan else PrColors.TextMuted,
                    background = if (tag.hasNdefMessage) PrColors.CyanSoft else PrColors.SurfaceRaised,
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = "UID: ${tag.uid.ifBlank { "unavailable" }}",
                style = MaterialTheme.typography.labelSmall,
                color = PrColors.TextMuted,
                fontFamily = FontFamily.Monospace,
            )
            if (tag.technologies.isNotEmpty()) {
                Spacer(Modifier.height(3.dp))
                Text(
                    text = "Technologies: ${tag.technologies.joinToString(", ")}",
                    style = MaterialTheme.typography.labelSmall,
                    color = PrColors.TextMuted,
                )
            }
            Spacer(Modifier.height(12.dp))
            if (tag.records.isEmpty()) {
                Text(
                    text = "No NDEF message was found. This tag may use a proprietary or encrypted format.",
                    style = MaterialTheme.typography.bodySmall,
                    color = PrColors.TextSecondary,
                )
            } else {
                tag.records.forEachIndexed { index, record ->
                    if (index > 0) Spacer(Modifier.height(8.dp))
                    NfcRecordCard(record)
                }
            }
            Spacer(Modifier.height(12.dp))
            SecondaryButton(
                text = "Clear",
                onClick = onClear,
            )
        }
    }
}

@Composable
private fun NfcRecordCard(record: NfcRecordPreview) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(PrColors.SurfaceRaised.copy(alpha = 0.55f))
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Text(
            text = record.title,
            style = MaterialTheme.typography.labelSmall,
            color = PrColors.Cyan,
        )
        Spacer(Modifier.height(3.dp))
        SelectionContainer {
            Text(
                text = record.value,
                style = MaterialTheme.typography.bodyMedium,
                color = PrColors.TextPrimary,
            )
        }
    }
}

@Composable
private fun NfcHelpCard() {
    GlowCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(18.dp),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "How the NFC reader works",
                style = MaterialTheme.typography.titleMedium,
                color = PrColors.TextPrimary,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "1  Hold an NFC tag against the back of the phone.\n2  Keep it still for a moment.\n3  The tag's NDEF text, links and MIME records appear above.",
                style = MaterialTheme.typography.bodySmall,
                color = PrColors.TextSecondary,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = "The reader is read-only: PowerRemote never writes to or erases NFC tags. Some tags are encrypted or use proprietary formats and may not expose readable data.",
                style = MaterialTheme.typography.bodySmall,
                color = PrColors.TextMuted,
            )
        }
    }
}
