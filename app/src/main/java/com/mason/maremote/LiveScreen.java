package com.mason.maremote;

import android.graphics.Bitmap;
import android.os.SystemClock;

import androidx.annotation.NonNull;
import androidx.car.app.CarContext;
import androidx.car.app.Screen;
import androidx.car.app.model.CarIcon;
import androidx.core.graphics.drawable.IconCompat;
import androidx.lifecycle.DefaultLifecycleObserver;
import androidx.lifecycle.LifecycleOwner;

/** A screen that redraws when the speakers change, but no more than once a second. */
abstract class LiveScreen extends Screen implements MaSession.Observer {
    final MaSession session;
    private String lastKey = "";
    private long lastDraw;
    private boolean pending;
    private final android.os.Handler main = new android.os.Handler(android.os.Looper.getMainLooper());

    LiveScreen(@NonNull CarContext car, MaSession session) {
        super(car);
        this.session = session;
        getLifecycle().addObserver(new DefaultLifecycleObserver() {
            @Override public void onStart(@NonNull LifecycleOwner o) { session.addObserver(LiveScreen.this); }
            @Override public void onStop(@NonNull LifecycleOwner o) { session.removeObserver(LiveScreen.this); }
        });
    }

    /** Text that changes whenever the screen would look different. */
    abstract String key();

    @Override
    public void onUpdate() {
        String k = key();
        long now = SystemClock.elapsedRealtime();
        if (k.equals(lastKey) || pending) return;
        long wait = 1000 - (now - lastDraw);
        if (wait <= 0) { invalidate(); return; }
        pending = true;
        main.postDelayed(() -> { pending = false; invalidate(); }, wait);
    }

    /** Call from onGetTemplate. */
    void drawn() {
        lastKey = key();
        lastDraw = SystemClock.elapsedRealtime();
    }

    CarIcon icon(int res) {
        return new CarIcon.Builder(IconCompat.createWithResource(getCarContext(), res)).build();
    }

    CarIcon bitmap(Bitmap b) {
        return new CarIcon.Builder(IconCompat.createWithBitmap(b)).build();
    }
}
