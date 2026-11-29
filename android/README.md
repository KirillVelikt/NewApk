# Доставка 29 — Android WebView

Один Gradle-проект собирает два отдельных APK:

- Buyer: `ru.dostavka29.buyer`, приложение покупателя, открывает `/index.php`.
- Courier: `ru.dostavka29.courier`, приложение курьера, открывает `/courier/index.php`.

## Сборка локально

Нужны JDK 17, Android SDK API 35 и Gradle 8.9:

```bash
gradle assembleBuyerDebug assembleCourierDebug -PBASE_URL=https://ВАШ-ДОМЕН.ru
```

## Сборка через GitHub Actions

В репозитории откройте Actions → Build Android WebView apps → Run workflow. В `base_url` укажите опубликованный HTTPS-адрес сайта. После завершения скачайте артефакт `dostavka29-android-apks`.

Сайт и файловая база данных поставляются отдельно ZIP-архивом для REG.RU. Не добавляйте в Android APK файлы сайта или `storage/dostavka29.json`.
