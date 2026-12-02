package app.sskey.ui;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Resources;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.InputType;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Маленький «конструктор» интерфейса: всё собирается кодом, в одном стиле. */
public final class Ui {
    private Ui() {}

    public static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
    public static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

    public static int dp(float v) {
        return Math.round(v * Resources.getSystem().getDisplayMetrics().density);
    }

    public static Typeface font(int weight) {
        return Typeface.create(Typeface.DEFAULT, weight, false);
    }

    // ---------- текст ----------

    public static TextView text(Context c, CharSequence s, float sp, int color, int weight) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        t.setTypeface(font(weight));
        t.setIncludeFontPadding(true);
        return t;
    }

    public static TextView text(Context c, CharSequence s, float sp, int color) {
        return text(c, s, sp, color, 400);
    }

    public static TextView title(Context c, CharSequence s) {
        TextView t = text(c, s, 30, Th.text, 700);
        t.setLetterSpacing(-0.02f);
        return t;
    }

    public static TextView label(Context c, String s) {
        TextView t = text(c, s.toUpperCase(), 12, Th.text2, 600);
        t.setLetterSpacing(0.06f);
        t.setPadding(dp(4), dp(18), dp(4), dp(8));
        return t;
    }

    /** Текст сам уменьшается, если не помещается (крупный шрифт в настройках телефона). */
    public static TextView fit(TextView t, int minSp) {
        t.setSingleLine(true);
        t.setAutoSizeTextTypeUniformWithConfiguration(minSp, Math.max(minSp + 1, Math.round(t.getTextSize()
                / t.getResources().getDisplayMetrics().scaledDensity)), 1, TypedValue.COMPLEX_UNIT_SP);
        return t;
    }

    public static TextView oneLine(TextView t) {
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        return t;
    }

    // ---------- контейнеры ----------

    public static LinearLayout vbox(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    public static LinearLayout hbox(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    public static LinearLayout.LayoutParams lp(int w, int h) {
        return new LinearLayout.LayoutParams(w, h);
    }

    public static LinearLayout.LayoutParams lp(int w, int h, float weight) {
        return new LinearLayout.LayoutParams(w, h, weight);
    }

    public static LinearLayout.LayoutParams lpm(int w, int h, int l, int t, int r, int b) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h);
        p.setMargins(dp(l), dp(t), dp(r), dp(b));
        return p;
    }

    public static FrameLayout.LayoutParams flp(int w, int h, int gravity) {
        return new FrameLayout.LayoutParams(w, h, gravity);
    }

    public static View space(Context c, int dpH) {
        View v = new View(c);
        v.setLayoutParams(lp(MATCH, dp(dpH)));
        return v;
    }

    public static View grow(Context c) {
        View v = new View(c);
        v.setLayoutParams(lp(0, 1, 1));
        return v;
    }

    public static View divider(Context c) {
        View v = new View(c);
        v.setBackgroundColor(Th.stroke);
        v.setLayoutParams(lp(MATCH, Math.max(1, dp(0.7f))));
        return v;
    }

    // ---------- фон ----------

    public static GradientDrawable round(int color, float radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radiusDp));
        return g;
    }

    public static GradientDrawable roundStroke(int color, float radiusDp, int strokeColor, float strokeDp) {
        GradientDrawable g = round(color, radiusDp);
        g.setStroke(Math.max(1, dp(strokeDp)), strokeColor);
        return g;
    }

    public static GradientDrawable dashed(float radiusDp, int strokeColor) {
        GradientDrawable g = round(Color.TRANSPARENT, radiusDp);
        g.setStroke(dp(1.3f), strokeColor, dp(6), dp(5));
        return g;
    }

    public static GradientDrawable circle(int color) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(color);
        return g;
    }

    /** Фон с эффектом нажатия. */
    public static void bg(View v, int color, float radiusDp) {
        Drawable content = color == 0 ? null : round(color, radiusDp);
        Drawable mask = round(Color.WHITE, radiusDp);
        int rc = Th.dark ? 0x22FFFFFF : 0x18000000;
        v.setBackground(new RippleDrawable(ColorStateList.valueOf(rc), content, mask));
    }

    public static void bgStroke(View v, int color, float radiusDp, int strokeColor) {
        Drawable content = roundStroke(color, radiusDp, strokeColor, 0.8f);
        int rc = Th.dark ? 0x22FFFFFF : 0x18000000;
        v.setBackground(new RippleDrawable(ColorStateList.valueOf(rc), content, round(Color.WHITE, radiusDp)));
    }

    public static void clip(View v, float radiusDp) {
        final float r = dp(radiusDp);
        v.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline o) {
                o.setRoundRect(0, 0, view.getWidth(), view.getHeight(), r);
            }
        });
        v.setClipToOutline(true);
    }

    // ---------- иконки и кнопки ----------

    public static ImageView icon(Context c, int res, int tint, int sizeDp) {
        ImageView i = new ImageView(c);
        i.setImageResource(res);
        i.setImageTintList(ColorStateList.valueOf(tint));
        i.setScaleType(ImageView.ScaleType.FIT_CENTER);
        i.setLayoutParams(lp(dp(sizeDp), dp(sizeDp)));
        return i;
    }

    /** Круглая кнопка-иконка 44dp. */
    public static FrameLayout iconBtn(Context c, int res, int tint, Runnable r) {
        FrameLayout f = new FrameLayout(c);
        ImageView i = icon(c, res, tint, 24);
        f.addView(i, flp(dp(24), dp(24), Gravity.CENTER));
        int rc = Th.dark ? 0x26FFFFFF : 0x1A000000;
        f.setBackground(new RippleDrawable(ColorStateList.valueOf(rc), null, circle(Color.WHITE)));
        f.setLayoutParams(lp(dp(44), dp(44)));
        f.setClickable(true);
        if (r != null) f.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
            r.run();
        });
        return f;
    }

    public static final int PRIMARY = 0, SECONDARY = 1, GHOST = 2, DANGER = 3;

    public static TextView button(Context c, String label, int style, Runnable r) {
        TextView b = text(c, label, 16, Th.text, 600);
        b.setGravity(Gravity.CENTER);
        b.setPadding(dp(20), 0, dp(20), 0);
        b.setMinHeight(dp(52));
        switch (style) {
            case PRIMARY:
                b.setTextColor(Th.onAccent);
                bg(b, Th.accent, 16);
                break;
            case SECONDARY:
                bg(b, Th.surface2, 16);
                break;
            case DANGER:
                b.setTextColor(Th.danger);
                bg(b, Th.surface2, 16);
                break;
            default:
                b.setTextColor(Th.accent);
                bg(b, 0, 16);
                b.setMinHeight(dp(44));
        }
        b.setClickable(true);
        press(b);
        if (r != null) b.setOnClickListener(v -> r.run());
        b.setLayoutParams(lp(MATCH, WRAP));
        return b;
    }

    public static TextView chip(Context c, String label, boolean selected, Runnable r) {
        TextView t = text(c, label, 14, selected ? Th.onAccent : Th.text, 500);
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        t.setMaxWidth(c.getResources().getDisplayMetrics().widthPixels - dp(72));
        t.setPadding(dp(14), dp(8), dp(14), dp(8));
        bg(t, selected ? Th.accent : Th.surface2, 100);
        t.setClickable(true);
        if (r != null) t.setOnClickListener(v -> r.run());
        LinearLayout.LayoutParams p = lp(WRAP, WRAP);
        p.setMargins(0, 0, dp(8), dp(8));
        t.setLayoutParams(p);
        return t;
    }

    /** Лёгкое «вжатие» при касании. */
    public static void press(View v) {
        v.setOnTouchListener((view, e) -> {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    view.animate().scaleX(0.97f).scaleY(0.97f).setDuration(90).start();
                    break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    view.animate().scaleX(1f).scaleY(1f).setDuration(220)
                            .setInterpolator(new OvershootInterpolator(2f)).start();
                    break;
            }
            return false;
        });
    }

    // ---------- ввод ----------

    public static EditText input(Context c, String hint, String value) {
        EditText e = new EditText(c);
        e.setHint(hint);
        if (value != null) e.setText(value);
        e.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        e.setTextColor(Th.text);
        e.setHintTextColor(Th.text3);
        e.setTypeface(font(400));
        e.setBackground(round(Th.surface2, 14));
        e.setPadding(dp(16), dp(14), dp(16), dp(14));
        e.setSingleLine(true);
        e.setTextCursorDrawable(cursor());
        e.setHighlightColor(Th.accentSoft);
        noLearning(e);
        e.setLayoutParams(lpm(MATCH, WRAP, 0, 0, 0, 10));
        return e;
    }

    /** Просим клавиатуру не учиться на тексте из SSKey (не подсказывать его потом в других приложениях). */
    public static void noLearning(EditText e) {
        e.setImeOptions(e.getImeOptions() | android.view.inputmethod.EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
        e.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
    }

    public static GradientDrawable cursor() {
        GradientDrawable g = new GradientDrawable();
        g.setColor(Th.accent);
        g.setSize(dp(2), dp(20));
        return g;
    }

    /** Текст поля как char[] (чтобы не создавать неизменяемую String с паролем в памяти). */
    public static char[] chars(EditText e) {
        int n = e.length();
        char[] c = new char[n];
        if (n > 0) e.getText().getChars(0, n, c, 0);
        return c;
    }

    /** Совпадают ли два поля — посимвольно, без .toString() (пароль не оседает в куче строкой). */
    public static boolean sameText(EditText a, EditText b) {
        CharSequence x = a.getText(), y = b.getText();
        if (x.length() != y.length()) return false;
        int r = 0;
        for (int i = 0; i < x.length(); i++) r |= x.charAt(i) ^ y.charAt(i);
        return r == 0;
    }

    public static EditText secretInput(Context c, String hint) {
        EditText e = input(c, hint, null);
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        e.setTypeface(font(400));
        noLearning(e);
        return e;
    }

    public static void showKeyboard(View v) {
        v.requestFocus();
        v.postDelayed(() -> {
            InputMethodManager im = (InputMethodManager) v.getContext().getSystemService(Context.INPUT_METHOD_SERVICE);
            if (im != null) im.showSoftInput(v, InputMethodManager.SHOW_IMPLICIT);
        }, 120);
    }

    public static void hideKeyboard(View v) {
        InputMethodManager im = (InputMethodManager) v.getContext().getSystemService(Context.INPUT_METHOD_SERVICE);
        if (im != null) im.hideSoftInputFromWindow(v.getWindowToken(), 0);
    }

    // ---------- строки и строчки ----------

    /** Строка списка: иконка, заголовок, подпись, справа — что угодно. */
    public static LinearLayout row(Context c, int iconRes, String title, String sub, View right, Runnable r) {
        LinearLayout row = hbox(c);
        row.setPadding(dp(14), dp(12), dp(14), dp(12));
        row.setMinimumHeight(dp(60));
        if (iconRes != 0) {
            FrameLayout ib = new FrameLayout(c);
            ib.setBackground(round(Th.surface3, 11));
            ib.addView(icon(c, iconRes, Th.text, 20), flp(dp(20), dp(20), Gravity.CENTER));
            LinearLayout.LayoutParams p = lp(dp(36), dp(36));
            p.rightMargin = dp(14);
            row.addView(ib, p);
        }
        LinearLayout tx = vbox(c);
        TextView t = oneLine(text(c, title, 16, Th.text, 500));
        tx.addView(t);
        if (sub != null && !sub.isEmpty()) {
            TextView s = oneLine(text(c, sub, 13, Th.text2));
            s.setPadding(0, dp(2), 0, 0);
            tx.addView(s);
        }
        row.addView(tx, lp(0, WRAP, 1));
        if (right != null) row.addView(right);
        if (r != null) {
            bg(row, 0, 14);
            row.setClickable(true);
            row.setOnClickListener(v -> r.run());
        }
        return row;
    }

    /** Группа строк в скруглённой «карточке» с разделителями. */
    public static LinearLayout group(Context c, View... rows) {
        LinearLayout g = vbox(c);
        g.setBackground(round(Th.surface, 18));
        for (int i = 0; i < rows.length; i++) {
            if (i > 0) {
                View d = divider(c);
                LinearLayout.LayoutParams p = (LinearLayout.LayoutParams) d.getLayoutParams();
                p.leftMargin = dp(64);
                g.addView(d);
            }
            g.addView(rows[i]);
        }
        clip(g, 18);
        return g;
    }

    public static ImageView chevron(Context c) {
        ImageView i = icon(c, app.sskey.R.drawable.ic_chevron, Th.text3, 18);
        return i;
    }

    // ---------- верхняя панель ----------

    public static LinearLayout topBar(Activity a, int leftIcon, Runnable left, String title, View... right) {
        LinearLayout bar = hbox(a);
        bar.setPadding(dp(6), dp(6), dp(6), dp(6));
        if (leftIcon != 0) bar.addView(iconBtn(a, leftIcon, Th.text, left));
        else bar.addView(space(a, 0), lp(dp(44), dp(44)));
        TextView t = oneLine(text(a, title == null ? "" : title, 17, Th.text, 600));
        t.setGravity(Gravity.CENTER);
        bar.addView(t, lp(0, WRAP, 1));
        if (right.length == 0) bar.addView(space(a, 0), lp(dp(44), dp(44)));
        for (View v : right) bar.addView(v);
        return bar;
    }

    // ---------- сообщения ----------

    public static void toast(Activity a, String msg) {
        if (a == null || a.isFinishing()) return;
        ViewGroup root = a.findViewById(android.R.id.content);
        if (root == null) return;
        TextView t = text(a, msg, 14, Th.dark ? 0xFF000000 : 0xFFFFFFFF, 500);
        t.setBackground(round(Th.dark ? 0xF2FFFFFF : 0xF2111111, 100));
        t.setPadding(dp(18), dp(12), dp(18), dp(12));
        t.setGravity(Gravity.CENTER);
        t.setElevation(dp(6));
        FrameLayout.LayoutParams p = flp(WRAP, WRAP, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        p.bottomMargin = dp(48) + bottomInset(a);
        p.leftMargin = p.rightMargin = dp(24);
        root.addView(t, p);
        t.setAlpha(0f);
        t.setTranslationY(dp(16));
        t.animate().alpha(1f).translationY(0).setDuration(200).setInterpolator(new DecelerateInterpolator()).start();
        t.postDelayed(() -> t.animate().alpha(0f).translationY(dp(10)).setDuration(200)
                .withEndAction(() -> root.removeView(t)).start(), 2000);
    }

    static int bottomInset(Activity a) {
        View d = a.getWindow().getDecorView();
        android.view.WindowInsets wi = d.getRootWindowInsets();
        if (wi == null) return 0;
        return wi.getInsets(android.view.WindowInsets.Type.systemBars()).bottom;
    }

    public static void shake(View v) {
        ValueAnimator a = ValueAnimator.ofFloat(0, 1);
        a.setDuration(380);
        a.addUpdateListener(an -> {
            float f = (float) an.getAnimatedValue();
            v.setTranslationX((float) (Math.sin(f * Math.PI * 6) * dp(10) * (1 - f)));
        });
        a.start();
    }

    public static void fadeIn(View v, long delay) {
        v.setAlpha(0f);
        v.setTranslationY(dp(10));
        v.animate().alpha(1f).translationY(0).setStartDelay(delay).setDuration(260)
                .setInterpolator(new DecelerateInterpolator(1.6f)).start();
    }

    public static ColorDrawable transparent() {
        return new ColorDrawable(Color.TRANSPARENT);
    }

    public static boolean isLight(int color) {
        double r = Color.red(color) / 255.0, g = Color.green(color) / 255.0, b = Color.blue(color) / 255.0;
        return 0.299 * r + 0.587 * g + 0.114 * b > 0.62;
    }

    public static String size(long bytes) {
        if (bytes < 1024) return bytes + " Б";
        if (bytes < 1024 * 1024) return String.format(java.util.Locale.ROOT, "%.0f КБ", bytes / 1024.0);
        return String.format(java.util.Locale.ROOT, "%.1f МБ", bytes / 1048576.0);
    }

    private static final java.util.Locale RU = new java.util.Locale("ru");

    public static String date(long t, boolean withTime) {
        return new java.text.SimpleDateFormat(withTime ? "d MMMM yyyy, HH:mm" : "d MMMM yyyy", RU).format(new java.util.Date(t));
    }

    public static String plural(int n, String one, String few, String many) {
        int m10 = n % 10, m100 = n % 100;
        if (m10 == 1 && m100 != 11) return n + " " + one;
        if (m10 >= 2 && m10 <= 4 && (m100 < 12 || m100 > 14)) return n + " " + few;
        return n + " " + many;
    }
}
