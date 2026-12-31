package com.litestrike.mobile;

import android.content.Context;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import org.json.JSONObject;

import java.nio.charset.StandardCharsets;
import java.security.KeyStore;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/** Encrypts session tokens with an AES key protected by Android Keystore. */
public final class AuthSessionStore {
    private static final String PREFS = "litestrike_auth";
    private static final String ITEM = "encrypted_session";
    private static final String ALIAS = "litestrike_auth_key_v1";

    private AuthSessionStore() {}

    public static void save(Context context, String access, String refresh, String userId)
            throws Exception {
        JSONObject data = new JSONObject();
        data.put("access", access);
        data.put("refresh", refresh);
        data.put("user_id", userId);

        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, key());
        byte[] ciphertext = cipher.doFinal(data.toString().getBytes(StandardCharsets.UTF_8));
        String iv = Base64.encodeToString(cipher.getIV(), Base64.NO_WRAP);
        String payload = Base64.encodeToString(ciphertext, Base64.NO_WRAP);
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putString(ITEM, iv + "." + payload).apply();
    }

    public static Session load(Context context) throws Exception {
        String value = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getString(ITEM, null);
        if (value == null) return null;
        String[] parts = value.split("\\.", 2);
        if (parts.length != 2) {
            clear(context);
            return null;
        }

        byte[] iv = Base64.decode(parts[0], Base64.NO_WRAP);
        byte[] payload = Base64.decode(parts[1], Base64.NO_WRAP);
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE, key(), new GCMParameterSpec(128, iv));
        JSONObject data = new JSONObject(new String(
                cipher.doFinal(payload), StandardCharsets.UTF_8));
        return new Session(data.getString("access"), data.getString("refresh"),
                data.getString("user_id"));
    }

    public static void clear(Context context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().remove(ITEM).apply();
    }

    private static SecretKey key() throws Exception {
        KeyStore store = KeyStore.getInstance("AndroidKeyStore");
        store.load(null);
        if (store.containsAlias(ALIAS)) return (SecretKey) store.getKey(ALIAS, null);

        KeyGenerator generator = KeyGenerator.getInstance(
                KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        generator.init(new KeyGenParameterSpec.Builder(ALIAS,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build());
        return generator.generateKey();
    }

    public static final class Session {
        public final String accessToken;
        public final String refreshToken;
        public final String userId;
        Session(String access, String refresh, String id) {
            accessToken = access;
            refreshToken = refresh;
            userId = id;
        }
    }
}
