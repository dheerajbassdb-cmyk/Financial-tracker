package com.financialtracker.app;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.content.ComponentName;
import android.text.TextUtils;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

/**
 * Financial Tracker: WebView wrapper, on-device localStorage, fully offline.
 * The only bridge opens other apps (CRED / Google Pay / PhonePe) or an
 * https link (Play Store fallback). It never reads accounts or credentials.
 */
public class MainActivity extends Activity {
    private WebView webView;

    public class Bridge {
        /** Launch an installed app by package. Returns false if not installed. */
        @JavascriptInterface
        public boolean openApp(String pkg) {
            try {
                Intent launch = getPackageManager().getLaunchIntentForPackage(pkg);
                if (launch == null) return false;
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(launch);
                return true;
            } catch (Exception e) {
                return false;
            }
        }

        /** True if user enabled us in Settings > Notification access. */
        @JavascriptInterface
        public boolean isNotificationAccessEnabled() {
            try {
                String flat = Settings.Secure.getString(
                        getContentResolver(), "enabled_notification_listeners");
                if (TextUtils.isEmpty(flat)) return false;
                String mine = new ComponentName(MainActivity.this,
                        BillNotificationListenerService.class).flattenToString();
                String mineShort = new ComponentName(MainActivity.this,
                        BillNotificationListenerService.class).flattenToShortString();
                for (String part : flat.split(":")) {
                    if (part.equals(mine) || part.equals(mineShort)) return true;
                }
                return false;
            } catch (Exception e) { return false; }
        }

        /** Open Settings > Notification access so the user can enable us. */
        @JavascriptInterface
        public boolean openNotificationAccessSettings() {
            try {
                Intent i = new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS);
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(i);
                return true;
            } catch (Exception e) { return false; }
        }

        /** Queued detected bill updates as JSON (local only). */
        @JavascriptInterface
        public String getDetectedJson() {
            try { return DetectedStore.toJson(MainActivity.this); }
            catch (Exception e) { return "[]"; }
        }

        /** Remove one detected item after Accept/Dismiss in the UI. */
        @JavascriptInterface
        public void dismissDetected(String id) {
            try { DetectedStore.remove(MainActivity.this, id); } catch (Exception ignored) {}
        }

        /** Open an https link (e.g. Play Store listing) in the system handler. */
        @JavascriptInterface
        public boolean openUrl(String url) {
            try {
                Intent view = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
                view.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(view);
                return true;
            } catch (Exception e) {
                return false;
            }
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        webView = new WebView(this);
        setContentView(webView);
        WebSettings s = webView.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(true);
        s.setBuiltInZoomControls(false);
        s.setDisplayZoomControls(false);
        s.setSupportZoom(false);
        s.setTextZoom(100);
        s.setUseWideViewPort(true);
        webView.addJavascriptInterface(new Bridge(), "AndroidBridge");
        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                return handleExternal(request.getUrl().toString());
            }

            @Override
            @SuppressWarnings("deprecation")
            public boolean shouldOverrideUrlLoading(WebView view, String url) {
                return handleExternal(url);
            }
        });
        webView.loadUrl("file:///android_asset/index.html");
    }

    /** Keep the app page loaded; hand intent://, market:// and https to Android. */
    private boolean handleExternal(String url) {
        if (url == null || url.startsWith("file:///android_asset/")) return false;
        try {
            if (url.startsWith("intent://")) {
                Intent intent = Intent.parseUri(url, Intent.URI_INTENT_SCHEME);
                try {
                    startActivity(intent);
                } catch (ActivityNotFoundException e) {
                    String fallback = intent.getStringExtra("browser_fallback_url");
                    if (fallback != null) {
                        startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(fallback)));
                    }
                }
                return true;
            }
            if (url.startsWith("market://") || url.startsWith("https://") || url.startsWith("http://")) {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
                return true;
            }
        } catch (Exception ignored) {
            return true; // never let a bad external link replace the app page
        }
        return false;
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (webView != null) {
            webView.evaluateJavascript(
                "window.__ftRenderLive && window.__ftRenderLive()", null);
        }
    }

    @Override
    public void onBackPressed() {
        if (webView == null) { super.onBackPressed(); return; }
        webView.evaluateJavascript(
                "window.__ftBack ? window.__ftBack() : false",
                new ValueCallback<String>() {
                    @Override
                    public void onReceiveValue(String value) {
                        if (!"true".equals(value)) {
                            if (webView.canGoBack()) webView.goBack();
                            else MainActivity.super.onBackPressed();
                        }
                    }
                });
    }
}
