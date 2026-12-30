package com.opendive.app

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager

/**
 * Automatically restarts Earth Alexa's Jarvis background listener after
 * the phone reboots if auto-start is enabled and Jarvis was active before
 * shutdown.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val settings = Settings(context)
        if (!settings.autoStartOnBoot || !settings.jarvisWasActive) return
        val hasMic = context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        if (!hasMic) return
        try {
            val svc = Intent(context, JarvisWakeService::class.java)
            context.startForegroundService(svc)
        } catch (_: Exception) {
            // OEM background restrictions may block boot start until app is opened once.
        }
    }
}
