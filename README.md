# DigmaWatchApp — Android-клиент для смарт-часов Digma Smartline D3

[![Android CI](https://github.com/pastur253/DigmaWatchApp/actions/workflows/android.yml/badge.svg)](https://github.com/pastur253/DigmaWatchApp/actions/workflows/android.yml)
[![Android](https://img.shields.io/badge/Android-8.0%2B%20(API%2026--35)-brightgreen.svg)](https://developer.android.com)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.0.21-purple.svg)](https://kotlinlang.org)
[![Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4.svg)](https://developer.android.com/jetpack/compose)
[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)

Открытое Android-приложение для подключения, синхронизации и управления смарт-часами **Digma Smartline D3** (модели D3B / D3S на базе чипа **Telink TLSR8251**).

---

## 🎯 Зачем создано это приложение?

Официальный клиент **AdorHealth** (`com.adorone`) больше не доступен в Google Play и рассчитан на старые версии Android без учёта актуальной модели BLE-разрешений (Android 12–15+). При этом после разрядки батареи часы сбрасывают время и дату и требуют подключения к смартфону для настройки.

**DigmaWatchApp** — открытая альтернатива для повседневного использования: приложение поддерживает современные версии Android, не содержит рекламы и сторонних аналитических трекеров (сетевые запросы выполняются только к GitHub API для проверки обновлений).

---

## 📱 Основные возможности

### 1. Главный дашборд (Dashboard)
- **Статус часов**: отображение подключения, уровня заряда батареи (%) и времени последней синхронизации.
- **Круговой прогресс шагомера**: наглядное кольцо шагов с дневной целью, счетчиком сожженных килокалорий и пройденной дистанцией в километрах.
- **Пульсометр и $SpO_2$**: отображение текущего пульса (уд/мин) и уровня кислорода в крови с возможностью запуска и остановки непрерывного замера в реальном времени.
- **Быстрые действия**:
  - `Синхронизация времени`: установка точного времени и даты смартфона в часы.
  - `Поиск D3`: запуск вибросигнала на часах для поиска устройства.
  - `Обновить активность`: принудительный опрос датчиков шагов и калорий.

### 2. Сканер и быстрое сопряжение (BLE Scanner)
- Автоматический поиск Bluetooth Low Energy устройств.
- Фильтрация и подсветка целевых устройств (`Smartline D3`, `D3`, `Digma`).
- Индикация мощности сигнала (RSSI в dBm).
- Подключение в один тап.

### 3. Пересылка уведомлений (Notification Relay)
- Системная служба `NotificationCollectorService` на базе `NotificationListenerService`.
- Перехват и форматирование уведомлений от мессенджеров (Telegram, WhatsApp, VK, Viber и др.), SMS и входящих звонков.
- Безопасная упаковка текста в UTF-8 с учетом лимитов экрана (240x240) и MTU часов.

### 4. Фоновая поддержка соединения (WatchSyncService)
- `Foreground Service` предотвращает засыпание соединения системой Android.
- Периодическая фоновая синхронизация (время, заряд, шаги).
- Быстрое автоматическое переподключение при возвращении часов в зону действия Bluetooth.

### 5. Система автообновления (GitHub Releases)
- **Фоновая автопроверка**: при старте приложения проверяется наличие свежего релиза в `pastur253/DigmaWatchApp`.
- **Ручная проверка**: кнопка «Проверить обновления» в настройках с отображением времени последней проверки.
- **Интерактивный диалог обновления**:
  - Сравнение версий (`v0.0.1 ➔ v0.0.2`), размер APK и список изменений (Release Notes).
  - Фоновая загрузка APK с индикатором прогресса (в % и МБ) и поддержкой CDN-редиректов.
  - Безопасная установка через `FileProvider` (`content://`) и системный установщик Android.
  - Опции «Пропустить эту версию» или «Напомнить позже».

---

## 🛠️ Стек технологий и архитектура

- **Язык**: Kotlin 2.0.21.
- **UI**: Jetpack Compose, Material 3, Material Icons Extended.
- **Асинхронность**: Kotlin Coroutines, StateFlow, SharedFlow.
- **Bluetooth**: Android BLE API (GATT Client, Low Latency Scanner, MTU Negotiation, Auto-reconnect).
- **Службы**: `ForegroundService` (тип `connectedDevice`) + `NotificationListenerService`.
- **Архитектура**: MVVM (UI -> ViewModel -> BLE Manager / Services -> Protocol Codec).

---

## 📡 Протокол BLE и скрипт для ПК

Подробное описание пакетов, команд и контрольных сумм приведено в **[`docs/PROTOCOL_SPEC.md`](docs/PROTOCOL_SPEC.md)**.

В каталоге `scripts/` находится Python-утилита для исследования GATT-сервисов и тестирования часов прямо с компьютера:
```bash
# Установка зависимостей
pip install -r scripts/requirements.txt

# Сканирование и инспекция часов
python scripts/ble_inspector.py
```

---

## 🚀 Сборка проекта

### В Android Studio:
1. Откройте папку `DigmaWatchApp` в **Android Studio**.
2. Дождитесь завершения Gradle Sync.
3. Запустите сборку и отладку на физическом Android-устройстве или эмуляторе.

### Через командную строку:
```bash
# Запуск unit-тестов кодека протокола
./gradlew test

# Сборка Debug APK
./gradlew assembleDebug
```
Готовый APK-файл появится в `app/build/outputs/apk/debug/`.

---

## 📄 Лицензия

Проект распространяется под лицензией **MIT** — подробности см. в файле [`LICENSE`](LICENSE).
