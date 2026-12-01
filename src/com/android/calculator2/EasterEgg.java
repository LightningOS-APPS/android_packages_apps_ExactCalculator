/*
 * SPDX-FileCopyrightText: LightningOS
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.calculator2;

import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.Dialog;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.view.Gravity;
import android.view.ViewGroup;
import android.view.animation.OvershootInterpolator;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.google.android.material.color.MaterialColors;

/**
 * LightningOS easter egg: long-press the RAD/DEG pill. A lightning bolt pops in, cycles
 * through colours and credits the author.
 */
final class EasterEgg {
    private EasterEgg() {
    }

    static void show(Activity activity) {
        final float density = activity.getResources().getDisplayMetrics().density;
        final Dialog dialog = new Dialog(activity);

        final ImageView bolt = new ImageView(activity);
        bolt.setImageResource(R.drawable.ic_lightning_bolt);
        final int size = (int) (160 * density);
        bolt.setLayoutParams(new LinearLayout.LayoutParams(size, size));

        final TextView title = new TextView(activity);
        title.setText(R.string.easter_egg_title);
        title.setTextSize(28);
        title.setGravity(Gravity.CENTER);
        title.setTextColor(MaterialColors.getColor(activity,
                com.google.android.material.R.attr.colorOnSurface, Color.WHITE));

        final TextView credit = new TextView(activity);
        credit.setText(R.string.easter_egg_credit);
        credit.setTextSize(18);
        credit.setGravity(Gravity.CENTER);
        credit.setPadding(0, (int) (8 * density), 0, 0);
        credit.setTextColor(MaterialColors.getColor(activity,
                androidx.appcompat.R.attr.colorPrimary, Color.WHITE));

        final LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        final int pad = (int) (40 * density);
        root.setPadding(pad, pad, pad, pad);
        root.addView(bolt);
        root.addView(title);
        root.addView(credit);
        root.setOnClickListener(v -> dialog.dismiss());

        dialog.setContentView(root);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(MaterialColors.getColor(
                    activity, com.google.android.material.R.attr.colorSurfaceContainerHigh,
                    Color.BLACK)));
            dialog.getWindow().setLayout(ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
        }

        // Pop in, wobble, and cycle the bolt through the rainbow
        bolt.setScaleX(0f);
        bolt.setScaleY(0f);
        bolt.animate().scaleX(1f).scaleY(1f).setDuration(600)
                .setInterpolator(new OvershootInterpolator(3f)).start();
        final ObjectAnimator wobble = ObjectAnimator.ofFloat(bolt, "rotation", -8f, 8f);
        wobble.setDuration(700);
        wobble.setRepeatMode(ValueAnimator.REVERSE);
        wobble.setRepeatCount(ValueAnimator.INFINITE);
        wobble.start();
        final ValueAnimator hue = ValueAnimator.ofFloat(0f, 360f);
        hue.setDuration(3000);
        hue.setRepeatCount(ValueAnimator.INFINITE);
        hue.addUpdateListener(a -> bolt.setColorFilter(Color.HSVToColor(
                new float[] {(float) a.getAnimatedValue(), 0.6f, 1f})));
        hue.start();
        dialog.setOnDismissListener(d -> {
            wobble.cancel();
            hue.cancel();
        });
        dialog.show();
    }
}
