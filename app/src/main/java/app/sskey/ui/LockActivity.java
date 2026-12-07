package app.sskey.ui;

import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import app.sskey.R;
import app.sskey.core.Crypto;
import app.sskey.core.Session;
import app.sskey.core.VaultStore;

/**
 * Экран замка. Режимы:
 *  unlock — вход по PIN / отпечатку / мастер-паролю;
 *  setpin — задать новый PIN (после входа мастер-паролем или из настроек).
 */
public class LockActivity extends BaseActivity {

    /** Сколько экранов замка (режим входа) сейчас живо, и когда последний раз его просили открыть. */
    public static int alive;
    public static long requestedAt;
    public static final String MODE = "mode";

    private LinearLayout box;
    private TextView sub;
    private PinPad pad;
    private boolean setPinMode, bioAsked;
    private char[] firstPin;
    private boolean countsAlive;

    @Override
    protected boolean needsUnlock() {
        return setPinMode;
    }

    @Override
    protected boolean finishOnLock() {
        return setPinMode;
    }

    @Override
    protected void onCreate(Bundle b) {
        setPinMode = "setpin".equals(getIntent().getStringExtra(MODE));
        super.onCreate(b);
        if (!setPinMode) alive++;
        countsAlive = !setPinMode;
        if (setPinMode) showSetPin("Новый PIN");
        else if (VaultStore.hasPin(this)) showPin(null);
        else showMaster("Введи мастер-пароль");
    }

    private LinearLayout frame() {
        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        sv.setOverScrollMode(View.OVER_SCROLL_NEVER);
        box = Ui.vbox(this);
        box.setFilterTouchesWhenObscured(true);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        box.setPadding(Ui.dp(24), Ui.dp(40), Ui.dp(24), Ui.dp(24));
        sv.addView(box);
        setBody(sv);

        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.logo_shield);
        box.addView(logo, Ui.lp(Ui.dp(64), Ui.dp(64)));
        TextView t = Ui.text(this, "SSAFE", 26, Th.text, 700);
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, Ui.dp(14), 0, Ui.dp(4));
        box.addView(t);
        sub = Ui.text(this, "", 15, Th.text2);
        sub.setGravity(Gravity.CENTER);
        sub.setPadding(0, 0, 0, Ui.dp(30));
        box.addView(sub);
        Ui.fadeIn(box, 0);
        return box;
    }

    // ---------- PIN ----------

    private android.os.CancellationSignal fingerSig;

    private boolean bioOn() {
        return VaultStore.hasBio(this) && Bio.available(this);
    }

    private void showPin(String msg) {
        frame();
        boolean bio = bioOn();
        boolean finger = bio && Bio.fingerOnly(this);
        sub.setText(msg != null ? msg : finger ? "Приложи палец или введи PIN" : "Введи PIN");
        pad = new PinPad(this, VaultStore.pinLength(this), bio ? this::askBio : null, this::checkPin);
        box.addView(pad);
        box.addView(Ui.grow(this), Ui.lp(1, 0, 1));
        TextView m = Ui.button(this, "Войти мастер-паролем", Ui.GHOST, () -> {
            stopFinger();
            showMaster("Введи мастер-пароль");
        });
        box.addView(m, Ui.lpm(Ui.WRAP, Ui.WRAP, 0, 12, 0, 0));
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (setPinMode || pad == null || !bioOn()) return;
        if (Bio.fingerOnly(this)) {
            startFinger();
        } else if (!bioAsked) {
            bioAsked = true;
            root.postDelayed(this::askBio, 250);
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        stopFinger();
    }

    private void askBio() {
        if (Bio.fingerOnly(this)) {
            startFinger();
            Ui.toast(this, "Приложи палец к сканеру");
            return;
        }
        Bio.unlockPrompt(this, this::opened, err -> {
            if (err != null) {
                sub.setText(err);
                if (pad != null) pad.showBio(false);
            }
        });
    }

    /** Режим «только отпечаток»: сканер ждёт палец, пока открыт экран с PIN. */
    private void startFinger() {
        if (fingerSig != null || pad == null) return;
        fingerSig = Bio.unlockFinger(this, dek -> {
            fingerSig = null;
            opened(dek);
        }, () -> {
            sub.setText("Палец не распознан — попробуй ещё или введи PIN");
            sub.setTextColor(Th.danger);
            pad.error();
        }, err -> {
            fingerSig = null;
            if (err != null) {
                sub.setText(err);
                sub.setTextColor(Th.text2);
            }
        });
    }

    private void stopFinger() {
        if (fingerSig != null) {
            fingerSig.cancel();
            fingerSig = null;
        }
    }

    private void checkPin(char[] pin) {
        pad.setBusy(true);
        Session.WORK.execute(() -> {
            try {
                byte[] dek = VaultStore.unlockPin(this, pin);
                Crypto.wipe(pin);
                runOnUiThread(() -> opened(dek));
            } catch (VaultStore.WrongSecret e) {
                Crypto.wipe(pin);
                int left = VaultStore.pinFailsLeft(this);
                runOnUiThread(() -> {
                    pad.error();
                    sub.setText("Неверный PIN. Осталось попыток: " + left);
                    sub.setTextColor(Th.danger);
                });
            } catch (VaultStore.PinLocked e) {
                Crypto.wipe(pin);
                runOnUiThread(() -> showMaster("Слишком много попыток. PIN отключён — войди мастер-паролем."));
            } catch (Exception e) {
                Crypto.wipe(pin);
                runOnUiThread(() -> {
                    pad.error();
                    sub.setText("Ошибка: " + e.getMessage());
                });
            }
        });
    }

    // ---------- мастер-пароль ----------

    private void showMaster(String msg) {
        frame();
        sub.setText(msg);
        EditText pw = Ui.secretInput(this, "Мастер-пароль");
        box.addView(pw);
        TextView err = Ui.text(this, "", 14, Th.danger);
        err.setPadding(Ui.dp(4), 0, Ui.dp(4), Ui.dp(10));
        box.addView(err, Ui.lp(Ui.MATCH, Ui.WRAP));
        final TextView[] btn = new TextView[1];
        btn[0] = Ui.button(this, "Открыть", Ui.PRIMARY, () -> {
            int len = pw.length();
            if (len == 0) return;
            char[] c = new char[len];
            pw.getText().getChars(0, len, c, 0);
            pw.getText().clear();
            btn[0].setEnabled(false);
            btn[0].setText("Проверяю…");
            Ui.hideKeyboard(pw);
            Session.WORK.execute(() -> {
                try {
                    byte[] dek = VaultStore.unlockMaster(this, c);
                    runOnUiThread(() -> opened(dek));
                } catch (VaultStore.WrongSecret e) {
                    runOnUiThread(() -> {
                        err.setText("Неверный мастер-пароль");
                        Ui.shake(pw);
                        btn[0].setEnabled(true);
                        btn[0].setText("Открыть");
                    });
                } catch (Exception e) {
                    runOnUiThread(() -> {
                        err.setText("Ошибка: " + e.getMessage());
                        btn[0].setEnabled(true);
                        btn[0].setText("Открыть");
                    });
                } finally {
                    Crypto.wipe(c);
                }
            });
        });
        box.addView(btn[0]);
        if (VaultStore.hasPin(this)) {
            box.addView(Ui.space(this, 8));
            box.addView(Ui.button(this, "Назад к PIN", Ui.GHOST, () -> showPin(null)));
        }
        Ui.showKeyboard(pw);
    }

    // ---------- открыто ----------

    private void opened(byte[] dek) {
        stopFinger();
        try {
            Session.open(this, dek);
        } catch (Exception e) {
            Crypto.wipe(dek);
            Ui.toast(this, "Не удалось открыть данные: " + e.getMessage());
            return;
        }
        if (!VaultStore.hasPin(this)) {
            setPinMode = true;
            showSetPin("Задай новый PIN");
            return;
        }
        done();
    }

    private void done() {
        finish();
        overridePendingTransition(0, R.anim.fade_out);
    }

    // ---------- новый PIN ----------

    private void showSetPin(String msg) {
        frame();
        sub.setText(msg);
        TextView hint = Ui.text(this, "Сколько цифр?", 13, Th.text3);
        hint.setGravity(Gravity.CENTER);
        box.addView(hint, Ui.lpm(Ui.MATCH, Ui.WRAP, 0, -18, 0, 8));
        LinearLayout len = Ui.hbox(this);
        len.setGravity(Gravity.CENTER);
        final TextView[] chips = new TextView[5];
        box.addView(len, Ui.lpm(Ui.WRAP, Ui.WRAP, 0, 0, 0, 18));
        pad = new PinPad(this, 6, null, this::gotNewPin);
        box.addView(pad);
        for (int i = 0; i < 5; i++) {
            final int n = 4 + i;
            TextView c = Ui.chip(this, String.valueOf(n), n == 6, null);
            c.setMinWidth(Ui.dp(44));
            c.setGravity(Gravity.CENTER);
            chips[i] = c;
            c.setOnClickListener(v -> {
                pad.setLength(n);
                for (int k = 0; k < 5; k++) {
                    boolean on = k == n - 4;
                    chips[k].setBackground(Ui.round(on ? Th.accent : Th.surface2, 100));
                    chips[k].setTextColor(on ? Th.onAccent : Th.text);
                }
            });
            len.addView(c);
        }
    }

    private void gotNewPin(char[] pin) {
        if (firstPin == null) {
            firstPin = pin;
            frame();
            sub.setText("Повтори PIN");
            pad = new PinPad(this, pin.length, null, this::gotNewPin);
            box.addView(pad);
            return;
        }
        boolean same = java.util.Arrays.equals(firstPin, pin);
        Crypto.wipe(firstPin);
        firstPin = null;
        if (!same) {
            Crypto.wipe(pin);
            showSetPin("PIN не совпал. Попробуй ещё раз");
            sub.setTextColor(Th.danger);
            return;
        }
        pad.setBusy(true);
        sub.setText("Сохраняю…");
        Session.WORK.execute(() -> {
            byte[] k = null;
            try {
                k = Session.keyCopy();
                VaultStore.setPin(this, k, pin);
                runOnUiThread(() -> {
                    Ui.toast(this, "PIN сохранён");
                    if (getIntent().getBooleanExtra("fromSettings", false)) finish();
                    else done();
                });
            } catch (Exception e) {
                runOnUiThread(() -> showSetPin("Ошибка: " + e.getMessage()));
            } finally {
                Crypto.wipe(k);
                Crypto.wipe(pin);
            }
        });
    }

    @Override
    public void onBackPressed() {
        if (setPinMode && getIntent().getBooleanExtra("fromSettings", false)) {
            finish();
            return;
        }
        if (setPinMode && Session.unlocked()) return; // PIN обязателен
        moveTaskToBack(true);
    }

    @Override
    protected void onDestroy() {
        if (countsAlive) alive = Math.max(0, alive - 1);
        requestedAt = 0;
        Crypto.wipe(firstPin);
        super.onDestroy();
    }
}
