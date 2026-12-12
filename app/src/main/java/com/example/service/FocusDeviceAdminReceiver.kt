package com.example.service

import android.app.admin.DeviceAdminReceiver
import android.content.Context
import android.content.Intent
import android.widget.Toast

class FocusDeviceAdminReceiver : DeviceAdminReceiver() {
    override fun onEnabled(context: Context, intent: Intent) {
        Toast.makeText(context, "FocusWall Uninstall Guard enabled", Toast.LENGTH_SHORT).show()
    }

    override fun onDisableRequested(context: Context, intent: Intent): CharSequence {
        return "Parent PIN verification is required in FocusWall before disabling Uninstall Guard."
    }

    override fun onDisabled(context: Context, intent: Intent) {
        Toast.makeText(context, "FocusWall Uninstall Guard disabled", Toast.LENGTH_SHORT).show()
    }
}
