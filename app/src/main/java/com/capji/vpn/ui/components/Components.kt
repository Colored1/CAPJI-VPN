package com.capji.vpn.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Public
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.capji.vpn.R
import com.capji.vpn.data.SignalColor
import com.capji.vpn.data.SignalLevel
import com.capji.vpn.ui.theme.CapjiColors
import com.capji.vpn.vpn.Phase

/** True when the UI is currently rendered in Arabic. */
@Composable
fun rememberIsArabic(): Boolean = LocalConfiguration.current.locales.get(0).language == "ar"

@Composable
fun statusText(phase: Phase, reconnecting: Boolean): String = when (phase) {
    Phase.DISCONNECTED -> stringResource(R.string.status_disconnected)
    Phase.CONNECTING ->
        if (reconnecting) stringResource(R.string.status_reconnecting)
        else stringResource(R.string.status_connecting)
    Phase.CONNECTED -> stringResource(R.string.status_connected)
}

fun statusColor(phase: Phase): Color = when (phase) {
    Phase.DISCONNECTED -> CapjiColors.Idle
    Phase.CONNECTING -> CapjiColors.Cyan
    Phase.CONNECTED -> CapjiColors.Green
}

/** Dark card with a 1dp glowing gradient border. */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    glow: Color = CapjiColors.Cyan,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(20.dp)
    val border = Brush.linearGradient(listOf(glow.copy(alpha = 0.40f), glow.copy(alpha = 0.08f)))
    var m = modifier
        .clip(shape)
        .background(CapjiColors.Card, shape)
        .border(1.dp, border, shape)
    if (onClick != null) m = m.clickable(onClick = onClick)
    Column(modifier = m.padding(16.dp), content = content)
}

/** Circular country badge: the flag emoji, or a globe when there is no country. */
@Composable
fun FlagBadge(flag: String?, modifier: Modifier = Modifier, badgeSize: Dp = 44.dp, highlight: Boolean = false) {
    val ring = if (highlight) CapjiColors.Cyan else CapjiColors.Border
    Box(
        modifier = modifier
            .size(badgeSize)
            .clip(CircleShape)
            .background(CapjiColors.IdleDark, CircleShape)
            .border(1.5.dp, ring, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (flag == null) {
            Icon(
                imageVector = Icons.Filled.Public,
                contentDescription = null,
                tint = CapjiColors.Cyan,
                modifier = Modifier.size(badgeSize * 0.58f),
            )
        } else {
            Text(text = flag, fontSize = (badgeSize.value * 0.5f).sp)
        }
    }
}

/** Four-step ping indicator: green, amber or red; grey when the ping is unknown. */
@Composable
fun SignalBars(level: SignalLevel, modifier: Modifier = Modifier) {
    val active = when (level.color) {
        SignalColor.GREEN -> CapjiColors.Green
        SignalColor.AMBER -> CapjiColors.Amber
        SignalColor.RED -> CapjiColors.Red
        SignalColor.GRAY -> CapjiColors.Idle
    }
    Row(
        modifier = modifier.testTag("signal_${level.name}"),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        for (i in 1..4) {
            Box(
                Modifier
                    .width(4.dp)
                    .height((4 + i * 4).dp)
                    .clip(RoundedCornerShape(1.5.dp))
                    .background(if (i <= level.bars) active else CapjiColors.Border),
            )
        }
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        color = CapjiColors.TextDim,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.5.sp,
        modifier = modifier.padding(horizontal = 4.dp, vertical = 6.dp),
    )
}

/** The CAPJI shield mark: gradient shield, padlock and circuit traces. */
@Composable
fun CapjiLogo(modifier: Modifier = Modifier, logoSize: Dp = 40.dp) {
    Canvas(modifier = modifier.size(logoSize)) {
        val w = this.size.width
        val h = this.size.height
        val shield = Path().apply {
            moveTo(w * 0.5f, h * 0.04f)
            lineTo(w * 0.93f, h * 0.20f)
            lineTo(w * 0.93f, h * 0.55f)
            cubicTo(w * 0.93f, h * 0.82f, w * 0.72f, h * 0.93f, w * 0.5f, h * 0.98f)
            cubicTo(w * 0.28f, h * 0.93f, w * 0.07f, h * 0.82f, w * 0.07f, h * 0.55f)
            lineTo(w * 0.07f, h * 0.20f)
            close()
        }
        drawPath(
            path = shield,
            brush = Brush.linearGradient(
                colors = listOf(CapjiColors.Cyan, CapjiColors.Blue),
                start = Offset(0f, 0f),
                end = Offset(w, h),
            ),
        )
        val ink = CapjiColors.Bg
        val trace = Stroke(width = w * 0.035f, cap = StrokeCap.Round)
        // circuit traces on both sides of the lock
        val left = Path().apply {
            moveTo(w * 0.40f, h * 0.60f); lineTo(w * 0.26f, h * 0.60f); lineTo(w * 0.26f, h * 0.44f)
        }
        val right = Path().apply {
            moveTo(w * 0.60f, h * 0.60f); lineTo(w * 0.74f, h * 0.60f); lineTo(w * 0.74f, h * 0.44f)
        }
        drawPath(left, ink.copy(alpha = 0.55f), style = trace)
        drawPath(right, ink.copy(alpha = 0.55f), style = trace)
        drawCircle(ink.copy(alpha = 0.55f), radius = w * 0.04f, center = Offset(w * 0.26f, h * 0.42f))
        drawCircle(ink.copy(alpha = 0.55f), radius = w * 0.04f, center = Offset(w * 0.74f, h * 0.42f))
        // padlock
        val shackle = Path().apply {
            val x1 = w * 0.42f
            val x2 = w * 0.58f
            val top = h * 0.30f
            val r = (x2 - x1) / 2f
            moveTo(x1, h * 0.47f)
            lineTo(x1, top + r)
            arcTo(Rect(x1, top, x2, top + 2f * r), 180f, 180f, false)
            lineTo(x2, h * 0.47f)
        }
        drawPath(shackle, ink, style = Stroke(width = w * 0.06f, cap = StrokeCap.Round))
        drawRoundRect(
            color = ink,
            topLeft = Offset(w * 0.36f, h * 0.47f),
            size = androidx.compose.ui.geometry.Size(w * 0.28f, h * 0.23f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.03f),
        )
        drawCircle(CapjiColors.Cyan, radius = w * 0.03f, center = Offset(w * 0.5f, h * 0.55f))
    }
}
