package app.sskey;

import android.content.Context;
import android.content.SharedPreferences;

/** Несекретные настройки (тема, таймер блокировки, место копии). Данные пользователя здесь не хранятся. */
public final class Prefs {
    private Prefs() {}

    private static SharedPreferences p(Context c) {
        return c.getApplicationContext().getSharedPreferences("sskey", Context.MODE_PRIVATE);
    }

    public static String theme(Context c) { return p(c).getString("theme", "dark"); }
    public static void theme(Context c, String v) { p(c).edit().putString("theme", v).apply(); }

    /** Через сколько миллисекунд в фоне блокировать. 0 — сразу. */
    public static long autoLock(Context c) { return p(c).getLong("autolock", 60_000L); }
    public static void autoLock(Context c, long v) { p(c).edit().putLong("autolock", v).apply(); }

    public static int clipSeconds(Context c) { return p(c).getInt("clip", 30); }
    public static void clipSeconds(Context c, int v) { p(c).edit().putInt("clip", v).apply(); }

    public static String backupUri(Context c) { return p(c).getString("backup_uri", null); }
    public static void backupUri(Context c, String v) { p(c).edit().putString("backup_uri", v).apply(); }

    public static String backupName(Context c) { return p(c).getString("backup_name", null); }
    public static void backupName(Context c, String v) { p(c).edit().putString("backup_name", v).apply(); }

    public static boolean autoBackup(Context c) { return p(c).getBoolean("auto_backup", true); }
    public static void autoBackup(Context c, boolean v) { p(c).edit().putBoolean("auto_backup", v).apply(); }

    public static long lastBackup(Context c) { return p(c).getLong("last_backup", 0); }
    public static String backupError(Context c) { return p(c).getString("backup_error", null); }

    public static void backupResult(Context c, long time, String error) {
        SharedPreferences.Editor e = p(c).edit();
        if (error == null) e.putLong("last_backup", time).remove("backup_error");
        else e.putString("backup_error", error);
        e.apply();
    }

    public static boolean revealCards(Context c) { return false; }
}
