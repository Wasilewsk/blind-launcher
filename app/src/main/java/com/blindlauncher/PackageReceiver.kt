package com.blindlauncher

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Watches for package install/remove/change events so the launcher can
 * auto-index new apps (and drop uninstalled ones) even while it is not open.
 */
class PackageReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_PACKAGE_ADDED,
            Intent.ACTION_PACKAGE_REMOVED,
            Intent.ACTION_PACKAGE_CHANGED,
            Intent.ACTION_PACKAGE_REPLACED -> {
                AppRepository.get(context).refresh()
            }
        }
    }
}
