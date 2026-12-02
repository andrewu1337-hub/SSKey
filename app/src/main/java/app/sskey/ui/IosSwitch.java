package app.sskey.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

/** Переключатель в стиле iPhone. */
public class IosSwitch extends View {
    public interface OnChange {
        void changed(boolean on);
    }

    private boolean on;
    private float pos;
    private OnChange listener;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();

    public IosSwitch(Context c, boolean initial, OnChange l) {
        super(c);
        on = initial;
        pos = on ? 1 : 0;
        listener = l;
        setLayoutParams(Ui.lp(Ui.dp(51), Ui.dp(31)));
        setOnClickListener(v -> toggle(true));
    }

    public boolean isOn() {
        return on;
    }

    public void set(boolean v, boolean animate) {
        if (on == v) return;
        on = v;
        if (!animate) {
            pos = on ? 1 : 0;
            invalidate();
            return;
        }
        ValueAnimator a = ValueAnimator.ofFloat(pos, on ? 1 : 0);
        a.setDuration(220);
        a.setInterpolator(new DecelerateInterpolator());
        a.addUpdateListener(an -> {
            pos = (float) an.getAnimatedValue();
            invalidate();
        });
        a.start();
    }

    void toggle(boolean user) {
        set(!on, true);
        performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
        if (user && listener != null) listener.changed(on);
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        r.set(0, 0, w, h);
        p.setColor(blend(Th.surface3, Th.ok, pos));
        c.drawRoundRect(r, h / 2, h / 2, p);
        float pad = Ui.dp(2);
        float d = h - pad * 2;
        float x = pad + (w - pad * 2 - d) * pos;
        p.setColor(0xFFFFFFFF);
        p.setShadowLayer(Ui.dp(2), 0, Ui.dp(1), 0x33000000);
        c.drawCircle(x + d / 2, h / 2, d / 2, p);
        p.clearShadowLayer();
    }

    static int blend(int a, int b, float t) {
        int ar = (a >> 16) & 255, ag = (a >> 8) & 255, ab = a & 255;
        int br = (b >> 16) & 255, bg = (b >> 8) & 255, bb = b & 255;
        return 0xFF000000 | ((int) (ar + (br - ar) * t) << 16) | ((int) (ag + (bg - ag) * t) << 8) | (int) (ab + (bb - ab) * t);
    }
}
