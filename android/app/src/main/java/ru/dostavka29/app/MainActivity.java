package ru.dostavka29.app;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.widget.Toast;

public class MainActivity extends Activity {
    private static final String YANDEX_BROWSER_PACKAGE = "com.yandex.browser";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        String base = BuildConfig.BASE_URL;
        if (base == null || base.trim().isEmpty() || base.contains("example.com")) {
            base = "https://pai-domen.ru";
        }

        String target = BuildConfig.APP_MODE.equals("courier")
                ? "/login.php?next=courier.php"
                : "/";
        String address = base.replaceAll("/+$", "") + target;

        openInYandexBrowser(address);
    }

    private void openInYandexBrowser(String address) {
        Uri uri = Uri.parse(address);

        // Сначала пробуем открыть сайт именно в Яндекс Браузере.
        Intent yandexIntent = new Intent(Intent.ACTION_VIEW, uri);
        yandexIntent.setPackage(YANDEX_BROWSER_PACKAGE);
        yandexIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);

        try {
            startActivity(yandexIntent);
            finish();
            return;
        } catch (Exception ignored) {
            // Яндекс Браузер не установлен — открываем системный браузер.
        }

        try {
            Intent browserIntent = new Intent(Intent.ACTION_VIEW, uri);
            browserIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(browserIntent);
            finish();
        } catch (Exception error) {
            Toast.makeText(this,
                    "Не найден браузер. Установите Яндекс Браузер и повторите запуск.",
                    Toast.LENGTH_LONG).show();
            finish();
        }
    }
}
