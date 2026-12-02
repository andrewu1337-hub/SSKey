package app.sskey.sys;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.widget.RemoteViews;

import app.sskey.R;
import app.sskey.ui.MainActivity;

/**
 * Виджет быстрого доступа: чёрная полоска с кнопками «Права», «Авто», «Карты», «Пароли».
 * Никаких данных на виджете нет — по нажатию SSKey всё равно спросит PIN или отпечаток.
 */
public class QuickWidget extends AppWidgetProvider {

    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        for (int id : ids) m.updateAppWidget(id, views(c, m.getAppWidgetOptions(id)));
    }

    @Override
    public void onAppWidgetOptionsChanged(Context c, AppWidgetManager m, int id, Bundle opts) {
        m.updateAppWidget(id, views(c, opts));
    }

    /** Перерисовать все виджеты (после смены цвета в настройках). */
    public static void refresh(Context c) {
        try {
            AppWidgetManager m = AppWidgetManager.getInstance(c);
            int[] ids = m.getAppWidgetIds(new android.content.ComponentName(c, QuickWidget.class));
            for (int id : ids) m.updateAppWidget(id, views(c, m.getAppWidgetOptions(id)));
        } catch (Exception ignored) {
        }
    }

    /** Цвет иконки на виджете: как у категории или общий цвет акцента. */
    static int color(Context c, String kind) {
        int accent = app.sskey.Prefs.accent(c);
        if (accent == 0) accent = 0xFFC8925A;
        if (!"multi".equals(app.sskey.Prefs.iconMode(c))) return accent;
        switch (kind) {
            case "docs": return 0xFF0A84FF;
            case "auto": return 0xFFFF9F0A;
            case "cards": return 0xFF32D74B;
            default: return 0xFFBF5AF2;
        }
    }

    public static RemoteViews preview(Context c) {
        return views(c, null);
    }

    static RemoteViews views(Context c, Bundle opts) {
        int minH = opts == null ? 80 : opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 60);
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_quick);
        boolean compact = minH < 70;
        int vis = compact ? android.view.View.GONE : android.view.View.VISIBLE;
        v.setViewVisibility(R.id.w_docs_label, vis);
        v.setViewVisibility(R.id.w_auto_label, vis);
        v.setViewVisibility(R.id.w_cards_label, vis);
        v.setViewVisibility(R.id.w_pass_label, vis);
        v.setInt(R.id.w_docs_icon, "setColorFilter", color(c, "docs"));
        v.setInt(R.id.w_auto_icon, "setColorFilter", color(c, "auto"));
        v.setInt(R.id.w_cards_icon, "setColorFilter", color(c, "cards"));
        v.setInt(R.id.w_pass_icon, "setColorFilter", color(c, "passwords"));
        v.setOnClickPendingIntent(R.id.w_docs, open(c, "docs", 1));
        v.setOnClickPendingIntent(R.id.w_auto, open(c, "auto", 2));
        v.setOnClickPendingIntent(R.id.w_cards, open(c, "cards", 3));
        v.setOnClickPendingIntent(R.id.w_pass, open(c, "passwords", 4));
        return v;
    }

    static PendingIntent open(Context c, String kind, int code) {
        Intent i = new Intent(c, MainActivity.class)
                .putExtra("openKind", kind)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        return PendingIntent.getActivity(c, code, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }
}
