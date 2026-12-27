package com.einnahme.tracker;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import javax.crypto.AEADBadTagException;
import javax.crypto.Cipher;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * Password based encryption for backups and the app lock. Same format as the iOS app and the web UI:
 * key = PBKDF2-HMAC-SHA256(password, salt, iterations, 32 bytes), cipher = AES-256-GCM (12-byte IV, 16-byte tag appended).
 * The web UI passes the password as lowercase hex of its UTF-8 bytes, so every platform hashes the same ASCII text.
 */
final class Crypto {
    private Crypto() {
    }

    static final class BadPassword extends Exception {
    }

    static byte[] key(String password, String saltB64, int iterations) throws Exception {
        if (iterations < 1000 || iterations > 5_000_000) throw new IllegalArgumentException("iterations");
        PBEKeySpec spec = new PBEKeySpec(password.toCharArray(), Base64.getDecoder().decode(saltB64), iterations, 256);
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
        } finally {
            spec.clearPassword();
        }
    }

    static String kdf(String password, String saltB64, int iterations) throws Exception {
        return Base64.getEncoder().encodeToString(key(password, saltB64, iterations));
    }

    static String seal(String password, String saltB64, String ivB64, int iterations, String text) throws Exception {
        Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(key(password, saltB64, iterations), "AES"),
                new GCMParameterSpec(128, Base64.getDecoder().decode(ivB64)));
        return Base64.getEncoder().encodeToString(c.doFinal(text.getBytes(StandardCharsets.UTF_8)));
    }

    static String open(String password, String saltB64, String ivB64, int iterations, String dataB64) throws Exception {
        Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.DECRYPT_MODE, new SecretKeySpec(key(password, saltB64, iterations), "AES"),
                new GCMParameterSpec(128, Base64.getDecoder().decode(ivB64)));
        try {
            return new String(c.doFinal(Base64.getDecoder().decode(dataB64)), StandardCharsets.UTF_8);
        } catch (AEADBadTagException e) {
            throw new BadPassword();
        }
    }
}
