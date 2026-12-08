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
 * The group khatma kept on this phone only.
 *
 * It exists so the screens can be built and used end to end without an account, and it is
 * honest about what it cannot do: a code that was made on another phone is not here, so
 * joining someone else's group needs the backend. That is the one gap the real repository
 * fills, and nothing in the screens changes when it does.
 *
 * TODO(backend): replace with a repository that talks to the chosen service. It has to
 *   keep the same method signatures and supply:
 *   1. code lookup across devices (a code typed here must resolve on any phone),
 *   2. live updates so the other members' progress appears without leaving the screen,
 *   3. a real identity per member instead of the local id below,
 *   4. server-side rules: a member can read a group they belong to and write only their
 *      own portions, and only the owner can change the plan or remove members.
 */
public final class LocalKhatmaGroupRepository implements KhatmaGroupRepository {

    private static final String PREFS = "zad_khatma_group";
    private static final String KEY_GROUPS = "groups";
    private static final String KEY_ME_ID = "me_id";
    private static final String KEY_ME_NAME = "me_name";
    private static final String CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final int CODE_LENGTH = 6;

    private final Context context;

    public LocalKhatmaGroupRepository(Context context) {
        this.context = context.getApplicationContext();
    }

    private SharedPreferences prefs() {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    // ---- identity ----

    @Override public String memberId() {
        String id = prefs().getString(KEY_ME_ID, "");
        if (id == null || id.isEmpty()) {
            id = "u" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
            prefs().edit().putString(KEY_ME_ID, id).apply();
        }
        return id;
    }

    @Override public String memberName() {
        String name = prefs().getString(KEY_ME_NAME, "");
        return name == null ? "" : name;
    }

    @Override public void setMemberName(String name) {
        prefs().edit().putString(KEY_ME_NAME, name == null ? "" : name.trim()).apply();
    }

    // ---- reading and writing the list ----

    private List<KhatmaGroup> readAll() {
        List<KhatmaGroup> out = new ArrayList<>();
        try {
            JSONArray array = new JSONArray(prefs().getString(KEY_GROUPS, "[]"));
            for (int i = 0; i < array.length(); i++) {
                JSONObject row = array.optJSONObject(i);
                if (row != null) out.add(KhatmaGroup.fromJson(row));
            }
        } catch (Exception ignored) { }
        return out;
    }

    private void writeAll(List<KhatmaGroup> groups) {
        JSONArray array = new JSONArray();
        for (KhatmaGroup group : groups) array.put(group.toJson());
        prefs().edit().putString(KEY_GROUPS, array.toString()).apply();
    }

    private KhatmaGroup find(List<KhatmaGroup> groups, String code) {
        String wanted = normalize(code);
        for (KhatmaGroup group : groups) if (normalize(group.code).equals(wanted)) return group;
        return null;
    }

    private static String normalize(String code) {
        return code == null ? "" : code.trim().toUpperCase(Locale.ROOT);
    }

    private String newCode(List<KhatmaGroup> existing) {
        Random random = new Random();
        for (int attempt = 0; attempt < 200; attempt++) {
            StringBuilder code = new StringBuilder();
            for (int i = 0; i < CODE_LENGTH; i++) {
                code.append(CODE_ALPHABET.charAt(random.nextInt(CODE_ALPHABET.length())));
            }
            if (find(existing, code.toString()) == null) return code.toString();
        }
        return "NDAA" + (System.currentTimeMillis() % 10000);
    }

    // ---- interface ----

    @Override public void myGroups(Callback<List<KhatmaGroup>> callback) {
        if (callback == null) return;
        try {
            callback.onResult(readAll(), null);
        } catch (Exception error) {
            callback.onResult(new ArrayList<KhatmaGroup>(), error.getMessage());
        }
    }

    @Override public void create(String ownerName, int days, Callback<KhatmaGroup> callback) {
        if (callback == null) return;
        try {
            List<KhatmaGroup> groups = readAll();
            KhatmaGroup group = new KhatmaGroup();
            group.code = newCode(groups);
            group.ownerId = memberId();
            group.days = Math.max(1, Math.min(365, days));
            group.createdAt = System.currentTimeMillis();
            String name = ownerName == null ? "" : ownerName.trim();
            if (name.isEmpty()) name = memberName();
            if (name.isEmpty()) name = "صاحب الختمة";
            setMemberName(name);
            group.members.add(new KhatmaGroup.Member(memberId(), name));
            groups.add(group);
            writeAll(groups);
            callback.onResult(group, null);
        } catch (Exception error) {
            callback.onResult(null, error.getMessage());
        }
    }

    @Override public void join(String code, String memberName, Callback<KhatmaGroup> callback) {
        if (callback == null) return;
        try {
            List<KhatmaGroup> groups = readAll();
            KhatmaGroup group = find(groups, code);
            if (group == null) {
                callback.onResult(null, "الكود ده مش موجود على الجهاز ده. الختمة الجماعية محتاجة التزامن مع السيرفر، وده لسه مش متوصل.");
                return;
            }
            String name = memberName == null ? "" : memberName.trim();
            if (name.isEmpty()) name = memberName();
            if (name.isEmpty()) name = "مشارك";
            setMemberName(name);
            KhatmaGroup.Member existing = group.member(memberId());
            if (existing == null) {
                group.members.add(new KhatmaGroup.Member(memberId(), name));
            } else {
                existing.name = name;
            }
            writeAll(groups);
            callback.onResult(group, null);
        } catch (Exception error) {
            callback.onResult(null, error.getMessage());
        }
    }

    @Override public void load(String code, Callback<KhatmaGroup> callback) {
        if (callback == null) return;
        try {
            KhatmaGroup group = find(readAll(), code);
            if (group == null) callback.onResult(null, "الختمة دي مش موجودة على الجهاز.");
            else callback.onResult(group, null);
        } catch (Exception error) {
            callback.onResult(null, error.getMessage());
        }
    }

    @Override public void setDone(String code, String memberId, int portion, boolean done, Callback<KhatmaGroup> callback) {
        if (callback == null) return;
        try {
            List<KhatmaGroup> groups = readAll();
            KhatmaGroup group = find(groups, code);
            if (group == null) {
                callback.onResult(null, "الختمة دي مش موجودة على الجهاز.");
                return;
            }
            KhatmaGroup.Member member = group.member(memberId);
            if (member == null) {
                callback.onResult(null, "مش عضو في الختمة دي.");
                return;
            }
            if (!memberId.equals(group.ownerOf(portion))) {
                callback.onResult(null, "الجزء ده مش من نصيبك في الختمة دي.");
                return;
            }
            if (done) member.done.add(portion);
            else member.done.remove(portion);
            writeAll(groups);
            callback.onResult(group, null);
        } catch (Exception error) {
            callback.onResult(null, error.getMessage());
        }
    }

    @Override public void reassign(String code, int portion, String memberId, Callback<KhatmaGroup> callback) {
        if (callback == null) return;
        try {
            List<KhatmaGroup> groups = readAll();
            KhatmaGroup group = find(groups, code);
            if (group == null) {
                callback.onResult(null, "الختمة دي مش موجودة على الجهاز.");
                return;
            }
            if (group.member(memberId) == null) {
                callback.onResult(null, "العضو ده مش في الختمة.");
                return;
            }
            group.assigned.put(portion, memberId);
            // A portion that changes hands starts unread for its new owner.
            for (KhatmaGroup.Member member : group.members) member.done.remove(portion);
            writeAll(groups);
            callback.onResult(group, null);
        } catch (Exception error) {
            callback.onResult(null, error.getMessage());
        }
    }

    @Override public void leave(String code, String memberId, Callback<KhatmaGroup> callback) {
        if (callback == null) return;
        try {
            List<KhatmaGroup> groups = readAll();
            KhatmaGroup group = find(groups, code);
            if (group == null) {
                callback.onResult(null, "الختمة دي مش موجودة على الجهاز.");
                return;
            }
            if (memberId.equals(group.ownerId)) {
                groups.remove(group);
            } else {
                group.members.remove(group.member(memberId));
                for (Integer portion : new ArrayList<>(group.assigned.keySet())) {
                    if (memberId.equals(group.assigned.get(portion))) group.assigned.remove(portion);
                }
                if (group.members.isEmpty()) groups.remove(group);
            }
            writeAll(groups);
            callback.onResult(group, null);
        } catch (Exception error) {
            callback.onResult(null, error.getMessage());
        }
    }
}
