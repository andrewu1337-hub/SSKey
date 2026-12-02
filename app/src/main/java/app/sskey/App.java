package app.sskey;

import android.app.Activity;
import android.app.Application;
import android.os.Bundle;

import app.sskey.core.Session;
import app.sskey.sys.TempFiles;

/** Следит, когда приложение уходит в фон, и блокирует его по таймеру. */
public class App extends Application implements Application.ActivityLifecycleCallbacks {

    private int started;
    private long backgroundSince;
    private final Runnable lockTask = () -> Session.lock(this);

    @Override
    public void onCreate() {
        super.onCreate();
        TempFiles.clean(this);
        android.app.KeyguardManager km = getSystemService(android.app.KeyguardManager.class);
        app.sskey.core.Keys.deviceSecure = km != null && km.isDeviceSecure();
        registerActivityLifecycleCallbacks(this);
    }

    private long timeout() {
        long t = Prefs.autoLock(this);
        if (Session.autoLockSuspended()) t = Math.max(t, Session.suspendLeft());
        return t;
    }

    @Override
    public void onActivityStarted(Activity a) {
        if (started++ == 0) {
            Session.MAIN.removeCallbacks(lockTask);
            if (backgroundSince > 0 && Session.unlocked()
                    && System.currentTimeMillis() - backgroundSince >= timeout()) {
                Session.lock(this);
            }
            backgroundSince = 0;
        }
    }

    @Override
    public void onActivityStopped(Activity a) {
        if (--started <= 0) {
            started = 0;
            backgroundSince = System.currentTimeMillis();
            if (Session.unlocked()) {
                Session.MAIN.removeCallbacks(lockTask);
                long t = timeout();
                if (t <= 0 && !a.isChangingConfigurations()) Session.lock(this);
                else Session.MAIN.postDelayed(lockTask, Math.max(t, 1000));
            }
        }
    }

    @Override public void onActivityCreated(Activity a, Bundle b) {}
    @Override public void onActivityResumed(Activity a) {}
    @Override public void onActivityPaused(Activity a) {}
    @Override public void onActivitySaveInstanceState(Activity a, Bundle b) {}
    @Override public void onActivityDestroyed(Activity a) {}

    @Override
    public void onTrimMemory(int level) {
        super.onTrimMemory(level);
        // приложение ушло в фон — освобождаем расшифрованные картинки из памяти полностью
        if (level >= TRIM_MEMORY_UI_HIDDEN) app.sskey.ui.Images.clearCache();
        else if (level >= TRIM_MEMORY_RUNNING_LOW) app.sskey.ui.Images.trim();
    }
}
