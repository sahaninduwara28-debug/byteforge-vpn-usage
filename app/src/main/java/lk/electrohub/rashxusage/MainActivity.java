package lk.electrohub.rashxusage;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.DownloadManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.net.http.SslError;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.webkit.CookieManager;
import android.webkit.DownloadListener;
import android.webkit.SslErrorHandler;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Locale;

public class MainActivity extends Activity {
    private static final String HOME = "https://usage.rashx.online/";
    private static final int BG = Color.rgb(7, 12, 24);
    private static final int PANEL = Color.rgb(15, 27, 47);
    private static final int ACCENT = Color.rgb(0, 214, 184);
    private static final int MUTED = Color.rgb(147, 164, 188);
    private static final int FILE_CHOOSER_REQUEST = 1401;
    private static final String PREFS = "rashx_app_preferences";

    private WebView webView;
    private ProgressBar progress;
    private FrameLayout pageFrame;
    private View errorPanel;
    private ValueCallback<Uri[]> filePathCallback;
    private TextView liteButton;
    private boolean liteMode = true;
    private boolean rateLimitDialogShowing = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        liteMode = getSharedPreferences(PREFS, MODE_PRIVATE).getBoolean("lite_mode", true);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);
        root.setOnApplyWindowInsetsListener((view, insets) -> {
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

        LinearLayout toolbar = new LinearLayout(this);
        toolbar.setGravity(Gravity.CENTER_VERTICAL);
        toolbar.setPadding(dp(16), dp(8), dp(12), dp(8));
        toolbar.setBackgroundColor(Color.rgb(9, 18, 34));

        LinearLayout brand = new LinearLayout(this);
        brand.setOrientation(LinearLayout.VERTICAL);
        TextView name = new TextView(this);
        name.setText("RASHX");
        name.setTextColor(Color.WHITE);
        name.setTextSize(18);
        name.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        TextView subtitle = new TextView(this);
        subtitle.setText("USAGE PORTAL");
        subtitle.setTextColor(MUTED);
        subtitle.setTextSize(9);
        subtitle.setLetterSpacing(0.16f);
        brand.addView(name);
        brand.addView(subtitle);
        toolbar.addView(brand, new LinearLayout.LayoutParams(0, -2, 1));

        liteButton = new TextView(this);
        liteButton.setTextSize(10);
        liteButton.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        liteButton.setGravity(Gravity.CENTER);
        liteButton.setPadding(dp(11), dp(10), dp(11), dp(10));
        LinearLayout.LayoutParams liteParams = new LinearLayout.LayoutParams(-2, dp(42));
        liteParams.rightMargin = dp(7);
        toolbar.addView(liteButton, liteParams);
        updateLiteButton();
        liteButton.setOnClickListener(v -> toggleLiteMode());

        TextView reload = new TextView(this);
        reload.setText("↻  RELOAD");
        reload.setTextColor(Color.rgb(4, 28, 34));
        reload.setTextSize(11);
        reload.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        reload.setGravity(Gravity.CENTER);
        reload.setPadding(dp(14), dp(10), dp(14), dp(10));
        reload.setBackground(roundRect(ACCENT, 22));
        reload.setOnClickListener(v -> reloadPage());
        toolbar.addView(reload, new LinearLayout.LayoutParams(-2, dp(42)));

        pageFrame = new FrameLayout(this);
        pageFrame.setBackgroundColor(BG);

        webView = new WebView(this);
        webView.setBackgroundColor(BG);
        webView.setOverScrollMode(View.OVER_SCROLL_NEVER);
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
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            settings.setSafeBrowsingEnabled(true);
        }

        CookieManager cookieManager = CookieManager.getInstance();
        cookieManager.setAcceptCookie(true);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            cookieManager.setAcceptThirdPartyCookies(webView, true);
        }

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView view, int newProgress) {
                progress.setProgress(newProgress);
                progress.setVisibility(newProgress >= 100 ? View.GONE : View.VISIBLE);
            }

            @Override
            public boolean onShowFileChooser(WebView view,
                    ValueCallback<Uri[]> callback, FileChooserParams params) {
                if (filePathCallback != null) filePathCallback.onReceiveValue(null);
                filePathCallback = callback;
                try {
                    Intent intent = params.createIntent();
                    startActivityForResult(intent, FILE_CHOOSER_REQUEST);
                    return true;
                } catch (Exception e) {
                    filePathCallback = null;
                    Toast.makeText(MainActivity.this,
                        "The file picker could not be opened.", Toast.LENGTH_LONG).show();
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
                if (isRashxHost(url)) applyLiteMode(view);
                // Cookie persistence is flushed in onPause rather than doing
                // synchronous disk work on the page-finished UI callback.
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest request,
                                        WebResourceError error) {
                super.onReceivedError(view, request, error);
                if (request.isForMainFrame()) showError();
            }

            @Override
            public void onReceivedHttpError(WebView view, WebResourceRequest request,
                                            android.webkit.WebResourceResponse response) {
                super.onReceivedHttpError(view, request, response);
                if (request.isForMainFrame() && response.getStatusCode() == 429) {
                    showRateLimitNotice();
                } else if (request.isForMainFrame() && response.getStatusCode() >= 500) {
                    showError();
                }
            }

            @Override
            public void onReceivedSslError(WebView view, SslErrorHandler handler, SslError error) {
                handler.cancel();
                showError();
                Toast.makeText(MainActivity.this,
                    "Secure connection could not be verified. Please try again later.",
                    Toast.LENGTH_LONG).show();
            }
        });

        webView.setDownloadListener((url, userAgent, contentDisposition, mimeType, contentLength) ->
            downloadFile(url, userAgent, contentDisposition, mimeType));

        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setMax(100);
        progress.setProgressTintList(android.content.res.ColorStateList.valueOf(ACCENT));
        progress.setBackgroundColor(Color.rgb(23, 39, 61));

        pageFrame.addView(webView, new FrameLayout.LayoutParams(-1, -1));
        pageFrame.addView(progress,
            new FrameLayout.LayoutParams(-1, dp(3), Gravity.TOP));

        errorPanel = createErrorPanel();
        errorPanel.setVisibility(View.GONE);
        pageFrame.addView(errorPanel, new FrameLayout.LayoutParams(-1, -1));

        root.addView(toolbar, new LinearLayout.LayoutParams(-1, dp(62)));
        root.addView(pageFrame, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);
        root.requestApplyInsets();

        if (savedInstanceState == null) {
            webView.loadUrl(HOME);
        } else {
            android.webkit.WebBackForwardList restored = webView.restoreState(savedInstanceState);
            if (restored == null || restored.getSize() == 0) webView.loadUrl(HOME);
        }
    }

    private boolean isRashxHost(String url) {
        try {
            String host = Uri.parse(url).getHost();
            return "usage.rashx.online".equalsIgnoreCase(host);
        } catch (Exception e) {
            return false;
        }
    }

    private void updateLiteButton() {
        if (liteButton == null) return;
        liteButton.setText(liteMode ? "⚡ LITE ON" : "LITE OFF");
        liteButton.setTextColor(liteMode ? Color.rgb(4, 28, 34) : Color.WHITE);
        liteButton.setBackground(roundRect(
            liteMode ? ACCENT : Color.rgb(27, 43, 63), 22));
    }

    private void toggleLiteMode() {
        liteMode = !liteMode;
        getSharedPreferences(PREFS, MODE_PRIVATE).edit()
            .putBoolean("lite_mode", liteMode).apply();
        updateLiteButton();
        if (webView != null) {
            webView.getSettings().setMediaPlaybackRequiresUserGesture(liteMode);
            applyLiteMode(webView);
        }
        Toast.makeText(this,
            liteMode
                ? "Lite Mode ON: animations and background video reduced."
                : "Lite Mode OFF: normal website effects enabled.",
            Toast.LENGTH_SHORT).show();
    }

    private void applyLiteMode(WebView view) {
        if (view == null) return;
        String script;
        if (liteMode) {
            script = "(function(){try{" +
                "window.__rashxLiteMode=true;" +
                "var id='__rashx_lite_mode_style';" +
                "var s=document.getElementById(id);" +
                "if(!s){s=document.createElement('style');s.id=id;(document.head||document.documentElement).appendChild(s);}" +
                "s.textContent='*,*::before,*::after{animation-duration:0s!important;animation-delay:0s!important;transition-duration:0s!important;scroll-behavior:auto!important;backdrop-filter:none!important;-webkit-backdrop-filter:none!important}video{display:none!important}';" +
                "function stopVideos(root){var list=[];if(root&&root.tagName==='VIDEO')list.push(root);" +
                "if(root&&root.querySelectorAll)list=list.concat(Array.from(root.querySelectorAll('video')));" +
                "list.forEach(function(v){if(!v.__rashxLiteListener){v.__rashxLiteListener=true;v.addEventListener('play',function(){if(window.__rashxLiteMode){try{v.pause();}catch(e){}}});}" +
                "try{v.pause();v.preload='none';}catch(e){}});}" +
                "stopVideos(document);" +
                "if(!window.__rashxLiteObserver&&document.documentElement){window.__rashxLiteObserver=new MutationObserver(function(records){records.forEach(function(r){r.addedNodes.forEach(stopVideos);});});window.__rashxLiteObserver.observe(document.documentElement,{childList:true,subtree:true});}" +
                "}catch(e){}})();";
        } else {
            script = "(function(){try{" +
                "window.__rashxLiteMode=false;" +
                "var s=document.getElementById('__rashx_lite_mode_style');if(s)s.remove();" +
                "document.querySelectorAll('video').forEach(function(v){try{v.preload='metadata';}catch(e){}});" +
                "}catch(e){}})();";
        }
        view.evaluateJavascript(script, null);
    }

    private boolean handleUrl(Uri uri) {
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
        if ("https".equals(scheme) || "http".equals(scheme)) {
            // Keep HTTPS redirects and sign-in providers inside WebView so the
            // site's normal session and redirect flow can complete.
            return false;
        }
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
            if (external.resolveActivity(getPackageManager()) != null) {
                startActivity(external);
            } else {
                Toast.makeText(this, "No app can open this link.", Toast.LENGTH_SHORT).show();
            }
        } catch (Exception e) {
            Toast.makeText(this, "This link could not be opened.", Toast.LENGTH_SHORT).show();
        }
        return true;
    }

    private void downloadFile(String url, String userAgent,
                              String contentDisposition, String mimeType) {
        try {
            String filename = android.webkit.URLUtil.guessFileName(url, contentDisposition, mimeType);
            DownloadManager.Request request = new DownloadManager.Request(Uri.parse(url));
            request.setTitle(filename);
            request.setDescription("Downloading from RashX Usage");
            request.setMimeType(mimeType);
            request.setNotificationVisibility(
                DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
            request.setAllowedOverMetered(true);
            request.setAllowedOverRoaming(false);
            request.addRequestHeader("User-Agent", userAgent);

            String cookies = CookieManager.getInstance().getCookie(url);
            if (cookies != null && !cookies.isEmpty()) {
                request.addRequestHeader("Cookie", cookies);
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                request.setDestinationInExternalFilesDir(
                    this, Environment.DIRECTORY_DOWNLOADS, filename);
            } else {
                request.setDestinationInExternalFilesDir(
                    this, Environment.DIRECTORY_DOWNLOADS, filename);
            }
            DownloadManager manager = (DownloadManager) getSystemService(DOWNLOAD_SERVICE);
            if (manager == null) throw new IllegalStateException("Download service unavailable");
            manager.enqueue(request);
            Toast.makeText(this, "Download started. Check your notifications.", Toast.LENGTH_LONG).show();
        } catch (Exception e) {
            Toast.makeText(this, "Download could not be started.", Toast.LENGTH_LONG).show();
        }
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
        message.setText("Check your internet connection and try again. The website itself may also be temporarily unavailable.");
        message.setTextColor(MUTED);
        message.setTextSize(13);
        message.setGravity(Gravity.CENTER);
        message.setLineSpacing(dp(3), 1.0f);
        LinearLayout.LayoutParams messageParams = new LinearLayout.LayoutParams(-1, -2);
        messageParams.topMargin = dp(10);
        panel.addView(message, messageParams);

        Button retry = new Button(this);
        retry.setText("TRY AGAIN");
        retry.setTextColor(Color.rgb(4, 28, 34));
        retry.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        retry.setBackground(roundRect(ACCENT, 24));
        LinearLayout.LayoutParams retryParams = new LinearLayout.LayoutParams(-1, dp(48));
        retryParams.topMargin = dp(22);
        panel.addView(retry, retryParams);
        retry.setOnClickListener(v -> reloadPage());
        return panel;
    }

    private void showError() {
        if (errorPanel != null) errorPanel.setVisibility(View.VISIBLE);
        progress.setVisibility(View.GONE);
    }

    private void hideError() {
        if (errorPanel != null) errorPanel.setVisibility(View.GONE);
    }

    private void reloadPage() {
        if (webView == null) return;
        hideError();
        progress.setVisibility(View.VISIBLE);
        if (webView.getUrl() == null) webView.loadUrl(HOME);
        else webView.reload();
    }

    private void showRateLimitNotice() {
        runOnUiThread(() -> {
            if (rateLimitDialogShowing || isFinishing()) return;
            rateLimitDialogShowing = true;
            new AlertDialog.Builder(this)
                .setTitle("Too many requests")
                .setMessage("RashX Usage returned a rate-limit response. Please wait before trying again. The app will not automatically repeat your request.")
                .setPositiveButton("OK", (dialog, which) -> rateLimitDialogShowing = false)
                .setOnCancelListener(dialog -> rateLimitDialogShowing = false)
                .show();
        });
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == FILE_CHOOSER_REQUEST && filePathCallback != null) {
            Uri[] results = null;
            if (resultCode == Activity.RESULT_OK && data != null) {
                if (data.getClipData() != null) {
                    int count = data.getClipData().getItemCount();
                    results = new Uri[count];
                    for (int i = 0; i < count; i++) {
                        results[i] = data.getClipData().getItemAt(i).getUri();
                    }
                } else if (data.getData() != null) {
                    results = new Uri[]{data.getData()};
                }
            }
            filePathCallback.onReceiveValue(results);
            filePathCallback = null;
        }
    }

    @Override
    protected void onPause() {
        // Persist website cookies when leaving the app, not during every page render.
        CookieManager.getInstance().flush();
        super.onPause();
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        if (webView != null) webView.saveState(outState);
        super.onSaveInstanceState(outState);
    }

    @Override
    public void onBackPressed() {
        if (webView != null && webView.canGoBack()) {
            webView.goBack();
        } else {
            super.onBackPressed();
        }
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

    private GradientDrawable roundRect(int color, int radiusDp) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(radiusDp));
        return drawable;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
