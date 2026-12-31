package com.fuel.tracker;

/** Nutrition values are for one "base"; a portion is some multiple (factor) of the base. */
final class Food {
    long id;
    boolean custom;
    String name, brand;
    double kcal, protein, carbs, fat;
    // Some restaurant menus only publish calories. Then protein, carbs and fat are 0 and this is false.
    boolean hasMacros = true;
    double[] nutrients = Nutrients.unknown();
    // Only for scanned products: how much one serving is, in "g" or "ml".
    double size;
    String unit = "", serving = "";

    String key() { return name + "\n" + brand; }

    @Override public String toString() {
        return name + (brand.isEmpty() ? "" : "\n" + brand);
    }
}
