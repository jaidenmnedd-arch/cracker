package com.fuel.tracker;

import java.util.Arrays;
import java.util.Locale;

/**
 * Fiber, sodium, vitamins and minerals. An array of COUNT numbers in a fixed order, where NaN means
 * "not known" (never zero). Plain Java so it can be tested.
 */
final class Nutrients {
    /** Order must match NUTRIENTS in tools/build_food_db.py. */
    static final String[] NAME = {"Fiber", "Sugars (total)", "Saturated fat", "Cholesterol", "Sodium",
            "Potassium", "Calcium", "Iron", "Magnesium", "Zinc", "Vitamin A", "Vitamin C", "Vitamin D",
            "Vitamin E", "Vitamin K", "Vitamin B6", "Vitamin B12", "Folate"};
    static final String[] UNIT = {"g", "g", "g", "mg", "mg", "mg", "mg", "mg", "mg", "mg", "mcg", "mg",
            "mcg", "mg", "mcg", "mg", "mcg", "mcg"};
    static final int COUNT = NAME.length;
    static final int FIBER = 0, SATFAT = 2, SODIUM = 4;

    /** FDA Daily Values for adults. 0 means there is no official number to aim for. */
    private static final double[] DAILY = {28, 0, 20, 300, 2300, 4700, 1300, 18, 420, 11, 900, 90, 20, 15,
            120, 1.7, 2.4, 400};

    static double daily(int i) { return DAILY[i]; }

    /** True for things to stay under; false for things to reach. */
    static boolean isLimit(int i) { return i >= SATFAT && i <= SODIUM; }

    static double[] unknown() {
        double[] values = new double[COUNT];
        Arrays.fill(values, Double.NaN);
        return values;
    }

    static double[] decode(String text) {
        double[] values = unknown();
        if (text == null) return values;
        String[] parts = text.split(",", -1);
        for (int i = 0; i < Math.min(parts.length, COUNT); i++) {
            try {
                if (!parts[i].isEmpty()) values[i] = Double.parseDouble(parts[i]);
            } catch (NumberFormatException ignored) {
                // leave it unknown
            }
        }
        return values;
    }

    /** Null when nothing at all is known. */
    static String encode(double[] values) {
        StringBuilder out = new StringBuilder();
        boolean any = false;
        for (int i = 0; i < COUNT; i++) {
            if (i > 0) out.append(',');
            if (!Double.isNaN(values[i])) {
                out.append(Math.round(values[i] * 1000) / 1000.0);
                any = true;
            }
        }
        return any ? out.toString() : null;
    }

    static double[] scale(double[] values, double factor) {
        double[] out = new double[COUNT];
        for (int i = 0; i < COUNT; i++) out[i] = values[i] * factor;
        return out;
    }

    static String number(double v) {
        return v < 10 && v != Math.rint(v) ? String.format(Locale.US, "%.1f", v)
                : String.format(Locale.US, "%,d", Math.round(v));
    }

    /**
     * One line of a day's report. total adds up only the foods that had a number (known out of foods),
     * so it can be lower than what was really eaten.
     */
    static String line(int i, double total, int known, int foods) {
        String head = NAME[i] + ": ";
        String goal = DAILY[i] == 0 ? "" : (isLimit(i) ? "limit " : "aim for ") + number(DAILY[i]) + " " + UNIT[i];
        if (known == 0) return head + (foods == 0 ? goal : "no data" + (goal.isEmpty() ? "" : " (" + goal + ")"));
        String out = head + number(total) + " " + UNIT[i];
        if (!goal.isEmpty()) out += "  (" + goal + ")";
        if (isLimit(i) && total > DAILY[i]) out += "  OVER THE LIMIT";
        if (known < foods) out += "\nAt least this much: only " + known + " of " + foods + " foods had a number";
        return out;
    }
}
