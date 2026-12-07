package com.zad.almoslem;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/**
 * Reads a small version.json published next to the download page and, when it
 * announces a newer build, offers it in a plain dialog with a download button.
 *
 * Everything here is best effort: the check runs on a worker thread with short
 * timeouts, and any problem (no internet, DNS failure, slow server, missing or
 * malformed file) simply ends the check without a dialog, a toast or a log
 * message the user would see.
 */
public final class UpdateChecker {
    static final String VERSION_URL = "https://nedaa-almanabir.github.io/sakina/version.json";
    static final String DOWNLOAD_PAGE = "https://nedaa-almanabir.github.io/sakina/";
    private static final String PREFS = "zad_update";
    private static final String TAG = "ZadUpdate";
    private static final int CONNECT_TIMEOUT_MS = 3000;
    private static final int READ_TIMEOUT_MS = 4000;
    private static final int MAX_BYTES = 32 * 1024;
    private static volatile boolean started = false;

    static final class Version {
        final int code;
        final String name;
        final String page;
        final String notes;

        Version(int code, String name, String page, String notes) {
            this.code = code;
            this.name = name == null ? "" : name;
            this.page = page == null ? "" : page;
            this.notes = notes == null ? "" : notes;
        }
    }

    private UpdateChecker() {}

    /** Fetches and parses the version document. Returns null when anything is off. */
    static Version fetch(String address) {
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(address).openConnection();
            connection.setConnectTimeout(CONNECT_TIMEOUT_MS);
            connection.setReadTimeout(READ_TIMEOUT_MS);
            connection.setInstanceFollowRedirects(true);
            connection.setUseCaches(false);
            connection.setRequestProperty("User-Agent", "ZadAlmoslem Android update check");
            connection.setRequestProperty("Accept", "application/json");
            if (connection.getResponseCode() != HttpURLConnection.HTTP_OK) return null;
            ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            try (InputStream input = connection.getInputStream()) {
                byte[] chunk = new byte[4096];
                int count;
                while ((count = input.read(chunk)) != -1) {
                    buffer.write(chunk, 0, count);
                    if (buffer.size() > MAX_BYTES) return null;
                }
            }
            JSONObject json = new JSONObject(new String(buffer.toByteArray(), StandardCharsets.UTF_8));
            int versionCode = json.optInt("versionCode", 0);
            if (versionCode <= 0) return null;
            String page = json.optString("downloadPage", DOWNLOAD_PAGE);
            if (page == null || !page.startsWith("https://")) page = DOWNLOAD_PAGE;
            return new Version(versionCode, json.optString("versionName", ""), page,
                    json.optString("notes", ""));
        } catch (Throwable ignored) {
            return null;
        } finally {
            if (connection != null) {
                try { connection.disconnect(); } catch (Exception ignored) {}
            }
        }
    }

    static long installedVersionCode(Context context) {
        try {
            PackageInfo info = context.getPackageManager()
                    .getPackageInfo(context.getPackageName(), 0);
            if (info == null) return 0L;
            return android.os.Build.VERSION.SDK_INT >= 28
                    ? info.getLongVersionCode() : info.versionCode;
        } catch (Exception ignored) {
            return 0L;
        }
    }

    /** Called once from the launcher screen; never blocks or interrupts the user. */
    public static void checkOnStart(final Activity activity) {
        if (activity == null || started) return;
        started = true;
        final Context app = activity.getApplicationContext();
        try {
            new Thread(() -> {
                final Version latest = fetch(VERSION_URL);
                if (latest == null) return;
                if (latest.code <= installedVersionCode(app)) return;
                SharedPreferences prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
                if (prefs.getInt("dismissed_version", 0) >= latest.code) return;
                new Handler(Looper.getMainLooper()).post(() -> show(activity, latest));
            }, "zad-update-check").start();
        } catch (Throwable ignored) {
            // A refused thread start must not affect the home screen either.
        }
    }

    private static void show(final Activity activity, final Version latest) {
        try {
            if (activity.isFinishing() || activity.isDestroyed()) return;
            StringBuilder message = new StringBuilder("إصدار جديد من نداء متاح الآن");
            if (latest.name.length() > 0) message.append(" (").append(latest.name).append(")");
            message.append(". التحديث يُثبَّت فوق النسخة الحالية ويحافظ على إعداداتك.");
            if (latest.notes.length() > 0) message.append("\n\n").append(latest.notes);
            new AlertDialog.Builder(activity)
                    .setTitle("تحديث نداء")
                    .setMessage(message.toString())
                    .setPositiveButton("تحميل التحديث",
                            (dialog, which) -> openPage(activity, latest.page))
                    .setNegativeButton("لاحقًا", (dialog, which) -> activity
                            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                            .edit().putInt("dismissed_version", latest.code).apply())
                    .setCancelable(true)
                    .show();
        } catch (Throwable ignored) {
            // Never let an update prompt break the home screen.
        }
    }

    private static void openPage(Activity activity, String page) {
        try {
            activity.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(page)));
        } catch (Throwable error) {
            android.util.Log.w(TAG, "Could not open the download page", error);
        }
    }
}
