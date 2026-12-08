package com.capji.vpn.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.capji.vpn.R
import com.capji.vpn.ui.theme.CapjiColors
import com.capji.vpn.vpn.Phase

/**
 * The big power button with its radar rings.
 *  - disconnected: slate colours, rings slowly "breathe"
 *  - connecting: cyan to blue, expanding ripples plus a spinning arc
 *  - connected: green to teal, steady glow
 */
@Composable
fun PowerButton(
    phase: Phase,
    reconnecting: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    buttonSize: Dp = 188.dp,
) {
    val first = when (phase) {
        Phase.DISCONNECTED -> CapjiColors.Idle
        Phase.CONNECTING -> CapjiColors.Cyan
        Phase.CONNECTED -> CapjiColors.Green
    }
    val second = when (phase) {
        Phase.DISCONNECTED -> CapjiColors.IdleDark
        Phase.CONNECTING -> CapjiColors.Blue
        Phase.CONNECTED -> CapjiColors.Teal
    }
    val primary by animateColorAsState(first, tween(600), label = "primary")
    val secondary by animateColorAsState(second, tween(600), label = "secondary")

    val transition = rememberInfiniteTransition(label = "power")
    val breathe by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(3200, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "breathe",
    )
    val spin by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(1400, easing = LinearEasing)),
        label = "spin",
    )
    val ripple by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2000, easing = LinearEasing)),
        label = "ripple",
    )

    val status = statusText(phase, reconnecting)
    val label = stringResource(R.string.power_button)

    Box(modifier = modifier.size(buttonSize * 1.5f), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val core = buttonSize.toPx() / 2f
            val c = this.center
            val hair = 1.5.dp.toPx()

            when (phase) {
                Phase.DISCONNECTED -> {
                    val grow = 1f + 0.02f * breathe
                    for (i in 1..3) {
                        drawCircle(
                            color = primary.copy(alpha = (0.10f + 0.12f * breathe) / i),
                            radius = core * (1f + 0.16f * i) * grow,
                            center = c,
                            style = Stroke(width = hair),
                        )
                    }
                }
                Phase.CONNECTING -> {
                    for (k in 0..2) {
                        val p = (ripple + k / 3f) % 1f
                        drawCircle(
                            color = primary.copy(alpha = (1f - p) * 0.55f),
                            radius = core * (1.05f + 0.55f * p),
                            center = c,
                            style = Stroke(width = 2.dp.toPx()),
                        )
                    }
                    val arcR = core * 1.12f
                    rotate(degrees = spin, pivot = c) {
                        drawArc(
                            brush = Brush.sweepGradient(
                                colors = listOf(Color.Transparent, primary, secondary),
                                center = c,
                            ),
                            startAngle = 0f,
                            sweepAngle = 300f,
                            useCenter = false,
                            topLeft = Offset(c.x - arcR, c.y - arcR),
                            size = Size(arcR * 2f, arcR * 2f),
                            style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round),
                        )
                    }
                }
                Phase.CONNECTED -> {
                    val glowR = core * 1.75f
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(primary.copy(alpha = 0.30f), Color.Transparent),
                            center = c,
                            radius = glowR,
                        ),
                        radius = glowR,
                        center = c,
                    )
                    drawCircle(primary.copy(alpha = 0.40f), radius = core * 1.14f, center = c, style = Stroke(hair))
                    drawCircle(primary.copy(alpha = 0.18f), radius = core * 1.34f, center = c, style = Stroke(hair))
                }
            }

            // core disc with a gradient ring
            drawCircle(color = CapjiColors.CoreDisc, radius = core, center = c)
            drawCircle(
                brush = Brush.linearGradient(
                    colors = listOf(primary, secondary),
                    start = Offset(c.x - core, c.y - core),
                    end = Offset(c.x + core, c.y + core),
                ),
                radius = core - 3.dp.toPx(),
                center = c,
                style = Stroke(width = 6.dp.toPx()),
            )
        }
        Box(
            modifier = Modifier
                .size(buttonSize)
                .clip(CircleShape)
                .semantics {
                    contentDescription = label
                    stateDescription = status
                }
                .clickable(role = Role.Button, onClick = onClick)
                .testTag("power_button"),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.PowerSettingsNew,
                contentDescription = null,
                tint = primary,
                modifier = Modifier.size(buttonSize * 0.34f),
            )
        }
    }
}
