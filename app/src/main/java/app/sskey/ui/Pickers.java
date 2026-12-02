package app.sskey.ui;

import android.app.Activity;
import android.app.Dialog;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/** Выбор страны, номерной знак, выбор типа транспорта, выбор иконки. */
public final class Pickers {
    private Pickers() {}

    static final String[] TOP = {"NL", "MD", "RO", "UA", "DE", "BE", "DK", "FI", "PL", "FR", "IT", "ES", "GB", "US"};

    public static void country(Activity a, Consumer<String> pick) {
        LinearLayout body = Ui.vbox(a);
        EditText q = Ui.input(a, "Поиск страны", null);
        body.addView(q);
        LinearLayout list = Ui.vbox(a);
        body.addView(list);
        final Dialog[] dd = new Dialog[1];

        List<String> all = new ArrayList<>();
        for (String cc : Locale.getISOCountries()) if (!Icons.flag(cc).isEmpty()) all.add(cc);
        Collator col = Collator.getInstance(new Locale("ru"));
        Collections.sort(all, (x, y) -> col.compare(Icons.countryName(x), Icons.countryName(y)));

        Runnable fill = () -> {
            list.removeAllViews();
            String s = q.getText().toString().trim().toLowerCase(Locale.ROOT);
            List<String> show = new ArrayList<>();
            if (s.isEmpty()) {
                for (String t : TOP) show.add(t);
                show.add(null);
                show.addAll(all);
            } else {
                for (String cc : all)
                    if (Icons.countryName(cc).toLowerCase(Locale.ROOT).contains(s) || cc.equalsIgnoreCase(s)) show.add(cc);
            }
            int n = 0;
            for (String cc : show) {
                if (cc == null) {
                    list.addView(Ui.label(a, "Все страны"));
                    continue;
                }
                if (++n > 300) break;
                LinearLayout row = Ui.hbox(a);
                row.setPadding(Ui.dp(10), Ui.dp(11), Ui.dp(10), Ui.dp(11));
                TextView f = Ui.text(a, Icons.flag(cc), 22, Th.text);
                row.addView(f, Ui.lp(Ui.dp(40), Ui.WRAP));
                row.addView(Ui.text(a, Icons.countryName(cc), 16, Th.text), Ui.lp(0, Ui.WRAP, 1));
                Ui.bg(row, 0, 12);
                row.setClickable(true);
                row.setOnClickListener(v -> {
                    Ui.hideKeyboard(q);
                    dd[0].dismiss();
                    pick.accept(cc);
                });
                list.addView(row);
            }
        };
        fill.run();
        q.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int st, int c, int af) {}
            public void onTextChanged(CharSequence s, int st, int b, int c) {}
            public void afterTextChanged(Editable e) { fill.run(); }
        });
        dd[0] = Sheet.show(a, "Страна", body);
    }

    /** Номерной знак: белая табличка, синяя полоска с кодом страны (для ЕС). */
    public static View plate(Activity a, String number, String cc) {
        LinearLayout pl = Ui.hbox(a);
        pl.setBackground(Ui.roundStroke(0xFFFFFFFF, 5, 0xFF1C1C1E, 1.2f));
        Ui.clip(pl, 5);
        if (cc != null && !cc.isEmpty()) {
            boolean eu = Icons.eu(cc);
            TextView strip = Ui.text(a, Icons.plateCode(cc), 8, eu ? 0xFFFFFFFF : 0xFF1C1C1E, 700);
            strip.setGravity(Gravity.CENTER | Gravity.BOTTOM);
            strip.setPadding(Ui.dp(3), 0, Ui.dp(3), Ui.dp(2));
            if (eu) strip.setBackgroundColor(0xFF003399);
            pl.addView(strip, Ui.lp(Ui.WRAP, Ui.MATCH));
        }
        TextView t = Ui.text(a, number.toUpperCase(Locale.ROOT), 13, 0xFF111111, 700);
        t.setLetterSpacing(0.06f);
        t.setPadding(Ui.dp(7), Ui.dp(2), Ui.dp(7), Ui.dp(2));
        pl.addView(t);
        return pl;
    }

    /** Сетка выбора транспорта. */
    public static void vehicle(Activity a, String current, Consumer<String> pick) {
        final Dialog[] dd = new Dialog[1];
        LinearLayout body = Ui.vbox(a);
        LinearLayout row = null;
        for (int i = 0; i < Icons.VEHICLES.length; i++) {
            if (i % 3 == 0) {
                row = Ui.hbox(a);
                body.addView(row, Ui.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 0, 10));
            }
            String key = Icons.VEHICLES[i][0];
            LinearLayout cell = Ui.vbox(a);
            cell.setGravity(Gravity.CENTER);
            cell.setPadding(0, Ui.dp(16), 0, Ui.dp(14));
            boolean sel = key.equals(current);
            Ui.bg(cell, sel ? Th.accentSoft : Th.surface2, 18);
            cell.addView(Ui.icon(a, Icons.vehicle(key), sel ? Th.accent : Th.text, 36));
            TextView t = Ui.text(a, Icons.VEHICLES[i][1], 13, Th.text, 500);
            t.setPadding(0, Ui.dp(8), 0, 0);
            cell.addView(t);
            cell.setClickable(true);
            cell.setOnClickListener(v -> {
                dd[0].dismiss();
                pick.accept(key);
            });
            LinearLayout.LayoutParams p = Ui.lp(0, Ui.WRAP, 1);
            p.setMargins(i % 3 == 0 ? 0 : Ui.dp(5), 0, i % 3 == 2 ? 0 : Ui.dp(5), 0);
            row.addView(cell, p);
        }
        dd[0] = Sheet.show(a, "Что за транспорт?", body);
    }

    /** Выбор иконки категории или своего смайлика. */
    public static LinearLayout iconGrid(Activity a, String current, Consumer<String> pick) {
        LinearLayout body = Ui.vbox(a);
        LinearLayout row = null;
        final List<View> cells = new ArrayList<>();
        final String[] sel = {current};
        int per = 6;
        for (int i = 0; i < Icons.PICK.length; i++) {
            if (i % per == 0) {
                row = Ui.hbox(a);
                body.addView(row, Ui.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 0, 8));
            }
            String key = Icons.PICK[i];
            FrameLayout cell = new FrameLayout(a);
            cell.setTag(key);
            cell.addView(Ui.icon(a, Icons.res(key), Th.text, 24), Ui.flp(Ui.dp(24), Ui.dp(24), Gravity.CENTER));
            cell.setBackground(Ui.round(key.equals(current) ? Th.accentSoft : Th.surface2, 14));
            cell.setClickable(true);
            cell.setOnClickListener(v -> {
                sel[0] = key;
                for (View c : cells) c.setBackground(Ui.round(key.equals(c.getTag()) ? Th.accentSoft : Th.surface2, 14));
                pick.accept(key);
            });
            cells.add(cell);
            LinearLayout.LayoutParams p = Ui.lp(0, Ui.dp(48), 1);
            p.setMargins(Ui.dp(3), 0, Ui.dp(3), 0);
            row.addView(cell, p);
        }
        if (row != null) for (int k = Icons.PICK.length % per; k > 0 && k < per; k++) {
            View sp = new View(a);
            LinearLayout.LayoutParams p = Ui.lp(0, Ui.dp(48), 1);
            p.setMargins(Ui.dp(3), 0, Ui.dp(3), 0);
            row.addView(sp, p);
        }
        // свой смайлик
        LinearLayout er = Ui.hbox(a);
        er.setPadding(0, Ui.dp(6), 0, 0);
        TextView lab = Ui.text(a, "Или свой смайлик:", 15, Th.text2);
        er.addView(lab, Ui.lp(0, Ui.WRAP, 1));
        EditText e = Ui.input(a, "🙂", Icons.isEmoji(current) ? current.substring(2) : null);
        e.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        e.setGravity(Gravity.CENTER);
        e.setLayoutParams(Ui.lp(Ui.dp(72), Ui.WRAP));
        e.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int st, int c, int af) {}
            public void onTextChanged(CharSequence s, int st, int b, int c) {}
            public void afterTextChanged(Editable s) {
                String v = s.toString().trim();
                if (v.isEmpty()) return;
                // оставляем только первый символ-смайлик (с модификаторами)
                java.text.BreakIterator it = java.text.BreakIterator.getCharacterInstance();
                it.setText(v);
                int end = it.next();
                String first = end > 0 ? v.substring(0, end) : v;
                if (!first.equals(v)) {
                    s.replace(0, s.length(), first);
                    return;
                }
                for (View c : cells) c.setBackground(Ui.round(Th.surface2, 14));
                pick.accept("e:" + first);
            }
        });
        er.addView(e);
        body.addView(er);
        return body;
    }
}
