package com.zad.almoslem;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import java.security.KeyStore;
import java.security.MessageDigest;
import java.security.SecureRandom;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * Private storage for the publishing panel.
 *
 * The GitHub token and the passcode never touch plain SharedPreferences: values are
 * encrypted with an AES-GCM key that lives in the Android keystore and cannot be
 * exported, and the passcode itself is only stored as a salted PBKDF2 hash.
 */
final class AdminStore {
    private static final String PREFS = "zad_admin";
    private static final String KEY_ALIAS = "zad_admin_key";
    static final String KEY_TOKEN = "github_token";
    static final String KEY_PASS_HASH = "pass_hash";
    static final String KEY_PASS_SALT = "pass_salt";
    static final String KEY_PENDING = "pending_sermon";
    static final String KEY_DRAFT = "draft_sermon";
    static final String KEY_AUTHOR = "author_name";

    private AdminStore() {}

    static SharedPreferences prefs(Context context) {
        return context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    private static SecretKey key() throws Exception {
        KeyStore store = KeyStore.getInstance("AndroidKeyStore");
        store.load(null);
        if (store.containsAlias(KEY_ALIAS)) return (SecretKey) store.getKey(KEY_ALIAS, null);
        KeyGenerator generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        generator.init(new KeyGenParameterSpec.Builder(KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build());
        return generator.generateKey();
    }

    static String encrypt(Context context, String plain) {
        if (plain == null) return null;
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, key());
            byte[] encrypted = cipher.doFinal(plain.getBytes("UTF-8"));
            return Base64.encodeToString(cipher.getIV(), Base64.NO_WRAP) + ":"
                    + Base64.encodeToString(encrypted, Base64.NO_WRAP);
        } catch (Exception error) {
            return null;
        }
    }

    static String decrypt(Context context, String stored) {
        if (stored == null || !stored.contains(":")) return null;
        try {
            String[] parts = stored.split(":", 2);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key(),
                    new GCMParameterSpec(128, Base64.decode(parts[0], Base64.NO_WRAP)));
            return new String(cipher.doFinal(Base64.decode(parts[1], Base64.NO_WRAP)), "UTF-8");
        } catch (Exception error) {
            return null;
        }
    }

    static void putSecret(Context context, String name, String value) {
        prefs(context).edit().putString(name, encrypt(context, value)).apply();
    }

    static String getSecret(Context context, String name) {
        return decrypt(context, prefs(context).getString(name, null));
    }

    static void clearSecret(Context context, String name) {
        prefs(context).edit().remove(name).apply();
    }

    // ---- passcode -------------------------------------------------------

    static boolean hasPasscode(Context context) {
        return prefs(context).getString(KEY_PASS_HASH, null) != null;
    }

    static void setPasscode(Context context, String passcode) {
        try {
            byte[] salt = new byte[16];
            new SecureRandom().nextBytes(salt);
            prefs(context).edit()
                    .putString(KEY_PASS_SALT, Base64.encodeToString(salt, Base64.NO_WRAP))
                    .putString(KEY_PASS_HASH, hash(passcode, salt))
                    .apply();
        } catch (Exception ignored) {}
    }

    static boolean checkPasscode(Context context, String passcode) {
        try {
            String storedSalt = prefs(context).getString(KEY_PASS_SALT, null);
            String storedHash = prefs(context).getString(KEY_PASS_HASH, null);
            if (storedSalt == null || storedHash == null) return false;
            byte[] salt = Base64.decode(storedSalt, Base64.NO_WRAP);
            return MessageDigest.isEqual(storedHash.getBytes("UTF-8"), hash(passcode, salt).getBytes("UTF-8"));
        } catch (Exception error) {
            return false;
        }
    }

    private static String hash(String passcode, byte[] salt) throws Exception {
        PBEKeySpec spec = new PBEKeySpec(passcode.toCharArray(), salt, 120000, 256);
        byte[] raw = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1").generateSecret(spec).getEncoded();
        return Base64.encodeToString(raw, Base64.NO_WRAP);
    }

    // ---- passcode attempt throttling -------------------------------------

    private static final String KEY_FAILURES = "pass_failures";
    private static final String KEY_LOCK_UNTIL = "pass_lock_until";

    /** How long the next attempt must wait, in milliseconds. Zero means "try now". */
    static long lockRemaining(Context context) {
        long until = prefs(context).getLong(KEY_LOCK_UNTIL, 0L);
        return Math.max(0L, until - System.currentTimeMillis());
    }

    static void recordWrongPasscode(Context context) {
        int failures = prefs(context).getInt(KEY_FAILURES, 0) + 1;
        long lockFor = 0L;
        if (failures >= 3) {
            // 30s, 1m, 2m, 4m ... capped at 15 minutes.
            long step = 30000L * (1L << Math.min(failures - 3, 5));
            lockFor = Math.min(step, 15L * 60L * 1000L);
        }
        prefs(context).edit()
                .putInt(KEY_FAILURES, failures)
                .putLong(KEY_LOCK_UNTIL, System.currentTimeMillis() + lockFor)
                .apply();
    }

    static int wrongPasscodeCount(Context context) {
        return prefs(context).getInt(KEY_FAILURES, 0);
    }

    static void clearWrongPasscodes(Context context) {
        prefs(context).edit().remove(KEY_FAILURES).remove(KEY_LOCK_UNTIL).apply();
    }

    // ---- drafts and pending publishes ------------------------------------

    static void saveDraft(Context context, String json) {
        prefs(context).edit().putString(KEY_DRAFT, json).apply();
    }

    static String draft(Context context) {
        return prefs(context).getString(KEY_DRAFT, null);
    }

    static void savePending(Context context, String json) {
        prefs(context).edit().putString(KEY_PENDING, json).apply();
    }

    static String pending(Context context) {
        return prefs(context).getString(KEY_PENDING, null);
    }

    static void clearPending(Context context) {
        prefs(context).edit().remove(KEY_PENDING).apply();
    }
}
