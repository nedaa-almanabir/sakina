package com.zad.almoslem;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * A «حلقة ذكر»: one khatma shared by a group, every portion owned by exactly one member.
 *
 * The document shape is fixed by the Firestore rules, so these names must not change:
 *   users/{uid}                  displayName, updatedAt
 *   circles/{cid}                ownerUid, members[], inviteCode, createdAt, name, days, swaps
 *   circles/{cid}/progress/{uid} done[], displayName, updatedAt
 *   invite_codes/{code}          ownerUid, circleId
 *
 * No document in this feature may ever carry a field called "published": a broad legacy rule
 * makes any document with that field readable by everyone.
 */
public final class Circle {

    public String id = "";
    public String ownerUid = "";
    public String inviteCode = "";
    public long createdAt = 0L;
    public String name = "";
    public int days = 30;
    /** Member uids, in join order. The order is what the default portion split follows. */
    public final List<String> members = new ArrayList<>();
    /** Portion index to uid, only for the portions the owner moved away from the default. */
    public final TreeMap<Integer, String> swaps = new TreeMap<>();
    /** Progress rows by uid, exactly what circles/{cid}/progress/{uid} holds. */
    public final Map<String, Progress> progress = new LinkedHashMap<>();

    public static final class Progress {
        public String uid = "";
        public String displayName = "";
        public long updatedAt = 0L;
        public final TreeSet<Integer> done = new TreeSet<>();

        public Progress() {}

        public Progress(String uid, String displayName) {
            this.uid = uid;
            this.displayName = displayName == null ? "" : displayName;
        }
    }

    public int totalPortions() { return Math.max(1, days); }

    public Progress progressOf(String uid) {
        Progress p = progress.get(uid);
        if (p == null) {
            p = new Progress(uid, "");
            progress.put(uid, p);
        }
        return p;
    }

    public String nameOf(String uid) {
        Progress p = progress.get(uid);
        if (p == null || p.displayName == null || p.displayName.isEmpty()) return "عضو";
        return p.displayName;
    }

    public boolean isMember(String uid) { return uid != null && members.contains(uid); }

    /** A swap if the owner moved this portion, otherwise the round-robin default. */
    public String ownerOf(int portion) {
        String swapped = swaps.get(portion);
        if (swapped != null && members.contains(swapped)) return swapped;
        if (members.isEmpty()) return "";
        return members.get(portion % members.size());
    }

    public boolean isDone(int portion) {
        Progress p = progress.get(ownerOf(portion));
        return p != null && p.done.contains(portion);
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

    public int assignedTo(String uid) {
        int n = 0;
        for (int i = 0; i < totalPortions(); i++) if (uid.equals(ownerOf(i))) n++;
        return n;
    }

    public int doneBy(String uid) {
        int n = 0;
        for (int i = 0; i < totalPortions(); i++) {
            if (uid.equals(ownerOf(i)) && isDone(i)) n++;
        }
        return n;
    }

    public boolean finishedBy(String uid) {
        int assigned = assignedTo(uid);
        return assigned > 0 && doneBy(uid) >= assigned;
    }

    public List<Integer> portionsOf(String uid) {
        List<Integer> out = new ArrayList<>();
        for (int i = 0; i < totalPortions(); i++) if (uid.equals(ownerOf(i))) out.add(i);
        return out;
    }

    public List<String> membersOrdered(String meUid) {
        List<String> out = new ArrayList<>();
        if (meUid != null && members.contains(meUid)) out.add(meUid);
        for (String uid : members) if (!uid.equals(meUid)) out.add(uid);
        return out;
    }

    /** The day the plan is meant to finish on, counted from when the circle was opened. */
    public long expectedEndAt() { return createdAt + days * 86400000L; }

    // ---- local storage shape (the Firestore rows use the same names) ----

    public JSONObject toJson() {
        JSONObject json = new JSONObject();
        try {
            json.put("id", id);
            json.put("ownerUid", ownerUid);
            json.put("inviteCode", inviteCode);
            json.put("createdAt", createdAt);
            json.put("name", name);
            json.put("days", days);
            JSONArray list = new JSONArray();
            for (String uid : members) list.put(uid);
            json.put("members", list);
            JSONArray swapList = new JSONArray();
            for (Integer portion : swaps.keySet()) {
                JSONObject row = new JSONObject();
                row.put("portion", portion.intValue());
                row.put("uid", swaps.get(portion));
                swapList.put(row);
            }
            json.put("swaps", swapList);
            JSONArray rows = new JSONArray();
            for (Progress p : progress.values()) {
                JSONObject row = new JSONObject();
                row.put("uid", p.uid);
                row.put("displayName", p.displayName);
                row.put("updatedAt", p.updatedAt);
                JSONArray done = new JSONArray();
                for (int portion : p.done) done.put(portion);
                row.put("done", done);
                rows.put(row);
            }
            json.put("progress", rows);
        } catch (Exception ignored) { }
        return json;
    }

    public static Circle fromJson(JSONObject json) {
        Circle circle = new Circle();
        if (json == null) return circle;
        circle.id = json.optString("id", "");
        circle.ownerUid = json.optString("ownerUid", "");
        circle.inviteCode = json.optString("inviteCode", "");
        circle.createdAt = json.optLong("createdAt", 0L);
        circle.name = json.optString("name", "");
        circle.days = Math.max(1, json.optInt("days", 30));
        JSONArray list = json.optJSONArray("members");
        if (list != null) {
            for (int i = 0; i < list.length(); i++) {
                String uid = list.optString(i, "");
                if (!uid.isEmpty()) circle.members.add(uid);
            }
        }
        JSONArray swapList = json.optJSONArray("swaps");
        if (swapList != null) {
            for (int i = 0; i < swapList.length(); i++) {
                JSONObject row = swapList.optJSONObject(i);
                if (row != null) circle.swaps.put(row.optInt("portion", 0), row.optString("uid", ""));
            }
        }
        JSONArray rows = json.optJSONArray("progress");
        if (rows != null) {
            for (int i = 0; i < rows.length(); i++) {
                JSONObject row = rows.optJSONObject(i);
                if (row == null) continue;
                Progress p = new Progress();
                p.uid = row.optString("uid", "");
                p.displayName = row.optString("displayName", "");
                p.updatedAt = row.optLong("updatedAt", 0L);
                JSONArray done = row.optJSONArray("done");
                if (done != null) {
                    for (int k = 0; k < done.length(); k++) p.done.add(done.optInt(k, 0));
                }
                if (!p.uid.isEmpty()) circle.progress.put(p.uid, p);
            }
        }
        return circle;
    }
}
