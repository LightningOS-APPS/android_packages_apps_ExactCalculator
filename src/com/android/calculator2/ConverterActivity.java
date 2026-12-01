/*
 * SPDX-FileCopyrightText: LightningOS
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.calculator2;

import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButtonToggleGroup;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.math.MathContext;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.Currency;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * LightningOS: currency and unit converter. Currency rates are euro reference rates from the
 * European Central Bank, fetched from Frankfurter (no account or key) and cached for offline use.
 */
public class ConverterActivity extends AppCompatActivity {
    public static final String EXTRA_VALUE = "value";

    private static final String PREFS = "converter";
    private static final String KEY_RATES = "rates";
    private static final String KEY_RATES_TIME = "rates_time";
    private static final long RATES_MAX_AGE = 12 * 60 * 60 * 1000L;
    private static final String RATES_URL = "https://api.frankfurter.app/latest?from=EUR";

    /** A unit: name and how many base units it is (temperature handled separately). */
    private static final class Unit {
        final String name;
        final double factor;

        Unit(String name, double factor) {
            this.name = name;
            this.factor = factor;
        }

        @Override
        public String toString() {
            return name;
        }
    }

    private static final class Category {
        final int title;
        final Unit[] units;
        final int defaultFrom;
        final int defaultTo;

        Category(int title, int defaultFrom, int defaultTo, Unit... units) {
            this.title = title;
            this.units = units;
            this.defaultFrom = defaultFrom;
            this.defaultTo = defaultTo;
        }
    }

    private static final Category[] CATEGORIES = {
            new Category(R.string.unit_length, 5, 2,
                    new Unit("mm", 0.001), new Unit("cm", 0.01), new Unit("m", 1),
                    new Unit("km", 1000), new Unit("in", 0.0254), new Unit("ft", 0.3048),
                    new Unit("yd", 0.9144), new Unit("mi", 1609.344),
                    new Unit("nmi", 1852)),
            new Category(R.string.unit_mass, 5, 2,
                    new Unit("mg", 1e-6), new Unit("g", 0.001), new Unit("kg", 1),
                    new Unit("t", 1000), new Unit("oz", 0.028349523125),
                    new Unit("lb", 0.45359237), new Unit("st", 6.35029318)),
            new Category(R.string.unit_temperature, 0, 1,
                    new Unit("°C", 0), new Unit("°F", 0), new Unit("K", 0)),
            new Category(R.string.unit_volume, 1, 8,
                    new Unit("mL", 0.001), new Unit("L", 1), new Unit("m³", 1000),
                    new Unit("tsp (US)", 0.00492892159375),
                    new Unit("tbsp (US)", 0.01478676478125),
                    new Unit("fl oz (US)", 0.0295735295625),
                    new Unit("cup (US)", 0.2365882365), new Unit("pint (UK)", 0.56826125),
                    new Unit("gal (US)", 3.785411784), new Unit("gal (UK)", 4.54609)),
            new Category(R.string.unit_area, 1, 6,
                    new Unit("cm²", 1e-4), new Unit("m²", 1), new Unit("ha", 1e4),
                    new Unit("km²", 1e6), new Unit("in²", 0.00064516),
                    new Unit("ft²", 0.09290304), new Unit("acre", 4046.8564224),
                    new Unit("mi²", 2589988.110336)),
            new Category(R.string.unit_speed, 1, 2,
                    new Unit("m/s", 1), new Unit("km/h", 1 / 3.6), new Unit("mph", 0.44704),
                    new Unit("kn", 1852 / 3600.0), new Unit("ft/s", 0.3048)),
            new Category(R.string.unit_time, 2, 3,
                    new Unit("ms", 0.001), new Unit("s", 1), new Unit("min", 60),
                    new Unit("h", 3600), new Unit("day", 86400), new Unit("week", 604800),
                    new Unit("year", 31557600)),
            new Category(R.string.unit_data, 5, 4,
                    new Unit("bit", 0.125), new Unit("B", 1), new Unit("KB", 1e3),
                    new Unit("MB", 1e6), new Unit("GB", 1e9), new Unit("TB", 1e12),
                    new Unit("KiB", 1024), new Unit("MiB", 1048576),
                    new Unit("GiB", 1073741824)),
    };

    private final ExecutorService mExecutor = Executors.newSingleThreadExecutor();
    private final Handler mHandler = new Handler(Looper.getMainLooper());

    private EditText mFromAmount;
    private TextView mToAmount;
    private TextView mNote;
    private Spinner mCategory;
    private Spinner mFromUnit;
    private Spinner mToUnit;

    private boolean mCurrencyMode = true;
    private JSONObject mRates;
    private String mRatesDate;
    private boolean mRatesOffline;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_converter);

        final View root = findViewById(R.id.converter_root);
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            final Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.ime());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return WindowInsetsCompat.CONSUMED;
        });

        final MaterialToolbar toolbar = findViewById(R.id.converter_toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        mFromAmount = findViewById(R.id.from_amount);
        mToAmount = findViewById(R.id.to_amount);
        mNote = findViewById(R.id.converter_note);
        mCategory = findViewById(R.id.unit_category);
        mFromUnit = findViewById(R.id.from_unit);
        mToUnit = findViewById(R.id.to_unit);

        final String value = getIntent().getStringExtra(EXTRA_VALUE);
        mFromAmount.setText(value != null ? value : "1");

        final List<String> categoryNames = new ArrayList<>();
        for (Category c : CATEGORIES) {
            categoryNames.add(getString(c.title));
        }
        mCategory.setAdapter(adapter(categoryNames));
        mCategory.setOnItemSelectedListener(new SimpleSelection(() -> showUnits(true)));

        final AdapterView.OnItemSelectedListener recalc = new SimpleSelection(this::convert);
        mFromUnit.setOnItemSelectedListener(recalc);
        mToUnit.setOnItemSelectedListener(recalc);

        mFromAmount.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                convert();
            }
        });

        findViewById(R.id.swap).setOnClickListener(v -> {
            final int from = mFromUnit.getSelectedItemPosition();
            mFromUnit.setSelection(mToUnit.getSelectedItemPosition());
            mToUnit.setSelection(from);
            convert();
        });

        final MaterialButtonToggleGroup tabs = findViewById(R.id.converter_tabs);
        tabs.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (!isChecked) {
                return;
            }
            mCurrencyMode = checkedId == R.id.tab_currency;
            mCategory.setVisibility(mCurrencyMode ? View.GONE : View.VISIBLE);
            if (mCurrencyMode) {
                showCurrencies();
            } else {
                showUnits(true);
            }
        });

        loadCachedRates();
        showCurrencies();
        refreshRates();
        FrostedGlass.applyIfOn(this); // LightningOS
    }

    @Override
    protected void onDestroy() {
        mExecutor.shutdownNow();
        super.onDestroy();
    }

    private <T> ArrayAdapter<T> adapter(List<T> items) {
        final ArrayAdapter<T> adapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, items);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        return adapter;
    }

    // Currency

    private SharedPreferences prefs() {
        return getSharedPreferences(PREFS, MODE_PRIVATE);
    }

    private void loadCachedRates() {
        final String cached = prefs().getString(KEY_RATES, null);
        if (cached == null) {
            return;
        }
        try {
            final JSONObject json = new JSONObject(cached);
            mRates = json.getJSONObject("rates");
            mRates.put("EUR", 1.0);
            mRatesDate = json.optString("date");
        } catch (Exception e) {
            mRates = null;
        }
    }

    private void refreshRates() {
        final long age = System.currentTimeMillis() - prefs().getLong(KEY_RATES_TIME, 0);
        if (mRates != null && age < RATES_MAX_AGE) {
            return;
        }
        mExecutor.execute(() -> {
            String body = null;
            try {
                final HttpURLConnection connection =
                        (HttpURLConnection) new URL(RATES_URL).openConnection();
                connection.setConnectTimeout(8000);
                connection.setReadTimeout(8000);
                try (BufferedReader reader = new BufferedReader(
                        new InputStreamReader(connection.getInputStream()))) {
                    final StringBuilder sb = new StringBuilder();
                    String line;
                    while ((line = reader.readLine()) != null) {
                        sb.append(line);
                    }
                    body = sb.toString();
                } finally {
                    connection.disconnect();
                }
            } catch (Exception ignored) {
                // offline: keep the cached rates
            }
            final String result = body;
            mHandler.post(() -> {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                if (result != null) {
                    prefs().edit().putString(KEY_RATES, result)
                            .putLong(KEY_RATES_TIME, System.currentTimeMillis()).apply();
                    final boolean hadRates = mRates != null;
                    loadCachedRates();
                    mRatesOffline = false;
                    if (mCurrencyMode && !hadRates) {
                        showCurrencies();
                    }
                } else {
                    mRatesOffline = true;
                }
                convert();
            });
        });
    }

    private void showCurrencies() {
        if (!mCurrencyMode) {
            return;
        }
        final List<String> codes = new ArrayList<>();
        if (mRates != null) {
            final Iterator<String> keys = mRates.keys();
            while (keys.hasNext()) {
                codes.add(keys.next());
            }
            java.util.Collections.sort(codes);
        }
        final List<String> labels = new ArrayList<>();
        for (String code : codes) {
            String name = code;
            try {
                name = code + "  " + Currency.getInstance(code).getDisplayName();
            } catch (Exception ignored) {
            }
            labels.add(name);
        }
        mFromUnit.setAdapter(adapter(labels));
        mToUnit.setAdapter(adapter(labels));

        String local = "GBP";
        try {
            local = Currency.getInstance(Locale.getDefault()).getCurrencyCode();
        } catch (Exception ignored) {
        }
        final int from = Math.max(codes.indexOf(local), 0);
        int to = codes.indexOf(local.equals("USD") ? "EUR" : "USD");
        if (to < 0) {
            to = Math.min(1, Math.max(codes.size() - 1, 0));
        }
        if (!codes.isEmpty()) {
            mFromUnit.setSelection(from);
            mToUnit.setSelection(to);
        }
        convert();
    }

    private String currencyCode(Spinner spinner) {
        final Object item = spinner.getSelectedItem();
        return item == null ? null : item.toString().split(" ")[0];
    }

    // Units

    private Category category() {
        final int i = mCategory.getSelectedItemPosition();
        return CATEGORIES[i < 0 ? 0 : i];
    }

    private void showUnits(boolean resetSelection) {
        if (mCurrencyMode) {
            return;
        }
        final Category c = category();
        final List<Unit> units = java.util.Arrays.asList(c.units);
        mFromUnit.setAdapter(adapter(units));
        mToUnit.setAdapter(adapter(units));
        if (resetSelection) {
            mFromUnit.setSelection(c.defaultFrom);
            mToUnit.setSelection(c.defaultTo);
        }
        convert();
    }

    private static double toKelvin(int unit, double v) {
        switch (unit) {
            case 0: return v + 273.15;            // °C
            case 1: return (v - 32) * 5 / 9 + 273.15; // °F
            default: return v;                     // K
        }
    }

    private static double fromKelvin(int unit, double k) {
        switch (unit) {
            case 0: return k - 273.15;
            case 1: return (k - 273.15) * 9 / 5 + 32;
            default: return k;
        }
    }

    // Conversion

    private void convert() {
        if (mToAmount == null) {
            return;
        }
        final double amount;
        try {
            final String text = mFromAmount.getText().toString().replace(',', '.').trim();
            amount = text.isEmpty() ? 0 : Double.parseDouble(text);
        } catch (NumberFormatException e) {
            mToAmount.setText("—");
            return;
        }

        if (mCurrencyMode) {
            if (mRates == null) {
                mToAmount.setText("—");
                mNote.setText(mRatesOffline ? R.string.converter_rates_offline_none
                        : R.string.converter_rates_loading);
                return;
            }
            final String from = currencyCode(mFromUnit);
            final String to = currencyCode(mToUnit);
            final double fromRate = mRates.optDouble(from, Double.NaN);
            final double toRate = mRates.optDouble(to, Double.NaN);
            if (Double.isNaN(fromRate) || Double.isNaN(toRate) || fromRate == 0) {
                mToAmount.setText("—");
                return;
            }
            mToAmount.setText(format(amount / fromRate * toRate, 2));
            mNote.setText(getString(mRatesOffline ? R.string.converter_rates_offline
                    : R.string.converter_rates_source, mRatesDate));
        } else {
            final Category c = category();
            final int from = mFromUnit.getSelectedItemPosition();
            final int to = mToUnit.getSelectedItemPosition();
            if (from < 0 || to < 0 || from >= c.units.length || to >= c.units.length) {
                return;
            }
            final double result;
            if (c.title == R.string.unit_temperature) {
                result = fromKelvin(to, toKelvin(from, amount));
            } else {
                result = amount * c.units[from].factor / c.units[to].factor;
            }
            mToAmount.setText(format(result, -1));
            mNote.setText(null);
        }
    }

    /** Up to 10 significant digits; [decimals] >= 0 fixes the decimals (money). */
    private static String format(double value, int decimals) {
        if (Double.isNaN(value) || Double.isInfinite(value)) {
            return "—";
        }
        if (decimals >= 0) {
            return new DecimalFormat("#,##0.00").format(value);
        }
        final double abs = Math.abs(value);
        if (abs != 0 && (abs >= 1e15 || abs < 1e-6)) {
            return new DecimalFormat("0.######E0").format(value);
        }
        final BigDecimal rounded = new BigDecimal(value).round(new MathContext(10));
        return new DecimalFormat("#,##0.##########").format(rounded);
    }

    /** Runs a callback when a spinner selection changes. */
    private static final class SimpleSelection implements AdapterView.OnItemSelectedListener {
        private final Runnable mRunnable;

        SimpleSelection(Runnable runnable) {
            mRunnable = runnable;
        }

        @Override
        public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
            mRunnable.run();
        }

        @Override
        public void onNothingSelected(AdapterView<?> parent) {
        }
    }
}
