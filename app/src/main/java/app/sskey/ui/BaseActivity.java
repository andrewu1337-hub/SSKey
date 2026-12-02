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
    private boolean started;
    private int themeAt;

    /** Нужен ли разблокированный сейф для этого экрана. */
    protected boolean needsUnlock() {
        return true;
    }

    /** Закрыть экран при блокировке (на нём были расшифрованные данные). */
    protected boolean finishOnLock() {
        return true;
    }

    @Override
    protected void onCreate(Bundle b) {
        Th.load(this);
        themeAt = SettingsActivity.themeVersion;
        setTheme(Th.dark ? R.style.Theme_SSKey : R.style.Theme_SSKey_Light);
        super.onCreate(b);
        if (!BuildConfig.ALLOW_SCREENSHOTS) {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
            if (Build.VERSION.SDK_INT >= 33) setRecentsScreenshotEnabled(false);
        }
        getWindow().setDecorFitsSystemWindows(false);
        root = new FrameLayout(this);
        root.setBackgroundColor(Th.bg);
        root.setOnApplyWindowInsetsListener((v, ins) -> {
            android.graphics.Insets bars = ins.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            android.graphics.Insets ime = ins.getInsets(WindowInsets.Type.ime());
            applyInsets(bars.left, bars.top, bars.right, Math.max(bars.bottom, ime.bottom));
            return ins;
        });
        setContentView(root);
        WindowInsetsController ic = getWindow().getInsetsController();
        if (ic != null) {
            int light = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
            ic.setSystemBarsAppearance(Th.dark ? 0 : light, light);
        }
        Session.addListener(this);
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
        }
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
