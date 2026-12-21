package io.github.dieckbout.heimtraining;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.Insets;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.LinearLayout;
import android.window.OnBackInvokedDispatcher;

import org.json.JSONObject;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * Heimtraining als App: dieselbe Web-App wie auf GitHub Pages, aus den Assets geladen (ganz ohne Netz).
 * Über die Brücke „HTNative“ bekommt das Widget nach jeder Änderung neue Daten.
 */
public class MainActivity extends Activity {
    private static final String HOST = "appassets.androidplatform.net";
    private static final String START = "https://" + HOST + "/www/index.html";
    private static final int REQ_OPEN = 1, REQ_SAVE = 2;
    private static final int GREEN = 0xFF9BE15D, CHAR = 0xFF17181C, WO = 0xFF111214;

    private WebView web;
    private View top, bottom;
    private ValueCallback<Uri[]> fileCb;
    private String saveText, saveName;
    private boolean loaded, dark;
    private String openLater;
    /** Höhe der Navigations- oder Gestenleiste in dp; die Leiste unten in der App reicht darunter bis an den Rand */
    private volatile float nbDp;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(CHAR);
        top = new View(this);
        bottom = new View(this);
        web = new WebView(this);
        root.addView(top, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0));
        root.addView(web, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        root.addView(bottom, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0));
        setContentView(root);
        setupBars(root);

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setSupportZoom(false);
        web.setBackgroundColor(Color.WHITE);
        web.setWebViewClient(new Client());
        web.setWebChromeClient(new Chrome());
        web.addJavascriptInterface(new Bridge(), "HTNative");

        if (Build.VERSION.SDK_INT >= 33) {
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, this::back);
        }
        String a = openFrom(getIntent());
        web.loadUrl(START + (a != null ? "?a=" + a : ""));
    }

    private static String openFrom(Intent i) {
        String a = i == null ? null : i.getStringExtra("open");
        return "gewicht".equals(a) || "gewicht-neu".equals(a) ? a : null;
    }

    @Override
    protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        setIntent(i);
        String a = openFrom(i);
        if (a == null) return;
        if (loaded) js("window.HTOpen&&HTOpen('" + ("gewicht".equals(a) ? "weight" : "weight-new") + "')");
        else openLater = a;
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (loaded) js("window.HTResume&&HTResume()");
    }

    private void js(String code) {
        web.evaluateJavascript(code, null);
    }

    // ---------- Zurück: erst Blätter und Ansichten der App schließen ----------

    private void back() {
        if (web.canGoBack()) web.goBack();
        else moveTaskToBack(true);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        back();
    }

    // ---------- Leisten oben und unten ----------

    private void setupBars(View root) {
        Window w = getWindow();
        if (Build.VERSION.SDK_INT >= 30) {
            w.setDecorFitsSystemWindows(false);
            w.setStatusBarColor(Color.TRANSPARENT);
            w.setNavigationBarColor(Color.TRANSPARENT);
            if (Build.VERSION.SDK_INT >= 29) w.setNavigationBarContrastEnforced(false);
            root.setOnApplyWindowInsetsListener((v, ins) -> {
                Insets b = ins.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                Insets ime = ins.getInsets(WindowInsets.Type.ime());
                top.getLayoutParams().height = b.top;
                // Mit Tastatur endet die Seite über der Tastatur, sonst reicht sie bis an den unteren Rand
                boolean kb = ime.bottom > b.bottom;
                bottom.getLayoutParams().height = kb ? ime.bottom : 0;
                float nb = kb ? 0 : b.bottom / getResources().getDisplayMetrics().density;
                if (nb != nbDp) {
                    nbDp = nb;
                    if (loaded) js("document.documentElement.style.setProperty('--nb','" + nb + "px')");
                }
                v.setPadding(b.left, 0, b.right, 0);
                top.requestLayout();
                bottom.requestLayout();
                return WindowInsets.CONSUMED;
            });
        }
        bars(false);
    }

    @SuppressWarnings("deprecation")
    private void bars(boolean d) {
        dark = d;
        top.setBackgroundColor(d ? WO : GREEN);
        bottom.setBackgroundColor(d ? WO : CHAR);
        Window w = getWindow();
        if (Build.VERSION.SDK_INT >= 30) {
            WindowInsetsController c = w.getInsetsController();
            if (c != null) c.setSystemBarsAppearance(d ? 0 : WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS,
                    WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS);
        } else {
            w.setStatusBarColor(d ? WO : GREEN);
            w.setNavigationBarColor(d ? WO : CHAR);
            View dv = w.getDecorView();
            int f = dv.getSystemUiVisibility();
            dv.setSystemUiVisibility(d ? f & ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR : f | View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);
        }
    }

    // ---------- Web-App aus den Assets ----------

    private final class Client extends WebViewClient {
        @Override
        public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
            Uri u = r.getUrl();
            if (!HOST.equals(u.getHost())) return null;
            String p = u.getPath();
            if (p == null || !p.startsWith("/www/") || p.contains("..")) return missing();
            try {
                InputStream in = getAssets().open(p.substring(1));
                String mime = p.endsWith(".html") ? "text/html" : p.endsWith(".woff2") ? "font/woff2" : p.endsWith(".json") ? "application/json"
                        : p.endsWith(".svg") ? "image/svg+xml" : p.endsWith(".png") ? "image/png" : p.endsWith(".js") ? "text/javascript" : "application/octet-stream";
                WebResourceResponse res = new WebResourceResponse(mime, mime.startsWith("text") ? "utf-8" : null, in);
                Map<String, String> h = new HashMap<>();
                h.put("Cache-Control", "no-cache");
                res.setResponseHeaders(h);
                return res;
            } catch (IOException e) {
                return missing();
            }
        }

        private WebResourceResponse missing() {
            return new WebResourceResponse("text/plain", "utf-8", 404, "Not Found", new HashMap<>(), new ByteArrayInputStream(new byte[0]));
        }

        @Override
        public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
            Uri u = r.getUrl();
            if (HOST.equals(u.getHost())) return false;
            // Links nach draußen öffnet der Browser
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, u));
            } catch (ActivityNotFoundException ignored) {
            }
            return true;
        }

        @Override
        public void onPageFinished(WebView v, String url) {
            loaded = true;
            js("document.documentElement.style.setProperty('--nb','" + nbDp + "px')");
            if (openLater != null) {
                js("window.HTOpen&&HTOpen('" + ("gewicht".equals(openLater) ? "weight" : "weight-new") + "')");
                openLater = null;
            }
        }
    }

    // ---------- Sicherung laden (Dateiauswahl) ----------

    private final class Chrome extends WebChromeClient {
        @Override
        public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb, FileChooserParams p) {
            if (fileCb != null) fileCb.onReceiveValue(null);
            fileCb = cb;
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*");
            try {
                startActivityForResult(i, REQ_OPEN);
            } catch (ActivityNotFoundException e) {
                fileCb = null;
                return false;
            }
            return true;
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == REQ_OPEN) {
            if (fileCb != null) fileCb.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(res, data));
            fileCb = null;
        } else if (req == REQ_SAVE) {
            boolean ok = false;
            String name = saveName;
            if (res == RESULT_OK && data != null && data.getData() != null && saveText != null) {
                Uri u = data.getData();
                try (OutputStream out = getContentResolver().openOutputStream(u, "wt")) {
                    if (out != null) {
                        out.write(saveText.getBytes(StandardCharsets.UTF_8));
                        ok = true;
                    }
                } catch (IOException | SecurityException e) {
                    ok = false;
                }
                try (Cursor c = getContentResolver().query(u, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
                    if (c != null && c.moveToFirst()) name = c.getString(0);
                } catch (RuntimeException ignored) {
                }
            }
            saveText = null;
            if (res == RESULT_OK || ok) js("window.HTSaved&&HTSaved(" + ok + "," + JSONObject.quote(name == null ? "" : name) + ")");
        }
    }

    // ---------- Brücke für die Web-App ----------

    final class Bridge {
        /** Neue Daten fürs Widget (nach jeder Änderung in der App) */
        @JavascriptInterface
        public void widget(String json) {
            WidgetData.fromApp(getApplicationContext(), json);
            WidgetProvider.updateAll(getApplicationContext());
        }

        /** Im Widget eingetragenes Gewicht, das die App noch übernehmen soll */
        @JavascriptInterface
        public String pending() {
            return WidgetData.pending(getApplicationContext());
        }

        /** Sicherung speichern: Android fragt, wohin (Downloads, Drive …) */
        @JavascriptInterface
        public void save(String name, String text) {
            runOnUiThread(() -> {
                saveText = text;
                saveName = name;
                Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                        .setType("application/json").putExtra(Intent.EXTRA_TITLE, name);
                try {
                    startActivityForResult(i, REQ_SAVE);
                } catch (ActivityNotFoundException e) {
                    saveText = null;
                    js("window.HTSaved&&HTSaved(false,'')");
                }
            });
        }

        /** Bildschirm bleibt während des Trainings an */
        @JavascriptInterface
        public void awake(boolean on) {
            runOnUiThread(() -> {
                if (on) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            });
        }

        /** Tastatur zeigen, wenn die App die Eingabe ohne Tippen öffnet (z. B. vom Widget aus) */
        @JavascriptInterface
        public void keyboard() {
            web.postDelayed(() -> {
                web.requestFocus();
                InputMethodManager imm = getSystemService(InputMethodManager.class);
                if (imm != null) imm.showSoftInput(web, InputMethodManager.SHOW_IMPLICIT);
            }, 150);
        }

        /** Höhe der Gestenleiste in dp (für die Leiste unten in der App) */
        @JavascriptInterface
        public float nb() {
            return nbDp;
        }

        /** Leisten passend zur Ansicht: dunkel im Training */
        @JavascriptInterface
        public void bars(String mode) {
            runOnUiThread(() -> MainActivity.this.bars("dark".equals(mode)));
        }
    }
}
