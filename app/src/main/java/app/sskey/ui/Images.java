package app.sskey.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.media.ExifInterface;
import android.net.Uri;
import android.util.LruCache;
import android.widget.ImageView;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;

import app.sskey.core.Crypto;
import app.sskey.core.Session;

/** Картинки: подготовка перед шифрованием и расшифровка для показа (только в памяти). */
public final class Images {
    private Images() {}

    public static final int PHOTO_MAX = 2560, THUMB_MAX = 520;

    private static final LruCache<String, Bitmap> cache = new LruCache<String, Bitmap>(40 * 1024 * 1024) {
        @Override
        protected int sizeOf(String k, Bitmap b) {
            return b.getAllocationByteCount();
        }
    };

    public static void clearCache() {
        cache.evictAll();
    }

    public static void trim() {
        cache.trimToSize(cache.maxSize() / 4);
    }

    public static byte[] readAll(InputStream in, long max) throws IOException {
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        byte[] buf = new byte[1 << 16];
        long total = 0;
        int n;
        while ((n = in.read(buf)) > 0) {
            total += n;
            if (total > max) throw new IOException("Файл слишком большой (максимум " + Ui.size(max) + ")");
            bo.write(buf, 0, n);
        }
        return bo.toByteArray();
    }

    public static Bitmap decode(byte[] data, int maxSide) {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(data, 0, data.length, o);
        int s = 1;
        int big = Math.max(o.outWidth, o.outHeight);
        while (big / (s * 2) >= maxSide) s *= 2;
        BitmapFactory.Options o2 = new BitmapFactory.Options();
        o2.inSampleSize = s;
        Bitmap b = BitmapFactory.decodeByteArray(data, 0, data.length, o2);
        if (b == null) return null;
        int side = Math.max(b.getWidth(), b.getHeight());
        if (side > maxSide) {
            float k = maxSide / (float) side;
            Bitmap sc = Bitmap.createScaledBitmap(b, Math.round(b.getWidth() * k), Math.round(b.getHeight() * k), true);
            if (sc != b) b.recycle();
            b = sc;
        }
        return b;
    }

    static int orientation(byte[] data) {
        try {
            ExifInterface e = new ExifInterface(new ByteArrayInputStream(data));
            return e.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
        } catch (Exception e) {
            return ExifInterface.ORIENTATION_NORMAL;
        }
    }

    static Bitmap rotate(Bitmap b, int orientation) {
        int deg;
        switch (orientation) {
            case ExifInterface.ORIENTATION_ROTATE_90: deg = 90; break;
            case ExifInterface.ORIENTATION_ROTATE_180: deg = 180; break;
            case ExifInterface.ORIENTATION_ROTATE_270: deg = 270; break;
            default: return b;
        }
        Matrix m = new Matrix();
        m.postRotate(deg);
        Bitmap r = Bitmap.createBitmap(b, 0, 0, b.getWidth(), b.getHeight(), m, true);
        if (r != b) b.recycle();
        return r;
    }

    public static byte[] jpeg(Bitmap b, int q) {
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        b.compress(Bitmap.CompressFormat.JPEG, q, bo);
        return bo.toByteArray();
    }

    /** Фото из галереи/камеры/сканера → JPEG без EXIF (без геометки), уменьшенный. [0] — фото, [1] — миниатюра. */
    public static byte[][] prepare(Context c, Uri uri) throws IOException {
        byte[] raw;
        try (InputStream in = c.getContentResolver().openInputStream(uri)) {
            if (in == null) throw new IOException("Не удалось открыть картинку");
            raw = readAll(in, 60L * 1024 * 1024);
        }
        return prepare(raw);
    }

    public static byte[][] prepare(byte[] raw) throws IOException {
        int or = orientation(raw);
        Bitmap b = decode(raw, PHOTO_MAX);
        Crypto.wipe(raw);
        if (b == null) throw new IOException("Это не картинка");
        b = rotate(b, or);
        byte[] full = jpeg(b, 90);
        Bitmap t = scaleTo(b, THUMB_MAX);
        byte[] th = jpeg(t, 82);
        if (t != b) t.recycle();
        b.recycle();
        return new byte[][]{full, th};
    }

    public static Bitmap scaleTo(Bitmap b, int maxSide) {
        int side = Math.max(b.getWidth(), b.getHeight());
        if (side <= maxSide) return b;
        float k = maxSide / (float) side;
        return Bitmap.createScaledBitmap(b, Math.max(1, Math.round(b.getWidth() * k)),
                Math.max(1, Math.round(b.getHeight() * k)), true);
    }

    /** Расшифровать и раскодировать (в фоновом потоке). */
    public static Bitmap loadSync(Context c, String blobId, int maxSide) throws Exception {
        String key = blobId + "@" + maxSide;
        Bitmap b = cache.get(key);
        if (b != null) return b;
        byte[] data = Session.getBlob(c, blobId);
        b = decode(data, maxSide);
        Crypto.wipe(data);
        if (b != null) cache.put(key, b);
        return b;
    }

    public static Bitmap cached(String blobId, int maxSide) {
        return cache.get(blobId + "@" + maxSide);
    }

    public interface Got {
        void got(Bitmap b);
    }

    /** Асинхронно показать картинку из хранилища. */
    public static void load(Context c, String blobId, int maxSide, Got got) {
        if (blobId == null) return;
        Bitmap hit = cached(blobId, maxSide);
        if (hit != null) {
            got.got(hit);
            return;
        }
        final Context app = c.getApplicationContext();
        Session.WORK.execute(() -> {
            Bitmap b = null;
            try {
                if (Session.unlocked()) b = loadSync(app, blobId, maxSide);
            } catch (Exception ignored) {
            }
            final Bitmap fb = b;
            if (fb != null) Session.MAIN.post(() -> got.got(fb));
        });
    }

    public static void into(ImageView iv, String blobId, int maxSide) {
        iv.setTag(blobId);
        load(iv.getContext(), blobId, maxSide, b -> {
            if (blobId.equals(iv.getTag())) {
                boolean fresh = iv.getDrawable() == null;
                iv.setImageBitmap(b);
                if (fresh) {
                    iv.setAlpha(0f);
                    iv.animate().alpha(1f).setDuration(180).start();
                }
            }
        });
    }
}
