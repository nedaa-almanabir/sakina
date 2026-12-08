package com.zad.almoslem;

import java.util.List;

/**
 * Everything the «حلقة الذكر» screens need, with no clue about where the data lives.
 *
 * The local store answers immediately and works with no account or network; the Firestore
 * store answers later and needs a signed-in user. The screens only ever talk to this
 * interface, so the choice is made once, in {@link CircleRepositories}.
 */
public interface CircleRepository {

    interface Callback<T> {
        void onResult(T value, String error);
    }

    /** True when this repository talks to the server (signed in), false when it is the local one. */
    boolean isRemote();

    String myUid();

    String myName();

    void setMyName(String name);

    /** Circles this user owns or belongs to. */
    void listMine(Callback<List<Circle>> callback);

    void create(String name, int days, Callback<Circle> callback);

    /** Joins by invite code: reads invite_codes/{code}, then adds this user to the circle. */
    void join(String code, Callback<Circle> callback);

    void load(String circleId, Callback<Circle> callback);

    /** Writes this member's own progress row only. */
    void setDone(String circleId, int portion, boolean done, Callback<Circle> callback);

    /** Moves a portion to another member. The server allows this for the circle owner. */
    void reassign(String circleId, int portion, String uid, Callback<Circle> callback);

    void leave(String circleId, Callback<Circle> callback);
}
