package com.zad.almoslem;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.UUID;

/**
 * The «حلقة الذكر» kept on this phone only, for the case with no account and no network.
 *
 * It stores the same rows the server will store, so the screens cannot tell the difference
 * except where it matters: a code made on another phone cannot be found here, and that is
 * exactly what the Firestore repository adds.
 *
 * TODO(server): once Email/Password sign-in is live, {@link CircleRepositories} hands the
 *   screens the Firestore implementation instead, and this class stays as the offline path.
 */
public final class LocalCircleRepository implements CircleRepository {

    private static final String PREFS = "zad_circles";
    private static final String KEY_CIRCLES = "circles";
    private static final String KEY_ME_UID = "me_uid";
    private static final String KEY_ME_NAME = "me_name";
    private static final String CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final int CODE_LENGTH = 6;

    private final Context context;

    public LocalCircleRepository(Context context) {
        this.context = context.getApplicationContext();
    }

    private SharedPreferences prefs() {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    @Override public boolean isRemote() { return false; }

    @Override public String myUid() {
        String uid = prefs().getString(KEY_ME_UID, "");
        if (uid == null || uid.isEmpty()) {
            uid = "local-" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
            prefs().edit().putString(KEY_ME_UID, uid).apply();
        }
        return uid;
    }

    @Override public String myName() {
        String name = prefs().getString(KEY_ME_NAME, "");
        return name == null ? "" : name;
    }

    @Override public void setMyName(String name) {
        prefs().edit().putString(KEY_ME_NAME, name == null ? "" : name.trim()).apply();
    }

    private List<Circle> readAll() {
        List<Circle> out = new ArrayList<>();
        try {
            JSONArray array = new JSONArray(prefs().getString(KEY_CIRCLES, "[]"));
            for (int i = 0; i < array.length(); i++) {
                JSONObject row = array.optJSONObject(i);
                if (row != null) out.add(Circle.fromJson(row));
            }
        } catch (Exception ignored) { }
        return out;
    }

    private void writeAll(List<Circle> circles) {
        JSONArray array = new JSONArray();
        for (Circle circle : circles) array.put(circle.toJson());
        prefs().edit().putString(KEY_CIRCLES, array.toString()).apply();
    }

    private static String normalize(String code) {
        return code == null ? "" : code.trim().toUpperCase(Locale.ROOT);
    }

    private Circle findById(List<Circle> circles, String id) {
        for (Circle circle : circles) if (circle.id.equals(id)) return circle;
        return null;
    }

    private Circle findByCode(List<Circle> circles, String code) {
        String wanted = normalize(code);
        for (Circle circle : circles) if (normalize(circle.inviteCode).equals(wanted)) return circle;
        return null;
    }

    private String newCode(List<Circle> existing) {
        Random random = new Random();
        for (int attempt = 0; attempt < 200; attempt++) {
            StringBuilder code = new StringBuilder();
            for (int i = 0; i < CODE_LENGTH; i++) {
                code.append(CODE_ALPHABET.charAt(random.nextInt(CODE_ALPHABET.length())));
            }
            if (findByCode(existing, code.toString()) == null) return code.toString();
        }
        return "NDAA" + (System.currentTimeMillis() % 10000);
    }

    @Override public void listMine(Callback<List<Circle>> callback) {
        if (callback == null) return;
        try {
            String me = myUid();
            List<Circle> mine = new ArrayList<>();
            for (Circle circle : readAll()) if (circle.isMember(me)) mine.add(circle);
            callback.onResult(mine, null);
        } catch (Exception error) {
            callback.onResult(new ArrayList<Circle>(), error.getMessage());
        }
    }

    @Override public void create(String name, int days, Callback<Circle> callback) {
        if (callback == null) return;
        try {
            List<Circle> circles = readAll();
            String me = myUid();
            String myName = myName();
            if (myName.isEmpty()) myName = "صاحب الحلقة";
            setMyName(myName);

            Circle circle = new Circle();
            circle.id = "local-" + UUID.randomUUID().toString().replace("-", "").substring(0, 16);
            circle.ownerUid = me;
            circle.inviteCode = newCode(circles);
            circle.createdAt = System.currentTimeMillis();
            circle.name = name == null || name.trim().isEmpty() ? "حلقة الذكر" : name.trim();
            circle.days = Math.max(1, Math.min(365, days));
            circle.members.add(me);
            Circle.Progress row = circle.progressOf(me);
            row.displayName = myName;
            row.updatedAt = System.currentTimeMillis();
            circles.add(circle);
            writeAll(circles);
            callback.onResult(circle, null);
        } catch (Exception error) {
            callback.onResult(null, error.getMessage());
        }
    }

    @Override public void join(String code, Callback<Circle> callback) {
        if (callback == null) return;
        try {
            List<Circle> circles = readAll();
            Circle circle = findByCode(circles, code);
            if (circle == null) {
                callback.onResult(null, "الكود ده مش موجود على الجهاز ده. الانضمام لحلقة حد تاني محتاج تسجيل الدخول، وده اللي بيوصّله للسيرفر.");
                return;
            }
            String me = myUid();
            if (!circle.isMember(me)) circle.members.add(me);
            Circle.Progress row = circle.progressOf(me);
            if (row.displayName == null || row.displayName.isEmpty()) {
                String myName = myName();
                row.displayName = myName.isEmpty() ? "عضو" : myName;
            }
            row.updatedAt = System.currentTimeMillis();
            writeAll(circles);
            callback.onResult(circle, null);
        } catch (Exception error) {
            callback.onResult(null, error.getMessage());
        }
    }

    @Override public void load(String circleId, Callback<Circle> callback) {
        if (callback == null) return;
        try {
            Circle circle = findById(readAll(), circleId);
            if (circle == null) callback.onResult(null, "الحلقة دي مش موجودة على الجهاز.");
            else callback.onResult(circle, null);
        } catch (Exception error) {
            callback.onResult(null, error.getMessage());
        }
    }

    @Override public void setDone(String circleId, int portion, boolean done, Callback<Circle> callback) {
        if (callback == null) return;
        try {
            List<Circle> circles = readAll();
            Circle circle = findById(circles, circleId);
            if (circle == null) {
                callback.onResult(null, "الحلقة دي مش موجودة على الجهاز.");
                return;
            }
            String me = myUid();
            if (!me.equals(circle.ownerOf(portion))) {
                callback.onResult(null, "الورد ده مش من نصيبك في الحلقة دي.");
                return;
            }
            Circle.Progress row = circle.progressOf(me);
            if (done) row.done.add(portion);
            else row.done.remove(portion);
            row.updatedAt = System.currentTimeMillis();
            writeAll(circles);
            callback.onResult(circle, null);
        } catch (Exception error) {
            callback.onResult(null, error.getMessage());
        }
    }

    @Override public void reassign(String circleId, int portion, String uid, Callback<Circle> callback) {
        if (callback == null) return;
        try {
            List<Circle> circles = readAll();
            Circle circle = findById(circles, circleId);
            if (circle == null) {
                callback.onResult(null, "الحلقة دي مش موجودة على الجهاز.");
                return;
            }
            if (!circle.isMember(uid)) {
                callback.onResult(null, "العضو ده مش في الحلقة.");
                return;
            }
            circle.swaps.put(portion, uid);
            for (Circle.Progress row : circle.progress.values()) row.done.remove(portion);
            writeAll(circles);
            callback.onResult(circle, null);
        } catch (Exception error) {
            callback.onResult(null, error.getMessage());
        }
    }

    @Override public void leave(String circleId, Callback<Circle> callback) {
        if (callback == null) return;
        try {
            List<Circle> circles = readAll();
            Circle circle = findById(circles, circleId);
            if (circle == null) {
                callback.onResult(null, "الحلقة دي مش موجودة على الجهاز.");
                return;
            }
            String me = myUid();
            if (me.equals(circle.ownerUid)) {
                circles.remove(circle);
            } else {
                circle.members.remove(me);
                circle.progress.remove(me);
                for (Integer portion : new ArrayList<>(circle.swaps.keySet())) {
                    if (me.equals(circle.swaps.get(portion))) circle.swaps.remove(portion);
                }
                if (circle.members.isEmpty()) circles.remove(circle);
            }
            writeAll(circles);
            callback.onResult(circle, null);
        } catch (Exception error) {
            callback.onResult(null, error.getMessage());
        }
    }
}
