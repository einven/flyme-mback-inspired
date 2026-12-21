package dev.mback.bar;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.os.SystemClock;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;

final class HandleView extends View {
    private final Options options;
    private final GestureTracker gesture;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float density;
    private Runnable holdTimer;
    private boolean drawBar;
    private boolean preview;

    public HandleView(Context context) {
        super(context);
        this.options = new Options(context);
        density = getResources().getDisplayMetrics().density;
        gesture = new GestureTracker(ViewConfiguration.get(context).getScaledTouchSlop());
        setSoundEffectsEnabled(false);
        setHapticFeedbackEnabled(false); // Provide one explicit haptic per action.
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
    }

    void configure(boolean drawBar, boolean preview) {
        cancel();
        this.drawBar = drawBar;
        this.preview = preview;
        setImportantForAccessibility(preview ? IMPORTANT_FOR_ACCESSIBILITY_NO : IMPORTANT_FOR_ACCESSIBILITY_YES);
        updateLabel();
    }

    void updateLabel() {
        boolean lock = options.holdMs() != 0;
        setLongClickable(lock);
        int label = options.enter() ? R.string.handle_enter : R.string.handle_back;
        if (!lock) label = options.enter() ? R.string.tap_enter : R.string.tap_back;
        setContentDescription(getContext().getString(label));
        invalidate();
    }

    void cancel() {
        if (holdTimer != null) {
            removeCallbacks(holdTimer);
            holdTimer = null;
        }
        gesture.cancel();
        setPressed(false);
        invalidate();
    }

    @Override protected void onDetachedFromWindow() {
        cancel();
        super.onDetachedFromWindow();
    }

    @Override protected void onDraw(Canvas canvas) {
        if (preview) {
            float corner = Math.min(4 * density, Math.min(getHeight(), getWidth()) / 4f);
            paint.setColor(0x8035DF99);
            canvas.drawRoundRect(0, 0, getWidth(), getHeight(), corner, corner, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(density);
            paint.setColor(0xff0c895a);
            float edge = density / 2;
            canvas.drawRoundRect(edge, edge, getWidth() - edge, getHeight() - edge, corner, corner, paint);
            paint.setStyle(Paint.Style.FILL);
        }
        if (!drawBar) {
            // Leave System UI's own handle visible, including its animations.
            if (isPressed()) {
                paint.setColor(0x504CDB9D);
                canvas.drawRoundRect(0, 0, getWidth(), getHeight(),
                        getHeight() / 2f, getHeight() / 2f, paint);
            }
            return;
        }
        float x = getWidth() / 2f;
        float y = getHeight() / 2f;
        float radius = density * (isPressed() ? 3 : 2.5f);
        float length = x * (isPressed() ? 0.93f : 0.84f);
        paint.setColor(0xBDFFFFFF);
        float border = radius + density;
        canvas.drawRoundRect(x - length - density, y - border, x + length + density,
                y + border, border, border, paint);
        paint.setColor(isPressed() ? 0xFF27C780 : Color.rgb(27, 35, 37));
        canvas.drawRoundRect(x - length, y - radius, x + length, y + radius, radius, radius, paint);
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        int action = event.getActionMasked();
        if (event.getPointerCount() != 1 || action == MotionEvent.ACTION_CANCEL) {
            cancel();
            return true;
        }
        if (action == MotionEvent.ACTION_DOWN) {
            cancel();
            int time = options.holdMs();
            int pressId = gesture.down(event.getX(), event.getY(), event.getEventTime(),
                    SystemClock.uptimeMillis(),
                    time == 0 ? ViewConfiguration.getLongPressTimeout() : time);
            setPressed(true);
            invalidate();
            if (time > 0) {
                holdTimer = () -> {
                    if (isAttachedToWindow() && isPressed()
                            && gesture.timeout(pressId, SystemClock.uptimeMillis()) == GestureTracker.Action.HOLD) {
                        performLongClick();
                    }
                };
                // Give queued motion events the input phase before confirming a hold.
                postOnAnimationDelayed(holdTimer, time);
            }
        } else if (gesture.isTracking()) {
            for (int i = 0; i < event.getHistorySize(); i++) {
                gesture.move(event.getHistoricalX(i), event.getHistoricalY(i));
            }
            if (action == MotionEvent.ACTION_UP) {
                if (gesture.up(event.getX(), event.getY(), event.getEventTime()) == GestureTracker.Action.TAP) {
                    performClick();
                } else cancel();
            } else {
                gesture.move(event.getX(), event.getY());
                if (!gesture.isTracking()) cancel();
            }
        }
        return true;
    }

    @Override public boolean performLongClick() {
        cancel();
        return isLongClickable() && super.performLongClick();
    }

    @Override public boolean performClick() {
        // Accessibility clicks must also cancel a pending hold timer.
        cancel();
        return super.performClick();
    }

    void feedback(boolean hold) {
        if (options.haptic()) {
            performHapticFeedback(hold ? HapticFeedbackConstants.LONG_PRESS
                    : HapticFeedbackConstants.VIRTUAL_KEY,
                    HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING);
        }
    }
}
