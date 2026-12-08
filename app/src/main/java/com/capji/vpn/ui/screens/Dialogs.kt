package com.capji.vpn.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalLayoutDirection
import com.capji.vpn.R
import com.capji.vpn.ui.theme.CapjiColors

/**
 * Google Play "prominent disclosure": shown before the system VPN consent screen.
 * Arabic and English are both shown, whatever the UI language is.
 */
@Composable
fun DisclosureDialog(onAccept: () -> Unit, onCancel: () -> Unit) {
    AlertDialog(
        onDismissRequest = onCancel,
        containerColor = CapjiColors.Card,
        title = {
            Text(stringResource(R.string.disclosure_title), color = CapjiColors.Text, fontSize = 18.sp)
        },
        text = {
            Column(
                Modifier
                    .heightIn(max = 380.dp)
                    .verticalScroll(rememberScrollState())
                    .testTag("disclosure_text"),
            ) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    Text(
                        text = stringResource(R.string.disclosure_body_ar),
                        color = CapjiColors.Text,
                        fontSize = 14.sp,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Spacer(Modifier.height(12.dp))
                HorizontalDivider(color = CapjiColors.Border)
                Spacer(Modifier.height(12.dp))
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Text(
                        text = stringResource(R.string.disclosure_body_en),
                        color = CapjiColors.TextDim,
                        fontSize = 14.sp,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onAccept,
                colors = ButtonDefaults.buttonColors(containerColor = CapjiColors.Cyan, contentColor = CapjiColors.Bg),
                modifier = Modifier.testTag("disclosure_agree"),
            ) { Text(stringResource(R.string.disclosure_agree)) }
        },
        dismissButton = {
            TextButton(onClick = onCancel, modifier = Modifier.testTag("disclosure_cancel")) {
                Text(stringResource(R.string.disclosure_cancel), color = CapjiColors.TextDim)
            }
        },
    )
}

/** Username/password for an imported OpenVPN profile that uses `auth-user-pass`. */
@Composable
fun CredentialsDialog(profileName: String, onConfirm: (String, String) -> Unit, onCancel: () -> Unit) {
    var user by remember { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onCancel,
        containerColor = CapjiColors.Card,
        title = { Text(stringResource(R.string.credentials_title), color = CapjiColors.Text, fontSize = 18.sp) },
        text = {
            Column {
                Text(profileName, color = CapjiColors.TextDim, fontSize = 13.sp)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = user,
                    onValueChange = { user = it },
                    singleLine = true,
                    label = { Text(stringResource(R.string.credentials_user)) },
                    modifier = Modifier.fillMaxWidth().testTag("cred_user"),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = pass,
                    onValueChange = { pass = it },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    label = { Text(stringResource(R.string.credentials_pass)) },
                    modifier = Modifier.fillMaxWidth().testTag("cred_pass"),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(user.trim(), pass) },
                enabled = user.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = CapjiColors.Cyan, contentColor = CapjiColors.Bg),
                modifier = Modifier.testTag("cred_ok"),
            ) { Text(stringResource(R.string.credentials_ok)) }
        },
        dismissButton = {
            TextButton(onClick = onCancel) { Text(stringResource(R.string.cancel), color = CapjiColors.TextDim) }
        },
    )
}
