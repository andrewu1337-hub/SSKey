package app.sskey.ui;

import android.app.Activity;
import android.content.Context;
import android.hardware.biometrics.BiometricManager;
import android.hardware.biometrics.BiometricPrompt;
import android.os.CancellationSignal;

import java.util.function.Consumer;

import javax.crypto.Cipher;

import app.sskey.core.Crypto;
import app.sskey.core.Keys;
import app.sskey.core.Session;
import app.sskey.core.VaultStore;

/** Вход по отпечатку через BiometricPrompt + ключ в Keystore (Strong biometrics). */
public final class Bio {
    private Bio() {}

    public static boolean available(Context c) {
        BiometricManager bm = c.getSystemService(BiometricManager.class);
        return bm != null && bm.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG)
                == BiometricManager.BIOMETRIC_SUCCESS;
    }

    private static BiometricPrompt prompt(Activity a, String sub, Runnable cancel) {
        return new BiometricPrompt.Builder(a)
                .setTitle("SSKey")
                .setSubtitle(sub)
                .setNegativeButton("Отмена", a.getMainExecutor(), (d, w) -> {
                    if (cancel != null) cancel.run();
                })
                .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
                .setConfirmationRequired(false)
                .build();
    }

    /** Включить отпечаток для открытой сессии. */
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
        prompt(a, "Приложи палец, чтобы включить вход по отпечатку", null).authenticate(
                new BiometricPrompt.CryptoObject(c), new CancellationSignal(), a.getMainExecutor(),
                new BiometricPrompt.AuthenticationCallback() {
                    @Override
                    public void onAuthenticationSucceeded(BiometricPrompt.AuthenticationResult r) {
                        byte[] k = null;
                        try {
                            k = Session.keyCopy();
                            VaultStore.saveBio(a, r.getCryptoObject().getCipher(), k);
                            ok.run();
                        } catch (Exception e) {
                            fail.accept("Не получилось: " + e.getMessage());
                        } finally {
                            Crypto.wipe(k);
                        }
                    }

                    @Override
                    public void onAuthenticationError(int code, CharSequence msg) {
                        fail.accept(null);
                    }
                });
    }

    /** Получить ключ по отпечатку. got получает DEK (владение переходит вызывающему). */
    public static void unlock(Activity a, Consumer<byte[]> got, Consumer<String> fail) {
        if (!VaultStore.hasBio(a) || !available(a)) {
            fail.accept(null);
            return;
        }
        Cipher c;
        try {
            c = Keys.bioDecryptCipher(VaultStore.bioIv(a));
        } catch (Exception e) {
            c = null;
        }
        if (c == null) {
            VaultStore.removeBio(a);
            fail.accept("Отпечатки на телефоне изменились. Войди по PIN и включи отпечаток заново.");
            return;
        }
        prompt(a, "Приложи палец", null).authenticate(new BiometricPrompt.CryptoObject(c), new CancellationSignal(),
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
}
