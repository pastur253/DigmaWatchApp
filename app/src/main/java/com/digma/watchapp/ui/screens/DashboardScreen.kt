package com.digma.watchapp.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.filled.Battery3Bar
import androidx.compose.material.icons.filled.BatteryAlert
import androidx.compose.material.icons.filled.BatteryFull
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.Watch
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.digma.watchapp.ble.BleConnectionState
import com.digma.watchapp.ui.components.HeartRateSparkline
import com.digma.watchapp.ui.theme.HeartRateRed
import com.digma.watchapp.ui.theme.PrimaryCyan
import com.digma.watchapp.ui.theme.StatusConnected
import com.digma.watchapp.ui.theme.StatusConnecting
import com.digma.watchapp.ui.theme.StatusDisconnected
import com.digma.watchapp.ui.theme.StepsOrange
import com.digma.watchapp.ui.viewmodel.WatchViewModel
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val SYNC_TIME_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    viewModel: WatchViewModel,
    onNavigateToScan: () -> Unit
) {
    val connectionState by viewModel.connectionState.collectAsState()
    val metrics by viewModel.healthMetrics.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val heartRateHistory by viewModel.heartRateHistory.collectAsState()
    val measurementStatusMessage by viewModel.measurementStatusMessage.collectAsState()
    val isSyncing by viewModel.isSyncing.collectAsState()
    val savedDevice by viewModel.savedDevice.collectAsState()
    val isAutoReconnecting by viewModel.isAutoReconnecting.collectAsState()

    val isConnected = connectionState is BleConnectionState.Connected
    val isConnectingOrReconnecting = connectionState is BleConnectionState.Connecting || isAutoReconnecting
    val scrollState = rememberScrollState()

    PullToRefreshBox(
        isRefreshing = isSyncing,
        onRefresh = { viewModel.syncAll() },
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
                .verticalScroll(scrollState),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
        // --- Status Card ---
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        connectionState is BleConnectionState.Connected -> StatusConnected
                                        isConnectingOrReconnecting -> StatusConnecting
                                        else -> StatusDisconnected
                                    }
                                )
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = when {
                                connectionState is BleConnectionState.Connected ->
                                    (connectionState as BleConnectionState.Connected).deviceName
                                connectionState is BleConnectionState.Connecting ->
                                    "Подключение: ${(connectionState as BleConnectionState.Connecting).deviceName}"
                                isAutoReconnecting && savedDevice != null ->
                                    "Переподключение к ${savedDevice!!.name}..."
                                savedDevice != null ->
                                    "${savedDevice!!.name} (не в сети)"
                                else -> "Часы не подключены"
                            },
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    if (isConnected && metrics.batteryPercent > 0) {
                        val batteryIcon = when {
                            metrics.batteryPercent <= 20 -> Icons.Default.BatteryAlert
                            metrics.batteryPercent <= 40 -> Icons.Default.Battery3Bar
                            else -> Icons.Default.BatteryFull
                        }
                        val batteryTint = when {
                            metrics.batteryPercent <= 20 -> HeartRateRed
                            metrics.batteryPercent <= 40 -> StatusConnecting
                            else -> StatusConnected
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                batteryIcon,
                                contentDescription = "Battery",
                                tint = batteryTint,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "${metrics.batteryPercent}%",
                                fontWeight = FontWeight.SemiBold,
                                color = if (metrics.batteryPercent <= 20) HeartRateRed else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                if (!isConnected) {
                    Spacer(modifier = Modifier.height(12.dp))
                    when {
                        isConnectingOrReconnecting -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(
                                    onClick = { viewModel.disconnect() },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Отменить", color = MaterialTheme.colorScheme.onSurface)
                                }
                                Button(
                                    onClick = onNavigateToScan,
                                    modifier = Modifier.weight(1f),
                                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryCyan)
                                ) {
                                    Text("Поиск", color = Color.Black)
                                }
                            }
                        }
                        savedDevice != null -> {
                            Button(
                                onClick = { viewModel.connectSavedDevice() },
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(containerColor = PrimaryCyan)
                            ) {
                                Icon(Icons.Default.Watch, contentDescription = null, tint = Color.Black)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Подключить ${savedDevice!!.name}", color = Color.Black)
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            OutlinedButton(
                                onClick = onNavigateToScan,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Выбрать другие часы", color = MaterialTheme.colorScheme.onSurface)
                            }
                        }
                        else -> {
                            Button(
                                onClick = onNavigateToScan,
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(containerColor = PrimaryCyan)
                            ) {
                                Icon(Icons.Default.Watch, contentDescription = null, tint = Color.Black)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Найти и подключить часы", color = Color.Black)
                            }
                        }
                    }
                } else {
                    Spacer(modifier = Modifier.height(8.dp))
                    val lastSyncStr = if (metrics.lastSyncTimestamp > 0) {
                        val formatted = Instant.ofEpochMilli(metrics.lastSyncTimestamp)
                            .atZone(ZoneId.systemDefault())
                            .format(SYNC_TIME_FORMATTER)
                        "Последняя синхронизация: $formatted"
                    } else "Ожидание первой синхронизации"
                    Text(
                        text = lastSyncStr,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // --- Activity Progress Card ---
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "Активность сегодня",
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 16.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(16.dp))

                val progress = (metrics.steps.toFloat() / metrics.stepGoal.toFloat()).coerceIn(0f, 1f)
                val animatedProgress by animateFloatAsState(targetValue = progress, label = "stepProgress")

                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(160.dp)) {
                    CircularProgressIndicator(
                        progress = { 1f },
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        strokeWidth = 12.dp
                    )
                    CircularProgressIndicator(
                        progress = { animatedProgress },
                        modifier = Modifier.fillMaxSize(),
                        color = StepsOrange,
                        strokeWidth = 12.dp
                    )
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.AutoMirrored.Filled.DirectionsWalk,
                            contentDescription = null,
                            tint = StepsOrange,
                            modifier = Modifier.size(28.dp)
                        )
                        Text(
                            text = "${metrics.steps}",
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "из ${metrics.stepGoal} шагов",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.LocalFireDepartment, contentDescription = null, tint = StepsOrange, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(text = "${metrics.caloriesKcal} ккал", fontWeight = FontWeight.Bold)
                        }
                        Text(text = "Калории", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        if (settings.useMetricUnits) {
                            val distText = if (metrics.distanceMeters < 1000) {
                                "${metrics.distanceMeters} м"
                            } else {
                                String.format(Locale.US, "%.2f км", metrics.distanceMeters / 1000.0)
                            }
                            Text(text = distText, fontWeight = FontWeight.Bold)
                            Text(
                                text = "Дистанция",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            val miles = metrics.distanceMeters / 1609.344
                            val feet = (metrics.distanceMeters * 3.28084).toInt()
                            val distText = if (metrics.distanceMeters < 400) {
                                "$feet ft"
                            } else {
                                String.format(Locale.US, "%.2f mi", miles)
                            }
                            Text(text = distText, fontWeight = FontWeight.Bold)
                            Text(
                                text = "Дистанция",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // --- Health (PPG) Card: Heart Rate, SpO2, Blood Pressure, Stress/Fatigue ---
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Favorite, contentDescription = null, tint = HeartRateRed)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Здоровье (PPG)",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 16.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    if (isConnected && !metrics.isMeasuringHeartRate && !metrics.isMeasuringCombinedPpg) {
                        IconButton(
                            onClick = { viewModel.queryHeartRateHistory() },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                Icons.Default.Refresh,
                                contentDescription = "Синхронизировать пульс",
                                tint = PrimaryCyan
                            )
                        }
                    }
                }

                val activeMeasuring = metrics.isMeasuringHeartRate || metrics.isMeasuringCombinedPpg
                val statusBanner = measurementStatusMessage ?: when {
                    metrics.isMeasuringHeartRate -> "Идёт замер пульса (держите часы плотно на запястье)..."
                    metrics.isMeasuringCombinedPpg -> "Идёт замер SpO₂ и АД (держите руку неподвижно)..."
                    else -> null
                }
                if (!statusBanner.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = statusBanner,
                        fontSize = 12.sp,
                        color = when {
                            activeMeasuring -> PrimaryCyan
                            statusBanner.contains("не поддерживает", ignoreCase = true) ||
                                statusBanner.contains("не получ", ignoreCase = true) -> StatusConnecting
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceAround
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = if (metrics.heartRateBpm > 0) "${metrics.heartRateBpm}" else "--",
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Bold,
                            color = HeartRateRed
                        )
                        Text(text = "Пульс (уд/мин)", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = if (metrics.spO2Percent > 0) "${metrics.spO2Percent}%" else "--",
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Bold,
                            color = PrimaryCyan
                        )
                        Text(text = "SpO₂", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        val bpText = if (metrics.systolicMmHg > 0 && metrics.diastolicMmHg > 0) {
                            "${metrics.systolicMmHg}/${metrics.diastolicMmHg}"
                        } else {
                            "--/--"
                        }
                        Text(
                            text = bpText,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            color = StepsOrange
                        )
                        Text(text = "АД (мм рт. ст.)", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }

                if (metrics.stressLevel > 0 || metrics.fatigueLevel > 0) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        if (metrics.stressLevel > 0) {
                            Text(
                                text = "Стресс: ${metrics.stressLevel}",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        if (metrics.fatigueLevel > 0) {
                            Text(
                                text = "Усталость: ${metrics.fatigueLevel}",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                if (isConnected) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { viewModel.toggleHeartRate() },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (metrics.isMeasuringHeartRate) HeartRateRed else PrimaryCyan
                            )
                        ) {
                            Text(
                                text = if (metrics.isMeasuringHeartRate) "Стоп" else "Пульс",
                                color = Color.Black,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        OutlinedButton(
                            onClick = { viewModel.toggleCombinedPpg() },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = if (metrics.isMeasuringCombinedPpg) "Стоп" else "SpO₂ / АД",
                                color = if (metrics.isMeasuringCombinedPpg) HeartRateRed else PrimaryCyan,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                if (heartRateHistory.size >= 2) {
                    Spacer(modifier = Modifier.height(12.dp))
                    HeartRateSparkline(samples = heartRateHistory)
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Показатели SpO₂ и АД носят справочный характер и не являются медицинскими измерениями.",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // --- Quick Actions Card ---
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Быстрые действия",
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 16.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QuickActionTile(
                        icon = Icons.Default.Sync,
                        title = "Время",
                        subtitle = "Синхр.",
                        enabled = isConnected,
                        onClick = { viewModel.syncTime() },
                        modifier = Modifier.weight(1f)
                    )

                    QuickActionTile(
                        icon = Icons.Default.Vibration,
                        title = "Поиск D3",
                        subtitle = "Вибро",
                        enabled = isConnected,
                        onClick = { viewModel.findWatch() },
                        modifier = Modifier.weight(1f)
                    )

                    QuickActionTile(
                        icon = Icons.Default.Refresh,
                        title = "Обновить",
                        subtitle = "Все данные",
                        enabled = isConnected,
                        onClick = { viewModel.syncAll() },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}
}

@Composable
fun QuickActionTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = if (enabled) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        tonalElevation = if (enabled) 2.dp else 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(
                        if (enabled) PrimaryCyan.copy(alpha = 0.15f)
                        else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = if (enabled) PrimaryCyan else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
                    modifier = Modifier.size(22.dp)
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = title,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
                textAlign = TextAlign.Center,
                maxLines = 1
            )

            Spacer(modifier = Modifier.height(2.dp))

            Text(
                text = subtitle,
                fontSize = 10.sp,
                color = if (enabled) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.25f),
                textAlign = TextAlign.Center,
                maxLines = 1
            )
        }
    }
}
