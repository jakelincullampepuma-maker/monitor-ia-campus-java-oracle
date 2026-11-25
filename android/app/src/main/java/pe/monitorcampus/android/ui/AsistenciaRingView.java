package pe.monitorcampus.android.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

public class AsistenciaRingView extends View {

    private Paint bgPaint;
    private Paint progressPaint;
    private RectF rectF;
    private float sweepAngle = 0f;
    private float targetPct = 96.0f;

    public AsistenciaRingView(Context context) {
        super(context);
        init();
    }

    public AsistenciaRingView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    private void init() {
        bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        bgPaint.setStyle(Paint.Style.STROKE);
        bgPaint.setStrokeWidth(18f);
        bgPaint.setColor(0xFF2D3342);

        progressPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        progressPaint.setStyle(Paint.Style.STROKE);
        progressPaint.setStrokeWidth(18f);
        progressPaint.setStrokeCap(Paint.Cap.ROUND);
        progressPaint.setColor(0xFF3E9C91);

        rectF = new RectF();
    }

    public void setPercentage(float pct, boolean animate, Runnable onEnd) {
        this.targetPct = pct;
        float targetSweep = (pct / 100f) * 360f;
        if (!animate) {
            this.sweepAngle = targetSweep;
            invalidate();
            if (onEnd != null) onEnd.run();
            return;
        }
        ValueAnimator animator = ValueAnimator.ofFloat(0f, targetSweep);
        animator.setDuration(1100);
        animator.setInterpolator(new DecelerateInterpolator());
        animator.addUpdateListener(anim -> {
            sweepAngle = (float) anim.getAnimatedValue();
            invalidate();
        });
        animator.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(android.animation.Animator animation) {
                if (onEnd != null) onEnd.run();
            }
        });
        animator.start();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float pad = 16f;
        rectF.set(pad, pad, getWidth() - pad, getHeight() - pad);
        canvas.drawOval(rectF, bgPaint);
        canvas.drawArc(rectF, -90f, sweepAngle, false, progressPaint);
    }
}
