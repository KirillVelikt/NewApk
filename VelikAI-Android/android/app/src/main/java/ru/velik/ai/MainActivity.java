package ru.velik.ai;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.TextView;
import android.widget.Toast;

public final class MainActivity extends Activity {
    private WebView webView;
    private String appHost;
    private String appScheme;

    public final class VelikBridge {
        @JavascriptInterface
        public void openChatGPT() {
            runOnUiThread(() -> {
                if (webView == null) return;
                webView.removeJavascriptInterface("VelikBridge");
                webView.loadUrl("https://chatgpt.com/");
            });
        }

        @JavascriptInterface
        public void openExternal(String url) {
            runOnUiThread(() -> {
                try {
                    Uri uri = Uri.parse(url);
                    if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null) {
                        Toast.makeText(MainActivity.this, "Разрешены только HTTPS-ссылки", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    startActivity(new Intent(Intent.ACTION_VIEW, uri));
                } catch (Exception exception) {
                    Toast.makeText(MainActivity.this, "Не удалось открыть ссылку", Toast.LENGTH_SHORT).show();
                }
            });
        }
    }

    private boolean isAllowedChatHost(String host) {
        return host != null && (host.equals("chatgpt.com") || host.endsWith(".chatgpt.com")
                || host.equals("openai.com") || host.endsWith(".openai.com")
                || host.equals("accounts.google.com") || host.equals("appleid.apple.com"));
    }

    private boolean isAppOrigin(Uri uri) {
        return uri != null && appHost != null && appHost.equalsIgnoreCase(uri.getHost())
                && appScheme != null && appScheme.equalsIgnoreCase(uri.getScheme());
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Uri serverUri = Uri.parse(BuildConfig.VELIK_SERVER_URL);
        appHost = serverUri.getHost();
        appScheme = serverUri.getScheme();

        if (appHost == null || !"https".equalsIgnoreCase(appScheme)) {
            TextView message = new TextView(this);
            message.setText("Velik AI\n\nНужен корректный HTTPS-адрес сервера.\nОткрой GitHub → Actions → Build Velik AI Android APK.");
            message.setTextSize(17);
            message.setPadding(36, 48, 36, 48);
            setContentView(message);
            return;
        }

        webView = new WebView(this);
        setContentView(webView);

        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        settings.setAllowFileAccessFromFileURLs(false);
        settings.setAllowUniversalAccessFromFileURLs(false);
        settings.setJavaScriptCanOpenWindowsAutomatically(false);
        settings.setSupportMultipleWindows(false);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);

        webView.addJavascriptInterface(new VelikBridge(), "VelikBridge");
        webView.setWebChromeClient(new WebChromeClient());
        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, android.webkit.WebResourceRequest request) {
                Uri uri = request.getUrl();
                if (isAppOrigin(uri)) return false;
                if ("https".equalsIgnoreCase(uri.getScheme()) && isAllowedChatHost(uri.getHost())) return false;
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, uri));
                } catch (Exception exception) {
                    Toast.makeText(MainActivity.this, "Не удалось открыть ссылку", Toast.LENGTH_SHORT).show();
                }
                return true;
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                Uri uri = Uri.parse(url == null ? "" : url);
                if (isAppOrigin(uri)) view.addJavascriptInterface(new VelikBridge(), "VelikBridge");
                else view.removeJavascriptInterface("VelikBridge");
            }
        });

        webView.loadUrl(BuildConfig.VELIK_SERVER_URL);
    }

    @Override
    public void onBackPressed() {
        if (webView != null && webView.canGoBack()) webView.goBack();
        else super.onBackPressed();
    }

    @Override
    protected void onDestroy() {
        if (webView != null) {
            webView.removeJavascriptInterface("VelikBridge");
            webView.destroy();
            webView = null;
        }
        super.onDestroy();
    }
}
