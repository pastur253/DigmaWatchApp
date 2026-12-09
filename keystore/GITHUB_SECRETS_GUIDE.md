# Настройка подписи релизов DigmaWatchApp

Для автоматической подписи релизных APK через GitHub Actions используются GitHub Secrets, а для локальной подписи — файл `keystore.properties` (игнорируется Git).

## 1. Генерация нового хранилища ключей (Keystore)

```bash
keytool -genkeypair -v \
  -keystore keystore/release.jks \
  -keyalg RSA -keysize 2048 -validity 10000 \
  -alias digma-key
```

Кодирование в Base64 для GitHub Actions:

```powershell
[Convert]::ToBase64String([IO.File]::ReadAllBytes("keystore\release.jks"))
```

## 2. GitHub Actions Secrets

Добавьте в **Settings → Secrets and variables → Actions** следующие секреты:

- `KEYSTORE_BASE64` — строка Base64 вашего файла `release.jks`
- `KEYSTORE_PASSWORD` — пароль от хранилища ключей
- `KEY_ALIAS` — алиас ключа (например, `digma-key`)
- `KEY_PASSWORD` — пароль от ключа

## 3. Локальная сборка (опционально)

Создайте файл `keystore.properties` в корне проекта (он добавлен в `.gitignore`):

```properties
storeFile=keystore/release.jks
storePassword=YOUR_KEYSTORE_PASSWORD
keyAlias=digma-key
keyPassword=YOUR_KEY_PASSWORD
# signDebugWithRelease=true
```
