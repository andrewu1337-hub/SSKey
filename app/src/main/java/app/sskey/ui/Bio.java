package app.sskey.ui;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.hardware.biometrics.BiometricManager;
import android.hardware.biometrics.BiometricPrompt;
import android.os.CancellationSignal;
import android.view.Gravity;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.function.Consumer;

import javax.crypto.Cipher;

import app.sskey.Prefs;
import app.sskey.R;
import app.sskey.core.Crypto;
import app.sskey.core.Keys;
import app.sskey.core.Session;
import app.sskey.core.VaultStore;

/**
 * Вход по отпечатку. Два режима:
 *  «только отпечаток» — сканер напрямую, лицо не используется (по умолчанию);
 *  «отпечаток или лицо» — системное окно BiometricPrompt.
 * Ключ в обоих случаях один — в Keystore, с обязательной биометрией (Strong).
 */
public final class Bio {
    private Bio() {}

    static boolean promptAvailable(Context c) {
        BiometricManager bm = c.getSystemService(BiometricManager.class);
        return bm != null && bm.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG)
                == BiometricManager.BIOMETRIC_SUCCESS;
    }

    /** Использовать ли сканер напрямую (только палец). */
    public static boolean fingerOnly(Context c) {
        return "finger".equals(Prefs.bioMode(c)) && Finger.available(c);
    }

    public static boolean available(Context c) {
        return Finger.available(c) || promptAvailable(c);
    }

    private static BiometricPrompt prompt(Activity a, String sub) {
        return new BiometricPrompt.Builder(a)
                .setTitle("SSKey")
                .setSubtitle(sub)
                .setNegativeButton("Отмена", a.getMainExecutor(), (d, w) -> {})
                .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
                .setConfirmationRequired(false)
                .build();
    }

    /** Панель «Приложи палец» для режима «только отпечаток». */
    static Dialog fingerSheet(Activity a, String title, Cipher c, Consumer<Cipher> ok, Consumer<String> fail) {
        LinearLayout body = Ui.vbox(a);
        body.setGravity(Gravity.CENTER_HORIZONTAL);
        body.setPadding(0, Ui.dp(10), 0, Ui.dp(10));
        ImageView ic = Ui.icon(a, R.drawable.ic_fingerprint, Th.accent, 72);
        body.addView(ic);
        TextView t = Ui.text(a, "Приложи палец к сканеру", 16, Th.text2);
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, Ui.dp(16), 0, Ui.dp(14));
        body.addView(t, Ui.lp(Ui.MATCH, Ui.WRAP));
        final Dialog[] dd = new Dialog[1];
        final CancellationSignal[] cs = new CancellationSignal[1];
        body.addView(Ui.button(a, "Отмена", Ui.GHOST, () -> dd[0].dismiss()));
        dd[0] = Sheet.show(a, title, body);
        cs[0] = Finger.listen(a, c, new Finger.Callback() {
            @Override
            public void ok(Cipher authed) {
                ic.setImageTintList(android.content.res.ColorStateList.valueOf(Th.ok));
                t.setText("Готово");
                ic.postDelayed(() -> {
                    dd[0].dismiss();
                    ok.accept(authed);
                }, 250);
            }

            @Override
            public void notRecognized() {
                t.setText("Не узнал палец, попробуй ещё");
                Ui.shake(ic);
            }

            @Override
            public void error(String msg) {
                dd[0].dismiss();
                fail.accept(msg);
            }
        });
        dd[0].setOnDismissListener(x -> cs[0].cancel());
        return dd[0];
    }

    /** Включить вход по отпечатку для открытой сессии. */
    public static void enable(Activity a, Runnable ok, Consumer<String> fail) {
        if (!available(a)) {
            fail.accept("На телефоне не настроен отпечаток пальца");
            return;
        }
        final Cipher c;
        try {
            c = Keys.bioEncryptCipher();
        } catch (Exception e) {
            fail.accept("Не удалось создать ключ: " + e.getMessage());
            return;
        }
        Consumer<Cipher> save = authed -> {
            byte[] k = null;
            try {
                k = Session.keyCopy();
                VaultStore.saveBio(a, authed, k);
                ok.run();
            } catch (Exception e) {
                fail.accept("Не получилось: " + e.getMessage());
            } finally {
                Crypto.wipe(k);
            }
        };
        if (fingerOnly(a)) {
            fingerSheet(a, "Вход по отпечатку", c, save, fail);
            return;
        }
        prompt(a, "Приложи палец, чтобы включить вход по отпечатку").authenticate(
                new BiometricPrompt.CryptoObject(c), new CancellationSignal(), a.getMainExecutor(),
                new BiometricPrompt.AuthenticationCallback() {
                    @Override
                    public void onAuthenticationSucceeded(BiometricPrompt.AuthenticationResult r) {
                        save.accept(r.getCryptoObject().getCipher());
                    }

                    @Override
                    public void onAuthenticationError(int code, CharSequence msg) {
                        fail.accept(null);
                    }
                });
    }

    /** Шифр для входа. null — отпечатки на телефоне изменились (ключ стёрт), вход по пальцу отключён. */
    static Cipher unlockCipher(Activity a) {
        try {
            Cipher c = Keys.bioDecryptCipher(VaultStore.bioIv(a));
            if (c == null) VaultStore.removeBio(a);
            return c;
        } catch (Exception e) {
            VaultStore.removeBio(a);
            return null;
        }
    }

    /** Вход через системное окно (режим «отпечаток или лицо»). */
    public static void unlockPrompt(Activity a, Consumer<byte[]> got, Consumer<String> fail) {
        Cipher c = unlockCipher(a);
        if (c == null) {
            fail.accept("Отпечатки на телефоне изменились. Войди по PIN и включи отпечаток заново.");
            return;
        }
        prompt(a, "Приложи палец").authenticate(new BiometricPrompt.CryptoObject(c), new CancellationSignal(),
                a.getMainExecutor(), new BiometricPrompt.AuthenticationCallback() {
                    @Override
                    public void onAuthenticationSucceeded(BiometricPrompt.AuthenticationResult r) {
                        try {
                            got.accept(VaultStore.unlockBio(a, r.getCryptoObject().getCipher()));
                        } catch (Exception e) {
                            fail.accept("Не удалось открыть по отпечатку");
                        }
                    }

                    @Override
                    public void onAuthenticationError(int code, CharSequence msg) {
                        fail.accept(null);
                    }
                });
    }

    /** Вход «только по пальцу»: сканер ждёт палец прямо на экране PIN, без окна. */
    public static CancellationSignal unlockFinger(Activity a, Consumer<byte[]> got, Runnable notRecognized, Consumer<String> fail) {
        Cipher c = unlockCipher(a);
        if (c == null) {
            fail.accept("Отпечатки на телефоне изменились. Войди по PIN и включи отпечаток заново.");
            return null;
        }
        return Finger.listen(a, c, new Finger.Callback() {
            @Override
            public void ok(Cipher authed) {
                try {
                    got.accept(VaultStore.unlockBio(a, authed));
                } catch (Exception e) {
                    fail.accept("Не удалось открыть по отпечатку");
                }
            }

            @Override
            public void notRecognized() {
                notRecognized.run();
            }

            @Override
            public void error(String msg) {
                fail.accept(msg);
            }
        });
    }
}
