# Карта проекта DigmaWatchApp

> Android-клиент для смарт-часов **Digma Smartline D3** (поддержка протоколов **SXR/KeepFit `000056ff`** и legacy **`0xAB` / `0000fff0`**).

---

## 1. Паспорт проекта

| Параметр | Значение |
|---|---|
| `applicationId` / `namespace` | `com.digma.watchapp` |
| Текущая версия | `0.1.5` (`versionCode = 14`) |
| Android SDK | `minSdk = 26`, `targetSdk = 35`, `compileSdk = 35` |
| Стек | Kotlin `2.0.21`, AGP `8.7.3`, Jetpack Compose + Material 3 (BOM `2024.11.00`), Coroutines `1.9.0` |
| JDK / Gradle | Java `17`, Gradle Wrapper `8.11.1` |
| Репозиторий автообновлений | `pastur253/DigmaWatchApp` (GitHub Releases) |

---

## 2. Архитектура и потоки данных

```
┌───────────────────────────── UI (Jetpack Compose) ─────────────────────────────┐
│ MainActivity ──▶ DashboardScreen / ScanScreen / HistoryScreen / SettingsScreen │
│                         │                          │                           │
│                    UpdateDialog              WatchViewModel                    │
└─────────────────────────┼──────────────────────────┼───────────────────────────┘
                          ▼                          ▼
                   UpdateManager          DigmaApp (Application singleton)
                 (Checker/Downloader      ├─ settings: StateFlow<WatchSettings>
                    /Installer)           ├─ bleScanner: BleScanner
                                          └─ bleManager: BleManager
                                                 │
                 ┌───────────────────────────────┼───────────────────────────────┐
                 ▼                               ▼                               ▼
      WatchSyncService              NotificationCollectorService          Protocol Codecs
 (ForegroundService 15m sync)        (NotificationRelayPolicy)     (SxrKeepFitCodec / DigmaProtocolCodec)
```

- **Инициализация**: `DigmaApp.onCreate()` создаёт синглтоны `bleManager`, `bleScanner`, `updateManager`, загружает `WatchSettings` из `SharedPreferences("digma_watch_settings")` и регистрирует канал уведомлений `digma_watch_sync`.
- **BLE-обмен**: `BleManager` сериализует GATT-операции через `commandQueue` (`Channel.UNLIMITED`), `writeMutex` и `AtomicReference` для pending-callback'ов, поддерживает режимы `WatchProtocolMode` (`AUTO`, `SXR_KEEPFIT`, `AB_LEGACY`), держит keepalive раз в `15_000 ms` для SXR и хранит до `400` строк диагностических логов.
- **История**: `HealthHistoryStore` загружает и сохраняет данные асинхронно на выделенном single-thread dispatcher (`java.time` для DST-безопасной агрегации).
- **Пересылка уведомлений**: `NotificationCollectorService` перехватывает `StatusBarNotification` ➔ проверяет правила и тихие часы в `NotificationRelayPolicy.evaluateDecision()` ➔ извлекает текст через `extractContent()` ➔ отсеивает дубликаты ➔ отправляет через `BleManager.sendNotification()`.
- **Автообновление**: `MainActivity.onCreate()` запускает однократную фоновую проверку `viewModel.checkForUpdatesIfNeeded()` ➔ `UpdateChecker` запрашивает GitHub Releases API ➔ `UpdateDownloader` качает APK во внутренний `cacheDir/updates` с проверкой HTTPS и доверенных хостов GitHub ➔ `UpdateInstaller` открывает системный установщик через `FileProvider`.

---

## 3. Структура каталогов и файлов

### Корень, сборка и CI

| Путь | Назначение |
|---|---|
| `settings.gradle.kts` | Подключает модуль `:app`; использует официальные репозитории `google()`, `mavenCentral()`, `gradlePluginPortal()` |
| `build.gradle.kts` | Корневая конфигурация плагинов (`android.application`, `kotlin.android`, `compose.compiler`) |
| `app/build.gradle.kts` | SDK, версия, зависимости, `signingConfigs.release` (из env-переменных или `keystore.properties`; обязателен при `REQUIRE_RELEASE_SIGNING=true`) |
| `gradle/libs.versions.toml` | Каталог версий библиотек и плагинов |
| `gradle.properties` | JVM-аргументы Gradle (`-Xmx2048m`, UTF-8, `android.useAndroidX=true`) |
| `local.properties` | Локальный путь к Android SDK (`sdk.dir`), игнорируется Git |
| `keystore/GITHUB_SECRETS_GUIDE.md` | Инструкция по настройке секретов GitHub Actions (`KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`) и локального `keystore.properties` |
| `CHANGELOG.md` | История изменений по версиям (Keep a Changelog) |
| `.github/workflows/android.yml` | CI/CD: проверка тега, строгая проверка секретов на релизных тегах, `test`, `lintDebug`, сборка Debug/Release APK и публикация релиза на теги `v*` |
| `.github/ISSUE_TEMPLATE/bug_report.yml` | Шаблон баг-репорта с полем для логов из `BLE Диагностика` |

### Исходный код (`app/src/main/java/com/digma/watchapp/`)

#### Корневой пакет, модели и локальное хранилище
- `DigmaApp.kt` — `Application`: хранит `bleManager`, `bleScanner`, `updateManager`, `settings` (`SharedPreferences`), проверяет доступ к уведомлениям.
- `model/Models.kt` — data-классы `WatchDevice`, `HealthMetrics` (включая АД/стресс/усталость и флаг замера SpO₂/АД), `WatchSettings` (профиль, цель шагов, единицы измерения, автозапуск, автозамер пульса, умные фильтры уведомлений, тихие часы, 24-часовой формат), `SummaryPeriod`, `ActivityPeriodSummary`, `AppItem`, `HeartRateSample`, `SpO2Sample`, `BloodPressureSample`, `HourlyActivityPoint`, `DailyActivityPoint`.
- `data/HealthHistoryStore.kt` — асинхронное локальное хранилище истории пульса, SpO₂, АД и активности в `SharedPreferences("digma_health_history")` (до 60 дней, до 500 замеров каждого PPG-типа), дедупликация и расчёт сводки за неделю/месяц (`calculateSummary`).

#### `ble/` — Bluetooth Low Energy
- `ble/BleConnectionState.kt` — `sealed class BleConnectionState` (`Disconnected`, `Scanning`, `Connecting`, `Connected`, `Syncing`, `Error`).
- `ble/BleScanner.kt` — BLE-сканер (`SCAN_MODE_LOW_LATENCY`), сортирует устройства по целевым ключевым словам и `RSSI`.
- `ble/BleManager.kt` — центральный GATT-клиент:
  - Автопоиск vendor-сервисов (`000056ff` SXR KeepFit, `0000fff0`, Telink, Nordic и др.), игнорирует стандартные SIG `000018xx`.
  - Переключение протоколов (`AUTO`, `SXR_KEEPFIT`, `AB_LEGACY`), ручной swap характеристик (`TX ⇄ RX`).
  - Автопереподключение с backoff, точечным scan-wakeup и обработкой включения/выключения Bluetooth (`RECEIVER_NOT_EXPORTED`).

#### `protocol/` — Кодеки пакетов
- `protocol/SxrKeepFitCodec.kt` — кодек SXR / KeepFit (`000056ff`, `33f3` write / `33f4` notify / `33f5` / `33f6`): фиксированные 20-байтовые фреймы (little-endian), handshake (`0x48`, `0x4B`), время (`0x01`), спорт/история (`0x03`, `0x51`, `0x10`), пульс/`SpO2`/история пульса (`0x14`, `0x15`, `0x16`, `0x23`, `0x24`, `0x27`, `0x3E`, `0x3F`), уведомления (`0x12`), keepalive (`0x3A`).
- `protocol/DigmaProtocolCodec.kt` — legacy-кодек с заголовком `0xAB` (и `0x5A` RX) и XOR-чексуммой.

#### `service/` — Системные и фоновые службы
- `service/BootCompletedReceiver.kt` — автозапуск `WatchSyncService` и rebind `NotificationCollectorService` после `BOOT_COMPLETED` / `MY_PACKAGE_REPLACED` при наличии сохранённых часов.
- `service/WatchSyncService.kt` — `ForegroundService` (`connectedDevice`) с безопасным запуском на Android 14–15, периодической синхронизацией (15 мин), watchdog переподключения и обработкой событий с часов (поиск телефона, управление музыкой).
- `service/NotificationCollectorService.kt` — `NotificationListenerService` с поддержкой `MessagingStyle`, проверкой экрана/DND/тихих уведомлений и дедупликации.
- `service/NotificationRelayPolicy.kt` — чистая логика фильтрации (`evaluateDecision`, тихие часы `isQuietHoursActive`, экран/DND/беззвучные), классификации (`CALL` / `MISSED_CALL` / `SMS` / `APP_MESSAGE`), списка популярных мессенджеров и нормализации текста.

#### `ui/` — Интерфейс (Compose + Material 3)
- `ui/MainActivity.kt` — точка входа Activity, запрос runtime-разрешений, 4 вкладки (`DASHBOARD`, `SCAN`, `HISTORY`, `SETTINGS`), интеграция `UpdateDialog`.
- `ui/viewmodel/WatchViewModel.kt` — связывает `StateFlow` и команды UI с сервисами; загружает и декодирует иконки установленных приложений на `Dispatchers.IO`.
- `ui/screens/DashboardScreen.kt` — статус часов, батарея, шаги/калории/дистанция, пульс (со спарклайном) и `SpO2`, быстрые действия, pull-to-refresh.
- `ui/screens/ScanScreen.kt` — поиск BLE-устройств, сохранённые часы, выбор протокола, просмотр GATT-карты, консоль логов и тестовые команды.
- `ui/screens/HistoryScreen.kt` — сводка активности за неделю и месяц, графики активности и пульса, очистка истории.
- `ui/components/HealthCharts.kt` — Compose Canvas графики `ActivityChartCard`, `HeartRateChartCard`, `HeartRateSparkline`.
- `ui/screens/SettingsScreen.kt` — доступ к уведомлениям, тихие часы, выбор приложений с поиском, тестовое уведомление, 24-часовой формат, блок обновлений.
- `ui/dialogs/UpdateDialog.kt` — диалоги обновлений (фоновые `Checking`/`NotAvailable` не перебивают интерфейс).
- `ui/theme/Color.kt` и `ui/theme/Theme.kt` — цветовая палитра.

#### `update/` — Автообновление через GitHub Releases
- `update/ReleaseInfo.kt` — модели `ReleaseInfo` и `UpdateState`.
- `update/UpdatePreferences.kt` — `SharedPreferences("digma_update_prefs")`.
- `update/UpdateChecker.kt` — запрос GitHub Releases API, выбор APK (`selectBestApkAsset`), сравнение версий.
- `update/UpdateDownloader.kt` — скачивание во внутренний `cacheDir/updates`, версионированное имя файла, проверка HTTPS и доверенных хостов GitHub, очистка старых APK.
- `update/UpdateInstaller.kt` — проверка `canRequestPackageInstalls()` и установка через `FileProvider`.
- `update/UpdateManager.kt` — координатор жизненного цикла обновления с защитой от дублирующихся проверок.

### Тесты, документация и инструменты
- `app/src/test/java/com/digma/watchapp/` — 5 наборов JVM unit-тестов (`HealthHistoryAggregationTest`, `DigmaProtocolCodecTest`, `SxrKeepFitCodecTest`, `NotificationRelayPolicyTest`, `UpdateVersionCompareTest`).
- `docs/PROTOCOL_SPEC.md` — спецификация протоколов SXR/KeepFit (`000056ff`) и legacy `0xAB` (`0000fff0`).
- `docs/REQUIREMENTS.md` — сравнительный анализ приложений-компаньонов, возможностей Digma Smartline D3 и приоритизированные требования к приложению.
- `docs/assets/` — исходные SVG/PNG иконки приложения.
- `scripts/ble_inspector.py` + `scripts/requirements.txt` — Python-утилита на `bleak` с поддержкой SXR `000056ff` и legacy `0xAB`.

---

## 4. Команды для локальной работы

```powershell
# Unit-тесты и проверка Lint
.\gradlew.bat test lintDebug

# Сборка Debug APK -> app\build\outputs\apk\debug\app-debug.apk
.\gradlew.bat assembleDebug

# Сборка Release APK (с keystore.properties или переменными окружения)
.\gradlew.bat assembleRelease

# Инспекция часов с ПК (Python)
pip install -r scripts\requirements.txt
python scripts\ble_inspector.py
```
