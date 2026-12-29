package com.digma.watchapp.service

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioManager
import android.media.RingtoneManager
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import android.view.KeyEvent
import androidx.core.app.NotificationCompat
import com.digma.watchapp.DigmaApp
import com.digma.watchapp.R
import com.digma.watchapp.ble.BleConnectionState
import com.digma.watchapp.model.WatchDevice
import com.digma.watchapp.protocol.DigmaProtocolCodec
import com.digma.watchapp.ui.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class WatchSyncService : Service() {

    companion object {
        private const val TAG = "WatchSyncService"
        private const val NOTIFICATION_ID = 1001

        fun start(context: Context) {
            val intent = Intent(context, WatchSyncService::class.java)
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            } catch (e: Exception) {
                Log.w(TAG, "Unable to start WatchSyncService", e)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, WatchSyncService::class.java)
            context.stopService(intent)
        }
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var syncJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val bleManager = DigmaApp.instance.bleManager
        val initialText = resolveStatusText(
            state = bleManager.connectionState.value,
            reconnecting = bleManager.isAutoReconnecting.value,
            saved = bleManager.savedDevice.value
        )
        val notification = buildForegroundNotification(initialText)

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        } catch (e: SecurityException) {
            Log.w(TAG, "Missing permission for connectedDevice foreground service", e)
            DigmaApp.instance.bleManager.logDiagnostic("Не удалось запустить фоновую службу (нет разрешения): ${e.localizedMessage}")
            stopSelf()
            return START_NOT_STICKY
        } catch (e: Exception) {
            Log.w(TAG, "Failed to promote WatchSyncService to foreground", e)
            DigmaApp.instance.bleManager.logDiagnostic("Не удалось запустить фоновую службу: ${e.localizedMessage}")
            stopSelf()
            return START_NOT_STICKY
        }

        observeConnectionAndSync()
        return START_STICKY
    }

    private fun resolveStatusText(
        state: BleConnectionState,
        reconnecting: Boolean,
        saved: WatchDevice?
    ): String = when (state) {
        is BleConnectionState.Connected -> "Подключено: ${state.deviceName}"
        is BleConnectionState.Connecting -> "Подключение: ${state.deviceName}"
        is BleConnectionState.Syncing -> "Синхронизация данных..."
        is BleConnectionState.Disconnected,
        is BleConnectionState.Error -> when {
            reconnecting && saved != null -> "Переподключение к ${saved.name}..."
            saved != null -> "Ожидание часов: ${saved.name}"
            else -> "Часы не выбраны"
        }
        BleConnectionState.Scanning -> "Поиск часов..."
    }

    private fun observeConnectionAndSync() {
        val bleManager = DigmaApp.instance.bleManager
        if (syncJob?.isActive == true) {
            updateNotification(
                resolveStatusText(
                    state = bleManager.connectionState.value,
                    reconnecting = bleManager.isAutoReconnecting.value,
                    saved = bleManager.savedDevice.value
                )
            )
            bleManager.connectSavedDeviceIfNeeded()
            return
        }
        syncJob = serviceScope.launch {
            bleManager.connectSavedDeviceIfNeeded()

            launch {
                combine(
                    bleManager.connectionState,
                    bleManager.isAutoReconnecting,
                    bleManager.savedDevice
                ) { state, reconnecting, saved ->
                    resolveStatusText(state, reconnecting, saved)
                }.collect { text ->
                    updateNotification(text)
                }
            }

            launch {
                bleManager.incomingEvents.collect { packet ->
                    if (packet is DigmaProtocolCodec.IncomingPacket.WatchEvent) {
                        handleWatchAction(packet.action)
                    }
                }
            }

            // Reconnect watchdog every 60s when saved watch is disconnected
            launch {
                while (isActive) {
                    delay(60_000L)
                    if (bleManager.connectionState.value is BleConnectionState.Disconnected ||
                        bleManager.connectionState.value is BleConnectionState.Error
                    ) {
                        bleManager.connectSavedDeviceIfNeeded()
                    }
                }
            }

            // Periodic sync loop every 15 minutes when connected
            while (isActive) {
                delay(15 * 60 * 1000L)
                if (bleManager.connectionState.value is BleConnectionState.Connected) {
                    bleManager.syncAll()
                }
            }
        }
    }

    private fun handleWatchAction(action: DigmaProtocolCodec.WatchAction) {
        val bleManager = DigmaApp.instance.bleManager
        when (action) {
            DigmaProtocolCodec.WatchAction.FIND_PHONE -> {
                bleManager.logDiagnostic("Событие с часов: Поиск телефона")
                triggerFindPhoneAlert()
            }
            DigmaProtocolCodec.WatchAction.MUSIC_PLAY_PAUSE -> {
                bleManager.logDiagnostic("Событие с часов: Музыка Play/Pause")
                dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
            }
            DigmaProtocolCodec.WatchAction.MUSIC_NEXT -> {
                bleManager.logDiagnostic("Событие с часов: Следующий трек")
                dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT)
            }
            DigmaProtocolCodec.WatchAction.MUSIC_PREV -> {
                bleManager.logDiagnostic("Событие с часов: Предыдущий трек")
                dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
            }
            DigmaProtocolCodec.WatchAction.CAMERA_SHUTTER,
            DigmaProtocolCodec.WatchAction.UNKNOWN -> Unit
        }
    }

    @Suppress("DEPRECATION")
    private fun triggerFindPhoneAlert() {
        try {
            val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val manager = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                manager?.defaultVibrator
            } else {
                getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (vibrator?.hasVibrator() == true) {
                val pattern = longArrayOf(0L, 350L, 200L, 350L, 200L, 350L)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator.vibrate(VibrationEffect.createWaveform(pattern, -1))
                } else {
                    vibrator.vibrate(pattern, -1)
                }
            }
        } catch (_: Exception) {
        }

        try {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            if (uri != null) {
                RingtoneManager.getRingtone(applicationContext, uri)?.play()
            }
        } catch (_: Exception) {
        }
    }

    private fun dispatchMediaKey(keyCode: Int) {
        try {
            val audioManager = getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
            val eventTime = SystemClock.uptimeMillis()
            audioManager.dispatchMediaKeyEvent(KeyEvent(eventTime, eventTime, KeyEvent.ACTION_DOWN, keyCode, 0))
            audioManager.dispatchMediaKeyEvent(KeyEvent(eventTime, eventTime, KeyEvent.ACTION_UP, keyCode, 0))
        } catch (_: Exception) {
        }
    }

    private fun buildForegroundNotification(contentText: String): Notification {
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, DigmaApp.CHANNEL_SYNC_SERVICE)
            .setContentTitle("Digma Smartline D3")
            .setContentText(contentText)
            .setSmallIcon(R.drawable.ic_watch)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    private fun updateNotification(contentText: String) {
        val notification = buildForegroundNotification(contentText)
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
        manager.notify(NOTIFICATION_ID, notification)
    }

    override fun onDestroy() {
        syncJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }
}
