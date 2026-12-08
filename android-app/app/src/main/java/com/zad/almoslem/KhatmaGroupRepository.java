package com.zad.almoslem;

import java.util.List;

/**
 * Everything the group khatma screens need, with no clue about where the data lives.
 *
 * The screens only ever talk to this interface, so switching from the local store to the
 * real backend (Firebase or anything else) is a different implementation of this file and
 * nothing else. A callback is used instead of a return value because the backend answers
 * over the network while the local store answers immediately.
 *
 * The backend still has to supply: an account (optional for the user, required for sharing),
 * code lookup across devices, live updates for the other members, and the security rules
 * that let a member read a group they belong to and write only their own progress.
 */
public interface KhatmaGroupRepository {

    interface Callback<T> {
        void onResult(T value, String error);
    }

    /** The groups this device already knows about. */
    void myGroups(Callback<List<KhatmaGroup>> callback);

    /** Opens a new group khatma and returns it with the invite code already set. */
    void create(String ownerName, int days, Callback<KhatmaGroup> callback);

    /** Joins an existing group by its invite code. */
    void join(String code, String memberName, Callback<KhatmaGroup> callback);

    /** Reads one group, including the progress of every member. */
    void load(String code, Callback<KhatmaGroup> callback);

    /** Marks one portion as read or not read for the member who owns it. */
    void setDone(String code, String memberId, int portion, boolean done, Callback<KhatmaGroup> callback);

    /** Moves one portion to another member, for the "swap with me" case. */
    void reassign(String code, int portion, String memberId, Callback<KhatmaGroup> callback);

    /** Leaves a group; the owner leaving removes the group from this device. */
    void leave(String code, String memberId, Callback<KhatmaGroup> callback);

    /** The id and name this device uses inside groups. */
    String memberId();

    String memberName();

    void setMemberName(String name);
}
