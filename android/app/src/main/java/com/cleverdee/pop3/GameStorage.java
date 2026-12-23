package com.cleverdee.pop3;

import android.content.Context;
import android.os.Environment;
import android.os.StatFs;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/* Where the game files, saves and logs live: the app's own folder (Android/data/<package>/files) on the internal
   storage or on the SD card. Internal is the default; the game-files screen saves the choice. The native side
   reads it from RC_DATA_DIR (GameActivity sets it). */
final class GameStorage {
    private static final String PREFS = "settings", KEY = "storage_dir";

    /* One app folder: getExternalFilesDirs index 0 is internal, the others SD or USB. */
    static final class Volume {
        final File dir;
        final boolean internal;
        final long free;
        Volume(File dir, boolean internal, long free) { this.dir = dir; this.internal = internal; this.free = free; }
    }

    /* the mounted app folders, internal first */
    static List<Volume> volumes(Context c) {
        List<Volume> list = new ArrayList<>();
        File[] dirs = c.getExternalFilesDirs(null);
        for (int i = 0; dirs != null && i < dirs.length; i++) {
            File d = dirs[i];
            if (d == null || !Environment.MEDIA_MOUNTED.equals(Environment.getExternalStorageState(d))) continue;
            long free = 0;
            try { free = new StatFs(d.getAbsolutePath()).getAvailableBytes(); } catch (RuntimeException e) { /* unknown */ }
            list.add(new Volume(d, i == 0, free));
        }
        return list;
    }

    /* the chosen folder while it is still mounted, else the internal one */
    static File root(Context c) {
        String saved = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null);
        if (saved != null)
            for (Volume v : volumes(c))
                if (v.dir.getAbsolutePath().equals(saved)) return v.dir;
        return c.getExternalFilesDir(null);
    }

    static void choose(Context c, File dir) {
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, dir.getAbsolutePath()).apply();
    }

    private GameStorage() { }
}
