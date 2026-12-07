package app.sskey.ui;

import android.app.Dialog;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.format.DateUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import app.sskey.BuildConfig;
import app.sskey.Prefs;
import app.sskey.R;
import app.sskey.core.Backup;
import app.sskey.core.Crypto;
import app.sskey.core.Session;
import app.sskey.core.Vault;
import app.sskey.core.VaultStore;

/** Настройки: тема, защита, категории, Google Диск, о приложении. */
public class SettingsActivity extends BaseActivity {

    static final int REQ_BACKUP = 61, REQ_WALL = 62;
    public static int themeVersion;

    private LinearLayout col;
    private ScrollView sv;
    private View backupAnchor;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (Session.unlocked()) build();
        if ("backup".equals(getIntent().getStringExtra("section")))
            root.postDelayed(() -> {
                if (backupAnchor != null) sv.smoothScrollTo(0, backupAnchor.getTop() - Ui.dp(10));
            }, 250);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (Session.unlocked() && col != null) build();
    }

    private void build() {
        int y = sv == null ? 0 : sv.getScrollY();
        LinearLayout page = Ui.vbox(this);
        page.addView(Ui.topBar(this, R.drawable.ic_back, this::finish, ""));
        sv = new ScrollView(this);
        sv.setOverScrollMode(View.OVER_SCROLL_NEVER);
        sv.setVerticalScrollBarEnabled(false);
        col = Ui.vbox(this);
        col.setPadding(Ui.dp(16), 0, Ui.dp(16), Ui.dp(40));
        sv.addView(col);
        page.addView(sv, Ui.lp(Ui.MATCH, 0, 1));
        setBody(page);

        TextView t = Ui.title(this, "Настройки");
        t.setPadding(Ui.dp(2), Ui.dp(2), 0, Ui.dp(6));
        col.addView(t);

        // --- вид ---
        col.addView(Ui.label(this, "Оформление"));
        String th = Prefs.theme(this);
        LinearLayout seg = Ui.hbox(this);
        seg.setPadding(Ui.dp(4), Ui.dp(4), Ui.dp(4), Ui.dp(4));
        seg.setBackground(Ui.round(Th.surface, 16));
        seg.addView(segBtn("Тёмная", "dark".equals(th), () -> setTheme("dark")), Ui.lp(0, Ui.dp(44), 1));
        seg.addView(segBtn("Светлая", "light".equals(th), () -> setTheme("light")), Ui.lp(0, Ui.dp(44), 1));
        seg.addView(segBtn("Как в системе", "system".equals(th), () -> setTheme("system")), Ui.lp(0, Ui.dp(44), 1));
        col.addView(seg);

        LinearLayout look = Ui.vbox(this);
        look.setPadding(Ui.dp(16), Ui.dp(14), Ui.dp(16), Ui.dp(16));
        look.setBackground(Ui.round(Th.surface, 18));
        LinearLayout.LayoutParams lkp = Ui.lp(Ui.MATCH, Ui.WRAP);
        lkp.topMargin = Ui.dp(10);
        col.addView(look, lkp);

        // цвет иконок и кнопок
        look.addView(Ui.text(this, "Цвет иконок и кнопок", 15, Th.text, 600));
        android.widget.HorizontalScrollView hs = new android.widget.HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout cr = Ui.hbox(this);
        cr.setPadding(0, Ui.dp(10), 0, Ui.dp(6));
        hs.addView(cr);
        int cur = Prefs.accent(this);
        for (int a : Th.ACCENTS) {
            View dot = new View(this);
            int shown = a == 0 ? (Th.dark ? 0xFFC8925A : 0xFF8B5E34) : a;
            android.graphics.drawable.GradientDrawable g = Ui.circle(shown);
            boolean sel = a == cur;
            g.setStroke(Ui.dp(sel ? 3 : 1), sel ? Th.text : Th.stroke);
            dot.setBackground(g);
            dot.setOnClickListener(v -> {
                Prefs.accent(this, a);
                restyle();
            });
            LinearLayout.LayoutParams dp = Ui.lp(Ui.dp(38), Ui.dp(38));
            dp.rightMargin = Ui.dp(10);
            cr.addView(dot, dp);
        }
        look.addView(hs);
        IosSwitch multi = new IosSwitch(this, "multi".equals(Prefs.iconMode(this)), on -> {
            Prefs.iconMode(this, on ? "multi" : "one");
            restyle();
        });
        look.addView(switchLine("Свой цвет у каждой категории", multi));

        // фон
        TextView bgl = Ui.text(this, "Фон", 15, Th.text, 600);
        bgl.setPadding(0, Ui.dp(16), 0, Ui.dp(10));
        look.addView(bgl);
        String bgm = Prefs.bg(this);
        Flow bgs = new Flow(this);
        bgs.addView(Ui.chip(this, "Чёрный", "black".equals(bgm), () -> {
            Prefs.bg(this, "black");
            restyle();
        }));
        bgs.addView(Ui.chip(this, "Свечение", "glow".equals(bgm), () -> {
            Prefs.bg(this, "glow");
            restyle();
        }));
        bgs.addView(Ui.chip(this, Prefs.wallpaper(this) == null ? "Своё фото…" : "Своё фото", "photo".equals(bgm), () -> {
            if (Prefs.wallpaper(this) == null) Importer.pickImages(this, REQ_WALL, false);
            else {
                Prefs.bg(this, "photo");
                restyle();
            }
        }));
        look.addView(bgs);
        if (Prefs.wallpaper(this) != null) {
            LinearLayout wr = Ui.hbox(this);
            wr.setPadding(0, Ui.dp(10), 0, 0);
            wr.addView(Ui.button(this, "Другое фото", Ui.SECONDARY, () -> Importer.pickImages(this, REQ_WALL, false)), Ui.lp(0, Ui.WRAP, 1));
            wr.addView(Ui.space(this, 0), Ui.lp(Ui.dp(10), 1));
            wr.addView(Ui.button(this, "Убрать фото", Ui.DANGER, () -> {
                Prefs.wallpaper(this, null);
                if ("photo".equals(Prefs.bg(this))) Prefs.bg(this, "glow");
                Session.collectGarbage(this);
                restyle();
            }), Ui.lp(0, Ui.WRAP, 1));
            look.addView(wr);
        }

        // прозрачность плиток
        LinearLayout tr = Ui.hbox(this);
        tr.setPadding(0, Ui.dp(18), 0, 0);
        tr.addView(Ui.text(this, "Прозрачность плиток", 15, Th.text, 600), Ui.lp(0, Ui.WRAP, 1));
        TextView tv = Ui.text(this, Prefs.tileAlpha(this) + " %", 15, Th.text2, 600);
        tr.addView(tv);
        look.addView(tr);
        android.widget.SeekBar sb = new android.widget.SeekBar(this);
        sb.setMax(80);
        sb.setProgress(Prefs.tileAlpha(this));
        sb.setProgressTintList(android.content.res.ColorStateList.valueOf(Th.accent));
        sb.setThumbTintList(android.content.res.ColorStateList.valueOf(Th.accent));
        sb.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(Th.surface3));
        sb.setOnSeekBarChangeListener(new android.widget.SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(android.widget.SeekBar b, int v, boolean user) {
                tv.setText(v + " %");
                look.getBackground().setAlpha(Math.round(255 * (100 - v) / 100f));
            }
            public void onStartTrackingTouch(android.widget.SeekBar b) {}
            public void onStopTrackingTouch(android.widget.SeekBar b) {
                Prefs.tileAlpha(SettingsActivity.this, b.getProgress());
                restyle();
            }
        });
        look.addView(sb, Ui.lpm(Ui.MATCH, Ui.WRAP, -12, 6, -12, 0));
        TextView th2 = Ui.text(this, "Лучше всего смотрится со свечением или своим фото на фоне.", 13, Th.text3);
        th2.setPadding(0, Ui.dp(4), 0, 0);
        look.addView(th2);

        // плиток в ряд
        LinearLayout gr = Ui.hbox(this);
        gr.setPadding(0, Ui.dp(16), 0, 0);
        gr.addView(Ui.text(this, "Плиток в ряд на главной", 15, Th.text, 600), Ui.lp(0, Ui.WRAP, 1));
        int gc = Prefs.gridCols(this);
        TextView two = Ui.chip(this, "2", gc != 3, () -> {
            Prefs.gridCols(this, 2);
            restyle();
        });
        TextView three = Ui.chip(this, "3", gc == 3, () -> {
            Prefs.gridCols(this, 3);
            restyle();
        });
        two.setMinWidth(Ui.dp(44));
        two.setGravity(Gravity.CENTER);
        three.setMinWidth(Ui.dp(44));
        three.setGravity(Gravity.CENTER);
        ((LinearLayout.LayoutParams) two.getLayoutParams()).bottomMargin = 0;
        ((LinearLayout.LayoutParams) three.getLayoutParams()).bottomMargin = 0;
        ((LinearLayout.LayoutParams) three.getLayoutParams()).rightMargin = 0;
        gr.addView(two);
        gr.addView(three);
        look.addView(gr);

        // --- защита ---
        col.addView(Ui.label(this, "Защита"));
        java.util.List<View> sec = new java.util.ArrayList<>();
        if (Bio.available(this)) {
            IosSwitch sw = new IosSwitch(this, VaultStore.hasBio(this), on -> {
                if (on) Bio.enable(this, () -> {
                    Ui.toast(this, "Отпечаток включён");
                    build();
                }, err -> {
                    if (err != null) Ui.toast(this, err);
                    build();
                });
                else {
                    VaultStore.removeBio(this);
                    Ui.toast(this, "Вход по отпечатку выключен");
                    build();
                }
            });
            sec.add(Ui.row(this, R.drawable.ic_fingerprint, "Вход по отпечатку", null, sw, null));
            if (Finger.available(this) && Bio.promptAvailable(this)) {
                boolean fo = "finger".equals(Prefs.bioMode(this));
                sec.add(Ui.row(this, R.drawable.ic_fingerprint, "Чем входить", fo ? "Только отпечаток" : "Отпечаток или лицо",
                        Ui.chevron(this), () -> Sheet.menu(this, "Чем входить",
                                new Sheet.Opt(fo ? R.drawable.ic_check : 0, "Только отпечаток пальца", () -> {
                                    Prefs.bioMode(this, "finger");
                                    build();
                                }),
                                new Sheet.Opt(!fo ? R.drawable.ic_check : 0, "Отпечаток или лицо (окно системы)", () -> {
                                    Prefs.bioMode(this, "any");
                                    build();
                                }))));
            }
        }
        sec.add(Ui.row(this, R.drawable.ic_clock, "Автоблокировка", lockName(Prefs.autoLock(this)), Ui.chevron(this), this::pickAutoLock));
        sec.add(Ui.row(this, R.drawable.ic_lock, "Сменить PIN", null, Ui.chevron(this), () ->
                startActivity(new Intent(this, LockActivity.class).putExtra(LockActivity.MODE, "setpin").putExtra("fromSettings", true))));
        sec.add(Ui.row(this, R.drawable.ic_key, "Сменить мастер-пароль", null, Ui.chevron(this), this::changeMaster));
        sec.add(Ui.row(this, R.drawable.ic_copy, "Очищать буфер обмена", "через " + Prefs.clipSeconds(this) + " секунд",
                Ui.chevron(this), this::pickClip));
        IosSwitch shots = new IosSwitch(this, !Prefs.allowScreenshots(this), on -> {
            Prefs.allowScreenshots(this, !on);
            applySecure();
            Ui.toast(this, on ? "Скриншоты SSAFE запрещены" : "Скриншоты разрешены");
        });
        sec.add(Ui.row(this, R.drawable.ic_camera, "Запретить скриншоты", "и превью в списке приложений", shots, null));
        col.addView(Ui.group(this, sec.toArray(new View[0])));

        // --- категории ---
        col.addView(Ui.label(this, "Категории на главной"));
        Vault v = Session.vault();
        java.util.List<Vault.Category> cats = new java.util.ArrayList<>(v.cats);
        java.util.Collections.sort(cats, (a, c) -> Integer.compare(a.order, c.order));
        View[] rows = new View[cats.size()];
        for (int i = 0; i < cats.size(); i++) {
            Vault.Category c = cats.get(i);
            IosSwitch sw = new IosSwitch(this, !c.hidden, on -> {
                c.hidden = !on;
                Session.save(this);
            });
            LinearLayout r = Ui.row(this, 0, c.name, Ui.plural(v.count(c.id), "запись", "записи", "записей"), sw, null);
            View ic = Icons.view(this, c.icon, Th.text, 20);
            r.addView(ic, 0);
            ((LinearLayout.LayoutParams) ic.getLayoutParams()).rightMargin = Ui.dp(14);
            rows[i] = r;
        }
        col.addView(Ui.group(this, rows));

        // --- Google Диск ---
        TextView bl = Ui.label(this, "Копия на Google Диск");
        backupAnchor = bl;
        col.addView(bl);
        String st;
        if (Prefs.backupUri(this) == null) st = "Не настроено";
        else if (Prefs.backupError(this) != null) st = "Ошибка: " + Prefs.backupError(this);
        else if (Prefs.lastBackup(this) == 0) st = "Ещё не сохранялась";
        else st = "Сохранена " + DateUtils.getRelativeTimeSpanString(Prefs.lastBackup(this), System.currentTimeMillis(),
                    DateUtils.MINUTE_IN_MILLIS).toString().toLowerCase();
        View where = Ui.row(this, R.drawable.ic_cloud, "Файл копии", BackupUi.where(this), Ui.chevron(this),
                () -> BackupUi.pickCreate(this, REQ_BACKUP));
        IosSwitch auto = new IosSwitch(this, Prefs.autoBackup(this), on -> {
            Prefs.autoBackup(this, on);
            if (on) Backup.scheduleAuto(this);
        });
        View autoRow = Ui.row(this, R.drawable.ic_upload, "Сохранять автоматически", "после каждого изменения", auto, null);
        View now = Ui.row(this, R.drawable.ic_check, "Сохранить сейчас", st, null, () -> {
            if (Prefs.backupUri(this) == null) {
                BackupUi.pickCreate(this, REQ_BACKUP);
                return;
            }
            Ui.toast(this, "Сохраняю…");
            Backup.runNow(this, Session.keyCopy(), err -> {
                Ui.toast(this, err == null ? "Копия сохранена" : "Ошибка: " + err);
                build();
            });
        });
        View restore = Ui.row(this, R.drawable.ic_download, "Восстановить из копии", "заменит данные на этом телефоне", Ui.chevron(this),
                () -> Sheet.confirm(this, "Восстановить из копии?",
                        "Текущие данные на телефоне заменятся данными из файла копии. Понадобится мастер-пароль от копии.",
                        "Выбрать файл", false, () -> {
                            startActivity(new Intent(this, SetupActivity.class).putExtra("restore", true));
                        }));
        col.addView(Ui.group(this, where, autoRow, now, restore));
        if (Prefs.weakMaster(this)) {
            TextView warn = Ui.text(this, "⚠ Мастер-пароль короткий. Копию в облаке можно подобрать — "
                    + "смени его на длиннее (12+ символов или 4 слова).", 13, Th.danger);
            warn.setPadding(Ui.dp(6), Ui.dp(8), Ui.dp(6), 0);
            warn.setClickable(true);
            warn.setOnClickListener(x -> changeMaster());
            col.addView(warn);
        }
        TextView note = Ui.text(this, "Копия зашифрована мастер-паролем. Google или кто-то с доступом к твоему Диску "
                + "увидит только набор случайных байтов.", 13, Th.text3);
        note.setPadding(Ui.dp(6), Ui.dp(8), Ui.dp(6), 0);
        col.addView(note);

        // --- о приложении ---
        col.addView(Ui.label(this, "О приложении"));
        View ver = Ui.row(this, R.drawable.ic_shield, "SSAFE", "Версия " + BuildConfig.VERSION_NAME, null, null);
        View upd = Ui.row(this, R.drawable.ic_download, "Скачать новую версию", "страница сборок на GitHub", Ui.chevron(this), () -> {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/andrewu1337-hub/SSKey/releases/latest")));
            } catch (Exception e) {
                Ui.toast(this, "Нет браузера");
            }
        });
        View how = Ui.row(this, R.drawable.ic_shield, "Как устроена защита", null, Ui.chevron(this), this::howItWorks);
        col.addView(Ui.group(this, ver, upd, how));

        col.addView(Ui.space(this, 28));
        col.addView(Ui.button(this, "Удалить все данные с телефона", Ui.DANGER, this::wipe));
        final int fy = y;
        sv.post(() -> sv.scrollTo(0, fy));
    }

    /** Применить изменения оформления сразу (без перезапуска экрана). */
    private void restyle() {
        themeVersion++;
        Th.load(this);
        applyBackground();
        build();
        app.sskey.sys.QuickWidget.refresh(this);
    }

    private View switchLine(String label, IosSwitch sw) {
        LinearLayout r = Ui.hbox(this);
        r.setPadding(0, Ui.dp(10), 0, 0);
        TextView t = Ui.text(this, label, 15, Th.text, 500);
        r.addView(t, Ui.lp(0, Ui.WRAP, 1));
        r.addView(sw);
        return r;
    }

    private View segBtn(String label, boolean on, Runnable r) {
        TextView t = Ui.text(this, label, 14, on ? Th.onAccent : Th.text, 600);
        Ui.fit(t, 10);
        t.setPadding(Ui.dp(4), 0, Ui.dp(4), 0);
        t.setGravity(Gravity.CENTER);
        Ui.bg(t, on ? Th.accent : 0, 12);
        t.setClickable(true);
        t.setOnClickListener(v -> r.run());
        return t;
    }

    private void setTheme(String t) {
        Prefs.theme(this, t);
        themeVersion++;
        recreate();
    }

    static String lockName(long ms) {
        if (ms <= 0) return "Сразу";
        if (ms < 60_000) return "Через " + ms / 1000 + " секунд";
        return "Через " + Ui.plural((int) (ms / 60_000), "минуту", "минуты", "минут");
    }

    private void pickAutoLock() {
        long[] opts = {0, 30_000, 60_000, 120_000, 300_000};
        Sheet.Opt[] o = new Sheet.Opt[opts.length];
        for (int i = 0; i < opts.length; i++) {
            long ms = opts[i];
            o[i] = new Sheet.Opt(ms == Prefs.autoLock(this) ? R.drawable.ic_check : 0, lockName(ms), () -> {
                Prefs.autoLock(this, ms);
                build();
            });
        }
        Sheet.menu(this, "Блокировать в фоне", o);
    }

    private void pickClip() {
        int[] opts = {15, 30, 60, 120};
        Sheet.Opt[] o = new Sheet.Opt[opts.length];
        for (int i = 0; i < opts.length; i++) {
            int s = opts[i];
            o[i] = new Sheet.Opt(s == Prefs.clipSeconds(this) ? R.drawable.ic_check : 0, "Через " + s + " секунд", () -> {
                Prefs.clipSeconds(this, s);
                build();
            });
        }
        Sheet.menu(this, "Очищать буфер обмена", o);
    }

    private void changeMaster() {
        LinearLayout body = Ui.vbox(this);
        EditText cur = Ui.secretInput(this, "Текущий мастер-пароль");
        EditText n1 = Ui.secretInput(this, "Новый (от 4 символов)");
        EditText n2 = Ui.secretInput(this, "Повтори новый");
        TextView err = Ui.text(this, "", 14, Th.danger);
        err.setPadding(Ui.dp(4), 0, 0, Ui.dp(10));
        body.addView(cur);
        body.addView(n1);
        body.addView(n2);
        body.addView(err);
        final Dialog[] dd = new Dialog[1];
        final TextView[] btn = new TextView[1];
        btn[0] = Ui.button(this, "Сменить", Ui.PRIMARY, () -> {
            int st = SetupActivity.strength(n1.getText());
            if (st == 0) {
                err.setText("Новый пароль: минимум 4 символа");
                return;
            }
            if (!Ui.sameText(n1, n2)) {
                err.setText("Новые пароли не совпадают");
                return;
            }
            Runnable go = () -> doChangeMaster(cur, n1, err, btn, dd);
            if (st == 1) Sheet.confirm(this, "Слабый мастер-пароль",
                    "Короткий пароль можно подобрать, если файл копии попадёт чужим. Всё равно поставить?",
                    "Поставить такой", true, go);
            else go.run();
        });
        body.addView(btn[0]);
        dd[0] = Sheet.show(this, "Мастер-пароль", body);
        Ui.showKeyboard(cur);
    }

    private void doChangeMaster(EditText cur, EditText n1, TextView err, TextView[] btn, Dialog[] dd) {
        {
            char[] c = Ui.chars(cur);
            char[] n = Ui.chars(n1);
            boolean weak = SetupActivity.strength(n1.getText()) <= 1;
            btn[0].setEnabled(false);
            btn[0].setText("Меняю…");
            Session.WORK.execute(() -> {
                byte[] k = null, check = null;
                try {
                    check = VaultStore.unlockMaster(this, c);
                    k = Session.keyCopy();
                    if (!Crypto.equal(check, k)) throw new VaultStore.WrongSecret();
                    VaultStore.changeMaster(this, k, n);
                    Prefs.weakMaster(this, weak);
                    runOnUiThread(() -> {
                        dd[0].dismiss();
                        Ui.toast(this, "Мастер-пароль изменён");
                        Backup.scheduleAuto(this);
                        build();
                    });
                } catch (VaultStore.WrongSecret e) {
                    runOnUiThread(() -> {
                        err.setText("Текущий пароль неверный");
                        btn[0].setEnabled(true);
                        btn[0].setText("Сменить");
                    });
                } catch (Exception e) {
                    runOnUiThread(() -> {
                        err.setText("Ошибка: " + e.getMessage());
                        btn[0].setEnabled(true);
                        btn[0].setText("Сменить");
                    });
                } finally {
                    Crypto.wipe(c);
                    Crypto.wipe(n);
                    Crypto.wipe(k);
                    Crypto.wipe(check);
                }
            });
        }
    }

    private void howItWorks() {
        LinearLayout body = Ui.vbox(this);
        String[][] pts = {
                {"Шифрование на телефоне", "Всё — заметки, фото, файлы, карты — шифруется AES-256-GCM до записи на диск. Без ключа файлы — случайный шум."},
                {"Мастер-пароль", "Ключ получается из пароля через Argon2id (64 МБ памяти). Подбирать пароль очень дорого даже на мощных компьютерах."},
                {"PIN и отпечаток", "Работают только на этом телефоне: ключ спрятан в защищённом чипе (Keystore). После 5 неверных PIN нужен мастер-пароль."},
                {"Google Диск", "На Диск уходит уже зашифрованный файл. У приложения нет доступа в интернет вообще."},
                {"Скриншоты", "Экраны SSAFE нельзя заснять, и они не видны в списке открытых приложений."},
                {"Буфер обмена", "Скопированные пароли помечаются как секретные и стираются автоматически."}};
        for (String[] p : pts) {
            TextView t = Ui.text(this, p[0], 16, Th.text, 600);
            t.setPadding(Ui.dp(4), Ui.dp(8), 0, Ui.dp(2));
            body.addView(t);
            TextView s = Ui.text(this, p[1], 14, Th.text2);
            s.setLineSpacing(0, 1.15f);
            s.setPadding(Ui.dp(4), 0, Ui.dp(4), Ui.dp(8));
            body.addView(s);
        }
        Sheet.show(this, "Как устроена защита", body);
    }

    private void wipe() {
        Sheet.confirm(this, "Удалить всё?", "Все данные SSAFE на этом телефоне будут стёрты. Копия на Google Диске останется. "
                + "Без копии данные не вернуть.", "Удалить навсегда", true, () -> {
            LinearLayout body = Ui.vbox(this);
            EditText e = Ui.input(this, "Напиши УДАЛИТЬ", null);
            body.addView(e);
            final Dialog[] dd = new Dialog[1];
            body.addView(Ui.button(this, "Стереть", Ui.DANGER, () -> {
                if (!"УДАЛИТЬ".equals(e.getText().toString().trim().toUpperCase())) {
                    Ui.shake(e);
                    return;
                }
                dd[0].dismiss();
                Session.lock(this);
                VaultStore.wipe(this);
                Prefs.backupUri(this, null);
                startActivity(new Intent(this, SetupActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK | Intent.FLAG_ACTIVITY_NEW_TASK));
                finish();
            }));
            dd[0] = Sheet.show(this, "Последнее подтверждение", body);
        });
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == REQ_WALL && res == RESULT_OK && Session.unlocked()) {
            java.util.List<Uri> u = Importer.uris(data);
            if (u.isEmpty()) return;
            Ui.toast(this, "Ставлю фон…");
            Session.WORK.execute(() -> {
                try {
                    byte[][] img = Images.prepare(this, u.get(0));
                    String id = Session.putBlob(this, img[0]);
                    Crypto.wipe(img[0]);
                    Crypto.wipe(img[1]);
                    runOnUiThread(() -> {
                        Prefs.wallpaper(this, id);
                        Prefs.bg(this, "photo");
                        if (Prefs.tileAlpha(this) == 0) Prefs.tileAlpha(this, 25);
                        Session.collectGarbage(this);
                        restyle();
                    });
                } catch (Exception e) {
                    runOnUiThread(() -> Ui.toast(this, "Не получилось: " + e.getMessage()));
                }
            });
            return;
        }
        if (req == REQ_BACKUP && res == RESULT_OK && data != null && data.getData() != null && Session.unlocked()) {
            BackupUi.adopt(this, data.getData());
            Ui.toast(this, "Сохраняю копию…");
            Backup.runNow(this, Session.keyCopy(), err -> {
                Ui.toast(this, err == null ? "Копия сохранена" : "Ошибка: " + err);
                build();
            });
        }
    }
}
