package com.zad.almoslem;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * One group khatma: a single plan shared by several people, where every portion belongs to
 * exactly one member. The model is plain data with no storage and no network, so the same
 * object is what the local store writes to disk today and what the backend will read and
 * write later without the screens changing.
 */
public final class KhatmaGroup {

    public String code = "";
    public String ownerId = "";
    public int days = 30;
    public long createdAt = 0L;
    public final List<Member> members = new ArrayList<>();
    /** Portion index to member id, only for the portions that were swapped away from the default. */
    public final TreeMap<Integer, String> assigned = new TreeMap<>();

    public static final class Member {
        public String id = "";
        public String name = "";
        public long joinedAt = 0L;
        public final TreeSet<Integer> done = new TreeSet<>();

        public Member() {}

        public Member(String id, String name) {
            this.id = id;
            this.name = name == null ? "" : name;
            this.joinedAt = System.currentTimeMillis();
        }
    }

    public int totalPortions() { return Math.max(1, days); }

    public Member member(String id) {
        for (Member m : members) if (m.id.equals(id)) return m;
        return null;
    }

    public String myName(String memberId) {
        Member m = member(memberId);
        return m == null ? "" : m.name;
    }

    /** A swap if the portion was reassigned, otherwise the round-robin default. */
    public String ownerOf(int portion) {
        String explicit = assigned.get(portion);
        if (explicit != null && member(explicit) != null) return explicit;
        if (members.isEmpty()) return "";
        return members.get(portion % members.size()).id;
    }

    public boolean isDone(int portion) {
        Member owner = member(ownerOf(portion));
        return owner != null && owner.done.contains(portion);
    }

    public int doneCount() {
        int n = 0;
        for (int i = 0; i < totalPortions(); i++) if (isDone(i)) n++;
        return n;
    }

    public int percent() {
        return Math.min(100, (int) Math.round(doneCount() * 100.0 / totalPortions()));
    }

    public boolean finished() { return doneCount() >= totalPortions(); }

    public int memberAssigned(String memberId) {
        int n = 0;
        for (int i = 0; i < totalPortions(); i++) if (memberId.equals(ownerOf(i))) n++;
        return n;
    }

    public int memberDone(String memberId) {
        int n = 0;
        for (int i = 0; i < totalPortions(); i++) {
            if (memberId.equals(ownerOf(i)) && isDone(i)) n++;
        }
        return n;
    }

    public boolean memberFinished(String memberId) {
        int assignedCount = memberAssigned(memberId);
        return assignedCount > 0 && memberDone(memberId) >= assignedCount;
    }

    public List<Integer> portionsOf(String memberId) {
        List<Integer> out = new ArrayList<>();
        for (int i = 0; i < totalPortions(); i++) if (memberId.equals(ownerOf(i))) out.add(i);
        return out;
    }

    /** Members ordered so the current user is easy to find and the rest keep their join order. */
    public List<Member> membersOrdered(String meId) {
        List<Member> out = new ArrayList<>();
        Member me = member(meId);
        if (me != null) out.add(me);
        for (Member m : members) if (!m.id.equals(meId)) out.add(m);
        return out;
    }

    // ---- storage shape ----

    public JSONObject toJson() {
        JSONObject json = new JSONObject();
        try {
            json.put("code", code);
            json.put("ownerId", ownerId);
            json.put("days", days);
            json.put("createdAt", createdAt);
            JSONArray list = new JSONArray();
            for (Member m : members) {
                JSONObject row = new JSONObject();
                row.put("id", m.id);
                row.put("name", m.name);
                row.put("joinedAt", m.joinedAt);
                JSONArray done = new JSONArray();
                for (int portion : m.done) done.put(portion);
                row.put("done", done);
                list.put(row);
            }
            json.put("members", list);
            JSONArray swaps = new JSONArray();
            for (Integer portion : assigned.keySet()) {
                JSONObject row = new JSONObject();
                row.put("portion", portion.intValue());
                row.put("memberId", assigned.get(portion));
                swaps.put(row);
            }
            json.put("assigned", swaps);
        } catch (Exception ignored) { }
        return json;
    }

    public static KhatmaGroup fromJson(JSONObject json) {
        KhatmaGroup group = new KhatmaGroup();
        if (json == null) return group;
        group.code = json.optString("code", "");
        group.ownerId = json.optString("ownerId", "");
        group.days = Math.max(1, json.optInt("days", 30));
        group.createdAt = json.optLong("createdAt", 0L);
        JSONArray list = json.optJSONArray("members");
        if (list != null) {
            for (int i = 0; i < list.length(); i++) {
                JSONObject row = list.optJSONObject(i);
                if (row == null) continue;
                Member m = new Member();
                m.id = row.optString("id", "");
                m.name = row.optString("name", "");
                m.joinedAt = row.optLong("joinedAt", 0L);
                JSONArray done = row.optJSONArray("done");
                if (done != null) {
                    for (int k = 0; k < done.length(); k++) m.done.add(done.optInt(k, 0));
                }
                if (!m.id.isEmpty()) group.members.add(m);
            }
        }
        JSONArray swaps = json.optJSONArray("assigned");
        if (swaps != null) {
            for (int i = 0; i < swaps.length(); i++) {
                JSONObject row = swaps.optJSONObject(i);
                if (row == null) continue;
                group.assigned.put(row.optInt("portion", 0), row.optString("memberId", ""));
            }
        }
        return group;
    }
}
