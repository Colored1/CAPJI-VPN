package com.capji.vpn

import android.app.Activity
import android.app.Application
import android.os.Bundle
import com.capji.vpn.vpn.ConnectionManager
import de.blinkt.openvpn.activities.DisconnectVPN
import de.blinkt.openvpn.core.ICSOpenVPNApplication

/**
 * Extends the engine's Application: it sets up the status relay between the `:openvpn` process and
 * the UI process, and notification channels. This class also runs inside the `:openvpn` process.
 */
class CapjiApplication : ICSOpenVPNApplication() {

    override fun onCreate() {
        super.onCreate()
        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            override fun onActivityResumed(activity: Activity) {
                // The engine's notification "Disconnect" action opens DisconnectVPN: tell the manager the
                // user ended the tunnel, so auto-reconnect does not bring it back.
                if (activity is DisconnectVPN) ConnectionManager.peek()?.onExternalDisconnect()
            }

            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
            override fun onActivityStarted(activity: Activity) = Unit
            override fun onActivityPaused(activity: Activity) = Unit
            override fun onActivityStopped(activity: Activity) = Unit
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
            override fun onActivityDestroyed(activity: Activity) = Unit
        })
    }
}
