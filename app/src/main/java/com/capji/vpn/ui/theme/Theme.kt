package com.capji.vpn.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** Cyber-luxury palette from the CAPJI design brief. */
object CapjiColors {
    val Bg = Color(0xFF0B0F19)
    val Card = Color(0xFF131A2B)
    val Border = Color(0xFF1E293B)
    val Idle = Color(0xFF64748B)
    val IdleDark = Color(0xFF1E293B)
    val Cyan = Color(0xFF00E5FF)
    val Blue = Color(0xFF2979FF)
    val Green = Color(0xFF00E676)
    val Teal = Color(0xFF00BFA5)
    val Amber = Color(0xFFFFB300)
    val Red = Color(0xFFFF5252)
    val Text = Color(0xFFE8EEF9)
    val TextDim = Color(0xFF94A3B8)
    val CoreDisc = Color(0xFF0E1424)
}

private val CapjiScheme = darkColorScheme(
    primary = CapjiColors.Cyan,
    onPrimary = CapjiColors.Bg,
    secondary = CapjiColors.Blue,
    onSecondary = Color.White,
    tertiary = CapjiColors.Green,
    background = CapjiColors.Bg,
    onBackground = CapjiColors.Text,
    surface = CapjiColors.Card,
    onSurface = CapjiColors.Text,
    surfaceVariant = CapjiColors.Border,
    onSurfaceVariant = CapjiColors.TextDim,
    outline = CapjiColors.Border,
    error = CapjiColors.Red,
)

@Composable
fun CapjiTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = CapjiScheme, content = content)
}

@Composable
fun capjiSwitchColors(): SwitchColors = SwitchDefaults.colors(
    checkedThumbColor = CapjiColors.Bg,
    checkedTrackColor = CapjiColors.Green,
    checkedBorderColor = CapjiColors.Green,
    uncheckedThumbColor = CapjiColors.Idle,
    uncheckedTrackColor = CapjiColors.IdleDark,
    uncheckedBorderColor = CapjiColors.Idle,
)
