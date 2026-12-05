package com.aastream;

import android.content.Context;
import android.graphics.Rect;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.view.MotionEvent;
import android.view.Surface;
import android.view.View;

import androidx.car.app.AppManager;
import androidx.car.app.CarContext;
import androidx.car.app.Screen;
import androidx.car.app.SurfaceCallback;
import androidx.car.app.SurfaceContainer;
import androidx.car.app.model.Action;
import androidx.car.app.model.ActionStrip;
import androidx.car.app.model.Template;
import androidx.car.app.navigation.model.NavigationTemplate;

import org.jetbrains.annotations.NotNull;

public class CarAppScreen extends Screen implements SurfaceCallback {

    private static final String TAG = "CarApp";

    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private CarAppPresentation presentation;
    private VirtualDisplay virtualDisplay;

    private int sourceWidth;
    private int sourceHeight;

    private boolean isScrolling = false;
    private long scrollDownTime = 0L;
    private float currentScrollX = 0f;
    private float currentScrollY = 0f;

    public CarAppScreen(@NotNull CarContext carContext) {
        super(carContext);

        // Register 'this' since the Screen itself implements SurfaceCallback
        carContext.getCarService(AppManager.class).setSurfaceCallback(this);
    }

    @NotNull
    @Override
    public Template onGetTemplate() {
        Action action = new Action.Builder()
                .setTitle("Menu")
                .setOnClickListener(() -> {
                    // Handle button click here if needed
                })
                .build();

        ActionStrip actionStrip = new ActionStrip.Builder()
                .addAction(action)
                .build();

        return new NavigationTemplate.Builder()
                .setActionStrip(actionStrip)
                .build();
    }

    // --- SurfaceCallback Methods ---

    @Override
    public void onSurfaceAvailable(@NotNull SurfaceContainer surfaceContainer) {
        Log.d(TAG, "Surface is available");

        sourceWidth = surfaceContainer.getWidth();
        sourceHeight = surfaceContainer.getHeight();

        Surface surface = surfaceContainer.getSurface();
        if (surface == null || !surface.isValid()) {
            Log.e(TAG, "Surface is null or invalid");
            return;
        }

        if (presentation != null) {
            presentation.dismiss();
            presentation = null;
        }

        if (virtualDisplay != null) {
            virtualDisplay.release();
            virtualDisplay = null;
        }

        DisplayManager displayManager = (DisplayManager) getCarContext().getSystemService(Context.DISPLAY_SERVICE);
        if (displayManager == null) {
            Log.e(TAG, "DisplayManager is null");
            return;
        }

        virtualDisplay = displayManager.createVirtualDisplay(
                "CarAppVirtualDisplay",
                sourceWidth,
                sourceHeight,
                surfaceContainer.getDpi(),
                surface,
                0
        );

        if (virtualDisplay == null) {
            Log.e(TAG, "Failed to create VirtualDisplay");
            return;
        }

        presentation = new CarAppPresentation(
                getCarContext(),
                virtualDisplay.getDisplay(),
                CarAppPresentation.Type.SERVER
        );
        presentation.show();
    }

    @Override
    public void onVisibleAreaChanged(@NotNull Rect visibleArea) {
        Log.d(TAG, "Visible area changed: " + visibleArea);
    }

    @Override
    public void onStableAreaChanged(@NotNull Rect stableArea) {
        Log.d(TAG, "Stable area changed: " + stableArea);
    }

    @Override
    public void onSurfaceDestroyed(@NotNull SurfaceContainer surfaceContainer) {
        Log.d(TAG, "Surface is destroyed");
        finishActiveScrollIfNeeded();

        if (presentation != null) {
            presentation.dismiss();
            presentation = null;
        }

        if (virtualDisplay != null) {
            virtualDisplay.release();
            virtualDisplay = null;
        }

        sourceWidth = 0;
        sourceHeight = 0;
    }

    // --- Touch & Gesture Callbacks ---

    @Override
    public void onClick(float x, float y) {
        Log.d(TAG, "Click event at (" + x + ", " + y + ")");
        finishActiveScrollIfNeeded();

        View decorView = getAttachedDecorView();
        if (decorView == null) {
            Log.e(TAG, "Cannot dispatch click: presentation, window, or decorView unavailable");
            return;
        }

        long downTime = SystemClock.uptimeMillis();
        dispatchSinglePointerEvent(decorView, MotionEvent.ACTION_DOWN, downTime, downTime, x, y);

        mainHandler.postDelayed(() -> {
            View targetView = getAttachedDecorView();
            if (targetView == null) {
                Log.e(TAG, "Cannot complete click ACTION_UP: decorView unavailable");
                return;
            }
            long upTime = SystemClock.uptimeMillis();
            dispatchSinglePointerEvent(targetView, MotionEvent.ACTION_UP, downTime, upTime, x, y);
        }, 50L);
    }

    @Override
    public void onScroll(float distanceX, float distanceY) {
        Log.d(TAG, "Scroll event: distanceX=" + distanceX + ", distanceY=" + distanceY);

        View decorView = getAttachedDecorView();
        if (decorView == null) {
            return;
        }

        long now = SystemClock.uptimeMillis();
        float dx = -distanceX;
        float dy = -distanceY;

        if (!isScrolling) {
            isScrolling = true;
            scrollDownTime = now;
            currentScrollX = (sourceWidth > 0 ? sourceWidth / 2f : 500f) - dx;
            currentScrollY = (sourceHeight > 0 ? sourceHeight / 2f : 500f) - dy;
            dispatchSinglePointerEvent(
                    decorView,
                    MotionEvent.ACTION_DOWN,
                    scrollDownTime,
                    now,
                    currentScrollX,
                    currentScrollY
            );
        }

        currentScrollX += dx;
        currentScrollY += dy;
        dispatchSinglePointerEvent(
                decorView,
                MotionEvent.ACTION_MOVE,
                scrollDownTime,
                now,
                currentScrollX,
                currentScrollY
        );

        mainHandler.removeCallbacks(endScrollRunnable);
        mainHandler.postDelayed(endScrollRunnable, 120L);
    }

    private final Runnable endScrollRunnable = this::finishActiveScrollIfNeeded;

    private void finishActiveScrollIfNeeded() {
        mainHandler.removeCallbacks(endScrollRunnable);
        if (!isScrolling) {
            return;
        }
        isScrolling = false;
        View decorView = getAttachedDecorView();
        if (decorView != null) {
            long now = SystemClock.uptimeMillis();
            dispatchSinglePointerEvent(
                    decorView,
                    MotionEvent.ACTION_UP,
                    scrollDownTime,
                    now,
                    currentScrollX,
                    currentScrollY
            );
        }
    }

    @Override
    public void onFling(float velocityX, float velocityY) {
        Log.d(TAG, "Fling event: velocityX=" + velocityX + ", velocityY=" + velocityY);
        finishActiveScrollIfNeeded();

        View decorView = getAttachedDecorView();
        if (decorView == null) {
            return;
        }

        final int steps = 4;
        final long stepDelayMs = 20L;
        final float totalDeltaX = velocityX * 0.08f;
        final float totalDeltaY = velocityY * 0.08f;

        final float startX = sourceWidth > 0 ? sourceWidth / 2f : 500f;
        final float startY = sourceHeight > 0 ? sourceHeight / 2f : 500f;

        final long downTime = SystemClock.uptimeMillis();
        dispatchSinglePointerEvent(decorView, MotionEvent.ACTION_DOWN, downTime, downTime, startX, startY);

        for (int i = 1; i <= steps; i++) {
            final int stepIndex = i;
            mainHandler.postDelayed(() -> {
                View target = getAttachedDecorView();
                if (target == null) return;
                float fraction = (float) stepIndex / steps;
                float x = startX + totalDeltaX * fraction;
                float y = startY + totalDeltaY * fraction;
                long eventTime = downTime + (stepIndex * stepDelayMs);
                dispatchSinglePointerEvent(target, MotionEvent.ACTION_MOVE, downTime, eventTime, x, y);
            }, stepIndex * stepDelayMs);
        }

        mainHandler.postDelayed(() -> {
            View target = getAttachedDecorView();
            if (target == null) return;
            float endX = startX + totalDeltaX;
            float endY = startY + totalDeltaY;
            long upTime = downTime + (steps * stepDelayMs);
            dispatchSinglePointerEvent(target, MotionEvent.ACTION_UP, downTime, upTime, endX, endY);
        }, (steps + 1) * stepDelayMs);
    }

    @Override
    public void onScale(float focusX, float focusY, float scaleFactor) {
        Log.d(TAG, "Scale event: focus=(" + focusX + ", " + focusY + "), scaleFactor=" + scaleFactor);
        finishActiveScrollIfNeeded();

        View decorView = getAttachedDecorView();
        if (decorView == null) {
            return;
        }

        float cx = focusX >= 0f ? focusX : (sourceWidth > 0 ? sourceWidth / 2f : 500f);
        float cy = focusY >= 0f ? focusY : (sourceHeight > 0 ? sourceHeight / 2f : 500f);

        float baseHalfSpan = 100f;
        float startHalfSpan = (scaleFactor > 0f) ? (baseHalfSpan / (float) Math.sqrt(scaleFactor)) : baseHalfSpan;
        float endHalfSpan = startHalfSpan * (scaleFactor > 0f ? scaleFactor : 1f);

        long downTime = SystemClock.uptimeMillis();

        MotionEvent.PointerProperties[] props = new MotionEvent.PointerProperties[2];
        props[0] = new MotionEvent.PointerProperties();
        props[0].id = 0;
        props[0].toolType = MotionEvent.TOOL_TYPE_FINGER;
        props[1] = new MotionEvent.PointerProperties();
        props[1].id = 1;
        props[1].toolType = MotionEvent.TOOL_TYPE_FINGER;

        MotionEvent.PointerCoords[] downCoords = new MotionEvent.PointerCoords[2];
        downCoords[0] = createCoords(cx - startHalfSpan, cy);
        MotionEvent evDown = MotionEvent.obtain(
                downTime, downTime, MotionEvent.ACTION_DOWN,
                1, new MotionEvent.PointerProperties[]{props[0]}, new MotionEvent.PointerCoords[]{downCoords[0]},
                0, 0, 1f, 1f, 0, 0, 0, 0
        );
        decorView.dispatchTouchEvent(evDown);
        evDown.recycle();

        downCoords[1] = createCoords(cx + startHalfSpan, cy);
        MotionEvent evPointerDown = MotionEvent.obtain(
                downTime, downTime, MotionEvent.ACTION_POINTER_DOWN | (1 << MotionEvent.ACTION_POINTER_INDEX_SHIFT),
                2, props, downCoords,
                0, 0, 1f, 1f, 0, 0, 0, 0
        );
        decorView.dispatchTouchEvent(evPointerDown);
        evPointerDown.recycle();

        long moveTime = downTime + 20L;
        MotionEvent.PointerCoords[] moveCoords = new MotionEvent.PointerCoords[2];
        moveCoords[0] = createCoords(cx - endHalfSpan, cy);
        moveCoords[1] = createCoords(cx + endHalfSpan, cy);
        MotionEvent evMove = MotionEvent.obtain(
                downTime, moveTime, MotionEvent.ACTION_MOVE,
                2, props, moveCoords,
                0, 0, 1f, 1f, 0, 0, 0, 0
        );
        decorView.dispatchTouchEvent(evMove);
        evMove.recycle();

        long upTime = moveTime + 20L;
        MotionEvent evPointerUp = MotionEvent.obtain(
                downTime, upTime, MotionEvent.ACTION_POINTER_UP | (1 << MotionEvent.ACTION_POINTER_INDEX_SHIFT),
                2, props, moveCoords,
                0, 0, 1f, 1f, 0, 0, 0, 0
        );
        decorView.dispatchTouchEvent(evPointerUp);
        evPointerUp.recycle();

        MotionEvent evUp = MotionEvent.obtain(
                downTime, upTime, MotionEvent.ACTION_UP,
                1, new MotionEvent.PointerProperties[]{props[0]}, new MotionEvent.PointerCoords[]{moveCoords[0]},
                0, 0, 1f, 1f, 0, 0, 0, 0
        );
        decorView.dispatchTouchEvent(evUp);
        evUp.recycle();
    }

    // --- Helpers ---

    private View getAttachedDecorView() {
        if (presentation == null || presentation.getWindow() == null) {
            return null;
        }
        View decorView = presentation.getWindow().getDecorView();
        if (decorView == null || !decorView.isAttachedToWindow()) {
            return null;
        }
        return decorView;
    }

    private void dispatchSinglePointerEvent(
            @NotNull View target,
            int action,
            long downTime,
            long eventTime,
            float x,
            float y
    ) {
        MotionEvent event = MotionEvent.obtain(downTime, eventTime, action, x, y, 0);
        target.dispatchTouchEvent(event);
        event.recycle();
    }

    private MotionEvent.PointerCoords createCoords(float x, float y) {
        MotionEvent.PointerCoords coords = new MotionEvent.PointerCoords();
        coords.x = x;
        coords.y = y;
        coords.pressure = 1.0f;
        coords.size = 1.0f;
        return coords;
    }
}
