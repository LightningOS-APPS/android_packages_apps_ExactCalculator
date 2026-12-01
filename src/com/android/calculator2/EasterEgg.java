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
 * LightningOS easter egg: a storm. The screen darkens, clouds roll in and it rains; a glowing
 * bolt cracks down from the clouds to a point, the sky flashes (twice, like real lightning), the
 * keys jolt out in a shockwave from the strike and the author's name fades in.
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
        anim.setDuration(BoltView.DURATION);
        anim.setInterpolator(new android.view.animation.LinearInterpolator());
        anim.addUpdateListener(a -> bolt.setProgress((float) a.getAnimatedValue()));
        anim.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(android.animation.Animator animation) {
                decor.removeView(bolt);
                sPlaying = false;
            }
        });
        anim.start();

        // when the bolt lands: shockwave through the keys and a thunder buzz
        final long landing = (long) (BoltView.DURATION * 0.22f);
        bolt.postDelayed(() -> {
            shockwave(activity, x, y);
            bolt.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);
        }, landing);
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

    /** Draws the storm: darkness, clouds, rain, the bolt and its flashes, and the credit. */
    @SuppressLint("ViewConstructor")
    private static final class BoltView extends View {
        static final long DURATION = 3600;
        private static final float STRIKE = 0.22f;  // when the bolt lands
        private static final float AFTER = 0.30f;   // the smaller second flicker

        private final float mDensity;
        private final Random mRandom = new Random();
        private final Path mBolt = new Path();
        private final Path mPartial = new Path();
        private final Paint mGlow = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint mCore = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint mText = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint mCloud = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint mRain = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int mAccent;
        private final float mTargetX;
        private final float mTargetY;
        private final String mCredit;
        private float mProgress;

        // clouds: each is a cluster of puffs {dx, dy, radius}, a resting x and a side to slide from
        private final float[][][] mClouds;
        private final float[] mCloudX;
        private final float[] mCloudY;
        private final int[] mCloudSide;

        // rain drops: {x, y, length, speed}
        private final float[][] mDrops = new float[140][4];

        BoltView(Context context, float x, float y) {
            super(context);
            setLayerType(LAYER_TYPE_SOFTWARE, null); // needed for the blurred glow and clouds
            final float d = context.getResources().getDisplayMetrics().density;
            mDensity = d;
            mTargetX = x;
            mTargetY = y;
            mAccent = MaterialColors.getColor(context,
                    androidx.appcompat.R.attr.colorPrimary, Color.rgb(182, 196, 255));
            mCredit = context.getString(R.string.easter_egg_credit);

            final int width = context.getResources().getDisplayMetrics().widthPixels;
            final int height = context.getResources().getDisplayMetrics().heightPixels;

            // five storm clouds across the top, sliding in from both sides
            final int count = 5;
            mClouds = new float[count][][];
            mCloudX = new float[count];
            mCloudY = new float[count];
            mCloudSide = new int[count];
            for (int c = 0; c < count; c++) {
                final int puffs = 5 + mRandom.nextInt(3);
                mClouds[c] = new float[puffs][3];
                for (int i = 0; i < puffs; i++) {
                    mClouds[c][i][0] = (i - puffs / 2f) * 34 * d + (mRandom.nextFloat() - 0.5f) * 14 * d;
                    mClouds[c][i][1] = (mRandom.nextFloat() - 0.5f) * 26 * d
                            - (i > 0 && i < puffs - 1 ? 14 * d : 0);
                    mClouds[c][i][2] = (30 + mRandom.nextFloat() * 22) * d;
                }
                mCloudX[c] = width * (c + 0.5f) / count + (mRandom.nextFloat() - 0.5f) * 40 * d;
                mCloudY[c] = (40 + mRandom.nextFloat() * 50) * d;
                mCloudSide[c] = c < count / 2 ? -1 : 1;
            }
            mCloud.setMaskFilter(new BlurMaskFilter(10 * d, BlurMaskFilter.Blur.NORMAL));

            for (float[] drop : mDrops) {
                drop[0] = mRandom.nextFloat() * (width + 200 * d) - 100 * d;
                drop[1] = mRandom.nextFloat() * height;
                drop[2] = (14 + mRandom.nextFloat() * 18) * d;
                drop[3] = (900 + mRandom.nextFloat() * 700) * d; // px per second
            }
            mRain.setStyle(Paint.Style.STROKE);
            mRain.setStrokeWidth(1.6f * d);
            mRain.setStrokeCap(Paint.Cap.ROUND);

            // jagged bolt from the cloud base down to the strike point, with a few forks
            float px = x + (mRandom.nextFloat() - 0.5f) * 100 * d;
            final float top = 90 * d;
            mBolt.moveTo(px, top);
            final int steps = Math.max(6, (int) ((y - top) / (50 * d)));
            for (int i = 1; i <= steps; i++) {
                final float t = i / (float) steps;
                final float py = top + (y - top) * t;
                final float target = px + (x - px) * t;
                final float jitter = i == steps ? 0 : (mRandom.nextFloat() - 0.5f) * 70 * d;
                mBolt.lineTo(target + jitter, py);
                if (i > 1 && i < steps - 1 && mRandom.nextFloat() < 0.4f) {
                    final float fx = target + jitter;
                    final float side = mRandom.nextBoolean() ? 1 : -1;
                    mBolt.lineTo(fx + side * 30 * d, py + 25 * d);
                    mBolt.lineTo(fx + side * 55 * d, py + 55 * d);
                    mBolt.moveTo(fx, py);
                }
            }

            mGlow.setStyle(Paint.Style.STROKE);
            mGlow.setStrokeWidth(16 * d);
            mGlow.setStrokeCap(Paint.Cap.ROUND);
            mGlow.setStrokeJoin(Paint.Join.ROUND);
            mGlow.setColor(mAccent);
            mGlow.setMaskFilter(new BlurMaskFilter(14 * d, BlurMaskFilter.Blur.NORMAL));

            mCore.setStyle(Paint.Style.STROKE);
            mCore.setStrokeWidth(4 * d);
            mCore.setStrokeCap(Paint.Cap.ROUND);
            mCore.setStrokeJoin(Paint.Join.ROUND);
            mCore.setColor(Color.WHITE);

            mText.setTextAlign(Paint.Align.CENTER);
            mText.setTextSize(32 * d);
            mText.setFakeBoldText(true);
            mText.setShadowLayer(12 * d, 0, 0, mAccent);
        }

        void setProgress(float progress) {
            mProgress = progress;
            invalidate();
        }

        private static float clamp(float v) {
            return Math.max(0f, Math.min(1f, v));
        }

        /** How bright the lightning is right now (0..1): the main strike and an afterflicker. */
        private float flash(float p) {
            final float main = p < STRIKE ? 0f : clamp(1f - (p - STRIKE) / 0.07f);
            final float second = p < AFTER ? 0f : clamp(0.6f - (p - AFTER) / 0.06f);
            return Math.max(main, second);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            final float p = mProgress;
            final float d = mDensity;
            final float storm = Math.min(clamp(p / 0.12f), clamp((1f - p) / 0.15f));
            final float lit = flash(p);

            // the sky darkens
            canvas.drawColor(Color.argb((int) (170 * storm), 8, 10, 18));

            // rain, falling at a slant the whole time
            final float seconds = p * DURATION / 1000f;
            final int h = getHeight();
            mRain.setColor(Color.argb((int) (140 * storm), 200, 215, 255));
            for (float[] drop : mDrops) {
                final float y = (drop[1] + drop[3] * seconds) % (h + drop[2]) - drop[2];
                final float x = drop[0] - (y - drop[1]) * 0.18f;
                canvas.drawLine(x, y, x - drop[2] * 0.18f, y + drop[2], mRain);
            }

            // clouds slide in, lit from inside when the lightning flashes
            final float slide = 1f - (float) Math.pow(1f - clamp(p / 0.18f), 3);
            final float leave = clamp((p - 0.85f) / 0.15f);
            final int dark = Color.rgb(38, 42, 56);
            final int bright = Color.rgb(170, 180, 215);
            mCloud.setColor(blend(dark, bright, lit));
            mCloud.setAlpha((int) (235 * storm));
            for (int c = 0; c < mClouds.length; c++) {
                final float offscreen = getWidth() * 0.7f * mCloudSide[c];
                final float cx = mCloudX[c] + offscreen * (1f - slide) + offscreen * leave;
                for (float[] puff : mClouds[c]) {
                    canvas.drawCircle(cx + puff[0], mCloudY[c] + puff[1], puff[2], mCloud);
                }
            }

            // white flash over everything when it strikes
            if (lit > 0) {
                canvas.drawColor(Color.argb((int) (150 * lit), 255, 255, 255));
            }

            // the bolt: grows down fast, flickers, then fades
            if (p >= STRIKE - 0.04f) {
                final float grow = clamp((p - (STRIKE - 0.04f)) / 0.04f);
                final float alpha = p < 0.5f ? 1f : clamp(1f - (p - 0.5f) / 0.2f);
                if (alpha > 0) {
                    mPartial.reset();
                    final PathMeasure measure = new PathMeasure(mBolt, false);
                    do {
                        measure.getSegment(0, measure.getLength() * grow, mPartial, true);
                    } while (measure.nextContour());
                    final boolean flicker = p < 0.45f && ((int) (p * 60)) % 4 == 0;
                    final int a = (int) (255 * alpha * (flicker ? 0.5f : 1f));
                    mGlow.setAlpha(a);
                    mCore.setAlpha(a);
                    canvas.drawPath(mPartial, mGlow);
                    canvas.drawPath(mPartial, mCore);
                    // a bright spot where it hits
                    if (grow >= 1f) {
                        mGlow.setStyle(Paint.Style.FILL);
                        canvas.drawCircle(mTargetX, mTargetY, 18 * d * (0.6f + lit), mGlow);
                        mGlow.setStyle(Paint.Style.STROKE);
                    }
                }
            }

            // the credit, under the clouds
            if (p > 0.35f) {
                final float in = clamp((p - 0.35f) / 0.15f);
                final float out = clamp((1f - p) / 0.15f);
                mText.setColor(Color.WHITE);
                mText.setAlpha((int) (255 * in * out));
                canvas.drawText(mCredit, getWidth() / 2f, 190 * d, mText);
            }
        }

        private static int blend(int a, int b, float t) {
            return Color.rgb(
                    (int) (Color.red(a) + (Color.red(b) - Color.red(a)) * t),
                    (int) (Color.green(a) + (Color.green(b) - Color.green(a)) * t),
                    (int) (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t));
        }
    }
}
