package com.roxcb.ios;

import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import java.util.List;
import android.graphics.RenderEffect;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.view.Display;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.view.WindowManager;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.dynamicanimation.animation.DynamicAnimation;
import androidx.dynamicanimation.animation.SpringAnimation;
import androidx.dynamicanimation.animation.SpringForce;

public class LiquidGlassHelper {

    public static void request120Hz(Activity activity) {
        try {
            Display display = (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R)
                    ? activity.getDisplay()
                    : activity.getWindowManager().getDefaultDisplay();
            if (display == null) return;
            Display.Mode current = display.getMode();
            Display.Mode best = current;
            for (Display.Mode m : display.getSupportedModes()) {
                if (m.getPhysicalWidth() == current.getPhysicalWidth()
                        && m.getPhysicalHeight() == current.getPhysicalHeight()
                        && m.getRefreshRate() > best.getRefreshRate()) {
                    best = m;
                }
            }
            WindowManager.LayoutParams lp = activity.getWindow().getAttributes();
            lp.preferredDisplayModeId = best.getModeId();
            activity.getWindow().setAttributes(lp);
        } catch (Exception ignored) {}
    }

    public static void setGpuBlur(View target, float radiusPx) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (radiusPx <= 0.5f) {
                target.setRenderEffect(null);
            } else {
                target.setRenderEffect(RenderEffect.createBlurEffect(
                        radiusPx, radiusPx, Shader.TileMode.CLAMP));
            }
        }
    }

    public static void springScale(View v, float targetScale, float stiffness, float damping) {
        SpringAnimation sx = new SpringAnimation(v, DynamicAnimation.SCALE_X, targetScale);
        SpringAnimation sy = new SpringAnimation(v, DynamicAnimation.SCALE_Y, targetScale);
        sx.getSpring().setStiffness(stiffness).setDampingRatio(damping);
        sy.getSpring().setStiffness(stiffness).setDampingRatio(damping);
        sx.start();
        sy.start();
    }

    public static void springTranslationY(View v, float targetY, float stiffness, float damping) {
        SpringAnimation anim = new SpringAnimation(v, DynamicAnimation.TRANSLATION_Y, targetY);
        anim.getSpring().setStiffness(stiffness).setDampingRatio(damping);
        anim.start();
    }

    public static void attachSquish(View v) {
        v.setOnTouchListener((view, event) -> {
            if (event.getAction() == MotionEvent.ACTION_DOWN) {
                springScale(view, 0.88f, SpringForce.STIFFNESS_MEDIUM, SpringForce.DAMPING_RATIO_NO_BOUNCY);
            } else if (event.getAction() == MotionEvent.ACTION_UP || event.getAction() == MotionEvent.ACTION_CANCEL) {
                springScale(view, 1.0f, SpringForce.STIFFNESS_LOW, SpringForce.DAMPING_RATIO_MEDIUM_BOUNCY);
            }
            return false;
        });
    }

    public static void applySquircleClip(View view, float radiusDp) {
        float r = dp(view.getContext(), radiusDp);
        view.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View v, Outline outline) {
                outline.setRoundRect(0, 0, v.getWidth(), v.getHeight(), r);
            }
        });
        view.setClipToOutline(true);
    }

    public static float dp(Context ctx, float dp) {
        return dp * ctx.getResources().getDisplayMetrics().density;
    }

    public static Drawable createGlassDrawable(Context ctx, float radiusDp, int fillColor, boolean strongRim) {
        return new SpecularGlassDrawable(dp(ctx, radiusDp), fillColor, strongRim, false, dp(ctx, 1.3f));
    }

    public static Drawable createPrismaticGlassDrawable(Context ctx, float radiusDp, int fillColor) {
        return new SpecularGlassDrawable(dp(ctx, radiusDp), fillColor, true, true, dp(ctx, 1.5f));
    }


    public static Drawable createFolderPreviewDrawable(Context ctx, List<AppInfo> apps) {
        Drawable glassBg = createPrismaticGlassDrawable(ctx, 14f, Color.argb(105, 255, 255, 255));
        float pad = dp(ctx, 5f);
        float gap = dp(ctx, 2.5f);
        return new Drawable() {
            @Override
            public void draw(@NonNull Canvas canvas) {
                Rect b = getBounds();
                glassBg.setBounds(b);
                glassBg.draw(canvas);
                if (apps == null || apps.isEmpty()) return;
                float innerW = b.width() - pad * 2f;
                float innerH = b.height() - pad * 2f;
                float cellW = (innerW - gap * 2f) / 3f;
                float cellH = (innerH - gap * 2f) / 3f;
                int count = Math.min(9, apps.size());
                for (int i = 0; i < count; i++) {
                    Drawable ic = apps.get(i).icon;
                    if (ic == null) continue;
                    int col = i % 3;
                    int row = i / 3;
                    int left = Math.round(b.left + pad + col * (cellW + gap));
                    int top = Math.round(b.top + pad + row * (cellH + gap));
                    int right = Math.round(left + cellW);
                    int bottom = Math.round(top + cellH);
                    ic.setBounds(left, top, right, bottom);
                    ic.draw(canvas);
                }
            }
            @Override public void setAlpha(int alpha) { glassBg.setAlpha(alpha); }
            @Override public void setColorFilter(@Nullable ColorFilter cf) { glassBg.setColorFilter(cf); }
            @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
        };
    }

    static class SpecularGlassDrawable extends Drawable {
        private final float radius;
        private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint highlightPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint rimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();
        private final boolean strongRim;
        private final boolean prismatic;

        SpecularGlassDrawable(float radius, int fillColor, boolean strongRim, boolean prismatic, float strokePx) {
            this.radius = radius;
            this.strongRim = strongRim;
            this.prismatic = prismatic;
            fillPaint.setColor(fillColor);
            fillPaint.setStyle(Paint.Style.FILL);
            rimPaint.setStyle(Paint.Style.STROKE);
            rimPaint.setStrokeWidth(strokePx);
            highlightPaint.setStyle(Paint.Style.FILL);
        }

        @Override
        public void draw(@NonNull Canvas canvas) {
            rect.set(getBounds());
            float inset = rimPaint.getStrokeWidth() / 2f;
            rect.inset(inset, inset);

            canvas.drawRoundRect(rect, radius, radius, fillPaint);

            // Top specular glass sheen
            highlightPaint.setShader(new LinearGradient(
                    rect.left, rect.top, rect.left, rect.top + rect.height() * 0.45f,
                    Color.argb(strongRim ? 58 : 34, 255, 255, 255),
                    Color.TRANSPARENT, Shader.TileMode.CLAMP));
            canvas.drawRoundRect(rect, radius, radius, highlightPaint);

            if (prismatic) {
                // Subtle iOS 26 prismatic refraction rim
                rimPaint.setShader(new LinearGradient(
                        rect.left, rect.top, rect.right, rect.bottom,
                        new int[]{
                                Color.argb(190, 255, 255, 255),
                                Color.argb(115, 165, 215, 255),
                                Color.argb(120, 240, 185, 255),
                                Color.argb(175, 255, 255, 255)
                        },
                        new float[]{0f, 0.35f, 0.7f, 1f}, Shader.TileMode.CLAMP));
            } else {
                rimPaint.setShader(new LinearGradient(
                        rect.left, rect.top, rect.right, rect.bottom,
                        new int[]{
                                Color.argb(strongRim ? 175 : 115, 255, 255, 255),
                                Color.argb(32, 255, 255, 255),
                                Color.argb(strongRim ? 105 : 60, 255, 255, 255)
                        },
                        new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
            }
            canvas.drawRoundRect(rect, radius, radius, rimPaint);
        }

        @Override public void setAlpha(int alpha) { fillPaint.setAlpha(alpha); }
        @Override public void setColorFilter(@Nullable ColorFilter cf) { fillPaint.setColorFilter(cf); }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }
}
