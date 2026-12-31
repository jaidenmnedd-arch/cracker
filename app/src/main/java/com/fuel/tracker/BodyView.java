package com.fuel.tracker;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.view.View;

/** Front and back of the body. Tap a muscle, or pass muscles to highlight. */
final class BodyView extends View {
    interface OnMuscle { void tapped(int muscle); }

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int main;
    private final int[] also;
    private final OnMuscle listener;
    private float scale = 1, left, top;

    /** With a listener every muscle is coloured and tappable; otherwise only main and also are. */
    BodyView(Context c, OnMuscle listener, int main, int... also) {
        super(c);
        this.listener = listener;
        this.main = main;
        this.also = also;
    }

    private int colour(int muscle) {
        if (muscle < 0) return 0xFFD6D6D6;
        if (listener != null) return 0xFFE57373;
        if (muscle == main) return 0xFFC62828;
        for (int m : also) if (m == muscle) return 0xFFFFA726;
        return 0xFFBDBDBD;
    }

    @Override protected void onDraw(Canvas canvas) {
        scale = Math.min(getWidth() / Workouts.WIDTH, getHeight() / (Workouts.HEIGHT + 14));
        left = (getWidth() - Workouts.WIDTH * scale) / 2;
        top = (getHeight() - (Workouts.HEIGHT + 14) * scale) / 2;
        canvas.translate(left, top);
        canvas.scale(scale, scale);
        for (Workouts.Shape s : Workouts.SHAPES) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(colour(s.muscle));
            canvas.drawOval(s.x - s.rx, s.y - s.ry, s.x + s.rx, s.y + s.ry, paint);
            if (s.muscle >= 0) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(0.7f);
                paint.setColor(0xFFFFFFFF);
                canvas.drawOval(s.x - s.rx, s.y - s.ry, s.x + s.rx, s.y + s.ry, paint);
            }
        }
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xFF616161);
        paint.setTextSize(10);
        paint.setTextAlign(Paint.Align.CENTER);
        canvas.drawText("Front", 55, Workouts.HEIGHT + 10, paint);
        canvas.drawText("Back", 165, Workouts.HEIGHT + 10, paint);
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        if (listener == null) return false;
        if (e.getAction() == MotionEvent.ACTION_UP) {
            float x = (e.getX() - left) / scale, y = (e.getY() - top) / scale;
            // Later shapes are drawn on top, so look from the end.
            for (int i = Workouts.SHAPES.size() - 1; i >= 0; i--) {
                Workouts.Shape s = Workouts.SHAPES.get(i);
                if (s.muscle >= 0 && s.contains(x, y)) {
                    listener.tapped(s.muscle);
                    break;
                }
            }
        }
        return true;
    }
}
