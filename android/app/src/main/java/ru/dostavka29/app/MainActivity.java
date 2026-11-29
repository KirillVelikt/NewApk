package ru.dostavka29.app;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.net.http.SslError;
import android.os.Build;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.webkit.CookieManager;
import android.webkit.GeolocationPermissions;
import android.webkit.SslErrorHandler;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.List;

public class MainActivity extends Activity {
    private static final int LOCATION_PERMISSION_REQUEST = 2901;
    private static final int FILE_CHOOSER_REQUEST = 2902;
    private static final String PREFS = "dostavka29_browser";
    private static final String BOOKMARKS_KEY = "bookmarks_v1";
    private static final int NAVY = Color.rgb(16, 27, 45);
    private static final int ORANGE = Color.rgb(255, 132, 35);
    private static final int BG = Color.rgb(244, 247, 251);
    private static final int INK = Color.rgb(28, 43, 62);
    private static final int MUTED = Color.rgb(119, 132, 151);

    private LinearLayout root;
    private LinearLayout homeScreen;
    private LinearLayout browserScreen;
    private LinearLayout bookmarkList;
    private FrameLayout webFrame;
    private WebView webView;
    private ProgressBar progress;
    private TextView pageAddress;
    private TextView errorMessage;
    private View errorPanel;
    private EditText searchInput;
    private ValueCallback<Uri[]> filePathCallback;
    private GeolocationPermissions.Callback pendingGeoCallback;
    private String pendingGeoOrigin;
    private final List<Bookmark> bookmarks = new ArrayList<>();
    private String startUrl;

    private static class Bookmark {
        String name;
        String url;
        Bookmark(String name, String url) { this.name = name; this.url = url; }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        configureStartUrl();
        loadBookmarks();
        buildApplication();
        showHome();
    }

    private void configureStartUrl() {
        String base = BuildConfig.BASE_URL;
        if (base == null || base.trim().isEmpty() || base.contains("example.com")) {
            base = "https://www.pai-domen.ru";
        }
        String path = BuildConfig.APP_MODE.equals("courier")
                ? "/login.php?next=courier.php" : "/index.php";
        startUrl = base.replaceAll("/+$", "") + path;
    }

    private void loadBookmarks() {
        SharedPreferences prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        String stored = prefs.getString(BOOKMARKS_KEY, "");
        if (stored != null && !stored.isEmpty()) {
            try {
                JSONArray data = new JSONArray(stored);
                for (int i = 0; i < data.length(); i++) {
                    JSONObject item = data.optJSONObject(i);
                    if (item == null) continue;
                    String name = item.optString("name", "Сайт").trim();
                    String url = normalizeUrl(item.optString("url", ""));
                    if (!name.isEmpty() && url != null) bookmarks.add(new Bookmark(name, url));
                }
            } catch (Exception ignored) { bookmarks.clear(); }
        }
        if (bookmarks.isEmpty()) {
            bookmarks.add(new Bookmark(BuildConfig.APP_MODE.equals("courier") ? "Курьер 29" : "Доставка 29", startUrl));
            saveBookmarks();
        }
    }

    private void saveBookmarks() {
        JSONArray data = new JSONArray();
        for (Bookmark bookmark : bookmarks) {
            JSONObject item = new JSONObject();
            try {
                item.put("name", bookmark.name);
                item.put("url", bookmark.url);
                data.put(item);
            } catch (Exception ignored) { }
        }
        getSharedPreferences(PREFS, MODE_PRIVATE).edit().putString(BOOKMARKS_KEY, data.toString()).apply();
    }

    private void buildApplication() {
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);
        setContentView(root);

        homeScreen = buildHomeScreen();
        browserScreen = buildBrowserScreen();
        root.addView(homeScreen, new LinearLayout.LayoutParams(-1, 0, 1));
        root.addView(browserScreen, new LinearLayout.LayoutParams(-1, 0, 1));
    }

    private LinearLayout buildHomeScreen() {
        LinearLayout screen = new LinearLayout(this);
        screen.setOrientation(LinearLayout.VERTICAL);
        screen.setBackgroundColor(BG);

        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(20), dp(18), dp(20), dp(18));
        header.setBackgroundColor(NAVY);
        TextView logo = text("29", 22, Color.WHITE, true);
        logo.setGravity(Gravity.CENTER);
        logo.setBackground(rounded(ORANGE, 14));
        header.addView(logo, new LinearLayout.LayoutParams(dp(46), dp(46)));
        LinearLayout brand = new LinearLayout(this);
        brand.setOrientation(LinearLayout.VERTICAL);
        brand.setPadding(dp(12), 0, 0, 0);
        brand.addView(text("Мои сайты", 19, Color.WHITE, true));
        brand.addView(text("Доставка 29 · встроенный браузер", 11, 0xffc7d2df, false));
        header.addView(brand, new LinearLayout.LayoutParams(0, -2, 1));
        Button add = button("＋ Сайт", ORANGE, Color.WHITE);
        add.setOnClickListener(v -> showAddBookmarkDialog("", ""));
        header.addView(add, new LinearLayout.LayoutParams(-2, dp(42)));
        screen.addView(header);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(18), dp(22), dp(18), dp(24));
        scroll.addView(body);

        body.addView(text("Всё нужное — в одном месте", 25, INK, true));
        TextView subtitle = text("Добавляй сайты в ярлыки и открывай их прямо здесь, не переходя во внешний браузер.", 13, MUTED, false);
        subtitle.setPadding(0, dp(7), 0, dp(18));
        body.addView(subtitle);

        LinearLayout searchCard = card();
        searchCard.setOrientation(LinearLayout.VERTICAL);
        searchCard.setPadding(dp(15), dp(15), dp(15), dp(15));
        searchCard.addView(text("Поиск Яндекса или адрес сайта", 13, INK, true));
        LinearLayout searchRow = new LinearLayout(this);
        searchRow.setGravity(Gravity.CENTER_VERTICAL);
        searchInput = new EditText(this);
        searchInput.setSingleLine(true);
        searchInput.setTextSize(14);
        searchInput.setHint("Название, запрос или https://сайт.ru");
        searchInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        searchInput.setImeOptions(EditorInfo.IME_ACTION_GO);
        searchInput.setPadding(dp(12), 0, dp(12), 0);
        searchInput.setBackground(roundStroke(Color.WHITE, 0xffdce3ec, 12));
        searchRow.addView(searchInput, new LinearLayout.LayoutParams(0, dp(48), 1));
        Button search = button("Найти", NAVY, Color.WHITE);
        LinearLayout.LayoutParams searchParams = new LinearLayout.LayoutParams(-2, dp(48));
        searchParams.leftMargin = dp(8);
        searchRow.addView(search, searchParams);
        searchCard.addView(searchRow, new LinearLayout.LayoutParams(-1, -2));
        search.setOnClickListener(v -> performSearch());
        searchInput.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_GO || actionId == EditorInfo.IME_ACTION_SEARCH) {
                performSearch(); return true;
            }
            return false;
        });
        body.addView(searchCard);

        LinearLayout quick = new LinearLayout(this);
        quick.setGravity(Gravity.CENTER_VERTICAL);
        Button yandex = button("Яндекс", 0xffffe9d7, 0xff9f4c0b);
        yandex.setOnClickListener(v -> openUrl("https://yandex.ru"));
        Button addCurrent = button("＋ Создать ярлык сайта", 0xffffe9d7, 0xff9f4c0b);
        addCurrent.setOnClickListener(v -> showAddBookmarkDialog("", ""));
        LinearLayout.LayoutParams q1 = new LinearLayout.LayoutParams(0, dp(43), 1);
        q1.topMargin = dp(12); q1.rightMargin = dp(6);
        LinearLayout.LayoutParams q2 = new LinearLayout.LayoutParams(0, dp(43), 1.6f);
        q2.topMargin = dp(12); q2.leftMargin = dp(6);
        quick.addView(yandex, q1);
        quick.addView(addCurrent, q2);
        body.addView(quick);

        LinearLayout titleRow = new LinearLayout(this);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);
        titleRow.addView(text("Сохранённые сайты", 18, INK, true), new LinearLayout.LayoutParams(0, -2, 1));
        titleRow.addView(text("НА ТЕЛЕФОНЕ", 9, MUTED, true));
        LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(-1, -2);
        titleParams.topMargin = dp(25); titleParams.bottomMargin = dp(12);
        body.addView(titleRow, titleParams);

        bookmarkList = new LinearLayout(this);
        bookmarkList.setOrientation(LinearLayout.VERTICAL);
        body.addView(bookmarkList);
        refreshBookmarkCards();

        TextView note = text("Нажми и удерживай ярлык, чтобы изменить или удалить его. Сайты и адреса хранятся только на этом устройстве.", 11, MUTED, false);
        note.setPadding(dp(4), dp(18), dp(4), dp(8));
        body.addView(note);

        screen.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        return screen;
    }

    private LinearLayout buildBrowserScreen() {
        LinearLayout screen = new LinearLayout(this);
        screen.setOrientation(LinearLayout.VERTICAL);
        screen.setBackgroundColor(Color.WHITE);
        LinearLayout nav = new LinearLayout(this);
        nav.setGravity(Gravity.CENTER_VERTICAL);
        nav.setPadding(dp(8), dp(7), dp(8), dp(7));
        nav.setBackgroundColor(NAVY);

        Button home = button("⌂", 0xff283d59, Color.WHITE);
        home.setTextSize(22);
        home.setOnClickListener(v -> showHome());
        nav.addView(home, new LinearLayout.LayoutParams(dp(44), dp(42)));
        Button back = button("‹", 0xff283d59, Color.WHITE);
        back.setTextSize(24);
        LinearLayout.LayoutParams navGap = new LinearLayout.LayoutParams(dp(42), dp(42));
        navGap.leftMargin = dp(5);
        nav.addView(back, navGap);
        back.setOnClickListener(v -> { if (webView != null && webView.canGoBack()) webView.goBack(); });
        Button forward = button("›", 0xff283d59, Color.WHITE);
        forward.setTextSize(24);
        LinearLayout.LayoutParams fwd = new LinearLayout.LayoutParams(dp(42), dp(42));
        fwd.leftMargin = dp(4);
        nav.addView(forward, fwd);
        forward.setOnClickListener(v -> { if (webView != null && webView.canGoForward()) webView.goForward(); });
        Button reload = button("↻", 0xff283d59, Color.WHITE);
        reload.setTextSize(20);
        LinearLayout.LayoutParams reloadParams = new LinearLayout.LayoutParams(dp(42), dp(42));
        reloadParams.leftMargin = dp(4);
        nav.addView(reload, reloadParams);
        reload.setOnClickListener(v -> { if (webView != null) webView.reload(); });
        Button save = button("☆", ORANGE, Color.WHITE);
        save.setTextSize(19);
        LinearLayout.LayoutParams saveParams = new LinearLayout.LayoutParams(dp(46), dp(42));
        saveParams.leftMargin = dp(5);
        nav.addView(save, saveParams);
        save.setOnClickListener(v -> {
            String current = webView == null ? "" : webView.getUrl();
            String title = webView == null ? "Новый сайт" : webView.getTitle();
            showAddBookmarkDialog(title == null ? "Новый сайт" : title, current == null ? "" : current);
        });
        screen.addView(nav);

        pageAddress = text("", 10, MUTED, false);
        pageAddress.setSingleLine(true);
        pageAddress.setPadding(dp(12), dp(5), dp(12), dp(6));
        pageAddress.setBackgroundColor(0xfff1f4f8);
        screen.addView(pageAddress);

        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setMax(100);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            progress.setProgressTintList(android.content.res.ColorStateList.valueOf(ORANGE));
        }
        screen.addView(progress, new LinearLayout.LayoutParams(-1, dp(3)));

        webFrame = new FrameLayout(this);
        webView = new WebView(this);
        webView.setBackgroundColor(Color.WHITE);
        webView.setOverScrollMode(View.OVER_SCROLL_NEVER);
        webFrame.addView(webView, new FrameLayout.LayoutParams(-1, -1));
        errorPanel = buildErrorPanel();
        webFrame.addView(errorPanel, new FrameLayout.LayoutParams(-1, -1));
        errorPanel.setVisibility(View.GONE);
        screen.addView(webFrame, new LinearLayout.LayoutParams(-1, 0, 1));
        configureWebView();
        return screen;
    }

    private View buildErrorPanel() {
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setGravity(Gravity.CENTER);
        panel.setPadding(dp(28), dp(25), dp(28), dp(25));
        panel.setBackgroundColor(Color.WHITE);
        TextView icon = text("⚠", 42, ORANGE, true);
        icon.setGravity(Gravity.CENTER);
        panel.addView(icon);
        TextView title = text("Не удалось открыть страницу", 20, INK, true);
        title.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(-1, -2);
        titleParams.topMargin = dp(12);
        panel.addView(title, titleParams);
        errorMessage = text("Проверь интернет-соединение и настройки сайта.", 13, MUTED, false);
        errorMessage.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams msgParams = new LinearLayout.LayoutParams(-1, -2);
        msgParams.topMargin = dp(10);
        panel.addView(errorMessage, msgParams);
        LinearLayout actions = new LinearLayout(this);
        actions.setGravity(Gravity.CENTER);
        Button retry = button("Повторить", ORANGE, Color.WHITE);
        retry.setOnClickListener(v -> { errorPanel.setVisibility(View.GONE); webView.reload(); });
        Button close = button("Мои сайты", NAVY, Color.WHITE);
        close.setOnClickListener(v -> showHome());
        LinearLayout.LayoutParams a = new LinearLayout.LayoutParams(-2, dp(46));
        a.topMargin = dp(20); a.rightMargin = dp(6);
        actions.addView(retry, a);
        LinearLayout.LayoutParams b = new LinearLayout.LayoutParams(-2, dp(46));
        b.topMargin = dp(20); b.leftMargin = dp(6);
        actions.addView(close, b);
        panel.addView(actions);
        return panel;
    }

    private void configureWebView() {
        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setGeolocationEnabled(true);
        settings.setLoadsImagesAutomatically(true);
        settings.setJavaScriptCanOpenWindowsAutomatically(false);
        settings.setSupportMultipleWindows(false);
        settings.setMediaPlaybackRequiresUserGesture(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(true);
        settings.setUseWideViewPort(true);
        settings.setLoadWithOverviewMode(true);
        settings.setDefaultTextEncodingName("UTF-8");
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) settings.setSafeBrowsingEnabled(true);

        CookieManager cookies = CookieManager.getInstance();
        cookies.setAcceptCookie(true);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) cookies.setAcceptThirdPartyCookies(webView, false);

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                return handleUrl(request.getUrl().toString());
            }
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, String url) { return handleUrl(url); }
            @Override
            public void onPageStarted(WebView view, String url, android.graphics.Bitmap favicon) {
                errorPanel.setVisibility(View.GONE);
                pageAddress.setText(url);
                progress.setVisibility(View.VISIBLE);
            }
            @Override
            public void onPageFinished(WebView view, String url) {
                progress.setVisibility(View.GONE);
                pageAddress.setText(url);
                CookieManager.getInstance().flush();
            }
            @Override
            public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
                super.onReceivedError(view, request, error);
                if (request == null || request.isForMainFrame()) {
                    showBrowserError("Сбой загрузки: " + (error == null ? "нет соединения" : error.getDescription()) + ". Проверь интернет и попробуй снова.");
                }
            }
            @Override
            public void onReceivedHttpError(WebView view, WebResourceRequest request, android.webkit.WebResourceResponse response) {
                super.onReceivedHttpError(view, request, response);
                if (request != null && request.isForMainFrame() && response != null && response.getStatusCode() >= 400) {
                    showBrowserError("Сайт вернул ошибку HTTP " + response.getStatusCode() + ". Проверь адрес или настройки сервера.");
                }
            }
            @Override
            public void onReceivedSslError(WebView view, SslErrorHandler handler, SslError error) {
                handler.cancel();
                showBrowserError("Защищённое соединение не прошло проверку сертификата. Приложение не будет отключать SSL-проверку. Исправьте сертификат сайта или откройте другой адрес.");
            }
        });

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView view, int value) {
                progress.setProgress(value);
                progress.setVisibility(value >= 100 ? View.GONE : View.VISIBLE);
            }
            @Override
            public void onGeolocationPermissionsShowPrompt(String origin, GeolocationPermissions.Callback callback) {
                if (hasLocationPermission()) callback.invoke(origin, true, false);
                else {
                    pendingGeoOrigin = origin;
                    pendingGeoCallback = callback;
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION}, LOCATION_PERMISSION_REQUEST);
                    } else callback.invoke(origin, false, false);
                }
            }
            @Override
            public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback, FileChooserParams params) {
                if (filePathCallback != null) filePathCallback.onReceiveValue(null);
                filePathCallback = callback;
                Intent pick = new Intent(Intent.ACTION_GET_CONTENT);
                pick.addCategory(Intent.CATEGORY_OPENABLE);
                pick.setType("*/*");
                try {
                    startActivityForResult(Intent.createChooser(pick, "Выберите файл"), FILE_CHOOSER_REQUEST);
                    return true;
                } catch (Exception e) {
                    filePathCallback = null;
                    Toast.makeText(MainActivity.this, "Не удалось открыть выбор файла", Toast.LENGTH_SHORT).show();
                    return false;
                }
            }
        });
    }

    private boolean handleUrl(String raw) {
        Uri uri = Uri.parse(raw);
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase();
        if (scheme.equals("http") || scheme.equals("https")) return false;
        if (scheme.equals("tel")) {
            try { startActivity(new Intent(Intent.ACTION_DIAL, uri)); } catch (Exception ignored) { }
            return true;
        }
        if (scheme.equals("mailto") || scheme.equals("sms")) {
            try { startActivity(new Intent(Intent.ACTION_VIEW, uri)); } catch (Exception ignored) { }
            return true;
        }
        if (scheme.equals("intent")) {
            try {
                Intent intent = Intent.parseUri(raw, Intent.URI_INTENT_SCHEME);
                if (intent.resolveActivity(getPackageManager()) != null) startActivity(intent);
            } catch (Exception ignored) { }
            return true;
        }
        return true;
    }

    private void showBrowserError(String message) {
        runOnUiThread(() -> {
            if (progress != null) progress.setVisibility(View.GONE);
            if (errorMessage != null) errorMessage.setText(message);
            if (errorPanel != null) errorPanel.setVisibility(View.VISIBLE);
        });
    }

    private void openUrl(String url) {
        String normalized = normalizeUrl(url);
        if (normalized == null) {
            Toast.makeText(this, "Введите корректный адрес сайта", Toast.LENGTH_SHORT).show();
            return;
        }
        showBrowser();
        errorPanel.setVisibility(View.GONE);
        webView.loadUrl(normalized);
    }

    private void performSearch() {
        String query = searchInput == null ? "" : searchInput.getText().toString().trim();
        if (query.isEmpty()) return;
        hideKeyboard();
        Uri candidate = Uri.parse(query.contains("://") ? query : "https://" + query);
        if (!query.contains(" ") && candidate.getHost() != null && candidate.getHost().contains(".")) {
            openUrl(query);
        } else {
            try {
                openUrl("https://yandex.ru/search/?text=" + URLEncoder.encode(query, "UTF-8"));
            } catch (Exception ignored) { openUrl("https://yandex.ru"); }
        }
    }

    private String normalizeUrl(String raw) {
        if (raw == null) return null;
        String value = raw.trim();
        if (value.isEmpty()) return null;
        if (!value.matches("(?i)^https?://.*")) value = "https://" + value;
        Uri uri = Uri.parse(value);
        String scheme = uri.getScheme();
        if (scheme == null || !(scheme.equalsIgnoreCase("http") || scheme.equalsIgnoreCase("https"))) return null;
        if (uri.getHost() == null || uri.getHost().trim().isEmpty()) return null;
        if (uri.getUserInfo() != null) return null;
        return uri.toString();
    }

    private void showAddBookmarkDialog(String suggestedName, String suggestedUrl) {
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(20), dp(10), dp(20), 0);
        EditText name = new EditText(this);
        name.setSingleLine(true);
        name.setHint("Название ярлыка, например Мой сайт");
        name.setText(suggestedName == null ? "" : suggestedName);
        EditText address = new EditText(this);
        address.setSingleLine(true);
        address.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        address.setHint("https://example.ru");
        address.setText(suggestedUrl == null ? "" : suggestedUrl);
        form.addView(name);
        form.addView(address);
        new AlertDialog.Builder(this)
                .setTitle("Создать ярлык сайта")
                .setMessage("Сайт сохранится в списке «Мои сайты» на этом телефоне.")
                .setView(form)
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Сохранить", (dialog, which) -> {
                    String label = name.getText().toString().trim();
                    String entered = address.getText().toString();
                    String url = normalizeUrl(entered);
                    if (label.isEmpty()) label = url == null ? "Новый сайт" : Uri.parse(url).getHost();
                    if (url == null) {
                        Toast.makeText(this, "Проверьте адрес: нужен сайт с http:// или https://", Toast.LENGTH_LONG).show();
                        showAddBookmarkDialog(label, entered);
                        return;
                    }
                    addBookmark(label, url);
                }).show();
    }

    private void addBookmark(String name, String url) {
        for (int i = 0; i < bookmarks.size(); i++) {
            if (bookmarks.get(i).url.equalsIgnoreCase(url)) {
                bookmarks.set(i, new Bookmark(name, url));
                saveBookmarks();
                refreshBookmarkCards();
                Toast.makeText(this, "Ярлык обновлён", Toast.LENGTH_SHORT).show();
                return;
            }
        }
        bookmarks.add(0, new Bookmark(name, url));
        saveBookmarks();
        refreshBookmarkCards();
        Toast.makeText(this, "Сайт добавлен в ярлыки", Toast.LENGTH_SHORT).show();
    }

    private void refreshBookmarkCards() {
        if (bookmarkList == null) return;
        bookmarkList.removeAllViews();
        if (bookmarks.isEmpty()) {
            TextView empty = text("Здесь пока пусто. Нажми «＋ Сайт», чтобы создать первый ярлык.", 13, MUTED, false);
            empty.setPadding(dp(10), dp(20), dp(10), dp(20));
            bookmarkList.addView(empty);
            return;
        }
        for (int i = 0; i < bookmarks.size(); i += 2) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.TOP);
            row.addView(bookmarkCard(bookmarks.get(i)), new LinearLayout.LayoutParams(0, -2, 1));
            if (i + 1 < bookmarks.size()) {
                View gap = new View(this);
                row.addView(gap, new LinearLayout.LayoutParams(dp(10), 1));
                row.addView(bookmarkCard(bookmarks.get(i + 1)), new LinearLayout.LayoutParams(0, -2, 1));
            } else {
                row.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1));
            }
            LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(-1, -2);
            rowParams.bottomMargin = dp(10);
            bookmarkList.addView(row, rowParams);
        }
    }

    private View bookmarkCard(Bookmark bookmark) {
        LinearLayout item = card();
        item.setOrientation(LinearLayout.VERTICAL);
        item.setPadding(dp(13), dp(14), dp(13), dp(13));
        TextView icon = text(firstLetters(bookmark.name), 18, Color.WHITE, true);
        icon.setGravity(Gravity.CENTER);
        icon.setBackground(rounded(ORANGE, 12));
        item.addView(icon, new LinearLayout.LayoutParams(dp(42), dp(42)));
        TextView label = text(bookmark.name, 14, INK, true);
        label.setMaxLines(1);
        label.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams labelParams = new LinearLayout.LayoutParams(-1, -2);
        labelParams.topMargin = dp(10);
        item.addView(label, labelParams);
        TextView address = text(bookmark.url, 10, MUTED, false);
        address.setMaxLines(2);
        address.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams addressParams = new LinearLayout.LayoutParams(-1, dp(30));
        addressParams.topMargin = dp(3);
        item.addView(address, addressParams);
        item.setOnClickListener(v -> openUrl(bookmark.url));
        item.setOnLongClickListener(v -> {
            new AlertDialog.Builder(this).setTitle("Ярлык «" + bookmark.name + "»")
                    .setItems(new String[]{"Открыть", "Изменить", "Удалить"}, (d, which) -> {
                        if (which == 0) openUrl(bookmark.url);
                        else if (which == 1) showAddBookmarkDialog(bookmark.name, bookmark.url);
                        else new AlertDialog.Builder(this).setMessage("Удалить ярлык из списка?")
                                .setNegativeButton("Оставить", null)
                                .setPositiveButton("Удалить", (dd, ww) -> {
                                    bookmarks.remove(bookmark);
                                    saveBookmarks();
                                    refreshBookmarkCards();
                                }).show();
                    }).show();
            return true;
        });
        return item;
    }

    private void showHome() {
        if (homeScreen != null) homeScreen.setVisibility(View.VISIBLE);
        if (browserScreen != null) browserScreen.setVisibility(View.GONE);
        if (searchInput != null) searchInput.setText("");
    }

    private void showBrowser() {
        if (homeScreen != null) homeScreen.setVisibility(View.GONE);
        if (browserScreen != null) browserScreen.setVisibility(View.VISIBLE);
    }

    private boolean hasLocationPermission() {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.M
                || checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                || checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED;
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == LOCATION_PERMISSION_REQUEST && pendingGeoCallback != null) {
            boolean granted = hasLocationPermission();
            pendingGeoCallback.invoke(pendingGeoOrigin, granted, false);
            pendingGeoCallback = null;
            pendingGeoOrigin = null;
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == FILE_CHOOSER_REQUEST && filePathCallback != null) {
            Uri[] result = null;
            if (resultCode == RESULT_OK && data != null && data.getData() != null) result = new Uri[]{data.getData()};
            filePathCallback.onReceiveValue(result);
            filePathCallback = null;
        }
    }

    @Override
    public void onBackPressed() {
        if (browserScreen != null && browserScreen.getVisibility() == View.VISIBLE) {
            if (webView != null && webView.canGoBack()) webView.goBack();
            else showHome();
        } else {
            super.onBackPressed();
        }
    }

    private void hideKeyboard() {
        try {
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null && getCurrentFocus() != null) {
                imm.hideSoftInputFromWindow(getCurrentFocus().getWindowToken(), 0);
            }
        } catch (Exception ignored) { }
    }

    private String firstLetters(String value) {
        if (value == null || value.trim().isEmpty()) return "W";
        return value.trim().substring(0, 1).toUpperCase();
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        if (bold) view.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return view;
    }

    private Button button(String label, int background, int foreground) {
        Button button = new Button(this);
        button.setText(label);
        button.setTextColor(foreground);
        button.setTextSize(12);
        button.setAllCaps(false);
        button.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        button.setPadding(dp(10), 0, dp(10), 0);
        button.setMinHeight(0);
        button.setMinimumHeight(0);
        button.setBackground(rounded(background, 12));
        return button;
    }

    private LinearLayout card() {
        LinearLayout layout = new LinearLayout(this);
        layout.setBackground(roundStroke(Color.WHITE, 0xffe5eaf0, 17));
        layout.setElevation(dp(1));
        return layout;
    }

    private GradientDrawable rounded(int color, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radius));
        return d;
    }

    private GradientDrawable roundStroke(int color, int stroke, int radius) {
        GradientDrawable d = rounded(color, radius);
        d.setStroke(dp(1), stroke);
        return d;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onDestroy() {
        if (filePathCallback != null) filePathCallback.onReceiveValue(null);
        if (pendingGeoCallback != null) pendingGeoCallback.invoke(pendingGeoOrigin, false, false);
        if (webView != null) {
            webView.stopLoading();
            webView.setWebChromeClient(null);
            webView.setWebViewClient(null);
            webView.destroy();
        }
        super.onDestroy();
    }
}