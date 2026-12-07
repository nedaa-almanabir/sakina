package com.zad.almoslem;

import android.content.Context;
import android.util.Log;

import java.io.File;
import java.io.FileWriter;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Startup breadcrumbs and a crash record that survives the process.
 *
 * A build that showed only the splash gave us nothing to work with: no logcat, no
 * message on screen. So every startup step is written to a small file in the app's
 * private storage, and any uncaught error is written there too. The next launch reads
 * that file and shows it, which turns "it does not open" into a sentence we can read.
 */
final class StartupTrace {
    private static final String FILE = "startup-trace.txt";
    private static final String CRASH = "last-crash.txt";
    private static boolean handlerInstalled;

    private StartupTrace() {}

    static void install(Context context) {
        if (handlerInstalled) return;
        handlerInstalled = true;
        final Context app = context.getApplicationContext();
        final Thread.UncaughtExceptionHandler previous = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((thread, error) -> {
            crash(app, error);
            if (previous != null) previous.uncaughtException(thread, error);
        });
    }

    static void step(Context context, String message) {
        Log.i("ZadStartup", message);
        write(context, FILE, stamp() + "  " + message);
    }

    static void crash(Context context, Throwable error) {
        if (error == null) return;
        StringWriter buffer = new StringWriter();
        error.printStackTrace(new PrintWriter(buffer));
        Log.e("ZadStartup", "Uncaught: " + buffer);
        write(context, CRASH, stamp() + "  " + buffer);
    }

    static String lastCrash(Context context) {
        File file = new File(context.getFilesDir(), CRASH);
        if (!file.exists()) return null;
        try {
            java.io.BufferedReader reader = new java.io.BufferedReader(new java.io.FileReader(file));
            StringBuilder text = new StringBuilder();
            String line;
            int lines = 0;
            while ((line = reader.readLine()) != null && lines < 14) {
                text.append(line).append('\n');
                lines++;
            }
            reader.close();
            return text.toString().trim();
        } catch (Exception error) {
            return null;
        }
    }

    static void clearCrash(Context context) {
        new File(context.getFilesDir(), CRASH).delete();
    }

    private static String stamp() {
        return new SimpleDateFormat("MM-dd HH:mm:ss", Locale.US).format(new Date());
    }

    private static void write(Context context, String name, String text) {
        try {
            File file = new File(context.getFilesDir(), name);
            FileWriter writer = new FileWriter(file, true);
            writer.write(text + "\n");
            writer.close();
            if (file.length() > 64 * 1024) {
                file.delete();
            }
        } catch (Exception ignored) {
        }
    }
}
