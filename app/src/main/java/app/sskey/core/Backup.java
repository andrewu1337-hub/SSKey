package app.sskey.core;

import android.content.Context;
import android.net.Uri;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import app.sskey.Prefs;

/**
 * Резервная копия: один файл .sskey (например, на Google Диске).
 * Внутри только зашифрованные данные + DEK, зашифрованный мастер-паролем. Без мастер-пароля файл бесполезен.
 *
 * Формат: "SSKEYBK1" | int len | JSON-заголовок | записи [тип(1) | id(UTF) | int len | байты] ... | 0
 * Последняя запись — зашифрованный манифест со списком всех вложений и хешем данных:
 * подмену или удаление отдельных частей файла видно при восстановлении.
 */
public final class Backup {
    private Backup() {}

    static final byte[] MAGIC = "SSKEYBK1".getBytes(StandardCharsets.US_ASCII);
    static final int T_END = 0, T_DATA = 1, T_BLOB = 2, T_MANIFEST = 3;
    static final byte[] AAD_MANIFEST = Crypto.ascii("sskey:manifest:v1");
    static final int MAX_ENTRY = 110 * 1024 * 1024;        // одна запись — не больше вложения + запас
    static final long MAX_TOTAL = 3L * 1024 * 1024 * 1024;  // весь файл копии — до 3 ГБ
    static final int MAX_ENTRIES = 20000;                   // записей в файле

    public static class BadFile extends Exception {
        public BadFile(String m) { super(m); }
    }

    // ---------- запись ----------

    public static void write(Context c, OutputStream os, byte[] dek) throws Exception {
        JSONObject h = VaultStore.readHeader(c);
        JSONObject bh = new JSONObject();
        bh.put("v", 1);
        bh.put("app", "SSKey");
        bh.put("created", System.currentTimeMillis());
        bh.put("m", h.getJSONObject("m"));

        DataOutputStream out = new DataOutputStream(new BufferedOutputStream(os, 1 << 16));
        out.write(MAGIC);
        byte[] hb = bh.toString().getBytes(StandardCharsets.UTF_8);
        out.writeInt(hb.length);
        out.write(hb);

        byte[] data = VaultStore.read(VaultStore.dataFile(c));
        entry(out, T_DATA, "data", data);

        JSONArray ids = new JSONArray();
        for (String id : VaultStore.blobIds(c)) {
            entry(out, T_BLOB, id, VaultStore.read(VaultStore.blobFile(c, id)));
            ids.put(id);
        }
        JSONObject man = new JSONObject();
        man.put("ids", ids);
        man.put("data", sha256hex(data));
        man.put("t", System.currentTimeMillis());
        entry(out, T_MANIFEST, "manifest",
                Crypto.seal(dek, man.toString().getBytes(StandardCharsets.UTF_8), AAD_MANIFEST));
        out.writeByte(T_END);
        out.flush();
    }

    private static void entry(DataOutputStream out, int type, String id, byte[] bytes) throws IOException {
        out.writeByte(type);
        out.writeUTF(id);
        out.writeInt(bytes.length);
        out.write(bytes);
    }

    static String sha256hex(byte[] b) throws Exception {
        byte[] d = MessageDigest.getInstance("SHA-256").digest(b);
        StringBuilder sb = new StringBuilder();
        for (byte x : d) sb.append(String.format("%02x", x));
        return sb.toString();
    }

    /** Записывает копию в выбранный пользователем файл (Google Диск и т.п.). */
    public static void writeToUri(Context c, Uri uri, byte[] dek) throws Exception {
        OutputStream os;
        try {
            os = c.getContentResolver().openOutputStream(uri, "wt");
        } catch (FileNotFoundException | IllegalArgumentException | UnsupportedOperationException e) {
            os = c.getContentResolver().openOutputStream(uri, "w");
        }
        if (os == null) throw new IOException("Не удалось открыть файл копии");
        try {
            write(c, os, dek);
        } finally {
            os.close();
        }
    }

    // ---------- автокопия ----------

    private static boolean pending;
    private static final Runnable RUN = Backup::runPending;

    /** Отложенная копия: после серии изменений сохраняем один раз, через несколько секунд. */
    public static void scheduleAuto(Context c) {
        final Context app = c.getApplicationContext();
        if (Prefs.backupUri(app) == null || !Prefs.autoBackup(app)) return;
        Session.MAIN.post(() -> {
            synchronized (Backup.class) {
                pending = true;
                appCtx = app;
            }
            Session.MAIN.removeCallbacks(RUN);
            Session.MAIN.postDelayed(RUN, 4000);
        });
    }

    private static Context appCtx;

    private static void runPending() {
        Context app;
        synchronized (Backup.class) {
            if (!pending || appCtx == null) return;
            pending = false;
            app = appCtx;
        }
        if (!Session.unlocked()) return;
        runNow(app, Session.keyCopy(), null);
    }

    /** Если копия ждёт своей очереди — делаем её сейчас (перед блокировкой). */
    static void flushPending(Context c, byte[] dekCopy) {
        boolean p;
        synchronized (Backup.class) {
            p = pending;
            pending = false;
        }
        Session.MAIN.removeCallbacks(RUN);
        if (p) runNow(c.getApplicationContext(), dekCopy, null);
        else Crypto.wipe(dekCopy);
    }

    public interface Done {
        void done(String error);
    }

    public static void runNow(Context c, byte[] dekCopy, Done done) {
        final Context app = c.getApplicationContext();
        final String u = Prefs.backupUri(app);
        Session.IO.execute(() -> {
            String err = null;
            try {
                if (u == null) throw new IOException("Место для копии не выбрано");
                writeToUri(app, Uri.parse(u), dekCopy);
                Prefs.backupResult(app, System.currentTimeMillis(), null);
            } catch (SecurityException e) {
                err = "Нет доступа к файлу копии. Выбери место заново.";
            } catch (Exception e) {
                err = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
            } finally {
                Crypto.wipe(dekCopy);
            }
            if (err != null) Prefs.backupResult(app, 0, err);
            final String fe = err;
            if (done != null) Session.MAIN.post(() -> done.done(fe));
        });
    }

    // ---------- восстановление ----------

    /** Восстанавливает копию. Возвращает DEK. Текущее хранилище на телефоне заменяется. */
    public static byte[] restore(Context c, InputStream is, char[] master) throws Exception {
        DataInputStream in = new DataInputStream(new BufferedInputStream(is, 1 << 16));
        byte[] magic = new byte[MAGIC.length];
        try {
            in.readFully(magic);
        } catch (EOFException e) {
            throw new BadFile("Это не файл копии SSAFE");
        }
        if (!Crypto.equal(magic, MAGIC)) throw new BadFile("Это не файл копии SSAFE");
        int hl = in.readInt();
        if (hl <= 0 || hl > 65536) throw new BadFile("Файл копии повреждён");
        byte[] hb = new byte[hl];
        in.readFully(hb);
        JSONObject bh = new JSONObject(new String(hb, StandardCharsets.UTF_8));
        JSONObject m = bh.getJSONObject("m");

        byte[] dek = VaultStore.openMaster(m, master); // WrongSecret, если пароль неверный

        File tmp = new File(c.getFilesDir(), "restore_tmp");
        VaultStore.deleteTree(tmp);
        File tmpBlobs = new File(tmp, "blobs");
        if (!tmpBlobs.mkdirs()) throw new IOException("mkdir");
        try {
            byte[] data = null;
            Set<String> blobs = new HashSet<>();
            JSONObject man = null;
            long total = 0;
            int count = 0;
            while (true) {
                int t = in.readUnsignedByte();
                if (t == T_END) break;
                if (++count > MAX_ENTRIES) throw new BadFile("В файле копии слишком много записей");
                String id = in.readUTF();
                int len = in.readInt();
                if (len < 0 || len > MAX_ENTRY) throw new BadFile("Файл копии повреждён");
                total += len;
                if (total > MAX_TOTAL) throw new BadFile("Файл копии слишком большой");
                byte[] b = new byte[len];
                in.readFully(b);
                if (t == T_DATA) {
                    if (data != null) throw new BadFile("Файл копии повреждён"); // дубль основной записи
                    Crypto.wipe(Crypto.open(dek, b, VaultStore.AAD_DATA));
                    data = b;
                } else if (t == T_BLOB) {
                    if (!VaultStore.isBlobId(id) || blobs.contains(id)) throw new BadFile("Файл копии повреждён");
                    byte[] plain = Crypto.open(dek, b, VaultStore.blobAad(id));
                    Crypto.wipe(plain);
                    VaultStore.writeAtomic(new File(tmpBlobs, id + ".bin"), b);
                    blobs.add(id);
                } else if (t == T_MANIFEST) {
                    if (man != null) throw new BadFile("Файл копии повреждён"); // дубль манифеста
                    man = new JSONObject(new String(Crypto.open(dek, b, AAD_MANIFEST), StandardCharsets.UTF_8));
                } else {
                    throw new BadFile("Файл копии повреждён");
                }
            }
            if (data == null || man == null) throw new BadFile("Файл копии неполный");
            if (!sha256hex(data).equals(man.getString("data"))) throw new BadFile("Файл копии изменён");
            JSONArray ids = man.getJSONArray("ids");
            Set<String> expected = new HashSet<>();
            for (int i = 0; i < ids.length(); i++) expected.add(ids.getString(i));
            if (!expected.equals(blobs)) throw new BadFile("В файле копии не хватает частей");

            // Всё проверено — ставим на место
            VaultStore.wipe(c);
            JSONObject h = new JSONObject();
            h.put("v", 1);
            h.put("created", bh.optLong("created", System.currentTimeMillis()));
            h.put("m", m);
            VaultStore.writeHeader(c, h);
            VaultStore.writeAtomic(VaultStore.dataFile(c), data);
            File dst = VaultStore.blobDir(c);
            List<String> moved = new ArrayList<>(blobs);
            for (String id : moved) {
                File src = new File(tmpBlobs, id + ".bin");
                if (!src.renameTo(new File(dst, id + ".bin")))
                    VaultStore.writeAtomic(new File(dst, id + ".bin"), VaultStore.read(src));
            }
            return dek;
        } catch (Exception e) {
            Crypto.wipe(dek);
            if (e instanceof javax.crypto.AEADBadTagException) throw new BadFile("Файл копии повреждён или изменён");
            throw e;
        } finally {
            VaultStore.deleteTree(tmp);
        }
    }
}
