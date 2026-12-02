package app.sskey.ui;

import android.app.Activity;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.widget.FrameLayout;

import app.sskey.BuildConfig;
import app.sskey.R;
import app.sskey.core.Session;
import app.sskey.core.VaultStore;

/**
 * Общая база экранов: тема, защита от скриншотов, отступы под системные панели,
 * реакция на блокировку (экраны с данными закрываются, главный — показывает замок).
 */
public abstract class BaseActivity extends Activity implements Session.LockListener {

    protected FrameLayout root;
    /** Внешний слой: под ним фон (свечение или своё фото), сверху — root с отступами. */
    protected FrameLayout frame;
    protected android.widget.ImageView bgView;
    private boolean started;
    private int themeAt;
    private String wallShown;

    /** Нужен ли разблокированный сейф для этого экрана. */
    protected boolean needsUnlock() {
        return true;
    }

    /** Закрыть экран при блокировке (на нём были расшифрованные данные). */
    protected boolean finishOnLock() {
        return true;
    }

    /** Показывать ли на этом экране фон из настроек. */
    protected boolean useBackground() {
        return true;
    }

    @Override
    protected void onCreate(Bundle b) {
        Th.load(this);
        themeAt = SettingsActivity.themeVersion;
        setTheme(Th.dark ? R.style.Theme_SSKey : R.style.Theme_SSKey_Light);
        super.onCreate(b);
        applySecure();
        getWindow().setDecorFitsSystemWindows(false);
        frame = new FrameLayout(this);
        frame.setBackgroundColor(Th.bg);
        bgView = new android.widget.ImageView(this);
        bgView.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP);
        frame.addView(bgView, new FrameLayout.LayoutParams(Ui.MATCH, Ui.MATCH));
        root = new FrameLayout(this);
        frame.addView(root, new FrameLayout.LayoutParams(Ui.MATCH, Ui.MATCH));
        frame.setOnApplyWindowInsetsListener((v, ins) -> {
            android.graphics.Insets bars = ins.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            android.graphics.Insets ime = ins.getInsets(WindowInsets.Type.ime());
            applyInsets(bars.left, bars.top, bars.right, Math.max(bars.bottom, ime.bottom));
            return ins;
        });
        setContentView(frame);
        WindowInsetsController ic = getWindow().getInsetsController();
        if (ic != null) {
            int light = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
            ic.setSystemBarsAppearance(Th.dark ? 0 : light, light);
        }
        applyBackground();
        Session.addListener(this);
    }

    /** Запрет скриншотов — по настройке (по умолчанию включён). */
    public void applySecure() {
        boolean allow = BuildConfig.ALLOW_SCREENSHOTS || app.sskey.Prefs.allowScreenshots(this);
        if (allow) getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SECURE);
        else getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        if (Build.VERSION.SDK_INT >= 33) setRecentsScreenshotEnabled(allow);
    }

    /** Фон: чёрный, мягкое свечение цветом акцента или своё фото (размытое и притемнённое). */
    protected void applyBackground() {
        if (!useBackground()) {
            bgView.setImageDrawable(null);
            frame.setBackgroundColor(Th.bg);
            return;
        }
        String mode = Th.bgMode;
        String wall = app.sskey.Prefs.wallpaper(this);
        if ("photo".equals(mode) && wall != null && Session.unlocked()) {
            if (wall.equals(wallShown)) return;
            wallShown = wall;
            frame.setBackgroundColor(Th.bg);
            Images.load(this, wall, 1280, bmp -> {
                bgView.setImageBitmap(bmp);
                bgView.setColorFilter(new android.graphics.PorterDuffColorFilter(Th.dark ? 0x99000000 : 0x8CFFFFFF,
                        android.graphics.PorterDuff.Mode.SRC_ATOP));
                if (Build.VERSION.SDK_INT >= 31)
                    bgView.setRenderEffect(android.graphics.RenderEffect.createBlurEffect(Ui.dp(14), Ui.dp(14),
                            android.graphics.Shader.TileMode.CLAMP));
                bgView.setAlpha(0f);
                bgView.animate().alpha(1f).setDuration(300).start();
            });
            return;
        }
        wallShown = null;
        bgView.setImageDrawable(null);
        if ("black".equals(mode)) {
            frame.setBackgroundColor(Th.bg);
            return;
        }
        // свечение: цвет акцента сверху и чуть-чуть снизу
        int w = getResources().getDisplayMetrics().widthPixels;
        android.graphics.drawable.GradientDrawable top = new android.graphics.drawable.GradientDrawable();
        top.setGradientType(android.graphics.drawable.GradientDrawable.RADIAL_GRADIENT);
        top.setGradientCenter(0.15f, 0f);
        top.setGradientRadius(w * 1.1f);
        top.setColors(new int[]{Th.withAlpha(Th.accent, Th.dark ? 0x46 : 0x30), Th.withAlpha(Th.accent, 0)});
        android.graphics.drawable.GradientDrawable bottom = new android.graphics.drawable.GradientDrawable();
        bottom.setGradientType(android.graphics.drawable.GradientDrawable.RADIAL_GRADIENT);
        bottom.setGradientCenter(1f, 1f);
        bottom.setGradientRadius(w * 0.9f);
        bottom.setColors(new int[]{Th.withAlpha(Th.accent, Th.dark ? 0x24 : 0x1A), Th.withAlpha(Th.accent, 0)});
        frame.setBackground(new android.graphics.drawable.LayerDrawable(new android.graphics.drawable.Drawable[]{
                new android.graphics.drawable.ColorDrawable(Th.bg), top, bottom}));
    }

    /** По умолчанию — обычные отступы; полноэкранные экраны могут переопределить. */
    protected void applyInsets(int l, int t, int r, int b) {
        root.setPadding(l, t, r, b);
    }

    @Override
    protected void onStart() {
        super.onStart();
        started = true;
        if (needsUnlock() && !Session.unlocked()) {
            if (finishOnLock()) {
                finish();
                return;
            }
            requireUnlock();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (themeAt != SettingsActivity.themeVersion) {
            themeAt = SettingsActivity.themeVersion;
            recreate();
            return;
        }
        applySecure();
        if ("photo".equals(Th.bgMode)) applyBackground();
    }

    @Override
    protected void onStop() {
        super.onStop();
        started = false;
    }

    protected void requireUnlock() {
        // экран замка уже открыт или только что запрошен — второй не нужен
        if (LockActivity.alive > 0 || System.currentTimeMillis() - LockActivity.requestedAt < 1500) return;
        if (!VaultStore.exists(this)) {
            startActivity(new Intent(this, SetupActivity.class));
            overridePendingTransition(0, 0);
            finish();
            return;
        }
        LockActivity.requestedAt = System.currentTimeMillis();
        startActivity(new Intent(this, LockActivity.class).addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION));
    }

    @Override
    public void onVaultLocked() {
        runOnUiThread(() -> {
            Sheet.dismissAll();
            if (isFinishing() || isDestroyed()) return;
            if (finishOnLock()) {
                finish();
            } else {
                onLockedClear();
                if (started) requireUnlock();
            }
        });
    }

    /** Убрать с экрана всё расшифрованное. */
    protected void onLockedClear() {
        root.removeAllViews();
        // своё фото на фоне — тоже личное, убираем
        if (wallShown != null) {
            wallShown = null;
            bgView.setImageDrawable(null);
            applyBackground();
        }
    }

    @Override
    protected void onDestroy() {
        Session.removeListener(this);
        super.onDestroy();
    }

    // ---------- внешние экраны (камера, выбор файла, сканер) ----------

    /** Запуск чужого экрана: автоблокировка ждёт до 5 минут. */
    public void launchForResult(Intent i, int req) {
        Session.suspendAutoLock(5 * 60_000L);
        try {
            startActivityForResult(i, req);
        } catch (Exception e) {
            Session.resumeAutoLock();
            Ui.toast(this, "Нет приложения для этого действия");
        }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        Session.resumeAutoLock();
    }

    public void go(Class<? extends Activity> cls, String... extras) {
        Intent i = new Intent(this, cls);
        for (int k = 0; k + 1 < extras.length; k += 2) i.putExtra(extras[k], extras[k + 1]);
        startActivity(i);
    }

    protected void setBody(View v) {
        root.removeAllViews();
        root.addView(v, new FrameLayout.LayoutParams(Ui.MATCH, Ui.MATCH));
    }
}
