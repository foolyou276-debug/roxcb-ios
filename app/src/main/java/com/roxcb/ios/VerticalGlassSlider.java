package com.roxcb.ios;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

public class VerticalGlassSlider extends View {

    public interface OnProgressChangeListener {
        void onProgressChanged(float fraction);
    }

    private float progress = 0.55f;
    private String labelIcon = "";
    private OnProgressChangeListener listener;
    private final Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint rimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final Path clipPath = new Path();

    public VerticalGlassSlider(Context context, AttributeSet attrs) {
        super(context, attrs);
        bgPaint.setColor(Color.argb(115, 24, 28, 38));
        fillPaint.setColor(Color.argb(240, 246, 249, 255));
        rimPaint.setStyle(Paint.Style.STROKE);
        rimPaint.setStrokeWidth(LiquidGlassHelper.dp(context, 1.3f));
        rimPaint.setColor(Color.argb(145, 255, 255, 255));
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTextSize(LiquidGlassHelper.dp(context, 14));
        textPaint.setFakeBoldText(true);
    }

    public void setProgress(float fraction) {
        this.progress = Math.max(0f, Math.min(1f, fraction));
        invalidate();
    }

    public void setLabelIcon(String text) {
        this.labelIcon = text;
        invalidate();
    }

    public void setOnProgressChangeListener(OnProgressChangeListener l) {
        this.listener = l;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float r = LiquidGlassHelper.dp(getContext(), 24);
        rect.set(2, 2, getWidth() - 2, getHeight() - 2);
        clipPath.reset();
        clipPath.addRoundRect(rect, r, r, Path.Direction.CW);

        canvas.save();
        canvas.clipPath(clipPath);
        canvas.drawRect(rect, bgPaint);

        float fillTop = rect.bottom - (rect.height() * progress);
        canvas.drawRect(rect.left, fillTop, rect.right, rect.bottom, fillPaint);
        canvas.restore();

        canvas.drawRoundRect(rect, r, r, rimPaint);

        if (!labelIcon.isEmpty()) {
            textPaint.setColor(progress > 0.22f ? Color.rgb(30, 35, 48) : Color.WHITE);
            canvas.drawText(labelIcon, getWidth() / 2f, getHeight() - LiquidGlassHelper.dp(getContext(), 16), textPaint);
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (event.getAction() == MotionEvent.ACTION_DOWN
                || event.getAction() == MotionEvent.ACTION_MOVE) {
            getParent().requestDisallowInterceptTouchEvent(true);
            float frac = 1f - (event.getY() / Math.max(1f, getHeight()));
            setProgress(frac);
            if (listener != null) listener.onProgressChanged(progress);
            return true;
        }
        return super.onTouchEvent(event);
    }
}
