/*
 * SPDX-FileCopyrightText: LightningOS
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.calculator2;

import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Context;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PathMeasure;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.color.MaterialColors;

import java.util.Random;

/**
 * LightningOS easter egg: a lightning strike. A glowing bolt cracks down from the top of the
 * screen to a point, the screen flashes, the keys jolt out in a shockwave from the strike and
 * the author's name fades in.
 */
final class EasterEgg {
    private static boolean sPlaying;

    private EasterEgg() {
    }

    /** Strikes at a point in screen coordinates. */
    static void strike(Activity activity, float x, float y) {
        if (sPlaying) {
            return;
        }
        sPlaying = true;
        final ViewGroup decor = (ViewGroup) activity.getWindow().getDecorView();
        final BoltView bolt = new BoltView(activity, x, y);
        decor.addView(bolt, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        final ValueAnimator anim = ValueAnimator.ofFloat(0f, 1f);
        anim.setDuration(1800);
        anim.addUpdateListener(a -> bolt.setProgress((float) a.getAnimatedValue()));
        anim.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(android.animation.Animator animation) {
                decor.removeView(bolt);
                sPlaying = false;
            }
        });
        anim.start();

        // shockwave: keys jolt outwards, nearest first
        bolt.postDelayed(() -> shockwave(activity, x, y), 220);
    }

    /** Strikes the middle of the keypad. */
    static void strike(Activity activity) {
        final View pad = activity.findViewById(R.id.input_pad);
        final int[] loc = new int[2];
        if (pad != null) {
            pad.getLocationOnScreen(loc);
            strike(activity, loc[0] + pad.getWidth() / 2f, loc[1] + pad.getHeight() / 3f);
        }
    }

    private static void shockwave(Activity activity, float x, float y) {
        final float density = activity.getResources().getDisplayMetrics().density;
        for (int id : new int[] {R.id.advanced_pad, R.id.input_pad}) {
            final View pad = activity.findViewById(id);
            if (pad instanceof ViewGroup) {
                final ViewGroup group = (ViewGroup) pad;
                for (int i = 0; i < group.getChildCount(); i++) {
                    final View key = group.getChildAt(i);
                    if (!(key instanceof MaterialButton) || !key.isShown()) {
                        continue;
                    }
                    final int[] loc = new int[2];
                    key.getLocationOnScreen(loc);
                    final float cx = loc[0] + key.getWidth() / 2f;
                    final float cy = loc[1] + key.getHeight() / 2f;
                    final float dx = cx - x;
                    final float dy = cy - y;
                    final float distance = (float) Math.hypot(dx, dy);
                    final long delay = (long) (distance / density * 1.2f);
                    final float push = 10 * density / Math.max(1f, distance / (80 * density));
                    key.animate().cancel();
                    key.animate()
                            .translationX(dx / Math.max(distance, 1f) * push)
                            .translationY(dy / Math.max(distance, 1f) * push)
                            .scaleX(1.08f).scaleY(1.08f)
                            .setStartDelay(delay).setDuration(110)
                            .setInterpolator(new DecelerateInterpolator())
                            .withEndAction(() -> key.animate()
                                    .translationX(0f).translationY(0f)
                                    .scaleX(1f).scaleY(1f)
                                    .setStartDelay(0).setDuration(420)
                                    .setInterpolator(new OvershootInterpolator(3f))
                                    .start())
                            .start();
                }
            }
        }
    }

    /** Draws the bolt, its glow, the flash and the credit. */
    @SuppressLint("ViewConstructor")
    private static final class BoltView extends View {
        private final Path mBolt = new Path();
        private final Path mPartial = new Path();
        private final PathMeasure mMeasure;
        private final Paint mGlow = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint mCore = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint mText = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int mAccent;
        private final float mTextY;
        private final String mCredit;
        private float mProgress;

        BoltView(Context context, float x, float y) {
            super(context);
            setLayerType(LAYER_TYPE_SOFTWARE, null); // needed for the blur glow
            final float d = context.getResources().getDisplayMetrics().density;
            mAccent = MaterialColors.getColor(context,
                    androidx.appcompat.R.attr.colorPrimary, Color.rgb(182, 196, 255));

            // jagged path from above the screen down to the strike point
            final Random random = new Random();
            float px = x + (random.nextFloat() - 0.5f) * 120 * d;
            float py = -20 * d;
            mBolt.moveTo(px, py);
            final int steps = Math.max(6, (int) (y / (55 * d)));
            for (int i = 1; i <= steps; i++) {
                final float t = i / (float) steps;
                py = -20 * d + (y + 20 * d) * t;
                final float target = px + (x - px) * t;
                final float jitter = i == steps ? 0 : (random.nextFloat() - 0.5f) * 70 * d;
                mBolt.lineTo(target + jitter, py);
                // an occasional short fork
                if (i > 1 && i < steps - 1 && random.nextFloat() < 0.35f) {
                    final float fx = target + jitter;
                    mBolt.lineTo(fx + (random.nextBoolean() ? 1 : -1) * 40 * d, py + 35 * d);
                    mBolt.moveTo(fx, py);
                }
            }
            mMeasure = new PathMeasure(mBolt, false);

            mGlow.setStyle(Paint.Style.STROKE);
            mGlow.setStrokeWidth(14 * d);
            mGlow.setStrokeCap(Paint.Cap.ROUND);
            mGlow.setStrokeJoin(Paint.Join.ROUND);
            mGlow.setColor(mAccent);
            mGlow.setMaskFilter(new BlurMaskFilter(12 * d, BlurMaskFilter.Blur.NORMAL));

            mCore.setStyle(Paint.Style.STROKE);
            mCore.setStrokeWidth(4 * d);
            mCore.setStrokeCap(Paint.Cap.ROUND);
            mCore.setStrokeJoin(Paint.Join.ROUND);
            mCore.setColor(Color.WHITE);

            mText.setColor(mAccent);
            mText.setTextAlign(Paint.Align.CENTER);
            mText.setTextSize(30 * d);
            mText.setFakeBoldText(true);
            mCredit = context.getString(R.string.easter_egg_credit);
            mTextY = 150 * d;
        }

        void setProgress(float progress) {
            mProgress = progress;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            final float p = mProgress;

            // flash: white peak just as the bolt lands, then fading
            final float flash = p < 0.12f ? 0f : Math.max(0f, 0.75f - (p - 0.12f) * 2.2f);
            if (flash > 0) {
                canvas.drawColor(Color.argb((int) (flash * 255), 255, 255, 255));
            }

            // the bolt grows down quickly, holds, then fades
            final float grow = Math.min(1f, p / 0.12f);
            final float boltAlpha = p < 0.45f ? 1f : Math.max(0f, 1f - (p - 0.45f) / 0.3f);
            if (boltAlpha > 0) {
                mPartial.reset();
                // walk every contour (the forks are separate contours)
                final PathMeasure measure = new PathMeasure(mBolt, false);
                do {
                    measure.getSegment(0, measure.getLength() * grow, mPartial, true);
                } while (measure.nextContour());
                // flicker a little while it's bright
                final float flicker = p < 0.4f && ((int) (p * 40)) % 3 == 0 ? 0.6f : 1f;
                mGlow.setAlpha((int) (255 * boltAlpha * flicker));
                mCore.setAlpha((int) (255 * boltAlpha * flicker));
                canvas.drawPath(mPartial, mGlow);
                canvas.drawPath(mPartial, mCore);
            }

            // credit fades in after the strike and out at the end
            if (p > 0.3f) {
                final float in = Math.min(1f, (p - 0.3f) / 0.2f);
                final float out = p > 0.8f ? Math.max(0f, 1f - (p - 0.8f) / 0.2f) : 1f;
                mText.setAlpha((int) (255 * in * out));
                canvas.drawText(mCredit, getWidth() / 2f, mTextY, mText);
            }
        }
    }
}
