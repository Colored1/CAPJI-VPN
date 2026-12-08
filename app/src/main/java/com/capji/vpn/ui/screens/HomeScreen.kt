package com.capji.vpn.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.DataUsage
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.capji.vpn.R
import com.capji.vpn.data.Countries
import com.capji.vpn.data.Format
import com.capji.vpn.data.SplitMode
import com.capji.vpn.ui.HomeUiState
import com.capji.vpn.ui.Target
import com.capji.vpn.ui.components.CapjiLogo
import com.capji.vpn.ui.components.FlagBadge
import com.capji.vpn.ui.components.GlassCard
import com.capji.vpn.ui.components.PowerButton
import com.capji.vpn.ui.components.rememberIsArabic
import com.capji.vpn.ui.components.statusColor
import com.capji.vpn.ui.components.statusText
import com.capji.vpn.ui.theme.CapjiColors
import com.capji.vpn.ui.theme.capjiSwitchColors
import com.capji.vpn.vpn.ErrorKind
import com.capji.vpn.vpn.IpState
import com.capji.vpn.vpn.Phase

@Composable
fun HomeScreen(
    state: HomeUiState,
    elapsedSeconds: Long,
    onPower: () -> Unit,
    onOpenCountries: () -> Unit,
    onOpenApps: () -> Unit,
    onToggleKillSwitch: (Boolean) -> Unit,
    onRefreshIp: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val arabic = rememberIsArabic()
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CapjiLogo(logoSize = 34.dp)
            Spacer(Modifier.width(10.dp))
            Text(
                text = stringResource(R.string.app_name),
                color = CapjiColors.Text,
                fontSize = 20.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 1.5.sp,
            )
        }

        Spacer(Modifier.height(12.dp))
        PowerButton(phase = state.phase, reconnecting = state.reconnecting, onClick = onPower)

        Text(
            text = statusText(state.phase, state.reconnecting),
            color = statusColor(state.phase),
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier.testTag("status_label"),
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = hintText(state, arabic),
            color = CapjiColors.TextDim,
            fontSize = 13.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.testTag("status_hint"),
        )

        if (state.phase == Phase.DISCONNECTED && state.error != null) {
            Spacer(Modifier.height(12.dp))
            ErrorBanner(state.error)
        }

        Spacer(Modifier.height(16.dp))
        LocationCard(state = state, arabic = arabic, onClick = onOpenCountries)

        Spacer(Modifier.height(12.dp))
        IpCard(state = state, arabic = arabic, onRefresh = onRefreshIp)

        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            TelemetryTile(
                modifier = Modifier.weight(1f),
                tag = "telemetry_down",
                icon = Icons.Filled.ArrowDownward,
                label = stringResource(R.string.download),
                value = Format.speed(state.traffic.downBps),
                accent = CapjiColors.Cyan,
            )
            TelemetryTile(
                modifier = Modifier.weight(1f),
                tag = "telemetry_up",
                icon = Icons.Filled.ArrowUpward,
                label = stringResource(R.string.upload),
                value = Format.speed(state.traffic.upBps),
                accent = CapjiColors.Blue,
            )
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            TelemetryTile(
                modifier = Modifier.weight(1f),
                tag = "telemetry_data",
                icon = Icons.Filled.DataUsage,
                label = stringResource(R.string.session_data),
                value = Format.dataMb(state.traffic.totalBytes),
                accent = CapjiColors.Teal,
            )
            TelemetryTile(
                modifier = Modifier.weight(1f),
                tag = "telemetry_time",
                icon = Icons.Filled.Timer,
                label = stringResource(R.string.duration),
                value = Format.duration(elapsedSeconds),
                accent = CapjiColors.Green,
            )
        }

        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SplitTile(Modifier.weight(1f), state, onOpenApps)
            KillSwitchTile(Modifier.weight(1f), state.killSwitch, onToggleKillSwitch)
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun hintText(state: HomeUiState, arabic: Boolean): String = when (state.phase) {
    Phase.DISCONNECTED -> stringResource(R.string.hint_tap_connect)
    Phase.CONNECTED -> stringResource(R.string.hint_tap_disconnect)
    Phase.CONNECTING -> {
        val code = state.relayCode
        if (state.maxAttempts > 0 && state.attempt > 0 && code != null) {
            stringResource(
                R.string.attempt_progress,
                state.attempt,
                state.maxAttempts,
                Countries.flag(code) + " " + Countries.displayName(code, arabic),
            )
        } else {
            stringResource(R.string.hint_tap_cancel)
        }
    }
}

@Composable
private fun ErrorBanner(error: ErrorKind) {
    val text = when (error) {
        ErrorKind.ALL_FAILED -> stringResource(R.string.err_all_failed)
        ErrorKind.NO_SERVERS -> stringResource(R.string.err_no_servers)
        ErrorKind.CONNECTION_LOST -> stringResource(R.string.err_lost)
        ErrorKind.PROFILE_INVALID -> stringResource(R.string.err_profile)
    }
    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("error_banner"),
        glow = CapjiColors.Red,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Warning, contentDescription = null, tint = CapjiColors.Red, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(10.dp))
            Text(text = text, color = CapjiColors.Text, fontSize = 13.sp)
        }
    }
}

@Composable
private fun LocationCard(state: HomeUiState, arabic: Boolean, onClick: () -> Unit) {
    // While a relay is being tried or is connected, show the country that is really in use.
    val relay = state.relayCode.takeIf { state.phase != Phase.DISCONNECTED }
    val shown: Pair<String?, String> = if (relay != null) {
        Countries.flag(relay) to Countries.displayName(relay, arabic)
    } else {
        when (val t = state.target) {
            Target.Fastest -> null to stringResource(R.string.location_auto)
            is Target.Country -> Countries.flag(t.code) to Countries.displayName(t.code, arabic)
            is Target.Custom -> null to t.name
        }
    }
    val flag = shown.first
    val name = shown.second
    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("location_chip"),
        onClick = onClick,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            FlagBadge(flag = flag, highlight = state.phase == Phase.CONNECTED)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.selected_country), color = CapjiColors.TextDim, fontSize = 12.sp)
                Text(
                    text = name,
                    color = CapjiColors.Text,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = CapjiColors.TextDim)
        }
    }
}

@Composable
private fun IpCard(state: HomeUiState, arabic: Boolean, onRefresh: () -> Unit) {
    val connected = state.phase == Phase.CONNECTED
    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ip_card"),
        glow = if (connected) CapjiColors.Green else CapjiColors.Cyan,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = if (connected) stringResource(R.string.ip_title) else stringResource(R.string.ip_real),
                color = CapjiColors.TextDim,
                fontSize = 12.sp,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onRefresh, modifier = Modifier.size(32.dp)) {
                Icon(
                    Icons.Filled.Refresh,
                    contentDescription = stringResource(R.string.refresh),
                    tint = CapjiColors.Cyan,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        when (val ip = state.ip) {
            IpState.Idle -> Text(
                stringResource(R.string.ip_unknown_hint),
                color = CapjiColors.TextDim,
                fontSize = 13.sp,
            )
            IpState.Loading -> Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = CapjiColors.Cyan,
                )
                Spacer(Modifier.width(10.dp))
                Text(stringResource(R.string.ip_checking), color = CapjiColors.TextDim, fontSize = 13.sp)
            }
            IpState.Failed -> Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.ip_unavailable),
                    color = CapjiColors.Amber,
                    fontSize = 14.sp,
                    modifier = Modifier.weight(1f).testTag("ip_unavailable"),
                )
                TextButton(onClick = onRefresh, modifier = Modifier.testTag("ip_retry")) {
                    Text(stringResource(R.string.ip_retry), color = CapjiColors.Cyan)
                }
            }
            is IpState.Loaded -> {
                val country = Countries.displayName(ip.info.countryCode, arabic, ip.info.countryName)
                Text(
                    text = ip.info.ip,
                    color = CapjiColors.Text,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.testTag("ip_value"),
                )
                if (ip.info.hasCountry) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = ip.info.flag + "  " + country,
                        color = CapjiColors.Text,
                        fontSize = 14.sp,
                        modifier = Modifier.testTag("ip_country"),
                    )
                }
                if (connected && ip.changed != null) {
                    Spacer(Modifier.height(6.dp))
                    if (ip.changed) {
                        Text(
                            text = if (ip.info.hasCountry) stringResource(R.string.ip_changed, country) else stringResource(R.string.ip_changed_generic),
                            color = CapjiColors.Green,
                            fontSize = 12.sp,
                            modifier = Modifier.testTag("ip_changed"),
                        )
                    } else {
                        Text(
                            text = stringResource(R.string.ip_same),
                            color = CapjiColors.Amber,
                            fontSize = 12.sp,
                            modifier = Modifier.testTag("ip_same"),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TelemetryTile(
    modifier: Modifier,
    tag: String,
    icon: ImageVector,
    label: String,
    value: String,
    accent: Color,
) {
    GlassCard(modifier = modifier.testTag(tag), glow = accent) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(label, color = CapjiColors.TextDim, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = value,
            color = CapjiColors.Text,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
            maxLines = 1,
        )
    }
}

@Composable
private fun SplitTile(modifier: Modifier, state: HomeUiState, onClick: () -> Unit) {
    val sub = when {
        state.splitCount <= 0 -> stringResource(R.string.split_tile_none)
        state.splitMode == SplitMode.BYPASS_SELECTED -> stringResource(R.string.split_tile_bypass, state.splitCount)
        else -> stringResource(R.string.split_tile_only, state.splitCount)
    }
    GlassCard(
        modifier = modifier
            .heightIn(min = 120.dp)
            .testTag("split_tile"),
        onClick = onClick,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Apps, contentDescription = null, tint = CapjiColors.Cyan, modifier = Modifier.size(24.dp))
            Spacer(Modifier.weight(1f))
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = CapjiColors.TextDim)
        }
        Spacer(Modifier.height(10.dp))
        Text(
            stringResource(R.string.split_tile_title),
            color = CapjiColors.Text,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Text(sub, color = CapjiColors.TextDim, fontSize = 12.sp)
    }
}

@Composable
private fun KillSwitchTile(modifier: Modifier, enabled: Boolean, onToggle: (Boolean) -> Unit) {
    GlassCard(
        modifier = modifier
            .heightIn(min = 120.dp)
            .testTag("kill_tile"),
        glow = if (enabled) CapjiColors.Green else CapjiColors.Cyan,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Filled.Lock,
                contentDescription = null,
                tint = if (enabled) CapjiColors.Green else CapjiColors.Idle,
                modifier = Modifier.size(24.dp),
            )
            Spacer(Modifier.weight(1f))
            Switch(
                checked = enabled,
                onCheckedChange = onToggle,
                colors = capjiSwitchColors(),
                modifier = Modifier.testTag("kill_switch"),
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            stringResource(R.string.kill_tile_title),
            color = CapjiColors.Text,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            text = if (enabled) stringResource(R.string.kill_tile_on) else stringResource(R.string.kill_tile_off),
            color = CapjiColors.TextDim,
            fontSize = 12.sp,
        )
    }
}
