package dev.mback.bar;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;

/** Illustration of the bottom edge of a phone and a touch on its handle. */
public final class PhoneArt extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path display = new Path();
    private final LinearGradient rim = new LinearGradient(-70, 0, 65, 74,
            new int[]{0xff547069, 0xffc6e4d8, 0xff58776e, 0xff223f37}, null, Shader.TileMode.CLAMP);
    private final LinearGradient glass = new LinearGradient(-58, -62, 36, 71,
            0xff447367, 0xff0d211e, Shader.TileMode.CLAMP);
    private final RadialGradient halo = new RadialGradient(0, 50, 62,
            0x773dc473, 0x0024ae86, Shader.TileMode.CLAMP);

    public PhoneArt(Context context, AttributeSet attrs) {
        super(context, attrs);
        display.addRoundRect(-62, -186, 62, 69, 20, 20, Path.Direction.CW);
    }

    @Override protected void onDraw(Canvas canvas) {
        canvas.save();
        float scale = getWidth() / 146f;
        canvas.translate(getWidth() * .63f, getHeight() * .38f);
        canvas.scale(scale, scale);
        canvas.rotate(22);
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(rim);
        canvas.drawRoundRect(-68, -190, 68, 77, 25, 25, paint);
        paint.setShader(null);
        paint.setColor(0xff081915);
        canvas.drawRoundRect(-66, -190, 66, 73, 24, 24, paint);
        paint.setShader(glass);
        canvas.drawPath(display, paint);
        paint.setShader(null);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1);
        paint.setColor(0x2957d7a0);
        canvas.save();
        canvas.clipPath(display);
        for (int r = 70; r < 158; r += 10) canvas.drawCircle(58, 73, r, paint);
        canvas.restore();
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(halo);
        canvas.drawCircle(0, 50, 62, paint);
        paint.setShader(null);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.2f);
        paint.setColor(0x63c1fa88);
        canvas.drawCircle(0, 54, 29, paint);
        paint.setColor(0x33c1fa88);
        canvas.drawCircle(0, 54, 40, paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0x22c1fa88);
        canvas.drawCircle(0, 54, 18, paint);
        paint.setColor(0xffc1fa88);
        canvas.drawRoundRect(-32, 51, 32, 57, 3, 3, paint);
        canvas.restore();
    }
}
