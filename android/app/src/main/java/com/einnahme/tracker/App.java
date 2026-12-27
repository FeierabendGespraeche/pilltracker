package com.einnahme.tracker;

import android.app.Application;
import android.content.Context;
import android.content.pm.PackageInfo;
import android.os.Build;

import java.io.File;
import java.io.FileOutputStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Writes any crash to crash.txt so LaunchActivity can show it on the next start. */
public class App extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        final Context app = getApplicationContext();
        final Thread.UncaughtExceptionHandler previous = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler(new Thread.UncaughtExceptionHandler() {
            @Override
            public void uncaughtException(Thread t, Throwable e) {
                try {
                    writeCrash(app, e);
                } catch (Throwable ignored) {
                }
                if (previous != null) previous.uncaughtException(t, e);
                else System.exit(2);
            }
        });
    }

    static File crashFile(Context c) {
        return new File(c.getFilesDir(), "crash.txt");
    }

    static void writeCrash(Context c, Throwable e) throws Exception {
        StringWriter sw = new StringWriter();
        PrintWriter pw = new PrintWriter(sw);
        String version = "?";
        try {
            PackageInfo pi = c.getPackageManager().getPackageInfo(c.getPackageName(), 0);
            version = pi.versionName;
        } catch (Exception ignored) {
        }
        pw.println("Pill Tracker " + version + ", Android " + Build.VERSION.RELEASE + " (API " + Build.VERSION.SDK_INT + "), "
                + Build.MANUFACTURER + " " + Build.MODEL);
        pw.println(new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.ROOT).format(new Date()));
        pw.println();
        e.printStackTrace(pw);
        pw.flush();
        FileOutputStream out = new FileOutputStream(crashFile(c));
        try {
            out.write(sw.toString().getBytes(StandardCharsets.UTF_8));
        } finally {
            out.close();
        }
    }
}
