# Velik AI — Android

Android-приложение Velik AI для телефона. Приложение открывает серверный интерфейс Velik AI внутри защищённого WebView и использует общую серверную авторизацию, аккаунты, историю и лимиты.

## Сервер

По умолчанию приложение открывает `https://proverka29.ru/velik-ai/`. Серверная часть должна быть установлена по этому адресу и отвечать по HTTPS.

## Сборка APK через GitHub Actions

1. Открой GitHub → Actions → Build Velik AI Android APK.
2. Нажми Run workflow.
3. Поле `server_url` можно оставить пустым — будет использован адрес `https://proverka29.ru/velik-ai/`.
4. После завершения скачай artifact `velik-ai-debug-apk`.

Для локальной сборки нужны JDK 17, Android SDK Platform 35 и Gradle 8.9:

```bash
cd VelikAI-Android/android
gradle assembleDebug -PvelikServerUrl=https://proverka29.ru/velik-ai/
```

## Безопасность

API-ключ OpenRouter не хранится в Android-приложении. Он задаётся только в серверном `api/config.php`. Приложение не содержит паролей или ключей доступа.
