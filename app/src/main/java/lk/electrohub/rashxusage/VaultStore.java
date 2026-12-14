package lk.electrohub.rashxusage;

import android.content.Context;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import org.json.JSONArray;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

final class VaultStore {
    static final String PREFS = "rashx_subscription_vault";
    static final String LINKS_KEY = "encrypted_links";
    static final String HISTORY_KEY = "encrypted_history";
    private static final String KEY_ALIAS = "RashXSubscriptionVaultKeyV1";
    private static final String LINKS_AAD = "RashXSubscriptions:v1";
    private static final String HISTORY_AAD = "RashXUsageHistory:v1";

    private VaultStore() {}

    static JSONArray readLinks(Context context) {
        return readArray(context, LINKS_KEY, LINKS_AAD);
    }

    static boolean writeLinks(Context context, JSONArray array) {
        return writeArray(context, LINKS_KEY, LINKS_AAD, array);
    }

    static JSONArray readHistory(Context context) {
        return readArray(context, HISTORY_KEY, HISTORY_AAD);
    }

    static boolean writeHistory(Context context, JSONArray array) {
        return writeArray(context, HISTORY_KEY, HISTORY_AAD, array);
    }

    static JSONArray readArray(Context context, String preferenceKey, String aad) {
        String encoded = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(preferenceKey, null);
        if (encoded == null) return new JSONArray();
        try {
            byte[] data = Base64.decode(encoded, Base64.NO_WRAP);
            if (data.length < 29) return null;
            ByteBuffer buffer = ByteBuffer.wrap(data);
            byte[] iv = new byte[12];
            buffer.get(iv);
            byte[] encrypted = new byte[buffer.remaining()];
            buffer.get(encrypted);

            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, getKey(), new GCMParameterSpec(128, iv));
            cipher.updateAAD(aad.getBytes(StandardCharsets.UTF_8));
            return new JSONArray(new String(cipher.doFinal(encrypted), StandardCharsets.UTF_8));
        } catch (Exception e) {
            return null;
        }
    }

    static boolean writeArray(Context context, String preferenceKey, String aad, JSONArray array) {
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, getKey());
            cipher.updateAAD(aad.getBytes(StandardCharsets.UTF_8));
            byte[] iv = cipher.getIV();
            byte[] encrypted = cipher.doFinal(array.toString().getBytes(StandardCharsets.UTF_8));
            ByteBuffer output = ByteBuffer.allocate(iv.length + encrypted.length);
            output.put(iv);
            output.put(encrypted);
            return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString(preferenceKey, Base64.encodeToString(output.array(), Base64.NO_WRAP))
                .commit();
        } catch (Exception e) {
            return false;
        }
    }

    private static SecretKey getKey() throws Exception {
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
}
