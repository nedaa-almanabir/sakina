package com.zad.almoslem;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;

import androidx.core.content.FileProvider;

import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;

/**
 * فحص التحديث داخل التطبيق: يقرأ version.json من موقع التطبيق، يقارن versionCode
 * بالنسخة المثبتة، ويعرض نافذة عربية فيها «تحديث الآن» و«لاحقًا».
 *
 * الاستخدام: Updater.checkAndPrompt(this) داخل onCreate بعد super.onCreate.
 * المطلوب في AndroidManifest:
 *   <uses-permission android:name="android.permission.REQUEST_INSTALL_PACKAGES" />
 *   <provider android:name="androidx.core.content.FileProvider"
 *       android:authorities="${applicationId}.files" android:exported="false"
 *       android:grantUriPermissions="true">
 *       <meta-data android:name="android.support.FILE_PROVIDER_PATHS"
 *           android:resource="@xml/file_paths" />
 *   </provider>
 * وملف res/xml/file_paths.xml فيه: <paths><cache-path name="updates" path="updates/"/></paths>
 */
public final class Updater {
    /** غيّر هذا لكل تطبيق. */
    private static final String VERSION_URL = "https://nedaa-almanabir.github.io/sakina/version.json";

    public static void checkAndPrompt(final Activity act) {
        new Thread(() -> {
            try {
                HttpURLConnection c = (HttpURLConnection) new URL(VERSION_URL).openConnection();
                c.setConnectTimeout(10000);
                c.setReadTimeout(10000);
                c.setRequestProperty("Cache-Control", "no-cache");
                if (c.getResponseCode() != 200) return;
                InputStream in = c.getInputStream();
                java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
                byte[] b = new byte[8192];
                int n;
                while ((n = in.read(b)) > 0) bo.write(b, 0, n);
                in.close();
                c.disconnect();
                JSONObject j = new JSONObject(new String(bo.toByteArray(), "UTF-8"));
                final int code = j.optInt("versionCode", 0);
                final String name = j.optString("versionName", "");
                final String url = j.optString("apkUrl", j.optString("url", ""));
                final String sha = j.optString("sha256", "");
                final long size = j.optLong("sizeBytes", j.optLong("size", 0));
                final String notes = j.optString("notes", "");
                int cur = act.getPackageManager().getPackageInfo(act.getPackageName(), 0).versionCode;
                if (code <= cur || url.isEmpty()) return;
                act.runOnUiThread(() -> {
                    if (act.isFinishing()) return;
                    new AlertDialog.Builder(act)
                            .setTitle("يتوفر إصدار جديد (" + name + ")")
                            .setMessage(notes.isEmpty() ? "يمكنك تحديث التطبيق الآن." : notes)
                            .setPositiveButton("تحديث الآن", (d, w) -> downloadAndInstall(act, url, sha, size))
                            .setNegativeButton("لاحقًا", null)
                            .show();
                });
            } catch (Exception ignored) {
                // بلا إنترنت أو الملف غير متاح: لا شيء يحدث، ولا إزعاج للمستخدم.
            }
        }, "update-check").start();
    }

    private static void downloadAndInstall(final Activity act, final String url, final String sha, final long size) {
        new Thread(() -> {
            try {
                File dir = new File(act.getCacheDir(), "updates");
                if (!dir.exists()) dir.mkdirs();
                File out = new File(dir, "update.apk");
                HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
                c.setConnectTimeout(15000);
                c.setReadTimeout(30000);
                if (c.getResponseCode() != 200) throw new Exception("HTTP " + c.getResponseCode());
                InputStream in = c.getInputStream();
                FileOutputStream fos = new FileOutputStream(out);
                MessageDigest md = MessageDigest.getInstance("SHA-256");
                byte[] b = new byte[65536];
                int n;
                while ((n = in.read(b)) > 0) { fos.write(b, 0, n); md.update(b, 0, n); }
                fos.getFD().sync();
                fos.close();
                in.close();
                c.disconnect();
                if (size > 0 && out.length() != size) throw new Exception("size");
                if (sha.length() == 64) {
                    StringBuilder sb = new StringBuilder();
                    for (byte x : md.digest()) sb.append(String.format("%02x", x));
                    if (!sb.toString().equalsIgnoreCase(sha)) throw new Exception("hash");
                }
                act.runOnUiThread(() -> install(act, out));
            } catch (Exception e) {
                act.runOnUiThread(() -> new AlertDialog.Builder(act)
                        .setTitle("تعذّر التحديث")
                        .setMessage("تحقق من الاتصال وحاول مرة أخرى، أو نزّل النسخة من صفحة التطبيق.")
                        .setPositiveButton("حسنًا", null).show());
            }
        }, "update-download").start();
    }

    private static void install(Activity act, File apk) {
        try {
            if (Build.VERSION.SDK_INT >= 26 && !act.getPackageManager().canRequestPackageInstalls()) {
                Intent s = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:" + act.getPackageName()));
                act.startActivity(s);
                return;
            }
            Uri u = FileProvider.getUriForFile(act, act.getPackageName() + ".files", apk);
            Intent i = new Intent(Intent.ACTION_VIEW)
                    .setDataAndType(u, "application/vnd.android.package-archive")
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            act.startActivity(i);
        } catch (Exception e) {
            new AlertDialog.Builder(act).setTitle("تعذّر فتح المثبّت")
                    .setMessage("نزّل النسخة الجديدة من صفحة التطبيق.").setPositiveButton("حسنًا", null).show();
        }
    }
}
