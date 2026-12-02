package app.sskey.ui;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipDescription;
import android.content.ClipboardManager;
import android.content.Context;
import android.os.PersistableBundle;

import app.sskey.Prefs;
import app.sskey.core.Session;

/** Копирование секретов: помечаем как чувствительное (не показывается в превью) и стираем через N секунд. */
public final class Clip {
    private Clip() {}

    private static int seq;

    public static void copy(Activity a, String label, String value) {
        if (value == null || value.isEmpty()) return;
        ClipboardManager cm = (ClipboardManager) a.getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm == null) return;
        ClipData cd = ClipData.newPlainText("SSKey", value);
        PersistableBundle ex = new PersistableBundle();
        ex.putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true);
        cd.getDescription().setExtras(ex);
        cm.setPrimaryClip(cd);
        final int my = ++seq;
        int sec = Prefs.clipSeconds(a);
        final Context app = a.getApplicationContext();
        Session.MAIN.postDelayed(() -> {
            if (my != seq) return;
            try {
                ClipboardManager m = (ClipboardManager) app.getSystemService(Context.CLIPBOARD_SERVICE);
                if (m != null) m.clearPrimaryClip();
            } catch (Exception ignored) {
            }
        }, sec * 1000L);
        Ui.toast(a, label + " скопирован · сотрётся через " + sec + " с");
    }
}
