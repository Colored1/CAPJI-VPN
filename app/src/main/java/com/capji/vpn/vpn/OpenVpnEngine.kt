package com.capji.vpn.vpn

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.IBinder
import com.capji.vpn.data.SplitPlan
import de.blinkt.openvpn.VpnProfile
import de.blinkt.openvpn.core.ConfigParser
import de.blinkt.openvpn.core.IOpenVPNServiceInternal
import de.blinkt.openvpn.core.OpenVPNService
import de.blinkt.openvpn.core.Preferences
import de.blinkt.openvpn.core.ProfileManager
import de.blinkt.openvpn.core.VPNLaunchHelper
import java.io.StringReader
import de.blinkt.openvpn.R as EngineR

/**
 * Thin, typed wrapper around the ics-openvpn engine: builds a [VpnProfile] from .ovpn text,
 * starts the system VpnService tunnel and stops it again.
 */
object OpenVpnEngine {

    class ProfileException(message: String) : Exception(message)

    fun buildProfile(
        context: Context,
        ovpnText: String,
        displayName: String,
        plan: SplitPlan,
        persistTun: Boolean,
        username: String = "",
        password: String = "",
    ): VpnProfile {
        val parser = ConfigParser()
        val profile: VpnProfile = try {
            parser.parseConfig(StringReader(ovpnText))
            parser.convertProfile()
        } catch (e: ConfigParser.ConfigParseError) {
            throw ProfileException(e.message ?: "Invalid OpenVPN profile")
        } catch (e: java.io.IOException) {
            throw ProfileException(e.message ?: "Invalid OpenVPN profile")
        }
        profile.mName = displayName
        // persist-tun keeps the tun device (and therefore blocks leaks) while the engine reconnects.
        profile.mPersistTun = persistTun
        profile.mAllowedAppsVpn = HashSet(plan.packages)
        profile.mAllowedAppsVpnAreDisallowed = plan.areDisallowed
        if (username.isNotEmpty()) {
            profile.mUsername = username
            profile.mPassword = password
        }
        val check = profile.checkProfile(context)
        if (check != EngineR.string.no_error_found) {
            throw ProfileException(context.getString(check))
        }
        return profile
    }

    /** True when the profile still needs a user name / password the user has not provided. */
    fun needsPassword(profile: VpnProfile): Boolean = profile.needUserPWInput(null, null) != 0

    /** Starts (or replaces) the tunnel. The VPN consent (VpnService.prepare) must already be granted. */
    fun start(context: Context, profile: VpnProfile, reason: String) {
        val app = context.applicationContext
        ProfileManager.setTemporaryProfile(app, profile)
        VPNLaunchHelper.startOpenVpn(profile, app, reason, true)
    }

    /** Stops the tunnel. */
    fun stop(context: Context) {
        val app = context.applicationContext
        ProfileManager.setConnectedVpnProfileDisconnected(app)
        val intent = Intent(app, OpenVPNService::class.java).apply { action = OpenVPNService.START_SERVICE }
        val connection = object : ServiceConnection {
            override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
                try {
                    IOpenVPNServiceInternal.Stub.asInterface(binder)?.stopVPN(false)
                } catch (_: Exception) {
                    // service already gone
                }
                try {
                    app.unbindService(this)
                } catch (_: Exception) {
                }
            }

            override fun onServiceDisconnected(name: ComponentName?) = Unit
        }
        try {
            app.bindService(intent, connection, Context.BIND_AUTO_CREATE)
        } catch (_: Exception) {
        }
    }

    /**
     * One-tap disconnect from the persistent notification: the engine would otherwise show a
     * confirmation dialog first.
     */
    fun disableDisconnectConfirmation(context: Context) {
        Preferences.getDefaultSharedPreferences(context.applicationContext)
            .edit().putBoolean("disableconfirmation", true).apply()
    }
}
