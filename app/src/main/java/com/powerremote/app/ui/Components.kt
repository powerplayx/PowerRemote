package com.powerremote.app.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Input
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.SettingsRemote
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VolumeDown
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.powerremote.app.data.ButtonKind
import com.powerremote.app.data.DeviceCategory
import com.powerremote.app.ir.TransmitMode
import com.powerremote.app.ir.TransmitOutcome
import java.util.Locale
import kotlin.math.sqrt

/** Layered dark gradient with two soft light blooms; used behind every screen. */
@Composable
fun PrBackground(content: @Composable () -> Unit) {
    val topColor = PrColors.BackgroundTop
    val middleColor = PrColors.Ink
    val bottomColor = PrColors.BackgroundBottom
    val glowCyan = PrColors.Cyan
    val glowAmber = PrColors.Amber
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    0f to topColor,
                    0.45f to middleColor,
                    1f to bottomColor,
                ),
            ),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(glowCyan.copy(alpha = 0.16f), Color.Transparent),
                    center = Offset(size.width * 0.88f, size.height * 0.02f),
                    radius = size.width * 0.72f,
                ),
                radius = size.width * 0.72f,
                center = Offset(size.width * 0.88f, size.height * 0.02f),
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(glowAmber.copy(alpha = 0.05f), Color.Transparent),
                    center = Offset(size.width * 0.05f, size.height * 0.46f),
                    radius = size.width * 0.6f,
                ),
                radius = size.width * 0.6f,
                center = Offset(size.width * 0.05f, size.height * 0.46f),
            )
        }
        content()
    }
}

@Composable
fun GlowCard(
    modifier: Modifier = Modifier,
    shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(24.dp),
    borderColor: Color = PrColors.Border,
    brush: Brush? = null,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(18.dp),
    content: @Composable BoxScope.() -> Unit,
) {
    val background = brush ?: Brush.verticalGradient(listOf(PrColors.SurfaceAlt, PrColors.Surface))
    val clickableModifier = if (onClick != null) {
        Modifier.clickable(role = Role.Button, onClick = onClick)
    } else {
        Modifier
    }
    Box(
        modifier = modifier
            .clip(shape)
            .background(background)
            .border(1.dp, borderColor, shape)
            .then(clickableModifier)
            .padding(contentPadding),
        content = content,
    )
}

/** In-app mark mirroring the adaptive launcher icon: signal arcs over a remote. */
@Composable
fun BrandMark(modifier: Modifier = Modifier, size: Dp = 44.dp) {
    val markCyan = PrColors.Cyan
    val markBlue = PrColors.BrandEnd
    val markAmber = PrColors.Amber
    val markInk = PrColors.Ink
    val markViolet = PrColors.Violet
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(Brush.linearGradient(listOf(markCyan, markBlue))),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = this.size.width
            val h = this.size.height
            val arcStroke = w * 0.075f
            drawArc(
                color = markAmber,
                startAngle = 200f,
                sweepAngle = 140f,
                useCenter = false,
                topLeft = Offset(w * 0.17f, h * 0.10f),
                size = Size(w * 0.66f, h * 0.66f),
                style = Stroke(width = arcStroke, cap = StrokeCap.Round),
            )
            drawArc(
                color = markInk,
                startAngle = 200f,
                sweepAngle = 140f,
                useCenter = false,
                topLeft = Offset(w * 0.28f, h * 0.21f),
                size = Size(w * 0.44f, h * 0.44f),
                style = Stroke(width = arcStroke * 0.85f, cap = StrokeCap.Round),
            )
            drawRoundRect(
                color = markInk,
                topLeft = Offset(w * 0.35f, h * 0.34f),
                size = Size(w * 0.30f, h * 0.50f),
                cornerRadius = CornerRadius(w * 0.08f, w * 0.08f),
            )
            drawCircle(
                color = markCyan,
                radius = w * 0.065f,
                center = Offset(w * 0.50f, h * 0.53f),
                style = Stroke(width = w * 0.03f),
            )
            drawCircle(
                color = markAmber,
                radius = w * 0.028f,
                center = Offset(w * 0.50f, h * 0.53f),
            )
            drawCircle(
                color = markCyan,
                radius = w * 0.022f,
                center = Offset(w * 0.45f, h * 0.72f),
            )
            drawCircle(
                color = markViolet,
                radius = w * 0.022f,
                center = Offset(w * 0.55f, h * 0.72f),
            )
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = PrColors.TextPrimary,
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = PrColors.TextMuted,
                )
            }
        }
        if (actionLabel != null && onAction != null) {
            TextButton(
                onClick = onAction,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
            ) {
                Text(actionLabel, color = PrColors.Cyan, style = MaterialTheme.typography.labelLarge)
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = PrColors.Cyan,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
fun ScreenHeader(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            CircleIconButton(
                icon = Icons.Rounded.ArrowBack,
                contentDescription = "Back",
                onClick = onBack,
            )
            Spacer(Modifier.width(12.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                color = PrColors.TextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = PrColors.TextMuted,
                )
            }
        }
        trailing()
    }
}

@Composable
fun Pill(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = PrColors.TextSecondary,
    background: Color = color.copy(alpha = 0.12f),
    leadingIcon: ImageVector? = null,
    maxLines: Int = 1,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(100.dp))
            .background(background)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(14.dp),
            )
        }
        Text(
            text = text,
            color = color,
            style = MaterialTheme.typography.labelMedium,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun categoryAccent(category: DeviceCategory): Color = when (category) {
    DeviceCategory.TV -> PrColors.Cyan
    DeviceCategory.AC -> Color(0xFF7DD3FC)
    DeviceCategory.AUDIO -> PrColors.Amber
    DeviceCategory.PROJECTOR -> PrColors.Violet
    DeviceCategory.FAN -> PrColors.Green
    DeviceCategory.CUSTOM -> PrColors.TextSecondary
}

@Composable
fun CategoryIcon(
    category: DeviceCategory,
    modifier: Modifier = Modifier,
    size: Dp = 46.dp,
    emphasized: Boolean = false,
) {
    val accent = categoryAccent(category)
    val icon: ImageVector = when (category) {
        DeviceCategory.TV -> Icons.Rounded.Tv
        DeviceCategory.AC -> Icons.Rounded.AcUnit
        DeviceCategory.AUDIO -> Icons.Rounded.Speaker
        DeviceCategory.PROJECTOR -> Icons.Rounded.Videocam
        DeviceCategory.FAN -> Icons.Rounded.Air
        DeviceCategory.CUSTOM -> Icons.Rounded.SettingsRemote
    }
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.3f))
            .background(
                if (emphasized) {
                    Brush.linearGradient(listOf(accent.copy(alpha = 0.34f), accent.copy(alpha = 0.12f)))
                } else {
                    Brush.linearGradient(listOf(accent.copy(alpha = 0.18f), accent.copy(alpha = 0.07f)))
                },
            )
            .border(1.dp, accent.copy(alpha = 0.28f), RoundedCornerShape(size * 0.3f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(size * 0.48f),
        )
    }
}

fun kindIcon(kind: ButtonKind): ImageVector = when (kind) {
    ButtonKind.POWER, ButtonKind.AC_OFF -> Icons.Rounded.PowerSettingsNew
    ButtonKind.MUTE -> Icons.Rounded.VolumeOff
    ButtonKind.VOL_UP -> Icons.Rounded.VolumeUp
    ButtonKind.VOL_DOWN -> Icons.Rounded.VolumeDown
    ButtonKind.CH_UP -> Icons.Rounded.KeyboardArrowUp
    ButtonKind.CH_DOWN -> Icons.Rounded.KeyboardArrowDown
    ButtonKind.DPAD_UP -> Icons.Rounded.ArrowUpward
    ButtonKind.DPAD_DOWN -> Icons.Rounded.ArrowDownward
    ButtonKind.DPAD_LEFT -> Icons.Rounded.ArrowBack
    ButtonKind.DPAD_RIGHT -> Icons.Rounded.ArrowForward
    ButtonKind.OK -> Icons.Rounded.Check
    ButtonKind.BACK -> Icons.Rounded.ArrowBack
    ButtonKind.HOME -> Icons.Rounded.Home
    ButtonKind.MENU -> Icons.Rounded.Menu
    ButtonKind.SOURCE -> Icons.Rounded.Input
    ButtonKind.GUIDE -> Icons.Rounded.MenuBook
    ButtonKind.INFO -> Icons.Rounded.Info
    ButtonKind.EXIT -> Icons.Rounded.Close
    ButtonKind.PLAY -> Icons.Rounded.PlayArrow
    ButtonKind.PAUSE -> Icons.Rounded.Pause
    ButtonKind.PLAY_PAUSE -> Icons.Rounded.PlayArrow
    ButtonKind.REWIND -> Icons.Rounded.FastRewind
    ButtonKind.FAST_FORWARD -> Icons.Rounded.FastForward
    ButtonKind.STOP -> Icons.Rounded.Stop
    ButtonKind.PREV -> Icons.Rounded.SkipPrevious
    ButtonKind.NEXT -> Icons.Rounded.SkipNext
    ButtonKind.AC_DRY -> Icons.Rounded.WaterDrop
    ButtonKind.AC_COOL_HI, ButtonKind.AC_COOL_LO -> Icons.Rounded.AcUnit
    ButtonKind.AC_HEAT_HI, ButtonKind.AC_HEAT_LO -> Icons.Rounded.LocalFireDepartment
    ButtonKind.LEARNED -> Icons.Rounded.Sensors
}

@Composable
fun StatusDot(
    color: Color,
    modifier: Modifier = Modifier,
    pulsing: Boolean = false,
    size: Dp = 8.dp,
) {
    val alpha = if (pulsing) {
        val transition = rememberInfiniteTransition(label = "status-dot")
        val animated by transition.animateFloat(
            initialValue = 0.35f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(animation = tween(750), repeatMode = RepeatMode.Reverse),
            label = "status-dot-alpha",
        )
        animated
    } else {
        1f
    }
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(color.copy(alpha = alpha)),
    )
}

@Composable
fun IrWaveform(
    pattern: List<Int>,
    modifier: Modifier = Modifier,
    activeColor: Color = PrColors.Cyan,
    idleColor: Color = PrColors.BorderStrong,
) {
    Canvas(modifier = modifier) {
        val shown = pattern.take(96)
        if (shown.isEmpty()) {
            drawLine(
                color = idleColor,
                start = Offset(0f, size.height / 2f),
                end = Offset(size.width, size.height / 2f),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round,
            )
            return@Canvas
        }
        val weights = shown.map { sqrt(it.coerceAtLeast(20).toFloat()) }
        val total = weights.sum().coerceAtLeast(1f)
        val gap = 1.2.dp.toPx()
        val usable = (size.width - gap * (shown.size - 1).coerceAtLeast(0)).coerceAtLeast(1f)
        val top = size.height * 0.10f
        val bottom = size.height * 0.90f
        val spaceHeight = (size.height * 0.10f).coerceAtLeast(2.dp.toPx())
        var x = 0f
        shown.forEachIndexed { index, _ ->
            val barWidth = (usable * weights[index] / total).coerceAtLeast(1.4.dp.toPx())
            if (index % 2 == 0) {
                drawRoundRect(
                    color = activeColor,
                    topLeft = Offset(x, top),
                    size = Size(barWidth, bottom - top),
                    cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
                )
            } else {
                drawRoundRect(
                    color = idleColor.copy(alpha = 0.9f),
                    topLeft = Offset(x, bottom - spaceHeight),
                    size = Size(barWidth, spaceHeight),
                    cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
                )
            }
            x += barWidth + gap
        }
    }
}

fun formatCarrier(hz: Int): String = String.format(Locale.US, "%.1f kHz", hz / 1000f)

private val placeholderPattern = listOf(
    9000, 4500, 560, 560, 560, 1690, 560, 560, 560, 1690, 560, 560, 560, 560, 560, 1690,
    560, 560, 560, 560, 560, 1690, 560, 1690, 560, 560, 560, 1690, 560, 560, 560, 560,
    560, 1690, 560, 560, 560, 1690, 560, 560, 560, 1690, 560, 560, 560, 1690, 560, 40000,
)

@Composable
fun TransmissionCard(
    transmission: TransmissionUi?,
    modifier: Modifier = Modifier,
    placeholderTitle: String = "Signal monitor",
    placeholderSubtitle: String = "Tap a button and the infrared pulse train will appear here.",
) {
    val outcome = transmission?.outcome
    val activeColor = when (outcome) {
        is TransmitOutcome.Failed -> PrColors.Red
        is TransmitOutcome.Preview -> PrColors.Amber
        else -> PrColors.Cyan
    }
    GlowCard(
        modifier = modifier.fillMaxWidth(),
        borderColor = when (outcome) {
            is TransmitOutcome.Preview -> PrColors.Amber.copy(alpha = 0.4f)
            is TransmitOutcome.Failed -> PrColors.Red.copy(alpha = 0.4f)
            else -> PrColors.Border
        },
        contentPadding = PaddingValues(18.dp),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "SIGNAL MONITOR",
                    style = MaterialTheme.typography.labelSmall,
                    color = PrColors.TextMuted,
                    letterSpacing = 1.3.sp,
                )
                Spacer(Modifier.weight(1f))
                when (outcome) {
                    is TransmitOutcome.Sent -> when (outcome.mode) {
                        TransmitMode.BUILT_IN -> Pill(
                            text = "Sent · blaster",
                            color = PrColors.Green,
                            background = PrColors.GreenSoft,
                        )
                        TransmitMode.BRIDGE -> Pill(
                            text = "Sent · bridge",
                            color = PrColors.Cyan,
                            background = PrColors.CyanSoft,
                        )
                    }
                    is TransmitOutcome.Preview -> Pill(
                        text = "Preview only",
                        color = PrColors.Amber,
                        background = PrColors.AmberSoft,
                    )
                    is TransmitOutcome.Failed -> Pill(
                        text = "Not sent",
                        color = PrColors.Red,
                        background = PrColors.RedSoft,
                    )
                    null -> Unit
                }
            }
            Spacer(Modifier.height(12.dp))
            IrWaveform(
                pattern = transmission?.signal?.pattern ?: placeholderPattern,
                activeColor = activeColor,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(68.dp),
            )
            Spacer(Modifier.height(14.dp))
            if (transmission == null) {
                Text(
                    text = placeholderTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = PrColors.TextPrimary,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = placeholderSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = PrColors.TextSecondary,
                )
            } else {
                Text(
                    text = transmission.label,
                    style = MaterialTheme.typography.titleMedium,
                    color = PrColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "${transmission.signal.protocol} · ${formatCarrier(transmission.signal.carrierHz)} · " +
                        "${transmission.signal.pattern.size} segments · ${transmission.signal.durationMs} ms",
                    style = MaterialTheme.typography.bodySmall,
                    color = PrColors.TextMuted,
                )
                when (outcome) {
                    is TransmitOutcome.Preview -> {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = outcome.reason,
                            style = MaterialTheme.typography.bodySmall,
                            color = PrColors.Amber,
                        )
                    }
                    is TransmitOutcome.Failed -> {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = outcome.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = PrColors.Red,
                        )
                    }
                    else -> Unit
                }
            }
        }
    }
}

@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    containerColor: Color = PrColors.Cyan,
    contentColor: Color = PrColors.OnAccent,
) {
    Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = 50.dp),
        enabled = enabled,
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor,
            disabledContainerColor = PrColors.SurfaceRaised,
            disabledContentColor = PrColors.TextMuted,
        ),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text = text, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    contentColor: Color = PrColors.TextPrimary,
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = 46.dp),
        enabled = enabled,
        shape = RoundedCornerShape(15.dp),
        border = BorderStroke(1.dp, if (enabled) PrColors.BorderStrong else PrColors.Border),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = PrColors.SurfaceRaised.copy(alpha = 0.55f),
            contentColor = contentColor,
            disabledContentColor = PrColors.TextMuted,
        ),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(7.dp))
        }
        Text(text = text, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
fun CircleIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = PrColors.TextPrimary,
    background: Color = PrColors.SurfaceRaised.copy(alpha = 0.88f),
    borderColor: Color = PrColors.Border,
    size: Dp = 44.dp,
    iconSize: Dp = 21.dp,
    enabled: Boolean = true,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(if (enabled) background else PrColors.Surface)
            .border(1.dp, if (enabled) borderColor else PrColors.Border.copy(alpha = 0.5f), CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (enabled) tint else PrColors.TextMuted,
            modifier = Modifier.size(iconSize),
        )
    }
}

@Composable
fun InfoBanner(
    text: String,
    modifier: Modifier = Modifier,
    icon: ImageVector = Icons.Rounded.Info,
    color: Color = PrColors.Amber,
    background: Color = PrColors.AmberSoft.copy(alpha = 0.65f),
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(background)
            .border(1.dp, color.copy(alpha = 0.25f), RoundedCornerShape(18.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = PrColors.TextPrimary,
            modifier = Modifier.weight(1f),
        )
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.width(8.dp))
            Text(
                text = actionLabel,
                style = MaterialTheme.typography.labelLarge,
                color = color,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(role = Role.Button, onClick = onAction)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            )
        }
    }
}

@Composable
fun ErrorBanner(
    text: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    InfoBanner(
        text = text,
        modifier = modifier,
        icon = Icons.Rounded.ErrorOutline,
        color = PrColors.Red,
        background = PrColors.RedSoft.copy(alpha = 0.72f),
        actionLabel = actionLabel,
        onAction = onAction,
    )
}
