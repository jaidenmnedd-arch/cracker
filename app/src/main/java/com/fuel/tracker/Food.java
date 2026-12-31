package com.fuel.tracker;

/** Nutrition values are for one "base"; a portion is some multiple (factor) of the base. */
final class Food {
    long id;
    boolean custom;
    String name, brand;
    double kcal, protein, carbs, fat;

    @Override public String toString() {
        return name + (brand.isEmpty() ? "" : "\n" + brand);
    }
}
