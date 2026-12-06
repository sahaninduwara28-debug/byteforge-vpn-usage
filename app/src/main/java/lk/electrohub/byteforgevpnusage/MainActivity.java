package lk.electrohub.byteforgevpnusage;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.util.Locale;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

public class MainActivity extends Activity {
    private static final String HOME = "https://vpndatausage.electrohub.lk/usage";
    private static final String EMAIL = "sahaninduwara28@gmail.com";
    private static final String FACEBOOK = "https://www.facebook.com/share/1SQP3DHATm/";
    private static final String PREFS = "byteforge_vault";
    private static final String VAULT_KEY = "encrypted_links";
    private static final String KEY_ALIAS = "ByteForgeVpnLinksKeyV1";
    private static final String AAD = "ByteForgeVPNLinks:v1";
    private static final int BG = Color.rgb(5, 10, 24);
    private static final int CARD = Color.rgb(15, 28, 48);
    private static final int ACCENT = Color.rgb(0, 220, 190);
    private static final int MUTED = Color.rgb(145, 164, 190);

    private WebView webView;
    private ProgressBar progress;
    private TextView savedButton;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);

        // Android 15 enforces edge-to-edge for targetSdk 35. Apply system-bar
        // insets as root padding so the toolbar and dialogs are not drawn
        // underneath the notification/status bar or gesture navigation area.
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
        topBar.setPadding(dp(16), dp(7), dp(12), dp(7));
        topBar.setBackgroundColor(Color.rgb(8, 18, 34));

        LinearLayout brand = new LinearLayout(this);
        brand.setOrientation(LinearLayout.VERTICAL);
        TextView title = new TextView(this);
        title.setText("BYTEFORGE");
        title.setTextColor(Color.WHITE);
        title.setTextSize(16);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        TextView subtitle = new TextView(this);
        subtitle.setText("VPN USAGE");
        subtitle.setTextColor(MUTED);
        subtitle.setTextSize(10);
        subtitle.setLetterSpacing(0.12f);
        brand.addView(title);
        brand.addView(subtitle);
        topBar.addView(brand, new LinearLayout.LayoutParams(0, -2, 1));

        TextView aboutButton = new TextView(this);
        aboutButton.setText("ABOUT");
        aboutButton.setTextColor(Color.WHITE);
        aboutButton.setTextSize(11);
        aboutButton.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        aboutButton.setGravity(Gravity.CENTER);
        aboutButton.setPadding(dp(11), dp(10), dp(11), dp(10));
        aboutButton.setBackground(roundRect(Color.rgb(27, 43, 63), 22));
        aboutButton.setOnClickListener(v -> showAboutDialog());
        LinearLayout.LayoutParams aboutParams = new LinearLayout.LayoutParams(-2, dp(42));
        aboutParams.rightMargin = dp(8);
        topBar.addView(aboutButton, aboutParams);

        savedButton = new TextView(this);
        savedButton.setTextColor(Color.rgb(4, 25, 34));
        savedButton.setTextSize(11);
        savedButton.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        savedButton.setGravity(Gravity.CENTER);
        savedButton.setPadding(dp(11), dp(11), dp(11), dp(11));
        savedButton.setBackground(roundRect(ACCENT, 22));
        savedButton.setOnClickListener(v -> showSavedLinksDialog());
        topBar.addView(savedButton, new LinearLayout.LayoutParams(-2, dp(42)));
        updateSavedButton();
        root.addView(topBar, new LinearLayout.LayoutParams(-1, dp(58)));

        FrameLayout pageFrame = new FrameLayout(this);
        webView = new WebView(this);
        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setLoadWithOverviewMode(true);
        settings.setUseWideViewPort(true);
        settings.setJavaScriptCanOpenWindowsAutomatically(false);
        settings.setSupportMultipleWindows(false);
        settings.setAllowFileAccess(false);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        webView.setBackgroundColor(BG);

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView view, int newProgress) {
                progress.setProgress(newProgress);
                progress.setVisibility(newProgress >= 100 ? View.GONE : View.VISIBLE);
            }
        });
        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                String scheme = request.getUrl().getScheme();
                return !("https".equalsIgnoreCase(scheme) || "http".equalsIgnoreCase(scheme));
            }
        });

        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setMax(100);
        progress.setProgressTintList(android.content.res.ColorStateList.valueOf(ACCENT));
        progress.setBackgroundColor(Color.rgb(20, 35, 55));

        pageFrame.addView(webView, new FrameLayout.LayoutParams(-1, -1));
        FrameLayout.LayoutParams progressParams = new FrameLayout.LayoutParams(-1, dp(3), Gravity.TOP);
        pageFrame.addView(progress, progressParams);
        root.addView(topBar, new LinearLayout.LayoutParams(-1, dp(58)));
        root.addView(pageFrame, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);
        root.requestApplyInsets();

        if (savedInstanceState == null) webView.loadUrl(HOME);
        else webView.restoreState(savedInstanceState);
    }

    private void showAboutDialog() {
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(18), dp(8), dp(18), dp(4));

        TextView brand = new TextView(this);
        brand.setText("BYTEFORGE VPN USAGE");
        brand.setTextColor(ACCENT);
        brand.setTextSize(17);
        brand.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        content.addView(brand);

        TextView tagline = new TextView(this);
        tagline.setText("Premium VPN & Infrastructure Access");
        tagline.setTextColor(MUTED);
        tagline.setTextSize(12);
        tagline.setLetterSpacing(0.08f);
        LinearLayout.LayoutParams taglineParams = new LinearLayout.LayoutParams(-1, -2);
        taglineParams.topMargin = dp(5);
        taglineParams.bottomMargin = dp(18);
        content.addView(tagline, taglineParams);

        TextView founderLabel = formLabel("FOUNDER & DEVELOPER");
        content.addView(founderLabel);
        TextView founderName = new TextView(this);
        founderName.setText("Sahan Induwara");
        founderName.setTextColor(Color.WHITE);
        founderName.setTextSize(18);
        founderName.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        LinearLayout.LayoutParams nameParams = new LinearLayout.LayoutParams(-1, -2);
        nameParams.topMargin = dp(4);
        nameParams.bottomMargin = dp(16);
        content.addView(founderName, nameParams);

        TextView contactLabel = formLabel("CONTACT");
        content.addView(contactLabel);
        Button emailButton = actionButton("✉  " + EMAIL, Color.rgb(18, 48, 62), ACCENT);
        LinearLayout.LayoutParams emailParams = new LinearLayout.LayoutParams(-1, dp(46));
        emailParams.topMargin = dp(8);
        content.addView(emailButton, emailParams);
        emailButton.setOnClickListener(v -> openEmail());

        Button facebookButton = actionButton("f   Facebook Page", Color.rgb(18, 48, 62), Color.WHITE);
        LinearLayout.LayoutParams facebookParams = new LinearLayout.LayoutParams(-1, dp(46));
        facebookParams.topMargin = dp(8);
        content.addView(facebookButton, facebookParams);
        facebookButton.setOnClickListener(v -> openFacebook());

        TextView footer = new TextView(this);
        footer.setText("Thank you for using ByteForge VPN Usage.");
        footer.setTextColor(MUTED);
        footer.setTextSize(11);
        LinearLayout.LayoutParams footerParams = new LinearLayout.LayoutParams(-1, -2);
        footerParams.topMargin = dp(16);
        content.addView(footer, footerParams);

        new AlertDialog.Builder(this, AlertDialog.THEME_DEVICE_DEFAULT_DARK)
            .setTitle("About Us")
            .setView(content)
            .setPositiveButton("Close", (d, w) -> d.dismiss())
            .show();
    }

    private void openEmail() {
        try {
            Intent intent = new Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:" + EMAIL));
            intent.putExtra(Intent.EXTRA_SUBJECT, "ByteForge VPN Usage");
            startActivity(intent);
        } catch (Exception e) {
            Toast.makeText(this, "No email app is available.", Toast.LENGTH_SHORT).show();
        }
    }

    private void openFacebook() {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(FACEBOOK)));
        } catch (Exception e) {
            Toast.makeText(this, "Could not open Facebook link.", Toast.LENGTH_SHORT).show();
        }
    }

    private void updateSavedButton() {
        JSONArray links = readSavedLinks(false);
        int count = links == null ? 0 : links.length();
        savedButton.setText(String.format(Locale.US, "SAVED LINKS  %d", count));
    }

    private void showSavedLinksDialog() {
        JSONArray links = readSavedLinks(true);
        if (links == null) return;

        Dialog dialog = new Dialog(this);
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(18), dp(18), dp(18), dp(14));
        panel.setBackground(roundRect(Color.rgb(10, 22, 39), 22));

        TextView heading = new TextView(this);
        heading.setText("Saved VPN Links");
        heading.setTextColor(Color.WHITE);
        heading.setTextSize(20);
        heading.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        panel.addView(heading);

        TextView helper = new TextView(this);
        helper.setText("Encrypted on this phone only");
        helper.setTextColor(MUTED);
        helper.setTextSize(12);
        LinearLayout.LayoutParams helperParams = new LinearLayout.LayoutParams(-1, -2);
        helperParams.topMargin = dp(4);
        helperParams.bottomMargin = dp(14);
        panel.addView(helper, helperParams);

        ScrollView scroll = new ScrollView(this);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        if (links.length() == 0) {
            TextView empty = new TextView(this);
            empty.setText("No saved links yet. Add your first VPN link below.");
            empty.setTextColor(MUTED);
            empty.setTextSize(14);
            empty.setPadding(dp(4), dp(18), dp(4), dp(18));
            list.addView(empty);
        } else {
            for (int i = 0; i < links.length(); i++) {
                JSONObject item = links.optJSONObject(i);
                if (item == null) continue;
                final String name = item.optString("name", "VPN Link");
                final String link = item.optString("link", "");
                final int index = i;

                LinearLayout card = new LinearLayout(this);
                card.setOrientation(LinearLayout.VERTICAL);
                card.setPadding(dp(12), dp(11), dp(12), dp(10));
                card.setBackground(roundRect(CARD, 14));

                TextView nameView = new TextView(this);
                nameView.setText(name);
                nameView.setTextColor(Color.WHITE);
                nameView.setTextSize(15);
                nameView.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
                card.addView(nameView);

                TextView masked = new TextView(this);
                masked.setText(maskLink(link));
                masked.setTextColor(MUTED);
                masked.setTextSize(11);
                LinearLayout.LayoutParams maskParams = new LinearLayout.LayoutParams(-1, -2);
                maskParams.topMargin = dp(4);
                card.addView(masked, maskParams);

                LinearLayout actions = new LinearLayout(this);
                actions.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
                Button delete = actionButton("DELETE", Color.rgb(48, 36, 48), Color.rgb(255, 172, 181));
                Button use = actionButton("USE LINK", ACCENT, Color.rgb(4, 25, 34));
                LinearLayout.LayoutParams deleteParams = new LinearLayout.LayoutParams(-2, dp(40));
                deleteParams.leftMargin = dp(8);
                delete.setOnClickListener(v -> confirmDelete(index, name, dialog));
                actions.addView(delete, deleteParams);
                LinearLayout.LayoutParams useParams = new LinearLayout.LayoutParams(-2, dp(40));
                useParams.leftMargin = dp(8);
                use.setOnClickListener(v -> useSavedLink(link, dialog));
                actions.addView(use, useParams);
                LinearLayout.LayoutParams actionsParams = new LinearLayout.LayoutParams(-1, -2);
                actionsParams.topMargin = dp(8);
                card.addView(actions, actionsParams);

                LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(-1, -2);
                cardParams.bottomMargin = dp(9);
                list.addView(card, cardParams);
            }
        }
        scroll.addView(list);
        LinearLayout.LayoutParams scrollParams = new LinearLayout.LayoutParams(-1, dp(320));
        panel.addView(scroll, scrollParams);

        Button add = actionButton("+ ADD NEW LINK", ACCENT, Color.rgb(4, 25, 34));
        LinearLayout.LayoutParams addParams = new LinearLayout.LayoutParams(-1, dp(48));
        addParams.topMargin = dp(12);
        panel.addView(add, addParams);
        add.setOnClickListener(v -> {
            dialog.dismiss();
            showAddLinkDialog();
        });

        Button close = actionButton("CLOSE", Color.rgb(27, 43, 63), Color.WHITE);
        LinearLayout.LayoutParams closeParams = new LinearLayout.LayoutParams(-1, dp(44));
        closeParams.topMargin = dp(8);
        panel.addView(close, closeParams);
        close.setOnClickListener(v -> dialog.dismiss());

        dialog.setContentView(panel);
        dialog.show();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
            dialog.getWindow().setLayout(getResources().getDisplayMetrics().widthPixels - dp(28), -2);
        }
    }

    private void showAddLinkDialog() {
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(20), dp(8), dp(20), dp(4));

        form.addView(formLabel("Link name"));
        EditText nameInput = new EditText(this);
        nameInput.setSingleLine(true);
        nameInput.setTextColor(Color.WHITE);
        nameInput.setHintTextColor(MUTED);
        nameInput.setHint("e.g. Singapore Server");
        nameInput.setBackgroundTintList(android.content.res.ColorStateList.valueOf(ACCENT));
        form.addView(nameInput, new LinearLayout.LayoutParams(-1, dp(52)));

        TextView linkLabel = formLabel("VLESS / Trojan link");
        LinearLayout.LayoutParams labelParams = new LinearLayout.LayoutParams(-1, -2);
        labelParams.topMargin = dp(12);
        form.addView(linkLabel, labelParams);
        EditText linkInput = new EditText(this);
        linkInput.setSingleLine(true);
        linkInput.setTextColor(Color.WHITE);
        linkInput.setHintTextColor(MUTED);
        linkInput.setHint("Paste your full VPN link");
        linkInput.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_URI);
        linkInput.setBackgroundTintList(android.content.res.ColorStateList.valueOf(ACCENT));
        form.addView(linkInput, new LinearLayout.LayoutParams(-1, dp(56)));

        AlertDialog alert = new AlertDialog.Builder(this, AlertDialog.THEME_DEVICE_DEFAULT_DARK)
            .setTitle("Add VPN Link")
            .setView(form)
            .setNegativeButton("Cancel", (d, w) -> d.dismiss())
            .setPositiveButton("Save securely", null)
            .create();

        alert.setOnShowListener(ignored -> alert.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String name = nameInput.getText().toString().trim();
            String link = linkInput.getText().toString().trim();
            if (name.isEmpty()) {
                nameInput.setError("Enter a name");
                return;
            }
            String lower = link.toLowerCase(Locale.ROOT);
            if (!(lower.startsWith("vless://") || lower.startsWith("trojan://"))) {
                linkInput.setError("Link must start with vless:// or trojan://");
                return;
            }
            if (link.length() > 4096) {
                linkInput.setError("Link is too long");
                return;
            }
            JSONArray saved = readSavedLinks(true);
            if (saved == null) return;
            if (saved.length() >= 50) {
                Toast.makeText(this, "Maximum 50 links reached. Delete one first.", Toast.LENGTH_LONG).show();
                return;
            }
            JSONObject item = new JSONObject();
            try {
                item.put("name", name);
                item.put("link", link);
                item.put("createdAt", System.currentTimeMillis());
                saved.put(item);
            } catch (Exception e) {
                Toast.makeText(this, "Could not prepare this link.", Toast.LENGTH_SHORT).show();
                return;
            }
            if (writeSavedLinks(saved)) {
                alert.dismiss();
                updateSavedButton();
                Toast.makeText(this, "Link saved securely on this phone.", Toast.LENGTH_LONG).show();
                showSavedLinksDialog();
            }
        }));
        alert.show();
    }

    private void confirmDelete(int index, String name, Dialog parent) {
        new AlertDialog.Builder(this, AlertDialog.THEME_DEVICE_DEFAULT_DARK)
            .setTitle("Delete saved link?")
            .setMessage("Remove '" + name + "' from this phone?")
            .setNegativeButton("Cancel", (d, w) -> d.dismiss())
            .setPositiveButton("Delete", (d, w) -> {
                JSONArray saved = readSavedLinks(true);
                if (saved == null || index < 0 || index >= saved.length()) return;
                JSONArray updated = new JSONArray();
                for (int i = 0; i < saved.length(); i++) {
                    if (i != index) updated.put(saved.opt(i));
                }
                if (writeSavedLinks(updated)) {
                    parent.dismiss();
                    updateSavedButton();
                    showSavedLinksDialog();
                    Toast.makeText(this, "Saved link deleted.", Toast.LENGTH_SHORT).show();
                }
            })
            .show();
    }

    private void useSavedLink(String link, Dialog dialog) {
        dialog.dismiss();
        String quoted = JSONObject.quote(link);
        String script =
            "(function(){" +
            "var e=Array.from(document.querySelectorAll('input,textarea')).find(function(x){" +
            "var p=(x.placeholder||'').toLowerCase();" +
            "return p.indexOf('vless://')>=0 || p.indexOf('trojan://')>=0;});" +
            "if(!e)return false;" +
            "var p=Object.getPrototypeOf(e),d=null;" +
            "while(p&&!d){d=Object.getOwnPropertyDescriptor(p,'value');p=Object.getPrototypeOf(p);}" +
            "if(d&&d.set)d.set.call(e," + quoted + ");else e.value=" + quoted + ";" +
            "e.dispatchEvent(new Event('input',{bubbles:true}));" +
            "e.dispatchEvent(new Event('change',{bubbles:true}));return true;" +
            "})()";
        webView.evaluateJavascript(script, result -> {
            if ("true".equals(result)) {
                Toast.makeText(this, "Link added to the VPN field. Tap CHECK MY USAGE.", Toast.LENGTH_LONG).show();
            } else {
                copyToClipboard(link);
                Toast.makeText(this, "Link copied. Paste it into the VPN link field.", Toast.LENGTH_LONG).show();
            }
        });
    }

    private JSONArray readSavedLinks(boolean showError) {
        String encrypted = getSharedPreferences(PREFS, MODE_PRIVATE).getString(VAULT_KEY, null);
        if (encrypted == null) return new JSONArray();
        try {
            byte[] data = Base64.decode(encrypted, Base64.NO_WRAP);
            ByteBuffer buffer = ByteBuffer.wrap(data);
            byte[] iv = new byte[12];
            buffer.get(iv);
            byte[] ciphertext = new byte[buffer.remaining()];
            buffer.get(ciphertext);

            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, getVaultKey(), new GCMParameterSpec(128, iv));
            cipher.updateAAD(AAD.getBytes(StandardCharsets.UTF_8));
            return new JSONArray(new String(cipher.doFinal(ciphertext), StandardCharsets.UTF_8));
        } catch (Exception e) {
            if (showError) Toast.makeText(this, "Could not unlock saved links. Data was not overwritten.", Toast.LENGTH_LONG).show();
            return null;
        }
    }

    private boolean writeSavedLinks(JSONArray links) {
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, getVaultKey());
            cipher.updateAAD(AAD.getBytes(StandardCharsets.UTF_8));
            byte[] iv = cipher.getIV();
            byte[] ciphertext = cipher.doFinal(links.toString().getBytes(StandardCharsets.UTF_8));
            ByteBuffer output = ByteBuffer.allocate(iv.length + ciphertext.length);
            output.put(iv);
            output.put(ciphertext);
            String encoded = Base64.encodeToString(output.array(), Base64.NO_WRAP);
            boolean success = getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                .putString(VAULT_KEY, encoded).commit();
            if (!success) throw new IllegalStateException("Storage write failed");
            return true;
        } catch (Exception e) {
            Toast.makeText(this, "Could not securely save this link.", Toast.LENGTH_LONG).show();
            return false;
        }
    }

    private SecretKey getVaultKey() throws Exception {
        KeyStore keyStore = KeyStore.getInstance("AndroidKeyStore");
        keyStore.load(null);
        if (keyStore.containsAlias(KEY_ALIAS)) {
            return (SecretKey) keyStore.getKey(KEY_ALIAS, null);
        }
        KeyGenerator generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        generator.init(new KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)
            .build());
        return generator.generateKey();
    }

    private void copyToClipboard(String link) {
        ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        clipboard.setPrimaryClip(ClipData.newPlainText("VPN link", link));
    }

    private String maskLink(String link) {
        int at = link.indexOf('@');
        int scheme = link.indexOf("://");
        if (at >= 0 && scheme >= 0 && at + 1 < link.length()) {
            return link.substring(0, scheme + 3) + "••••••••@" + link.substring(at + 1);
        }
        return link.length() > 24 ? link.substring(0, 20) + "…" : link;
    }

    private TextView formLabel(String text) {
        TextView label = new TextView(this);
        label.setText(text);
        label.setTextColor(MUTED);
        label.setTextSize(12);
        return label;
    }

    private Button actionButton(String text, int background, int foreground) {
        Button button = new Button(this);
        button.setText(text);
        button.setTextSize(11);
        button.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        button.setAllCaps(false);
        button.setTextColor(foreground);
        button.setMinHeight(dp(40));
        button.setMinimumHeight(dp(40));
        button.setPadding(dp(13), 0, dp(13), 0);
        button.setBackground(roundRect(background, 12));
        return button;
    }

    private GradientDrawable roundRect(int color, int radius) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(radius));
        return drawable;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        if (webView != null) webView.saveState(outState);
        super.onSaveInstanceState(outState);
    }

    @Override
    public void onBackPressed() {
        if (webView != null && webView.canGoBack()) webView.goBack();
        else super.onBackPressed();
    }

    @Override
    protected void onDestroy() {
        if (webView != null) {
            webView.stopLoading();
            webView.destroy();
            webView = null;
        }
        super.onDestroy();
    }
}
