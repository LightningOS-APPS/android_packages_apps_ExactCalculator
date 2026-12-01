/*
 * SPDX-FileCopyrightText: LightningOS
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.calculator2;

import android.app.Activity;
import android.content.res.Configuration;
import android.view.View;

import androidx.constraintlayout.motion.widget.MotionLayout;
import androidx.constraintlayout.widget.ConstraintSet;
import androidx.constraintlayout.widget.Guideline;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.shape.RelativeCornerSize;
import com.google.android.material.shape.ShapeAppearanceModel;

/** LightningOS: Material 3 Expressive keypad shapes and the collapsible scientific rows. */
final class LightningUi {
    private static final String PREFS = "lightning";
    private static final String KEY_FUNCTIONS = "functions_expanded";

    // Portrait height shares: display, scientific pad, number pad (must add up to 1)
    private static final float[] COLLAPSED = {0.36f, 0.09f, 0.55f};
    private static final float[] EXPANDED = {0.31f, 0.22f, 0.47f};

    // Keys on the second and third scientific rows
    private static final int[] FOLDING_KEYS = {
            R.id.toggle_mode, R.id.fun_sin, R.id.fun_arcsin, R.id.fun_cos, R.id.fun_arccos,
            R.id.fun_tan, R.id.fun_arctan, R.id.toggle_inv, R.id.const_e, R.id.fun_ln,
            R.id.fun_exp, R.id.fun_log, R.id.fun_10pow,
    };

    private LightningUi() {
    }

    private static ShapeAppearanceModel rounded(float fraction) {
        return ShapeAppearanceModel.builder()
                .setAllCornerSizes(new RelativeCornerSize(fraction))
                .build();
    }

    private static void shape(Activity activity, int id, ShapeAppearanceModel model) {
        final View view = activity.findViewById(id);
        if (view instanceof MaterialButton) {
            ((MaterialButton) view).setShapeAppearanceModel(model);
        }
    }

    /** Numbers and actions are rounded squares, operators stay round, = gets an odd corner. */
    static void styleKeypad(Activity activity) {
        final ShapeAppearanceModel square = rounded(0.3f);
        final int[] squares = {
                R.id.digit_0, R.id.digit_1, R.id.digit_2, R.id.digit_3, R.id.digit_4,
                R.id.digit_5, R.id.digit_6, R.id.digit_7, R.id.digit_8, R.id.digit_9,
                R.id.dec_point, R.id.del, R.id.clr, R.id.paren, R.id.op_pct,
        };
        for (int id : squares) {
            shape(activity, id, square);
        }
        // keep labels like AC on one line when the keys get taller and narrower
        for (int id : new int[] {R.id.clr, R.id.paren, R.id.toggle_mode, R.id.toggle_inv}) {
            final View view = activity.findViewById(id);
            if (view instanceof MaterialButton) {
                final MaterialButton button = (MaterialButton) view;
                button.setMaxLines(1);
                button.setPaddingRelative(0, button.getPaddingTop(), 0,
                        button.getPaddingBottom());
                // shrink the label rather than cutting it off
                final float sp = button.getTextSize()
                        / button.getResources().getDisplayMetrics().scaledDensity;
                androidx.core.widget.TextViewCompat.setAutoSizeTextTypeUniformWithConfiguration(
                        button, 12, Math.max(13, (int) sp), 1,
                        android.util.TypedValue.COMPLEX_UNIT_SP);
            }
        }
        shape(activity, R.id.eq, ShapeAppearanceModel.builder()
                .setTopLeftCornerSize(new RelativeCornerSize(0.5f))
                .setTopRightCornerSize(new RelativeCornerSize(0.5f))
                .setBottomRightCornerSize(new RelativeCornerSize(0.5f))
                .setBottomLeftCornerSize(new RelativeCornerSize(0.16f))
                .build());
    }

    private static void applyShares(MotionLayout layout, float display, float advanced,
            float input) {
        for (int state : new int[] {R.id.start_state, R.id.end_state}) {
            final ConstraintSet set = layout.getConstraintSet(state);
            if (set == null) {
                continue;
            }
            set.constrainPercentHeight(R.id.display, display);
            set.constrainPercentHeight(R.id.advanced_pad, advanced);
            set.constrainPercentHeight(R.id.input_pad, input);
            set.constrainPercentHeight(R.id.animation_helper, advanced + input);
            layout.updateState(state, set);
        }
        layout.requestLayout();
    }

    /**
     * Picture-in-picture shows just the display. PiP windows can't take taps on their
     * content, so it's for keeping a result in view while using another app.
     */
    static void setPictureInPicture(Activity activity, MotionLayout layout, boolean inPip) {
        final int visibility = inPip ? View.GONE : View.VISIBLE;
        for (int id : new int[] {R.id.toolbar, R.id.advanced_pad, R.id.input_pad}) {
            final View view = activity.findViewById(id);
            if (view != null) {
                view.setVisibility(visibility);
            }
        }
        if (inPip) {
            applyShares(layout, 1f, 0f, 0f);
        } else if (isPortrait(activity)) {
            setFunctionsExpanded(activity, layout, functionsExpanded(activity));
        } else {
            applyShares(layout,
                    activity.getResources().getFloat(R.dimen.layout_display_ratio),
                    activity.getResources().getFloat(R.dimen.layout_advanced_pad_ratio),
                    activity.getResources().getFloat(R.dimen.layout_input_pad_ratio));
        }
    }

    static boolean isPortrait(Activity activity) {
        return activity.getResources().getConfiguration().orientation
                != Configuration.ORIENTATION_LANDSCAPE;
    }

    static boolean functionsExpanded(Activity activity) {
        return activity.getSharedPreferences(PREFS, Activity.MODE_PRIVATE)
                .getBoolean(KEY_FUNCTIONS, false);
    }

    /** Shows or hides the second and third scientific rows (portrait only). */
    static void setFunctionsExpanded(Activity activity, MotionLayout layout, boolean expanded) {
        activity.getSharedPreferences(PREFS, Activity.MODE_PRIVATE).edit()
                .putBoolean(KEY_FUNCTIONS, expanded).apply();
        if (!isPortrait(activity)) {
            return;
        }

        final View pad = activity.findViewById(R.id.advanced_pad);
        if (pad != null) {
            final Guideline row1 = pad.findViewById(R.id.rowGuide1);
            final Guideline row2 = pad.findViewById(R.id.rowGuide2);
            if (row1 != null && row2 != null) {
                row1.setGuidelinePercent(expanded ? 0.33f : 1.0f);
                row2.setGuidelinePercent(expanded ? 0.67f : 1.0f);
            }
            for (int id : FOLDING_KEYS) {
                final View key = pad.findViewById(id);
                if (key != null) {
                    key.setAlpha(expanded ? 1f : 0f);
                    key.setImportantForAccessibility(expanded
                            ? View.IMPORTANT_FOR_ACCESSIBILITY_AUTO
                            : View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
                }
            }
        }

        final float[] shares = expanded ? EXPANDED : COLLAPSED;
        applyShares(layout, shares[0], shares[1], shares[2]);
    }
}
