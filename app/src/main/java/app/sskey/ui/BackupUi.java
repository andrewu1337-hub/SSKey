package app.sskey.ui;

import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.provider.OpenableColumns;

import app.sskey.Prefs;

/** Выбор места для копии через системное окно (там же можно выбрать Google Диск). */
public final class BackupUi {
    private BackupUi() {}

    public static void pickCreate(BaseActivity a, int req) {
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("application/octet-stream");
        i.putExtra(Intent.EXTRA_TITLE, "SSKey.sskey");
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        a.launchForResult(i, req);
    }

    /** Запомнить файл копии (с постоянным доступом на запись). */
    public static void adopt(Context c, Uri u) {
        try {
            c.getContentResolver().takePersistableUriPermission(u,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
        } catch (SecurityException ignored) {
            // провайдер не дал постоянный доступ — копия будет работать, пока он не отзовёт разрешение
        }
        String old = Prefs.backupUri(c);
        if (old != null && !old.equals(u.toString())) {
            try {
                c.getContentResolver().releasePersistableUriPermission(Uri.parse(old),
                        Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
            } catch (Exception ignored) {
            }
        }
        Prefs.backupUri(c, u.toString());
        Prefs.backupName(c, displayName(c, u));
    }

    public static String displayName(Context c, Uri u) {
        try (Cursor cur = c.getContentResolver().query(u, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (cur != null && cur.moveToFirst()) return cur.getString(0);
        } catch (Exception ignored) {
        }
        return "SSKey.sskey";
    }

    public static String where(Context c) {
        String u = Prefs.backupUri(c);
        if (u == null) return "Не выбрано";
        String host = Uri.parse(u).getAuthority();
        String place = host != null && host.contains("google.android.apps.docs") ? "Google Диск" : "Файл";
        return place + " · " + Prefs.backupName(c);
    }
}
