package com.zad.almoslem;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import java.util.Calendar;

public class BootReceiver extends BroadcastReceiver {
    private android.content.SharedPreferences prefs(Context context){return context.getSharedPreferences("zad_reminders",Context.MODE_PRIVATE);}
    @Override public void onReceive(Context context,Intent intent) {
        if(intent!=null&&Intent.ACTION_LOCKED_BOOT_COMPLETED.equals(intent.getAction())) {
            // Before the first unlock the app's own storage is not readable yet, so the real
            // re-arm waits for BOOT_COMPLETED; this filter is here so the process is started
            // early enough to be ready.
            return;
        }
        try { ReminderReceiver.rearmAll(context); } catch(Throwable ignored) {}
    }
}
