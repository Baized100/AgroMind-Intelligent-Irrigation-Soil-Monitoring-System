package com.plantcare.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;

/** Network er charta dag. */
public class SignalView extends View {

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int bars = 0;

    public SignalView(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    public void setBars(int value) {
        bars = value;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth() / 18f;
        float h = getHeight() / 12f;
        for (int i = 0; i < 4; i++) {
            float barHeight = (4 + i * 2.7f) * h;
            paint.setColor(i < bars ? 0xFF0F2A4A : 0xFFB9CCE3);
            canvas.drawRect(i * 5 * w, getHeight() - barHeight, i * 5 * w + 3 * w, getHeight(), paint);
        }
    }
}
