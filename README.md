# Доставка 29 — Android WebView apps

Исходники двух Android-приложений для проекта «Доставка 29».

- Buyer APK: приложение покупателя, открывает `/index.php`.
- Courier APK: приложение курьера, открывает `/courier/index.php`.

Оба приложения используют один опубликованный HTTPS-сайт. Сайт и его PHP-база в этом репозитории не хранятся — они поставляются отдельным ZIP для REG.RU.

Сборка APK: GitHub → Actions → Build Android WebView apps → Run workflow. Укажите HTTPS-адрес сайта. Результат будет доступен в Artifacts.
