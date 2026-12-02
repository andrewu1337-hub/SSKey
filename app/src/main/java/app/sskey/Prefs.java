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

    // ---------- оформление ----------

    /** Цвет иконок и кнопок. 0 — стандартный (коричнево-золотой). */
    public static int accent(Context c) { return p(c).getInt("accent", 0); }
    public static void accent(Context c, int v) { p(c).edit().putInt("accent", v).apply(); }

    /** "multi" — у каждой категории свой цвет, "one" — все иконки одного цвета. */
    public static String iconMode(Context c) { return p(c).getString("icon_mode", "multi"); }
    public static void iconMode(Context c, String v) { p(c).edit().putString("icon_mode", v).apply(); }

    /** Прозрачность плиток и карточек, 0–80 %. */
    public static int tileAlpha(Context c) { return p(c).getInt("tile_alpha", 0); }
    public static void tileAlpha(Context c, int v) { p(c).edit().putInt("tile_alpha", v).apply(); }

    /** Фон: "black", "glow" (свечение), "photo" (своё фото). */
    public static String bg(Context c) { return p(c).getString("bg", "glow"); }
    public static void bg(Context c, String v) { p(c).edit().putString("bg", v).apply(); }

    /** Фото для фона (хранится зашифрованным, здесь только номер вложения). */
    public static String wallpaper(Context c) { return p(c).getString("wallpaper", null); }
    public static void wallpaper(Context c, String v) { p(c).edit().putString("wallpaper", v).apply(); }

    public static int gridCols(Context c) { return p(c).getInt("grid", 2); }
    public static void gridCols(Context c, int v) { p(c).edit().putInt("grid", v).apply(); }

    // ---------- защита ----------

    public static boolean allowScreenshots(Context c) { return p(c).getBoolean("screenshots", false); }
    public static void allowScreenshots(Context c, boolean v) { p(c).edit().putBoolean("screenshots", v).apply(); }

    /** "finger" — только отпечаток, "any" — системное окно (отпечаток или лицо). */
    public static String bioMode(Context c) { return p(c).getString("bio_mode", "finger"); }
    public static void bioMode(Context c, String v) { p(c).edit().putString("bio_mode", v).apply(); }

    /** Короткий/слабый мастер-пароль — чтобы предупреждать на экране копии. Флаг, не сам пароль. */
    public static boolean weakMaster(Context c) { return p(c).getBoolean("weak_master", false); }
    public static void weakMaster(Context c, boolean v) { p(c).edit().putBoolean("weak_master", v).apply(); }
}
