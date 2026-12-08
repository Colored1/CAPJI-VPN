package com.capji.vpn.activities

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.compose.runtime.LaunchedEffect
import com.capji.vpn.BuildConfig
import com.capji.vpn.data.SettingsStore
import com.capji.vpn.ui.CapjiApp
import com.capji.vpn.ui.MainViewModel
import com.capji.vpn.ui.UiEvent
import com.capji.vpn.ui.theme.CapjiTheme
import java.util.Locale

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()
    private var askedNotifications = false

    /** Applies the in-app language (Arabic by default) before any resource is read. */
    override fun attachBaseContext(newBase: Context) {
        val language = SettingsStore(newBase).language
        if (language == SettingsStore.LANG_SYSTEM) {
            super.attachBaseContext(newBase)
            return
        }
        val locale = Locale.forLanguageTag(language)
        Locale.setDefault(locale)
        val config = Configuration(newBase.resources.configuration)
        config.setLocale(locale)
        config.setLayoutDirection(locale)
        super.attachBaseContext(newBase.createConfigurationContext(config))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)

        setContent {
            val consentLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.StartActivityForResult(),
            ) { result -> viewModel.onVpnConsentResult(result.resultCode == RESULT_OK) }
            val notificationLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestPermission(),
            ) { }
            val pickLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.OpenDocument(),
            ) { uri -> if (uri != null) viewModel.onFilePicked(uri) }

            LaunchedEffect(Unit) {
                viewModel.events.collect { event ->
                    when (event) {
                        is UiEvent.Message ->
                            Toast.makeText(this@MainActivity, event.resId, Toast.LENGTH_LONG).show()
                        is UiEvent.LaunchVpnConsent -> consentLauncher.launch(event.intent)
                        UiEvent.RequestNotifications -> {
                            if (Build.VERSION.SDK_INT >= 33 && !askedNotifications &&
                                ContextCompat.checkSelfPermission(
                                    this@MainActivity,
                                    Manifest.permission.POST_NOTIFICATIONS,
                                ) != PackageManager.PERMISSION_GRANTED
                            ) {
                                askedNotifications = true
                                notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        }
                        UiEvent.PickProfileFile -> pickLauncher.launch(arrayOf("*/*"))
                        UiEvent.OpenAlwaysOnSettings -> openSafely(Intent(Settings.ACTION_VPN_SETTINGS))
                        is UiEvent.OpenUrl -> openSafely(Intent(Intent.ACTION_VIEW, event.url.toUri()))
                        UiEvent.Recreate -> recreate()
                    }
                }
            }

            CapjiTheme {
                CapjiApp(vm = viewModel, versionName = BuildConfig.VERSION_NAME)
            }
        }
    }

    private fun openSafely(intent: Intent) {
        try {
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            // Nothing on this device can handle it; ignore.
        }
    }
}
