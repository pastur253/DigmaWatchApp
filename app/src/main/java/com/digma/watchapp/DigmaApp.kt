package com.digma.watchapp

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import android.provider.Settings
import com.digma.watchapp.ble.BleManager
import com.digma.watchapp.ble.BleScanner
import com.digma.watchapp.model.WatchSettings
import com.digma.watchapp.service.NotificationCollectorService
import com.digma.watchapp.update.UpdateManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

class DigmaApp : Application() {

    companion object {
        const val CHANNEL_SYNC_SERVICE = "digma_watch_sync"
        private const val PREFS_SETTINGS = "digma_watch_settings"
        private const val KEY_24H = "is_24h"
        private const val KEY_AUTO_START_ON_BOOT = "auto_start_on_boot"
        private const val KEY_STEP_GOAL = "step_goal"
        private const val KEY_USER_AGE = "user_age_years"
        private const val KEY_USER_IS_MALE = "user_is_male"
        private const val KEY_USER_HEIGHT_CM = "user_height_cm"
        private const val KEY_USER_WEIGHT_KG = "user_weight_kg"
        private const val KEY_USE_METRIC_UNITS = "use_metric_units"
        private const val KEY_AUTO_HR_ENABLED = "auto_hr_enabled"
        private const val KEY_AUTO_HR_INTERVAL_MIN = "auto_hr_interval_min"
        private const val KEY_NOTIFICATIONS = "notifications_enabled"
        private const val KEY_CALLS = "forward_calls"
        private const val KEY_SMS = "forward_sms"
        private const val KEY_APPS = "forward_apps"
        private const val KEY_ALL_APPS = "forward_all_apps"
        private const val KEY_ALLOWED_PACKAGES = "allowed_packages"
        private const val KEY_SKIP_WHEN_SCREEN_ON = "skip_when_screen_on"
        private const val KEY_RESPECT_SYSTEM_DND = "respect_system_dnd"
        private const val KEY_IGNORE_SILENT_NOTIFS = "ignore_silent_notifs"
        private const val KEY_QUIET_HOURS_ENABLED = "quiet_hours_enabled"
        private const val KEY_QUIET_HOURS_START_H = "quiet_hours_start_h"
        private const val KEY_QUIET_HOURS_START_M = "quiet_hours_start_m"
        private const val KEY_QUIET_HOURS_END_H = "quiet_hours_end_h"
        private const val KEY_QUIET_HOURS_END_M = "quiet_hours_end_m"
        lateinit var instance: DigmaApp
            private set
    }

    lateinit var bleManager: BleManager
        private set

    lateinit var bleScanner: BleScanner
        private set

    lateinit var updateManager: UpdateManager
        private set

    private val _settings = MutableStateFlow(WatchSettings())
    val settings = _settings.asStateFlow()

    override fun onCreate() {
        super.onCreate()
        instance = this
        _settings.value = loadSettings()
        bleManager = BleManager(this, settingsProvider = { _settings.value })
        bleScanner = BleScanner(this)
        updateManager = UpdateManager(this)

        createNotificationChannels()

        if (isNotificationListenerEnabled()) {
            NotificationCollectorService.requestRebindIfEnabled(this)
        }
    }

    fun updateSettings(newSettings: WatchSettings) {
        val previous = _settings.value
        _settings.value = newSettings
        saveSettings(newSettings)
        if (::bleManager.isInitialized) {
            bleManager.onSettingsUpdated(previous, newSettings)
        }
    }

    fun isNotificationListenerEnabled(): Boolean {
        val flat = Settings.Secure.getString(contentResolver, "enabled_notification_listeners")
            ?: return false
        return flat.split(':').any { entry ->
            entry.contains(packageName, ignoreCase = false)
        }
    }

    private fun loadSettings(): WatchSettings {
        val prefs = getSharedPreferences(PREFS_SETTINGS, Context.MODE_PRIVATE)
        val defaults = WatchSettings()
        val savedPackages = prefs.getStringSet(KEY_ALLOWED_PACKAGES, null)
            ?.toSet()
            ?.let { existing ->
                // Preserve user list if explicitly saved, while upgrading defaults with exteraGram if missing.
                if (prefs.contains(KEY_ALL_APPS)) existing else existing + "com.exteragram.messenger"
            }
            ?: defaults.allowedPackages
        return WatchSettings(
            is24HourFormat = prefs.getBoolean(KEY_24H, defaults.is24HourFormat),
            autoStartOnBoot = prefs.getBoolean(KEY_AUTO_START_ON_BOOT, defaults.autoStartOnBoot),
            stepGoal = prefs.getInt(KEY_STEP_GOAL, defaults.stepGoal).coerceIn(1_000, 100_000),
            userAgeYears = prefs.getInt(KEY_USER_AGE, defaults.userAgeYears).coerceIn(5, 120),
            userIsMale = prefs.getBoolean(KEY_USER_IS_MALE, defaults.userIsMale),
            userHeightCm = prefs.getInt(KEY_USER_HEIGHT_CM, defaults.userHeightCm).coerceIn(80, 230),
            userWeightKg = prefs.getInt(KEY_USER_WEIGHT_KG, defaults.userWeightKg).coerceIn(25, 220),
            useMetricUnits = prefs.getBoolean(KEY_USE_METRIC_UNITS, defaults.useMetricUnits),
            autoHeartRateEnabled = prefs.getBoolean(KEY_AUTO_HR_ENABLED, defaults.autoHeartRateEnabled),
            autoHeartRateIntervalMinutes = prefs.getInt(KEY_AUTO_HR_INTERVAL_MIN, defaults.autoHeartRateIntervalMinutes).coerceIn(5, 240),
            notificationsEnabled = prefs.getBoolean(KEY_NOTIFICATIONS, defaults.notificationsEnabled),
            forwardCalls = prefs.getBoolean(KEY_CALLS, defaults.forwardCalls),
            forwardSms = prefs.getBoolean(KEY_SMS, defaults.forwardSms),
            forwardApps = prefs.getBoolean(KEY_APPS, defaults.forwardApps),
            forwardAllApps = prefs.getBoolean(KEY_ALL_APPS, defaults.forwardAllApps),
            allowedPackages = savedPackages,
            skipNotificationsWhenScreenOn = prefs.getBoolean(KEY_SKIP_WHEN_SCREEN_ON, defaults.skipNotificationsWhenScreenOn),
            respectSystemDnd = prefs.getBoolean(KEY_RESPECT_SYSTEM_DND, defaults.respectSystemDnd),
            ignoreSilentNotifications = prefs.getBoolean(KEY_IGNORE_SILENT_NOTIFS, defaults.ignoreSilentNotifications),
            quietHoursEnabled = prefs.getBoolean(KEY_QUIET_HOURS_ENABLED, defaults.quietHoursEnabled),
            quietHoursStartHour = prefs.getInt(KEY_QUIET_HOURS_START_H, defaults.quietHoursStartHour),
            quietHoursStartMinute = prefs.getInt(KEY_QUIET_HOURS_START_M, defaults.quietHoursStartMinute),
            quietHoursEndHour = prefs.getInt(KEY_QUIET_HOURS_END_H, defaults.quietHoursEndHour),
            quietHoursEndMinute = prefs.getInt(KEY_QUIET_HOURS_END_M, defaults.quietHoursEndMinute)
        )
    }

    private fun saveSettings(settings: WatchSettings) {
        getSharedPreferences(PREFS_SETTINGS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_24H, settings.is24HourFormat)
            .putBoolean(KEY_AUTO_START_ON_BOOT, settings.autoStartOnBoot)
            .putInt(KEY_STEP_GOAL, settings.stepGoal)
            .putInt(KEY_USER_AGE, settings.userAgeYears)
            .putBoolean(KEY_USER_IS_MALE, settings.userIsMale)
            .putInt(KEY_USER_HEIGHT_CM, settings.userHeightCm)
            .putInt(KEY_USER_WEIGHT_KG, settings.userWeightKg)
            .putBoolean(KEY_USE_METRIC_UNITS, settings.useMetricUnits)
            .putBoolean(KEY_AUTO_HR_ENABLED, settings.autoHeartRateEnabled)
            .putInt(KEY_AUTO_HR_INTERVAL_MIN, settings.autoHeartRateIntervalMinutes)
            .putBoolean(KEY_NOTIFICATIONS, settings.notificationsEnabled)
            .putBoolean(KEY_CALLS, settings.forwardCalls)
            .putBoolean(KEY_SMS, settings.forwardSms)
            .putBoolean(KEY_APPS, settings.forwardApps)
            .putBoolean(KEY_ALL_APPS, settings.forwardAllApps)
            .putStringSet(KEY_ALLOWED_PACKAGES, settings.allowedPackages.toSet())
            .putBoolean(KEY_SKIP_WHEN_SCREEN_ON, settings.skipNotificationsWhenScreenOn)
            .putBoolean(KEY_RESPECT_SYSTEM_DND, settings.respectSystemDnd)
            .putBoolean(KEY_IGNORE_SILENT_NOTIFS, settings.ignoreSilentNotifications)
            .putBoolean(KEY_QUIET_HOURS_ENABLED, settings.quietHoursEnabled)
            .putInt(KEY_QUIET_HOURS_START_H, settings.quietHoursStartHour)
            .putInt(KEY_QUIET_HOURS_START_M, settings.quietHoursStartMinute)
            .putInt(KEY_QUIET_HOURS_END_H, settings.quietHoursEndHour)
            .putInt(KEY_QUIET_HOURS_END_M, settings.quietHoursEndMinute)
            .apply()
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val name = "Синхронизация с часами"
            val descriptionText = "Фоновая поддержка соединения с Digma Smartline D3"
            val importance = NotificationManager.IMPORTANCE_LOW
            val channel = NotificationChannel(CHANNEL_SYNC_SERVICE, name, importance).apply {
                description = descriptionText
            }
            val notificationManager: NotificationManager =
                getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(channel)
        }
    }
}
