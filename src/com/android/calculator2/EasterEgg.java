/*
 * SPDX-FileCopyrightText: LightningOS
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.calculator2;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.LinearInterpolator;
import android.widget.TextView;
import android.widget.Toast;

import com.google.android.material.button.MaterialButton;

import java.util.ArrayList;
import java.util.List;

/**
 * LightningOS easter egg: long-press the RAD/DEG pill for RGB mode. Every key cycles through
 * the rainbow in a wave across the keypad, like an RGB keyboard. Long-press again to stop.
 */
final class EasterEgg {
    private static ValueAnimator sAnimator;

    private static final class Key {
        final MaterialButton button;
        final ColorStateList background;
        final ColorStateList text;
        final ColorStateList icon;
        final float offset;

        Key(MaterialButton button, float offset) {
            this.button = button;
            this.background = button.getBackgroundTintList();
            this.text = button.getTextColors();
            this.icon = button.getIconTint();
            this.offset = offset;
        }
    }

    private EasterEgg() {
    }

    static boolean isOn() {
        return sAnimator != null;
    }

    static void toggle(Activity activity) {
        if (isOn()) {
            stop();
            return;
        }
        final List<Key> keys = new ArrayList<>();
        collect(activity.findViewById(R.id.advanced_pad), keys);
        collect(activity.findViewById(R.id.input_pad), keys);
        if (keys.isEmpty()) {
            return;
        }
        final TextView result = activity.findViewById(R.id.result);
        final ColorStateList resultColor = result != null ? result.getTextColors() : null;

        final int dark = Color.rgb(20, 20, 26);
        sAnimator = ValueAnimator.ofFloat(0f, 360f);
        sAnimator.setDuration(4000);
        sAnimator.setRepeatCount(ValueAnimator.INFINITE);
        sAnimator.setInterpolator(new LinearInterpolator());
        sAnimator.addUpdateListener(a -> {
            final float t = (float) a.getAnimatedValue();
            for (Key key : keys) {
                final int color = Color.HSVToColor(
                        new float[] {(t + key.offset) % 360f, 0.6f, 0.95f});
                key.button.setBackgroundTintList(ColorStateList.valueOf(color));
                key.button.setTextColor(dark);
                key.button.setIconTint(ColorStateList.valueOf(dark));
            }
            if (result != null) {
                result.setTextColor(Color.HSVToColor(new float[] {t % 360f, 0.55f, 1f}));
            }
        });
        sAnimator.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override
            public void onAnimationCancel(android.animation.Animator animation) {
                for (Key key : keys) {
                    key.button.setBackgroundTintList(key.background);
                    key.button.setTextColor(key.text);
                    key.button.setIconTint(key.icon);
                }
                if (result != null && resultColor != null) {
                    result.setTextColor(resultColor);
                }
            }
        });
        sAnimator.start();
        Toast.makeText(activity, R.string.easter_egg_credit, Toast.LENGTH_SHORT).show();
    }

    /** Stops RGB mode and puts the normal colours back. */
    static void stop() {
        if (sAnimator != null) {
            final ValueAnimator animator = sAnimator;
            sAnimator = null;
            animator.cancel();
        }
    }

    /** Finds every key; the wave runs diagonally across the keypad. */
    private static void collect(View view, List<Key> keys) {
        if (view instanceof MaterialButton) {
            final int[] location = new int[2];
            view.getLocationOnScreen(location);
            final float density = view.getResources().getDisplayMetrics().density;
            keys.add(new Key((MaterialButton) view,
                    (location[0] + location[1]) / density * 0.6f));
        } else if (view instanceof ViewGroup) {
            final ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                collect(group.getChildAt(i), keys);
            }
        }
    }
}
