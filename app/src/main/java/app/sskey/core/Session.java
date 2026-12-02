package app.sskey.core;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import app.sskey.Prefs;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Открытая сессия: ключ DEK и расшифрованные данные живут только здесь и только пока приложение разблокировано.
 * При блокировке всё затирается.
 */
public final class Session {
    private Session() {}

    private static byte[] dek;
    private static Vault vault;
    private static long suspendUntil;

    /** Один поток для записи на диск: сохранения идут строго по очереди. */
    public static final ExecutorService IO = Executors.newSingleThreadExecutor();
    /** Потоки для тяжёлых задач (расшифровка картинок и т.п.). */
    public static final ExecutorService WORK = Executors.newFixedThreadPool(3);
    public static final Handler MAIN = new Handler(Looper.getMainLooper());

    public interface LockListener {
        void onVaultLocked();
    }

    private static final List<LockListener> listeners = new ArrayList<>();

    public static synchronized void addListener(LockListener l) {
        if (!listeners.contains(l)) listeners.add(l);
    }

    public static synchronized void removeListener(LockListener l) {
        listeners.remove(l);
    }

    public static synchronized boolean unlocked() {
        return dek != null && vault != null;
    }

    public static synchronized Vault vault() {
        return vault;
    }

    /** Копия ключа — вызывающий обязан затереть её после использования. */
    public static synchronized byte[] keyCopy() {
        if (dek == null) throw new IllegalStateException("locked");
        return dek.clone();
    }

    /** Открывает хранилище ключом DEK (ключ переходит во владение сессии). */
    public static void open(Context c, byte[] key) throws Exception {
        String json = VaultStore.loadData(c, key);
        Vault v = Vault.fromJson(json);
        synchronized (Session.class) {
            if (dek != null && dek != key) Crypto.wipe(dek);
            dek = key;
            vault = v;
        }
    }

    /** Стирает буфер обмена, если там, возможно, лежит скопированный из SSKey секрет. */
    static void clearClipboard(Context c) {
        try {
            android.content.ClipboardManager cm = (android.content.ClipboardManager) c.getApplicationContext()
                    .getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm == null || !cm.hasPrimaryClip()) return;
            android.content.ClipDescription d = cm.getPrimaryClipDescription();
            // только наш секрет (помечен как чувствительный), чужой буфер не трогаем
            boolean ours = d != null && "SSKey".contentEquals(d.getLabel() == null ? "" : d.getLabel());
            boolean sensitive = d != null && android.os.Build.VERSION.SDK_INT >= 33
                    && d.getExtras() != null && d.getExtras().getBoolean(android.content.ClipDescription.EXTRA_IS_SENSITIVE);
            if (ours || sensitive) cm.clearPrimaryClip();
        } catch (Exception ignored) {
        }
    }

    public static void lock(Context c) {
        List<LockListener> ls;
        byte[] copy;
        synchronized (Session.class) {
            if (dek == null && vault == null) return;
            copy = dek != null ? dek.clone() : null;
            Crypto.wipe(dek);
            dek = null;
            vault = null;
            ls = new ArrayList<>(listeners);
        }
        if (copy != null) Backup.flushPending(c, copy);
        clearClipboard(c);
        app.sskey.ui.Images.clearCache();
        app.sskey.sys.TempFiles.clean(c);
        for (LockListener l : ls) {
            try {
                l.onVaultLocked();
            } catch (Exception ignored) {
            }
        }
    }

    /** Сохраняет данные на диск (в фоне) и запускает автокопию на Google Диск. */
    public static void save(Context c) {
        final Context app = c.getApplicationContext();
        final String json;
        final byte[] k;
        synchronized (Session.class) {
            if (vault == null || dek == null) return;
            json = vault.toJson();
            k = dek.clone();
        }
        IO.execute(() -> {
            try {
                VaultStore.saveData(app, k, json);
                Backup.scheduleAuto(app);
            } catch (Exception e) {
                android.util.Log.e("SSKey", "save failed", e);
            } finally {
                Crypto.wipe(k);
            }
        });
    }

    /** Удаляет вложения, на которые больше нет ссылок. */
    public static void collectGarbage(Context c) {
        final Context app = c.getApplicationContext();
        final List<String> used;
        synchronized (Session.class) {
            if (vault == null) return;
            used = vault.allBlobIds();
        }
        String wall = Prefs.wallpaper(app);
        if (wall != null) used.add(wall);
        IO.execute(() -> {
            for (String id : VaultStore.blobIds(app)) if (!used.contains(id)) VaultStore.deleteBlob(app, id);
        });
    }

    // ---------- вложения ----------

    public static String putBlob(Context c, byte[] plain) throws Exception {
        byte[] k = keyCopy();
        try {
            return VaultStore.putBlob(c, k, plain);
        } finally {
            Crypto.wipe(k);
        }
    }

    public static byte[] getBlob(Context c, String id) throws Exception {
        byte[] k = keyCopy();
        try {
            return VaultStore.getBlob(c, k, id);
        } finally {
            Crypto.wipe(k);
        }
    }

    // ---------- приостановка автоблокировки (камера, выбор файла) ----------

    public static synchronized void suspendAutoLock(long ms) {
        suspendUntil = System.currentTimeMillis() + ms;
    }

    public static synchronized void resumeAutoLock() {
        suspendUntil = 0;
    }

    public static synchronized boolean autoLockSuspended() {
        return System.currentTimeMillis() < suspendUntil;
    }

    public static synchronized long suspendLeft() {
        return Math.max(0, suspendUntil - System.currentTimeMillis());
    }
}
