/*
 * SPDX-FileCopyrightText: LightningOS
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.calculator2;

import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.color.MaterialColors;
import com.google.android.material.shape.RelativeCornerSize;
import com.google.android.material.shape.ShapeAppearanceModel;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * LightningOS: programmer mode. 64-bit whole numbers shown in hex, decimal, octal and binary,
 * with bitwise AND, OR, XOR, NOT and shifts.
 */
public class ProgrammerActivity extends AppCompatActivity {
    private static final int[] RADIXES = {16, 10, 8, 2};
    private static final String[] RADIX_NAMES = {"HEX", "DEC", "OCT", "BIN"};
    private static final int[] MAX_DIGITS = {16, 20, 22, 64};

    private static final String[][] KEYS = {
            {"AND", "OR", "XOR", "NOT"},
            {"<<", ">>", "(", ")"},
            {"A", "B", "C", "÷"},
            {"D", "E", "F", "×"},
            {"7", "8", "9", "−"},
            {"4", "5", "6", "+"},
            {"1", "2", "3", "%"},
            {"AC", "0", "⌫", "="},
    };

    private final List<String> mTokens = new ArrayList<>();
    private final Map<String, MaterialButton> mDigitButtons = new HashMap<>();
    private final TextView[] mBaseValues = new TextView[4];
    private final LinearLayout[] mBaseRows = new LinearLayout[4];
    private int mBase = 1; // index into RADIXES, start in decimal
    private TextView mExpression;
    private TextView mError;

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density);
    }

    private int color(int attr) {
        return MaterialColors.getColor(this, attr, 0);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        final LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            final Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return WindowInsetsCompat.CONSUMED;
        });

        final MaterialToolbar toolbar = new MaterialToolbar(this);
        toolbar.setTitle(R.string.programmer);
        toolbar.setNavigationIcon(R.drawable.ic_arrow_back);
        toolbar.setNavigationContentDescription(R.string.back);
        toolbar.setNavigationOnClickListener(v -> finish());
        root.addView(toolbar);

        mExpression = new TextView(this);
        mExpression.setGravity(Gravity.END | Gravity.BOTTOM);
        mExpression.setTextSize(TypedValue.COMPLEX_UNIT_SP, 32);
        mExpression.setTypeface(Typeface.MONOSPACE);
        mExpression.setMaxLines(2);
        mExpression.setPadding(dp(20), dp(8), dp(20), 0);
        mExpression.setTextColor(color(com.google.android.material.R.attr.colorOnSurface));
        root.addView(mExpression, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        mError = new TextView(this);
        mError.setGravity(Gravity.END);
        mError.setPadding(dp(20), 0, dp(20), dp(4));
        mError.setTextColor(color(androidx.appcompat.R.attr.colorError));
        root.addView(mError);

        // HEX / DEC / OCT / BIN rows; tap one to type in that base
        for (int i = 0; i < 4; i++) {
            final int index = i;
            final LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(16), dp(6), dp(16), dp(6));
            row.setOnClickListener(v -> setBase(index));
            final TextView label = new TextView(this);
            label.setText(RADIX_NAMES[i]);
            label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            label.setTypeface(Typeface.DEFAULT_BOLD);
            label.setMinWidth(dp(48));
            final TextView value = new TextView(this);
            value.setGravity(Gravity.END);
            value.setTypeface(Typeface.MONOSPACE);
            value.setTextSize(TypedValue.COMPLEX_UNIT_SP, i == 3 ? 12 : 15);
            value.setMaxLines(2);
            row.addView(label);
            row.addView(value, new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            final LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.setMargins(dp(12), dp(2), dp(12), dp(2));
            root.addView(row, lp);
            mBaseRows[i] = row;
            mBaseValues[i] = value;
        }

        final LinearLayout pad = new LinearLayout(this);
        pad.setOrientation(LinearLayout.VERTICAL);
        pad.setPadding(dp(10), dp(8), dp(10), dp(10));
        for (String[] keys : KEYS) {
            final LinearLayout line = new LinearLayout(this);
            for (String key : keys) {
                final MaterialButton button = keyButton(key);
                final LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                        LinearLayout.LayoutParams.MATCH_PARENT, 1f);
                lp.setMargins(dp(4), dp(3), dp(4), dp(3));
                line.addView(button, lp);
            }
            pad.addView(line, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        }
        root.addView(pad, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 2.6f));

        setContentView(root);
        setBase(1);
        FrostedGlass.applyIfOn(this); // LightningOS
    }

    private MaterialButton keyButton(String key) {
        final MaterialButton b = new MaterialButton(this);
        b.setText(key);
        b.setAllCaps(false);
        b.setInsetTop(0);
        b.setInsetBottom(0);
        b.setMinimumHeight(0);
        b.setMinHeight(0);
        b.setPadding(0, 0, 0, 0);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, key.length() > 2 ? 14 : 20);

        final boolean digit = key.length() == 1 && Character.isLetterOrDigit(key.charAt(0));
        final int bg;
        final int fg;
        if ("=".equals(key)) {
            bg = color(androidx.appcompat.R.attr.colorPrimary);
            fg = color(com.google.android.material.R.attr.colorOnPrimary);
        } else if ("AC".equals(key)) {
            bg = color(com.google.android.material.R.attr.colorErrorContainer);
            fg = color(com.google.android.material.R.attr.colorOnErrorContainer);
        } else if (digit || "⌫".equals(key)) {
            bg = color(com.google.android.material.R.attr.colorSurfaceContainerHighest);
            fg = color(com.google.android.material.R.attr.colorOnSurface);
        } else {
            bg = color(com.google.android.material.R.attr.colorSecondaryContainer);
            fg = color(com.google.android.material.R.attr.colorOnSecondaryContainer);
        }
        b.setBackgroundTintList(ColorStateList.valueOf(bg));
        b.setTextColor(fg);
        b.setShapeAppearanceModel(ShapeAppearanceModel.builder()
                .setAllCornerSizes(new RelativeCornerSize(digit ? 0.3f : 0.5f)).build());
        b.setOnClickListener(v -> onKey(key));
        if (digit) {
            mDigitButtons.put(key, b);
        }
        return b;
    }

    // Input

    private static boolean isNumber(String token) {
        return !token.isEmpty() && Character.isLetterOrDigit(token.charAt(0))
                && !isWordOperator(token);
    }

    private static boolean isWordOperator(String token) {
        return token.equals("AND") || token.equals("OR") || token.equals("XOR")
                || token.equals("NOT");
    }

    private String last() {
        return mTokens.isEmpty() ? null : mTokens.get(mTokens.size() - 1);
    }

    /** True when the expression can take a number or opening bracket next. */
    private boolean expectsOperand() {
        final String last = last();
        return last == null || (!isNumber(last) && !last.equals(")"));
    }

    private void onKey(String key) {
        mError.setText(null);
        switch (key) {
            case "AC":
                mTokens.clear();
                break;
            case "⌫":
                final String last = last();
                if (last != null) {
                    if (isNumber(last) && last.length() > 1) {
                        mTokens.set(mTokens.size() - 1, last.substring(0, last.length() - 1));
                    } else {
                        mTokens.remove(mTokens.size() - 1);
                    }
                }
                break;
            case "=":
                try {
                    final long value = evaluate();
                    mTokens.clear();
                    pushValue(value);
                } catch (Exception e) {
                    mError.setText(e instanceof ArithmeticException
                            ? R.string.programmer_divide_by_zero : R.string.programmer_invalid);
                }
                break;
            case "(":
                if (expectsOperand()) {
                    mTokens.add(key);
                }
                break;
            case ")":
                if (!expectsOperand() && openBrackets() > 0) {
                    mTokens.add(key);
                }
                break;
            case "NOT":
                if (expectsOperand()) {
                    mTokens.add(key);
                }
                break;
            case "−":
                if (expectsOperand()) {
                    final String l = last();
                    if (!"−".equals(l)) {
                        mTokens.add(key); // unary minus
                    }
                } else {
                    mTokens.add(key);
                }
                break;
            default:
                if (key.length() == 1 && Character.isLetterOrDigit(key.charAt(0))) {
                    typeDigit(key);
                } else if (!expectsOperand()) {
                    mTokens.add(key); // binary operator
                } else if (last() != null && !last().equals("(") && !last().equals("NOT")
                        && !last().equals("−")) {
                    mTokens.set(mTokens.size() - 1, key); // replace the previous operator
                }
        }
        refresh();
    }

    private void typeDigit(String digit) {
        if (Character.digit(digit.charAt(0), RADIXES[mBase]) < 0) {
            return;
        }
        final String last = last();
        if (last != null && isNumber(last)) {
            if (last.length() >= MAX_DIGITS[mBase]) {
                return;
            }
            mTokens.set(mTokens.size() - 1, last.equals("0") ? digit : last + digit);
        } else if (last == null || !last.equals(")")) {
            mTokens.add(digit);
        }
    }

    private int openBrackets() {
        int open = 0;
        for (String t : mTokens) {
            if (t.equals("(")) open++;
            if (t.equals(")")) open--;
        }
        return open;
    }

    private void pushValue(long value) {
        if (RADIXES[mBase] == 10 && value < 0) {
            mTokens.add("−");
            mTokens.add(Long.toString(value).substring(1));
        } else {
            mTokens.add(format(value, RADIXES[mBase]));
        }
    }

    private void setBase(int index) {
        long value = 0;
        boolean ok = true;
        try {
            value = mTokens.isEmpty() ? 0 : evaluate();
        } catch (Exception e) {
            ok = false;
        }
        mBase = index;
        mTokens.clear();
        if (ok && value != 0) {
            pushValue(value);
        }
        for (Map.Entry<String, MaterialButton> e : mDigitButtons.entrySet()) {
            final boolean valid = Character.digit(e.getKey().charAt(0), RADIXES[mBase]) >= 0;
            e.getValue().setEnabled(valid);
            e.getValue().setAlpha(valid ? 1f : 0.35f);
        }
        for (int i = 0; i < 4; i++) {
            mBaseRows[i].setBackgroundResource(i == mBase ? R.drawable.converter_card : 0);
        }
        refresh();
    }

    private void refresh() {
        final StringBuilder sb = new StringBuilder();
        String previous = null;
        for (String t : mTokens) {
            final boolean tight = previous == null || previous.equals("(") || t.equals(")")
                    || (previous.equals("−") && isUnaryAt(sb));
            if (!tight) {
                sb.append(' ');
            }
            sb.append(t);
            previous = t;
        }
        mExpression.setText(sb.length() == 0 ? "0" : sb.toString());

        long value = 0;
        try {
            value = mTokens.isEmpty() ? 0 : evaluate();
        } catch (Exception e) {
            return; // incomplete expression: keep the previous values
        }
        for (int i = 0; i < 4; i++) {
            mBaseValues[i].setText(i == 3 ? group(format(value, 2), 4)
                    : i == 0 ? group(format(value, 16), 4)
                    : format(value, RADIXES[i]));
        }
    }

    /** True when the − just written to [sb] is a sign rather than a subtraction. */
    private static boolean isUnaryAt(StringBuilder sb) {
        final String text = sb.toString();
        if (text.length() <= 1) {
            return true;
        }
        final String before = text.substring(0, text.length() - 1).trim();
        return before.isEmpty() || before.endsWith("(") || before.endsWith("NOT")
                || before.endsWith("−") || before.endsWith("+") || before.endsWith("×")
                || before.endsWith("÷") || before.endsWith("%") || before.endsWith("AND")
                || before.endsWith("OR") || before.endsWith("<<") || before.endsWith(">>");
    }

    private static String format(long value, int radix) {
        return radix == 10 ? Long.toString(value)
                : Long.toUnsignedString(value, radix).toUpperCase(java.util.Locale.ROOT);
    }

    private static String group(String digits, int size) {
        final StringBuilder sb = new StringBuilder();
        final int first = digits.length() % size;
        for (int i = 0; i < digits.length(); i++) {
            if (i > 0 && (i - first) % size == 0) {
                sb.append(' ');
            }
            sb.append(digits.charAt(i));
        }
        return sb.toString();
    }

    // Evaluation: OR < XOR < AND < shifts < + − < × ÷ % < unary (NOT, −) < brackets

    private int mPos;

    private long evaluate() {
        mPos = 0;
        final long value = parseOr();
        if (mPos != mTokens.size()) {
            throw new IllegalArgumentException("trailing tokens");
        }
        return value;
    }

    private boolean accept(String token) {
        if (mPos < mTokens.size() && mTokens.get(mPos).equals(token)) {
            mPos++;
            return true;
        }
        return false;
    }

    private long parseOr() {
        long v = parseXor();
        while (accept("OR")) v |= parseXor();
        return v;
    }

    private long parseXor() {
        long v = parseAnd();
        while (accept("XOR")) v ^= parseAnd();
        return v;
    }

    private long parseAnd() {
        long v = parseShift();
        while (accept("AND")) v &= parseShift();
        return v;
    }

    private long parseShift() {
        long v = parseAdd();
        while (true) {
            if (accept("<<")) v <<= parseAdd();
            else if (accept(">>")) v >>= parseAdd();
            else return v;
        }
    }

    private long parseAdd() {
        long v = parseMul();
        while (true) {
            if (accept("+")) v += parseMul();
            else if (accept("−")) v -= parseMul();
            else return v;
        }
    }

    private long parseMul() {
        long v = parseUnary();
        while (true) {
            if (accept("×")) {
                v *= parseUnary();
            } else if (accept("÷")) {
                final long d = parseUnary();
                if (d == 0) throw new ArithmeticException();
                v /= d;
            } else if (accept("%")) {
                final long d = parseUnary();
                if (d == 0) throw new ArithmeticException();
                v %= d;
            } else {
                return v;
            }
        }
    }

    private long parseUnary() {
        if (accept("NOT")) return ~parseUnary();
        if (accept("−")) return -parseUnary();
        return parsePrimary();
    }

    private long parsePrimary() {
        if (accept("(")) {
            final long v = parseOr();
            if (!accept(")") && mPos < mTokens.size()) {
                throw new IllegalArgumentException("missing )");
            }
            return v; // a missing ) at the very end is allowed while typing
        }
        if (mPos >= mTokens.size() || !isNumber(mTokens.get(mPos))) {
            throw new IllegalArgumentException("expected a number");
        }
        return Long.parseUnsignedLong(mTokens.get(mPos++), RADIXES[mBase]);
    }
}
