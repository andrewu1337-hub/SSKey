package app.sskey.ui;

import android.app.Activity;
import android.content.ClipData;
import android.content.Context;
import android.content.Intent;
import android.content.IntentSender;
import android.database.Cursor;
import android.net.Uri;
import android.provider.MediaStore;
import android.provider.OpenableColumns;

import com.google.mlkit.vision.documentscanner.GmsDocumentScanner;
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions;
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning;
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult;

import java.io.File;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

import app.sskey.core.Crypto;
import app.sskey.core.Session;
import app.sskey.core.Vault;
import app.sskey.sys.TempFiles;

/** Добавление фото, файлов и сканов документов: всё сразу шифруется, исходники во временных папках стираются. */
public final class Importer {
    private Importer() {}

    public static final long MAX_FILE = 100L * 1024 * 1024;
    static final int REQ_OPEN_EXTERNAL = 90;

    private static File pendingCamera;

    public static void pickImages(BaseActivity a, int req, boolean multiple) {
        Intent i;
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            i = new Intent(MediaStore.ACTION_PICK_IMAGES);
            if (multiple) i.putExtra(MediaStore.EXTRA_PICK_IMAGES_MAX, 20);
        } else {
            i = new Intent(Intent.ACTION_GET_CONTENT);
            i.setType("image/*");
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, multiple);
        }
        a.launchForResult(i, req);
    }

    public static void pickFiles(BaseActivity a, int req, boolean multiple) {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, multiple);
        a.launchForResult(i, req);
    }

    public static void camera(BaseActivity a, int req) {
        pendingCamera = TempFiles.create(a, "camera.jpg");
        Uri u = TempFiles.uri(a, pendingCamera);
        Intent i = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
        i.putExtra(MediaStore.EXTRA_OUTPUT, u);
        i.setClipData(ClipData.newRawUri("photo", u));
        i.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_READ_URI_PERMISSION);
        a.launchForResult(i, req);
    }

    /** Фото с камеры: забираем и удаляем временный файл. */
    public static Uri cameraResult(Context c) {
        if (pendingCamera == null || !pendingCamera.exists() || pendingCamera.length() == 0) return null;
        return Uri.fromFile(pendingCamera);
    }

    public static void cleanCamera() {
        if (pendingCamera != null) {
            File d = pendingCamera.getParentFile();
            //noinspection ResultOfMethodCallIgnored
            pendingCamera.delete();
            if (d != null) //noinspection ResultOfMethodCallIgnored
                d.delete();
            pendingCamera = null;
        }
    }

    public static List<Uri> uris(Intent data) {
        List<Uri> l = new ArrayList<>();
        if (data == null) return l;
        ClipData cd = data.getClipData();
        if (cd != null) for (int i = 0; i < cd.getItemCount(); i++) {
            Uri u = cd.getItemAt(i).getUri();
            if (u != null) l.add(u);
        }
        if (l.isEmpty() && data.getData() != null) l.add(data.getData());
        return l;
    }

    // ---------- сканер документов (ML Kit: обрезка, выравнивание, свет и контраст) ----------

    public static void scan(BaseActivity a, int req, int pages) {
        GmsDocumentScannerOptions opt = new GmsDocumentScannerOptions.Builder()
                .setGalleryImportAllowed(true)
                .setPageLimit(Math.max(1, pages))
                .setResultFormats(GmsDocumentScannerOptions.RESULT_FORMAT_JPEG)
                .setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_FULL)
                .build();
        GmsDocumentScanner sc = GmsDocumentScanning.getClient(opt);
        Session.suspendAutoLock(5 * 60_000L);
        sc.getStartScanIntent(a)
                .addOnSuccessListener(sender -> {
                    try {
                        a.startIntentSenderForResult(sender, req, null, 0, 0, 0);
                    } catch (IntentSender.SendIntentException e) {
                        Session.resumeAutoLock();
                        Ui.toast(a, "Сканер не запустился");
                    }
                })
                .addOnFailureListener(e -> {
                    Session.resumeAutoLock();
                    Ui.toast(a, "Сканер недоступен: " + e.getMessage() + ". Выбери фото из галереи.");
                    pickImages(a, req + 100, pages > 1);
                });
    }

    public static List<Uri> scanResult(Intent data) {
        List<Uri> l = new ArrayList<>();
        GmsDocumentScanningResult r = GmsDocumentScanningResult.fromActivityResultIntent(data);
        if (r != null && r.getPages() != null)
            for (GmsDocumentScanningResult.Page p : r.getPages()) l.add(p.getImageUri());
        return l;
    }

    // ---------- шифрование ----------

    /** Фото → зашифрованные полное изображение и миниатюра. */
    public static Vault.Block photo(Context c, Uri u) throws Exception {
        byte[][] img = Images.prepare(c, u);
        Vault.Block b = new Vault.Block(Vault.B_PHOTO);
        try {
            b.blob = Session.putBlob(c, img[0]);
            b.thumb = Session.putBlob(c, img[1]);
            b.size = img[0].length;
        } finally {
            Crypto.wipe(img[0]);
            Crypto.wipe(img[1]);
        }
        deleteIfOurs(c, u);
        return b;
    }

    /** Документ из одной или двух сторон. */
    public static Vault.Block doc(Context c, Uri front, Uri back) throws Exception {
        Vault.Block b = new Vault.Block(Vault.B_DOC);
        setSide(c, b, front, true);
        if (back != null) setSide(c, b, back, false);
        return b;
    }

    public static void setSide(Context c, Vault.Block b, Uri u, boolean front) throws Exception {
        byte[][] img = Images.prepare(c, u);
        try {
            String full = Session.putBlob(c, img[0]);
            String th = Session.putBlob(c, img[1]);
            if (front) {
                b.blob = full;
                b.thumb = th;
            } else {
                b.blob2 = full;
                b.thumb2 = th;
            }
        } finally {
            Crypto.wipe(img[0]);
            Crypto.wipe(img[1]);
        }
        deleteIfOurs(c, u);
    }

    /** Любой файл → зашифрованное вложение. */
    public static Vault.Block file(Context c, Uri u) throws Exception {
        String name = "file";
        long size = 0;
        try (Cursor cur = c.getContentResolver().query(u, new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE}, null, null, null)) {
            if (cur != null && cur.moveToFirst()) {
                if (!cur.isNull(0)) name = cur.getString(0);
                if (!cur.isNull(1)) size = cur.getLong(1);
            }
        } catch (Exception ignored) {
        }
        if (size > MAX_FILE) throw new Exception("Файл больше " + Ui.size(MAX_FILE));
        byte[] data;
        try (InputStream in = c.getContentResolver().openInputStream(u)) {
            if (in == null) throw new Exception("Не удалось открыть файл");
            data = Images.readAll(in, MAX_FILE);
        }
        Vault.Block b = new Vault.Block(Vault.B_FILE);
        try {
            b.blob = Session.putBlob(c, data);
        } finally {
            b.size = data.length;
            Crypto.wipe(data);
        }
        b.name = name;
        b.mime = c.getContentResolver().getType(u);
        if (b.mime != null && b.mime.startsWith("image/")) {
            try {
                byte[][] img = Images.prepare(c, u);
                b.thumb = Session.putBlob(c, img[1]);
                Crypto.wipe(img[0]);
                Crypto.wipe(img[1]);
            } catch (Exception ignored) {
            }
        }
        return b;
    }

    /** Временные файлы камеры/сканера в нашей папке — удаляем сразу после шифрования. */
    static void deleteIfOurs(Context c, Uri u) {
        if (u == null) return;
        if ("file".equals(u.getScheme()) && u.getPath() != null) {
            File f = new File(u.getPath());
            try {
                String cache = c.getCacheDir().getCanonicalPath();
                if (f.getCanonicalPath().startsWith(cache)) //noinspection ResultOfMethodCallIgnored
                    f.delete();
            } catch (Exception ignored) {
            }
        }
    }

    /** Открыть вложение в другом приложении (PDF и т.п.): расшифровываем во временный файл с разовым доступом. */
    public static void open(Activity a, Vault.Block b) {
        final Context app = a.getApplicationContext();
        Session.WORK.execute(() -> {
            try {
                byte[] data = Session.getBlob(app, b.blob);
                File f = TempFiles.create(app, b.name);
                try (java.io.FileOutputStream o = new java.io.FileOutputStream(f)) {
                    o.write(data);
                } finally {
                    Crypto.wipe(data);
                }
                Uri u = TempFiles.uri(app, f);
                Intent i = new Intent(Intent.ACTION_VIEW);
                i.setDataAndType(u, b.mime != null ? b.mime : "application/octet-stream");
                i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                a.runOnUiThread(() -> {
                    try {
                        Intent chooser = Intent.createChooser(i, b.name);
                        // launchForResult: когда вернёшься в SSKey, автоблокировка снова включится
                        // (иначе приложение осталось бы разблокированным на все 5 минут)
                        if (a instanceof BaseActivity) ((BaseActivity) a).launchForResult(chooser, REQ_OPEN_EXTERNAL);
                        else {
                            Session.suspendAutoLock(5 * 60_000L);
                            a.startActivity(chooser);
                        }
                    } catch (Exception e) {
                        Ui.toast(a, "Нет приложения, чтобы открыть этот файл");
                    }
                });
            } catch (Exception e) {
                a.runOnUiThread(() -> Ui.toast(a, "Не удалось открыть: " + e.getMessage()));
            }
        });
    }

    /** Сохранить расшифрованную копию файла (например, в «Загрузки»). */
    public static void export(Activity a, Vault.Block b, Uri dest) {
        final Context app = a.getApplicationContext();
        Session.WORK.execute(() -> {
            try {
                byte[] data = Session.getBlob(app, b.blob);
                try (java.io.OutputStream o = app.getContentResolver().openOutputStream(dest, "wt")) {
                    if (o == null) throw new Exception("нет доступа");
                    o.write(data);
                } finally {
                    Crypto.wipe(data);
                }
                a.runOnUiThread(() -> Ui.toast(a, "Сохранено"));
            } catch (Exception e) {
                a.runOnUiThread(() -> Ui.toast(a, "Не удалось сохранить: " + e.getMessage()));
            }
        });
    }
}
