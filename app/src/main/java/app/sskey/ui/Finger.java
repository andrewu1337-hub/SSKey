package app.sskey.ui;

import android.content.Context;
import android.hardware.fingerprint.FingerprintManager;
import android.os.CancellationSignal;

import javax.crypto.Cipher;

/**
 * Только отпечаток пальца, без распознавания лица.
 * Системное окно BiometricPrompt на Pixel предлагает и лицо, поэтому для режима «только палец»
 * используем сканер отпечатков напрямую (FingerprintManager) — со своим интерфейсом.
 */
@SuppressWarnings("deprecation")
public final class Finger {
    private Finger() {}

    public interface Callback {
        void ok(Cipher authed);

        /** Палец приложили, но не узнали. */
        void notRecognized();

        /** Ошибка или блокировка сканера (слишком много попыток). */
        void error(String msg);
    }

    static FingerprintManager fm(Context c) {
        try {
            return c.getSystemService(FingerprintManager.class);
        } catch (Exception e) {
            return null;
        }
    }

    public static boolean available(Context c) {
        FingerprintManager m = fm(c);
        try {
            return m != null && m.isHardwareDetected() && m.hasEnrolledFingerprints();
        } catch (SecurityException e) {
            return false;
        }
    }

    /** Начать ждать палец. Вернёт сигнал, которым можно отменить ожидание. */
    public static CancellationSignal listen(Context c, Cipher cipher, Callback cb) {
        CancellationSignal cs = new CancellationSignal();
        FingerprintManager m = fm(c);
        if (m == null) {
            cb.error("Сканер отпечатков недоступен");
            return cs;
        }
        try {
            m.authenticate(new FingerprintManager.CryptoObject(cipher), cs, 0, new FingerprintManager.AuthenticationCallback() {
                @Override
                public void onAuthenticationSucceeded(FingerprintManager.AuthenticationResult r) {
                    cb.ok(r.getCryptoObject().getCipher());
                }

                @Override
                public void onAuthenticationFailed() {
                    cb.notRecognized();
                }

                @Override
                public void onAuthenticationError(int code, CharSequence msg) {
                    if (code == FingerprintManager.FINGERPRINT_ERROR_CANCELED || code == FingerprintManager.FINGERPRINT_ERROR_USER_CANCELED)
                        return;
                    cb.error(msg == null ? "Ошибка сканера" : msg.toString());
                }
            }, null);
        } catch (Exception e) {
            cb.error("Сканер отпечатков недоступен: " + e.getMessage());
        }
        return cs;
    }
}
