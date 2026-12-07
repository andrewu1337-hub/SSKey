package app.sskey.ui;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.InputStream;

import app.sskey.BuildConfig;
import app.sskey.R;
import app.sskey.core.Backup;
import app.sskey.core.Crypto;
import app.sskey.core.Session;
import app.sskey.core.Vault;
import app.sskey.core.VaultStore;

/** Первый запуск: создать хранилище или восстановить копию с Google Диска. */
public class SetupActivity extends BaseActivity {

    static final int REQ_RESTORE = 11, REQ_BACKUP = 12;

    private LinearLayout box;
    private Uri restoreUri;

    @Override
    protected boolean needsUnlock() {
        return false;
    }

    @Override
    protected boolean finishOnLock() {
        return false;
    }

    @Override
    protected void onLockedClear() {}

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (BuildConfig.DEBUG && Demo.handle(this, getIntent())) return;
        if (VaultStore.exists(this) && !Session.unlocked()) {
            startActivity(new Intent(this, MainActivity.class));
            finish();
            return;
        }
        welcome();
        if (getIntent().getBooleanExtra("restore", false)) openRestorePicker();
        if (BuildConfig.DEBUG && "master".equals(getIntent().getStringExtra("setup"))) stepMaster();
    }

    private void openRestorePicker() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        launchForResult(i, REQ_RESTORE);
    }

    private LinearLayout page() {
        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        sv.setOverScrollMode(View.OVER_SCROLL_NEVER);
        box = Ui.vbox(this);
        box.setPadding(Ui.dp(24), Ui.dp(56), Ui.dp(24), Ui.dp(24));
        sv.addView(box);
        setBody(sv);
        Ui.fadeIn(box, 0);
        return box;
    }

    private void head(String title, String text) {
        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.logo_shield);
        box.addView(logo, Ui.lp(Ui.dp(56), Ui.dp(56)));
        TextView t = Ui.title(this, title);
        t.setPadding(0, Ui.dp(22), 0, Ui.dp(10));
        box.addView(t);
        if (text != null) {
            TextView s = Ui.text(this, text, 16, Th.text2);
            s.setLineSpacing(0, 1.2f);
            s.setPadding(0, 0, 0, Ui.dp(26));
            box.addView(s);
        }
    }

    // ---------- 0. приветствие ----------

    private void welcome() {
        page();
        head("SSAFE", "Пароли, документы, карты и файлы под надёжным замком. Всё шифруется прямо на телефоне — "
                + "даже копия на Google Диске без твоего мастер-пароля бесполезна.");
        box.addView(Ui.grow(this), Ui.lp(1, 0, 1));
        box.addView(Ui.button(this, "Создать хранилище", Ui.PRIMARY, this::stepMaster));
        box.addView(Ui.space(this, 10));
        box.addView(Ui.button(this, "Восстановить из копии", Ui.SECONDARY, this::openRestorePicker));
    }

    // ---------- 1. мастер-пароль ----------

    static int strength(CharSequence s) {
        int len = s.length();
        boolean lo = false, up = false, dg = false, sy = false;
        for (int i = 0; i < len; i++) {
            char c = s.charAt(i);
            if (Character.isLowerCase(c)) lo = true;
            else if (Character.isUpperCase(c)) up = true;
            else if (Character.isDigit(c)) dg = true;
            else sy = true;
        }
        int kinds = (lo ? 1 : 0) + (up ? 1 : 0) + (dg ? 1 : 0) + (sy ? 1 : 0);
        // 0 — слишком короткий (меньше 4), 1 — слабый, 2 — хороший, 3 — отличный
        if (len < 4) return 0;
        int uniq = (int) s.chars().distinct().count();
        int seq = 0;
        for (int i = 1; i < len; i++) if (Math.abs(s.charAt(i) - s.charAt(i - 1)) <= 1) seq++;
        if (len < 8 || uniq < 5 || seq > len * 0.6) return 1;
        if (len >= 16 && kinds >= 3) return 3;
        if ((len >= 12 && kinds >= 2) || (len >= 10 && kinds >= 3)) return 2;
        return 1;
    }

    static String strengthText(int st) {
        switch (st) {
            case 0: return "Минимум 4 символа";
            case 1: return "Слабый: если кто-то получит файл копии, такой пароль можно подобрать";
            case 2: return "Хороший";
            default: return "Отличный";
        }
    }

    private void stepMaster() {
        page();
        head("Мастер-пароль", "Главный ключ ко всему. Нужен при первом входе и при восстановлении с Google Диска. "
                + "Каждый день будешь входить по PIN или отпечатку.\n\nЕго нельзя восстановить: запиши на бумаге и храни отдельно.");
        EditText p1 = Ui.secretInput(this, "Мастер-пароль (от 4 символов)");
        EditText p2 = Ui.secretInput(this, "Повтори мастер-пароль");
        box.addView(p1);
        LinearLayout meter = Ui.hbox(this);
        View[] bars = new View[3];
        for (int i = 0; i < 3; i++) {
            bars[i] = new View(this);
            bars[i].setBackground(Ui.round(Th.surface3, 3));
            LinearLayout.LayoutParams lp = Ui.lp(0, Ui.dp(5), 1);
            lp.setMargins(i == 0 ? 0 : Ui.dp(6), 0, 0, 0);
            meter.addView(bars[i], lp);
        }
        box.addView(meter, Ui.lpm(Ui.MATCH, Ui.WRAP, 4, 0, 4, 6));
        TextView hint = Ui.text(this, "Минимум 4 символа", 13, Th.text3);
        hint.setPadding(Ui.dp(4), 0, 0, Ui.dp(14));
        box.addView(hint);
        box.addView(p2);
        TextView err = Ui.text(this, "", 14, Th.danger);
        err.setPadding(Ui.dp(4), 0, 0, Ui.dp(10));
        box.addView(err);
        p1.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) {}
            public void afterTextChanged(Editable s) {
                int st = strength(s);
                int[] cols = {Th.danger, 0xFFFF9F0A, Th.ok};
                for (int i = 0; i < 3; i++)
                    bars[i].setBackground(Ui.round(i < Math.max(st, s.length() > 0 ? 1 : 0) ? cols[Math.max(0, st - 1)] : Th.surface3, 3));
                hint.setText(strengthText(st));
                hint.setTextColor(st <= 1 ? (s.length() == 0 ? Th.text3 : cols[0]) : Th.text3);
            }
        });
        box.addView(Ui.grow(this), Ui.lp(1, 0, 1));
        final TextView[] next = new TextView[1];
        next[0] = Ui.button(this, "Дальше", Ui.PRIMARY, () -> {
            int st = strength(p1.getText());
            if (st == 0) {
                err.setText("Минимум 4 символа");
                Ui.shake(p1);
                return;
            }
            if (!Ui.sameText(p1, p2)) {
                err.setText("Пароли не совпадают");
                Ui.shake(p2);
                return;
            }
            Runnable create = () -> {
                char[] m = Ui.chars(p1);
                app.sskey.Prefs.weakMaster(this, st <= 1);
                p1.getText().clear();
                p2.getText().clear();
                Ui.hideKeyboard(p1);
                next[0].setEnabled(false);
                next[0].setText("Создаю ключ шифрования…");
                Session.WORK.execute(() -> {
                    try {
                        byte[] dek = VaultStore.create(this, m, Vault.createDefault().toJson());
                        Session.open(this, dek);
                        runOnUiThread(this::stepPin);
                    } catch (Exception e) {
                        runOnUiThread(() -> {
                            err.setText("Ошибка: " + e.getMessage());
                            next[0].setEnabled(true);
                            next[0].setText("Дальше");
                        });
                    } finally {
                        Crypto.wipe(m);
                    }
                });
            };
            if (st == 1) weakMasterConfirm(create);
            else create.run();
        });
        box.addView(next[0]);
        Ui.showKeyboard(p1);
    }

    /** Жёсткое подтверждение, если мастер-пароль слабый. */
    void weakMasterConfirm(Runnable yes) {
        Sheet.confirm(this, "Слабый мастер-пароль",
                "Короткий пароль можно подобрать, если файл копии с Google Диска попадёт чужим. "
                        + "Это главный ключ ко всему — его стоит сделать длиннее (12+ символов или 4 слова). Всё равно использовать?",
                "Использовать такой", true, yes);
    }

    // ---------- 2. PIN ----------

    private void stepPin() {
        Intent i = new Intent(this, LockActivity.class).putExtra(LockActivity.MODE, "setpin").putExtra("fromSettings", true);
        startActivityForResult(i, 21);
    }

    // ---------- 3. отпечаток ----------

    private void stepBio() {
        if (!Bio.available(this)) {
            stepBackup();
            return;
        }
        page();
        ImageView fp = Ui.icon(this, R.drawable.ic_fingerprint, Th.accent, 64);
        box.addView(fp);
        TextView t = Ui.title(this, "Вход по отпечатку");
        t.setPadding(0, Ui.dp(22), 0, Ui.dp(10));
        box.addView(t);
        TextView s = Ui.text(this, "Открывать SSAFE пальцем. Если отпечатки на телефоне поменяются, вход по пальцу "
                + "сам отключится — останутся PIN и мастер-пароль.", 16, Th.text2);
        s.setLineSpacing(0, 1.2f);
        box.addView(s);
        box.addView(Ui.grow(this), Ui.lp(1, 0, 1));
        box.addView(Ui.button(this, "Включить", Ui.PRIMARY, () -> Bio.enable(this, () -> {
            Ui.toast(this, "Отпечаток включён");
            stepBackup();
        }, err -> {
            if (err != null) Ui.toast(this, err);
        })));
        box.addView(Ui.space(this, 8));
        box.addView(Ui.button(this, "Позже", Ui.GHOST, this::stepBackup));
    }

    // ---------- 4. Google Диск ----------

    private void stepBackup() {
        page();
        ImageView ic = Ui.icon(this, R.drawable.ic_cloud, Th.accent, 64);
        box.addView(ic);
        TextView t = Ui.title(this, "Копия на Google Диск");
        t.setPadding(0, Ui.dp(22), 0, Ui.dp(10));
        box.addView(t);
        TextView s = Ui.text(this, "SSAFE сам сохраняет зашифрованную копию после каждого изменения. "
                + "В следующем окне выбери «Google Диск» и папку.\n\nПриложению не нужен интернет — "
                + "файл отправляет само приложение Google Диска.", 16, Th.text2);
        s.setLineSpacing(0, 1.2f);
        box.addView(s);
        box.addView(Ui.grow(this), Ui.lp(1, 0, 1));
        box.addView(Ui.button(this, "Выбрать место", Ui.PRIMARY, () -> BackupUi.pickCreate(this, REQ_BACKUP)));
        box.addView(Ui.space(this, 8));
        box.addView(Ui.button(this, "Позже", Ui.GHOST, this::finishSetup));
    }

    private void finishSetup() {
        startActivity(new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK | Intent.FLAG_ACTIVITY_NEW_TASK));
        finish();
    }

    // ---------- восстановление ----------

    private void stepRestorePassword(String error) {
        page();
        head("Восстановление", "Введи мастер-пароль от этой копии.");
        EditText pw = Ui.secretInput(this, "Мастер-пароль");
        box.addView(pw);
        TextView err = Ui.text(this, error == null ? "" : error, 14, Th.danger);
        err.setPadding(Ui.dp(4), 0, 0, Ui.dp(10));
        box.addView(err);
        box.addView(Ui.grow(this), Ui.lp(1, 0, 1));
        final TextView[] go = new TextView[1];
        go[0] = Ui.button(this, "Восстановить", Ui.PRIMARY, () -> {
            if (pw.length() == 0) return;
            char[] m = new char[pw.length()];
            pw.getText().getChars(0, m.length, m, 0);
            pw.getText().clear();
            Ui.hideKeyboard(pw);
            go[0].setEnabled(false);
            go[0].setText("Проверяю и расшифровываю…");
            final Uri u = restoreUri;
            Session.WORK.execute(() -> {
                try (InputStream in = getContentResolver().openInputStream(u)) {
                    byte[] dek = Backup.restore(this, in, m);
                    Session.open(this, dek);
                    BackupUi.adopt(this, u);
                    runOnUiThread(this::stepPin);
                } catch (VaultStore.WrongSecret e) {
                    runOnUiThread(() -> stepRestorePassword("Неверный мастер-пароль"));
                } catch (Exception e) {
                    runOnUiThread(() -> stepRestorePassword(e.getMessage()));
                } finally {
                    Crypto.wipe(m);
                }
            });
        });
        box.addView(go[0]);
        box.addView(Ui.space(this, 8));
        box.addView(Ui.button(this, "Назад", Ui.GHOST, this::welcome));
        Ui.showKeyboard(pw);
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == REQ_RESTORE) {
            if (res == RESULT_OK && data != null && data.getData() != null) {
                restoreUri = data.getData();
                stepRestorePassword(null);
            }
        } else if (req == 21) {
            if (VaultStore.hasPin(this)) stepBio();
            else stepPin();
        } else if (req == REQ_BACKUP) {
            if (res == RESULT_OK && data != null && data.getData() != null) {
                BackupUi.adopt(this, data.getData());
                Backup.runNow(this, Session.keyCopy(), err -> {
                    Ui.toast(this, err == null ? "Копия сохранена" : "Копия: " + err);
                    root.postDelayed(this::finishSetup, 600);
                });
            }
        }
    }

    @Override
    public void onBackPressed() {
        moveTaskToBack(true);
    }

    View centered(View v) {
        LinearLayout l = Ui.vbox(this);
        l.setGravity(Gravity.CENTER);
        l.addView(v);
        return l;
    }
}
