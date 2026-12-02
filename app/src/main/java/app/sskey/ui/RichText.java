package app.sskey.ui;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.text.Editable;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextPaint;
import android.text.style.CharacterStyle;
import android.text.style.ForegroundColorSpan;
import android.text.style.LineBackgroundSpan;
import android.text.style.RelativeSizeSpan;
import android.text.style.StyleSpan;
import android.text.style.UpdateAppearance;

import org.json.JSONArray;

import java.util.ArrayList;
import java.util.List;

/** Оформление заметок: жирный, курсив, цвет, размер, разделитель. Хранится как JSON: [[тип, начало, конец, значение]]. */
public final class RichText {
    private RichText() {}

    public static final char DIVIDER_CHAR = '─';
    public static final float[] SIZES = {0.85f, 1f, 1.3f, 1.7f};
    public static final String[] SIZE_NAMES = {"S", "M", "L", "XL"};

    /** Разделитель внутри заметки: линия во всю ширину строки. */
    public static class DividerSpan extends CharacterStyle implements LineBackgroundSpan, UpdateAppearance {
        @Override
        public void updateDrawState(TextPaint tp) {
            tp.setColor(0);
        }

        @Override
        public void drawBackground(Canvas c, Paint p, int left, int right, int top, int baseline, int bottom,
                                   CharSequence text, int start, int end, int lnum) {
            if (!(text instanceof Spanned)) return;
            Spanned s = (Spanned) text;
            DividerSpan[] mine = s.getSpans(start, end, DividerSpan.class);
            if (mine.length == 0) return;
            int color = p.getColor();
            float sw = p.getStrokeWidth();
            p.setColor(Th.text3);
            p.setStrokeWidth(Ui.dp(1));
            float y = (top + bottom) / 2f;
            c.drawLine(left, y, right, y, p);
            p.setColor(color);
            p.setStrokeWidth(sw);
        }
    }

    public static String toJson(Spanned s) {
        JSONArray arr = new JSONArray();
        for (Object o : s.getSpans(0, s.length(), Object.class)) {
            int st = s.getSpanStart(o), en = s.getSpanEnd(o);
            if (st < 0 || en <= st) continue;
            JSONArray e = new JSONArray();
            if (o instanceof DividerSpan) {
                e.put("d").put(st).put(en).put(0);
            } else if (o instanceof StyleSpan) {
                int style = ((StyleSpan) o).getStyle();
                if ((style & Typeface.BOLD) != 0) arr.put(new JSONArray().put("b").put(st).put(en).put(0));
                if ((style & Typeface.ITALIC) != 0) arr.put(new JSONArray().put("i").put(st).put(en).put(0));
                continue;
            } else if (o instanceof ForegroundColorSpan) {
                e.put("c").put(st).put(en).put(((ForegroundColorSpan) o).getForegroundColor());
            } else if (o instanceof RelativeSizeSpan) {
                try {
                    e.put("s").put(st).put(en).put((double) ((RelativeSizeSpan) o).getSizeChange());
                } catch (org.json.JSONException ex) {
                    continue;
                }
            } else continue;
            arr.put(e);
        }
        return arr.length() == 0 ? null : arr.toString();
    }

    public static SpannableStringBuilder build(String text, String json) {
        SpannableStringBuilder sb = new SpannableStringBuilder(text == null ? "" : text);
        if (json == null) return sb;
        try {
            JSONArray arr = new JSONArray(json);
            int len = sb.length();
            for (int i = 0; i < arr.length(); i++) {
                JSONArray e = arr.getJSONArray(i);
                String t = e.getString(0);
                int st = Math.max(0, Math.min(len, e.getInt(1))), en = Math.max(0, Math.min(len, e.getInt(2)));
                if (en <= st) continue;
                Object span;
                switch (t) {
                    case "b": span = new StyleSpan(Typeface.BOLD); break;
                    case "i": span = new StyleSpan(Typeface.ITALIC); break;
                    case "c": span = new ForegroundColorSpan(e.getInt(3)); break;
                    case "s": span = new RelativeSizeSpan((float) e.getDouble(3)); break;
                    case "d": span = new DividerSpan(); break;
                    default: continue;
                }
                sb.setSpan(span, st, en, "d".equals(t) ? Spanned.SPAN_EXCLUSIVE_EXCLUSIVE : Spanned.SPAN_EXCLUSIVE_INCLUSIVE);
            }
        } catch (Exception ignored) {
        }
        return sb;
    }

    // ---------- правка оформления ----------

    /** Если ничего не выделено — берём текущую строку. */
    public static int[] range(Editable e, int selStart, int selEnd) {
        if (selStart != selEnd) return new int[]{Math.min(selStart, selEnd), Math.max(selStart, selEnd)};
        int s = selStart, en = selStart;
        while (s > 0 && e.charAt(s - 1) != '\n') s--;
        while (en < e.length() && e.charAt(en) != '\n') en++;
        return new int[]{s, en};
    }

    interface Match {
        boolean is(Object span);
    }

    /** Убрать спаны в диапазоне, сохранив их части снаружи. */
    static void strip(Editable e, int s, int en, Class<?> cls, Match m) {
        for (Object o : e.getSpans(s, en, cls)) {
            if (o instanceof DividerSpan) continue;
            if (m != null && !m.is(o)) continue;
            int os = e.getSpanStart(o), oe = e.getSpanEnd(o);
            int flags = e.getSpanFlags(o);
            e.removeSpan(o);
            if (os < s) e.setSpan(clone(o), os, s, flags);
            if (oe > en) e.setSpan(clone(o), en, oe, flags);
        }
    }

    static Object clone(Object o) {
        if (o instanceof StyleSpan) return new StyleSpan(((StyleSpan) o).getStyle());
        if (o instanceof ForegroundColorSpan) return new ForegroundColorSpan(((ForegroundColorSpan) o).getForegroundColor());
        if (o instanceof RelativeSizeSpan) return new RelativeSizeSpan(((RelativeSizeSpan) o).getSizeChange());
        return o;
    }

    static boolean covered(Editable e, int s, int en, int style) {
        if (en <= s) return false;
        for (int i = s; i < en; i++) {
            if (e.charAt(i) == '\n') continue;
            boolean has = false;
            for (StyleSpan sp : e.getSpans(i, i + 1, StyleSpan.class))
                if ((sp.getStyle() & style) != 0) has = true;
            if (!has) return false;
        }
        return true;
    }

    public static void toggleStyle(Editable e, int s, int en, int style) {
        if (en <= s) return;
        boolean on = covered(e, s, en, style);
        strip(e, s, en, StyleSpan.class, o -> (((StyleSpan) o).getStyle() & style) != 0);
        if (!on) e.setSpan(new StyleSpan(style), s, en, Spanned.SPAN_EXCLUSIVE_INCLUSIVE);
    }

    public static void color(Editable e, int s, int en, int color) {
        if (en <= s) return;
        strip(e, s, en, ForegroundColorSpan.class, null);
        if (color != 0) e.setSpan(new ForegroundColorSpan(color), s, en, Spanned.SPAN_EXCLUSIVE_INCLUSIVE);
    }

    public static void size(Editable e, int s, int en, float k) {
        if (en <= s) return;
        strip(e, s, en, RelativeSizeSpan.class, null);
        if (k != 1f) e.setSpan(new RelativeSizeSpan(k), s, en, Spanned.SPAN_EXCLUSIVE_INCLUSIVE);
    }

    public static float sizeAt(Spanned e, int pos) {
        RelativeSizeSpan[] r = e.getSpans(pos, Math.min(e.length(), pos + 1), RelativeSizeSpan.class);
        return r.length > 0 ? r[r.length - 1].getSizeChange() : 1f;
    }

    /** Вставить разделитель отдельной строкой. Возвращает новую позицию курсора. */
    public static int insertDivider(Editable e, int pos) {
        StringBuilder ins = new StringBuilder();
        if (pos > 0 && e.charAt(pos - 1) != '\n') ins.append('\n');
        int divAt = pos + ins.length();
        ins.append(DIVIDER_CHAR).append('\n');
        e.insert(pos, ins);
        e.setSpan(new DividerSpan(), divAt, divAt + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return pos + ins.length();
    }

    /** Простой текст без служебных символов (для поиска и превью). */
    public static String plain(String text) {
        if (text == null) return "";
        return text.replace(String.valueOf(DIVIDER_CHAR), "—");
    }

    public static List<String> lines(String text) {
        List<String> l = new ArrayList<>();
        for (String s : plain(text).split("\n")) if (!s.trim().isEmpty() && !s.trim().equals("—")) l.add(s.trim());
        return l;
    }
}
