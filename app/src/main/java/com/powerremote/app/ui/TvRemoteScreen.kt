package com.powerremote.app.ui

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Input
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.VolumeDown
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.powerremote.app.data.TvDevice
import com.powerremote.app.tv.TvAppShortcut
import com.powerremote.app.tv.TvAppShortcuts
import com.powerremote.app.tv.TvConnectionStatus
import com.powerremote.app.tv.TvKeys
import kotlinx.coroutines.delay

@Composable
fun TvRemoteScreen(
    ui: UiState,
    tvId: String,
    viewModel: AppViewModel,
) {
    val tv = ui.app.tvs.firstOrNull { it.id == tvId }
    if (tv == null) {
        MissingTvScreen(onBack = viewModel::back)
        return
    }
    LaunchedEffect(tvId) {
        viewModel.connectTv(tvId)
    }
    val session = if (ui.tvSession.tvId == tvId) ui.tvSession else TvSessionUi(tvId = tvId)
    val (statusLabel, statusColor) = tvStatusLabel(ui, tvId)
    val connecting = session.status == TvConnectionStatus.CONNECTING
    val connected = session.status == TvConnectionStatus.CONNECTED
    val canControl = connected || connecting
    var text by rememberSaveable { mutableStateOf("") }
    val sendText = {
        if (viewModel.sendTvText(text)) {
            text = ""
        }
    }
    val deviceSubtitle = listOf(tv.vendor, tv.model)
        .filter { it.isNotBlank() }
        .joinToString(" ")
        .ifBlank { "Android TV" }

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
                title = tv.name,
                subtitle = "$deviceSubtitle · Wi-Fi remote",
                onBack = viewModel::back,
                trailing = {
                    if (session.status == TvConnectionStatus.ERROR || session.status == TvConnectionStatus.DISCONNECTED) {
                        CircleIconButton(
                            icon = Icons.Rounded.Refresh,
                            contentDescription = "Reconnect",
                            onClick = { viewModel.reconnectTv(tvId) },
                        )
                    } else {
                        Pill(
                            text = statusLabel,
                            color = statusColor,
                            background = statusColor.copy(alpha = 0.12f),
                            leadingIcon = Icons.Rounded.Wifi,
                        )
                    }
                },
            )
        }
        if (connecting) {
            item { ConnectingCard(tv.host) }
        }
        if (session.status == TvConnectionStatus.ERROR) {
            item {
                ErrorBanner(
                    text = session.error ?: "Couldn't reach the TV. Make sure it is on and on the same Wi-Fi.",
                    actionLabel = "Reconnect",
                    onAction = { viewModel.reconnectTv(tvId) },
                )
            }
        }
        if (session.status == TvConnectionStatus.DISCONNECTED) {
            item {
                InfoBanner(
                    text = "The remote session is closed. Reconnect to control ${tv.name}.",
                    icon = Icons.Rounded.Wifi,
                    color = PrColors.Cyan,
                    background = PrColors.CyanSoft.copy(alpha = 0.75f),
                    actionLabel = "Connect",
                    onAction = { viewModel.reconnectTv(tvId) },
                )
            }
        }
        item {
            TvRemotePadCard(
                session = session,
                enabled = canControl,
                onKey = viewModel::sendTvKey,
            )
        }
        item {
            TvAppsCard(enabled = canControl, onLaunch = viewModel::launchTvApp)
        }
        item {
            TvKeyboardCard(
                text = text,
                enabled = canControl,
                onTextChange = { text = it },
                onSend = sendText,
            )
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Wifi, contentDescription = null, tint = PrColors.TextMuted, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Direct session · ${tv.host}:6466 · Android TV Remote v2",
                    style = MaterialTheme.typography.labelSmall,
                    color = PrColors.TextMuted,
                )
            }
        }
    }
}

@Composable
private fun MissingTvScreen(onBack: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(20.dp),
    ) {
        ScreenHeader(title = "TV not found", onBack = onBack)
        Spacer(Modifier.height(24.dp))
        GlowCard(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "This TV is no longer paired. Go back and pair it again from the Android TV tab.",
                style = MaterialTheme.typography.bodyMedium,
                color = PrColors.TextSecondary,
            )
        }
    }
}

@Composable
private fun ConnectingCard(host: String) {
    GlowCard(modifier = Modifier.fillMaxWidth(), borderColor = PrColors.Amber.copy(alpha = 0.3f), contentPadding = PaddingValues(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(modifier = Modifier.size(22.dp), color = PrColors.Amber, strokeWidth = 2.5.dp)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("Connecting to $host…", style = MaterialTheme.typography.titleMedium, color = PrColors.TextPrimary)
                Text("Negotiating the secure remote session. Buttons will start working in a moment.", style = MaterialTheme.typography.bodySmall, color = PrColors.TextMuted)
            }
        }
    }
}

@Composable
private fun TvRemotePadCard(
    session: TvSessionUi,
    enabled: Boolean,
    onKey: (Int) -> Unit,
) {
    GlowCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(30.dp),
        borderColor = PrColors.Border,
        brush = Brush.verticalGradient(listOf(Color(0xFF121E30), Color(0xFF0A111C))),
        contentPadding = PaddingValues(16.dp),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                LabeledKey(
                    icon = Icons.Rounded.PowerSettingsNew,
                    label = "Power",
                    tint = PrColors.Red,
                    background = PrColors.RedSoft,
                    enabled = enabled,
                ) { onKey(TvKeys.POWER) }
                LabeledKey(
                    icon = Icons.Rounded.VolumeOff,
                    label = "Mute",
                    enabled = enabled,
                ) { onKey(TvKeys.MUTE) }
                LabeledKey(
                    icon = Icons.Rounded.Home,
                    label = "Home",
                    tint = PrColors.Cyan,
                    enabled = enabled,
                ) { onKey(TvKeys.HOME) }
                LabeledKey(
                    icon = Icons.Rounded.Input,
                    label = "Input",
                    enabled = enabled,
                ) { onKey(TvKeys.TV_INPUT) }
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
                    Rocker(
                        label = "VOL",
                        topIcon = Icons.Rounded.VolumeUp,
                        topDescription = "Volume up",
                        onTop = { onKey(TvKeys.VOLUME_UP) },
                        bottomIcon = Icons.Rounded.VolumeDown,
                        bottomDescription = "Volume down",
                        onBottom = { onKey(TvKeys.VOLUME_DOWN) },
                        enabled = enabled,
                        modifier = Modifier.width(sideWidth),
                    )
                    Spacer(Modifier.width(spacing))
                    DPad(size = padSize, enabled = enabled, onKey = onKey)
                    Spacer(Modifier.width(spacing))
                    Rocker(
                        label = "CH",
                        topIcon = Icons.Rounded.KeyboardArrowUp,
                        topDescription = "Channel up",
                        onTop = { onKey(TvKeys.CHANNEL_UP) },
                        bottomIcon = Icons.Rounded.KeyboardArrowDown,
                        bottomDescription = "Channel down",
                        onBottom = { onKey(TvKeys.CHANNEL_DOWN) },
                        enabled = enabled,
                        modifier = Modifier.width(sideWidth),
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            VolumeReadout(session = session)
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CircleIconButton(
                    icon = Icons.Rounded.ArrowBack,
                    contentDescription = "Back",
                    onClick = { onKey(TvKeys.BACK) },
                    size = 42.dp,
                    enabled = enabled,
                )
                CircleIconButton(
                    icon = Icons.Rounded.Home,
                    contentDescription = "Home",
                    onClick = { onKey(TvKeys.HOME) },
                    size = 42.dp,
                    enabled = enabled,
                )
                CircleIconButton(
                    icon = Icons.Rounded.Menu,
                    contentDescription = "Menu",
                    onClick = { onKey(TvKeys.MENU) },
                    size = 42.dp,
                    enabled = enabled,
                )
                CircleIconButton(
                    icon = Icons.Rounded.PlayArrow,
                    contentDescription = "Play or pause",
                    onClick = { onKey(TvKeys.MEDIA_PLAY_PAUSE) },
                    size = 42.dp,
                    tint = PrColors.Cyan,
                    background = PrColors.CyanSoft,
                    borderColor = PrColors.Cyan.copy(alpha = 0.25f),
                    enabled = enabled,
                )
                CircleIconButton(
                    icon = Icons.Rounded.FastRewind,
                    contentDescription = "Rewind",
                    onClick = { onKey(TvKeys.MEDIA_REWIND) },
                    size = 42.dp,
                    enabled = enabled,
                )
                CircleIconButton(
                    icon = Icons.Rounded.FastForward,
                    contentDescription = "Fast forward",
                    onClick = { onKey(TvKeys.MEDIA_FAST_FORWARD) },
                    size = 42.dp,
                    enabled = enabled,
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = if (enabled) "Hold volume or channel to repeat · D-pad responds to quick taps" else "Controls unlock when the TV session is ready",
                style = MaterialTheme.typography.labelSmall,
                color = PrColors.TextMuted,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun LabeledKey(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    tint: Color = PrColors.TextPrimary,
    background: Color = PrColors.SurfaceRaised,
    onClick: () -> Unit,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(CircleShape)
                .background(if (enabled) background else PrColors.Surface)
                .border(1.dp, if (enabled) tint.copy(alpha = 0.18f) else PrColors.Border.copy(alpha = 0.6f), CircleShape)
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (enabled) tint else PrColors.TextMuted,
                modifier = Modifier.size(24.dp),
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = if (enabled) PrColors.TextSecondary else PrColors.TextMuted)
    }
}

@Composable
private fun DPad(
    size: Dp,
    enabled: Boolean,
    onKey: (Int) -> Unit,
) {
    val dirSize = size * 0.28f
    val edge = size * 0.03f
    val iconSize = dirSize * 0.62f
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(Brush.radialGradient(listOf(Color(0xFF18273C), Color(0xFF0A121E))))
            .border(1.dp, PrColors.BorderStrong, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        DPadArrow(
            icon = Icons.Rounded.KeyboardArrowUp,
            description = "Up",
            enabled = enabled,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = edge)
                .size(dirSize),
            iconSize = iconSize,
        ) { onKey(TvKeys.DPAD_UP) }
        DPadArrow(
            icon = Icons.Rounded.KeyboardArrowDown,
            description = "Down",
            enabled = enabled,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = edge)
                .size(dirSize),
            iconSize = iconSize,
        ) { onKey(TvKeys.DPAD_DOWN) }
        DPadArrow(
            icon = Icons.Rounded.KeyboardArrowLeft,
            description = "Left",
            enabled = enabled,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = edge)
                .size(dirSize),
            iconSize = iconSize,
        ) { onKey(TvKeys.DPAD_LEFT) }
        DPadArrow(
            icon = Icons.Rounded.KeyboardArrowRight,
            description = "Right",
            enabled = enabled,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = edge)
                .size(dirSize),
            iconSize = iconSize,
        ) { onKey(TvKeys.DPAD_RIGHT) }
        Box(
            modifier = Modifier
                .size(size * 0.37f)
                .clip(CircleShape)
                .background(
                    if (enabled) {
                        Brush.linearGradient(listOf(PrColors.Cyan, Color(0xFF2AA7D8)))
                    } else {
                        Brush.linearGradient(listOf(PrColors.SurfaceRaised, PrColors.Surface))
                    },
                )
                .clickable(enabled = enabled, role = Role.Button) { onKey(TvKeys.DPAD_CENTER) },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "OK",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = if (enabled) PrColors.OnAccent else PrColors.TextMuted,
            )
        }
    }
}

@Composable
private fun DPadArrow(
    icon: ImageVector,
    description: String,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    iconSize: Dp,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .clip(CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = if (enabled) PrColors.TextPrimary else PrColors.TextMuted,
            modifier = Modifier.size(iconSize),
        )
    }
}

@Composable
private fun Rocker(
    label: String,
    topIcon: ImageVector,
    topDescription: String,
    onTop: () -> Unit,
    bottomIcon: ImageVector,
    bottomDescription: String,
    onBottom: () -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        RepeatKeyButton(
            icon = topIcon,
            contentDescription = topDescription,
            enabled = enabled,
            onClick = onTop,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = PrColors.TextMuted,
            letterSpacing = 1.sp,
            modifier = Modifier.padding(vertical = 6.dp),
        )
        RepeatKeyButton(
            icon = bottomIcon,
            contentDescription = bottomDescription,
            enabled = enabled,
            onClick = onBottom,
        )
    }
}

@Composable
private fun RepeatKeyButton(
    icon: ImageVector,
    contentDescription: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val currentOnClick by rememberUpdatedState(onClick)
    LaunchedEffect(pressed, enabled) {
        if (pressed && enabled) {
            delay(420)
            while (true) {
                currentOnClick()
                delay(150)
            }
        }
    }
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(if (enabled) PrColors.SurfaceRaised else PrColors.Surface)
            .border(1.dp, if (enabled) PrColors.BorderStrong else PrColors.Border.copy(alpha = 0.5f), CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (enabled) PrColors.TextPrimary else PrColors.TextMuted,
            modifier = Modifier.size(26.dp),
        )
    }
}

@Composable
private fun VolumeReadout(session: TvSessionUi) {
    val max = session.volumeMax
    val level = session.volumeLevel
    if (max == null || level == null || max <= 0) {
        Text(
            text = if (session.status == TvConnectionStatus.CONNECTED) "This TV doesn't report volume back to the remote." else "Volume feedback appears here once the TV answers.",
            style = MaterialTheme.typography.labelSmall,
            color = PrColors.TextMuted,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center,
        )
        return
    }
    val muted = session.muted == true
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = if (muted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
            contentDescription = if (muted) "Muted" else "Volume",
            tint = if (muted) PrColors.Red else PrColors.Cyan,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(10.dp))
        LinearProgressIndicator(
            progress = { (level.toFloat() / max.toFloat()).coerceIn(0f, 1f) },
            modifier = Modifier
                .weight(1f)
                .height(6.dp)
                .clip(CircleShape),
            color = if (muted) PrColors.Red else PrColors.Cyan,
            trackColor = PrColors.SurfaceRaised,
            strokeCap = StrokeCap.Round,
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = if (muted) "Muted · $level/$max" else "Volume $level/$max",
            style = MaterialTheme.typography.labelSmall,
            color = PrColors.TextSecondary,
        )
    }
}

@Composable
private fun TvAppsCard(
    enabled: Boolean,
    onLaunch: (String, String) -> Unit,
) {
    GlowCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(start = 16.dp, end = 8.dp, top = 16.dp, bottom = 14.dp),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.padding(end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Open an app", style = MaterialTheme.typography.titleMedium, color = PrColors.TextPrimary)
                    Text("Sent as an app link to the TV", style = MaterialTheme.typography.bodySmall, color = PrColors.TextMuted)
                }
                Pill(text = "Quick launch", color = PrColors.Violet, background = PrColors.VioletSoft)
            }
            Spacer(Modifier.height(12.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(TvAppShortcuts, key = { it.name }) { app ->
                    AppShortcutTile(
                        app = app,
                        enabled = enabled,
                        onClick = { onLaunch(app.name, app.link) },
                    )
                }
            }
        }
    }
}

@Composable
private fun AppShortcutTile(
    app: TvAppShortcut,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val accent = Color(app.accent)
    Column(
        modifier = Modifier
            .width(82.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(RoundedCornerShape(17.dp))
                .background(accent.copy(alpha = if (enabled) 0.18f else 0.07f))
                .border(1.dp, accent.copy(alpha = if (enabled) 0.32f else 0.12f), RoundedCornerShape(17.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = app.monogram,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = if (enabled) accent else accent.copy(alpha = 0.4f),
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = app.name,
            style = MaterialTheme.typography.labelSmall,
            color = if (enabled) PrColors.TextSecondary else PrColors.TextMuted,
            maxLines = 2,
            textAlign = TextAlign.Center,
            lineHeight = 13.sp,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun TvKeyboardCard(
    text: String,
    enabled: Boolean,
    onTextChange: (String) -> Unit,
    onSend: () -> Unit,
) {
    GlowCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(PrColors.CyanSoft),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Keyboard, contentDescription = null, tint = PrColors.Cyan, modifier = Modifier.size(19.dp))
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("TV keyboard", style = MaterialTheme.typography.titleMedium, color = PrColors.TextPrimary)
                    Text("Type on your phone, send to the TV's text field", style = MaterialTheme.typography.bodySmall, color = PrColors.TextMuted)
                }
            }
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = text,
                onValueChange = onTextChange,
                modifier = Modifier.fillMaxWidth(),
                enabled = enabled,
                singleLine = true,
                placeholder = { Text("Search, password, or any text…") },
                shape = RoundedCornerShape(16.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { onSend() }),
                trailingIcon = {
                    CircleIconButton(
                        icon = Icons.Rounded.Send,
                        contentDescription = "Send text to TV",
                        onClick = onSend,
                        enabled = enabled && text.isNotBlank(),
                        tint = PrColors.Cyan,
                        background = PrColors.CyanSoft,
                        borderColor = PrColors.Cyan.copy(alpha = 0.25f),
                        size = 38.dp,
                        iconSize = 17.dp,
                    )
                },
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Open a text field on the TV first, then send. Some TVs show a \"keyboard on phone\" prompt.",
                style = MaterialTheme.typography.labelSmall,
                color = PrColors.TextMuted,
            )
        }
    }
}
