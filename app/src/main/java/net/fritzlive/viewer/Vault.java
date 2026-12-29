package net.fritzlive.viewer;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/** Speichert das FRITZ!Box-Passwort verschlüsselt (AES-GCM, Schlüssel im Android-Keystore). */
final class Vault {
    private static final String PREFS = "viewer";
    private static final String KEY = "pw_enc";
    private static final String ALIAS = "fritzlive_pw";
    private static final String TRANSFORM = "AES/GCM/NoPadding";

    private Vault() {}

    static boolean has(Context c) {
        String v = prefs(c).getString(KEY, null);
        return v != null && !v.isEmpty();
    }

    static void save(Context c, String password) {
        if (password == null || password.isEmpty()) return;
        try {
            SecretKey k = key();
            Cipher ci = Cipher.getInstance(TRANSFORM);
            ci.init(Cipher.ENCRYPT_MODE, k);
            byte[] enc = ci.doFinal(password.getBytes(StandardCharsets.UTF_8));
            byte[] iv = ci.getIV();
            byte[] out = new byte[iv.length + enc.length];
            System.arraycopy(iv, 0, out, 0, iv.length);
            System.arraycopy(enc, 0, out, iv.length, enc.length);
            prefs(c).edit().putString(KEY, Base64.encodeToString(out, Base64.NO_WRAP)).apply();
        } catch (Exception e) {
            prefs(c).edit().remove(KEY).apply();
        }
    }

    static String load(Context c) {
        String v = prefs(c).getString(KEY, null);
        if (v == null || v.isEmpty()) return "";
        try {
            byte[] all = Base64.decode(v, Base64.NO_WRAP);
            if (all.length < 13) return "";
            byte[] iv = new byte[12];
            System.arraycopy(all, 0, iv, 0, 12);
            Cipher ci = Cipher.getInstance(TRANSFORM);
            ci.init(Cipher.DECRYPT_MODE, key(), new GCMParameterSpec(128, iv));
            byte[] plain = ci.doFinal(all, 12, all.length - 12);
            return new String(plain, StandardCharsets.UTF_8);
        } catch (Exception e) {
            return "";
        }
    }

    static void clear(Context c) {
        prefs(c).edit().remove(KEY).apply();
    }

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    private static SecretKey key() throws Exception {
        KeyStore ks = KeyStore.getInstance("AndroidKeyStore");
        ks.load(null);
        if (ks.containsAlias(ALIAS)) return (SecretKey) ks.getKey(ALIAS, null);
        KeyGenerator kg = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        kg.init(new KeyGenParameterSpec.Builder(ALIAS,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build());
        return kg.generateKey();
    }
}
