package com.zad.almoslem;

import android.content.Context;
import android.content.SharedPreferences;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.SetOptions;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;

/**
 * The «حلقة الذكر» on the server. The document shape is fixed by the Firestore rules:
 *
 *   users/{uid}                  displayName, updatedAt
 *   circles/{cid}                ownerUid, members[], inviteCode, createdAt, name, days, swaps
 *   circles/{cid}/progress/{uid} done[], displayName, updatedAt
 *   invite_codes/{code}          ownerUid, circleId
 *
 * This class writes nothing else, and never a field called "published": a broad legacy rule
 * makes any document carrying that field readable by everyone.
 *
 * TODO(rules): the security rules have to allow exactly these writes:
 *   1. a member creates and updates only circles/{cid}/progress/{their own uid};
 *   2. a new member adds only their own uid to circles.members (arrayUnion of self);
 *   3. the owner alone writes circles.name, circles.days, circles.swaps and the invite code;
 *   4. anyone signed in reads invite_codes/{code} by id (get only, no list);
 *   5. users/{uid} is writable only by that uid.
 */
public final class FirestoreCircleRepository implements CircleRepository {

    private static final String PREFS = "zad_circles";
    private static final String KEY_ME_NAME = "me_name";
    private static final String CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final int CODE_LENGTH = 6;

    private final Context context;

    public FirestoreCircleRepository(Context context) {
        this.context = context.getApplicationContext();
    }

    private FirebaseFirestore db() { return FirebaseFirestore.getInstance(); }

    private SharedPreferences prefs() { return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE); }

    private static String safe(Object value) { return value == null ? "" : String.valueOf(value); }

    @Override public boolean isRemote() { return true; }

    @Override public String myUid() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        return user == null ? "" : user.getUid();
    }

    @Override public String myName() {
        String name = prefs().getString(KEY_ME_NAME, "");
        if (name != null && !name.isEmpty()) return name;
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user != null && user.getEmail() != null) {
            String email = user.getEmail();
            int at = email.indexOf('@');
            return at > 0 ? email.substring(0, at) : email;
        }
        return "";
    }

    @Override public void setMyName(String name) {
        String clean = name == null ? "" : name.trim();
        prefs().edit().putString(KEY_ME_NAME, clean).apply();
        String uid = myUid();
        if (uid.isEmpty() || clean.isEmpty()) return;
        Map<String, Object> row = new HashMap<>();
        row.put("displayName", clean);
        row.put("updatedAt", System.currentTimeMillis());
        db().collection("users").document(uid).set(row, SetOptions.merge());
    }

    // ---- reading ----

    @Override public void listMine(Callback<List<Circle>> callback) {
        if (callback == null) return;
        String uid = myUid();
        if (uid.isEmpty()) {
            callback.onResult(new ArrayList<Circle>(), "محتاج تسجيل دخول الأول.");
            return;
        }
        db().collection("circles").whereArrayContains("members", uid).get()
                .addOnSuccessListener(snapshot -> {
                    List<Circle> circles = new ArrayList<>();
                    for (DocumentSnapshot doc : snapshot.getDocuments()) {
                        circles.add(parseCircle(doc.getId(), doc));
                    }
                    callback.onResult(circles, null);
                })
                .addOnFailureListener(error -> callback.onResult(new ArrayList<Circle>(), readable(error)));
    }

    @Override public void load(final String circleId, final Callback<Circle> callback) {
        if (callback == null) return;
        db().collection("circles").document(circleId).get()
                .addOnSuccessListener(circleDoc -> {
                    if (!circleDoc.exists()) {
                        callback.onResult(null, "الحلقة دي مش موجودة.");
                        return;
                    }
                    final Circle circle = parseCircle(circleId, circleDoc);
                    db().collection("circles").document(circleId).collection("progress").get()
                            .addOnSuccessListener(rows -> {
                                for (DocumentSnapshot row : rows.getDocuments()) parseProgress(circle, row);
                                callback.onResult(circle, null);
                            })
                            .addOnFailureListener(error -> callback.onResult(circle, readable(error)));
                })
                .addOnFailureListener(error -> callback.onResult(null, readable(error)));
    }

    // ---- writing ----

    @Override public void create(final String name, final int days, final Callback<Circle> callback) {
        if (callback == null) return;
        final String uid = myUid();
        if (uid.isEmpty()) {
            callback.onResult(null, "محتاج تسجيل دخول الأول.");
            return;
        }
        final String displayName = myName().isEmpty() ? "صاحب الحلقة" : myName();
        setMyName(displayName);
        final String code = newCode();
        final String circleId = db().collection("circles").document().getId();

        Map<String, Object> circle = new HashMap<>();
        circle.put("ownerUid", uid);
        List<String> members = new ArrayList<>();
        members.add(uid);
        circle.put("members", members);
        circle.put("inviteCode", code);
        circle.put("createdAt", System.currentTimeMillis());
        circle.put("name", name == null || name.trim().isEmpty() ? "حلقة الذكر" : name.trim());
        circle.put("days", Math.max(1, Math.min(365, days)));

        final Map<String, Object> progressRow = new HashMap<>();
        progressRow.put("done", new ArrayList<Integer>());
        progressRow.put("displayName", displayName);
        progressRow.put("updatedAt", System.currentTimeMillis());

        final Map<String, Object> codeRow = new HashMap<>();
        codeRow.put("ownerUid", uid);
        codeRow.put("circleId", circleId);

        db().collection("circles").document(circleId).set(circle)
                .addOnSuccessListener(unused -> db().collection("invite_codes").document(code).set(codeRow)
                        .addOnSuccessListener(unused2 -> db().collection("circles").document(circleId)
                                .collection("progress").document(uid).set(progressRow)
                                .addOnSuccessListener(unused3 -> load(circleId, callback))
                                .addOnFailureListener(error -> callback.onResult(null, readable(error))))
                        .addOnFailureListener(error -> callback.onResult(null, readable(error))))
                .addOnFailureListener(error -> callback.onResult(null, readable(error)));
    }

    @Override public void join(String code, final Callback<Circle> callback) {
        if (callback == null) return;
        final String uid = myUid();
        if (uid.isEmpty()) {
            callback.onResult(null, "محتاج تسجيل دخول الأول.");
            return;
        }
        final String clean = code == null ? "" : code.trim().toUpperCase(Locale.ROOT);
        if (clean.isEmpty()) {
            callback.onResult(null, "اكتب كود الدعوة الأول.");
            return;
        }
        db().collection("invite_codes").document(clean).get()
                .addOnSuccessListener(codeDoc -> {
                    if (!codeDoc.exists()) {
                        callback.onResult(null, "الكود ده مش صح أو مش موجود.");
                        return;
                    }
                    final String circleId = safe(codeDoc.get("circleId"));
                    if (circleId.isEmpty()) {
                        callback.onResult(null, "الكود ده مش مربوط بحلقة.");
                        return;
                    }
                    db().collection("circles").document(circleId).update("members", FieldValue.arrayUnion(uid))
                            .addOnSuccessListener(unused -> {
                                Map<String, Object> row = new HashMap<>();
                                row.put("displayName", myName().isEmpty() ? "عضو" : myName());
                                row.put("updatedAt", System.currentTimeMillis());
                                db().collection("circles").document(circleId).collection("progress")
                                        .document(uid).set(row, SetOptions.merge())
                                        .addOnSuccessListener(unused2 -> load(circleId, callback))
                                        .addOnFailureListener(error -> callback.onResult(null, readable(error)));
                            })
                            .addOnFailureListener(error -> callback.onResult(null, readable(error)));
                })
                .addOnFailureListener(error -> callback.onResult(null, readable(error)));
    }

    @Override public void setDone(final String circleId, final int portion, final boolean done, final Callback<Circle> callback) {
        if (callback == null) return;
        final String uid = myUid();
        load(circleId, (circle, error) -> {
            if (circle == null) {
                callback.onResult(null, error);
                return;
            }
            if (!uid.equals(circle.ownerOf(portion))) {
                callback.onResult(null, "الورد ده مش من نصيبك في الحلقة دي.");
                return;
            }
            Circle.Progress mine = circle.progressOf(uid);
            List<Integer> list = new ArrayList<>();
            for (int value : mine.done) if (value != portion) list.add(value);
            if (done) list.add(portion);

            Map<String, Object> row = new HashMap<>();
            row.put("done", list);
            row.put("displayName", myName().isEmpty() ? mine.displayName : myName());
            row.put("updatedAt", System.currentTimeMillis());
            db().collection("circles").document(circleId).collection("progress").document(uid)
                    .set(row, SetOptions.merge())
                    .addOnSuccessListener(unused -> load(circleId, callback))
                    .addOnFailureListener(failure -> callback.onResult(null, readable(failure)));
        });
    }

    @Override public void reassign(final String circleId, final int portion, final String uid, final Callback<Circle> callback) {
        if (callback == null) return;
        load(circleId, (circle, error) -> {
            if (circle == null) {
                callback.onResult(null, error);
                return;
            }
            if (!myUid().equals(circle.ownerUid)) {
                callback.onResult(null, "نقل الأوراد لصاحب الحلقة بس.");
                return;
            }
            Map<String, Object> swaps = new HashMap<>();
            for (Integer key : circle.swaps.keySet()) swaps.put(String.valueOf(key), circle.swaps.get(key));
            swaps.put(String.valueOf(portion), uid);
            Map<String, Object> patch = new HashMap<>();
            patch.put("swaps", swaps);
            db().collection("circles").document(circleId).set(patch, SetOptions.merge())
                    .addOnSuccessListener(unused -> load(circleId, callback))
                    .addOnFailureListener(failure -> callback.onResult(null, readable(failure)));
        });
    }

    @Override public void leave(final String circleId, final Callback<Circle> callback) {
        if (callback == null) return;
        final String uid = myUid();
        db().collection("circles").document(circleId).update("members", FieldValue.arrayRemove(uid))
                .addOnSuccessListener(unused -> {
                    Map<String, Object> row = new HashMap<>();
                    row.put("done", new ArrayList<Integer>());
                    row.put("updatedAt", System.currentTimeMillis());
                    db().collection("circles").document(circleId).collection("progress").document(uid)
                            .set(row, SetOptions.merge())
                            .addOnSuccessListener(unused2 -> callback.onResult(null, null))
                            .addOnFailureListener(failure -> callback.onResult(null, readable(failure)));
                })
                .addOnFailureListener(failure -> callback.onResult(null, readable(failure)));
    }

    // ---- parsing ----

    private Circle parseCircle(String id, DocumentSnapshot doc) {
        Circle circle = new Circle();
        circle.id = id;
        circle.ownerUid = safe(doc.get("ownerUid"));
        circle.inviteCode = safe(doc.get("inviteCode"));
        Long created = doc.getLong("createdAt");
        circle.createdAt = created == null ? 0L : created;
        circle.name = safe(doc.get("name"));
        Long days = doc.getLong("days");
        circle.days = days == null ? 30 : Math.max(1, days.intValue());
        Object members = doc.get("members");
        if (members instanceof List) {
            for (Object item : (List<?>) members) {
                if (item instanceof String && !((String) item).isEmpty()) circle.members.add((String) item);
            }
        }
        Object swaps = doc.get("swaps");
        if (swaps instanceof Map) {
            for (Map.Entry<?, ?> entry : ((Map<?, ?>) swaps).entrySet()) {
                try {
                    circle.swaps.put(Integer.parseInt(String.valueOf(entry.getKey())), safe(entry.getValue()));
                } catch (Exception ignored) { }
            }
        }
        return circle;
    }

    private void parseProgress(Circle circle, DocumentSnapshot row) {
        Circle.Progress progress = new Circle.Progress();
        progress.uid = row.getId();
        progress.displayName = safe(row.get("displayName"));
        Long updated = row.getLong("updatedAt");
        progress.updatedAt = updated == null ? 0L : updated;
        Object done = row.get("done");
        if (done instanceof List) {
            for (Object item : (List<?>) done) {
                if (item instanceof Number) progress.done.add(((Number) item).intValue());
            }
        }
        circle.progress.put(progress.uid, progress);
    }

    private String newCode() {
        Random random = new Random();
        StringBuilder code = new StringBuilder();
        for (int i = 0; i < CODE_LENGTH; i++) {
            code.append(CODE_ALPHABET.charAt(random.nextInt(CODE_ALPHABET.length())));
        }
        return code.toString();
    }

    /** Turns Firestore's English failures into one Arabic line the screen can show. */
    private String readable(Exception error) {
        String message = error == null ? "" : String.valueOf(error.getMessage());
        if (message.contains("PERMISSION_DENIED")) return "السيرفر رفض العملية دي. راجع قواعد الأمان.";
        if (message.contains("UNAVAILABLE") || message.contains("network")) return "مفيش اتصال بالسيرفر. جرّب تاني لما النت يرجع.";
        return message.isEmpty() ? "حصل خطأ غير متوقع." : message;
    }
}
