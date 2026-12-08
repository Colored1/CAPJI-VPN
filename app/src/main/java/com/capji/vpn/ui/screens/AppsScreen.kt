package com.capji.vpn.ui.screens

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.capji.vpn.R
import com.capji.vpn.data.SplitConfig
import com.capji.vpn.data.SplitMode
import com.capji.vpn.data.SplitTunnel
import com.capji.vpn.ui.AppUi
import com.capji.vpn.ui.theme.CapjiColors
import com.capji.vpn.ui.theme.capjiSwitchColors

@Composable
fun AppsScreen(
    loading: Boolean,
    apps: List<AppUi>,
    config: SplitConfig,
    ownPackage: String,
    onMode: (SplitMode) -> Unit,
    onToggle: (String) -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var showSystem by rememberSaveable { mutableStateOf(false) }
    val byPackage = remember(apps) { apps.associateBy { it.entry.packageName } }
    val visible = remember(apps, query, showSystem) {
        SplitTunnel.filterApps(apps.map { it.entry }, query, ownPackage, showSystem)
            .mapNotNull { byPackage[it.packageName] }
    }
    val chipColors = FilterChipDefaults.filterChipColors(
        selectedContainerColor = CapjiColors.Cyan.copy(alpha = 0.18f),
        selectedLabelColor = CapjiColors.Cyan,
        containerColor = CapjiColors.Card,
        labelColor = CapjiColors.TextDim,
    )

    Column(modifier = modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Text(
            text = stringResource(R.string.split_title),
            color = CapjiColors.Text,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(top = 12.dp),
        )
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = config.mode == SplitMode.BYPASS_SELECTED,
                onClick = { onMode(SplitMode.BYPASS_SELECTED) },
                label = { Text(stringResource(R.string.split_mode_bypass), fontSize = 12.sp) },
                colors = chipColors,
                modifier = Modifier.testTag("mode_bypass"),
            )
            FilterChip(
                selected = config.mode == SplitMode.ONLY_SELECTED,
                onClick = { onMode(SplitMode.ONLY_SELECTED) },
                label = { Text(stringResource(R.string.split_mode_only), fontSize = 12.sp) },
                colors = chipColors,
                modifier = Modifier.testTag("mode_only"),
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = if (config.mode == SplitMode.BYPASS_SELECTED) stringResource(R.string.split_info_bypass)
            else stringResource(R.string.split_info_only),
            color = CapjiColors.TextDim,
            fontSize = 12.sp,
        )
        Text(stringResource(R.string.split_apply_hint), color = CapjiColors.Amber, fontSize = 12.sp)
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            singleLine = true,
            placeholder = { Text(stringResource(R.string.split_search_hint), color = CapjiColors.TextDim, fontSize = 14.sp) },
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
            modifier = Modifier.fillMaxWidth().testTag("apps_search"),
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.split_show_system),
                color = CapjiColors.TextDim,
                fontSize = 13.sp,
                modifier = Modifier.weight(1f),
            )
            Switch(
                checked = showSystem,
                onCheckedChange = { showSystem = it },
                colors = capjiSwitchColors(),
                modifier = Modifier.testTag("show_system"),
            )
            TextButton(onClick = onClear, enabled = config.packages.isNotEmpty()) {
                Text(stringResource(R.string.split_clear), color = CapjiColors.Cyan, fontSize = 12.sp)
            }
        }

        if (loading) {
            Box(Modifier.fillMaxSize().testTag("apps_loading"), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = CapjiColors.Cyan)
                    Spacer(Modifier.height(12.dp))
                    Text(stringResource(R.string.split_loading), color = CapjiColors.TextDim)
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().testTag("apps_list"),
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(visible, key = { it.entry.packageName }) { app ->
                    AppRow(
                        app = app,
                        checked = app.entry.packageName in config.packages,
                        onToggle = { onToggle(app.entry.packageName) },
                    )
                }
            }
        }
    }
}

@Composable
private fun AppRow(app: AppUi, checked: Boolean, onToggle: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(CapjiColors.Card)
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("app_${app.entry.packageName}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val icon = app.icon
        if (icon != null) {
            Image(
                bitmap = icon,
                contentDescription = null,
                modifier = Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)),
            )
        } else {
            Box(
                Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).background(CapjiColors.IdleDark),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.Apps, contentDescription = null, tint = CapjiColors.TextDim)
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = app.entry.label,
                color = CapjiColors.Text,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = app.entry.packageName,
                color = CapjiColors.TextDim,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Switch(checked = checked, onCheckedChange = { onToggle() }, colors = capjiSwitchColors())
    }
}
