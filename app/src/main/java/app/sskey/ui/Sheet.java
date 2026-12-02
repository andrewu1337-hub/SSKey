package app.sskey.ui;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.function.Consumer;
import java.util.function.IntConsumer;

import app.sskey.BuildConfig;
import app.sskey.R;

/** Нижние панели (меню, подтверждения, ввод). */
public final class Sheet {
    private Sheet() {}

    public static final class Opt {
        final int icon;
        final String label;
        final boolean danger;
        final Runnable run;

        public Opt(int icon, String label, Runnable run) {
            this(icon, label, false, run);
        }

        public Opt(int icon, String label, boolean danger, Runnable run) {
            this.icon = icon;
            this.label = label;
            this.danger = danger;
            this.run = run;
        }
    }

    private static final java.util.List<Dialog> open = new java.util.ArrayList<>();

    /** Закрыть все открытые панели (при блокировке — чтобы на экране ничего не осталось). */
    public static void dismissAll() {
        for (Dialog d : new java.util.ArrayList<>(open)) {
            try {
                d.dismiss();
            } catch (Exception ignored) {
            }
        }
        open.clear();
    }

    public static void secure(android.content.Context c, Window w) {
        if (!BuildConfig.ALLOW_SCREENSHOTS && !app.sskey.Prefs.allowScreenshots(c)) w.addFlags(WindowManager.LayoutParams.FLAG_SECURE);
    }

    /** Показать панель с произвольным содержимым. */
    public static Dialog show(Activity a, String title, View body) {
        Dialog d = new Dialog(a);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout panel = Ui.vbox(a);
        GradientDrawable g = new GradientDrawable();
        g.setColor(Th.surfaceSolid);
        float r = Ui.dp(26);
        g.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
        panel.setBackground(g);
        panel.setPadding(Ui.dp(18), Ui.dp(10), Ui.dp(18), Ui.dp(18));

        View handle = new View(a);
        handle.setBackground(Ui.round(Th.surface3, 3));
        LinearLayout.LayoutParams hp = Ui.lp(Ui.dp(38), Ui.dp(5));
        hp.gravity = Gravity.CENTER_HORIZONTAL;
        hp.bottomMargin = Ui.dp(10);
        panel.addView(handle, hp);

        if (title != null) {
            TextView t = Ui.text(a, title, 19, Th.text, 700);
            t.setPadding(Ui.dp(4), Ui.dp(4), Ui.dp(4), Ui.dp(12));
            panel.addView(t);
        }
        ScrollView sv = new ScrollView(a);
        sv.setOverScrollMode(View.OVER_SCROLL_NEVER);
        sv.setVerticalScrollBarEnabled(false);
        sv.addView(body);
        panel.addView(sv, Ui.lp(Ui.MATCH, Ui.WRAP));

        final int basePad = Ui.dp(18);
        panel.setOnApplyWindowInsetsListener((v, ins) -> {
            int b = ins.getInsets(WindowInsets.Type.navigationBars() | WindowInsets.Type.ime()).bottom;
            v.setPadding(v.getPaddingLeft(), v.getPaddingTop(), v.getPaddingRight(), basePad + b);
            return ins;
        });

        d.setContentView(panel);
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            w.setGravity(Gravity.BOTTOM);
            w.setDimAmount(Th.dark ? 0.6f : 0.35f);
            w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            w.setWindowAnimations(R.style.SheetAnim);
            w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
            w.setDecorFitsSystemWindows(false);
            w.setNavigationBarColor(Color.TRANSPARENT);
            secure(a, w);
            int maxH = (int) (a.getResources().getDisplayMetrics().heightPixels * 0.88f);
            sv.setLayoutParams(new LinearLayout.LayoutParams(Ui.MATCH, Ui.WRAP));
            body.post(() -> {
                if (sv.getHeight() > maxH) {
                    sv.getLayoutParams().height = maxH;
                    sv.requestLayout();
                }
            });
        }
        open.add(d);
        d.setOnDismissListener(x -> open.remove(d));
        d.show();
        return d;
    }

    public static LinearLayout optRow(Activity a, int icon, String label, boolean danger, Runnable r) {
        LinearLayout row = Ui.hbox(a);
        row.setPadding(Ui.dp(12), Ui.dp(14), Ui.dp(12), Ui.dp(14));
        if (icon != 0) {
            row.addView(Ui.icon(a, icon, danger ? Th.danger : Th.text, 22));
            row.addView(Ui.space(a, 0), Ui.lp(Ui.dp(14), 1));
        }
        row.addView(Ui.text(a, label, 16, danger ? Th.danger : Th.text, 500), Ui.lp(0, Ui.WRAP, 1));
        Ui.bg(row, 0, 14);
        row.setClickable(true);
        row.setOnClickListener(v -> r.run());
        return row;
    }

    public static Dialog menu(Activity a, String title, Opt... opts) {
        LinearLayout body = Ui.vbox(a);
        final Dialog[] dd = new Dialog[1];
        for (Opt o : opts) {
            if (o == null) continue;
            body.addView(optRow(a, o.icon, o.label, o.danger, () -> {
                dd[0].dismiss();
                o.run.run();
            }));
        }
        dd[0] = show(a, title, body);
        return dd[0];
    }

    public static Dialog confirm(Activity a, String title, String msg, String ok, boolean danger, Runnable yes) {
        LinearLayout body = Ui.vbox(a);
        final Dialog[] dd = new Dialog[1];
        if (msg != null) {
            TextView m = Ui.text(a, msg, 15, Th.text2);
            m.setPadding(Ui.dp(4), 0, Ui.dp(4), Ui.dp(18));
            m.setLineSpacing(0, 1.15f);
            body.addView(m);
        }
        body.addView(Ui.button(a, ok, danger ? Ui.DANGER : Ui.PRIMARY, () -> {
            dd[0].dismiss();
            yes.run();
        }));
        body.addView(Ui.space(a, 8));
        body.addView(Ui.button(a, "Отмена", Ui.GHOST, () -> dd[0].dismiss()));
        dd[0] = show(a, title, body);
        return dd[0];
    }

    public static Dialog input(Activity a, String title, String hint, String value, int inputType, Consumer<String> ok) {
        LinearLayout body = Ui.vbox(a);
        final Dialog[] dd = new Dialog[1];
        EditText e = Ui.input(a, hint, value);
        if (inputType != 0) e.setInputType(inputType);
        else e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        if (value != null) e.setSelection(e.getText().length());
        body.addView(e);
        body.addView(Ui.space(a, 6));
        body.addView(Ui.button(a, "Готово", Ui.PRIMARY, () -> {
            String s = e.getText().toString().trim();
            Ui.hideKeyboard(e);
            dd[0].dismiss();
            ok.accept(s);
        }));
        dd[0] = show(a, title, body);
        Ui.showKeyboard(e);
        return dd[0];
    }

    /** Выбор цвета из палитры. */
    public static Dialog colors(Activity a, String title, int[] palette, int selected, IntConsumer pick) {
        final Dialog[] dd = new Dialog[1];
        LinearLayout body = Ui.vbox(a);
        LinearLayout row = null;
        int per = 5;
        for (int i = 0; i < palette.length; i++) {
            if (i % per == 0) {
                row = Ui.hbox(a);
                row.setPadding(0, Ui.dp(6), 0, Ui.dp(6));
                body.addView(row);
            }
            final int col = palette[i];
            FrameLayout cell = new FrameLayout(a);
            View dot = new View(a);
            GradientDrawable g = Ui.circle(col == 0 ? Th.text : col);
            if (col == selected) g.setStroke(Ui.dp(3), Th.accent);
            else g.setStroke(Ui.dp(1), Th.stroke);
            dot.setBackground(g);
            cell.addView(dot, Ui.flp(Ui.dp(44), Ui.dp(44), Gravity.CENTER));
            if (col == 0) {
                TextView t = Ui.text(a, "A", 16, Th.bg, 700);
                t.setGravity(Gravity.CENTER);
                cell.addView(t, Ui.flp(Ui.dp(44), Ui.dp(44), Gravity.CENTER));
            }
            cell.setClickable(true);
            cell.setOnClickListener(v -> {
                dd[0].dismiss();
                pick.accept(col);
            });
            row.addView(cell, Ui.lp(0, Ui.dp(56), 1));
        }
        if (row != null) for (int k = palette.length % per; k > 0 && k < per; k++) row.addView(Ui.grow(a));
        dd[0] = show(a, title, body);
        return dd[0];
    }

    /** Горизонтальная лента «чипсов». */
    public static HorizontalScrollView chips(Activity a, View... chips) {
        HorizontalScrollView hs = new HorizontalScrollView(a);
        hs.setHorizontalScrollBarEnabled(false);
        hs.setOverScrollMode(View.OVER_SCROLL_NEVER);
        LinearLayout l = Ui.hbox(a);
        for (View c : chips) l.addView(c);
        hs.addView(l);
        return hs;
    }
}
