package lk.electrohub.rashxusage;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.DownloadManager;
import android.app.Dialog;
import android.app.NotificationManager;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.net.http.SslError;
import android.webkit.SslErrorHandler;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.DatePicker;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.RadioButton;
import android.widget.Switch;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.webkit.WebChromeClient;
import android.webkit.CookieManager;
import android.webkit.ValueCallback;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.biometric.BiometricManager;
import androidx.biometric.BiometricPrompt;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.FragmentActivity;

import com.journeyapps.barcodescanner.ScanContract;
import com.journeyapps.barcodescanner.ScanOptions;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import javax.crypto.spec.PBEKeySpec;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.crypto.SecretKeyFactory;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;

public class MainActivity extends FragmentActivity {
    private static final String HOME = "https://usage.rashx.online/";
    private static final String SECURITY_PREFS = "rashx_security";
    private static final int REQUEST_BACKUP_CREATE = 7201;
    private static final int REQUEST_BACKUP_RESTORE = 7202;
    private static final int FILE_CHOOSER_REQUEST = 1401;
    private static final String APP_PREFS = "rashx_app_preferences";
    private static final int BG = Color.rgb(5, 10, 24);
    private static final int CARD = Color.rgb(15, 28, 48);
    private static final int ACCENT = Color.rgb(0, 220, 190);
    private static final int MUTED = Color.rgb(145, 164, 190);

    private WebView webView;
    private ProgressBar progress;
    private TextView savedButton;
    private FrameLayout pageFrame;
    private View privacyOverlay;
    private Bundle pendingWebViewState;
    private ActivityResultLauncher<ScanOptions> qrScanner;
    private String pendingBackupPassword;
    private boolean webContentLoaded = false;
    private boolean privacyLocked = false;
    private boolean lockPending = false;
    private boolean lockPromptShowing = false;
    private boolean skipNextPauseLock = false;
    private boolean allowResumeWithoutLock = false;
    private boolean notificationPermissionRequested = false;
    private boolean rateLimitDialogShowing = false;
    private boolean liteMode = true;
    private TextView liteButton;
    private View errorPanel;
    private ValueCallback<Uri[]> filePathCallback;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        liteMode = getSharedPreferences(APP_PREFS, MODE_PRIVATE).getBoolean("lite_mode", true);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);

        qrScanner = registerForActivityResult(new ScanContract(), result -> {
            skipNextPauseLock = false;
            if (result.getContents() == null) return;
            String scanned = result.getContents().trim();
            if (isVpnConfigLink(scanned)) {
                showAddLinkDialog(scanned, suggestName(scanned));
            } else {
                Toast.makeText(this, "QR code does not contain a valid VLESS or Trojan link.", Toast.LENGTH_LONG).show();
            }
        });

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);
        root.setOnApplyWindowInsetsListener((view, windowInsets) -> {
            int topInset;
            int bottomInset;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                android.graphics.Insets bars = windowInsets.getInsets(
                    WindowInsets.Type.statusBars() | WindowInsets.Type.navigationBars());
                topInset = bars.top;
                bottomInset = bars.bottom;
            } else {
                topInset = windowInsets.getSystemWindowInsetTop();
                bottomInset = windowInsets.getSystemWindowInsetBottom();
            }
            view.setPadding(0, topInset, 0, bottomInset);
            return windowInsets;
        });

        LinearLayout topBar = new LinearLayout(this);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        topBar.setPadding(dp(14), dp(7), dp(12), dp(7));
        topBar.setBackgroundColor(Color.rgb(8, 18, 34));

        LinearLayout brand = new LinearLayout(this);
        brand.setOrientation(LinearLayout.VERTICAL);
        TextView title = new TextView(this);
        title.setText("RASHX");
        title.setTextColor(Color.WHITE);
        title.setTextSize(16);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        TextView subtitle = new TextView(this);
        subtitle.setText("USAGE PORTAL  •  v2.0.2");
        subtitle.setTextColor(MUTED);
        subtitle.setTextSize(9);
        subtitle.setLetterSpacing(0.08f);
        brand.addView(title);
        brand.addView(subtitle);
        topBar.addView(brand, new LinearLayout.LayoutParams(0, -2, 1));

        liteButton = toolbarButton(liteMode ? "LITE ON" : "LITE OFF",
            liteMode ? ACCENT : Color.rgb(27, 43, 63),
            liteMode ? Color.rgb(4, 25, 34) : Color.WHITE);
        LinearLayout.LayoutParams liteParams = new LinearLayout.LayoutParams(-2, dp(40));
        liteParams.rightMargin = dp(5);
        topBar.addView(liteButton, liteParams);
        liteButton.setOnClickListener(v -> toggleLiteMode());

        TextView reloadButton = toolbarButton("RELOAD", Color.rgb(27, 43, 63), Color.WHITE);
        LinearLayout.LayoutParams reloadParams = new LinearLayout.LayoutParams(-2, dp(40));
        reloadParams.rightMargin = dp(5);
        topBar.addView(reloadButton, reloadParams);
        reloadButton.setOnClickListener(v -> reloadPage());

        TextView toolsButton = toolbarButton("TOOLS", Color.rgb(27, 43, 63), Color.WHITE);
        LinearLayout.LayoutParams toolsParams = new LinearLayout.LayoutParams(-2, dp(40));
        toolsParams.rightMargin = dp(5);
        topBar.addView(toolsButton, toolsParams);
        toolsButton.setOnClickListener(v -> showToolsDialog());

        savedButton = toolbarButton("SAVED 0", ACCENT, Color.rgb(4, 25, 34));
        topBar.addView(savedButton, new LinearLayout.LayoutParams(-2, dp(40)));
        savedButton.setOnClickListener(v -> showSavedLinksDialog());
        updateSavedButton();

        pageFrame = new FrameLayout(this);
        webView = new WebView(this);
        CookieManager.getInstance().setAcceptCookie(true);
        CookieManager.getInstance().setAcceptThirdPartyCookies(webView, true);
        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setLoadWithOverviewMode(true);
        settings.setUseWideViewPort(true);
        settings.setJavaScriptCanOpenWindowsAutomatically(false);
        settings.setSupportMultipleWindows(false);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(true);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        settings.setCacheMode(WebSettings.LOAD_DEFAULT);
        settings.setMediaPlaybackRequiresUserGesture(liteMode);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) settings.setSafeBrowsingEnabled(true);
        webView.setOverScrollMode(View.OVER_SCROLL_NEVER);
        webView.setBackgroundColor(BG);
        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView view, int newProgress) {
                progress.setProgress(newProgress);
                progress.setVisibility(newProgress >= 100 ? View.GONE : View.VISIBLE);
            }

            @Override
            public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback,
                    FileChooserParams params) {
                if (filePathCallback != null) filePathCallback.onReceiveValue(null);
                filePathCallback = callback;
                try {
                    skipNextPauseLock = true;
                    allowResumeWithoutLock = true;
                    startActivityForResult(params.createIntent(), FILE_CHOOSER_REQUEST);
                    return true;
                } catch (Exception e) {
                    filePathCallback = null;
                    skipNextPauseLock = false;
                    allowResumeWithoutLock = false;
                    toast("The file picker could not be opened.");
                    return false;
                }
            }
        });
        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                return handleUrl(request.getUrl());
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, String url) {
                return handleUrl(Uri.parse(url));
            }

            @Override
            public void onPageStarted(WebView view, String url, android.graphics.Bitmap favicon) {
                super.onPageStarted(view, url, favicon);
                hideError();
                progress.setVisibility(View.VISIBLE);
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                progress.setVisibility(View.GONE);
                if (!isRashxHost(url)) return;
                applyLiteMode(view);

                String inspect = "(function(){var t=(document.body&&document.body.innerText)||'';" +
                    "var blocked=/Access Temporarily Blocked|Too many failed lookup attempts|too many requests|rate.?limit/i.test(t);" +
                    "var m=t.match(/Unblocked at:\\s*([0-9]{4}-[0-9]{2}-[0-9]{2}\\s+[0-9]{2}:[0-9]{2}:[0-9]{2})/i);" +
                    "return JSON.stringify({blocked:blocked,until:m?m[1]:''});})()";
                view.evaluateJavascript(inspect, value -> {
                    try {
                        String json = new JSONArray("[" + value + "]").getString(0);
                        JSONObject result = new JSONObject(json);
                        if (result.optBoolean("blocked")) {
                            showRateLimitNotice(result.optString("until", ""));
                        } else {
                            rateLimitDialogShowing = false;
                            installLookupDebounce(view);
                        }
                    } catch (Exception ignored) {}
                });
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
                super.onReceivedError(view, request, error);
                if (request.isForMainFrame()) showError();
            }

            @Override
            public void onReceivedHttpError(WebView view, WebResourceRequest request,
                                            android.webkit.WebResourceResponse response) {
                super.onReceivedHttpError(view, request, response);
                if (!request.isForMainFrame()) return;
                if (response.getStatusCode() == 429) {
                    String retryAfter = "";
                    if (response.getResponseHeaders() != null) retryAfter = response.getResponseHeaders().get("Retry-After");
                    showRateLimitNotice(retryAfter == null ? "" : retryAfter);
                } else if (response.getStatusCode() >= 500) {
                    showError();
                }
            }

            @Override
            public void onReceivedSslError(WebView view, SslErrorHandler handler, SslError error) {
                handler.cancel();
                showError();
                toast("The secure website connection could not be verified.");
            }
        });

        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setMax(100);
        progress.setProgressTintList(android.content.res.ColorStateList.valueOf(ACCENT));
        progress.setBackgroundColor(Color.rgb(20, 35, 55));
        pageFrame.addView(webView, new FrameLayout.LayoutParams(-1, -1));
        pageFrame.addView(progress, new FrameLayout.LayoutParams(-1, dp(3), Gravity.TOP));
        errorPanel = createErrorPanel();
        errorPanel.setVisibility(View.GONE);
        pageFrame.addView(errorPanel, new FrameLayout.LayoutParams(-1, -1));
        webView.setDownloadListener((url, userAgent, contentDisposition, mimeType, contentLength) ->
            downloadFile(url, userAgent, contentDisposition, mimeType));

        root.addView(topBar, new LinearLayout.LayoutParams(-1, dp(58)));
        root.addView(pageFrame, new LinearLayout.LayoutParams(-1, 0, 1));

        FrameLayout appRoot = new FrameLayout(this);
        appRoot.addView(root, new FrameLayout.LayoutParams(-1, -1));
        createPrivacyOverlay(appRoot);
        setContentView(appRoot);
        appRoot.requestApplyInsets();

        pendingWebViewState = savedInstanceState;
        if (isPinEnabled()) {
            android.content.SharedPreferences prefs = getSharedPreferences(SECURITY_PREFS, MODE_PRIVATE);
            long backgroundAt = prefs.getLong("background_at", 0L);
            int minutes = prefs.getInt("auto_lock_minutes", 0);
            boolean forceAuthentication = prefs.getBoolean("must_authenticate", false);
            boolean shouldLock = forceAuthentication || backgroundAt <= 0L || minutes == 0 ||
                System.currentTimeMillis() - backgroundAt >= minutes * 60L * 1000L;
            if (shouldLock) {
                lockPending = true;
                prefs.edit().putBoolean("must_authenticate", true).apply();
                showPrivacyShield();
            } else {
                // Honour 1-minute / 30-minute auto-lock selection across process restarts.
                prefs.edit().remove("background_at").apply();
                loadWebsiteAfterUnlock();
            }
        } else {
            loadWebsiteAfterUnlock();
        }

        rescheduleAllReminders();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!isPinEnabled()) {
            if (privacyLocked) removePrivacyShield();
            return;
        }

        if (lockPending) {
            showUnlockPrompt();
            return;
        }

        if (allowResumeWithoutLock && privacyLocked) {
            allowResumeWithoutLock = false;
            getSharedPreferences(SECURITY_PREFS, MODE_PRIVATE).edit()
                .remove("background_at").apply();
            removePrivacyShield();
            return;
        }

        if (privacyLocked) {
            android.content.SharedPreferences prefs = getSharedPreferences(SECURITY_PREFS, MODE_PRIVATE);
            long backgroundAt = prefs.getLong("background_at", 0L);
            int minutes = prefs.getInt("auto_lock_minutes", 0);
            boolean shouldLock = backgroundAt <= 0L || minutes == 0 ||
                System.currentTimeMillis() - backgroundAt >= minutes * 60L * 1000L;
            prefs.edit().remove("background_at").apply();

            if (shouldLock) {
                lockPending = true;
                prefs.edit().putBoolean("must_authenticate", true).apply();
                showUnlockPrompt();
            } else {
                // The timer has not elapsed: remove the privacy cover without
                // asking for biometrics, while keeping the Recents snapshot masked.
                removePrivacyShield();
            }
        }
    }

    @Override
    protected void onPause() {
        CookieManager.getInstance().flush();
        if (isPinEnabled()) {
            // FLAG_SECURE prevents Android or screen-capture apps from taking a
            // dashboard snapshot while the app is locked or temporarily covered.
            getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);
            showPrivacyShield();

            if (skipNextPauseLock) {
                skipNextPauseLock = false;
            } else {
                getSharedPreferences(SECURITY_PREFS, MODE_PRIVATE).edit()
                    .putLong("background_at", System.currentTimeMillis())
                    .apply();
                int minutes = getSharedPreferences(SECURITY_PREFS, MODE_PRIVATE)
                    .getInt("auto_lock_minutes", 0);
                lockPending = lockPending || minutes == 0;
                if (lockPending) {
                    getSharedPreferences(SECURITY_PREFS, MODE_PRIVATE).edit()
                        .putBoolean("must_authenticate", true).apply();
                }
            }
        }
        super.onPause();
    }

    private void createPrivacyOverlay(FrameLayout appRoot) {
        LinearLayout cover = new LinearLayout(this);
        cover.setOrientation(LinearLayout.VERTICAL);
        cover.setGravity(Gravity.CENTER);
        cover.setPadding(dp(28), dp(28), dp(28), dp(28));
        cover.setBackgroundColor(BG);

        TextView icon = new TextView(this);
        icon.setText("◆");
        icon.setTextColor(ACCENT);
        icon.setTextSize(42);
        icon.setGravity(Gravity.CENTER);
        cover.addView(icon, new LinearLayout.LayoutParams(-1, dp(64)));

        TextView title = new TextView(this);
        title.setText("RASHX LOCKED");
        title.setTextColor(Color.WHITE);
        title.setTextSize(21);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        title.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams titleP = new LinearLayout.LayoutParams(-1, -2);
        titleP.topMargin = dp(10);
        cover.addView(title, titleP);

        TextView description = new TextView(this);
        description.setText("Your RashX dashboard is protected. Unlock to view saved subscription links and usage details.");
        description.setTextColor(MUTED);
        description.setTextSize(13);
        description.setGravity(Gravity.CENTER);
        description.setLineSpacing(dp(3), 1.0f);
        LinearLayout.LayoutParams descP = new LinearLayout.LayoutParams(-1, -2);
        descP.topMargin = dp(9);
        cover.addView(description, descP);

        Button unlock = actionButton("UNLOCK APP", ACCENT, Color.rgb(4, 25, 34));
        LinearLayout.LayoutParams unlockP = new LinearLayout.LayoutParams(-1, dp(50));
        unlockP.topMargin = dp(28);
        cover.addView(unlock, unlockP);
        unlock.setOnClickListener(v -> showUnlockPrompt());

        privacyOverlay = cover;
        privacyOverlay.setVisibility(View.GONE);
        appRoot.addView(privacyOverlay, new FrameLayout.LayoutParams(-1, -1));
        privacyOverlay.setOnApplyWindowInsetsListener((view, insets) -> {
            int top;
            int bottom;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                android.graphics.Insets bars = insets.getInsets(
                    WindowInsets.Type.statusBars() | WindowInsets.Type.navigationBars());
                top = bars.top;
                bottom = bars.bottom;
            } else {
                top = insets.getSystemWindowInsetTop();
                bottom = insets.getSystemWindowInsetBottom();
            }
            view.setPadding(0, top, 0, bottom);
            return insets;
        });
    }

    private void showPrivacyShield() {
        privacyLocked = true;
        if (webView != null) webView.setVisibility(View.GONE);
        if (privacyOverlay != null) privacyOverlay.setVisibility(View.VISIBLE);
    }

    private void removePrivacyShield() {
        privacyLocked = false;
        if (privacyOverlay != null) privacyOverlay.setVisibility(View.GONE);
        if (webView != null) webView.setVisibility(View.VISIBLE);
        getWindow().clearFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);
        loadWebsiteAfterUnlock();
    }

    private void loadWebsiteAfterUnlock() {
        if (webView == null || webContentLoaded) return;
        if (pendingWebViewState != null) {
            android.webkit.WebBackForwardList restored = webView.restoreState(pendingWebViewState);
            pendingWebViewState = null;
            if (restored == null || restored.getSize() == 0) {
                webView.loadUrl(HOME);
            }
        } else {
            webView.loadUrl(HOME);
        }
        webContentLoaded = true;
        requestNotificationPermissionIfNeeded();
    }

    private void installLookupDebounce(WebView view) {
        // Prevent accidental rapid double-taps; this is a small client-side guard,
        // not a replacement for the website's server-side rate limiting.
        String script = "(function(){if(window.__rashxDebounceInstalled)return;" +
            "window.__rashxDebounceInstalled=true;window.__rashxLastCheck=0;" +
            "document.addEventListener('click',function(e){" +
            "var b=e.target&&e.target.closest?e.target.closest('button,input[type=submit]'):null;" +
            "if(!b)return;var label=((b.innerText||b.value||'')+'').trim().toUpperCase();" +
            "if(label.indexOf('CHECK MY USAGE')<0 && label.indexOf('CHECK USAGE')<0)return;var now=Date.now();" +
            "if(now-window.__rashxLastCheck<4000){e.preventDefault();e.stopImmediatePropagation();" +
            "return false;}window.__rashxLastCheck=now;},true);})()";
        view.evaluateJavascript(script, null);
    }

    private void showRateLimitNotice(String retryAt) {
        runOnUiThread(() -> {
            if (isFinishing() || isDestroyed() || rateLimitDialogShowing) return;
            rateLimitDialogShowing = true;
            String message = "The RashX website has temporarily limited requests from this public IP address. " +
                "This is a website-side restriction, not an app crash.\n\n" +
                (retryAt == null || retryAt.trim().isEmpty()
                    ? "Please stop retrying and wait before checking again."
                    : "Website response: " + retryAt.trim() + "\n\nWait until the website's stated time before checking again.") +
                "\n\nRashX will not automatically reload or repeat the lookup.";
            new AlertDialog.Builder(this)
                .setTitle("Usage checks temporarily limited")
                .setMessage(message)
                .setPositiveButton("OK", (dialog, which) -> rateLimitDialogShowing = false)
                .setOnCancelListener(dialog -> rateLimitDialogShowing = false)
                .show();
        });
    }

    private void requestNotificationPermissionIfNeeded() {
        if (notificationPermissionRequested) return;
        notificationPermissionRequested = true;
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            // Cover the dashboard while the Android permission sheet is active.
            skipNextPauseLock = true;
            allowResumeWithoutLock = true;
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 8501);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == 8501) {
            skipNextPauseLock = false;
            if (!privacyLocked) allowResumeWithoutLock = false;
        }
    }

    private void rescheduleAllReminders() {
        JSONArray links = VaultStore.readLinks(this);
        if (links == null) return;
        for (int i = 0; i < links.length(); i++) {
            JSONObject item = links.optJSONObject(i);
            if (item != null) ReminderScheduler.schedule(this, item);
        }
    }

    private TextView toolbarButton(String label, int background, int foreground) {
        TextView button = new TextView(this);
        button.setText(label);
        button.setTextColor(foreground);
        button.setTextSize(10);
        button.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        button.setGravity(Gravity.CENTER);
        button.setPadding(dp(11), dp(10), dp(11), dp(10));
        button.setBackground(roundRect(background, 20));
        return button;
    }

    private void showToolsDialog() {
        LinearLayout panel = dialogPanel();
        panel.addView(dialogHeading("RashX Tools"));
        panel.addView(dialogSubheading("Security, history, backup and app information"));

        addMenuButton(panel, "Security & App Lock", "PIN protection and biometric unlock", () -> showSecurityDialog());
        addMenuButton(panel, "Save Current Usage Result", "Save the usage figures shown on your RashX dashboard", () -> saveCurrentUsage());
        addMenuButton(panel, "Usage History & Analytics", "Review saved snapshots and recent activity", () -> showUsageHistory());
        addMenuButton(panel, "Encrypted Backup", "Export subscriptions, folders, expiry dates and history", () -> startEncryptedBackup());
        addMenuButton(panel, "Restore Backup", "Restore a password-protected RashX backup", () -> startRestore());
        addMenuButton(panel, "About Us", "RashX website and app information", () -> showAboutDialog());

        new AlertDialog.Builder(this, AlertDialog.THEME_DEVICE_DEFAULT_DARK)
            .setView(panel)
            .setPositiveButton("Close", (d, w) -> d.dismiss())
            .show();
    }

    private void addMenuButton(LinearLayout panel, String title, String subtitle, Runnable action) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(14), dp(11), dp(14), dp(10));
        card.setBackground(roundRect(CARD, 14));
        TextView t = new TextView(this);
        t.setText(title);
        t.setTextColor(Color.WHITE);
        t.setTextSize(14);
        t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        TextView s = new TextView(this);
        s.setText(subtitle);
        s.setTextColor(MUTED);
        s.setTextSize(11);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, -2);
        sp.topMargin = dp(3);
        card.addView(t);
        card.addView(s, sp);
        card.setOnClickListener(v -> action.run());
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-1, -2);
        cp.topMargin = dp(8);
        panel.addView(card, cp);
    }

    private LinearLayout dialogPanel() {
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(18), dp(18), dp(18), dp(12));
        panel.setBackground(roundRect(Color.rgb(10, 22, 39), 22));
        return panel;
    }

    private TextView dialogHeading(String value) {
        TextView text = new TextView(this);
        text.setText(value);
        text.setTextColor(Color.WHITE);
        text.setTextSize(20);
        text.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return text;
    }

    private TextView dialogSubheading(String value) {
        TextView text = new TextView(this);
        text.setText(value);
        text.setTextColor(MUTED);
        text.setTextSize(11);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = dp(3);
        text.setLayoutParams(p);
        return text;
    }

    private void showAboutDialog() {
        final String developerEmail = "sahaninduwara28@gmail.com";
        final String facebookPage = "https://www.facebook.com/share/1SQP3DHATm/";

        LinearLayout content = dialogPanel();

        TextView brand = dialogHeading("RASHX USAGE");
        brand.setTextColor(ACCENT);
        content.addView(brand);
        content.addView(dialogSubheading("Usage dashboard for the RashX subscription service."));

        TextView developerHeading = new TextView(this);
        developerHeading.setText("DEVELOPED BY");
        developerHeading.setTextColor(ACCENT);
        developerHeading.setTextSize(11);
        developerHeading.setLetterSpacing(0.12f);
        developerHeading.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        LinearLayout.LayoutParams developerHeadingP = new LinearLayout.LayoutParams(-1, -2);
        developerHeadingP.topMargin = dp(20);
        content.addView(developerHeading, developerHeadingP);

        TextView founder = new TextView(this);
        founder.setText("Sahan Induwara\\nFounder & Developer");
        founder.setTextColor(Color.WHITE);
        founder.setTextSize(16);
        founder.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        LinearLayout.LayoutParams founderP = new LinearLayout.LayoutParams(-1, -2);
        founderP.topMargin = dp(7);
        content.addView(founder, founderP);

        TextView detail = new TextView(this);
        detail.setText("This Android app brings the official RashX Usage website together with saved VLESS / Trojan links, usage history, reminders and app security tools.");
        detail.setTextColor(MUTED);
        detail.setTextSize(13);
        detail.setLineSpacing(dp(3), 1.0f);
        LinearLayout.LayoutParams detailP = new LinearLayout.LayoutParams(-1, -2);
        detailP.topMargin = dp(12);
        content.addView(detail, detailP);

        Button email = actionButton("✉  " + developerEmail, Color.rgb(18, 48, 62), ACCENT);
        LinearLayout.LayoutParams emailP = new LinearLayout.LayoutParams(-1, dp(44));
        emailP.topMargin = dp(16);
        content.addView(email, emailP);
        email.setOnClickListener(v -> {
            try {
                Intent intent = new Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:" + developerEmail));
                intent.putExtra(Intent.EXTRA_SUBJECT, "RashX Usage");
                startActivity(intent);
            } catch (Exception e) {
                toast("No email app is available.");
            }
        });

        Button facebook = actionButton("f   Facebook Page", Color.rgb(18, 48, 62), Color.WHITE);
        LinearLayout.LayoutParams facebookP = new LinearLayout.LayoutParams(-1, dp(44));
        facebookP.topMargin = dp(8);
        content.addView(facebook, facebookP);
        facebook.setOnClickListener(v -> {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(facebookPage)));
            } catch (Exception e) {
                toast("Could not open Facebook.");
            }
        });

        Button website = actionButton("OPEN RASHX USAGE WEBSITE", Color.rgb(18, 48, 62), ACCENT);
        LinearLayout.LayoutParams websiteP = new LinearLayout.LayoutParams(-1, dp(44));
        websiteP.topMargin = dp(8);
        content.addView(website, websiteP);
        website.setOnClickListener(v -> {
            if (webView != null) webView.loadUrl(HOME);
        });

        new AlertDialog.Builder(this, AlertDialog.THEME_DEVICE_DEFAULT_DARK)
            .setTitle("About Us")
            .setView(content)
            .setPositiveButton("Close", (d, w) -> d.dismiss())
            .show();
    }

    private void updateSavedButton() {
        JSONArray links = VaultStore.readLinks(this);
        int count = links == null ? 0 : links.length();
        savedButton.setText(String.format(Locale.US, "SAVED %d", count));
    }

    private void showSavedLinksDialog() {
        JSONArray data = VaultStore.readLinks(this);
        if (data == null) {
            toast("Saved links could not be unlocked. No data was changed.");
            return;
        }
        ensureLinkIds(data);

        Dialog dialog = new Dialog(this);
        LinearLayout panel = dialogPanel();
        panel.addView(dialogHeading("Saved VPN Links"));
        panel.addView(dialogSubheading("Encrypted locally on this phone"));

        EditText search = new EditText(this);
        search.setSingleLine(true);
        search.setTextColor(Color.WHITE);
        search.setHintTextColor(MUTED);
        search.setHint("Search name, server or folder");
        search.setBackgroundTintList(android.content.res.ColorStateList.valueOf(ACCENT));
        LinearLayout.LayoutParams searchParams = new LinearLayout.LayoutParams(-1, dp(48));
        searchParams.topMargin = dp(10);
        panel.addView(search, searchParams);

        Spinner folderFilter = new Spinner(this);
        LinearLayout.LayoutParams filterParams = new LinearLayout.LayoutParams(-1, dp(44));
        filterParams.topMargin = dp(3);
        panel.addView(folderFilter, filterParams);

        ScrollView scroll = new ScrollView(this);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(list);
        LinearLayout.LayoutParams scrollParams = new LinearLayout.LayoutParams(-1, 0, 1);
        scrollParams.topMargin = dp(6);
        panel.addView(scroll, scrollParams);

        Runnable refresh = () -> renderSavedList(list, search.getText().toString(), String.valueOf(folderFilter.getSelectedItem()), dialog);
        Set<String> folderSet = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        folderSet.add("General");
        for (int i = 0; i < data.length(); i++) {
            JSONObject item = data.optJSONObject(i);
            if (item != null) folderSet.add(item.optString("folder", "General"));
        }
        ArrayList<String> filters = new ArrayList<>();
        filters.add("All folders");
        filters.add("★ Favorites");
        filters.addAll(folderSet);
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, filters);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        folderFilter.setAdapter(adapter);
        folderFilter.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(android.widget.AdapterView<?> p, View v, int position, long id) { refresh.run(); }
            @Override public void onNothingSelected(android.widget.AdapterView<?> p) {}
        });
        search.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int c, int a) {}
            @Override public void onTextChanged(CharSequence s, int st, int before, int count) { refresh.run(); }
            @Override public void afterTextChanged(android.text.Editable e) {}
        });

        LinearLayout actions = new LinearLayout(this);
        actions.setGravity(Gravity.CENTER);
        Button scan = actionButton("SCAN QR", Color.rgb(18, 48, 62), ACCENT);
        Button add = actionButton("+ ADD LINK", ACCENT, Color.rgb(4, 25, 34));
        LinearLayout.LayoutParams actionP = new LinearLayout.LayoutParams(0, dp(46), 1);
        actionP.rightMargin = dp(6);
        actions.addView(scan, actionP);
        actions.addView(add, new LinearLayout.LayoutParams(0, dp(46), 1));
        LinearLayout.LayoutParams actionsP = new LinearLayout.LayoutParams(-1, -2);
        actionsP.topMargin = dp(10);
        panel.addView(actions, actionsP);

        scan.setOnClickListener(v -> {
            dialog.dismiss();
            launchQrScanner();
        });
        add.setOnClickListener(v -> {
            dialog.dismiss();
            showAddLinkDialog("", "");
        });

        Button close = actionButton("CLOSE", Color.rgb(27, 43, 63), Color.WHITE);
        LinearLayout.LayoutParams closeP = new LinearLayout.LayoutParams(-1, dp(42));
        closeP.topMargin = dp(8);
        panel.addView(close, closeP);
        close.setOnClickListener(v -> dialog.dismiss());

        dialog.setContentView(panel);
        dialog.show();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
            dialog.getWindow().setLayout(getResources().getDisplayMetrics().widthPixels - dp(24), dp(660));
        }
        refresh.run();
    }

    private void renderSavedList(LinearLayout list, String query, String filter, Dialog parent) {
        JSONArray links = VaultStore.readLinks(this);
        if (links == null) return;
        ensureLinkIds(links);
        list.removeAllViews();

        String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        ArrayList<JSONObject> matching = new ArrayList<>();
        for (int i = 0; i < links.length(); i++) {
            JSONObject item = links.optJSONObject(i);
            if (item == null) continue;
            String name = item.optString("name", "");
            String folder = item.optString("folder", "General");
            String host = hostFromLink(item.optString("link", ""));
            boolean favorite = item.optBoolean("favorite", false);
            if ("★ Favorites".equals(filter) && !favorite) continue;
            if (!"All folders".equals(filter) && !"★ Favorites".equals(filter) && !folder.equals(filter)) continue;
            String haystack = (name + " " + folder + " " + host).toLowerCase(Locale.ROOT);
            if (!q.isEmpty() && !haystack.contains(q)) continue;
            matching.add(item);
        }
        Collections.sort(matching, (a, b) -> Boolean.compare(b.optBoolean("favorite", false), a.optBoolean("favorite", false)));

        if (matching.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("No VPN links found. Add or scan a VLESS / Trojan link to get started.");
            empty.setTextColor(MUTED);
            empty.setTextSize(13);
            empty.setPadding(dp(8), dp(20), dp(8), dp(20));
            list.addView(empty);
            return;
        }

        for (JSONObject item : matching) {
            String id = ensureLinkId(item);
            String name = item.optString("name", "Subscription");
            String link = item.optString("link", "");
            String folder = item.optString("folder", "General");
            boolean favorite = item.optBoolean("favorite", false);
            long expiry = item.optLong("expiryAt", 0L);

            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(dp(12), dp(11), dp(12), dp(10));
            card.setBackground(roundRect(CARD, 14));

            TextView nameView = new TextView(this);
            nameView.setText((favorite ? "★  " : "") + name);
            nameView.setTextColor(Color.WHITE);
            nameView.setTextSize(15);
            nameView.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
            card.addView(nameView);

            TextView details = new TextView(this);
            String expiryText = expiry > 0 ? "  •  Expires " + formatDate(expiry) : "";
            details.setText(folder + "  •  " + uriScheme(link).toUpperCase(Locale.ROOT) + " • " + hostFromLink(link) + expiryText);
            details.setTextColor(MUTED);
            details.setTextSize(10);
            LinearLayout.LayoutParams detailP = new LinearLayout.LayoutParams(-1, -2);
            detailP.topMargin = dp(4);
            card.addView(details, detailP);

            TextView masked = new TextView(this);
            masked.setText(maskLink(link));
            masked.setTextColor(Color.rgb(91, 123, 154));
            masked.setTextSize(10);
            LinearLayout.LayoutParams maskP = new LinearLayout.LayoutParams(-1, -2);
            maskP.topMargin = dp(4);
            card.addView(masked, maskP);

            LinearLayout row1 = new LinearLayout(this);
            row1.setGravity(Gravity.CENTER_VERTICAL);
            Button fav = actionButton(favorite ? "★ FAV" : "☆ FAV", Color.rgb(36, 44, 60), favorite ? ACCENT : Color.WHITE);
            Button folderButton = actionButton("FOLDER", Color.rgb(27, 43, 63), Color.WHITE);
            Button expiryButton = actionButton("EXPIRY", Color.rgb(27, 43, 63), Color.WHITE);
            Button health = actionButton("HEALTH", Color.rgb(18, 48, 62), ACCENT);
            addWeighted(row1, fav);
            addWeighted(row1, folderButton);
            addWeighted(row1, expiryButton);
            addWeighted(row1, health);
            LinearLayout.LayoutParams rowP = new LinearLayout.LayoutParams(-1, dp(40));
            rowP.topMargin = dp(8);
            card.addView(row1, rowP);

            LinearLayout row2 = new LinearLayout(this);
            Button use = actionButton("USE LINK", ACCENT, Color.rgb(4, 25, 34));
            Button delete = actionButton("DELETE", Color.rgb(48, 36, 48), Color.rgb(255, 172, 181));
            addWeighted(row2, use);
            addWeighted(row2, delete);
            LinearLayout.LayoutParams row2P = new LinearLayout.LayoutParams(-1, dp(40));
            row2P.topMargin = dp(6);
            card.addView(row2, row2P);

            fav.setOnClickListener(v -> updateLink(id, obj -> {
                obj.put("favorite", !obj.optBoolean("favorite", false));
                return obj;
            }, parent));
            folderButton.setOnClickListener(v -> changeFolder(id, folder, parent));
            expiryButton.setOnClickListener(v -> chooseExpiry(id, name, expiry, parent));
            health.setOnClickListener(v -> runServerHealth(name, link));
            use.setOnClickListener(v -> useSavedLink(link, parent));
            delete.setOnClickListener(v -> deleteLink(id, name, parent));

            LinearLayout.LayoutParams cardP = new LinearLayout.LayoutParams(-1, -2);
            cardP.bottomMargin = dp(9);
            list.addView(card, cardP);
        }
    }

    private interface LinkUpdater { JSONObject update(JSONObject item) throws Exception; }

    private void addWeighted(LinearLayout row, Button button) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -1, 1);
        p.leftMargin = dp(2);
        p.rightMargin = dp(2);
        row.addView(button, p);
    }

    private void ensureLinkIds(JSONArray links) {
        boolean changed = false;
        for (int i = 0; i < links.length(); i++) {
            JSONObject item = links.optJSONObject(i);
            if (item == null) continue;
            if (item.optString("id", "").isEmpty()) {
                try {
                    item.put("id", UUID.randomUUID().toString());
                    if (!item.has("folder") || item.optString("folder").trim().isEmpty()) item.put("folder", "General");
                    if (!item.has("favorite")) item.put("favorite", false);
                    changed = true;
                } catch (Exception ignored) {}
            }
        }
        if (changed && !VaultStore.writeLinks(this, links)) {
            toast("Could not migrate older saved links. Existing data remains unchanged.");
        }
    }

    private String ensureLinkId(JSONObject item) {
        String id = item.optString("id", "");
        if (id.isEmpty()) {
            id = UUID.randomUUID().toString();
            try { item.put("id", id); } catch (Exception ignored) {}
        }
        return id;
    }

    private void updateLink(String id, LinkUpdater updater, Dialog parent) {
        JSONArray links = VaultStore.readLinks(this);
        if (links == null) return;
        for (int i = 0; i < links.length(); i++) {
            JSONObject item = links.optJSONObject(i);
            if (item != null && id.equals(ensureLinkId(item))) {
                try { links.put(i, updater.update(item)); } catch (Exception e) { toast("Could not update link."); return; }
                break;
            }
        }
        if (saveLinksArray(links)) {
            parent.dismiss();
            showSavedLinksDialog();
        }
    }

    private void changeFolder(String id, String oldFolder, Dialog parent) {
        EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setText(oldFolder);
        input.setTextColor(Color.WHITE);
        input.setHintTextColor(MUTED);
        new AlertDialog.Builder(this, AlertDialog.THEME_DEVICE_DEFAULT_DARK)
            .setTitle("Move to folder")
            .setMessage("Enter a folder name. New folder names are created automatically.")
            .setView(input)
            .setNegativeButton("Cancel", (d, w) -> d.dismiss())
            .setPositiveButton("Save", (d, w) -> {
                String folder = input.getText().toString().trim();
                if (folder.isEmpty()) folder = "General";
                final String value = folder;
                updateLink(id, item -> { item.put("folder", value); return item; }, parent);
            })
            .show();
    }

    private void chooseExpiry(String id, String name, long currentExpiry, Dialog parent) {
        Calendar base = Calendar.getInstance();
        if (currentExpiry > 0) base.setTimeInMillis(currentExpiry);
        DatePickerDialog picker = new DatePickerDialog(this, (view, year, month, day) -> {
            Calendar date = Calendar.getInstance();
            date.set(year, month, day, 9, 0, 0);
            date.set(Calendar.MILLISECOND, 0);
            long expiry = date.getTimeInMillis();
            updateLink(id, item -> { item.put("expiryAt", expiry); return item; }, parent);
            JSONObject updated = findLink(id);
            if (updated != null) ReminderScheduler.schedule(this, updated);
            Toast.makeText(this, "Expiry reminder saved for " + formatDate(expiry), Toast.LENGTH_LONG).show();
        }, base.get(Calendar.YEAR), base.get(Calendar.MONTH), base.get(Calendar.DAY_OF_MONTH));
        picker.setTitle("Choose subscription expiry date");
        picker.setButton(DatePickerDialog.BUTTON_NEUTRAL, "Clear expiry", (d, w) -> {
            updateLink(id, item -> { item.remove("expiryAt"); return item; }, parent);
            JSONObject updated = findLink(id);
            if (updated != null) ReminderScheduler.cancel(this, updated);
        });
        picker.show();
    }

    private JSONObject findLink(String id) {
        JSONArray links = VaultStore.readLinks(this);
        if (links == null) return null;
        for (int i = 0; i < links.length(); i++) {
            JSONObject item = links.optJSONObject(i);
            if (item != null && id.equals(item.optString("id", ""))) return item;
        }
        return null;
    }

    private void deleteLink(String id, String name, Dialog parent) {
        new AlertDialog.Builder(this, AlertDialog.THEME_DEVICE_DEFAULT_DARK)
            .setTitle("Delete saved link?")
            .setMessage("Remove '" + name + "' from this phone?")
            .setNegativeButton("Cancel", (d, w) -> d.dismiss())
            .setPositiveButton("Delete", (d, w) -> {
                JSONArray links = VaultStore.readLinks(this);
                if (links == null) return;
                JSONArray updated = new JSONArray();
                JSONObject deleted = null;
                for (int i = 0; i < links.length(); i++) {
                    JSONObject item = links.optJSONObject(i);
                    if (item != null && id.equals(ensureLinkId(item))) deleted = item;
                    else updated.put(item);
                }
                if (deleted != null) ReminderScheduler.cancel(this, deleted);
                if (saveLinksArray(updated)) {
                    parent.dismiss();
                    updateSavedButton();
                    showSavedLinksDialog();
                }
            })
            .show();
    }

    private boolean saveLinksArray(JSONArray links) {
        boolean success = VaultStore.writeLinks(this, links);
        if (success) updateSavedButton();
        else toast("Could not securely save links.");
        return success;
    }

    private void showAddLinkDialog(String prefill, String suggestedName) {
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(18), dp(6), dp(18), dp(4));

        form.addView(formLabel("Link name"));
        EditText nameInput = themedInput("e.g. Singapore Server");
        if (suggestedName != null) nameInput.setText(suggestedName);
        form.addView(nameInput, new LinearLayout.LayoutParams(-1, dp(48)));

        TextView linkLabel = formLabel("VLESS / Trojan link");
        LinearLayout.LayoutParams labelP = new LinearLayout.LayoutParams(-1, -2);
        labelP.topMargin = dp(8);
        form.addView(linkLabel, labelP);
        EditText linkInput = themedInput("Paste full vless:// or trojan:// link");
        linkInput.setSingleLine(true);
        if (prefill != null) linkInput.setText(prefill);
        form.addView(linkInput, new LinearLayout.LayoutParams(-1, dp(52)));

        TextView folderLabel = formLabel("Folder");
        LinearLayout.LayoutParams folderP = new LinearLayout.LayoutParams(-1, -2);
        folderP.topMargin = dp(8);
        form.addView(folderLabel, folderP);
        EditText folderInput = themedInput("General");
        folderInput.setText("General");
        form.addView(folderInput, new LinearLayout.LayoutParams(-1, dp(45)));

        final long[] expiryAt = new long[]{0L};
        Button expiry = actionButton("SET EXPIRY REMINDER (OPTIONAL)", Color.rgb(27, 43, 63), Color.WHITE);
        LinearLayout.LayoutParams expiryP = new LinearLayout.LayoutParams(-1, dp(42));
        expiryP.topMargin = dp(8);
        form.addView(expiry, expiryP);
        expiry.setOnClickListener(v -> {
            Calendar now = Calendar.getInstance();
            DatePickerDialog dpicker = new DatePickerDialog(this, (view, year, month, day) -> {
                Calendar date = Calendar.getInstance();
                date.set(year, month, day, 9, 0, 0);
                date.set(Calendar.MILLISECOND, 0);
                expiryAt[0] = date.getTimeInMillis();
                expiry.setText("EXPIRY: " + formatDate(expiryAt[0]));
            }, now.get(Calendar.YEAR), now.get(Calendar.MONTH), now.get(Calendar.DAY_OF_MONTH));
            dpicker.show();
        });

        AlertDialog alert = new AlertDialog.Builder(this, AlertDialog.THEME_DEVICE_DEFAULT_DARK)
            .setTitle("Add VLESS / Trojan Link")
            .setView(form)
            .setNegativeButton("Cancel", (d, w) -> d.dismiss())
            .setPositiveButton("Save securely", null)
            .create();

        alert.setOnShowListener(ignored -> alert.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String name = nameInput.getText().toString().trim();
            String link = linkInput.getText().toString().trim();
            String folder = folderInput.getText().toString().trim();
            if (name.isEmpty()) { nameInput.setError("Enter a name"); return; }
            if (!isVpnConfigLink(link)) { linkInput.setError("Enter a valid vless:// or trojan:// link with server and credentials."); return; }
            if (link.length() > 4096) { linkInput.setError("Link is too long"); return; }

            JSONArray links = VaultStore.readLinks(this);
            if (links == null) { toast("Saved links could not be unlocked."); return; }
            if (links.length() >= 50) { toast("Maximum 50 links reached."); return; }

            JSONObject item = new JSONObject();
            try {
                item.put("id", UUID.randomUUID().toString());
                item.put("name", name);
                item.put("link", link);
                item.put("folder", folder.isEmpty() ? "General" : folder);
                item.put("favorite", false);
                item.put("createdAt", System.currentTimeMillis());
                if (expiryAt[0] > 0) item.put("expiryAt", expiryAt[0]);
                links.put(item);
            } catch (Exception e) { toast("Could not prepare the link."); return; }

            if (saveLinksArray(links)) {
                alert.dismiss();
                if (expiryAt[0] > 0) ReminderScheduler.schedule(this, item);
                toast("VPN link saved securely on this phone.");
                showSavedLinksDialog();
            }
        }));
        alert.show();
    }

    private void launchQrScanner() {
        try {
            skipNextPauseLock = true;
            allowResumeWithoutLock = true;
            ScanOptions options = new ScanOptions();
            options.setDesiredBarcodeFormats(ScanOptions.QR_CODE);
            options.setPrompt("Scan a VLESS / Trojan QR code");
            options.setBeepEnabled(false);
            options.setOrientationLocked(false);
            qrScanner.launch(options);
        } catch (Exception e) {
            skipNextPauseLock = false;
            toast("QR scanner could not be opened.");
        }
    }

    private void useSavedLink(String link, Dialog dialog) {
        dialog.dismiss();
        if (webView == null) {
            copyToClipboard(link);
            toast("RashX page is unavailable. VPN link copied to clipboard.");
            return;
        }

        String quoted = JSONObject.quote(link);
        String script =
            "(function(){" +
            "try{" +
            "var fields=Array.from(document.querySelectorAll('input:not([type=hidden]),textarea'));" +
            "function visible(e){return !!(e.offsetWidth||e.offsetHeight||e.getClientRects().length);}" +
            "function score(e){" +
            "var p=(e.placeholder||'').toLowerCase(),n=(e.name||'').toLowerCase()," +
            "a=(e.getAttribute('aria-label')||'').toLowerCase(),i=(e.id||'').toLowerCase();" +
            "var label='';if(e.labels){Array.from(e.labels).forEach(function(l){label+=' '+(l.innerText||'');});}" +
            "var text=(p+' '+n+' '+a+' '+i+' '+label).toLowerCase();" +
            "if(text.indexOf('subscription')>=0)return 100;" +
            "if(text.indexOf('vless')>=0||text.indexOf('trojan')>=0)return 90;" +
            "if(text.indexOf('vpn link')>=0)return 80;" +
            "if((e.type||'').toLowerCase()==='url'&&visible(e))return 20;" +
            "return 0;}" +
            "fields=fields.filter(function(e){return visible(e)&&!e.disabled&&score(e)>0;});" +
            "fields.sort(function(a,b){return score(b)-score(a);});" +
            "var e=fields.length?fields[0]:null;if(!e)return false;" +
            "e.focus();" +
            "var proto=(e.tagName==='TEXTAREA'?HTMLTextAreaElement.prototype:HTMLInputElement.prototype);" +
            "var setter=Object.getOwnPropertyDescriptor(proto,'value');" +
            "if(setter&&setter.set)setter.set.call(e," + quoted + ");else e.value=" + quoted + ";" +
            "e.dispatchEvent(new Event('input',{bubbles:true}));" +
            "e.dispatchEvent(new Event('change',{bubbles:true}));" +
            "return true;" +
            "}catch(err){return false;}" +
            "})()";

        webView.evaluateJavascript(script, result -> {
            if ("true".equals(result)) {
                toast("VPN link inserted into RashX. Review it and tap Check Usage.");
            } else {
                copyToClipboard(link);
                toast("Subscription field was not found. VPN link copied; paste it into RashX.");
            }
        });
    }

    private void runServerHealth(String name, String link) {
        toast("Checking server reachability and TLS…");
        new Thread(() -> {
            String result;
            long started = System.currentTimeMillis();
            try {
                java.net.URI uri = new java.net.URI(link);
                String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
                String host = uri.getHost();
                int port = uri.getPort();
                String query = uri.getRawQuery() == null ? "" : uri.getRawQuery().toLowerCase(Locale.ROOT);
                boolean reality = query.contains("security=reality");
                if (host == null || host.isEmpty()) throw new IllegalArgumentException("Could not read the server hostname.");
                if (port < 1) port = 443;
                boolean tls = !reality && ("trojan".equals(scheme) || query.contains("security=tls")
                    || query.contains("security=xtls") || port == 443);

                InetAddress[] addresses = InetAddress.getAllByName(host);
                if (addresses.length == 0) throw new IllegalStateException("DNS returned no addresses.");
                String ip = addresses[0].getHostAddress();
                Socket socket = new Socket();
                socket.connect(new InetSocketAddress(addresses[0], port), 6500);
                long tcpMs = System.currentTimeMillis() - started;
                String tlsStatus = reality ? "Skipped (REALITY uses a protocol-specific handshake)" : "Not requested";
                if (tls) {
                    SSLSocket ssl = (SSLSocket) ((SSLSocketFactory) SSLSocketFactory.getDefault())
                        .createSocket(socket, host, port, true);
                    ssl.setSoTimeout(6500);
                    ssl.startHandshake();
                    tlsStatus = "Passed (" + ssl.getSession().getProtocol() + ")";
                    ssl.close();
                } else {
                    socket.close();
                }
                result = "Server: " + host + ":" + port +
                    "\nDNS: Resolved (" + ip + ")" +
                    "\nTCP: Reachable (" + tcpMs + " ms)" +
                    "\nTLS: " + tlsStatus +
                    "\n\nThis checks DNS, TCP and (where applicable) TLS reachability only. It does not prove the VPN configuration is valid or a VPN tunnel is connected.";
            } catch (Exception e) {
                result = "Health check failed\n" + e.getClass().getSimpleName() + ": " +
                    (e.getMessage() == null ? "Connection could not be completed." : e.getMessage()) +
                    "\n\nA failed check can be caused by server policy, a blocked port, network restrictions, DNS or an incorrect server configuration.";
            }
            final String message = result;
            runOnUiThread(() -> new AlertDialog.Builder(this, AlertDialog.THEME_DEVICE_DEFAULT_DARK)
                .setTitle("Server Health • " + name)
                .setMessage(message)
                .setPositiveButton("Done", (d, w) -> d.dismiss())
                .show());
        }).start();
    }

    private void saveCurrentUsage() {
        if (webView == null) return;
        String script = "JSON.stringify((function(){var e=Array.from(document.querySelectorAll('input,textarea')).find(function(x){var p=(x.placeholder||'').toLowerCase(),n=(x.name||'').toLowerCase();return p.indexOf('subscription')>=0||n.indexOf('subscription')>=0;});var raw=e?(e.value||''):'';var server='Unknown';try{server=(new URL(raw)).hostname||'Unknown';}catch(ignore){}return {title:document.title,text:document.body?document.body.innerText:'',server:server};})())";
        webView.evaluateJavascript(script, value -> {
            try {
                String decoded = new JSONArray("[" + value + "]").getString(0);
                JSONObject page = new JSONObject(decoded);
                String text = page.optString("text", "").replace("\r", "").trim();
                if (text.length() > 7000) text = text.substring(0, 7000);
                if (!containsTrafficFigures(text)) {
                    toast("No usage figures detected. Sign in and run Check Usage first, then save the result.");
                    return;
                }
                JSONArray history = VaultStore.readHistory(this);
                if (history == null) { toast("Usage history could not be unlocked."); return; }
                JSONObject record = new JSONObject();
                record.put("id", UUID.randomUUID().toString());
                record.put("savedAt", System.currentTimeMillis());
                record.put("pageTitle", page.optString("title", "RashX Usage"));
                record.put("summary", extractTrafficLines(text));
                record.put("server", page.optString("server", "Unknown"));
                history.put(record);
                while (history.length() > 200) history.remove(0);
                if (VaultStore.writeHistory(this, history)) {
                    toast("Usage snapshot saved securely on this phone.");
                } else toast("Could not save usage history.");
            } catch (Exception e) {
                toast("Could not read the usage result from the page.");
            }
        });
    }

    private boolean containsTrafficFigures(String text) {
        return Pattern.compile("(?i)\\b\\d+(?:[.,]\\d+)?\\s*(?:KB|MB|GB|TB)\\b").matcher(text).find();
    }

    private String extractTrafficLines(String text) {
        StringBuilder result = new StringBuilder();
        String[] lines = text.split("\\n");
        Pattern p = Pattern.compile("(?i)(upload|download|used|usage|remaining|traffic|total|expire|expiry|limit).{0,100}\\b\\d+(?:[.,]\\d+)?\\s*(?:KB|MB|GB|TB)\\b|\\b\\d+(?:[.,]\\d+)?\\s*(?:KB|MB|GB|TB)\\s*(?:LEFT|REMAINING)\\b");
        for (String line : lines) {
            String trimmed = line.trim();
            if (!trimmed.isEmpty() && p.matcher(trimmed).find()) {
                if (result.length() > 0) result.append("\\n");
                result.append(trimmed);
                if (result.length() > 1800) break;
            }
        }
        if (result.length() == 0) return text.length() > 1800 ? text.substring(0, 1800) : text;
        return result.toString();
    }

    private void showUsageHistory() {
        JSONArray history = VaultStore.readHistory(this);
        if (history == null) { toast("Usage history could not be unlocked."); return; }

        LinearLayout panel = dialogPanel();
        panel.addView(dialogHeading("Usage History & Analytics"));
        int count = history.length();
        TextView summary = new TextView(this);
        summary.setText("Saved usage checks: " + count + "   •   Stored only on this device");
        summary.setTextColor(ACCENT);
        summary.setTextSize(12);
        LinearLayout.LayoutParams sm = new LinearLayout.LayoutParams(-1, -2);
        sm.topMargin = dp(8);
        sm.bottomMargin = dp(10);
        panel.addView(summary, sm);

        addHistoryBars(panel, history);

        ScrollView scroll = new ScrollView(this);
        LinearLayout entries = new LinearLayout(this);
        entries.setOrientation(LinearLayout.VERTICAL);
        for (int i = history.length() - 1; i >= 0; i--) {
            JSONObject record = history.optJSONObject(i);
            if (record == null) continue;
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(dp(12), dp(10), dp(12), dp(10));
            card.setBackground(roundRect(CARD, 13));
            TextView date = new TextView(this);
            date.setText(formatDateTime(record.optLong("savedAt", 0)));
            date.setTextColor(Color.WHITE);
            date.setTextSize(12);
            date.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
            TextView details = new TextView(this);
            details.setText(record.optString("summary", "No summary"));
            details.setTextColor(MUTED);
            details.setTextSize(11);
            details.setPadding(0, dp(5), 0, 0);
            card.addView(date);
            card.addView(details);
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-1, -2);
            cp.bottomMargin = dp(8);
            entries.addView(card, cp);
        }
        scroll.addView(entries);
        panel.addView(scroll, new LinearLayout.LayoutParams(-1, dp(300)));

        Button close = actionButton("CLOSE", Color.rgb(27, 43, 63), Color.WHITE);
        LinearLayout.LayoutParams closeP = new LinearLayout.LayoutParams(-1, dp(42));
        closeP.topMargin = dp(10);
        panel.addView(close, closeP);
        AlertDialog dialog = new AlertDialog.Builder(this, AlertDialog.THEME_DEVICE_DEFAULT_DARK)
            .setView(panel).create();
        close.setOnClickListener(v -> dialog.dismiss());
        dialog.show();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
            dialog.getWindow().setLayout(getResources().getDisplayMetrics().widthPixels - dp(28), dp(620));
        }
    }

    private void addHistoryBars(LinearLayout panel, JSONArray history) {
        TextView title = formLabel("CHECKS SAVED IN THE LAST 7 DAYS");
        panel.addView(title);
        Calendar today = Calendar.getInstance();
        today.set(Calendar.HOUR_OF_DAY, 0);
        today.set(Calendar.MINUTE, 0);
        today.set(Calendar.SECOND, 0);
        today.set(Calendar.MILLISECOND, 0);
        long start = today.getTimeInMillis() - 6L * 24L * 60L * 60L * 1000L;
        int[] counts = new int[7];
        int max = 1;
        for (int i = 0; i < history.length(); i++) {
            JSONObject item = history.optJSONObject(i);
            if (item == null) continue;
            long time = item.optLong("savedAt", 0L);
            int day = (int) ((time - start) / (24L * 60L * 60L * 1000L));
            if (day >= 0 && day < 7) counts[day]++;
        }
        for (int c : counts) max = Math.max(max, c);
        LinearLayout bars = new LinearLayout(this);
        bars.setGravity(Gravity.BOTTOM);
        bars.setPadding(0, dp(8), 0, dp(8));
        for (int i = 0; i < 7; i++) {
            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setGravity(Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
            TextView num = new TextView(this);
            num.setText(String.valueOf(counts[i]));
            num.setTextColor(MUTED);
            num.setTextSize(9);
            col.addView(num);
            View bar = new View(this);
            bar.setBackground(roundRect(ACCENT, 5));
            LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(dp(18), dp(12 + (counts[i] * 42 / max)));
            bp.topMargin = dp(3);
            col.addView(bar, bp);
            TextView day = new TextView(this);
            Calendar d = (Calendar) today.clone();
            d.add(Calendar.DAY_OF_YEAR, i - 6);
            day.setText(new SimpleDateFormat("EE", Locale.getDefault()).format(d.getTime()));
            day.setTextColor(MUTED);
            day.setTextSize(8);
            LinearLayout.LayoutParams dp = new LinearLayout.LayoutParams(-2, -2);
            dp.topMargin = dp(3);
            col.addView(day, dp);
            bars.addView(col, new LinearLayout.LayoutParams(0, dp(82), 1));
        }
        LinearLayout.LayoutParams barsP = new LinearLayout.LayoutParams(-1, dp(88));
        barsP.bottomMargin = dp(6);
        panel.addView(bars, barsP);
        TextView note = new TextView(this);
        note.setText("Analytics counts saved snapshots, not live VPN traffic. Traffic figures are shown exactly as reported by the website.");
        note.setTextColor(MUTED);
        note.setTextSize(9);
        LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(-1, -2);
        np.bottomMargin = dp(10);
        panel.addView(note, np);
    }

    private void startEncryptedBackup() {
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(12), dp(5), dp(12), 0);
        EditText pass = themedInput("Backup password (10+ characters)");
        pass.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        EditText confirm = themedInput("Confirm password");
        confirm.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        form.addView(pass, new LinearLayout.LayoutParams(-1, dp(48)));
        form.addView(confirm, new LinearLayout.LayoutParams(-1, dp(48)));
        AlertDialog dialog = new AlertDialog.Builder(this, AlertDialog.THEME_DEVICE_DEFAULT_DARK)
            .setTitle("Create Encrypted Backup")
            .setMessage("Your saved subscriptions and usage history will be encrypted before export. Remember this password; it cannot be recovered.")
            .setView(form)
            .setNegativeButton("Cancel", (d, w) -> d.dismiss())
            .setPositiveButton("Choose file", null)
            .create();
        dialog.setOnShowListener(v -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(x -> {
            String p = pass.getText().toString();
            if (p.length() < 10) { pass.setError("Use at least 10 characters"); return; }
            if (!p.equals(confirm.getText().toString())) { confirm.setError("Passwords do not match"); return; }
            pendingBackupPassword = p;
            dialog.dismiss();
            Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("application/octet-stream");
            intent.putExtra(Intent.EXTRA_TITLE, "RashX-Usage-Backup-" + new SimpleDateFormat("yyyyMMdd", Locale.US).format(new Date()) + ".rashxbackup");
            try {
                skipNextPauseLock = true;
                allowResumeWithoutLock = true;
                startActivityForResult(intent, REQUEST_BACKUP_CREATE);
            } catch (Exception e) {
                skipNextPauseLock = false;
                pendingBackupPassword = null;
                toast("File picker could not be opened.");
            }
        }));
        dialog.show();
    }

    private void startRestore() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        try {
            skipNextPauseLock = true;
            allowResumeWithoutLock = true;
            startActivityForResult(intent, REQUEST_BACKUP_RESTORE);
        } catch (Exception e) {
            skipNextPauseLock = false;
            toast("File picker could not be opened.");
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        skipNextPauseLock = false;
        if (requestCode == FILE_CHOOSER_REQUEST && filePathCallback != null) {
            Uri[] results = null;
            if (resultCode == Activity.RESULT_OK && data != null) {
                if (data.getClipData() != null) {
                    int count = data.getClipData().getItemCount();
                    results = new Uri[count];
                    for (int i = 0; i < count; i++) results[i] = data.getClipData().getItemAt(i).getUri();
                } else if (data.getData() != null) {
                    results = new Uri[]{data.getData()};
                }
            }
            filePathCallback.onReceiveValue(results);
            filePathCallback = null;
            return;
        }
        if (resultCode != Activity.RESULT_OK || data == null || data.getData() == null) {
            if (requestCode == REQUEST_BACKUP_CREATE) pendingBackupPassword = null;
            return;
        }
        Uri uri = data.getData();
        if (requestCode == REQUEST_BACKUP_CREATE) exportBackup(uri);
        else if (requestCode == REQUEST_BACKUP_RESTORE) promptRestorePassword(uri);
    }

    private void exportBackup(Uri uri) {
        String password = pendingBackupPassword;
        pendingBackupPassword = null;
        if (password == null) return;
        try {
            JSONArray links = VaultStore.readLinks(this);
            JSONArray history = VaultStore.readHistory(this);
            if (links == null || history == null) throw new IllegalStateException("Could not unlock local data.");
            JSONObject payload = new JSONObject();
            payload.put("schema", "rashx-usage-backup/v1");
            payload.put("createdAt", System.currentTimeMillis());
            payload.put("links", links);
            payload.put("history", history);
            byte[] encrypted = EncryptedBackup.encrypt(payload.toString(), password.toCharArray());
            try (OutputStream output = getContentResolver().openOutputStream(uri)) {
                if (output == null) throw new IllegalStateException("Could not open the selected file.");
                output.write(encrypted);
                output.flush();
            }
            toast("Encrypted backup exported successfully.");
        } catch (Exception e) {
            toast("Backup failed: " + e.getMessage());
        }
    }

    private void promptRestorePassword(Uri uri) {
        EditText input = themedInput("Backup password");
        input.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        new AlertDialog.Builder(this, AlertDialog.THEME_DEVICE_DEFAULT_DARK)
            .setTitle("Restore Encrypted Backup")
            .setMessage("Restoring replaces the current saved links and history on this phone.")
            .setView(input)
            .setNegativeButton("Cancel", (d, w) -> d.dismiss())
            .setPositiveButton("Decrypt & Restore", (d, w) -> decryptAndRestore(uri, input.getText().toString()))
            .show();
    }

    private void decryptAndRestore(Uri uri, String password) {
        try {
            byte[] file = readLimited(uri, 5 * 1024 * 1024);
            String json = EncryptedBackup.decrypt(file, password.toCharArray());
            JSONObject payload = new JSONObject(json);
            if (!"rashx-usage-backup/v1".equals(payload.optString("schema"))) {
                throw new IllegalArgumentException("This is not a supported RashX backup.");
            }
            JSONArray links = payload.optJSONArray("links");
            JSONArray history = payload.optJSONArray("history");
            if (links == null || history == null) throw new IllegalArgumentException("Backup is missing data sections.");

            new AlertDialog.Builder(this, AlertDialog.THEME_DEVICE_DEFAULT_DARK)
                .setTitle("Confirm Restore")
                .setMessage("Restore " + links.length() + " saved links and " + history.length() + " usage snapshots? Current data will be replaced.")
                .setNegativeButton("Cancel", (d, w) -> d.dismiss())
                .setPositiveButton("Restore", (d, w) -> {
                    JSONArray previous = VaultStore.readLinks(this);
                    if (previous != null) {
                        for (int i = 0; i < previous.length(); i++) {
                            JSONObject oldItem = previous.optJSONObject(i);
                            if (oldItem != null) ReminderScheduler.cancel(this, oldItem);
                        }
                    }
                    if (VaultStore.writeLinks(this, links) && VaultStore.writeHistory(this, history)) {
                        for (int i = 0; i < links.length(); i++) {
                            JSONObject item = links.optJSONObject(i);
                            if (item != null) ReminderScheduler.schedule(this, item);
                        }
                        updateSavedButton();
                        toast("Backup restored successfully.");
                    } else toast("Restore failed. Check storage and try again.");
                })
                .show();
        } catch (Exception e) {
            toast("Restore failed: wrong password or damaged backup.");
        }
    }

    private byte[] readLimited(Uri uri, int maxBytes) throws Exception {
        try (InputStream input = getContentResolver().openInputStream(uri);
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            if (input == null) throw new IllegalStateException("Could not open backup file.");
            byte[] buffer = new byte[8192];
            int total = 0;
            int read;
            while ((read = input.read(buffer)) != -1) {
                total += read;
                if (total > maxBytes) throw new IllegalArgumentException("Backup file is too large.");
                output.write(buffer, 0, read);
            }
            return output.toByteArray();
        }
    }

    private void showSecurityDialog() {
        Dialog dialog = new Dialog(this, android.R.style.Theme_Material_NoActionBar);
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setBackgroundColor(Color.rgb(11, 15, 18));
        page.setOnApplyWindowInsetsListener((view, insets) -> {
            int top;
            int bottom;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                android.graphics.Insets bars = insets.getInsets(
                    WindowInsets.Type.statusBars() | WindowInsets.Type.navigationBars());
                top = bars.top;
                bottom = bars.bottom;
            } else {
                top = insets.getSystemWindowInsetTop();
                bottom = insets.getSystemWindowInsetBottom();
            }
            view.setPadding(0, top, 0, bottom);
            return insets;
        });

        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(20), 0, dp(20), 0);
        TextView back = new TextView(this);
        back.setText("‹");
        back.setTextColor(Color.WHITE);
        back.setTextSize(36);
        back.setGravity(Gravity.CENTER);
        header.addView(back, new LinearLayout.LayoutParams(dp(42), dp(58)));
        back.setOnClickListener(v -> dialog.dismiss());

        TextView heading = new TextView(this);
        heading.setText("App lock");
        heading.setTextColor(Color.WHITE);
        heading.setTextSize(25);
        LinearLayout.LayoutParams headingP = new LinearLayout.LayoutParams(0, -2, 1);
        headingP.leftMargin = dp(10);
        header.addView(heading, headingP);
        page.addView(header, new LinearLayout.LayoutParams(-1, dp(66)));
        page.addView(settingsDivider());

        ScrollView scroll = new ScrollView(this);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(22), dp(18), dp(22), dp(24));

        LinearLayout biometricRow = new LinearLayout(this);
        biometricRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout biometricText = new LinearLayout(this);
        biometricText.setOrientation(LinearLayout.VERTICAL);
        biometricText.addView(settingTitle("Unlock with biometric"));
        biometricText.addView(settingDescription(
            "When enabled, use your fingerprint or another supported biometric to open RashX. You can still unlock with your app PIN."));
        biometricRow.addView(biometricText, new LinearLayout.LayoutParams(0, -2, 1));

        Switch biometricSwitch = new Switch(this);
        tintSwitch(biometricSwitch);
        biometricSwitch.setChecked(isBiometricEnabled());
        biometricRow.addView(biometricSwitch, new LinearLayout.LayoutParams(-2, -2));
        biometricSwitch.setOnCheckedChangeListener((button, checked) -> {
            if (checked) {
                if (!isPinEnabled()) {
                    biometricSwitch.setChecked(false);
                    new AlertDialog.Builder(this, AlertDialog.THEME_DEVICE_DEFAULT_DARK)
                        .setTitle("Set an app PIN first")
                        .setMessage("A PIN is kept as a fallback in case fingerprint authentication is unavailable.")
                        .setNegativeButton("Cancel", (d, w) -> d.dismiss())
                        .setPositiveButton("Set PIN", (d, w) -> {
                            dialog.dismiss();
                            setOrChangePin();
                        })
                        .show();
                    return;
                }
                BiometricManager manager = BiometricManager.from(this);
                if (manager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK)
                    != BiometricManager.BIOMETRIC_SUCCESS) {
                    biometricSwitch.setChecked(false);
                    toast("No supported fingerprint or biometric is enrolled on this device.");
                    return;
                }
                dialog.dismiss();
                showBiometricPrompt(true);
            } else {
                getSharedPreferences(SECURITY_PREFS, MODE_PRIVATE).edit()
                    .putBoolean("biometric_enabled", false).apply();
                toast("Biometric unlock disabled.");
            }
        });
        body.addView(biometricRow);
        body.addView(settingsDivider());

        TextView autoLabel = settingSectionLabel("Automatically lock");
        LinearLayout.LayoutParams autoP = new LinearLayout.LayoutParams(-1, -2);
        autoP.topMargin = dp(24);
        autoP.bottomMargin = dp(12);
        body.addView(autoLabel, autoP);

        android.content.SharedPreferences securityPrefs =
            getSharedPreferences(SECURITY_PREFS, MODE_PRIVATE);
        int selectedMinutes = securityPrefs.getInt("auto_lock_minutes", 0);
        android.widget.RadioGroup radioGroup = new android.widget.RadioGroup(this);
        radioGroup.setOrientation(android.widget.RadioGroup.VERTICAL);
        radioGroup.addView(lockRadio("Immediately", 0, selectedMinutes));
        radioGroup.addView(lockRadio("After 1 minute", 1, selectedMinutes));
        radioGroup.addView(lockRadio("After 30 minutes", 30, selectedMinutes));
        radioGroup.setOnCheckedChangeListener((group, checkedId) -> {
            int minutes = checkedId == 101 ? 1 : checkedId == 130 ? 30 : 0;
            securityPrefs.edit().putInt("auto_lock_minutes", minutes).apply();
        });
        body.addView(radioGroup);
        body.addView(settingsDivider());

        LinearLayout notificationRow = new LinearLayout(this);
        notificationRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout notificationText = new LinearLayout(this);
        notificationText.setOrientation(LinearLayout.VERTICAL);
        notificationText.addView(settingTitle("Show content in notifications"));
        notificationText.addView(settingDescription(
            "Show the saved subscription name in expiry reminders. Subscription URLs and tokens are never shown in notifications."));
        notificationRow.addView(notificationText, new LinearLayout.LayoutParams(0, -2, 1));

        Switch notificationSwitch = new Switch(this);
        tintSwitch(notificationSwitch);
        notificationSwitch.setChecked(securityPrefs.getBoolean("show_notification_content", true));
        notificationRow.addView(notificationSwitch, new LinearLayout.LayoutParams(-2, -2));
        notificationSwitch.setOnCheckedChangeListener((button, checked) ->
            securityPrefs.edit().putBoolean("show_notification_content", checked).apply());
        LinearLayout.LayoutParams notificationP = new LinearLayout.LayoutParams(-1, -2);
        notificationP.topMargin = dp(18);
        notificationP.bottomMargin = dp(18);
        body.addView(notificationRow, notificationP);
        body.addView(settingsDivider());

        TextView pinHeading = settingSectionLabel("App PIN");
        LinearLayout.LayoutParams pinHeadingP = new LinearLayout.LayoutParams(-1, -2);
        pinHeadingP.topMargin = dp(20);
        body.addView(pinHeading, pinHeadingP);
        Button pinButton = actionButton(isPinEnabled() ? "CHANGE APP PIN" : "SET APP PIN",
            Color.rgb(27, 43, 63), Color.WHITE);
        LinearLayout.LayoutParams pinP = new LinearLayout.LayoutParams(-1, dp(46));
        pinP.topMargin = dp(10);
        body.addView(pinButton, pinP);
        pinButton.setOnClickListener(v -> {
            dialog.dismiss();
            setOrChangePin();
        });

        if (isPinEnabled()) {
            Button removePinButton = actionButton("REMOVE PIN PROTECTION",
                Color.rgb(48, 36, 48), Color.rgb(255, 172, 181));
            LinearLayout.LayoutParams removeP = new LinearLayout.LayoutParams(-1, dp(44));
            removeP.topMargin = dp(8);
            body.addView(removePinButton, removeP);
            removePinButton.setOnClickListener(v -> {
                dialog.dismiss();
                removePin();
            });
        }

        Button lockNow = actionButton("LOCK APP NOW", ACCENT, Color.rgb(4, 25, 34));
        LinearLayout.LayoutParams lockP = new LinearLayout.LayoutParams(-1, dp(46));
        lockP.topMargin = dp(16);
        body.addView(lockNow, lockP);
        lockNow.setOnClickListener(v -> {
            dialog.dismiss();
            if (!isPinEnabled()) toast("Set an app PIN first.");
            else {
                lockPending = true;
                getSharedPreferences(SECURITY_PREFS, MODE_PRIVATE).edit()
                    .putBoolean("must_authenticate", true).apply();
                showPrivacyShield();
                showUnlockPrompt();
            }
        });

        scroll.addView(body);
        page.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        dialog.setContentView(page);
        dialog.setCancelable(true);
        dialog.show();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.rgb(11, 15, 18)));
            dialog.getWindow().setLayout(-1, -1);
            dialog.getWindow().setStatusBarColor(Color.rgb(11, 15, 18));
            dialog.getWindow().setNavigationBarColor(Color.rgb(11, 15, 18));
            dialog.getWindow().getDecorView().setSystemUiVisibility(0);
        }
        page.requestApplyInsets();
    }

    private View settingsDivider() {
        View divider = new View(this);
        divider.setBackgroundColor(Color.rgb(37, 43, 47));
        divider.setLayoutParams(new LinearLayout.LayoutParams(-1, dp(1)));
        return divider;
    }

    private TextView settingTitle(String value) {
        TextView text = new TextView(this);
        text.setText(value);
        text.setTextColor(Color.rgb(245, 247, 248));
        text.setTextSize(16);
        return text;
    }

    private TextView settingDescription(String value) {
        TextView text = new TextView(this);
        text.setText(value);
        text.setTextColor(Color.rgb(151, 159, 164));
        text.setTextSize(14);
        text.setLineSpacing(dp(3), 1.0f);
        return text;
    }

    private TextView settingSectionLabel(String value) {
        TextView text = new TextView(this);
        text.setText(value);
        text.setTextColor(Color.rgb(151, 159, 164));
        text.setTextSize(14);
        return text;
    }

    private RadioButton lockRadio(String label, int minutes, int selected) {
        RadioButton radio = new RadioButton(this);
        radio.setId(100 + minutes);
        radio.setText(label);
        radio.setTextColor(Color.rgb(245, 247, 248));
        radio.setTextSize(16);
        radio.setButtonTintList(new android.content.res.ColorStateList(
            new int[][]{new int[]{android.R.attr.state_checked}, new int[]{}},
            new int[]{ACCENT, Color.rgb(74, 83, 88)}));
        radio.setMinHeight(dp(64));
        radio.setPadding(0, dp(5), 0, dp(5));
        radio.setChecked(minutes == selected);
        return radio;
    }

    private void tintSwitch(Switch control) {
        android.content.res.ColorStateList thumb = new android.content.res.ColorStateList(
            new int[][]{new int[]{android.R.attr.state_checked}, new int[]{}},
            new int[]{Color.WHITE, Color.rgb(190, 197, 201)});
        android.content.res.ColorStateList track = new android.content.res.ColorStateList(
            new int[][]{new int[]{android.R.attr.state_checked}, new int[]{}},
            new int[]{Color.rgb(33, 190, 112), Color.rgb(72, 81, 86)});
        control.setThumbTintList(thumb);
        control.setTrackTintList(track);
    }

    private boolean isPinEnabled() {
        return getSharedPreferences(SECURITY_PREFS, MODE_PRIVATE).contains("pin_hash");
    }

    private boolean isBiometricEnabled() {
        return getSharedPreferences(SECURITY_PREFS, MODE_PRIVATE).getBoolean("biometric_enabled", false);
    }

    private void setOrChangePin() {
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(16), dp(8), dp(16), 0);
        EditText first = themedInput("New PIN (6 to 12 digits)");
        first.setInputType(android.text.InputType.TYPE_CLASS_NUMBER | android.text.InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        EditText second = themedInput("Confirm new PIN");
        second.setInputType(android.text.InputType.TYPE_CLASS_NUMBER | android.text.InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        form.addView(first, new LinearLayout.LayoutParams(-1, dp(48)));
        form.addView(second, new LinearLayout.LayoutParams(-1, dp(48)));

        AlertDialog dialog = new AlertDialog.Builder(this, AlertDialog.THEME_DEVICE_DEFAULT_DARK)
            .setTitle("Set App PIN")
            .setView(form)
            .setNegativeButton("Cancel", (d, w) -> d.dismiss())
            .setPositiveButton("Save PIN", null)
            .create();
        dialog.setOnShowListener(v -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(x -> {
            String pin = first.getText().toString();
            if (!pin.matches("\\d{6,12}")) { first.setError("PIN must contain 6–12 digits"); return; }
            if (!pin.equals(second.getText().toString())) { second.setError("PINs do not match"); return; }
            try {
                byte[] salt = new byte[16];
                new SecureRandom().nextBytes(salt);
                String algorithm = "PBKDF2WithHmacSHA256";
                byte[] hash;
                try { hash = derivePin(pin.toCharArray(), salt, algorithm); }
                catch (Exception e) { algorithm = "PBKDF2WithHmacSHA1"; hash = derivePin(pin.toCharArray(), salt, algorithm); }
                getSharedPreferences(SECURITY_PREFS, MODE_PRIVATE).edit()
                    .putString("pin_salt", Base64.encodeToString(salt, Base64.NO_WRAP))
                    .putString("pin_hash", Base64.encodeToString(hash, Base64.NO_WRAP))
                    .putString("pin_algorithm", algorithm)
                    .putBoolean("biometric_enabled", false)
                    .apply();
                lockPending = false;
                dialog.dismiss();
                toast("App PIN saved.");
                showSecurityDialog();
            } catch (Exception e) { toast("Could not save PIN on this device."); }
        }));
        dialog.show();
    }

    private byte[] derivePin(char[] pin, byte[] salt, String algorithm) throws Exception {
        PBEKeySpec spec = new PBEKeySpec(pin, salt, 150000, 256);
        try {
            return SecretKeyFactory.getInstance(algorithm).generateSecret(spec).getEncoded();
        } finally {
            spec.clearPassword();
        }
    }

    private boolean verifyPin(String pin) {
        try {
            android.content.SharedPreferences prefs = getSharedPreferences(SECURITY_PREFS, MODE_PRIVATE);
            byte[] salt = Base64.decode(prefs.getString("pin_salt", ""), Base64.NO_WRAP);
            byte[] expected = Base64.decode(prefs.getString("pin_hash", ""), Base64.NO_WRAP);
            String algorithm = prefs.getString("pin_algorithm", "PBKDF2WithHmacSHA256");
            byte[] actual = derivePin(pin.toCharArray(), salt, algorithm);
            return MessageDigest.isEqual(expected, actual);
        } catch (Exception e) {
            return false;
        }
    }

    private void toggleBiometric() {
        if (!isPinEnabled()) { toast("Set an app PIN before enabling biometric unlock."); return; }
        if (isBiometricEnabled()) {
            getSharedPreferences(SECURITY_PREFS, MODE_PRIVATE).edit().putBoolean("biometric_enabled", false).apply();
            toast("Biometric unlock disabled.");
            return;
        }
        BiometricManager manager = BiometricManager.from(this);
        if (manager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) != BiometricManager.BIOMETRIC_SUCCESS) {
            toast("No supported biometric is enrolled on this device.");
            return;
        }
        showBiometricPrompt(true);
    }

    private void showBiometricPrompt(boolean setup) {
        if (lockPromptShowing) return;
        lockPromptShowing = true;
        skipNextPauseLock = true;
        if (setup) allowResumeWithoutLock = true;
        Executor executor = ContextCompat.getMainExecutor(this);
        BiometricPrompt prompt = new BiometricPrompt(this, executor, new BiometricPrompt.AuthenticationCallback() {
            @Override public void onAuthenticationSucceeded(BiometricPrompt.AuthenticationResult result) {
                lockPromptShowing = false;
                if (setup) {
                    getSharedPreferences(SECURITY_PREFS, MODE_PRIVATE).edit().putBoolean("biometric_enabled", true).apply();
                    toast("Biometric unlock enabled.");
                    showSecurityDialog();
                } else {
                    lockPending = false;
                    getSharedPreferences(SECURITY_PREFS, MODE_PRIVATE).edit()
                        .remove("background_at").putBoolean("must_authenticate", false).apply();
                    removePrivacyShield();
                    toast("App unlocked.");
                }
            }
            @Override public void onAuthenticationError(int errorCode, CharSequence errString) {
                lockPromptShowing = false;
                if (!setup) showPinPrompt();
                else toast("Biometric setup cancelled.");
            }
            @Override public void onAuthenticationFailed() {
                toast("Biometric not recognized. Try again or use your PIN.");
            }
        });
        BiometricPrompt.PromptInfo info = new BiometricPrompt.PromptInfo.Builder()
            .setTitle(setup ? "Enable Biometric Unlock" : "Unlock RashX")
            .setSubtitle(setup ? "Confirm your biometric to enable app unlock" : "Confirm your identity")
            .setNegativeButtonText("Use PIN")
            .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK)
            .build();
        prompt.authenticate(info);
    }

    private void showUnlockPrompt() {
        if (!isPinEnabled() || !lockPending) return;
        showPrivacyShield();
        if (isBiometricEnabled()) showBiometricPrompt(false);
        else showPinPrompt();
    }

    private void showPinPrompt() {
        if (lockPromptShowing) return;
        lockPromptShowing = true;
        EditText input = themedInput("Enter your app PIN");
        input.setInputType(android.text.InputType.TYPE_CLASS_NUMBER | android.text.InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        AlertDialog dialog = new AlertDialog.Builder(this, AlertDialog.THEME_DEVICE_DEFAULT_DARK)
            .setTitle("RashX Locked")
            .setMessage("Enter your PIN to continue.")
            .setView(input)
            .setCancelable(false)
            .setPositiveButton("Unlock", null)
            .create();
        dialog.setOnShowListener(v -> {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(x -> {
                if (verifyPin(input.getText().toString())) {
                    lockPending = false;
                    lockPromptShowing = false;
                    getSharedPreferences(SECURITY_PREFS, MODE_PRIVATE).edit()
                        .remove("background_at").putBoolean("must_authenticate", false).apply();
                    dialog.dismiss();
                    removePrivacyShield();
                } else {
                    input.setError("Incorrect PIN");
                    input.setText("");
                }
            });
        });
        dialog.setOnDismissListener(d -> lockPromptShowing = false);
        dialog.show();
    }

    private void removePin() {
        if (!isPinEnabled()) { toast("App PIN is not enabled."); return; }
        EditText input = themedInput("Enter current PIN");
        input.setInputType(android.text.InputType.TYPE_CLASS_NUMBER | android.text.InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        new AlertDialog.Builder(this, AlertDialog.THEME_DEVICE_DEFAULT_DARK)
            .setTitle("Remove PIN Protection")
            .setView(input)
            .setNegativeButton("Cancel", (d, w) -> d.dismiss())
            .setPositiveButton("Remove", (d, w) -> {
                if (!verifyPin(input.getText().toString())) { toast("Incorrect PIN."); return; }
                getSharedPreferences(SECURITY_PREFS, MODE_PRIVATE).edit().clear().apply();
                lockPending = false;
                toast("App lock removed.");
            })
            .show();
    }

    private void launchRestorePicker() { startRestore(); }

    private boolean isRashxHost(String url) {
        try {
            return "usage.rashx.online".equalsIgnoreCase(Uri.parse(url).getHost());
        } catch (Exception e) {
            return false;
        }
    }

    private boolean handleUrl(Uri uri) {
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
        if ("https".equals(scheme) || "http".equals(scheme)) return false;
        try {
            if ("intent".equals(scheme)) {
                Intent intent = Intent.parseUri(uri.toString(), Intent.URI_INTENT_SCHEME);
                if (intent.resolveActivity(getPackageManager()) != null) {
                    startActivity(intent);
                    return true;
                }
                String fallback = intent.getStringExtra("browser_fallback_url");
                if (fallback != null) webView.loadUrl(fallback);
                return true;
            }
            Intent external = new Intent(Intent.ACTION_VIEW, uri);
            if (external.resolveActivity(getPackageManager()) != null) startActivity(external);
            else toast("No app can open this link.");
        } catch (Exception e) {
            toast("This link could not be opened.");
        }
        return true;
    }

    private void toggleLiteMode() {
        liteMode = !liteMode;
        getSharedPreferences(APP_PREFS, MODE_PRIVATE).edit().putBoolean("lite_mode", liteMode).apply();
        updateLiteButton();
        if (webView != null) {
            webView.getSettings().setMediaPlaybackRequiresUserGesture(liteMode);
            applyLiteMode(webView);
        }
        toast(liteMode
            ? "Lite Mode ON: background video and animations reduced."
            : "Lite Mode OFF: normal website effects enabled.");
    }

    private void updateLiteButton() {
        if (liteButton == null) return;
        liteButton.setText(liteMode ? "LITE ON" : "LITE OFF");
        liteButton.setTextColor(liteMode ? Color.rgb(4, 25, 34) : Color.WHITE);
        liteButton.setBackground(roundRect(liteMode ? ACCENT : Color.rgb(27, 43, 63), 20));
    }

    private void applyLiteMode(WebView view) {
        if (view == null) return;
        String script;
        if (liteMode) {
            script = "(function(){try{window.__rashxLiteMode=true;" +
                "var id='__rashx_lite_mode_style',s=document.getElementById(id);" +
                "if(!s){s=document.createElement('style');s.id=id;(document.head||document.documentElement).appendChild(s);}" +
                "s.textContent='*,*::before,*::after{animation-duration:0s!important;animation-delay:0s!important;transition-duration:0s!important;scroll-behavior:auto!important;backdrop-filter:none!important;-webkit-backdrop-filter:none!important}video{display:none!important}';" +
                "function stopVideos(root){var list=[];if(root&&root.tagName==='VIDEO')list.push(root);if(root&&root.querySelectorAll)list=list.concat(Array.from(root.querySelectorAll('video')));list.forEach(function(v){if(!v.__rashxLiteListener){v.__rashxLiteListener=true;v.addEventListener('play',function(){if(window.__rashxLiteMode){try{v.pause();}catch(e){}}});}try{v.pause();v.preload='none';}catch(e){}});}" +
                "stopVideos(document);if(!window.__rashxLiteObserver&&document.documentElement){window.__rashxLiteObserver=new MutationObserver(function(records){records.forEach(function(r){r.addedNodes.forEach(stopVideos);});});window.__rashxLiteObserver.observe(document.documentElement,{childList:true,subtree:true});}" +
                "}catch(e){}})();";
        } else {
            script = "(function(){try{window.__rashxLiteMode=false;var s=document.getElementById('__rashx_lite_mode_style');if(s)s.remove();document.querySelectorAll('video').forEach(function(v){try{v.preload='metadata';}catch(e){}});}catch(e){}})();";
        }
        view.evaluateJavascript(script, null);
    }

    private void reloadPage() {
        if (webView == null) return;
        hideError();
        progress.setVisibility(View.VISIBLE);
        if (webView.getUrl() == null) webView.loadUrl(HOME);
        else webView.reload();
    }

    private void showError() {
        if (errorPanel != null) errorPanel.setVisibility(View.VISIBLE);
        if (progress != null) progress.setVisibility(View.GONE);
    }

    private void hideError() {
        if (errorPanel != null) errorPanel.setVisibility(View.GONE);
    }

    private View createErrorPanel() {
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setGravity(Gravity.CENTER);
        panel.setPadding(dp(28), dp(28), dp(28), dp(28));
        panel.setBackgroundColor(BG);

        TextView title = new TextView(this);
        title.setText("Unable to load RashX Usage");
        title.setTextColor(Color.WHITE);
        title.setTextSize(19);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        title.setGravity(Gravity.CENTER);
        panel.addView(title);

        TextView message = new TextView(this);
        message.setText("Check your internet connection. The RashX website may also be temporarily unavailable.");
        message.setTextColor(MUTED);
        message.setTextSize(13);
        message.setGravity(Gravity.CENTER);
        message.setLineSpacing(dp(3), 1.0f);
        LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(-1, -2);
        mp.topMargin = dp(10);
        panel.addView(message, mp);

        Button retry = actionButton("TRY AGAIN", ACCENT, Color.rgb(4, 25, 34));
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(-1, dp(48));
        rp.topMargin = dp(22);
        panel.addView(retry, rp);
        retry.setOnClickListener(v -> reloadPage());
        return panel;
    }

    private void downloadFile(String url, String userAgent, String contentDisposition, String mimeType) {
        try {
            String filename = android.webkit.URLUtil.guessFileName(url, contentDisposition, mimeType);
            DownloadManager.Request request = new DownloadManager.Request(Uri.parse(url));
            request.setTitle(filename);
            request.setDescription("Downloading from RashX Usage");
            request.setMimeType(mimeType);
            request.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
            request.setAllowedOverMetered(true);
            request.setAllowedOverRoaming(false);
            request.addRequestHeader("User-Agent", userAgent);
            String cookies = CookieManager.getInstance().getCookie(url);
            if (cookies != null && !cookies.isEmpty()) request.addRequestHeader("Cookie", cookies);
            request.setDestinationInExternalFilesDir(this, Environment.DIRECTORY_DOWNLOADS, filename);
            DownloadManager manager = (DownloadManager) getSystemService(DOWNLOAD_SERVICE);
            if (manager == null) throw new IllegalStateException("Download service unavailable");
            manager.enqueue(request);
            toast("Download started. Check your notifications.");
        } catch (Exception e) {
            toast("Download could not be started.");
        }
    }

    private boolean isVpnConfigLink(String link) {
        if (link == null || link.trim().isEmpty() || link.length() > 4096) return false;
        try {
            java.net.URI uri = new java.net.URI(link.trim());
            String scheme = uri.getScheme();
            boolean supportedScheme = scheme != null &&
                ("vless".equalsIgnoreCase(scheme) || "trojan".equalsIgnoreCase(scheme));
            String userInfo = uri.getUserInfo();
            int port = uri.getPort();
            return supportedScheme &&
                uri.getHost() != null && !uri.getHost().trim().isEmpty() &&
                userInfo != null && !userInfo.trim().isEmpty() &&
                (port == -1 || (port >= 1 && port <= 65535));
        } catch (Exception e) {
            return false;
        }
    }

    private String suggestName(String link) {
        String host = hostFromLink(link);
        return host.isEmpty() ? "Scanned Subscription" : host;
    }

    private String uriScheme(String link) {
        try {
            String scheme = new java.net.URI(link).getScheme();
            return scheme == null ? "vpn" : scheme;
        } catch (Exception e) {
            return "vpn";
        }
    }

    private String hostFromLink(String link) {
        try {
            java.net.URI uri = new java.net.URI(link);
            return uri.getHost() == null ? "" : uri.getHost();
        } catch (Exception e) {
            return "";
        }
    }

    private String maskLink(String link) {
        try {
            java.net.URI uri = new java.net.URI(link);
            String scheme = uri.getScheme() == null ? "vpn" : uri.getScheme().toLowerCase(Locale.ROOT);
            String host = uri.getHost() == null ? "saved link" : uri.getHost();
            int port = uri.getPort();
            if ("vless".equals(scheme) || "trojan".equals(scheme)) {
                return scheme + "://••••••••@" + host + (port > 0 ? ":" + port : "");
            }
            return scheme + "://" + host + (port > 0 ? ":" + port : "") + "/••••••••";
        } catch (Exception e) {
            return "Saved VPN link (credentials hidden)";
        }
    }

    private String formatDate(long value) {
        return new SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(new Date(value));
    }

    private String formatDateTime(long value) {
        return new SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()).format(new Date(value));
    }

    private TextView formLabel(String text) {
        TextView label = new TextView(this);
        label.setText(text);
        label.setTextColor(MUTED);
        label.setTextSize(11);
        return label;
    }

    private EditText themedInput(String hint) {
        EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setTextColor(Color.WHITE);
        input.setHintTextColor(MUTED);
        input.setHint(hint);
        input.setTextSize(14);
        input.setBackgroundTintList(android.content.res.ColorStateList.valueOf(ACCENT));
        return input;
    }

    private Button actionButton(String text, int background, int foreground) {
        Button button = new Button(this);
        button.setText(text);
        button.setTextSize(10);
        button.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        button.setAllCaps(false);
        button.setTextColor(foreground);
        button.setMinHeight(dp(40));
        button.setMinimumHeight(dp(40));
        button.setPadding(dp(10), 0, dp(10), 0);
        button.setBackground(roundRect(background, 12));
        return button;
    }

    private GradientDrawable roundRect(int color, int radius) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(radius));
        return drawable;
    }

    private void copyToClipboard(String link) {
        ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        clipboard.setPrimaryClip(ClipData.newPlainText("Subscription URL", link));
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        if (webView != null && webContentLoaded) webView.saveState(outState);
        super.onSaveInstanceState(outState);
    }

    @Override
    public void onBackPressed() {
        if (privacyLocked || lockPending) { showUnlockPrompt(); return; }
        if (webView != null && webView.canGoBack()) webView.goBack();
        else super.onBackPressed();
    }

    @Override
    protected void onDestroy() {
        if (filePathCallback != null) {
            filePathCallback.onReceiveValue(null);
            filePathCallback = null;
        }
        if (webView != null) {
            webView.stopLoading();
            webView.destroy();
            webView = null;
        }
        super.onDestroy();
    }
}
