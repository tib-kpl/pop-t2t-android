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

    /* The game's text languages (folders under game/Menu) and their names. The game only shows what is installed:
       a retail copy has several, a Steam copy in French only FRENCH. */
    static final String[] LANGS = { "ENGLISH", "FRENCH", "SPANISH", "GERMAN", "ITALIAN" };
    static final String[] LANG_NAMES = { "English", "Français", "Español", "Deutsch", "Italiano" };
    private static final String[] LANG_CODES = { "en", "fr", "es", "de", "it" };

    static List<Integer> installedLanguages(Context c) {
        List<Integer> out = new ArrayList<>();
        File menu = new File(new File(root(c), "game"), "Menu");
        File[] kids = menu.listFiles();
        for (int i = 0; i < LANGS.length; i++)
            if (kids != null) for (File k : kids) if (k.isDirectory() && k.getName().equalsIgnoreCase(LANGS[i])) { out.add(i); break; }
        return out;
    }

    /* the saved choice, or -1 for Auto */
    static int languageChoice(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt("game_language", -1);
    }

    static void chooseLanguage(Context c, int index) {
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putInt("game_language", index).apply();
    }

    /* RC_LANGUAGE for the game: the chosen language if it is installed; Auto: the phone's language if installed;
       else null (host/main.c then takes English, or the only language there is) */
    static String gameLanguage(Context c) {
        List<Integer> have = installedLanguages(c);
        int choice = languageChoice(c);
        if (choice >= 0) return have.contains(choice) ? LANGS[choice] : null;
        String phone = java.util.Locale.getDefault().getLanguage();
        for (int i : have) if (LANG_CODES[i].equals(phone)) return LANGS[i];
        return null;
    }

    private GameStorage() { }
}
