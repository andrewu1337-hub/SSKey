package app.sskey.sys;

import android.content.Context;
import android.net.Uri;

import java.io.File;
import java.util.UUID;

/** Временные расшифрованные файлы (чтобы открыть PDF в другом приложении). Стираются при блокировке и запуске. */
public final class TempFiles {
    private TempFiles() {}

    public static File root(Context c) {
        File d = new File(c.getCacheDir(), "tmp");
        if (!d.exists()) d.mkdirs();
        return d;
    }

    /** Новый файл в собственной случайной папке. */
    public static File create(Context c, String name) {
        File d = new File(root(c), UUID.randomUUID().toString().replace("-", ""));
        d.mkdirs();
        return new File(d, safeName(name));
    }

    public static String safeName(String name) {
        if (name == null || name.trim().isEmpty()) name = "file";
        name = name.replaceAll("[\\\\/:*?\"<>|\\x00-\\x1f]", "_");
        if (name.equals(".") || name.equals("..")) name = "file";
        if (name.length() > 120) name = name.substring(name.length() - 120);
        return name;
    }

    public static Uri uri(Context c, File f) {
        return new Uri.Builder().scheme("content").authority(TempProvider.authority(c))
                .appendPath(f.getParentFile().getName())
                .appendPath(f.getName()).build();
    }

    public static void clean(Context c) {
        delete(new File(c.getCacheDir(), "tmp"));
    }

    static void delete(File f) {
        if (f == null || !f.exists()) return;
        File[] k = f.listFiles();
        if (k != null) for (File x : k) delete(x);
        //noinspection ResultOfMethodCallIgnored
        f.delete();
    }
}
