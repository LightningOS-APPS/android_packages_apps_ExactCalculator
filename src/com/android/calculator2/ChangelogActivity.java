/*
 * SPDX-FileCopyrightText: LightningOS
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.calculator2;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.util.TypedValue;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.color.MaterialColors;

/** LightningOS: "What's new" screen, also shown once after each update. */
public class ChangelogActivity extends AppCompatActivity {

    private static final class Release {
        final String version;
        final int title;
        final int items;

        Release(String version, int title, int items) {
            this.version = version;
            this.title = title;
            this.items = items;
        }
    }

    /** Newest first. */
    private static final Release[] RELEASES = {
            new Release("1.0", R.string.changelog_1_0_title, R.array.changelog_1_0),
    };

    private static final String PREFS = "lightning";
    private static final String KEY_SEEN = "changelog_seen_version";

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
        toolbar.setTitle(R.string.whats_new);
        toolbar.setNavigationIcon(R.drawable.ic_arrow_back);
        toolbar.setNavigationContentDescription(R.string.back);
        toolbar.setNavigationOnClickListener(v -> finish());
        root.addView(toolbar);

        final LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(dp(16), 0, dp(16), dp(24));
        for (Release release : RELEASES) {
            list.addView(card(release));
        }
        final ScrollView scroll = new ScrollView(this);
        scroll.addView(list);
        root.addView(scroll);

        setContentView(root);
        FrostedGlass.applyIfOn(this); // LightningOS
    }

    private LinearLayout card(Release release) {
        final LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundResource(R.drawable.converter_card);
        card.setPadding(dp(20), dp(18), dp(20), dp(18));
        final LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(12);
        card.setLayoutParams(lp);

        final TextView version = new TextView(this);
        version.setText(getString(R.string.changelog_version, release.version));
        version.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        version.setTextColor(color(androidx.appcompat.R.attr.colorPrimary));
        card.addView(version);

        final TextView title = new TextView(this);
        title.setText(release.title);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        title.setTextColor(color(com.google.android.material.R.attr.colorOnSurface));
        title.setPadding(0, dp(2), 0, dp(8));
        card.addView(title);

        for (String item : getResources().getStringArray(release.items)) {
            final TextView line = new TextView(this);
            line.setText("•  " + item);
            line.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
            line.setTextColor(color(com.google.android.material.R.attr.colorOnSurfaceVariant));
            line.setPadding(0, dp(4), 0, dp(4));
            card.addView(line);
        }
        return card;
    }

    /** Opens the changelog once after each update (not on a fresh install). */
    static void showIfUpdated(Context context) {
        long current = 0;
        try {
            current = context.getPackageManager()
                    .getPackageInfo(context.getPackageName(), 0).getLongVersionCode();
        } catch (Exception ignored) {
        }
        final SharedPreferences prefs = context.getSharedPreferences(PREFS, MODE_PRIVATE);
        final long seen = prefs.getLong(KEY_SEEN, -1L);
        prefs.edit().putLong(KEY_SEEN, current).apply();
        if (seen != -1L && seen < current) {
            context.startActivity(new Intent(context, ChangelogActivity.class));
        }
    }
}
