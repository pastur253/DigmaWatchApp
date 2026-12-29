package com.digma.watchapp.ui.screens

import android.app.TimePickerDialog
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Watch
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import com.digma.watchapp.model.AppItem
import com.digma.watchapp.service.NotificationRelayPolicy
import com.digma.watchapp.ui.theme.PrimaryCyan
import com.digma.watchapp.ui.theme.StatusConnected
import com.digma.watchapp.ui.theme.StatusConnecting
import com.digma.watchapp.ui.viewmodel.WatchViewModel
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val LAST_CHECK_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm")

@Composable
fun SettingsScreen(viewModel: WatchViewModel) {
    val settings by viewModel.settings.collectAsState()
    val context = LocalContext.current
    val lifecycleOwner = context as? LifecycleOwner
    val scrollState = rememberScrollState()

    val updatePrefs = viewModel.updatePreferences
    var autoCheckUpdates by remember { mutableStateOf(updatePrefs.autoCheckEnabled) }
    var notificationAccessGranted by remember { mutableStateOf(viewModel.isNotificationListenerEnabled()) }
    var ignoringBatteryOptimizations by remember { mutableStateOf(viewModel.isIgnoringBatteryOptimizations()) }
    val notificationListenerConnected by viewModel.isNotificationListenerConnected.collectAsState()
    val installedApps by viewModel.installedApps.collectAsState()
    val isLoadingApps by viewModel.isLoadingApps.collectAsState()
    var showAppPickerDialog by remember { mutableStateOf(false) }
    var customPackageInput by remember { mutableStateOf("") }

    var ageInput by remember(settings.userAgeYears) { mutableStateOf(settings.userAgeYears.toString()) }
    var heightInput by remember(settings.userHeightCm) { mutableStateOf(settings.userHeightCm.toString()) }
    var weightInput by remember(settings.userWeightKg) { mutableStateOf(settings.userWeightKg.toString()) }
    var isMaleDraft by remember(settings.userIsMale) { mutableStateOf(settings.userIsMale) }
    var profileSavedFeedback by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        val lifecycle = lifecycleOwner?.lifecycle
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                notificationAccessGranted = viewModel.isNotificationListenerEnabled()
                ignoringBatteryOptimizations = viewModel.isIgnoringBatteryOptimizations()
                if (notificationAccessGranted && !viewModel.isNotificationListenerConnected.value) {
                    viewModel.requestNotificationListenerRebind()
                }
            }
        }
        lifecycle?.addObserver(observer)
        onDispose {
            lifecycle?.removeObserver(observer)
        }
    }

    if (showAppPickerDialog) {
        AppPickerDialog(
            installedApps = installedApps,
            isLoading = isLoadingApps,
            allowedPackages = settings.allowedPackages,
            onTogglePackage = { viewModel.toggleAllowedPackage(it) },
            onSelectAll = { viewModel.setAllAllowedPackages(it) },
            onClearAll = { viewModel.setAllAllowedPackages(emptySet()) },
            onDismiss = { showAppPickerDialog = false }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(16.dp)
            .verticalScroll(scrollState),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "Настройки",
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )

        // --- Notification Service Access Card ---
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                val serviceReady = notificationAccessGranted && notificationListenerConnected
                val statusColor = when {
                    serviceReady -> StatusConnected
                    notificationAccessGranted -> StatusConnecting
                    else -> StatusConnecting
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.Notifications,
                        contentDescription = null,
                        tint = statusColor
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = when {
                            serviceReady -> "Служба уведомлений активна"
                            notificationAccessGranted -> "Доступ выдан, но служба не привязана"
                            else -> "Требуется доступ к уведомлениям"
                        },
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = statusColor
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = when {
                        serviceReady ->
                            "Android разрешил чтение уведомлений и подключил службу. Сообщения будут автоматически пересылаться на часы."
                        notificationAccessGranted ->
                            "Галочка в настройках включена, но Android ещё не подключил службу (часто бывает после обновления APK). Нажмите «Переподключить службу» или выключите и снова включите доступ в настройках."
                        else ->
                            "Для пересылки сообщений из exteraGram, Telegram и других мессенджеров разрешите доступ к уведомлениям в системе Android. На Android 13+ может потребоваться разрешить «Ограниченные настройки» в «О приложении»."
                    },
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(12.dp))
                if (notificationAccessGranted && !notificationListenerConnected) {
                    Button(
                        onClick = { viewModel.requestNotificationListenerRebind() },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryCyan)
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, tint = Color.Black)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Переподключить службу", color = Color.Black, fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }
                OutlinedButton(
                    onClick = {
                        val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                        context.startActivity(intent)
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Открыть системные настройки уведомлений", color = PrimaryCyan)
                }
            }
        }

        // --- Notifications Filtering Card ---
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Уведомления на часах",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                SettingSwitchRow(
                    title = "Включить пересылку уведомлений",
                    subtitle = "Вибрация и вывод текста на часы",
                    checked = settings.notificationsEnabled,
                    onCheckedChange = { viewModel.updateSettings(settings.copy(notificationsEnabled = it)) }
                )

                if (settings.notificationsEnabled) {
                    SettingSwitchRow(
                        title = "Не отправлять при включённом экране",
                        subtitle = "Кроме входящих звонков",
                        checked = settings.skipNotificationsWhenScreenOn,
                        onCheckedChange = { viewModel.updateSettings(settings.copy(skipNotificationsWhenScreenOn = it)) }
                    )

                    SettingSwitchRow(
                        title = "Учитывать системный «Не беспокоить»",
                        subtitle = "Отключать пересылку при активном DND Android",
                        checked = settings.respectSystemDnd,
                        onCheckedChange = { viewModel.updateSettings(settings.copy(respectSystemDnd = it)) }
                    )

                    SettingSwitchRow(
                        title = "Игнорировать беззвучные уведомления",
                        subtitle = "Пропускать тихие и фоновые оповещения",
                        checked = settings.ignoreSilentNotifications,
                        onCheckedChange = { viewModel.updateSettings(settings.copy(ignoreSilentNotifications = it)) }
                    )
                    // --- Scheduled Quiet Hours (DND) ---
                    SettingSwitchRow(
                        title = "Отключение по графику (тихие часы)",
                        subtitle = if (settings.quietHoursEnabled) {
                            if (settings.is24HourFormat) {
                                String.format(
                                    Locale.US,
                                    "Не отправлять на часы с %02d:%02d до %02d:%02d",
                                    settings.quietHoursStartHour,
                                    settings.quietHoursStartMinute,
                                    settings.quietHoursEndHour,
                                    settings.quietHoursEndMinute
                                )
                            } else {
                                val startAmPm = if (settings.quietHoursStartHour < 12) "AM" else "PM"
                                val startH = when (val rem = settings.quietHoursStartHour % 12) { 0 -> 12 else -> rem }
                                val endAmPm = if (settings.quietHoursEndHour < 12) "AM" else "PM"
                                val endH = when (val rem = settings.quietHoursEndHour % 12) { 0 -> 12 else -> rem }
                                String.format(
                                    Locale.US,
                                    "Не отправлять на часы с %d:%02d %s до %d:%02d %s",
                                    startH, settings.quietHoursStartMinute, startAmPm,
                                    endH, settings.quietHoursEndMinute, endAmPm
                                )
                            }
                        } else {
                            "Не беспокоить на часах в заданное время"
                        },
                        checked = settings.quietHoursEnabled,
                        onCheckedChange = { viewModel.updateSettings(settings.copy(quietHoursEnabled = it)) }
                    )

                    if (settings.quietHoursEnabled) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Период отключения уведомлений:",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                TimePickerField(
                                    label = "Начало",
                                    hour = settings.quietHoursStartHour,
                                    minute = settings.quietHoursStartMinute,
                                    is24Hour = settings.is24HourFormat,
                                    modifier = Modifier.weight(1f),
                                    onTimeSelected = { h, m ->
                                        viewModel.updateSettings(settings.copy(quietHoursStartHour = h, quietHoursStartMinute = m))
                                    }
                                )
                                TimePickerField(
                                    label = "Окончание",
                                    hour = settings.quietHoursEndHour,
                                    minute = settings.quietHoursEndMinute,
                                    is24Hour = settings.is24HourFormat,
                                    modifier = Modifier.weight(1f),
                                    onTimeSelected = { h, m ->
                                        viewModel.updateSettings(settings.copy(quietHoursEndHour = h, quietHoursEndMinute = m))
                                    }
                                )
                            }
                            Text(
                                text = "В это время уведомления не будут передаваться на часы и вибрировать (поддерживается переход через полночь).",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    SettingSwitchRow(
                        title = "Входящие звонки",
                        subtitle = "Оповещение о звонке",
                        checked = settings.forwardCalls,
                        onCheckedChange = { viewModel.updateSettings(settings.copy(forwardCalls = it)) }
                    )

                    SettingSwitchRow(
                        title = "SMS-сообщения",
                        subtitle = "Оповещение о новых SMS",
                        checked = settings.forwardSms,
                        onCheckedChange = { viewModel.updateSettings(settings.copy(forwardSms = it)) }
                    )

                    SettingSwitchRow(
                        title = "Мессенджеры и приложения",
                        subtitle = "Пересылка сообщений из приложений",
                        checked = settings.forwardApps,
                        onCheckedChange = { viewModel.updateSettings(settings.copy(forwardApps = it)) }
                    )

                    if (settings.forwardApps) {
                        SettingSwitchRow(
                            title = "Все приложения и мессенджеры",
                            subtitle = "exteraGram, Telegram, WhatsApp и любые другие",
                            checked = settings.forwardAllApps,
                            onCheckedChange = { viewModel.updateSettings(settings.copy(forwardAllApps = it)) }
                        )

                        if (!settings.forwardAllApps) {
                            Text(
                                text = "Выбранные приложения для часов:",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Button(
                                onClick = {
                                    viewModel.loadInstalledApps()
                                    showAppPickerDialog = true
                                },
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(containerColor = PrimaryCyan)
                            ) {
                                Icon(Icons.Default.Apps, contentDescription = null, tint = Color.Black)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (settings.allowedPackages.isEmpty()) {
                                        "Выбрать приложения для часов"
                                    } else {
                                        "Выбрать приложения (${settings.allowedPackages.size})"
                                    },
                                    color = Color.Black,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }

                            Text(
                                text = "Быстрый выбор популярных мессенджеров:",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            NotificationRelayPolicy.POPULAR_MESSENGERS.chunked(2).forEach { pair ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    pair.forEach { preset ->
                                        val selected = settings.allowedPackages.contains(preset.packageName)
                                        FilterChip(
                                            selected = selected,
                                            onClick = {
                                                val updated = if (selected) {
                                                    settings.allowedPackages - preset.packageName
                                                } else {
                                                    settings.allowedPackages + preset.packageName
                                                }
                                                viewModel.updateSettings(settings.copy(allowedPackages = updated))
                                            },
                                            label = {
                                                Text(
                                                    text = preset.displayName,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            },
                                            leadingIcon = if (selected) {
                                                {
                                                    Icon(
                                                        Icons.Default.Check,
                                                        contentDescription = null
                                                    )
                                                }
                                            } else {
                                                null
                                            },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = PrimaryCyan.copy(alpha = 0.2f),
                                                selectedLabelColor = PrimaryCyan,
                                                selectedLeadingIconColor = PrimaryCyan
                                            ),
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    if (pair.size == 1) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }

                            val presetPackages = NotificationRelayPolicy.POPULAR_MESSENGERS
                                .map { it.packageName }
                                .toSet()
                            val customPackages = settings.allowedPackages
                                .filter { it !in presetPackages }
                                .sorted()

                            if (customPackages.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "Дополнительно выбрано (${customPackages.size}):",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                val displayedCustom = if (customPackages.size <= 5) customPackages else customPackages.take(4)
                                displayedCustom.forEach { pkg ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = pkg,
                                            fontSize = 12.sp,
                                            color = PrimaryCyan,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        IconButton(
                                            onClick = {
                                                viewModel.updateSettings(
                                                    settings.copy(allowedPackages = settings.allowedPackages - pkg)
                                                )
                                            }
                                        ) {
                                            Icon(
                                                Icons.Default.Close,
                                                contentDescription = "Удалить $pkg",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                                if (customPackages.size > 5) {
                                    val remaining = customPackages.size - 4
                                    TextButton(
                                        onClick = {
                                            viewModel.loadInstalledApps()
                                            showAppPickerDialog = true
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "И еще $remaining прил. (настроить в диалоге выбора)",
                                            fontSize = 12.sp,
                                            color = PrimaryCyan
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Добавить пакет вручную:",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = customPackageInput,
                                    onValueChange = { customPackageInput = it },
                                    placeholder = { Text("com.example.messenger", fontSize = 12.sp) },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedButton(
                                    onClick = {
                                        val pkg = customPackageInput.trim()
                                        if (pkg.contains(".")) {
                                            viewModel.updateSettings(
                                                settings.copy(allowedPackages = settings.allowedPackages + pkg)
                                            )
                                            customPackageInput = ""
                                        }
                                    }
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = "Добавить пакет", tint = PrimaryCyan)
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Button(
                        onClick = {
                            viewModel.sendTestNotification(
                                title = "Digma D3",
                                message = "Тестовое уведомление успешно доставлено!"
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, tint = PrimaryCyan)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Отправить тестовое уведомление", color = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        }

        // --- Background Reliability & Auto-start Card (FR-01) ---
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.BatteryChargingFull,
                        contentDescription = null,
                        tint = if (ignoringBatteryOptimizations) StatusConnected else StatusConnecting
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Фоновая работа и автозапуск",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                SettingSwitchRow(
                    title = "Автозапуск после перезагрузки",
                    subtitle = "Подключать сохранённые часы после ребута и обновления",
                    checked = settings.autoStartOnBoot,
                    onCheckedChange = { viewModel.updateSettings(settings.copy(autoStartOnBoot = it)) }
                )

                Text(
                    text = if (ignoringBatteryOptimizations) {
                        "Оптимизация батареи отключена — фоновая служба защищена от выгрузки Android."
                    } else {
                        "Включена системная оптимизация батареи: Android может останавливать переподключение и уведомления."
                    },
                    fontSize = 12.sp,
                    color = if (ignoringBatteryOptimizations) StatusConnected else MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (!ignoringBatteryOptimizations) {
                    OutlinedButton(
                        onClick = {
                            try {
                                val intent = Intent(
                                    Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                                    Uri.parse("package:${context.packageName}")
                                )
                                context.startActivity(intent)
                            } catch (_: ActivityNotFoundException) {
                                context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Отключить оптимизацию батареи", color = PrimaryCyan)
                    }
                }

                Text(
                    text = "Совет для Xiaomi/HyperOS, Samsung One UI и Huawei EMUI: в настройках приложения выберите режим батареи «Без ограничений» и разрешите автозапуск.",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // --- User Profile & Daily Step Goal Card (FR-02) ---
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Person, contentDescription = null, tint = PrimaryCyan)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Профиль и цель активности",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                // Step goal stepper + presets
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Цель шагов в день",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${settings.stepGoal} шагов",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = PrimaryCyan
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                val updated = (settings.stepGoal - 500).coerceIn(1_000, 100_000)
                                viewModel.updateSettings(settings.copy(stepGoal = updated))
                            },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                        ) {
                            Text("−500", color = PrimaryCyan, fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = {
                                val updated = (settings.stepGoal + 500).coerceIn(1_000, 100_000)
                                viewModel.updateSettings(settings.copy(stepGoal = updated))
                            },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                        ) {
                            Text("+500", color = PrimaryCyan, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(6000, 8000, 10000, 12000).forEach { preset ->
                        val label = "${preset / 1000}k"
                        FilterChip(
                            selected = settings.stepGoal == preset,
                            onClick = { viewModel.updateSettings(settings.copy(stepGoal = preset)) },
                            label = { Text(label, fontSize = 12.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PrimaryCyan.copy(alpha = 0.2f),
                                selectedLabelColor = PrimaryCyan
                            ),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Gender
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Пол:",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FilterChip(
                        selected = isMaleDraft,
                        onClick = {
                            isMaleDraft = true
                            profileSavedFeedback = false
                        },
                        label = { Text("Муж.") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PrimaryCyan.copy(alpha = 0.2f),
                            selectedLabelColor = PrimaryCyan
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = !isMaleDraft,
                        onClick = {
                            isMaleDraft = false
                            profileSavedFeedback = false
                        },
                        label = { Text("Жен.") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PrimaryCyan.copy(alpha = 0.2f),
                            selectedLabelColor = PrimaryCyan
                        ),
                        modifier = Modifier.weight(1f)
                    )
                }

                // Age, Height, Weight
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = ageInput,
                        onValueChange = {
                            if (it.length <= 3) {
                                ageInput = it.filter { ch -> ch.isDigit() }
                                profileSavedFeedback = false
                            }
                        },
                        label = { Text("Возраст", fontSize = 11.sp) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = heightInput,
                        onValueChange = {
                            if (it.length <= 3) {
                                heightInput = it.filter { ch -> ch.isDigit() }
                                profileSavedFeedback = false
                            }
                        },
                        label = { Text("Рост (см)", fontSize = 11.sp) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = weightInput,
                        onValueChange = {
                            if (it.length <= 3) {
                                weightInput = it.filter { ch -> ch.isDigit() }
                                profileSavedFeedback = false
                            }
                        },
                        label = { Text("Вес (кг)", fontSize = 11.sp) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }

                SettingSwitchRow(
                    title = "Метрические единицы (км, кг)",
                    subtitle = "Выключите для отображения дистанции в милях",
                    checked = settings.useMetricUnits,
                    onCheckedChange = { viewModel.updateSettings(settings.copy(useMetricUnits = it)) }
                )

                Button(
                    onClick = {
                        val age = ageInput.toIntOrNull()?.coerceIn(5, 120) ?: settings.userAgeYears
                        val height = heightInput.toIntOrNull()?.coerceIn(80, 230) ?: settings.userHeightCm
                        val weight = weightInput.toIntOrNull()?.coerceIn(25, 220) ?: settings.userWeightKg
                        ageInput = age.toString()
                        heightInput = height.toString()
                        weightInput = weight.toString()
                        viewModel.updateSettings(
                            settings.copy(
                                userAgeYears = age,
                                userIsMale = isMaleDraft,
                                userHeightCm = height,
                                userWeightKg = weight
                            )
                        )
                        viewModel.syncUserProfileAndGoal()
                        profileSavedFeedback = true
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryCyan)
                ) {
                    Text(
                        text = if (profileSavedFeedback) "Сохранено и отправлено" else "Сохранить и отправить на часы",
                        color = Color.Black,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // --- Watch Preferences Card ---
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Tune, contentDescription = null, tint = PrimaryCyan)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Параметры часов",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                SettingSwitchRow(
                    title = "24-часовой формат времени",
                    subtitle = "13:00 вместо 1:00 PM в расписании приложения",
                    checked = settings.is24HourFormat,
                    onCheckedChange = { viewModel.updateSettings(settings.copy(is24HourFormat = it)) }
                )

                SettingSwitchRow(
                    title = "Автозамер пульса",
                    subtitle = "Периодическое измерение пульса часами (0x19)",
                    checked = settings.autoHeartRateEnabled,
                    onCheckedChange = { viewModel.updateSettings(settings.copy(autoHeartRateEnabled = it)) }
                )

                if (settings.autoHeartRateEnabled) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(15, 30, 60).forEach { minutes ->
                            FilterChip(
                                selected = settings.autoHeartRateIntervalMinutes == minutes,
                                onClick = {
                                    viewModel.updateSettings(
                                        settings.copy(autoHeartRateIntervalMinutes = minutes)
                                    )
                                },
                                label = { Text("$minutes мин") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = PrimaryCyan.copy(alpha = 0.2f),
                                    selectedLabelColor = PrimaryCyan
                                ),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        // --- In-App Updates Card ---
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.SystemUpdate, contentDescription = null, tint = PrimaryCyan)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Обновления приложения",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                SettingSwitchRow(
                    title = "Автопроверка обновлений",
                    subtitle = "Проверять новые версии при запуске",
                    checked = autoCheckUpdates,
                    onCheckedChange = {
                        autoCheckUpdates = it
                        updatePrefs.autoCheckEnabled = it
                    }
                )

                val lastCheckText = if (updatePrefs.lastCheckTime > 0) {
                    val formatted = Instant.ofEpochMilli(updatePrefs.lastCheckTime)
                        .atZone(ZoneId.systemDefault())
                        .format(LAST_CHECK_FORMATTER)
                    "Последняя проверка: $formatted"
                } else {
                    "Проверка еще не выполнялась"
                }

                Text(
                    text = lastCheckText,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { viewModel.checkForUpdates(isManual = true) },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryCyan)
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, tint = Color.Black)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Проверить", color = Color.Black, fontWeight = FontWeight.Bold)
                    }

                    OutlinedButton(
                        onClick = {
                            val url = "https://github.com/${updatePrefs.repositoryOwner}/${updatePrefs.repositoryName}/releases"
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, tint = PrimaryCyan)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("GitHub", color = PrimaryCyan)
                    }
                }
            }
        }

        // --- About Section ---
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Watch, contentDescription = null, tint = PrimaryCyan)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "О приложении",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "DigmaWatchApp v${viewModel.getCurrentVersionName()}\nПоддержка часов Digma Smartline D3 (Telink TLSR8251 SoC).\nОткрытая альтернатива удаленному приложению AdorHealth.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.Black,
                checkedTrackColor = PrimaryCyan
            )
        )
    }
}

@Composable
fun TimePickerField(
    label: String,
    hour: Int,
    minute: Int,
    is24Hour: Boolean,
    modifier: Modifier = Modifier,
    onTimeSelected: (Int, Int) -> Unit
) {
    val context = LocalContext.current
    val formattedTime = if (is24Hour) {
        String.format(Locale.US, "%02d:%02d", hour, minute)
    } else {
        val amPm = if (hour < 12) "AM" else "PM"
        val h = when (val rem = hour % 12) {
            0 -> 12
            else -> rem
        }
        String.format(Locale.US, "%d:%02d %s", h, minute, amPm)
    }

    Card(
        onClick = {
            TimePickerDialog(
                context,
                { _, selectedHour, selectedMinute ->
                    onTimeSelected(selectedHour, selectedMinute)
                },
                hour,
                minute,
                is24Hour
            ).show()
        },
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = label,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = formattedTime,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = PrimaryCyan
                )
            }
            Icon(
                Icons.Default.AccessTime,
                contentDescription = null,
                tint = PrimaryCyan,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
fun AppIconImage(icon: ImageBitmap?, modifier: Modifier = Modifier) {
    if (icon != null) {
        Image(
            bitmap = icon,
            contentDescription = null,
            modifier = modifier
        )
    } else {
        Box(
            modifier = modifier.background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Default.Apps,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = PrimaryCyan
            )
        }
    }
}

@Composable
fun AppPickerDialog(
    installedApps: List<AppItem>,
    isLoading: Boolean,
    allowedPackages: Set<String>,
    onTogglePackage: (String) -> Unit,
    onSelectAll: (Set<String>) -> Unit,
    onClearAll: () -> Unit,
    onDismiss: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var showOnlySelected by remember { mutableStateOf(false) }

    val filteredApps = remember(installedApps, searchQuery, showOnlySelected, allowedPackages) {
        installedApps.filter { app ->
            val matchesSearch = searchQuery.isBlank() ||
                app.appName.contains(searchQuery, ignoreCase = true) ||
                app.packageName.contains(searchQuery, ignoreCase = true)
            val matchesSelected = !showOnlySelected || allowedPackages.contains(app.packageName)
            matchesSearch && matchesSelected
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.85f),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
                    .imePadding()
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Приложения для часов",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Выбрано: ${allowedPackages.size} из ${installedApps.size}",
                            fontSize = 12.sp,
                            color = PrimaryCyan
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Закрыть")
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Search Bar
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Поиск по названию или пакету...", fontSize = 13.sp) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = PrimaryCyan) },
                    trailingIcon = if (searchQuery.isNotEmpty()) {
                        {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "Очистить")
                            }
                        }
                    } else null,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(8.dp))

                // Filter Chips (equal width)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = !showOnlySelected,
                        onClick = { showOnlySelected = false },
                        label = {
                            Text(
                                text = "Все (${installedApps.size})",
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PrimaryCyan.copy(alpha = 0.2f),
                            selectedLabelColor = PrimaryCyan
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = showOnlySelected,
                        onClick = { showOnlySelected = true },
                        label = {
                            Text(
                                text = "Выбранные (${allowedPackages.size})",
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PrimaryCyan.copy(alpha = 0.2f),
                            selectedLabelColor = PrimaryCyan
                        ),
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                // Action row: Shown count & Select/Clear
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (filteredApps.isNotEmpty()) "Показано: ${filteredApps.size}" else "",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(
                            onClick = {
                                val allVisible = filteredApps.map { it.packageName }.toSet()
                                onSelectAll(allowedPackages + allVisible)
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text("Выбрать все", fontSize = 12.sp, color = PrimaryCyan)
                        }
                        TextButton(
                            onClick = onClearAll,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text("Снять выбор", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // App list
                if (isLoading) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(color = PrimaryCyan)
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Загрузка списка приложений...",
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else if (filteredApps.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (searchQuery.isNotEmpty()) "Ничего не найдено" else "Список приложений пуст",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(filteredApps, key = { it.packageName }) { app ->
                            val isSelected = allowedPackages.contains(app.packageName)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onTogglePackage(app.packageName) }
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AppIconImage(
                                    icon = app.icon,
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = app.appName,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = app.packageName,
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Checkbox(
                                    checked = isSelected,
                                    onCheckedChange = { onTogglePackage(app.packageName) },
                                    colors = CheckboxDefaults.colors(
                                        checkedColor = PrimaryCyan,
                                        checkmarkColor = Color.Black
                                    )
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Button(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryCyan)
                ) {
                    Text("Готово", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
