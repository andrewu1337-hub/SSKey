package app.sskey.ui;

import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Arrays;

import app.sskey.R;

/** Клавиатура для PIN: точки сверху, круглые кнопки, отпечаток слева от нуля, стереть справа. */
public class PinPad extends LinearLayout {

    public interface Listener {
        void complete(char[] pin);
    }

    private int len;
    private char[] buf;
    private int n;
    private final LinearLayout dots;
    private final Listener listener;
    private View bioKey;
    private boolean busy;
    private ObjectAnimator pulse;

    public PinPad(Context c, int len, Runnable onBio, Listener l) {
        super(c);
        setOrientation(VERTICAL);
        setGravity(Gravity.CENTER_HORIZONTAL);
        setFilterTouchesWhenObscured(true);
        this.listener = l;
        dots = Ui.hbox(c);
        dots.setGravity(Gravity.CENTER);
        addView(dots, Ui.lpm(Ui.MATCH, Ui.dp(28), 0, 0, 0, 34));
        setLength(len);

        String[] keys = {"1", "2", "3", "4", "5", "6", "7", "8", "9", "bio", "0", "del"};
        LinearLayout row = null;
        for (int i = 0; i < keys.length; i++) {
            if (i % 3 == 0) {
                row = Ui.hbox(c);
                row.setGravity(Gravity.CENTER);
                addView(row, Ui.lpm(Ui.WRAP, Ui.WRAP, 0, 0, 0, 14));
            }
            String k = keys[i];
            View key;
            if (k.equals("bio")) {
                key = Ui.iconBtn(c, R.drawable.ic_fingerprint, Th.accent, onBio);
                bioKey = key;
                if (onBio == null) key.setVisibility(INVISIBLE);
            } else if (k.equals("del")) {
                key = Ui.iconBtn(c, R.drawable.ic_backspace, Th.text, this::backspace);
            } else {
                key = digit(c, k);
            }
            LinearLayout.LayoutParams p = Ui.lp(Ui.dp(78), Ui.dp(78));
            p.setMargins(Ui.dp(12), 0, Ui.dp(12), 0);
            row.addView(key, p);
        }
    }

    public void setLength(int l) {
        len = l;
        buf = new char[l];
        n = 0;
        dots.removeAllViews();
        for (int i = 0; i < l; i++) {
            View d = new View(getContext());
            LinearLayout.LayoutParams p = Ui.lp(Ui.dp(14), Ui.dp(14));
            p.setMargins(Ui.dp(9), 0, Ui.dp(9), 0);
            dots.addView(d, p);
        }
        paint();
    }

    public void showBio(boolean show) {
        if (bioKey != null) bioKey.setVisibility(show ? VISIBLE : INVISIBLE);
    }

    private View digit(Context c, String d) {
        FrameLayout f = new FrameLayout(c);
        TextView t = Ui.text(c, d, 30, Th.text, 400);
        t.setGravity(Gravity.CENTER);
        t.setIncludeFontPadding(false);
        t.setAutoSizeTextTypeUniformWithConfiguration(16, 30, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
        f.addView(t, Ui.flp(Ui.MATCH, Ui.MATCH, Gravity.CENTER));
        Ui.bg(f, Th.surface2, 39);
        f.setClickable(true);
        f.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
            press(d.charAt(0));
        });
        return f;
    }

    private void press(char ch) {
        if (busy || n >= len) return;
        buf[n++] = ch;
        paint();
        View dot = dots.getChildAt(n - 1);
        dot.setScaleX(1.35f);
        dot.setScaleY(1.35f);
        dot.animate().scaleX(1f).scaleY(1f).setDuration(160).start();
        if (n == len) {
            final char[] out = Arrays.copyOf(buf, len);
            Arrays.fill(buf, '\0');
            postDelayed(() -> listener.complete(out), 90);
        }
    }

    private void backspace() {
        if (busy || n == 0) return;
        buf[--n] = '\0';
        paint();
    }

    private void paint() {
        for (int i = 0; i < dots.getChildCount(); i++) {
            GradientDrawable g = Ui.circle(i < n ? Th.text : 0);
            if (i >= n) g.setStroke(Ui.dp(1.5f), Th.text3);
            dots.getChildAt(i).setBackground(g);
        }
    }

    public void clear() {
        Arrays.fill(buf, '\0');
        n = 0;
        paint();
    }

    public void error() {
        setBusy(false);
        Ui.shake(dots);
        performHapticFeedback(HapticFeedbackConstants.REJECT);
        postDelayed(this::clear, 300);
    }

    public void setBusy(boolean b) {
        busy = b;
        if (b) {
            n = len;
            paint();
            pulse = ObjectAnimator.ofFloat(dots, "alpha", 1f, 0.35f);
            pulse.setDuration(450);
            pulse.setRepeatMode(ValueAnimator.REVERSE);
            pulse.setRepeatCount(ValueAnimator.INFINITE);
            pulse.start();
        } else {
            if (pulse != null) pulse.cancel();
            dots.setAlpha(1f);
        }
    }
}
