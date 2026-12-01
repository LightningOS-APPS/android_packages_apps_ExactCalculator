/*
 * SPDX-FileCopyrightText: LightningOS
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.calculator2;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.widget.RemoteViews;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * LightningOS: home screen calculator widget. The keys work on the home screen; ↗ opens the
 * full calculator. Handles + − × ÷ % and decimals with exact decimal arithmetic.
 */
public class CalculatorWidget extends AppWidgetProvider {
    private static final String ACTION_KEY = "com.android.calculator2.widget.KEY";
    private static final String EXTRA_KEY = "key";
    private static final String PREFS = "widget";
    private static final String KEY_EXPRESSION = "expression";
    private static final String KEY_JUST_EVALUATED = "just_evaluated";
    private static final MathContext MATH = new MathContext(20, RoundingMode.HALF_EVEN);
    private static final int MAX_LENGTH = 40;

    private static final int[] KEY_IDS = {
            R.id.widget_key_clr, R.id.widget_key_del, R.id.widget_key_pct, R.id.widget_key_div,
            R.id.widget_key_d7, R.id.widget_key_d8, R.id.widget_key_d9, R.id.widget_key_mul,
            R.id.widget_key_d4, R.id.widget_key_d5, R.id.widget_key_d6, R.id.widget_key_sub,
            R.id.widget_key_d1, R.id.widget_key_d2, R.id.widget_key_d3, R.id.widget_key_add,
            R.id.widget_key_d0, R.id.widget_key_dot, R.id.widget_key_eq,
    };
    private static final String[] KEY_VALUES = {
            "AC", "DEL", "%", "÷",
            "7", "8", "9", "×",
            "4", "5", "6", "−",
            "1", "2", "3", "+",
            "0", ".", "=",
    };

    @Override
    public void onUpdate(Context context, AppWidgetManager manager, int[] ids) {
        render(context, manager, ids);
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        if (ACTION_KEY.equals(intent.getAction())) {
            final String key = intent.getStringExtra(EXTRA_KEY);
            if (key != null) {
                press(context, key);
                final AppWidgetManager manager = AppWidgetManager.getInstance(context);
                render(context, manager, manager.getAppWidgetIds(
                        new ComponentName(context, CalculatorWidget.class)));
            }
            return;
        }
        super.onReceive(context, intent);
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    private static boolean isOperator(char c) {
        return c == '+' || c == '−' || c == '×' || c == '÷';
    }

    // Input

    private static void press(Context context, String key) {
        final SharedPreferences prefs = prefs(context);
        String expr = prefs.getString(KEY_EXPRESSION, "");
        boolean justEvaluated = prefs.getBoolean(KEY_JUST_EVALUATED, false);
        final char last = expr.isEmpty() ? 0 : expr.charAt(expr.length() - 1);

        switch (key) {
            case "AC":
                expr = "";
                break;
            case "DEL":
                if (!expr.isEmpty()) {
                    expr = expr.substring(0, expr.length() - 1);
                }
                break;
            case "=":
                final BigDecimal value = evaluate(expr);
                if (value != null) {
                    expr = plain(value);
                    prefs.edit().putString(KEY_EXPRESSION, expr)
                            .putBoolean(KEY_JUST_EVALUATED, true).apply();
                    return;
                }
                break;
            case "%":
                if (Character.isDigit(last)) {
                    expr += "%";
                }
                break;
            case ".":
                if (justEvaluated) {
                    expr = "";
                }
                if (!currentNumber(expr).contains(".")) {
                    expr += Character.isDigit(expr.isEmpty() ? 0 : expr.charAt(expr.length() - 1))
                            ? "." : "0.";
                }
                break;
            default:
                if (isOperator(key.charAt(0))) {
                    if (expr.isEmpty()) {
                        if (key.equals("−")) {
                            expr = "−";
                        }
                    } else if (isOperator(last)) {
                        // replace the previous operator, but allow a minus after × or ÷
                        if (key.equals("−") && (last == '×' || last == '÷')) {
                            expr += key;
                        } else if (expr.length() > 1) {
                            expr = expr.substring(0, expr.length() - 1) + key;
                        }
                    } else if (last != '.') {
                        expr += key;
                    }
                } else {
                    // digit
                    if (justEvaluated || last == '%') {
                        if (justEvaluated) {
                            expr = "";
                        } else {
                            expr += "×";
                        }
                    }
                    final String number = currentNumber(expr);
                    if (number.equals("0")) {
                        expr = expr.substring(0, expr.length() - 1);
                    }
                    expr += key;
                }
        }
        if (expr.length() > MAX_LENGTH) {
            return;
        }
        prefs.edit().putString(KEY_EXPRESSION, expr).putBoolean(KEY_JUST_EVALUATED, false).apply();
    }

    /** The number being typed at the end of the expression. */
    private static String currentNumber(String expr) {
        int i = expr.length();
        while (i > 0 && (Character.isDigit(expr.charAt(i - 1)) || expr.charAt(i - 1) == '.')) {
            i--;
        }
        return expr.substring(i);
    }

    // Evaluation: + − below × ÷, % means "per cent of" the number before it

    private static BigDecimal evaluate(String expr) {
        if (expr.isEmpty()) {
            return null;
        }
        final List<String> tokens = new ArrayList<>();
        final StringBuilder number = new StringBuilder();
        for (int i = 0; i < expr.length(); i++) {
            final char c = expr.charAt(i);
            if (Character.isDigit(c) || c == '.') {
                number.append(c);
            } else {
                if (number.length() > 0) {
                    tokens.add(number.toString());
                    number.setLength(0);
                }
                tokens.add(String.valueOf(c));
            }
        }
        if (number.length() > 0) {
            tokens.add(number.toString());
        }
        try {
            final int[] pos = {0};
            final BigDecimal result = sum(tokens, pos);
            return pos[0] == tokens.size() ? result : null;
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static BigDecimal sum(List<String> t, int[] pos) {
        BigDecimal v = product(t, pos);
        while (pos[0] < t.size()) {
            final String op = t.get(pos[0]);
            if (op.equals("+")) {
                pos[0]++;
                v = v.add(product(t, pos), MATH);
            } else if (op.equals("−")) {
                pos[0]++;
                v = v.subtract(product(t, pos), MATH);
            } else {
                break;
            }
        }
        return v;
    }

    private static BigDecimal product(List<String> t, int[] pos) {
        BigDecimal v = factor(t, pos);
        while (pos[0] < t.size()) {
            final String op = t.get(pos[0]);
            if (op.equals("×")) {
                pos[0]++;
                v = v.multiply(factor(t, pos), MATH);
            } else if (op.equals("÷")) {
                pos[0]++;
                final BigDecimal d = factor(t, pos);
                if (d.signum() == 0) {
                    throw new ArithmeticException();
                }
                v = v.divide(d, MATH);
            } else {
                break;
            }
        }
        return v;
    }

    private static BigDecimal factor(List<String> t, int[] pos) {
        if (pos[0] < t.size() && t.get(pos[0]).equals("−")) {
            pos[0]++;
            return factor(t, pos).negate();
        }
        BigDecimal v = new BigDecimal(t.get(pos[0]++));
        while (pos[0] < t.size() && t.get(pos[0]).equals("%")) {
            pos[0]++;
            v = v.divide(BigDecimal.valueOf(100), MATH);
        }
        return v;
    }

    /** For the expression: no grouping, so it can be typed into again. */
    private static String plain(BigDecimal value) {
        final BigDecimal rounded = value.round(new MathContext(12)).stripTrailingZeros();
        String s = rounded.abs().compareTo(new BigDecimal("1e15")) >= 0
                ? rounded.toString() : rounded.toPlainString();
        if (s.contains("E")) {
            s = new DecimalFormat("0.##########", DecimalFormatSymbols.getInstance(Locale.ROOT))
                    .format(rounded);
        }
        return s.startsWith("-") ? "−" + s.substring(1) : s;
    }

    /** For the big result line: grouped digits. */
    private static String pretty(BigDecimal value) {
        final BigDecimal rounded = value.round(new MathContext(12)).stripTrailingZeros();
        if (rounded.abs().compareTo(new BigDecimal("1e15")) >= 0) {
            return new DecimalFormat("0.#####E0").format(rounded);
        }
        return new DecimalFormat("#,##0.##########").format(rounded).replace('-', '−');
    }

    // Rendering

    private static void render(Context context, AppWidgetManager manager, int[] ids) {
        final SharedPreferences prefs = prefs(context);
        final String expr = prefs.getString(KEY_EXPRESSION, "");
        final boolean justEvaluated = prefs.getBoolean(KEY_JUST_EVALUATED, false);
        final BigDecimal value = evaluate(expr);

        for (int id : ids) {
            final RemoteViews views = new RemoteViews(context.getPackageName(),
                    R.layout.widget_calculator);
            if (justEvaluated) {
                views.setTextViewText(R.id.widget_expression, "");
                views.setTextViewText(R.id.widget_result, value != null ? pretty(value) : expr);
            } else {
                views.setTextViewText(R.id.widget_expression, expr);
                views.setTextViewText(R.id.widget_result,
                        expr.isEmpty() ? "0" : value != null ? pretty(value) : "");
            }

            for (int i = 0; i < KEY_IDS.length; i++) {
                final Intent intent = new Intent(context, CalculatorWidget.class)
                        .setAction(ACTION_KEY)
                        .setData(Uri.parse("calculator-widget://key/" + i))
                        .putExtra(EXTRA_KEY, KEY_VALUES[i]);
                views.setOnClickPendingIntent(KEY_IDS[i], PendingIntent.getBroadcast(context, i,
                        intent, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
            }
            final PendingIntent open = PendingIntent.getActivity(context, 100,
                    new Intent(context, Calculator.class)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
            views.setOnClickPendingIntent(R.id.widget_key_open, open);
            views.setOnClickPendingIntent(R.id.widget_display, open);
            manager.updateAppWidget(id, views);
        }
    }
}
