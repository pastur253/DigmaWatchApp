package com.digma.watchapp.service

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.digma.watchapp.DigmaApp

class BootCompletedReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context?, intent: Intent?) {
        val ctx = context?.applicationContext ?: return
        val action = intent?.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) {
            return
        }

        val app = DigmaApp.instance
        if (!app.settings.value.autoStartOnBoot) return
        if (!app.bleManager.hasSavedDeviceForAutoStart()) return

        val hasBlePermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.BLUETOOTH_CONNECT) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.BLUETOOTH) ==
                PackageManager.PERMISSION_GRANTED
        }
        if (!hasBlePermission) return

        app.bleManager.logDiagnostic("Автозапуск после события $action")
        WatchSyncService.start(ctx)
        if (app.isNotificationListenerEnabled()) {
            NotificationCollectorService.requestRebindIfEnabled(ctx)
        }
    }
}
