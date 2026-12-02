package app.sskey.ui;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import app.sskey.R;
import app.sskey.core.Session;
import app.sskey.core.Vault;

/**
 * Документ на весь экран (как в «Дії»): касание — переворот на обратную сторону,
 * кнопка снизу — повернуть горизонтально, щипок — увеличить. Яркость экрана — на максимум.
 */
public class DocViewerActivity extends BaseActivity {

    public static void open(Activity a, Vault.Item it, Vault.Block d) {
        Intent i = new Intent(a, DocViewerActivity.class)
                .putExtra("front", d.blob).putExtra("back", d.blob2)
                .putExtra("title", it.title).putExtra("item", it.id).putExtra("doc", true);
        a.startActivity(i);
        a.overridePendingTransition(R.anim.zoom_in, R.anim.fade_out);
    }

    public static void openPhoto(Activity a, String blob, String title) {
        Intent i = new Intent(a, DocViewerActivity.class).putExtra("front", blob).putExtra("title", title);
        a.startActivity(i);
        a.overridePendingTransition(R.anim.zoom_in, R.anim.fade_out);
    }

    private FrameLayout stage, card;
    private ImageView iv;
    private Bitmap front, back;
    private boolean showingBack, rotated, isDoc;
    private float zoom = 1f, panX, panY;
    private LinearLayout topBar, bottomBar;
    private boolean barsVisible = true;

    @Override
    protected boolean useBackground() {
        return false;
    }

    @Override
    protected void applyInsets(int l, int t, int r, int b) {
        root.setPadding(0, 0, 0, 0);
        if (topBar != null) topBar.setPadding(Ui.dp(8) + l, Ui.dp(6) + t, Ui.dp(8) + r, Ui.dp(6));
        if (bottomBar != null) bottomBar.setPadding(Ui.dp(16) + l, Ui.dp(12), Ui.dp(16) + r, Ui.dp(18) + b);
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        frame.setBackgroundColor(0xFF000000);
        isDoc = getIntent().getBooleanExtra("doc", false);
        if (isDoc) {
            WindowManager.LayoutParams lp = getWindow().getAttributes();
            lp.screenBrightness = 1f;
            getWindow().setAttributes(lp);
        }
        WindowInsetsController ic = getWindow().getInsetsController();
        if (ic != null) {
            ic.setSystemBarsAppearance(0, WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS);
            ic.hide(WindowInsets.Type.statusBars());
            ic.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
        }
        build();
        load();
    }

    private void build() {
        FrameLayout all = new FrameLayout(this);
        stage = new FrameLayout(this);
        all.addView(stage, Ui.flp(Ui.MATCH, Ui.MATCH, Gravity.CENTER));

        card = new FrameLayout(this);
        card.setBackground(Ui.round(0xFF1A1A1A, isDoc ? 18 : 6));
        Ui.clip(card, isDoc ? 18 : 6);
        card.setCameraDistance(getResources().getDisplayMetrics().density * 9000);
        iv = new ImageView(this);
        iv.setScaleType(ImageView.ScaleType.FIT_XY);
        card.addView(iv, Ui.flp(Ui.MATCH, Ui.MATCH, Gravity.CENTER));
        ProgressBar pb = new ProgressBar(this);
        pb.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(0xFFFFFFFF));
        card.addView(pb, Ui.flp(Ui.dp(36), Ui.dp(36), Gravity.CENTER));
        card.setTag(pb);
        stage.addView(card, Ui.flp(Ui.dp(300), Ui.dp(190), Gravity.CENTER));

        // верх: закрыть, название, правка
        topBar = Ui.hbox(this);
        topBar.setBackground(new android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM, new int[]{0xCC000000, 0x00000000}));
        topBar.addView(Ui.iconBtn(this, R.drawable.ic_close, 0xFFFFFFFF, this::close));
        TextView t = Ui.oneLine(Ui.text(this, getIntent().getStringExtra("title"), 16, 0xFFFFFFFF, 600));
        t.setGravity(Gravity.CENTER);
        topBar.addView(t, Ui.lp(0, Ui.WRAP, 1));
        String itemId = getIntent().getStringExtra("item");
        if (itemId != null) {
            topBar.addView(Ui.iconBtn(this, R.drawable.ic_more, 0xFFFFFFFF, () -> {
                Vault.Item it = Session.vault() == null ? null : Session.vault().item(itemId);
                if (it == null) return;
                Sheet.menu(this, it.title,
                        new Sheet.Opt(R.drawable.ic_edit, "Изменить", () -> {
                            ItemActivity.open(this, it);
                            finish();
                        }),
                        new Sheet.Opt(R.drawable.ic_trash, "Удалить документ", true, () -> Sheet.confirm(this,
                                "Удалить «" + it.title + "»?", "Фото и все данные документа будут удалены. Это нельзя отменить.",
                                "Удалить", true, () -> {
                                    Session.vault().items.remove(it);
                                    Session.save(this);
                                    Session.collectGarbage(this);
                                    close();
                                })));
            }));
        } else topBar.addView(Ui.space(this, 0), Ui.lp(Ui.dp(44), Ui.dp(44)));
        all.addView(topBar, Ui.flp(Ui.MATCH, Ui.WRAP, Gravity.TOP));

        // низ: повернуть горизонтально, перевернуть
        bottomBar = Ui.hbox(this);
        bottomBar.setGravity(Gravity.CENTER);
        bottomBar.setBackground(new android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.BOTTOM_TOP, new int[]{0xCC000000, 0x00000000}));
        bottomBar.addView(pill(R.drawable.ic_rotate, "Повернуть", this::rotate));
        if (getIntent().getStringExtra("back") != null) {
            bottomBar.addView(Ui.space(this, 0), Ui.lp(Ui.dp(12), 1));
            bottomBar.addView(pill(R.drawable.ic_flip, "Обратная сторона", this::flip));
        }
        all.addView(bottomBar, Ui.flp(Ui.MATCH, Ui.WRAP, Gravity.BOTTOM));
        setBody(all);
        root.requestApplyInsets();

        GestureDetector gd = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onSingleTapConfirmed(MotionEvent e) {
                if (back != null && zoom == 1f) flip();
                else toggleBars();
                return true;
            }

            @Override
            public boolean onDoubleTap(MotionEvent e) {
                setZoom(zoom > 1.01f ? 1f : 2.2f, true);
                return true;
            }

            @Override
            public boolean onScroll(MotionEvent e1, MotionEvent e2, float dx, float dy) {
                if (zoom <= 1f) return false;
                panX -= dx;
                panY -= dy;
                clampPan();
                card.setTranslationX(panX);
                card.setTranslationY(panY);
                return true;
            }
        });
        ScaleGestureDetector sg = new ScaleGestureDetector(this, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override
            public boolean onScale(ScaleGestureDetector d) {
                setZoom(Math.max(1f, Math.min(5f, zoom * d.getScaleFactor())), false);
                return true;
            }
        });
        stage.setOnTouchListener((v, e) -> {
            sg.onTouchEvent(e);
            if (!sg.isInProgress()) gd.onTouchEvent(e);
            return true;
        });
        stage.addOnLayoutChangeListener((v, l, tt, r, bb, ol, ot, orr, ob) -> {
            if (r - l != orr - ol || bb - tt != ob - ot) layoutCard(false);
        });
    }

    private View pill(int icon, String label, Runnable r) {
        LinearLayout p = Ui.hbox(this);
        p.setPadding(Ui.dp(16), Ui.dp(12), Ui.dp(18), Ui.dp(12));
        Ui.bg(p, 0x33FFFFFF, 100);
        p.addView(Ui.icon(this, icon, 0xFFFFFFFF, 20));
        TextView t = Ui.oneLine(Ui.text(this, label, 15, 0xFFFFFFFF, 600));
        t.setPadding(Ui.dp(8), 0, 0, 0);
        p.addView(t);
        p.setClickable(true);
        p.setOnClickListener(v -> r.run());
        return p;
    }

    private void load() {
        String f = getIntent().getStringExtra("front"), bk = getIntent().getStringExtra("back");
        Session.WORK.execute(() -> {
            Bitmap a = null, b2 = null;
            try {
                a = Images.loadSync(this, f, 2560);
                if (bk != null) b2 = Images.loadSync(this, bk, 2560);
            } catch (Exception ignored) {
            }
            final Bitmap fa = a, fb = b2;
            runOnUiThread(() -> {
                if (fa == null) {
                    Ui.toast(this, "Не удалось открыть");
                    return;
                }
                front = fa;
                back = fb;
                View pb = (View) card.getTag();
                if (pb != null) card.removeView(pb);
                iv.setImageBitmap(front);
                layoutCard(false);
                card.setAlpha(0f);
                card.setScaleX(0.92f);
                card.setScaleY(0.92f);
                card.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(260).setInterpolator(new DecelerateInterpolator(2f)).start();
            });
        });
    }

    /** Размер карточки по пропорциям картинки, чтобы влезла в экран (с учётом поворота). */
    private void layoutCard(boolean animate) {
        Bitmap bm = showingBack && back != null ? back : front;
        if (bm == null || stage.getWidth() == 0) return;
        float sw = stage.getWidth() - Ui.dp(rotated ? 24 : 32), sh = stage.getHeight() - Ui.dp(rotated ? 24 : 200);
        float bw = bm.getWidth(), bh = bm.getHeight();
        float availW = rotated ? sh : sw, availH = rotated ? sw : sh;
        float k = Math.min(availW / bw, availH / bh);
        int w = Math.round(bw * k), h = Math.round(bh * k);
        FrameLayout.LayoutParams p = (FrameLayout.LayoutParams) card.getLayoutParams();
        p.width = w;
        p.height = h;
        card.setLayoutParams(p);
        if (animate) card.animate().rotation(rotated ? 90 : 0).setDuration(320).setInterpolator(new DecelerateInterpolator(2f)).start();
        else card.setRotation(rotated ? 90 : 0);
    }

    private void flip() {
        if (back == null) return;
        setZoom(1f, false);
        card.animate().rotationY(90).setDuration(150).setInterpolator(new android.view.animation.AccelerateInterpolator()).withEndAction(() -> {
            showingBack = !showingBack;
            iv.setImageBitmap(showingBack ? back : front);
            layoutCard(false);
            card.setRotationY(-90);
            card.animate().rotationY(0).setDuration(170).setInterpolator(new DecelerateInterpolator()).start();
        }).start();
    }

    private void rotate() {
        setZoom(1f, false);
        rotated = !rotated;
        // плавно: сначала размер под новую ориентацию, потом поворот
        Bitmap bm = showingBack && back != null ? back : front;
        if (bm == null) return;
        int oldW = card.getWidth();
        layoutCard(false);
        card.setRotation(rotated ? 0 : 90);
        card.post(() -> {
            float k = oldW == 0 ? 1 : oldW / (float) Math.max(1, card.getLayoutParams().width);
            card.setScaleX(k);
            card.setScaleY(k);
            card.animate().rotation(rotated ? 90 : 0).scaleX(1f).scaleY(1f).setDuration(340)
                    .setInterpolator(new DecelerateInterpolator(2f)).start();
        });
    }

    private void setZoom(float z, boolean animate) {
        zoom = z;
        if (z <= 1f) {
            panX = panY = 0;
        }
        clampPan();
        if (animate) card.animate().scaleX(z).scaleY(z).translationX(panX).translationY(panY).setDuration(220).start();
        else {
            card.setScaleX(z);
            card.setScaleY(z);
            card.setTranslationX(panX);
            card.setTranslationY(panY);
        }
    }

    private void clampPan() {
        float mx = Math.max(0, (card.getWidth() * zoom - stage.getWidth()) / 2f + Ui.dp(40));
        float my = Math.max(0, (card.getHeight() * zoom - stage.getHeight()) / 2f + Ui.dp(40));
        if (rotated) {
            float t = mx;
            mx = my;
            my = t;
        }
        panX = Math.max(-mx, Math.min(mx, panX));
        panY = Math.max(-my, Math.min(my, panY));
    }

    private void toggleBars() {
        barsVisible = !barsVisible;
        float a = barsVisible ? 1f : 0f;
        topBar.animate().alpha(a).setDuration(180).start();
        bottomBar.animate().alpha(a).setDuration(180).start();
        topBar.setClickable(barsVisible);
        bottomBar.setVisibility(View.VISIBLE);
        if (!barsVisible) bottomBar.postDelayed(() -> {
            if (!barsVisible) bottomBar.setVisibility(View.INVISIBLE);
        }, 200);
        if (barsVisible) {
            for (int i = 0; i < bottomBar.getChildCount(); i++) bottomBar.getChildAt(i).setEnabled(true);
        }
    }

    private void close() {
        finish();
        overridePendingTransition(R.anim.fade_in, R.anim.zoom_out);
    }

    @Override
    public void onBackPressed() {
        if (rotated) {
            rotate();
            return;
        }
        close();
    }
}
