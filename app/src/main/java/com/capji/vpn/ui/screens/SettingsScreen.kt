package com.capji.vpn.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.SelectableChipColors
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.capji.vpn.R
import com.capji.vpn.data.CustomProfile
import com.capji.vpn.data.FeedUrl
import com.capji.vpn.data.SettingsStore
import com.capji.vpn.ui.UserPrefs
import com.capji.vpn.ui.components.GlassCard
import com.capji.vpn.ui.components.SectionTitle
import com.capji.vpn.ui.theme.CapjiColors
import com.capji.vpn.ui.theme.capjiSwitchColors

@Composable
fun SettingsScreen(
    prefs: UserPrefs,
    versionName: String,
    onLanguage: (String) -> Unit,
    onKillSwitch: (Boolean) -> Unit,
    onAutoReconnect: (Boolean) -> Unit,
    onAlwaysOn: () -> Unit,
    onImport: () -> Unit,
    onConnectProfile: (CustomProfile) -> Unit,
    onDeleteProfile: (CustomProfile) -> Unit,
    onPrivacy: () -> Unit,
    modifier: Modifier = Modifier,
    onSaveFeed: (String) -> Unit = {},
) {
    val chipColors = FilterChipDefaults.filterChipColors(
        selectedContainerColor = CapjiColors.Cyan.copy(alpha = 0.18f),
        selectedLabelColor = CapjiColors.Cyan,
        containerColor = CapjiColors.Card,
        labelColor = CapjiColors.TextDim,
    )
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(R.string.settings_title),
            color = CapjiColors.Text,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
        )

        GlassCard(Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.settings_language), color = CapjiColors.Text, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LanguageChip(SettingsStore.LANG_AR, R.string.language_ar, prefs.language, chipColors, onLanguage)
                LanguageChip(SettingsStore.LANG_EN, R.string.language_en, prefs.language, chipColors, onLanguage)
                LanguageChip(SettingsStore.LANG_SYSTEM, R.string.language_system, prefs.language, chipColors, onLanguage)
            }
        }

        GlassCard(Modifier.fillMaxWidth()) {
            SwitchRow(
                title = stringResource(R.string.settings_kill_switch),
                subtitle = stringResource(R.string.settings_kill_switch_sub),
                checked = prefs.killSwitch,
                onChange = onKillSwitch,
                tag = "setting_kill_switch",
            )
            Spacer(Modifier.height(10.dp))
            SwitchRow(
                title = stringResource(R.string.settings_auto_reconnect),
                subtitle = stringResource(R.string.settings_auto_reconnect_sub),
                checked = prefs.autoReconnect,
                onChange = onAutoReconnect,
                tag = "setting_auto_reconnect",
            )
        }

        GlassCard(Modifier.fillMaxWidth()) {
            ActionRow(
                icon = Icons.Filled.VpnKey,
                title = stringResource(R.string.settings_always_on),
                subtitle = stringResource(R.string.settings_always_on_sub),
                onClick = onAlwaysOn,
                tag = "setting_always_on",
            )
            Spacer(Modifier.height(10.dp))
            ActionRow(
                icon = Icons.Filled.FileUpload,
                title = stringResource(R.string.settings_import),
                subtitle = stringResource(R.string.settings_import_sub),
                onClick = onImport,
                tag = "setting_import",
            )
        }

        FeedCard(current = prefs.customFeedUrl, onSave = onSaveFeed)

        SectionTitle(stringResource(R.string.settings_profiles))
        if (prefs.profiles.isEmpty()) {
            Text(
                text = stringResource(R.string.settings_no_profiles),
                color = CapjiColors.TextDim,
                fontSize = 13.sp,
                modifier = Modifier.padding(horizontal = 4.dp).testTag("no_profiles"),
            )
        } else {
            prefs.profiles.forEach { profile ->
                ProfileRow(profile, onConnectProfile, onDeleteProfile)
            }
        }

        GlassCard(Modifier.fillMaxWidth()) {
            ActionRow(
                icon = Icons.Filled.PrivacyTip,
                title = stringResource(R.string.settings_privacy),
                subtitle = null,
                onClick = onPrivacy,
                tag = "setting_privacy",
            )
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.Top) {
                Icon(Icons.Filled.Info, contentDescription = null, tint = CapjiColors.Cyan, modifier = Modifier.size(24.dp))
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(stringResource(R.string.settings_about), color = CapjiColors.Text, fontWeight = FontWeight.SemiBold)
                    Text(
                        stringResource(R.string.settings_about_text, versionName),
                        color = CapjiColors.TextDim,
                        fontSize = 12.sp,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(stringResource(R.string.settings_contact), color = CapjiColors.Cyan, fontSize = 12.sp)
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun FeedCard(current: String, onSave: (String) -> Unit) {
    var text by rememberSaveable(current) { mutableStateOf(current) }
    var invalid by rememberSaveable { mutableStateOf(false) }
    GlassCard(Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.settings_feed), color = CapjiColors.Text, fontWeight = FontWeight.SemiBold)
        Text(stringResource(R.string.settings_feed_sub), color = CapjiColors.TextDim, fontSize = 12.sp)
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = text,
            onValueChange = { text = it; invalid = false },
            singleLine = true,
            isError = invalid,
            placeholder = { Text(stringResource(R.string.settings_feed_hint), color = CapjiColors.TextDim, fontSize = 13.sp) },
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
            modifier = Modifier.fillMaxWidth().testTag("feed_url"),
        )
        if (invalid) {
            Text(
                stringResource(R.string.settings_feed_invalid),
                color = CapjiColors.Red,
                fontSize = 12.sp,
                modifier = Modifier.padding(top = 4.dp).testTag("feed_invalid"),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(
                onClick = {
                    when (val r = FeedUrl.validate(text)) {
                        is FeedUrl.Result.Ok -> { invalid = false; onSave(r.url) }
                        FeedUrl.Result.Empty -> { invalid = false; onSave("") }
                        FeedUrl.Result.Invalid -> invalid = true
                    }
                },
                modifier = Modifier.testTag("feed_save"),
            ) { Text(stringResource(R.string.settings_feed_save), color = CapjiColors.Cyan) }
            TextButton(
                onClick = { text = ""; invalid = false; onSave("") },
                modifier = Modifier.testTag("feed_reset"),
            ) { Text(stringResource(R.string.settings_feed_reset), color = CapjiColors.TextDim) }
        }
    }
}

@Composable
private fun LanguageChip(
    code: String,
    label: Int,
    current: String,
    colors: SelectableChipColors,
    onSelect: (String) -> Unit,
) {
    FilterChip(
        selected = current == code,
        onClick = { onSelect(code) },
        label = { Text(stringResource(label)) },
        colors = colors,
        modifier = Modifier.testTag("lang_$code"),
    )
}

@Composable
private fun SwitchRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit, tag: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, color = CapjiColors.Text, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = CapjiColors.TextDim, fontSize = 12.sp)
        }
        Spacer(Modifier.width(8.dp))
        Switch(checked = checked, onCheckedChange = onChange, colors = capjiSwitchColors(), modifier = Modifier.testTag(tag))
    }
}

@Composable
private fun ActionRow(icon: ImageVector, title: String, subtitle: String?, onClick: () -> Unit, tag: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = CapjiColors.Cyan, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = CapjiColors.Text, fontWeight = FontWeight.SemiBold)
            if (subtitle != null) Text(subtitle, color = CapjiColors.TextDim, fontSize = 12.sp)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = CapjiColors.TextDim)
    }
}

@Composable
private fun ProfileRow(profile: CustomProfile, onConnect: (CustomProfile) -> Unit, onDelete: (CustomProfile) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(CapjiColors.Card)
            .padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp)
            .testTag("profile_${profile.id}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = profile.name,
                color = CapjiColors.Text,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = if (profile.kind == CustomProfile.Kind.WIREGUARD) "WireGuard" else "OpenVPN",
                color = CapjiColors.TextDim,
                fontSize = 11.sp,
            )
        }
        TextButton(onClick = { onConnect(profile) }) {
            Text(stringResource(R.string.profile_connect), color = CapjiColors.Cyan)
        }
        IconButton(onClick = { onDelete(profile) }) {
            Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.profile_delete), tint = CapjiColors.Red)
        }
    }
}
