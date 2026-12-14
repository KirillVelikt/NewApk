package ru.velik.ai;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

public final class MainActivity extends Activity {
    private WebView webView;
    private LinearLayout errorPanel;
    private ProgressBar progress;
    private TextView errorText;
    private String appHost;
    private String appScheme;
    private boolean pageFinished;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable timeoutRunnable = () -> {
        if (!pageFinished && webView != null) showError("Сервер не ответил за 20 секунд. Проверь интернет или доступность сайта.");
    };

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
                    startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW, uri));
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
            showError("Неверный адрес сервера. Для Velik AI требуется HTTPS.");
            return;
        }

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.WHITE);
        setContentView(root);

        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setIndeterminate(true);
        root.addView(progress, new LinearLayout.LayoutParams(-1, dp(3)));

        webView = new WebView(this);
        root.addView(webView, new LinearLayout.LayoutParams(-1, 0, 1));

        errorPanel = new LinearLayout(this);
        errorPanel.setOrientation(LinearLayout.VERTICAL);
        errorPanel.setGravity(Gravity.CENTER);
        errorPanel.setPadding(dp(28), dp(24), dp(28), dp(24));
        errorPanel.setBackgroundColor(Color.WHITE);

        TextView title = new TextView(this);
        title.setText("Velik AI");
        title.setTextColor(Color.rgb(20, 28, 45));
        title.setTextSize(26);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        errorPanel.addView(title);

        errorText = new TextView(this);
        errorText.setTextColor(Color.rgb(80, 90, 105));
        errorText.setTextSize(15);
        errorText.setGravity(Gravity.CENTER);
        errorText.setPadding(0, dp(16), 0, dp(20));
        errorPanel.addView(errorText);

        Button retry = new Button(this);
        retry.setText("Повторить подключение");
        retry.setOnClickListener(v -> loadApp());
        errorPanel.addView(retry);
        errorPanel.setVisibility(View.GONE);
        root.addView(errorPanel, new LinearLayout.LayoutParams(-1, 0, 1));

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

        webView.setWebChromeClient(new WebChromeClient() {
            @Override public void onProgressChanged(WebView view, int newProgress) {
                if (progress != null) {
                    progress.setVisibility(newProgress >= 100 ? View.GONE : View.VISIBLE);
                    progress.setProgress(newProgress);
                }
            }
        });
        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri uri = request.getUrl();
                if (isAppOrigin(uri)) return false;
                if ("https".equalsIgnoreCase(uri.getScheme()) && isAllowedChatHost(uri.getHost())) return false;
                try {
                    startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW, uri));
                } catch (Exception exception) {
                    Toast.makeText(MainActivity.this, "Не удалось открыть ссылку", Toast.LENGTH_SHORT).show();
                }
                return true;
            }

            @Override
            public void onPageStarted(WebView view, String url, android.graphics.Bitmap favicon) {
                pageFinished = false;
                handler.removeCallbacks(timeoutRunnable);
                handler.postDelayed(timeoutRunnable, 20000);
                if (errorPanel != null) errorPanel.setVisibility(View.GONE);
                if (webView != null) webView.setVisibility(View.VISIBLE);
                if (progress != null) progress.setVisibility(View.VISIBLE);
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                pageFinished = true;
                handler.removeCallbacks(timeoutRunnable);
                Uri uri = Uri.parse(url == null ? "" : url);
                if (isAppOrigin(uri)) view.addJavascriptInterface(new VelikBridge(), "VelikBridge");
                else view.removeJavascriptInterface("VelikBridge");
                if (progress != null) progress.setVisibility(View.GONE);
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
                if (request.isForMainFrame()) {
                    pageFinished = true;
                    handler.removeCallbacks(timeoutRunnable);
                    showError("Не удалось загрузить Velik AI. Проверь подключение к интернету и адрес сервера.\n\n" + error.getDescription());
                }
            }

            @Override
            public void onReceivedHttpError(WebView view, WebResourceRequest request, android.webkit.WebResourceResponse response) {
                if (request.isForMainFrame() && response.getStatusCode() >= 400) {
                    pageFinished = true;
                    handler.removeCallbacks(timeoutRunnable);
                    showError("Сайт вернул HTTP " + response.getStatusCode() + ". Возможно, раздел Velik AI ещё не установлен на хостинге.");
                }
            }
        });

        loadApp();
    }

    private void loadApp() {
        if (webView == null) return;
        pageFinished = false;
        if (errorPanel != null) errorPanel.setVisibility(View.GONE);
        webView.setVisibility(View.VISIBLE);
        if (progress != null) progress.setVisibility(View.VISIBLE);
        webView.loadUrl(BuildConfig.VELIK_SERVER_URL);
    }

    private void showError(String message) {
        if (webView == null) {
            TextView fallback = new TextView(this);
            fallback.setText("Velik AI\n\n" + message);
            fallback.setTextSize(16);
            fallback.setPadding(dp(24), dp(32), dp(24), dp(24));
            setContentView(fallback);
            return;
        }
        if (progress != null) progress.setVisibility(View.GONE);
        webView.setVisibility(View.GONE);
        errorText.setText(message);
        errorPanel.setVisibility(View.VISIBLE);
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    @Override
    public void onBackPressed() {
        if (errorPanel != null && errorPanel.getVisibility() == View.VISIBLE) {
            super.onBackPressed();
        } else if (webView != null && webView.canGoBack()) {
            webView.goBack();
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacks(timeoutRunnable);
        if (webView != null) {
            webView.removeJavascriptInterface("VelikBridge");
            webView.destroy();
            webView = null;
        }
        super.onDestroy();
    }
}
