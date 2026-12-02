package app.sskey.core;

import android.content.Context;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.GeneralSecurityException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;

import javax.crypto.AEADBadTagException;
import javax.crypto.Cipher;

/**
 * Хранилище на диске телефона (папка приложения, недоступна другим приложениям).
 *
 * Ключи:
 *   DEK  — случайный 256-битный ключ, им зашифровано всё.
 *   Мастер-пароль → Argon2id → KEK_m → AES-GCM(DEK).        (нужен при установке и восстановлении)
 *   PIN → Argon2id → KEK_p → AES-GCM(DEK) → Keystore AES-GCM (работает только на этом телефоне)
 *   Отпечаток → Keystore-ключ с биометрией → AES-GCM(DEK)
 */
public final class VaultStore {
    private VaultStore() {}

    public static final int M_MEM = 65536, M_IT = 4, M_PAR = 1;   // мастер-пароль: 64 МиБ, 4 прохода
    public static final int P_MEM = 32768, P_IT = 3, P_PAR = 1;   // PIN: 32 МиБ, 3 прохода
    public static final int MAX_PIN_FAILS = 5;

    static final byte[] AAD_M = Crypto.ascii("sskey:wrap:master:v1");
    static final byte[] AAD_P = Crypto.ascii("sskey:wrap:pin:v1");
    static final byte[] AAD_DATA = Crypto.ascii("sskey:data:v1");

    private static final Pattern BLOB_ID = Pattern.compile("[a-f0-9]{32}");

    public static class WrongSecret extends Exception {
        public WrongSecret() { super("wrong secret"); }
    }

    public static class PinLocked extends Exception {
        public PinLocked() { super("pin locked"); }
    }

    // ---------- файлы ----------

    static File dir(Context c) {
        File d = new File(c.getFilesDir(), "vault");
        if (!d.exists()) d.mkdirs();
        return d;
    }

    static File headerFile(Context c) { return new File(dir(c), "header.json"); }
    static File dataFile(Context c) { return new File(dir(c), "data.bin"); }

    static File blobDir(Context c) {
        File d = new File(dir(c), "blobs");
        if (!d.exists()) d.mkdirs();
        return d;
    }

    public static boolean isBlobId(String id) {
        return id != null && BLOB_ID.matcher(id).matches();
    }

    static File blobFile(Context c, String id) {
        if (!isBlobId(id)) throw new IllegalArgumentException("bad blob id");
        return new File(blobDir(c), id + ".bin");
    }

    static void writeAtomic(File f, byte[] data) throws IOException {
        File tmp = new File(f.getPath() + ".tmp");
        try (FileOutputStream o = new FileOutputStream(tmp)) {
            o.write(data);
            o.getFD().sync();
        }
        if (!tmp.renameTo(f)) {
            //noinspection ResultOfMethodCallIgnored
            f.delete();
            if (!tmp.renameTo(f)) throw new IOException("rename failed");
        }
    }

    static byte[] read(File f) throws IOException {
        return Files.readAllBytes(f.toPath());
    }

    static String b64(byte[] b) { return Base64.getEncoder().encodeToString(b); }
    static byte[] unb64(String s) { return Base64.getDecoder().decode(s); }

    public static boolean exists(Context c) {
        return headerFile(c).exists() && dataFile(c).exists();
    }

    static synchronized JSONObject readHeader(Context c) throws IOException {
        try {
            return new JSONObject(new String(read(headerFile(c)), StandardCharsets.UTF_8));
        } catch (JSONException e) {
            throw new IOException("bad header", e);
        }
    }

    static synchronized void writeHeader(Context c, JSONObject h) throws IOException {
        writeAtomic(headerFile(c), h.toString().getBytes(StandardCharsets.UTF_8));
    }

    // ---------- мастер-пароль ----------

    /**
     * Стоимость Argon2 для мастер-пароля зависит от его длины: короткий пароль
     * получает больше памяти и проходов, чтобы перебор файла копии обходился дороже.
     * {mem(КиБ), iterations, parallelism}.
     */
    public static int[] masterParams(int len) {
        if (len < 6) return new int[]{262144, 6, 1};   // 256 МиБ, 6 проходов
        if (len < 8) return new int[]{131072, 5, 1};   // 128 МиБ
        if (len < 12) return new int[]{98304, 4, 1};   // 96 МиБ
        return new int[]{M_MEM, M_IT, M_PAR};          // 64 МиБ, 4 прохода
    }

    static JSONObject masterSection(byte[] dek, char[] master) throws GeneralSecurityException, JSONException {
        byte[] salt = Crypto.random(16);
        int[] pr = masterParams(master.length);
        byte[] pw = Crypto.utf8(master);
        byte[] kek = Crypto.argon2id(pw, salt, pr[0], pr[1], pr[2]);
        Crypto.wipe(pw);
        try {
            JSONObject m = new JSONObject();
            m.put("salt", b64(salt));
            m.put("mem", pr[0]);
            m.put("it", pr[1]);
            m.put("par", pr[2]);
            m.put("wrap", b64(Crypto.seal(kek, dek, AAD_M)));
            return m;
        } finally {
            Crypto.wipe(kek);
        }
    }

    /** Достаёт DEK из раздела мастер-пароля. */
    static byte[] openMaster(JSONObject m, char[] master) throws WrongSecret, JSONException, GeneralSecurityException {
        int mem = m.getInt("mem"), it = m.getInt("it"), par = m.getInt("par");
        // Защита от подменённого заголовка с огромными параметрами (DoS по памяти) или слишком слабыми.
        // Верхний предел памяти — 256 МиБ: столько использует самый дорогой режим для короткого пароля.
        if (mem < 8192 || mem > 262144 || it < 1 || it > 16 || par < 1 || par > 4)
            throw new WrongSecret();
        byte[] pw = Crypto.utf8(master);
        byte[] kek = Crypto.argon2id(pw, unb64(m.getString("salt")), mem, it, par);
        Crypto.wipe(pw);
        try {
            return Crypto.open(kek, unb64(m.getString("wrap")), AAD_M);
        } catch (AEADBadTagException e) {
            throw new WrongSecret();
        } finally {
            Crypto.wipe(kek);
        }
    }

    /** Создаёт новое хранилище. Возвращает DEK. */
    public static byte[] create(Context c, char[] master, String initialJson) throws Exception {
        wipe(c);
        byte[] dek = Crypto.random(Crypto.KEY_LEN);
        JSONObject h = new JSONObject();
        h.put("v", 1);
        h.put("created", System.currentTimeMillis());
        h.put("m", masterSection(dek, master));
        writeHeader(c, h);
        saveData(c, dek, initialJson);
        return dek;
    }

    public static byte[] unlockMaster(Context c, char[] master) throws Exception {
        JSONObject h = readHeader(c);
        return openMaster(h.getJSONObject("m"), master);
    }

    public static void changeMaster(Context c, byte[] dek, char[] newMaster) throws Exception {
        JSONObject h = readHeader(c);
        h.put("m", masterSection(dek, newMaster));
        writeHeader(c, h);
    }

    // ---------- PIN ----------

    /** Ключ для PIN: SHA-256( Argon2(PIN) || HMAC_чипа(Argon2(PIN)) ). */
    static byte[] pinKek(char[] pin, byte[] salt, int mem, int it, int par, boolean fresh) throws Exception {
        byte[] pb = Crypto.utf8(pin);
        byte[] a = Crypto.argon2id(pb, salt, mem, it, par);
        Crypto.wipe(pb);
        byte[] m = null;
        try {
            m = Keys.pinMac(a, fresh);
            java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
            md.update(a);
            md.update(m);
            return md.digest();
        } finally {
            Crypto.wipe(a);
            Crypto.wipe(m);
        }
    }

    public static void setPin(Context c, byte[] dek, char[] pin) throws Exception {
        byte[] salt = Crypto.random(16);
        byte[] kek = pinKek(pin, salt, P_MEM, P_IT, P_PAR, true);
        byte[] inner;
        try {
            inner = Crypto.seal(kek, dek, AAD_P);
        } finally {
            Crypto.wipe(kek);
        }
        JSONObject p = new JSONObject();
        p.put("v", 2);
        p.put("salt", b64(salt));
        p.put("mem", P_MEM);
        p.put("it", P_IT);
        p.put("par", P_PAR);
        p.put("len", pin.length);
        p.put("fails", 0);
        p.put("wrap", b64(inner));
        JSONObject h = readHeader(c);
        h.put("p", p);
        writeHeader(c, h);
    }

    public static boolean hasPin(Context c) {
        try {
            return readHeader(c).has("p");
        } catch (Exception e) {
            return false;
        }
    }

    public static int pinLength(Context c) {
        try {
            return readHeader(c).getJSONObject("p").getInt("len");
        } catch (Exception e) {
            return 6;
        }
    }

    public static int pinFailsLeft(Context c) {
        try {
            return MAX_PIN_FAILS - readHeader(c).getJSONObject("p").getInt("fails");
        } catch (Exception e) {
            return 0;
        }
    }

    public static void removePin(Context c) {
        try {
            JSONObject h = readHeader(c);
            h.remove("p");
            writeHeader(c, h);
        } catch (Exception ignored) {
        }
        Keys.delete(Keys.PIN_ALIAS);
        Keys.delete(Keys.PIN_MAC_ALIAS);
    }

    public static synchronized byte[] unlockPin(Context c, char[] pin) throws Exception {
        JSONObject h = readHeader(c);
        if (!h.has("p")) throw new PinLocked();
        JSONObject p = h.getJSONObject("p");
        int fails = p.optInt("fails", 0);
        if (fails >= MAX_PIN_FAILS) {
            removePin(c);
            throw new PinLocked();
        }
        // Счётчик увеличиваем ДО проверки: если приложение убьют посреди проверки, попытка всё равно засчитана
        p.put("fails", fails + 1);
        writeHeader(c, h);

        byte[] kek;
        try {
            kek = pinKek(pin, unb64(p.getString("salt")), p.getInt("mem"), p.getInt("it"), p.getInt("par"), false);
        } catch (GeneralSecurityException e) {
            // Ключа в чипе нет (переустановка, перенос) — PIN больше не работает
            removePin(c);
            throw new PinLocked();
        }
        try {
            byte[] dek = Crypto.open(kek, unb64(p.getString("wrap")), AAD_P);
            p.put("fails", 0);
            writeHeader(c, h);
            return dek;
        } catch (AEADBadTagException e) {
            if (fails + 1 >= MAX_PIN_FAILS) {
                removePin(c);
                throw new PinLocked();
            }
            throw new WrongSecret();
        } finally {
            Crypto.wipe(kek);
        }
    }

    // ---------- отпечаток ----------

    public static boolean hasBio(Context c) {
        try {
            return readHeader(c).has("b");
        } catch (Exception e) {
            return false;
        }
    }

    public static byte[] bioIv(Context c) throws Exception {
        return unb64(readHeader(c).getJSONObject("b").getString("iv"));
    }

    public static void saveBio(Context c, Cipher authed, byte[] dek) throws Exception {
        byte[] ct = authed.doFinal(dek);
        JSONObject b = new JSONObject();
        b.put("iv", b64(authed.getIV()));
        b.put("ct", b64(ct));
        JSONObject h = readHeader(c);
        h.put("b", b);
        writeHeader(c, h);
    }

    public static byte[] unlockBio(Context c, Cipher authed) throws Exception {
        return authed.doFinal(unb64(readHeader(c).getJSONObject("b").getString("ct")));
    }

    public static void removeBio(Context c) {
        try {
            JSONObject h = readHeader(c);
            h.remove("b");
            writeHeader(c, h);
        } catch (Exception ignored) {
        }
        Keys.delete(Keys.BIO_ALIAS);
    }

    // ---------- данные и вложения ----------

    public static String loadData(Context c, byte[] dek) throws Exception {
        byte[] plain = Crypto.open(dek, read(dataFile(c)), AAD_DATA);
        String s = new String(plain, StandardCharsets.UTF_8);
        Crypto.wipe(plain);
        return s;
    }

    public static synchronized void saveData(Context c, byte[] dek, String json) throws Exception {
        byte[] plain = json.getBytes(StandardCharsets.UTF_8);
        try {
            writeAtomic(dataFile(c), Crypto.seal(dek, plain, AAD_DATA));
        } finally {
            Crypto.wipe(plain);
        }
    }

    static byte[] blobAad(String id) {
        return Crypto.ascii("sskey:blob:v1:" + id);
    }

    public static String newBlobId() {
        return UUID.randomUUID().toString().replace("-", "");
    }

    public static String putBlob(Context c, byte[] dek, byte[] plain) throws Exception {
        String id = newBlobId();
        writeAtomic(blobFile(c, id), Crypto.seal(dek, plain, blobAad(id)));
        return id;
    }

    public static byte[] getBlob(Context c, byte[] dek, String id) throws Exception {
        return Crypto.open(dek, read(blobFile(c, id)), blobAad(id));
    }

    public static void deleteBlob(Context c, String id) {
        if (!isBlobId(id)) return;
        //noinspection ResultOfMethodCallIgnored
        blobFile(c, id).delete();
    }

    public static List<String> blobIds(Context c) {
        List<String> out = new ArrayList<>();
        File[] fs = blobDir(c).listFiles();
        if (fs != null) for (File f : fs) {
            String n = f.getName();
            if (n.endsWith(".bin")) {
                String id = n.substring(0, n.length() - 4);
                if (isBlobId(id)) out.add(id);
            }
        }
        return out;
    }

    public static void wipe(Context c) {
        File d = new File(c.getFilesDir(), "vault");
        deleteTree(d);
        Keys.delete(Keys.PIN_ALIAS);
        Keys.delete(Keys.PIN_MAC_ALIAS);
        Keys.delete(Keys.BIO_ALIAS);
    }

    static void deleteTree(File f) {
        if (f == null || !f.exists()) return;
        File[] kids = f.listFiles();
        if (kids != null) for (File k : kids) deleteTree(k);
        //noinspection ResultOfMethodCallIgnored
        f.delete();
    }
}
