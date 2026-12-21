package dev.mback.bar;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

import java.util.function.IntConsumer;

/** Draws a fixed-scale size guide or a draggable map of the available screen. */
public final class SizePreviewView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float density;
    private int screenWidth;
    private int maxHeight;
    private int touchWidth;
    private int touchHeight;
    private int navHeight;
    private int offset;
    private IntConsumer move;
    private float travel;

    public SizePreviewView(Context context, AttributeSet attrs) {
        super(context, attrs);
        density = getResources().getDisplayMetrics().density;
    }

    void show(int screenWidth, int maxHeight, int touchWidth, int touchHeight, int navHeight) {
        this.screenWidth = screenWidth;
        this.maxHeight = maxHeight;
        this.touchWidth = touchWidth;
        this.touchHeight = touchHeight;
        this.navHeight = navHeight;
        invalidate();
    }

    void enablePositionDrag(IntConsumer move) {
        this.move = move;
        getLayoutParams().height = Math.round(156 * density);
    }

    void showPosition(int screenWidth, int width, int height, int maxOffset, int offset) {
        this.offset = offset;
        show(screenWidth, maxOffset + height, width, height, 0);
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        if (move == null || travel <= 0) return super.onTouchEvent(event);
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) getParent().requestDisallowInterceptTouchEvent(true);
        if (action == MotionEvent.ACTION_CANCEL || action == MotionEvent.ACTION_UP) {
            getParent().requestDisallowInterceptTouchEvent(false);
        }
        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_MOVE
                || action == MotionEvent.ACTION_UP) {
            float fromBottom = .5f + (getHeight() / 2f - event.getY()) / travel;
            int value = Math.round(Math.max(0f, Math.min(1f, fromBottom)) * (maxHeight - touchHeight));
            if (value != offset) move.accept(value);
        }
        if (action == MotionEvent.ACTION_UP) performClick();
        return true;
    }

    @Override public boolean performClick() {
        super.performClick();
        return true;
    }

    @Override protected void onDraw(Canvas canvas) {
        float x = getWidth() / 2f;
        float y = getHeight() / 2f;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xffedf5f0);
        canvas.drawRoundRect(0, 0, getWidth(), getHeight(), 14 * density, 14 * density, paint);
        if (screenWidth <= 0 || maxHeight <= 0) return;

        float scale = Math.min((getWidth() - 24 * density) / screenWidth,
                (getHeight() - 20 * density) / maxHeight);
        if (scale <= 0) return;
        float w = touchWidth * scale / 2;
        float h = touchHeight * scale / 2;
        if (move != null) {
            float halfWidth = screenWidth * scale / 2;
            float halfHeight = maxHeight * scale / 2;
            float edge = 3 * density;
            paint.setColor(0xffceded6);
            canvas.drawRoundRect(x - halfWidth - edge, y - halfHeight - edge,
                    x + halfWidth + edge, y + halfHeight + edge, 8 * density, 8 * density, paint);
            paint.setColor(0xffffffff);
            canvas.drawRoundRect(x - halfWidth, y - halfHeight, x + halfWidth, y + halfHeight,
                    6 * density, 6 * density, paint);
            travel = (maxHeight - touchHeight) * scale;
            y += travel / 2 - offset * scale;
            w = Math.max(w, 2 * density);
            h = Math.max(h, 1.5f * density);
        }
        float corner = Math.min(4 * density, Math.min(w, h) / 2);
        paint.setColor(0x4741c38f);
        canvas.drawRoundRect(x - w, y - h, x + w, y + h, corner, corner, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(density);
        paint.setColor(0xff117451);
        canvas.drawRoundRect(x - w, y - h, x + w, y + h, corner, corner, paint);

        // An attached area taller than the system bar can only grow upwards.
        if (navHeight > 0) y += Math.max(0, touchHeight - navHeight) * scale / 2;
        float length = navHeight > 0 ? Math.min(w * .8f, 54 * scale) : w * .84f;
        float radius = Math.min(h * .4f, 2.5f * scale);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xff142725);
        canvas.drawRoundRect(x - length, y - radius, x + length, y + radius, radius, radius, paint);
    }
}
