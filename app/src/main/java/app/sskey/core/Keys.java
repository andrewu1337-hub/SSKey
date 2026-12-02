package app.sskey.core;

import android.os.Build;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyPermanentlyInvalidatedException;
import android.security.keystore.KeyProperties;
import android.security.keystore.StrongBoxUnavailableException;

import java.security.GeneralSecurityException;
import java.security.KeyStore;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/**
 * Ключи в Android Keystore. Они не покидают защищённое железо телефона (TEE / StrongBox),
 * поэтому скопированный с телефона файл хранилища без самого телефона бесполезен для PIN и отпечатка.
 */
public final class Keys {
    private Keys() {}

    /** Есть ли на телефоне блокировка экрана (ставит App при запуске). */
    public static volatile boolean deviceSecure = true;

    static final String PIN_ALIAS = "sskey.pin.v1";
    static final String BIO_ALIAS = "sskey.bio.v1";

    private static KeyStore ks() throws GeneralSecurityException {
        try {
            KeyStore k = KeyStore.getInstance("AndroidKeyStore");
            k.load(null);
            return k;
        } catch (java.io.IOException e) {
            throw new GeneralSecurityException(e);
        }
    }

    private static SecretKey get(String alias) throws GeneralSecurityException {
        KeyStore k = ks();
        return k.containsAlias(alias) ? (SecretKey) k.getKey(alias, null) : null;
    }

    public static void delete(String alias) {
        try {
            KeyStore k = ks();
            if (k.containsAlias(alias)) k.deleteEntry(alias);
        } catch (Exception ignored) {
        }
    }

    private static SecretKey generate(String alias, boolean bio) throws GeneralSecurityException {
        delete(alias);
        try {
            return generate(alias, bio, true);
        } catch (StrongBoxUnavailableException e) {
            return generate(alias, bio, false);
        } catch (GeneralSecurityException e) {
            if (e.getCause() instanceof StrongBoxUnavailableException) return generate(alias, bio, false);
            // Некоторые StrongBox не поддерживают AES-256 — пробуем обычный TEE
            try {
                return generate(alias, bio, false);
            } catch (GeneralSecurityException e2) {
                throw e;
            }
        }
    }

    private static SecretKey generate(String alias, boolean bio, boolean strongBox) throws GeneralSecurityException {
        KeyGenParameterSpec.Builder b = new KeyGenParameterSpec.Builder(alias,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setRandomizedEncryptionRequired(true);
        if (bio) {
            b.setUserAuthenticationRequired(true);
            b.setUserAuthenticationParameters(0, KeyProperties.AUTH_BIOMETRIC_STRONG);
            b.setInvalidatedByBiometricEnrollment(true);
        }
        // Ключ нельзя использовать, пока экран телефона заблокирован (даже с root-доступом к приложению)
        if (deviceSecure) b.setUnlockedDeviceRequired(true);
        if (strongBox && Build.VERSION.SDK_INT >= 28) b.setIsStrongBoxBacked(true);
        KeyGenerator g = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        g.init(b.build());
        return g.generateKey();
    }

    // ---------- PIN: каждая попытка проходит через ключ в защищённом чипе ----------

    static final String PIN_MAC_ALIAS = "sskey.pinmac.v1";

    /**
     * HMAC от Argon2(PIN) ключом, который не покидает чип телефона.
     * Из-за этого подбирать PIN можно только на самом телефоне (разблокированном), а не на мощном компьютере.
     */
    static byte[] pinMac(byte[] data, boolean fresh) throws GeneralSecurityException {
        KeyStore k = ks();
        if (fresh || !k.containsAlias(PIN_MAC_ALIAS)) {
            if (!fresh) throw new GeneralSecurityException("no pin key");
            delete(PIN_MAC_ALIAS);
            SecretKey key;
            try {
                key = genMac(true);
            } catch (Exception e) {
                key = genMac(false);
            }
            return mac(key, data);
        }
        return mac((SecretKey) k.getKey(PIN_MAC_ALIAS, null), data);
    }

    private static SecretKey genMac(boolean strongBox) throws GeneralSecurityException {
        KeyGenParameterSpec.Builder b = new KeyGenParameterSpec.Builder(PIN_MAC_ALIAS, KeyProperties.PURPOSE_SIGN);
        if (deviceSecure) b.setUnlockedDeviceRequired(true);
        if (strongBox) b.setIsStrongBoxBacked(true);
        KeyGenerator g = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_HMAC_SHA256, "AndroidKeyStore");
        g.init(b.build());
        return g.generateKey();
    }

    private static byte[] mac(SecretKey key, byte[] data) throws GeneralSecurityException {
        javax.crypto.Mac m = javax.crypto.Mac.getInstance("HmacSHA256");
        m.init(key);
        return m.doFinal(data);
    }

    // ---------- (старый вариант: внешний слой AES) ----------

    /** Шифрует данные ключом PIN-слоя (создаёт ключ, если его нет). Результат: iv(12) || ct. */
    static byte[] pinWrap(byte[] data, boolean fresh) throws GeneralSecurityException {
        SecretKey k = fresh ? null : get(PIN_ALIAS);
        if (k == null) k = generate(PIN_ALIAS, false);
        Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.ENCRYPT_MODE, k);
        byte[] iv = c.getIV();
        byte[] ct = c.doFinal(data);
        byte[] out = new byte[iv.length + ct.length];
        System.arraycopy(iv, 0, out, 0, iv.length);
        System.arraycopy(ct, 0, out, iv.length, ct.length);
        return out;
    }

    static byte[] pinUnwrap(byte[] blob) throws GeneralSecurityException {
        SecretKey k = get(PIN_ALIAS);
        if (k == null) throw new GeneralSecurityException("no pin key");
        Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.DECRYPT_MODE, k, new GCMParameterSpec(128, blob, 0, 12));
        return c.doFinal(blob, 12, blob.length - 12);
    }

    // ---------- Отпечаток ----------

    /** Шифр для включения отпечатка: нужно подтвердить через BiometricPrompt, потом вызвать doFinal. */
    public static Cipher bioEncryptCipher() throws GeneralSecurityException {
        SecretKey k = generate(BIO_ALIAS, true);
        Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.ENCRYPT_MODE, k);
        return c;
    }

    /** Шифр для входа по отпечатку. null — отпечатки на телефоне поменялись, ключ стёрт. */
    public static Cipher bioDecryptCipher(byte[] iv) throws GeneralSecurityException {
        SecretKey k = get(BIO_ALIAS);
        if (k == null) return null;
        Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
        try {
            c.init(Cipher.DECRYPT_MODE, k, new GCMParameterSpec(128, iv));
        } catch (KeyPermanentlyInvalidatedException e) {
            delete(BIO_ALIAS);
            return null;
        }
        return c;
    }
}
