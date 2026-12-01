/*
 * SPDX-FileCopyrightText: LightningOS
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.calculator2;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Context;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.LinearGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.media.MediaPlayer;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.LinearInterpolator;
import android.view.animation.OvershootInterpolator;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.color.MaterialColors;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * LightningOS easter egg: a storm. The screen darkens, clouds roll in and it rains. A branching
 * bolt steps down from the clouds and strikes the key nearest the finger; the sky flashes twice,
 * the keys jolt out in a shockwave and the struck key is scorched and catches fire. The rain puts
 * the fire out, it smokes, and the storm clears.
 */
final class EasterEgg {
    private static boolean sPlaying;

    private EasterEgg() {
    }

    /** Strikes the key nearest a point in screen coordinates. */
    static void strike(Activity activity, float x, float y) {
        if (sPlaying) {
            return;
        }
        final View key = nearestKey(activity, x, y);
        final RectF target = new RectF(x - 1, y - 1, x + 1, y + 1);
        if (key != null) {
            final int[] loc = new int[2];
            key.getLocationOnScreen(loc);
            target.set(loc[0], loc[1], loc[0] + key.getWidth(), loc[1] + key.getHeight());
        }
        sPlaying = true;

        final ViewGroup decor = (ViewGroup) activity.getWindow().getDecorView();
        final StormView storm = new StormView(activity, target);
        decor.addView(storm, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        final ValueAnimator anim = ValueAnimator.ofFloat(0f, 1f);
        anim.setDuration(StormView.DURATION);
        anim.setInterpolator(new LinearInterpolator());
        anim.addUpdateListener(a -> storm.setProgress((float) a.getAnimatedValue()));
        anim.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                decor.removeView(storm);
                sPlaying = false;
            }
        });
        anim.start();
        playSound(activity);

        // when the bolt lands: shockwave through the keys and a thunder buzz
        storm.postDelayed(() -> {
            shockwave(activity, target.centerX(), target.centerY(), key);
            storm.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
        }, (long) (StormView.DURATION * StormView.STRIKE));
    }

    /** Rain, the thunder crack and rumble, fire crackle and the hiss as it goes out. */
    private static void playSound(Activity activity) {
        try {
            final MediaPlayer player = MediaPlayer.create(activity, R.raw.storm);
            if (player != null) {
                player.setOnCompletionListener(MediaPlayer::release);
                player.start();
            }
        } catch (Exception ignored) {
            // no sound is fine
        }
    }

    /** Strikes the middle of the keypad. */
    static void strike(Activity activity) {
        final View pad = activity.findViewById(R.id.input_pad);
        if (pad != null) {
            final int[] loc = new int[2];
            pad.getLocationOnScreen(loc);
            strike(activity, loc[0] + pad.getWidth() / 2f, loc[1] + pad.getHeight() / 2f);
        }
    }

    private static List<View> keys(Activity activity) {
        final List<View> keys = new ArrayList<>();
        for (int id : new int[] {R.id.advanced_pad, R.id.input_pad}) {
            final View pad = activity.findViewById(id);
            if (pad instanceof ViewGroup) {
                final ViewGroup group = (ViewGroup) pad;
                for (int i = 0; i < group.getChildCount(); i++) {
                    final View key = group.getChildAt(i);
                    if (key instanceof MaterialButton && key.isShown() && key.getHeight() > 0
                            && key.getAlpha() > 0.5f) {
                        keys.add(key);
                    }
                }
            }
        }
        return keys;
    }

    private static View nearestKey(Activity activity, float x, float y) {
        View best = null;
        double bestDistance = Double.MAX_VALUE;
        final int[] loc = new int[2];
        for (View key : keys(activity)) {
            key.getLocationOnScreen(loc);
            final double d = Math.hypot(loc[0] + key.getWidth() / 2f - x,
                    loc[1] + key.getHeight() / 2f - y);
            if (d < bestDistance) {
                bestDistance = d;
                best = key;
            }
        }
        return best;
    }

    private static void shockwave(Activity activity, float x, float y, View struck) {
        final float density = activity.getResources().getDisplayMetrics().density;
        final int[] loc = new int[2];
        for (View key : keys(activity)) {
            key.getLocationOnScreen(loc);
            final float dx = loc[0] + key.getWidth() / 2f - x;
            final float dy = loc[1] + key.getHeight() / 2f - y;
            final float distance = Math.max((float) Math.hypot(dx, dy), 1f);
            key.animate().cancel();
            if (key == struck) {
                // the struck key gets slammed down
                key.animate().scaleX(0.82f).scaleY(0.82f).translationY(6 * density)
                        .setStartDelay(0).setDuration(90)
                        .withEndAction(() -> key.animate().scaleX(1f).scaleY(1f)
                                .translationY(0f).setDuration(600)
                                .setInterpolator(new OvershootInterpolator(4f)).start())
                        .start();
                continue;
            }
            final long delay = (long) (distance / density * 1.1f);
            final float push = 14 * density / Math.max(1f, distance / (70 * density));
            key.animate()
                    .translationX(dx / distance * push)
                    .translationY(dy / distance * push)
                    .rotation((dx > 0 ? 1 : -1) * Math.min(8f, push / density))
                    .setStartDelay(delay).setDuration(110)
                    .setInterpolator(new DecelerateInterpolator())
                    .withEndAction(() -> key.animate()
                            .translationX(0f).translationY(0f).rotation(0f)
                            .setStartDelay(0).setDuration(450)
                            .setInterpolator(new OvershootInterpolator(3f))
                            .start())
                    .start();
        }
    }

    /** Draws the whole storm. */
    @SuppressLint("ViewConstructor")
    private static final class StormView extends View {
        static final long DURATION = 5200;
        static final float LEADER = 0.12f;   // the bolt starts stepping down
        static final float STRIKE = 0.17f;   // it connects: return stroke, fire
        static final float AFTER = 0.23f;    // second flicker
        static final float DOUSE = 0.62f;    // heavy rain starts putting the fire out
        static final float OUT = 0.82f;      // fire is out, only smoke

        private final float mDensity;
        private final Random mRandom = new Random();
        private final RectF mTarget;
        private final int mAccent;
        private float mProgress;
        private float mLastProgress;

        // bolt: main channel and branches as point lists {x, y}, with the step at which they appear
        private final List<float[][]> mChannels = new ArrayList<>();
        private final List<Float> mChannelStart = new ArrayList<>();
        private final List<Float> mChannelWidth = new ArrayList<>();
        private final Paint mBolt = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final BlurMaskFilter mWideBlur;
        private final BlurMaskFilter mNarrowBlur;

        // clouds
        private final float[][][] mClouds;
        private final float[] mCloudX;
        private final float[] mCloudY;
        private final int[] mCloudSide;
        private final Paint mCloud = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint mOvercast = new Paint();
        private float mOvercastHeight;

        // rain: {x, y, length, speed, floor, depth}
        private final float[][] mDrops = new float[200][6];
        private final Paint mRain = new Paint(Paint.ANTI_ALIAS_FLAG);

        // fire, embers and smoke particles: {x, y, vx, vy, age, life, size, kind}
        private static final int FLAME = 0;
        private static final int EMBER = 1;
        private static final int SMOKE = 2;
        private final List<float[]> mParticles = new ArrayList<>();
        private float mFlameDebt;
        private final RectF mOval = new RectF();
        private final Paint mFire = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint mFlame = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint mSmoke = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint mScorch = new Paint(Paint.ANTI_ALIAS_FLAG);

        StormView(Context context, RectF target) {
            super(context);
            setLayerType(LAYER_TYPE_SOFTWARE, null); // blurred glows and additive fire
            final float d = context.getResources().getDisplayMetrics().density;
            mDensity = d;
            mTarget = target;
            mAccent = MaterialColors.getColor(context,
                    androidx.appcompat.R.attr.colorPrimary, Color.rgb(182, 196, 255));
            final int width = context.getResources().getDisplayMetrics().widthPixels;
            final int height = context.getResources().getDisplayMetrics().heightPixels;

            // storm clouds in two rows across the top, sliding in from both sides
            final int count = 10;
            mClouds = new float[count][][];
            mCloudX = new float[count];
            mCloudY = new float[count];
            mCloudSide = new int[count];
            for (int c = 0; c < count; c++) {
                final int puffs = 6 + mRandom.nextInt(3);
                mClouds[c] = new float[puffs][3];
                for (int i = 0; i < puffs; i++) {
                    mClouds[c][i][0] = (i - puffs / 2f) * 30 * d + (mRandom.nextFloat() - 0.5f) * 14 * d;
                    mClouds[c][i][1] = (mRandom.nextFloat() - 0.5f) * 24 * d
                            - (i > 0 && i < puffs - 1 ? 16 * d : 0);
                    mClouds[c][i][2] = (28 + mRandom.nextFloat() * 24) * d;
                }
                final int row = c % 2;
                final int col = c / 2;
                mCloudX[c] = width * (col + 0.5f + row * 0.5f) / (count / 2f)
                        + (mRandom.nextFloat() - 0.5f) * 30 * d;
                mCloudY[c] = (row == 0 ? 30 : 85) * d + (mRandom.nextFloat() - 0.5f) * 20 * d;
                mCloudSide[c] = mCloudX[c] < width / 2f ? -1 : 1;
            }
            mCloud.setMaskFilter(new BlurMaskFilter(14 * d, BlurMaskFilter.Blur.NORMAL));
            mOvercastHeight = 150 * d;

            for (float[] drop : mDrops) {
                drop[0] = mRandom.nextFloat() * (width + 240 * d) - 120 * d;
                drop[1] = mRandom.nextFloat() * height;
                drop[2] = (12 + mRandom.nextFloat() * 20) * d;
                drop[3] = (1000 + mRandom.nextFloat() * 800) * d;
                drop[4] = height * (0.45f + mRandom.nextFloat() * 0.55f); // where it lands
                drop[5] = 0.35f + mRandom.nextFloat() * 0.65f;            // near or far
            }
            mRain.setStyle(Paint.Style.STROKE);
            mRain.setStrokeCap(Paint.Cap.ROUND);

            // the bolt: a jagged main channel from the cloud base to the top of the key,
            // and branches splitting off it that taper away
            final float startX = target.centerX() + (mRandom.nextFloat() - 0.5f) * 140 * d;
            final float startY = 100 * d;
            final List<float[]> main = new ArrayList<>();
            main.add(new float[] {startX, startY});
            main.add(new float[] {target.centerX(), target.top + 4 * d});
            displace(main, 0, 1, 60 * d, 7);
            addChannel(main, 0f, 1f);
            final int branches = 3 + mRandom.nextInt(3);
            for (int b = 0; b < branches; b++) {
                final int at = 2 + mRandom.nextInt(Math.max(1, main.size() / 2));
                final float[] from = main.get(Math.min(at, main.size() - 2));
                final float side = mRandom.nextBoolean() ? 1 : -1;
                final float len = (50 + mRandom.nextFloat() * 90) * d;
                final List<float[]> branch = new ArrayList<>();
                branch.add(from);
                branch.add(new float[] {from[0] + side * len * 0.7f, from[1] + len});
                displace(branch, 0, 1, 22 * d, 5);
                addChannel(branch, at / (float) main.size(), 0.45f);
            }
            mBolt.setStyle(Paint.Style.STROKE);
            mBolt.setStrokeCap(Paint.Cap.ROUND);
            mBolt.setStrokeJoin(Paint.Join.ROUND);
            mWideBlur = new BlurMaskFilter(22 * d, BlurMaskFilter.Blur.NORMAL);
            mNarrowBlur = new BlurMaskFilter(6 * d, BlurMaskFilter.Blur.NORMAL);

            mFire.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.ADD));
            mSmoke.setMaskFilter(new BlurMaskFilter(8 * d, BlurMaskFilter.Blur.NORMAL));
            mScorch.setMaskFilter(new BlurMaskFilter(10 * d, BlurMaskFilter.Blur.NORMAL));
        }

        /** Midpoint displacement: makes a straight line jagged like real lightning. */
        private void displace(List<float[]> pts, int a, int b, float amount, int depth) {
            if (depth == 0) {
                return;
            }
            final float[] p1 = pts.get(a);
            final float[] p2 = pts.get(b);
            final float[] mid = {
                    (p1[0] + p2[0]) / 2 + (mRandom.nextFloat() - 0.5f) * amount,
                    (p1[1] + p2[1]) / 2 + (mRandom.nextFloat() - 0.5f) * amount * 0.3f,
            };
            pts.add(b, mid);
            displace(pts, b, b + 1, amount / 2, depth - 1);
            displace(pts, a, b, amount / 2, depth - 1);
        }

        private void addChannel(List<float[]> pts, float start, float width) {
            mChannels.add(pts.toArray(new float[0][]));
            mChannelStart.add(start);
            mChannelWidth.add(width);
        }

        void setProgress(float progress) {
            mLastProgress = mProgress;
            mProgress = progress;
            invalidate();
        }

        private static float clamp(float v) {
            return Math.max(0f, Math.min(1f, v));
        }

        private float flash(float p) {
            final float main = p < STRIKE ? 0f : clamp(1f - (p - STRIKE) / 0.05f);
            final float second = p < AFTER ? 0f : clamp(0.7f - (p - AFTER) / 0.04f);
            return Math.max(main, second);
        }

        /** How strongly the key is burning (0..1). */
        private float fire(float p) {
            if (p < STRIKE) return 0f;
            final float ignite = clamp((p - STRIKE) / 0.04f);
            final float douse = 1f - clamp((p - DOUSE) / (OUT - DOUSE));
            return ignite * douse;
        }

        @Override
        protected void onDraw(Canvas canvas) {
            final float p = mProgress;
            final float d = mDensity;
            final float dt = Math.max(0f, Math.min(0.05f, (p - mLastProgress) * DURATION / 1000f));
            final float storm = Math.min(clamp(p / 0.1f), clamp((1f - p) / 0.12f));
            final float lit = flash(p);
            final float burn = fire(p);

            // the sky darkens
            canvas.drawColor(Color.argb((int) (180 * storm), 6, 8, 16));

            // the struck key: scorched, glowing orange underneath while it burns
            if (p >= STRIKE) {
                final float scorch = clamp((p - STRIKE) / 0.03f) * clamp((1f - p) / 0.12f);
                mScorch.setColor(Color.argb((int) (200 * scorch), 25, 12, 6));
                canvas.drawRoundRect(mTarget, 28 * d, 28 * d, mScorch);
                if (burn > 0) {
                    mScorch.setColor(Color.argb((int) (110 * burn), 255, 90, 20));
                    final RectF glow = new RectF(mTarget);
                    glow.inset(mTarget.width() * 0.2f, mTarget.height() * 0.25f);
                    glow.offset(0, -mTarget.height() * 0.15f);
                    canvas.drawOval(glow, mScorch);
                }
            }

            updateParticles(dt, burn, p);
            drawParticles(canvas, SMOKE);

            // rain, heavier while it puts the fire out
            final float heavy = 1f + clamp((p - DOUSE + 0.1f) / 0.1f) * (1f - clamp((p - 0.9f) / 0.1f));
            final float seconds = p * DURATION / 1000f;
            final int h = getHeight();
            mRain.setStrokeWidth(1.4f * d * heavy);
            mRain.setColor(Color.rgb(200, 215, 255));
            final int drops = (int) (mDrops.length * Math.min(1f, 0.55f * heavy));
            final int rainAlpha = (int) (120 * storm * Math.min(heavy, 1.6f));
            for (int i = 0; i < drops; i++) {
                final float[] drop = mDrops[i];
                final float cycle = drop[4] + drop[2];
                final float pos = (drop[1] + drop[3] * seconds) % cycle - drop[2];
                final float x = drop[0] - pos * 0.18f;
                mRain.setAlpha((int) (rainAlpha * drop[5]));
                if (pos > drop[4] - drop[3] * 0.05f) {
                    // the last 50 ms: a small splash where it hit
                    final float s = 3 * d * drop[5];
                    final float fx = drop[0] - drop[4] * 0.18f;
                    canvas.drawLine(fx, drop[4], fx - s, drop[4] - s, mRain);
                    canvas.drawLine(fx, drop[4], fx + s, drop[4] - s, mRain);
                } else {
                    canvas.drawLine(x, pos, x - drop[2] * 0.18f * drop[5],
                            pos + drop[2] * drop[5], mRain);
                }
            }

            drawParticles(canvas, FLAME);
            drawParticles(canvas, EMBER);

            // clouds, lit from inside by the lightning
            final float slide = 1f - (float) Math.pow(1f - clamp(p / 0.14f), 3);
            final float leave = clamp((p - 0.86f) / 0.14f);
            final float sky = storm * Math.min(slide, 1f - leave);
            // a dark overcast band behind them
            mOvercast.setShader(new LinearGradient(0, 0, 0, mOvercastHeight,
                    blend(Color.rgb(16, 18, 26), Color.rgb(120, 128, 160), lit * 0.6f),
                    Color.TRANSPARENT, Shader.TileMode.CLAMP));
            mOvercast.setAlpha((int) (255 * sky));
            canvas.drawRect(0, 0, getWidth(), mOvercastHeight, mOvercast);
            for (int c = 0; c < mClouds.length; c++) {
                final float off = getWidth() * 0.8f * mCloudSide[c];
                final float cx = mCloudX[c] + off * (1f - slide) + off * leave;
                // darker underside first, then the lighter body slightly above it
                mCloud.setColor(blend(Color.rgb(22, 24, 34), Color.rgb(150, 158, 190), lit));
                mCloud.setAlpha((int) (235 * storm));
                for (float[] puff : mClouds[c]) {
                    canvas.drawCircle(cx + puff[0], mCloudY[c] + puff[1] + 8 * d, puff[2], mCloud);
                }
                mCloud.setColor(blend(Color.rgb(52, 56, 72), Color.rgb(210, 216, 240), lit));
                mCloud.setAlpha((int) (215 * storm));
                for (float[] puff : mClouds[c]) {
                    canvas.drawCircle(cx + puff[0], mCloudY[c] + puff[1] - 4 * d, puff[2] * 0.85f,
                            mCloud);
                }
            }

            // the flash
            if (lit > 0) {
                canvas.drawColor(Color.argb((int) (170 * lit), 235, 240, 255));
            }

            drawBolt(canvas, p);

        }

        private void drawBolt(Canvas canvas, float p) {
            if (p < LEADER) {
                return;
            }
            // the leader steps down in jerky jumps, then the return stroke lights it fully
            final float grow = p >= STRIKE ? 1f
                    : (float) Math.floor(clamp((p - LEADER) / (STRIKE - LEADER)) * 7) / 7f;
            final float fade = p < 0.4f ? 1f : clamp(1f - (p - 0.4f) / 0.16f);
            if (fade <= 0) {
                return;
            }
            final boolean flicker = p > STRIKE && p < 0.36f && ((int) (p * 70)) % 5 == 0;
            final float strength = (p < STRIKE ? 0.55f : 1f) * fade * (flicker ? 0.35f : 1f);
            final float d = mDensity;

            for (int c = 0; c < mChannels.size(); c++) {
                final float[][] pts = mChannels.get(c);
                final float start = mChannelStart.get(c);
                final float width = mChannelWidth.get(c);
                final float local = clamp((grow - start) / Math.max(0.01f, 1f - start));
                if (local <= 0) {
                    continue;
                }
                final int last = Math.max(1, (int) ((pts.length - 1) * local));
                // glows: one blurred path each (much cheaper than per-segment blurs)
                final Path path = new Path();
                path.moveTo(pts[0][0], pts[0][1]);
                for (int i = 1; i <= last; i++) {
                    path.lineTo(pts[i][0], pts[i][1]);
                }
                final float boost = p >= STRIKE ? 1.2f : 0.8f;
                mBolt.setColor(mAccent);
                mBolt.setMaskFilter(mWideBlur);
                mBolt.setStrokeWidth(26 * d * width * boost);
                mBolt.setAlpha((int) (140 * strength));
                canvas.drawPath(path, mBolt);
                mBolt.setMaskFilter(mNarrowBlur);
                mBolt.setStrokeWidth(9 * d * width * boost);
                mBolt.setAlpha((int) (255 * strength));
                canvas.drawPath(path, mBolt);
                // white-hot core, tapering towards the tip
                mBolt.setMaskFilter(null);
                mBolt.setColor(Color.WHITE);
                mBolt.setAlpha((int) (255 * strength));
                for (int i = 0; i < last; i++) {
                    final float taper = 1f - i / (float) pts.length * 0.6f;
                    mBolt.setStrokeWidth(3.2f * d * width * taper * boost);
                    canvas.drawLine(pts[i][0], pts[i][1], pts[i + 1][0], pts[i + 1][1], mBolt);
                }
            }
            mBolt.setMaskFilter(null);
        }

        private void spawn(int kind, float x, float y) {
            final float d = mDensity;
            final float[] q = new float[8];
            q[0] = x;
            q[1] = y;
            q[7] = kind;
            switch (kind) {
                case FLAME:
                    q[2] = (mRandom.nextFloat() - 0.5f) * 30 * d;
                    q[3] = -(45 + mRandom.nextFloat() * 70) * d;
                    q[5] = 0.35f + mRandom.nextFloat() * 0.35f;
                    q[6] = (7 + mRandom.nextFloat() * 8) * d;
                    break;
                case EMBER:
                    q[2] = (mRandom.nextFloat() - 0.5f) * 160 * d;
                    q[3] = -(120 + mRandom.nextFloat() * 160) * d;
                    q[5] = 0.6f + mRandom.nextFloat() * 0.6f;
                    q[6] = (1.5f + mRandom.nextFloat() * 2) * d;
                    break;
                default:
                    q[2] = (mRandom.nextFloat() - 0.5f) * 30 * d;
                    q[3] = -(40 + mRandom.nextFloat() * 50) * d;
                    q[5] = 1.2f + mRandom.nextFloat() * 0.8f;
                    q[6] = (12 + mRandom.nextFloat() * 10) * d;
            }
            mParticles.add(q);
        }

        private void updateParticles(float dt, float burn, float p) {
            final float d = mDensity;
            final float baseY = mTarget.top + mTarget.height() * 0.45f;
            // flames and sparks while burning; more smoke as the rain wins
            mFlameDebt += burn * 140 * dt; // about 140 flames a second at full burn
            final int flames = (int) mFlameDebt;
            mFlameDebt -= flames;
            for (int i = 0; i < flames; i++) {
                spawn(FLAME, mTarget.centerX() + (mRandom.nextFloat() - 0.5f) * mTarget.width() * 0.7f,
                        baseY + (mRandom.nextFloat() - 0.5f) * 10 * d);
            }
            if (burn > 0 && mRandom.nextFloat() < burn * dt * 25) {
                spawn(EMBER, mTarget.centerX() + (mRandom.nextFloat() - 0.5f) * mTarget.width() * 0.5f,
                        baseY);
            }
            if (p > STRIKE + 0.03f && p < 0.95f) {
                final float smokeRate = (0.3f + (p > DOUSE ? 2.2f : 0f) * (1f - burn)) * dt * 30;
                if (mRandom.nextFloat() < smokeRate) {
                    spawn(SMOKE, mTarget.centerX() + (mRandom.nextFloat() - 0.5f) * mTarget.width() * 0.6f,
                            mTarget.top);
                }
            }
            for (int i = mParticles.size() - 1; i >= 0; i--) {
                final float[] q = mParticles.get(i);
                q[4] += dt;
                if (q[4] >= q[5]) {
                    mParticles.remove(i);
                    continue;
                }
                q[0] += q[2] * dt;
                q[1] += q[3] * dt;
                if (q[7] == FLAME) {
                    q[2] += (mTarget.centerX() - q[0]) * 2f * dt; // flames lick towards the middle
                    q[0] += (mRandom.nextFloat() - 0.5f) * 3 * d;
                } else if (q[7] == EMBER) {
                    q[3] += 140 * d * dt; // sparks arc back down
                } else {
                    q[6] += 18 * d * dt; // smoke spreads
                    q[2] += 20 * d * dt; // and drifts with the wind
                }
            }
        }

        private void drawParticles(Canvas canvas, int kind) {
            for (float[] q : mParticles) {
                if (q[7] != kind) {
                    continue;
                }
                final float t = q[4] / q[5];
                if (kind == SMOKE) {
                    mSmoke.setColor(Color.argb((int) (90 * (1f - t)), 70, 70, 76));
                    canvas.drawCircle(q[0], q[1], q[6], mSmoke);
                } else if (kind == EMBER) {
                    mFire.setColor(Color.argb((int) (255 * (1f - t)), 255, 200, 90));
                    canvas.drawCircle(q[0], q[1], q[6], mFire);
                } else {
                    // teardrop flame: orange-yellow at the base, then orange, then dark red smoke
                    final int color = t < 0.3f
                            ? blend(Color.rgb(255, 205, 90), Color.rgb(255, 130, 30), t / 0.3f)
                            : blend(Color.rgb(255, 130, 30), Color.rgb(150, 35, 12), (t - 0.3f) / 0.7f);
                    final float size = q[6] * (1f - t * 0.55f);
                    mOval.set(q[0] - size * 0.42f, q[1] - size * 1.1f,
                            q[0] + size * 0.42f, q[1] + size * 0.45f);
                    mFlame.setColor(color);
                    mFlame.setAlpha((int) (150 * (1f - t)));
                    canvas.drawOval(mOval, mFlame);
                    // a faint additive glow only near the base, so it never washes out white
                    if (t < 0.35f) {
                        mFire.setColor(Color.rgb(255, 120, 30));
                        mFire.setAlpha((int) (40 * (1f - t / 0.35f)));
                        canvas.drawCircle(q[0], q[1], size * 0.8f, mFire);
                    }
                }
            }
        }

        private static int blend(int a, int b, float t) {
            t = clamp(t);
            return Color.rgb(
                    (int) (Color.red(a) + (Color.red(b) - Color.red(a)) * t),
                    (int) (Color.green(a) + (Color.green(b) - Color.green(a)) * t),
                    (int) (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t));
        }
    }
}
