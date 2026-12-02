package app.sskey.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.View;

import app.sskey.core.Vault;

/**
 * Банковская карта как в приложении банка.
 * Фон: два цвета (градиент) или флаг страны (смайлик-флаг, растянутый и смягчённый).
 * В углу — название банка, справа — флаг. Номер скрыт, видны последние 4 цифры.
 */
public class BankCardView extends View {

    private Vault.Item item;
    private boolean reveal;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final RectF r = new RectF();
    private Bitmap flagBmp;
    private String flagFor;

    public BankCardView(Context c) {
        super(c);
        setLayerType(LAYER_TYPE_HARDWARE, null);
    }

    public void set(Vault.Item it, boolean reveal) {
        this.item = it;
        this.reveal = reveal;
        invalidate();
    }

    public void setReveal(boolean v) {
        reveal = v;
        invalidate();
    }

    @Override
    protected void onMeasure(int wSpec, int hSpec) {
        int w = MeasureSpec.getSize(wSpec);
        setMeasuredDimension(w, Math.round(w / 1.586f));
    }

    public static String digits(String s) {
        return s == null ? "" : s.replaceAll("[^0-9]", "");
    }

    public static String network(String num) {
        String d = digits(num);
        if (d.isEmpty()) return "";
        if (d.startsWith("4")) return "VISA";
        if (d.length() >= 2) {
            int two = Integer.parseInt(d.substring(0, 2));
            if (two >= 51 && two <= 55) return "Mastercard";
            if (two == 34 || two == 37) return "AMEX";
            if (two == 62) return "UnionPay";
            if (two == 50 || (two >= 56 && two <= 69)) return "Maestro";
        }
        if (d.length() >= 4) {
            int four = Integer.parseInt(d.substring(0, 4));
            if (four >= 2200 && four <= 2204) return "МИР";
            if (four >= 2221 && four <= 2720) return "Mastercard";
        }
        return "";
    }

    /** 1234 5678 9012 3456 (Amex: 4-6-5). */
    public static String format(String num) {
        String d = digits(num);
        int[] groups = d.startsWith("34") || d.startsWith("37") ? new int[]{4, 6, 5} : null;
        StringBuilder sb = new StringBuilder();
        if (groups != null) {
            int pos = 0;
            for (int g : groups) {
                if (pos >= d.length()) break;
                if (sb.length() > 0) sb.append("  ");
                sb.append(d, pos, Math.min(d.length(), pos + g));
                pos += g;
            }
            if (pos < d.length()) sb.append(d.substring(pos));
        } else {
            for (int i = 0; i < d.length(); i++) {
                if (i > 0 && i % 4 == 0) sb.append("  ");
                sb.append(d.charAt(i));
            }
        }
        return sb.toString();
    }

    public static String masked(String num) {
        String d = digits(num);
        String last = d.length() >= 4 ? d.substring(d.length() - 4) : d;
        return "••••  ••••  ••••  " + last;
    }

    private Bitmap flagBitmap(String cc) {
        if (cc.equals(flagFor) && flagBmp != null) return flagBmp;
        String f = Icons.flag(cc);
        if (f.isEmpty()) return null;
        Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        tp.setTextSize(120);
        Rect b = new Rect();
        tp.getTextBounds(f, 0, f.length(), b);
        int w = Math.max(1, b.width()), h = Math.max(1, b.height());
        Bitmap full = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        new Canvas(full).drawText(f, -b.left, -b.top, tp);
        // обрезаем края (у смайлика-флага скругления и тень), остаётся «полотно» флага
        int cx = Math.round(w * 0.12f), cy = Math.round(h * 0.16f);
        int cw = Math.max(1, w - cx * 2), ch = Math.max(1, h - cy * 2);
        Bitmap crop = Bitmap.createBitmap(full, cx, cy, cw, ch);
        // уменьшаем и увеличиваем обратно — получается мягкий, без пикселей
        Bitmap small = Bitmap.createScaledBitmap(crop, Math.max(2, cw / 3), Math.max(2, ch / 3), true);
        flagBmp = small;
        flagFor = cc;
        return small;
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        float rad = Ui.dp(18);
        r.set(0, 0, w, h);
        Vault.Item it = item;
        int c1 = 0xFF1C1C1E, c2 = 0xFF3A3A3C;
        String cc = "";
        boolean flagStyle = false;
        if (it != null) {
            c1 = parse(it.get("c1"), c1);
            c2 = parse(it.get("c2"), c2);
            cc = it.get("cc");
            flagStyle = "flag".equals(it.get("style")) && !cc.isEmpty();
        }
        c.save();
        android.graphics.Path clip = new android.graphics.Path();
        clip.addRoundRect(r, rad, rad, android.graphics.Path.Direction.CW);
        c.clipPath(clip);

        boolean lightBg;
        if (flagStyle && flagBitmap(cc) != null) {
            Bitmap fb = flagBitmap(cc);
            float k = Math.max(w / fb.getWidth(), h / fb.getHeight());
            float dw = fb.getWidth() * k, dh = fb.getHeight() * k;
            RectF dst = new RectF((w - dw) / 2, (h - dh) / 2, (w + dw) / 2, (h + dh) / 2);
            c.drawBitmap(fb, null, dst, p);
            p.setShader(new LinearGradient(0, 0, w, h, 0x59000000, 0x99000000, Shader.TileMode.CLAMP));
            c.drawRect(r, p);
            p.setShader(null);
            lightBg = false;
        } else {
            p.setShader(new LinearGradient(0, 0, w, h, c1, c2, Shader.TileMode.CLAMP));
            c.drawRect(r, p);
            p.setShader(null);
            lightBg = Ui.isLight(c1) && Ui.isLight(c2);
        }
        // мягкий блик
        p.setShader(new RadialGradient(w * 0.15f, h * 0.05f, w * 0.9f, 0x22FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
        c.drawRect(r, p);
        p.setShader(null);

        int fg = lightBg ? 0xFF111111 : 0xFFFFFFFF;
        int fg2 = lightBg ? 0x99111111 : 0xB3FFFFFF;
        float pad = w * 0.065f;

        // банк — верхний левый угол
        String bank = it == null ? "" : it.get("bank");
        if (bank.isEmpty() && it != null) bank = it.title;
        p.setColor(fg);
        p.setTypeface(Ui.font(700));
        p.setTextSize(w * 0.052f);
        c.drawText(ellipsize(bank, w * 0.6f), pad, pad + w * 0.045f, p);

        // флаг страны — верхний правый угол
        if (!cc.isEmpty() && !flagStyle) {
            String f = Icons.flag(cc);
            p.setTextSize(w * 0.07f);
            float fw = p.measureText(f);
            c.drawText(f, w - pad - fw, pad + w * 0.055f, p);
        }

        // чип
        float chipW = w * 0.12f, chipH = chipW * 0.76f;
        float chipX = pad, chipY = h * 0.36f;
        RectF chip = new RectF(chipX, chipY, chipX + chipW, chipY + chipH);
        p.setShader(new LinearGradient(chipX, chipY, chipX + chipW, chipY + chipH, 0xFFE8D29A, 0xFFAD8E50, Shader.TileMode.CLAMP));
        c.drawRoundRect(chip, chipW * 0.16f, chipW * 0.16f, p);
        p.setShader(null);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Math.max(1, w * 0.0035f));
        p.setColor(0x66513A12);
        c.drawLine(chipX, chipY + chipH * 0.5f, chipX + chipW, chipY + chipH * 0.5f, p);
        c.drawLine(chipX + chipW * 0.36f, chipY, chipX + chipW * 0.36f, chipY + chipH, p);
        c.drawLine(chipX + chipW * 0.64f, chipY, chipX + chipW * 0.64f, chipY + chipH, p);
        // бесконтактная оплата
        p.setColor(fg2);
        p.setStrokeWidth(w * 0.006f);
        p.setStrokeCap(Paint.Cap.ROUND);
        float wx = chipX + chipW + w * 0.04f, wy = chipY + chipH / 2;
        for (int i = 1; i <= 3; i++) {
            float rr = w * 0.016f * i;
            c.drawArc(new RectF(wx - rr, wy - rr, wx + rr, wy + rr), -45, 90, false, p);
        }
        p.setStyle(Paint.Style.FILL);

        // номер
        String num = it == null ? "" : it.get("number");
        String shown = num.isEmpty() ? "••••  ••••  ••••  ••••" : reveal ? format(num) : masked(num);
        p.setColor(fg);
        p.setTypeface(Typeface.create(Typeface.MONOSPACE, 500, false));
        p.setTextSize(w * 0.062f);
        p.setLetterSpacing(0.02f);
        float nw = p.measureText(shown);
        if (nw > w - pad * 2) p.setTextSize(p.getTextSize() * (w - pad * 2) / nw);
        c.drawText(shown, pad, h * 0.70f, p);
        p.setLetterSpacing(0f);

        // владелец и срок
        p.setTypeface(Ui.font(600));
        p.setTextSize(w * 0.036f);
        String holder = it == null ? "" : it.get("holder").toUpperCase();
        c.drawText(ellipsize(holder, w * 0.5f), pad, h - pad, p);
        String exp = it == null ? "" : it.get("exp");
        if (!exp.isEmpty()) {
            p.setColor(fg2);
            p.setTextSize(w * 0.022f);
            float lx = w * 0.56f;
            c.drawText("ДО", lx, h - pad - w * 0.045f, p);
            p.setColor(fg);
            p.setTextSize(w * 0.036f);
            c.drawText(exp, lx, h - pad, p);
        }

        // платёжная система — нижний правый угол (просто текстом)
        String net = network(num);
        if (!net.isEmpty()) {
            p.setColor(fg);
            p.setTypeface(Typeface.create(Typeface.DEFAULT, 800, net.equals("VISA")));
            p.setTextSize(w * (net.equals("VISA") ? 0.058f : 0.04f));
            float tw = p.measureText(net);
            c.drawText(net, w - pad - tw, h - pad, p);
        }
        c.restore();
    }

    private String ellipsize(String s, float max) {
        if (s == null) return "";
        if (p.measureText(s) <= max) return s;
        while (s.length() > 1 && p.measureText(s + "…") > max) s = s.substring(0, s.length() - 1);
        return s + "…";
    }

    static int parse(String s, int def) {
        if (s == null || s.isEmpty()) return def;
        try {
            return (int) Long.parseLong(s.replace("#", ""), 16) | 0xFF000000;
        } catch (Exception e) {
            return def;
        }
    }

    public static String hex(int color) {
        return String.format("%06X", color & 0xFFFFFF);
    }
}
