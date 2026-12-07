package app.sskey.ui;

import android.app.Dialog;
import android.content.Intent;
import android.os.Bundle;
import android.text.format.DateUtils;
import android.view.Gravity;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;

import app.sskey.BuildConfig;
import app.sskey.Prefs;
import app.sskey.R;
import app.sskey.core.Session;
import app.sskey.core.Vault;
import app.sskey.core.VaultStore;

/** Главный экран: ☰ быстрый доступ, избранное, плитки категорий. */
public class MainActivity extends BaseActivity {

    private FrameLayout layer;
    private View dim;
    private LinearLayout drawer;
    private boolean drawerOpen;
    private String pendingKind, pendingRoute;

    @Override
    protected boolean finishOnLock() {
        return false;
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        take(getIntent());
        if (!VaultStore.exists(this)) {
            if (BuildConfig.DEBUG && Demo.wants(getIntent())) {
                startActivity(new Intent(this, SetupActivity.class).putExtras(getIntent()));
            } else {
                Intent si = new Intent(this, SetupActivity.class);
                if (BuildConfig.DEBUG && getIntent().hasExtra("setup")) si.putExtras(getIntent());
                startActivity(si);
            }
            finish();
        }
    }

    @Override
    protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        setIntent(i);
        take(i);
    }

    private void take(Intent i) {
        if (i == null) return;
        if (i.hasExtra("openKind")) pendingKind = i.getStringExtra("openKind");
        if (BuildConfig.DEBUG && i.hasExtra("route")) pendingRoute = i.getStringExtra("route");
        // забираем один раз: при пересоздании экрана (смена темы) не повторяем переход
        i.removeExtra("openKind");
        i.removeExtra("route");
    }

    @Override
    protected void onStart() {
        if (BuildConfig.DEBUG && Demo.wants(getIntent()) && !Session.unlocked() && VaultStore.exists(this)) {
            Demo.unlock(this);
        }
        super.onStart();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!Session.unlocked()) return;
        build();
        if (pendingKind != null) {
            Vault.Category c = Session.vault().catByKind(pendingKind);
            pendingKind = null;
            if (c != null) go(CategoryActivity.class, "cat", c.id);
        }
        if (pendingRoute != null) {
            String r = pendingRoute;
            pendingRoute = null;
            root.postDelayed(() -> Demo.route(this, r), 400);
        }
    }

    @Override
    protected void onLockedClear() {
        super.onLockedClear();
        drawerOpen = false;
    }

    // ---------- главный экран ----------

    private void build() {
        Vault v = Session.vault();
        FrameLayout stack = new FrameLayout(this);
        ScrollView sv = new ScrollView(this);
        sv.setOverScrollMode(View.OVER_SCROLL_NEVER);
        sv.setVerticalScrollBarEnabled(false);
        LinearLayout col = Ui.vbox(this);
        col.setPadding(Ui.dp(16), 0, Ui.dp(16), Ui.dp(32));
        sv.addView(col);

        // верхняя строка: ☰ слева, поиск и замок справа
        LinearLayout bar = Ui.hbox(this);
        bar.setPadding(0, Ui.dp(6), 0, Ui.dp(6));
        FrameLayout menu = Ui.iconBtn(this, R.drawable.ic_menu, Th.text, this::openDrawer);
        bar.addView(menu);
        bar.addView(Ui.grow(this));
        bar.addView(Ui.iconBtn(this, R.drawable.ic_search, Th.text, () -> go(SearchActivity.class)));
        bar.addView(Ui.iconBtn(this, R.drawable.ic_lock, Th.text, () -> Session.lock(this)));
        LinearLayout.LayoutParams bp = Ui.lp(Ui.MATCH, Ui.WRAP);
        bp.setMargins(-Ui.dp(8), 0, -Ui.dp(8), 0);
        col.addView(bar, bp);

        TextView hello = Ui.title(this, greeting());
        hello.setPadding(Ui.dp(2), Ui.dp(4), 0, 0);
        col.addView(hello);
        LinearLayout st = Ui.hbox(this);
        st.setPadding(Ui.dp(2), Ui.dp(4), 0, Ui.dp(6));
        android.widget.ImageView lg = new android.widget.ImageView(this);
        lg.setImageResource(R.drawable.logo_shield);
        st.addView(lg, Ui.lp(Ui.dp(18), Ui.dp(18)));
        TextView status = Ui.oneLine(Ui.text(this, "SSAFE · " + statusLine(v), 14, Th.text2));
        status.setPadding(Ui.dp(8), 0, 0, 0);
        st.addView(status, Ui.lp(0, Ui.WRAP, 1));
        col.addView(st);

        // избранное
        List<Vault.Item> fav = v.favorites();
        if (!fav.isEmpty()) {
            col.addView(Ui.label(this, "Избранное"));
            HorizontalScrollView hs = new HorizontalScrollView(this);
            hs.setHorizontalScrollBarEnabled(false);
            hs.setOverScrollMode(View.OVER_SCROLL_NEVER);
            LinearLayout fl = Ui.hbox(this);
            for (Vault.Item it : fav) fl.addView(favChip(v, it));
            hs.addView(fl);
            LinearLayout.LayoutParams hp = Ui.lp(Ui.MATCH, Ui.WRAP);
            hp.setMargins(-Ui.dp(16), 0, -Ui.dp(16), 0);
            fl.setPadding(Ui.dp(16), 0, Ui.dp(16), 0);
            col.addView(hs, hp);
        }

        col.addView(Ui.label(this, "Категории"));
        List<Vault.Category> cats = v.visibleCats();
        int cols = Math.max(2, Math.min(3, Prefs.gridCols(this)));
        boolean compact = cols == 3;
        int gap = Ui.dp(compact ? 8 : 12);
        LinearLayout row = null;
        int n = cats.size() + 1;
        for (int i = 0; i < n; i++) {
            if (i % cols == 0) {
                row = Ui.hbox(this);
                row.setGravity(Gravity.TOP);
                row.setBaselineAligned(false);
                LinearLayout.LayoutParams rp = Ui.lp(Ui.MATCH, Ui.WRAP);
                rp.bottomMargin = gap;
                col.addView(row, rp);
            }
            View tile = i < cats.size() ? tile(v, cats.get(i), compact) : addTile(compact);
            LinearLayout.LayoutParams p = Ui.lp(0, Ui.MATCH, 1);
            if (i % cols != 0) p.leftMargin = gap;
            row.addView(tile, p);
            Ui.fadeIn(tile, 30L * i);
        }
        for (int k = n % cols; k > 0 && k < cols; k++) {
            // пустышки тоже MATCH по высоте: иначе LinearLayout сжимает строку до 1px
            LinearLayout.LayoutParams p = Ui.lp(0, Ui.MATCH, 1);
            p.leftMargin = gap;
            row.addView(new View(this), p);
        }

        stack.addView(sv, Ui.flp(Ui.MATCH, Ui.MATCH, Gravity.TOP));
        layer = new FrameLayout(this);
        stack.addView(layer, Ui.flp(Ui.MATCH, Ui.MATCH, Gravity.TOP));
        layer.setVisibility(View.GONE);
        setBody(stack);
    }

    private String statusLine(Vault v) {
        String s = Ui.plural(v.items.size(), "запись", "записи", "записей");
        if (Prefs.backupUri(this) == null) return s + " · копия не настроена";
        if (Prefs.backupError(this) != null) return s + " · ошибка копии";
        long t = Prefs.lastBackup(this);
        if (t == 0) return s + " · копия ещё не сделана";
        return s + " · копия " + DateUtils.getRelativeTimeSpanString(t, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS)
                .toString().toLowerCase();
    }

    static String greeting() {
        int h = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY);
        if (h >= 5 && h < 12) return "Доброе утро";
        if (h >= 12 && h < 18) return "Добрый день";
        if (h >= 18 && h < 23) return "Добрый вечер";
        return "Доброй ночи";
    }

    /** Плитка категории: цветная иконка, число записей, название и большая полупрозрачная иконка в углу. */
    private View tile(Vault v, Vault.Category c, boolean compact) {
        int color = Th.catColor(c);
        FrameLayout t = new FrameLayout(this);
        Ui.bg(t, Th.surface, compact ? 20 : 22);
        Ui.clip(t, compact ? 20 : 22);
        t.setMinimumHeight(Ui.dp(compact ? 104 : 118));
        View deco = Icons.view(this, c.icon, color, compact ? 70 : 84);
        deco.setAlpha(Th.dark ? 0.13f : 0.10f);
        deco.setRotation(-14);
        FrameLayout.LayoutParams dlp = Ui.flp(Ui.WRAP, Ui.WRAP, Gravity.BOTTOM | Gravity.END);
        dlp.rightMargin = -Ui.dp(compact ? 14 : 14);
        dlp.bottomMargin = -Ui.dp(compact ? 16 : 14);
        t.addView(deco, dlp);

        LinearLayout in = Ui.vbox(this);
        in.setPadding(Ui.dp(compact ? 12 : 16), Ui.dp(compact ? 12 : 16), Ui.dp(compact ? 10 : 14), Ui.dp(compact ? 10 : 14));
        LinearLayout top = Ui.hbox(this);
        top.setGravity(Gravity.TOP);
        FrameLayout ib = new FrameLayout(this);
        ib.setBackground(Ui.round(Th.soft(color), 13));
        ib.addView(Icons.view(this, c.icon, color, compact ? 20 : 22), Ui.flp(Ui.WRAP, Ui.WRAP, Gravity.CENTER));
        top.addView(ib, Ui.lp(Ui.dp(compact ? 36 : 42), Ui.dp(compact ? 36 : 42)));
        top.addView(Ui.grow(this));
        int cnt = v.count(c.id);
        top.addView(Ui.text(this, cnt == 0 ? "" : String.valueOf(cnt), compact ? 13 : 15, Th.text2, 600));
        in.addView(top);
        in.addView(Ui.grow(this), Ui.lp(1, 0, 1));
        TextView name = Ui.text(this, c.name, compact ? 14 : 16, Th.text, 600);
        name.setMaxLines(2);
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        name.setPadding(0, Ui.dp(10), 0, 0);
        in.addView(name);
        t.addView(in, Ui.flp(Ui.MATCH, Ui.MATCH, Gravity.TOP));
        t.setClickable(true);
        Ui.press(t);
        t.setOnClickListener(x -> go(CategoryActivity.class, "cat", c.id));
        t.setOnLongClickListener(x -> {
            catMenu(c);
            return true;
        });
        return t;
    }

    private View addTile(boolean compact) {
        LinearLayout t = Ui.vbox(this);
        t.setGravity(Gravity.CENTER);
        t.setMinimumHeight(Ui.dp(compact ? 104 : 118));
        t.setPadding(Ui.dp(8), Ui.dp(8), Ui.dp(8), Ui.dp(8));
        t.setBackground(Ui.dashed(compact ? 20 : 22, Th.text3));
        t.addView(Ui.icon(this, R.drawable.ic_plus, Th.text2, 26));
        TextView l = Ui.text(this, "Своя категория", compact ? 13 : 14, Th.text2, 500);
        l.setGravity(Gravity.CENTER);
        l.setMaxLines(2);
        l.setPadding(0, Ui.dp(8), 0, 0);
        t.addView(l);
        t.setClickable(true);
        Ui.press(t);
        t.setOnClickListener(x -> editCategory(null));
        return t;
    }

    private View favChip(Vault v, Vault.Item it) {
        LinearLayout c = Ui.hbox(this);
        c.setPadding(Ui.dp(12), Ui.dp(10), Ui.dp(16), Ui.dp(10));
        Ui.bg(c, Th.surface, 16);
        Vault.Category cat = v.cat(it.cat);
        int icon = Vault.I_VEHICLE.equals(it.kind) ? Icons.vehicle(it.get("vtype")) : 0;
        int fc = Th.catColor(cat);
        View ic = icon != 0 ? Ui.icon(this, icon, fc, 20) : Icons.view(this, cat == null ? "folder" : cat.icon, fc, 20);
        c.addView(ic);
        TextView t = Ui.oneLine(Ui.text(this, it.title.isEmpty() ? "Без названия" : it.title, 15, Th.text, 500));
        t.setMaxWidth(Ui.dp(170));
        t.setPadding(Ui.dp(10), 0, 0, 0);
        c.addView(t);
        LinearLayout.LayoutParams p = Ui.lp(Ui.WRAP, Ui.WRAP);
        p.rightMargin = Ui.dp(8);
        c.setLayoutParams(p);
        c.setClickable(true);
        c.setOnClickListener(x -> ItemActivity.open(this, it));
        return c;
    }

    // ---------- категории ----------

    private void catMenu(Vault.Category c) {
        Vault v = Session.vault();
        Sheet.menu(this, c.name,
                new Sheet.Opt(R.drawable.ic_edit, "Название и иконка", () -> editCategory(c)),
                new Sheet.Opt(R.drawable.ic_up, "Переместить раньше", () -> move(c, -1)),
                new Sheet.Opt(R.drawable.ic_down, "Переместить позже", () -> move(c, 1)),
                c.builtin()
                        ? new Sheet.Opt(R.drawable.ic_eye_off, "Скрыть с главной", () -> {
                    c.hidden = true;
                    Session.save(this);
                    build();
                    Ui.toast(this, "Вернуть можно в Настройках → Категории");
                })
                        : new Sheet.Opt(R.drawable.ic_trash, "Удалить", true, () -> deleteCategory(c)));
    }

    private void move(Vault.Category c, int dir) {
        List<Vault.Category> l = Session.vault().visibleCats();
        int i = l.indexOf(c), j = i + dir;
        if (i < 0 || j < 0 || j >= l.size()) return;
        for (int k = 0; k < l.size(); k++) l.get(k).order = k;
        Vault.Category o = l.get(j);
        int t = o.order;
        o.order = c.order;
        c.order = t;
        Session.save(this);
        build();
    }

    private void deleteCategory(Vault.Category c) {
        Vault v = Session.vault();
        int n = v.count(c.id);
        Sheet.confirm(this, "Удалить «" + c.name + "»?",
                n == 0 ? "Категория пустая." : "Вместе с ней удалятся " + Ui.plural(n, "запись", "записи", "записей") + ". Это нельзя отменить.",
                "Удалить", true, () -> {
                    v.items.removeIf(it -> it.cat.equals(c.id));
                    v.cats.remove(c);
                    Session.save(this);
                    Session.collectGarbage(this);
                    build();
                });
    }

    static final String[][] SUGGEST = {{"Авиабилеты", "plane"}, {"Госдокументы", "crown"}, {"Страховки", "shield"},
            {"Чеки", "receipt"}, {"Еда", "food"}, {"Лайфхаки", "bulb"}, {"Ссылки", "link"}, {"Медицина", "health"},
            {"Работа", "work"}, {"Дом", "home"}};

    void editCategory(Vault.Category c) {
        final String[] icon = {c == null ? "folder" : c.icon};
        LinearLayout body = Ui.vbox(this);
        EditText name = Ui.input(this, "Название", c == null ? null : c.name);
        name.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        body.addView(name);
        final LinearLayout[] grid = new LinearLayout[1];
        if (c == null) {
            body.addView(Ui.label(this, "Идеи"));
            Flow wrap = new Flow(this);
            for (String[] sg : SUGGEST) {
                TextView chip = Ui.chip(this, sg[0], false, () -> {
                    name.setText(sg[0]);
                    name.setSelection(name.length());
                    icon[0] = sg[1];
                    LinearLayout g = Pickers.iconGrid(this, sg[1], k -> icon[0] = k);
                    int idx = body.indexOfChild(grid[0]);
                    body.removeView(grid[0]);
                    grid[0] = g;
                    body.addView(g, idx);
                });
                wrap.addView(chip);
            }
            body.addView(wrap);
        }
        // цвет категории
        final String[] color = {c == null ? null : c.color};
        body.addView(Ui.label(this, "Цвет"));
        android.widget.HorizontalScrollView hs = new android.widget.HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout cr = Ui.hbox(this);
        hs.addView(cr);
        final List<View> dots = new java.util.ArrayList<>();
        int[] pal = new int[Th.CAT_COLORS.length + 1];
        System.arraycopy(Th.CAT_COLORS, 0, pal, 1, Th.CAT_COLORS.length);
        for (int col0 : pal) {
            final String hex = col0 == 0 ? null : BankCardView.hex(col0);
            View dot = new View(this);
            dot.setTag(hex == null ? "" : hex);
            Runnable paint = () -> {
                for (View d : dots) {
                    String h = (String) d.getTag();
                    int cc = h.isEmpty() ? (c == null ? Th.accent : defaultColor(c)) : BankCardView.parse(h, 0);
                    android.graphics.drawable.GradientDrawable g = Ui.circle(cc);
                    boolean sel = (color[0] == null && h.isEmpty()) || h.equals(color[0]);
                    g.setStroke(Ui.dp(sel ? 3 : 1), sel ? Th.text : Th.stroke);
                    d.setBackground(g);
                }
            };
            dot.setOnClickListener(x -> {
                color[0] = hex;
                paint.run();
            });
            dots.add(dot);
            LinearLayout.LayoutParams dp = Ui.lp(Ui.dp(38), Ui.dp(38));
            dp.rightMargin = Ui.dp(10);
            cr.addView(dot, dp);
            paint.run();
        }
        body.addView(hs);
        body.addView(Ui.label(this, "Иконка"));
        grid[0] = Pickers.iconGrid(this, icon[0], k -> icon[0] = k);
        body.addView(grid[0]);
        body.addView(Ui.space(this, 14));
        final Dialog[] dd = new Dialog[1];
        body.addView(Ui.button(this, c == null ? "Создать" : "Сохранить", Ui.PRIMARY, () -> {
            String nm = name.getText().toString().trim();
            if (nm.isEmpty()) {
                Ui.shake(name);
                return;
            }
            if (c == null) Session.vault().addCategory(nm, icon[0]).color = color[0];
            else {
                c.name = nm;
                c.icon = icon[0];
                c.color = color[0];
            }
            Session.save(this);
            Ui.hideKeyboard(name);
            dd[0].dismiss();
            build();
        }));
        dd[0] = Sheet.show(this, c == null ? "Новая категория" : "Категория", body);
    }

    /** Цвет категории «по умолчанию» (без своего выбора). */
    static int defaultColor(Vault.Category c) {
        String keep = c.color;
        c.color = null;
        int col = Th.catColor(c);
        c.color = keep;
        return col;
    }

    // ---------- ☰ быстрый доступ ----------

    void openDrawer() {
        if (drawerOpen || layer == null) return;
        drawerOpen = true;
        layer.removeAllViews();
        layer.setVisibility(View.VISIBLE);
        dim = new View(this);
        dim.setBackgroundColor(0x99000000);
        dim.setAlpha(0f);
        dim.setOnClickListener(x -> closeDrawer());
        layer.addView(dim, Ui.flp(Ui.MATCH, Ui.MATCH, Gravity.TOP));

        drawer = Ui.vbox(this);
        drawer.setBackground(Ui.round(Th.surfaceSolid, 0));
        int w = Math.min(Ui.dp(330), (int) (getResources().getDisplayMetrics().widthPixels * 0.84f));
        ScrollView sv = new ScrollView(this);
        sv.setOverScrollMode(View.OVER_SCROLL_NEVER);
        sv.setVerticalScrollBarEnabled(false);
        LinearLayout col = Ui.vbox(this);
        col.setPadding(Ui.dp(14), Ui.dp(14), Ui.dp(14), Ui.dp(24));
        sv.addView(col);
        drawer.addView(sv, Ui.lp(Ui.MATCH, Ui.MATCH));

        LinearLayout head = Ui.hbox(this);
        head.setPadding(Ui.dp(6), Ui.dp(8), 0, Ui.dp(16));
        android.widget.ImageView logo = new android.widget.ImageView(this);
        logo.setImageResource(R.drawable.logo_shield);
        head.addView(logo, Ui.lp(Ui.dp(34), Ui.dp(34)));
        TextView ht = Ui.text(this, "SSAFE", 20, Th.text, 700);
        ht.setPadding(Ui.dp(12), 0, 0, 0);
        head.addView(ht);
        col.addView(head);

        Vault v = Session.vault();
        col.addView(dItem(R.drawable.ic_search, "Поиск", null, () -> go(SearchActivity.class)));
        col.addView(dItem(R.drawable.ic_star, "Избранное", String.valueOf(v.favorites().size()),
                () -> go(CategoryActivity.class, "cat", CategoryActivity.FAV)));
        col.addView(dItem(R.drawable.ic_clock, "Недавние", null, () -> go(CategoryActivity.class, "cat", CategoryActivity.RECENT)));
        col.addView(Ui.label(this, "Категории"));
        for (Vault.Category c : v.visibleCats()) {
            int cnt = v.count(c.id);
            col.addView(dItemView(Icons.view(this, c.icon, Th.catColor(c), 22), c.name, cnt == 0 ? null : String.valueOf(cnt),
                    () -> go(CategoryActivity.class, "cat", c.id)));
        }
        col.addView(dItem(R.drawable.ic_plus, "Своя категория", null, () -> editCategory(null)));
        col.addView(Ui.label(this, "Приложение"));
        col.addView(dItem(R.drawable.ic_cloud, "Копия на Google Диск", null, () -> go(SettingsActivity.class, "section", "backup")));
        col.addView(dItem(R.drawable.ic_settings, "Настройки", null, () -> go(SettingsActivity.class)));
        col.addView(dItem(R.drawable.ic_lock, "Заблокировать", null, () -> Session.lock(this)));

        FrameLayout.LayoutParams dp = Ui.flp(w, Ui.MATCH, Gravity.START);
        layer.addView(drawer, dp);
        drawer.setTranslationX(-w);
        drawer.animate().translationX(0).setDuration(260).setInterpolator(new DecelerateInterpolator(2f)).start();
        dim.animate().alpha(1f).setDuration(260).start();
    }

    private View dItem(int icon, String label, String badge, Runnable r) {
        return dItemView(Ui.icon(this, icon, Th.text, 22), label, badge, r);
    }

    private View dItemView(View icon, String label, String badge, Runnable r) {
        LinearLayout row = Ui.hbox(this);
        row.setPadding(Ui.dp(10), Ui.dp(12), Ui.dp(12), Ui.dp(12));
        FrameLayout ib = new FrameLayout(this);
        ib.addView(icon, Ui.flp(Ui.WRAP, Ui.WRAP, Gravity.CENTER));
        row.addView(ib, Ui.lp(Ui.dp(28), Ui.dp(28)));
        TextView t = Ui.oneLine(Ui.text(this, label, 16, Th.text, 500));
        t.setPadding(Ui.dp(14), 0, 0, 0);
        row.addView(t, Ui.lp(0, Ui.WRAP, 1));
        if (badge != null) row.addView(Ui.text(this, badge, 14, Th.text3, 500));
        Ui.bg(row, 0, 14);
        row.setClickable(true);
        row.setOnClickListener(x -> {
            closeDrawer();
            root.postDelayed(r, 120);
        });
        return row;
    }

    void closeDrawer() {
        if (!drawerOpen) return;
        drawerOpen = false;
        drawer.animate().translationX(-drawer.getWidth()).setDuration(220).setInterpolator(new DecelerateInterpolator()).start();
        dim.animate().alpha(0f).setDuration(220).withEndAction(() -> {
            layer.removeAllViews();
            layer.setVisibility(View.GONE);
        }).start();
    }

    @Override
    public void onBackPressed() {
        if (drawerOpen) {
            closeDrawer();
            return;
        }
        super.onBackPressed();
    }
}
