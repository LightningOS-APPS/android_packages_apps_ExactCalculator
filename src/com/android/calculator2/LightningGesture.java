/*
 * SPDX-FileCopyrightText: LightningOS
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.calculator2;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Rect;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;

import java.util.ArrayList;
import java.util.List;

/**
 * LightningOS easter egg: draw a lightning bolt (a zig-zag going down, like ⚡) across the
 * keypad. The screen flashes and RGB mode toggles. Only watches touches; never consumes them.
 */
final class LightningGesture {
    private final Activity mActivity;
    private final List<float[]> mPoints = new ArrayList<>();
    private boolean mTracking;

    LightningGesture(Activity activity) {
        mActivity = activity;
    }

    /** Call from dispatchTouchEvent before passing the event on. */
    void onTouch(MotionEvent event) {
        final View pad = mActivity.findViewById(R.id.input_pad);
        if (pad == null || !pad.isShown()) {
            return;
        }
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                final Rect bounds = new Rect();
                pad.getGlobalVisibleRect(bounds);
                mTracking = bounds.contains((int) event.getRawX(), (int) event.getRawY());
                mPoints.clear();
                if (mTracking) {
                    mPoints.add(new float[] {event.getRawX(), event.getRawY()});
                }
                break;
            case MotionEvent.ACTION_MOVE:
                if (mTracking) {
                    mPoints.add(new float[] {event.getRawX(), event.getRawY()});
                }
                break;
            case MotionEvent.ACTION_POINTER_DOWN:
            case MotionEvent.ACTION_CANCEL:
                mTracking = false;
                break;
            case MotionEvent.ACTION_UP:
                if (mTracking) {
                    mPoints.add(new float[] {event.getRawX(), event.getRawY()});
                    if (isLightning(pad.getWidth(), pad.getHeight())) {
                        strike(pad);
                    }
                }
                mTracking = false;
                break;
        }
    }

    /**
     * A bolt: travels down at least 40% of the keypad, never climbs much, and swings
     * sideways at least three times (for example left, right, left), each swing a fair size.
     */
    private boolean isLightning(int width, int height) {
        if (mPoints.size() < 6 || width == 0 || height == 0) {
            return false;
        }
        final float startY = mPoints.get(0)[1];
        final float endY = mPoints.get(mPoints.size() - 1)[1];
        if (endY - startY < height * 0.4f) {
            return false;
        }

        final float swing = width * 0.12f;
        int segments = 0;
        int direction = 0;
        float extremeX = mPoints.get(0)[0];
        float lowestY = startY;
        for (float[] p : mPoints) {
            // going back up by more than 15% of the keypad isn't a bolt
            if (p[1] < lowestY - height * 0.15f) {
                return false;
            }
            lowestY = Math.max(lowestY, p[1]);

            final float dx = p[0] - extremeX;
            if (direction >= 0 && dx < -swing) {
                direction = -1;
                segments++;
                extremeX = p[0];
            } else if (direction <= 0 && dx > swing) {
                direction = 1;
                segments++;
                extremeX = p[0];
            } else if ((direction < 0 && p[0] < extremeX) || (direction > 0 && p[0] > extremeX)) {
                extremeX = p[0]; // still swinging the same way
            }
        }
        return segments >= 3;
    }

    private void strike(View pad) {
        pad.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);

        // a quick white flash over the whole screen
        final ViewGroup decor = (ViewGroup) mActivity.getWindow().getDecorView();
        final View flash = new View(mActivity);
        flash.setBackgroundColor(Color.WHITE);
        flash.setAlpha(0.85f);
        decor.addView(flash, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        flash.animate().alpha(0f).setDuration(450)
                .withEndAction(() -> decor.removeView(flash)).start();

        EasterEgg.toggle(mActivity);
    }
}
