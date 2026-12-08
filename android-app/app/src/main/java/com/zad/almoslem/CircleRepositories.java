package com.zad.almoslem;

import android.content.Context;

import com.google.firebase.auth.FirebaseAuth;

/**
 * Picks the store for the «حلقة الذكر» screens: the server when someone is signed in, this
 * phone when not. The screens never see this decision.
 */
public final class CircleRepositories {

    private CircleRepositories() { }

    public static boolean signedIn() {
        try {
            return FirebaseAuth.getInstance().getCurrentUser() != null;
        } catch (Exception error) {
            return false;
        }
    }

    public static CircleRepository forContext(Context context) {
        if (signedIn()) return new FirestoreCircleRepository(context);
        return new LocalCircleRepository(context);
    }

    public static void signOut(Context context) {
        try {
            FirebaseAuth.getInstance().signOut();
        } catch (Exception ignored) { }
    }
}
