package com.zad.almoslem;

import android.content.Context;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;

/**
 * The tafsir that ships inside the app.
 *
 * Text: Tafsir al-Jalalayn (تفسير الجلالين) by Jalal al-Din al-Mahalli (d. 864 AH) and
 * Jalal al-Din al-Suyuti (d. 911 AH). Both died more than five centuries ago, so the
 * work is in the public domain. The digital transcription comes from the tafsir_api
 * dataset, published under the MIT licence.
 *
 * Bundled, never fetched: it has to work with no data connection.
 */
final class TafsirStore {
    private static final String ASSET = "tafsir_jalalayn.json";
    private static JSONObject cache;

    private TafsirStore() {}

    /** Blocking; call from a background thread. */
    static String get(Context context, int surah, int ayah) {
        try {
            if (cache == null) cache = new JSONObject(read(context));
            return cache.optString(surah + ":" + ayah, "");
        } catch (Exception error) {
            return "";
        }
    }

    private static String read(Context context) throws Exception {
        InputStream in = context.getAssets().open(ASSET);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[16384];
        int read;
        while ((read = in.read(buffer)) != -1) out.write(buffer, 0, read);
        in.close();
        return new String(out.toByteArray(), "UTF-8");
    }
}
