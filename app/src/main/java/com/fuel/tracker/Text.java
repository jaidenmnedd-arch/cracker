package com.fuel.tracker;

import java.util.Locale;

/** Plain-Java helpers (no Android), so they can be tested anywhere. */
final class Text {
    /** Must match norm() in tools/build_food_db.py. */
    static String norm(String s) {
        return s.toLowerCase(Locale.US).replace("'", "").replace("\u2019", "")
                .replaceAll("[^a-z0-9]+", " ").trim();
    }

    /** Accepts "2", "1.5", "1/2", "1 1/2". Returns -1 if invalid or not above zero. */
    static double amount(String s) {
        try {
            double total = 0;
            for (String part : s.trim().replace(',', '.').split("\\s+")) {
                int slash = part.indexOf('/');
                total += slash < 0 ? Double.parseDouble(part)
                        : Double.parseDouble(part.substring(0, slash)) / Double.parseDouble(part.substring(slash + 1));
            }
            return total > 0 && total < 100000 ? total : -1;
        } catch (NumberFormatException e) {
            return -1;
        }
    }
}
