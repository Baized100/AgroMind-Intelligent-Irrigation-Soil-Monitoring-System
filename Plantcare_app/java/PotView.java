package com.plantcare.app;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.view.View;

/** Tob er vitore panir level = adrota. Pani deyar somoy upor theke fota pore. */
public class PotView extends View {

    private static final int NAVY = 0xFF0F2A4A;
    private static final int GREEN = 0xFF1E8E5A;
    private static final int GREEN_LIGHT = 0xFF35B37E;
    private static final int POT = 0xFFE3EEFB;
    private static final int WATER = 0xFF4C9BF5;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path pot = new Path();
    private final Path leafLeft = new Path();
    private final Path leafRight = new Path();
    private final DashPathEffect dash = new DashPathEffect(new float[]{5f, 5f}, 0f);

    private float level = 0;            // ekhon ja aka hocche (0-100)
    private float targetLevel = 0;
    private int threshold = 50;
    private boolean watering = false;
    private ValueAnimator animator;

    public PotView(Context context, AttributeSet attrs) {
        super(context, attrs);

        // chobi ta 160 x 190 er ghore aka, onDraw e View er mape boro-choto hoy
        pot.moveTo(30, 78);
        pot.lineTo(42, 172);
        pot.quadTo(43, 180, 51, 180);
        pot.lineTo(109, 180);
        pot.quadTo(117, 180, 118, 172);
        pot.lineTo(130, 78);
        pot.close();

        leafLeft.moveTo(80, 48);
        leafLeft.cubicTo(58, 48, 46, 36, 44, 16);
        leafLeft.cubicTo(66, 16, 78, 28, 80, 48);
        leafLeft.close();

        leafRight.moveTo(80, 40);
        leafRight.cubicTo(102, 40, 114, 28, 116, 8);
        leafRight.cubicTo(94, 8, 82, 20, 80, 40);
        leafRight.close();
    }

    public void setState(int moisture, int thresholdPercent, boolean isWatering) {
        threshold = Math.max(0, Math.min(100, thresholdPercent));
        watering = isWatering;

        float target = Math.max(0, Math.min(100, moisture));
        if (target != targetLevel) {                // pani dhire dhire othe-name
            targetLevel = target;
            if (animator != null) animator.cancel();
            animator = ValueAnimator.ofFloat(level, target);
            animator.setDuration(800);
            animator.addUpdateListener(a -> {
                level = (float) a.getAnimatedValue();
                invalidate();
            });
            animator.start();
        }
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        canvas.save();
        canvas.scale(getWidth() / 160f, getHeight() / 190f);

        // gach
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeWidth(5);
        paint.setColor(GREEN);
        canvas.drawLine(80, 62, 80, 30, paint);
        paint.setStyle(Paint.Style.FILL);
        canvas.drawPath(leafLeft, paint);
        paint.setColor(GREEN_LIGHT);
        canvas.drawPath(leafRight, paint);

        // tob o pani
        paint.setColor(POT);
        canvas.drawPath(pot, paint);
        canvas.save();
        canvas.clipPath(pot);
        paint.setColor(WATER);
        canvas.drawRect(24, 180 - level, 136, 180, paint);
        canvas.restore();

        // threshold er dag
        float markY = 180 - threshold;
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.BUTT);
        paint.setStrokeWidth(2);
        paint.setColor(NAVY);
        paint.setPathEffect(dash);
        canvas.drawLine(38, markY, 122, markY, paint);
        paint.setPathEffect(null);

        // tob er border o upor er kinara
        paint.setStrokeWidth(4);
        canvas.drawPath(pot, paint);
        paint.setStyle(Paint.Style.FILL);
        canvas.drawRoundRect(22, 62, 138, 80, 7, 7, paint);

        // porte thaka fota
        if (watering) {
            float phase = (SystemClock.uptimeMillis() % 700) / 700f;
            paint.setColor(WATER);
            for (int i = 0; i < 3; i++) {
                float y = 2 + ((i / 3f + phase) % 1f) * 50;
                canvas.drawOval(126, y, 134, y + 12, paint);
            }
            postInvalidateOnAnimation();
        }
        canvas.restore();
    }
}
