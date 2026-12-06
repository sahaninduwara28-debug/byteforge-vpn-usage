package lk.electrohub.byteforgevpnusage;

import android.os.Build;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Arrays;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;

final class EncryptedBackup {
    private static final byte[] MAGIC = new byte[]{'B','F','G','B','K','P','1',0};
    private static final int ITERATIONS = 310000;
    private static final int SALT_LENGTH = 16;
    private static final int IV_LENGTH = 12;
    private static final int KEY_BITS = 256;

    private EncryptedBackup() {}

    static byte[] encrypt(String json, char[] password) throws Exception {
        if (password == null || password.length < 10) {
            throw new IllegalArgumentException("Use a backup password with at least 10 characters.");
        }
        byte[] salt = new byte[SALT_LENGTH];
        new SecureRandom().nextBytes(salt);
        byte algorithm = (byte) (Build.VERSION.SDK_INT >= 26 ? 2 : 1);
        SecretKey key = derive(password, salt, algorithm);

        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, key);
        cipher.updateAAD(MAGIC);
        byte[] iv = cipher.getIV();
        byte[] encrypted = cipher.doFinal(json.getBytes(StandardCharsets.UTF_8));

        ByteBuffer output = ByteBuffer.allocate(MAGIC.length + 1 + 4 + SALT_LENGTH + IV_LENGTH + encrypted.length);
        output.put(MAGIC);
        output.put(algorithm);
        output.putInt(ITERATIONS);
        output.put(salt);
        output.put(iv);
        output.put(encrypted);
        return output.array();
    }

    static String decrypt(byte[] backup, char[] password) throws Exception {
        if (backup == null || backup.length < MAGIC.length + 1 + 4 + SALT_LENGTH + IV_LENGTH + 16) {
            throw new IllegalArgumentException("This file is not a valid ByteForge backup.");
        }
        ByteBuffer input = ByteBuffer.wrap(backup);
        byte[] magic = new byte[MAGIC.length];
        input.get(magic);
        if (!Arrays.equals(magic, MAGIC)) {
            throw new IllegalArgumentException("Unsupported backup format.");
        }
        byte algorithm = input.get();
        int iterations = input.getInt();
        if (iterations < 100000 || iterations > 1000000) {
            throw new IllegalArgumentException("Invalid backup parameters.");
        }
        byte[] salt = new byte[SALT_LENGTH];
        input.get(salt);
        byte[] iv = new byte[IV_LENGTH];
        input.get(iv);
        byte[] encrypted = new byte[input.remaining()];
        input.get(encrypted);

        SecretKey key = derive(password, salt, algorithm, iterations);
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(128, iv));
        cipher.updateAAD(MAGIC);
        return new String(cipher.doFinal(encrypted), StandardCharsets.UTF_8);
    }

    private static SecretKey derive(char[] password, byte[] salt, byte algorithm) throws Exception {
        return derive(password, salt, algorithm, ITERATIONS);
    }

    private static SecretKey derive(char[] password, byte[] salt, byte algorithm, int iterations) throws Exception {
        String factory = algorithm == 2 ? "PBKDF2WithHmacSHA256" : "PBKDF2WithHmacSHA1";
        PBEKeySpec spec = new PBEKeySpec(password, salt, iterations, KEY_BITS);
        try {
            SecretKeyFactory secretKeyFactory = SecretKeyFactory.getInstance(factory);
            byte[] derived = secretKeyFactory.generateSecret(spec).getEncoded();
            return new SecretKeySpec(derived, "AES");
        } finally {
            spec.clearPassword();
        }
    }
}
