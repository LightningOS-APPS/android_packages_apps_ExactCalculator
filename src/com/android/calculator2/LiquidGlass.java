/*
 * SPDX-FileCopyrightText: LightningOS
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.calculator2;

import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RenderEffect;
import android.graphics.Shader;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.LinearInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.TextView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.color.MaterialColors;

/**
 * LightningOS: liquid glass mode (hold the RAD/DEG pill). A blurred, drifting backdrop of the
 * wallpaper colours sits behind everything, the keys turn into translucent frosted glass with
 * a bright rim, and pressed keys squish and wobble like jelly. Remembered between launches.
 */
final class LiquidGlass {
    private static final String PREFS = "lightning";
    private static final String KEY = "liquid_glass";
    private static final String TAG = "liquid_glass_backdrop";

    private LiquidGlass() {
    }

    static boolean isOn(Activity activity) {
        return activity.getSharedPreferences(PREFS, Activity.MODE_PRIVATE).getBoolean(KEY, false);
    }

    /** Turns it on with an animation, or off (the screen is rebuilt with the normal look). */
    static void toggle(Activity activity) {
        final boolean on = !isOn(activity);
        activity.getSharedPreferences(PREFS, Activity.MODE_PRIVATE).edit()
                .putBoolean(KEY, on).apply();
        if (on) {
            apply(activity, true);
        } else {
            activity.recreate();
        }
    }

    /** Applies liquid glass if it's switched on; call once the views are set up. */
    static void applyIfOn(Activity activity) {
        if (isOn(activity)) {
            apply(activity, false);
        }
    }

    private static void apply(Activity activity, boolean animate) {
        final float d = activity.getResources().getDisplayMetrics().density;

        // the drifting, blurred colour backdrop behind everything
        final ViewGroup content = activity.findViewById(android.R.id.content);
        if (content.findViewWithTag(TAG) == null) {
            final Backdrop backdrop = new Backdrop(activity);
            backdrop.setTag(TAG);
            content.addView(backdrop, 0, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            if (animate) {
                backdrop.setAlpha(0f);
                backdrop.animate().alpha(1f).setDuration(700).start();
            }
        }

        // let it show through the layout
        for (int id : new int[] {R.id.main_calculator, R.id.display, R.id.advanced_pad,
                R.id.input_pad, R.id.toolbar}) {
            final View view = activity.findViewById(id);
            if (view != null) {
                view.setBackground(null);
            }
        }
        activity.getWindow().setNavigationBarColor(Color.TRANSPARENT);
        activity.getWindow().setStatusBarColor(Color.TRANSPARENT);

        final TextView formula = activity.findViewById(R.id.formula);
        if (formula != null) {
            formula.setTextColor(Color.WHITE);
        }
        final TextView result = activity.findViewById(R.id.result);
        if (result != null) {
            result.setTextColor(Color.argb(220, 255, 255, 255));
        }
        final TextView mode = activity.findViewById(R.id.mode);
        if (mode != null) {
            mode.setTextColor(Color.WHITE);
            mode.setBackgroundTintList(ColorStateList.valueOf(Color.argb(60, 255, 255, 255)));
        }

        // glass keys
        final int accent = MaterialColors.getColor(activity,
                androidx.appcompat.R.attr.colorPrimary, Color.rgb(182, 196, 255));
        int index = 0;
        for (int id : new int[] {R.id.advanced_pad, R.id.input_pad}) {
            final View pad = activity.findViewById(id);
            if (!(pad instanceof ViewGroup)) {
                continue;
            }
            final ViewGroup group = (ViewGroup) pad;
            for (int i = 0; i < group.getChildCount(); i++) {
                if (!(group.getChildAt(i) instanceof MaterialButton)) {
                    continue;
                }
                final MaterialButton key = (MaterialButton) group.getChildAt(i);
                final int keyId = key.getId();
                final int tint;
                if (keyId == R.id.eq) {
                    tint = Color.argb(150, Color.red(accent), Color.green(accent),
                            Color.blue(accent));
                } else if (keyId == R.id.clr) {
                    tint = Color.argb(120, 230, 80, 80);
                } else {
                    tint = Color.argb(id == R.id.advanced_pad ? 28 : 46, 255, 255, 255);
                }
                key.setBackgroundTintList(ColorStateList.valueOf(tint));
                key.setStrokeColor(ColorStateList.valueOf(Color.argb(110, 255, 255, 255)));
                key.setStrokeWidth((int) Math.max(1, d));
                key.setTextColor(Color.WHITE);
                key.setIconTint(ColorStateList.valueOf(Color.WHITE));
                key.setElevation(0f);
                makeLiquid(key);

                // a little ripple of pops across the keypad as it turns to glass
                if (animate && key.getAlpha() > 0.5f) {
                    key.setScaleX(0.85f);
                    key.setScaleY(0.85f);
                    key.animate().scaleX(1f).scaleY(1f).setStartDelay(index * 18L)
                            .setDuration(500).setInterpolator(new OvershootInterpolator(3f))
                            .start();
                }
                index++;
            }
        }
    }

    /** Pressed keys squish like jelly and wobble back. Doesn't consume the touch. */
    @SuppressLint("ClickableViewAccessibility")
    private static void makeLiquid(View key) {
        key.setOnTouchListener((v, event) -> {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    // keep the key click buzz (this replaces HapticButton's own listener)
                    v.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY);
                    v.animate().cancel();
                    v.animate().scaleX(1.08f).scaleY(0.86f).setStartDelay(0).setDuration(110)
                            .setInterpolator(new DecelerateInterpolator()).start();
                    break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    v.animate().cancel();
                    v.animate().scaleX(1f).scaleY(1f).setStartDelay(0).setDuration(550)
                            .setInterpolator(new OvershootInterpolator(6f)).start();
                    break;
            }
            return false;
        });
    }

    /** Slowly drifting colour blobs, heavily blurred, in the wallpaper's colours. */
    private static final class Backdrop extends View {
        private final Paint mPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int[] mColors;
        private final float[][] mBlobs = {
                // {x, y, radius, speedX, speedY, phase} in fractions of the screen
                {0.2f, 0.2f, 0.55f, 0.07f, 0.05f, 0f},
                {0.85f, 0.35f, 0.5f, -0.05f, 0.06f, 1.3f},
                {0.3f, 0.75f, 0.6f, 0.06f, -0.04f, 2.1f},
                {0.8f, 0.9f, 0.5f, -0.04f, -0.06f, 3.7f},
        };
        private final ValueAnimator mClock = ValueAnimator.ofFloat(0f, 1f);
        private float mTime;

        Backdrop(Context context) {
            super(context);
            mColors = new int[] {
                    MaterialColors.getColor(context, androidx.appcompat.R.attr.colorPrimary, Color.BLUE),
                    MaterialColors.getColor(context,
                            com.google.android.material.R.attr.colorTertiary, Color.MAGENTA),
                    MaterialColors.getColor(context,
                            com.google.android.material.R.attr.colorSecondary, Color.CYAN),
                    MaterialColors.getColor(context,
                            com.google.android.material.R.attr.colorPrimaryContainer, Color.DKGRAY),
            };
            final float d = context.getResources().getDisplayMetrics().density;
            setRenderEffect(RenderEffect.createBlurEffect(60 * d, 60 * d, Shader.TileMode.CLAMP));
            mClock.setDuration(60_000);
            mClock.setRepeatCount(ValueAnimator.INFINITE);
            mClock.setInterpolator(new LinearInterpolator());
            mClock.addUpdateListener(a -> {
                mTime = (float) a.getAnimatedValue() * 60f;
                invalidate();
            });
        }

        @Override
        protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            mClock.start();
        }

        @Override
        protected void onDetachedFromWindow() {
            mClock.cancel();
            super.onDetachedFromWindow();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            final int w = getWidth();
            final int h = getHeight();
            canvas.drawColor(Color.rgb(12, 12, 20));
            for (int i = 0; i < mBlobs.length; i++) {
                final float[] b = mBlobs[i];
                final float x = w * (b[0] + 0.15f * (float) Math.sin(mTime * b[3] * 2 + b[5]));
                final float y = h * (b[1] + 0.12f * (float) Math.cos(mTime * b[4] * 2 + b[5]));
                final float r = Math.max(w, h) * b[2] * 0.6f;
                final int c = mColors[i];
                mPaint.setShader(new RadialGradient(x, y, r,
                        Color.argb(230, Color.red(c), Color.green(c), Color.blue(c)),
                        Color.argb(0, Color.red(c), Color.green(c), Color.blue(c)),
                        Shader.TileMode.CLAMP));
                canvas.drawCircle(x, y, r, mPaint);
            }
        }
    }
}
