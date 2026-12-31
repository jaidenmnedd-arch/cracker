package com.fuel.tracker;

/** Calorie estimates for adults (Mifflin-St Jeor equation). Plain Java so it can be tested. */
final class Body {
    static final String[] ACTIVITY = {"Mostly sitting", "Light exercise 1-3 days a week",
            "Exercise 3-5 days a week", "Hard exercise 6-7 days a week", "Very physical job or training"};
    private static final double[] FACTOR = {1.2, 1.375, 1.55, 1.725, 1.9};

    static final String[] PLAN = {"Keep my weight", "Lose about 0.5 lb a week", "Lose about 1 lb a week",
            "Build muscle (eat a bit more)"};
    private static final int[] DEFICIT = {0, 250, 500, -250}; // negative means extra food

    static int deficit(int plan) { return DEFICIT[plan]; }

    static double bmi(double pounds, double inches) {
        return 703 * pounds / (inches * inches);
    }

    /** Estimated calories burned per day. */
    static int maintenance(boolean male, int age, double pounds, double inches, int activity) {
        double rest = 10 * (pounds * 0.45359237) + 6.25 * (inches * 2.54) - 5 * age + (male ? 5 : -161);
        return (int) Math.round(rest * FACTOR[activity]);
    }

    /** Lowest goal the app will suggest without medical supervision. */
    static int floor(boolean male) { return male ? 1500 : 1200; }

    /** Daily goal for a plan. Never cuts below the floor, and no cut if already underweight. */
    static int goal(boolean male, int age, double pounds, double inches, int activity, int plan) {
        int keep = maintenance(male, age, pounds, inches, activity);
        if (DEFICIT[plan] <= 0) return keep - DEFICIT[plan];
        if (bmi(pounds, inches) < 18.5) return keep;
        return Math.max(keep - DEFICIT[plan], Math.min(keep, floor(male)));
    }

    /**
     * Grams of {protein, carbs, fat} to aim for in a day. With a weight, protein is about 0.55 g per
     * pound to stay the same and 0.73 g when losing or building; fat is 30% of calories and carbs are
     * the rest. Without one (pounds 0), a plain 20/50/30 split of the calories.
     */
    static int[] macros(int calories, double pounds, int plan) {
        double protein = pounds > 0
                ? Math.min(pounds * (plan == 0 ? 0.55 : 0.73), calories * 0.30 / 4)
                : calories * 0.20 / 4;
        double fat = calories * 0.30 / 9;
        double carbs = (calories - protein * 4 - fat * 9) / 4;
        return new int[]{(int) Math.round(protein), (int) Math.round(carbs), (int) Math.round(fat)};
    }
}
