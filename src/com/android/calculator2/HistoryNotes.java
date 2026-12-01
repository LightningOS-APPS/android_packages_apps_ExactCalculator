/*
 * SPDX-FileCopyrightText: LightningOS
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.calculator2;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.InputType;
import android.widget.EditText;
import android.widget.FrameLayout;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

/** LightningOS: a short note attached to a history entry, keyed by its evaluator index. */
final class HistoryNotes {
    private static final String PREFS = "history_notes";

    private HistoryNotes() {
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    static String get(Context context, long index) {
        return prefs(context).getString(String.valueOf(index), null);
    }

    static void clearAll(Context context) {
        prefs(context).edit().clear().apply();
    }

    static void edit(Context context, long index, Runnable onChanged) {
        final int pad = (int) (24 * context.getResources().getDisplayMetrics().density);
        final EditText input = new EditText(context);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        input.setHint(R.string.history_note_hint);
        input.setSingleLine(true);
        final String current = get(context, index);
        if (current != null) {
            input.setText(current);
            input.setSelection(current.length());
        }
        final FrameLayout container = new FrameLayout(context);
        container.setPadding(pad, pad / 2, pad, 0);
        container.addView(input);

        final MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(context)
                .setTitle(current == null ? R.string.history_add_note : R.string.history_edit_note)
                .setView(container)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(android.R.string.ok, (d, w) -> {
                    final String text = input.getText().toString().trim();
                    final SharedPreferences.Editor editor = prefs(context).edit();
                    if (text.isEmpty()) {
                        editor.remove(String.valueOf(index));
                    } else {
                        editor.putString(String.valueOf(index), text);
                    }
                    editor.apply();
                    onChanged.run();
                });
        if (current != null) {
            builder.setNeutralButton(R.string.history_delete_note, (d, w) -> {
                prefs(context).edit().remove(String.valueOf(index)).apply();
                onChanged.run();
            });
        }
        builder.show();
        input.requestFocus();
    }
}
