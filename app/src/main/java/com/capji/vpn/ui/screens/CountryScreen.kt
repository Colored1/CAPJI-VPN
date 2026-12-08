package com.capji.vpn.ui.screens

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.capji.vpn.R
import com.capji.vpn.data.CountryDirectory
import com.capji.vpn.data.CountryGroup
import com.capji.vpn.data.Format
import com.capji.vpn.data.ServerRepository
import com.capji.vpn.data.SettingsStore
import com.capji.vpn.data.SignalLevel
import com.capji.vpn.ui.components.FlagBadge
import com.capji.vpn.ui.components.GlassCard
import com.capji.vpn.ui.components.SignalBars
import com.capji.vpn.ui.components.rememberIsArabic
import com.capji.vpn.ui.theme.CapjiColors

@Composable
fun CountryScreen(
    groups: List<CountryGroup>,
    status: ServerRepository.Status,
    selection: String,
    onSelectAuto: () -> Unit,
    onSelectCountry: (CountryGroup) -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val arabic = rememberIsArabic()
    var query by rememberSaveable { mutableStateOf("") }
    val filtered = remember(groups, query) { CountryDirectory.filter(groups, query) }
    val loading = status is ServerRepository.Status.Loading

    Column(modifier = modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.nav_countries),
                color = CapjiColors.Text,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onRefresh, modifier = Modifier.testTag("refresh_servers")) {
                Icon(
                    Icons.Filled.Refresh,
                    contentDescription = stringResource(R.string.refresh),
                    tint = CapjiColors.Cyan,
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            singleLine = true,
            placeholder = { Text(stringResource(R.string.search_hint), color = CapjiColors.TextDim, fontSize = 14.sp) },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = CapjiColors.TextDim) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) {
                        Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.close), tint = CapjiColors.TextDim)
                    }
                }
            },
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = CapjiColors.Cyan,
                unfocusedBorderColor = CapjiColors.Border,
                focusedContainerColor = CapjiColors.Card,
                unfocusedContainerColor = CapjiColors.Card,
                cursorColor = CapjiColors.Cyan,
                focusedTextColor = CapjiColors.Text,
                unfocusedTextColor = CapjiColors.Text,
            ),
            modifier = Modifier.fillMaxWidth().testTag("country_search"),
        )
        Spacer(Modifier.height(8.dp))
        if (loading && groups.isNotEmpty()) {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth(),
                color = CapjiColors.Cyan,
                trackColor = CapjiColors.Border,
            )
        }

        val origin = (status as? ServerRepository.Status.Ready)?.origin
        if (groups.isNotEmpty() && (origin == ServerRepository.Origin.CACHE || origin == ServerRepository.Origin.BUNDLED)) {
            Text(
                text = stringResource(
                    if (origin == ServerRepository.Origin.BUNDLED) R.string.servers_bundled else R.string.servers_cached,
                ),
                color = CapjiColors.Amber,
                fontSize = 12.sp,
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp).testTag("servers_notice"),
            )
        }

        when {
            groups.isEmpty() && loading -> CenterMessage {
                CircularProgressIndicator(color = CapjiColors.Cyan)
                Spacer(Modifier.height(12.dp))
                Text(stringResource(R.string.loading_servers), color = CapjiColors.TextDim)
            }
            groups.isEmpty() -> {
                val reason = (status as? ServerRepository.Status.Error)?.reason
                CenterMessage(testTag = "servers_error") {
                    Text(
                        text = if (reason == ServerRepository.Reason.EMPTY_LIST) stringResource(R.string.servers_empty_error)
                        else stringResource(R.string.servers_network_error),
                        color = CapjiColors.TextDim,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = onRefresh,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CapjiColors.Cyan,
                            contentColor = CapjiColors.Bg,
                        ),
                    ) { Text(stringResource(R.string.retry)) }
                }
            }
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize().testTag("country_list"),
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (query.isBlank()) {
                    item(key = "auto") {
                        AutoCard(selected = selection == SettingsStore.SEL_AUTO, onClick = onSelectAuto)
                    }
                }
                if (filtered.isEmpty()) {
                    item(key = "none") {
                        Text(
                            text = stringResource(R.string.no_results),
                            color = CapjiColors.TextDim,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(24.dp).testTag("no_results"),
                        )
                    }
                }
                items(filtered, key = { it.code }) { group ->
                    CountryCard(
                        group = group,
                        arabic = arabic,
                        selected = selection.equals(group.code, ignoreCase = true),
                        onClick = { onSelectCountry(group) },
                    )
                }
            }
        }
    }
}

@Composable
private fun CenterMessage(testTag: String = "center_message", content: @Composable () -> Unit) {
    Box(modifier = Modifier.fillMaxSize().padding(24.dp).testTag(testTag), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) { content() }
    }
}

@Composable
private fun AutoCard(selected: Boolean, onClick: () -> Unit) {
    GlassCard(
        modifier = Modifier.fillMaxWidth().testTag("auto_country"),
        glow = if (selected) CapjiColors.Green else CapjiColors.Cyan,
        onClick = onClick,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            FlagBadge(flag = null, highlight = selected)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Bolt, contentDescription = null, tint = CapjiColors.Amber, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        stringResource(R.string.smart_auto_title),
                        color = CapjiColors.Text,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Text(stringResource(R.string.smart_auto_sub), color = CapjiColors.TextDim, fontSize = 12.sp)
            }
            if (selected) Icon(Icons.Filled.Check, contentDescription = null, tint = CapjiColors.Green)
        }
    }
}

@Composable
private fun CountryCard(group: CountryGroup, arabic: Boolean, selected: Boolean, onClick: () -> Unit) {
    val primary = if (arabic) group.nameAr else group.nameEn
    val secondary = if (arabic) group.nameEn else group.nameAr
    val ping = group.bestPingMs
    GlassCard(
        modifier = Modifier.fillMaxWidth().testTag("country_${group.code}"),
        glow = if (selected) CapjiColors.Green else CapjiColors.Cyan,
        onClick = onClick,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            FlagBadge(flag = group.flag, highlight = selected)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = primary,
                    color = CapjiColors.Text,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (secondary.isNotBlank() && secondary != primary) {
                    Text(
                        text = secondary,
                        color = CapjiColors.TextDim,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SignalBars(SignalLevel.fromPing(ping))
                    Spacer(Modifier.width(6.dp))
                    Text(Format.pingMs(ping), color = CapjiColors.TextDim, fontSize = 12.sp)
                    Spacer(Modifier.width(12.dp))
                    Text(Format.mbps(group.topSpeedMbps), color = CapjiColors.TextDim, fontSize = 12.sp)
                }
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = stringResource(R.string.servers_count, group.serverCount),
                    color = CapjiColors.Cyan,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(CapjiColors.Cyan.copy(alpha = 0.12f))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                        .testTag("count_${group.code}"),
                )
                if (selected) {
                    Spacer(Modifier.height(6.dp))
                    Icon(Icons.Filled.Check, contentDescription = null, tint = CapjiColors.Green, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}
