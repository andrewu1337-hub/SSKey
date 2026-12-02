package app.sskey.core;

import org.bouncycastle.crypto.generators.Argon2BytesGenerator;
import org.bouncycastle.crypto.params.Argon2Parameters;

import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;

import javax.crypto.AEADBadTagException;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * Криптография SSKey.
 * AES-256-GCM для данных, Argon2id для получения ключа из пароля / PIN.
 * Формат sealed-блока: nonce(12) || ciphertext || tag(16).
 */
public final class Crypto {
    private Crypto() {}

    public static final int KEY_LEN = 32;
    public static final int NONCE_LEN = 12;
    public static final int TAG_BITS = 128;

    private static final SecureRandom RNG = new SecureRandom();

    public static byte[] random(int n) {
        byte[] b = new byte[n];
        RNG.nextBytes(b);
        return b;
    }

    public static int randomInt(int bound) {
        return RNG.nextInt(bound);
    }

    /** Шифрует plain ключом key (32 байта). aad привязывает блок к назначению. */
    public static byte[] seal(byte[] key, byte[] plain, byte[] aad) throws GeneralSecurityException {
        if (key == null || key.length != KEY_LEN) throw new GeneralSecurityException("bad key");
        byte[] nonce = random(NONCE_LEN);
        Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(key, "AES"), new GCMParameterSpec(TAG_BITS, nonce));
        if (aad != null) c.updateAAD(aad);
        byte[] ct = c.doFinal(plain);
        byte[] out = new byte[NONCE_LEN + ct.length];
        System.arraycopy(nonce, 0, out, 0, NONCE_LEN);
        System.arraycopy(ct, 0, out, NONCE_LEN, ct.length);
        return out;
    }

    /** Расшифровывает и проверяет целостность. Бросает AEADBadTagException при подмене или неверном ключе. */
    public static byte[] open(byte[] key, byte[] blob, byte[] aad) throws GeneralSecurityException {
        if (key == null || key.length != KEY_LEN) throw new GeneralSecurityException("bad key");
        if (blob == null || blob.length < NONCE_LEN + TAG_BITS / 8) throw new AEADBadTagException("short");
        Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.DECRYPT_MODE, new SecretKeySpec(key, "AES"),
                new GCMParameterSpec(TAG_BITS, blob, 0, NONCE_LEN));
        if (aad != null) c.updateAAD(aad);
        return c.doFinal(blob, NONCE_LEN, blob.length - NONCE_LEN);
    }

    /** Argon2id (RFC 9106), версия 1.3. memKiB — память в КиБ. */
    public static byte[] argon2id(byte[] password, byte[] salt, int memKiB, int iterations, int parallelism) {
        Argon2Parameters p = new Argon2Parameters.Builder(Argon2Parameters.ARGON2_id)
                .withVersion(Argon2Parameters.ARGON2_VERSION_13)
                .withMemoryAsKB(memKiB)
                .withIterations(iterations)
                .withParallelism(parallelism)
                .withSalt(salt)
                .build();
        Argon2BytesGenerator g = new Argon2BytesGenerator();
        g.init(p);
        byte[] out = new byte[KEY_LEN];
        g.generateBytes(password, out);
        return out;
    }

    /** UTF-8 из char[] без создания String (чтобы пароль не оставался в пуле строк). */
    public static byte[] utf8(char[] chars) {
        ByteBuffer bb = StandardCharsets.UTF_8.encode(CharBuffer.wrap(chars));
        byte[] out = new byte[bb.remaining()];
        bb.get(out);
        if (bb.hasArray()) Arrays.fill(bb.array(), (byte) 0);
        return out;
    }

    public static byte[] ascii(String s) {
        return s.getBytes(StandardCharsets.UTF_8);
    }

    public static void wipe(byte[] b) {
        if (b != null) Arrays.fill(b, (byte) 0);
    }

    public static void wipe(char[] c) {
        if (c != null) Arrays.fill(c, '\0');
    }

    /** Сравнение за постоянное время. */
    public static boolean equal(byte[] a, byte[] b) {
        if (a == null || b == null || a.length != b.length) return false;
        int r = 0;
        for (int i = 0; i < a.length; i++) r |= a[i] ^ b[i];
        return r == 0;
    }
}
