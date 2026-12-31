package com.fuel.tracker;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Exercise list and the shapes of the muscle diagram. Plain Java. */
final class Workouts {
    static final String[] MUSCLES = {"Chest", "Shoulders", "Biceps", "Triceps", "Forearms", "Abs", "Obliques",
            "Traps", "Upper back (lats)", "Lower back", "Glutes", "Quads", "Hamstrings", "Calves"};
    static final int CHEST = 0, SHOULDERS = 1, BICEPS = 2, TRICEPS = 3, FOREARMS = 4, ABS = 5, OBLIQUES = 6,
            TRAPS = 7, BACK = 8, LOWER = 9, GLUTES = 10, QUADS = 11, HAMS = 12, CALVES = 13;

    static final class Exercise {
        final String name, sets, how;
        final int main;
        final int[] also;

        Exercise(int main, String name, String sets, String how, int... also) {
            this.main = main;
            this.name = name;
            this.sets = sets;
            this.how = how;
            this.also = also;
        }

        @Override public String toString() { return name; }
    }

    static final Exercise[] EXERCISES = {
        new Exercise(CHEST, "Push-up", "3 sets of 8-15", "Hands a bit wider than shoulders, body straight. Lower your chest near the floor and press up. Easier: hands on a bench or counter.", TRICEPS, SHOULDERS, ABS),
        new Exercise(CHEST, "Bench press", "3 sets of 6-10", "Lie with feet planted and shoulder blades pulled back. Lower the bar to mid-chest and press up. Use a spotter or safety bars.", TRICEPS, SHOULDERS),
        new Exercise(CHEST, "Incline dumbbell press", "3 sets of 8-12", "On a bench set at about 30 degrees, press the dumbbells up from chest level.", SHOULDERS, TRICEPS),
        new Exercise(CHEST, "Dumbbell fly", "3 sets of 10-15", "With elbows slightly bent, open your arms wide until you feel a chest stretch, then bring them together.", SHOULDERS),
        new Exercise(SHOULDERS, "Overhead press", "3 sets of 6-10", "Brace your stomach and press the weight from your shoulders straight overhead without leaning back.", TRICEPS, TRAPS, ABS),
        new Exercise(SHOULDERS, "Lateral raise", "3 sets of 12-15", "Lift light dumbbells out to the sides up to shoulder height, then lower slowly.", TRAPS),
        new Exercise(SHOULDERS, "Reverse fly", "3 sets of 12-15", "Hinge forward and raise light dumbbells out to the sides, squeezing the back of your shoulders.", BACK, TRAPS),
        new Exercise(BICEPS, "Dumbbell curl", "3 sets of 8-12", "Keep elbows by your sides and curl up without swinging.", FOREARMS),
        new Exercise(BICEPS, "Hammer curl", "3 sets of 8-12", "Curl with palms facing each other.", FOREARMS),
        new Exercise(BICEPS, "Chin-up", "3 sets of as many clean reps as you can", "Hang with palms toward you and pull until your chin clears the bar. Use a band or assist machine if needed.", BACK, FOREARMS),
        new Exercise(TRICEPS, "Triceps pushdown", "3 sets of 10-15", "At a cable or band, keep elbows pinned to your sides and straighten your arms."),
        new Exercise(TRICEPS, "Bench dip", "3 sets of 8-15", "Hands on a sturdy bench behind you, bend your elbows to lower, then press up. Stop if your shoulders hurt.", CHEST, SHOULDERS),
        new Exercise(TRICEPS, "Overhead triceps extension", "3 sets of 10-12", "Hold one dumbbell overhead with both hands, lower it behind your head, then straighten your arms."),
        new Exercise(FOREARMS, "Wrist curl", "3 sets of 12-20", "Rest forearms on your thighs, palms up, and curl the weight with your wrists only."),
        new Exercise(FOREARMS, "Farmer's carry", "3 walks of 30-40 seconds", "Hold a heavy weight in each hand and walk tall.", TRAPS, ABS),
        new Exercise(ABS, "Plank", "3 holds of 20-60 seconds", "On forearms and toes, keep a straight line and tighten your stomach.", SHOULDERS, LOWER),
        new Exercise(ABS, "Crunch", "3 sets of 12-20", "Lift your shoulders off the floor by curling your ribs toward your hips. Don't pull your neck."),
        new Exercise(ABS, "Hanging knee raise", "3 sets of 8-15", "Hang from a bar and raise your knees toward your chest without swinging.", FOREARMS, OBLIQUES),
        new Exercise(OBLIQUES, "Side plank", "3 holds of 20-45 seconds per side", "On one forearm, lift your hips so your body is straight.", ABS, SHOULDERS),
        new Exercise(OBLIQUES, "Russian twist", "3 sets of 10-20 per side", "Sit leaning back slightly and rotate your torso side to side.", ABS),
        new Exercise(TRAPS, "Shrug", "3 sets of 10-15", "Holding weights at your sides, lift your shoulders straight up, pause, and lower.", FOREARMS),
        new Exercise(TRAPS, "Face pull", "3 sets of 12-15", "Pull a rope or band toward your forehead with elbows high.", SHOULDERS, BACK),
        new Exercise(BACK, "Pull-up", "3 sets of as many clean reps as you can", "Hang with palms facing away and pull your chest toward the bar. Use a band or assist machine if needed.", BICEPS, FOREARMS),
        new Exercise(BACK, "Lat pulldown", "3 sets of 8-12", "Pull the bar to your upper chest, driving your elbows down.", BICEPS),
        new Exercise(BACK, "One-arm dumbbell row", "3 sets of 8-12 per side", "Brace one hand on a bench, keep your back flat, and pull the weight toward your hip.", BICEPS, TRAPS),
        new Exercise(LOWER, "Back extension", "3 sets of 10-15", "On a back extension bench, hinge down and raise until your body is straight.", GLUTES, HAMS),
        new Exercise(LOWER, "Bird dog", "3 sets of 8-10 per side", "On hands and knees, extend the opposite arm and leg without twisting.", ABS, GLUTES),
        new Exercise(LOWER, "Deadlift", "3 sets of 5-8", "Bar over mid-foot, back flat. Push the floor away and stand tall. Start light and learn the form first.", GLUTES, HAMS, TRAPS, FOREARMS),
        new Exercise(GLUTES, "Hip thrust", "3 sets of 8-12", "Upper back on a bench, drive your hips up and squeeze at the top.", HAMS),
        new Exercise(GLUTES, "Glute bridge", "3 sets of 12-20", "Lie on your back with knees bent and lift your hips.", HAMS, LOWER),
        new Exercise(GLUTES, "Lunge", "3 sets of 8-12 per leg", "Step forward, lower until both knees are bent, and push back up.", QUADS, HAMS),
        new Exercise(QUADS, "Squat", "3 sets of 6-12", "Feet about shoulder width. Sit down and back, knees following your toes, then stand. Start with bodyweight.", GLUTES, LOWER, ABS),
        new Exercise(QUADS, "Leg press", "3 sets of 10-15", "Lower the platform under control and press without locking your knees hard.", GLUTES),
        new Exercise(QUADS, "Step-up", "3 sets of 8-12 per leg", "Step onto a sturdy box, driving through the top foot.", GLUTES, CALVES),
        new Exercise(HAMS, "Romanian deadlift", "3 sets of 8-12", "Knees slightly bent, push your hips back with a flat back until your hamstrings stretch, then stand.", GLUTES, LOWER),
        new Exercise(HAMS, "Leg curl", "3 sets of 10-15", "On the machine, curl your heels toward you and lower slowly.", CALVES),
        new Exercise(CALVES, "Standing calf raise", "3 sets of 12-20", "Rise onto your toes, pause, and lower your heels fully."),
        new Exercise(CALVES, "Jump rope", "3 rounds of 30-60 seconds", "Small, soft hops on the balls of your feet.", QUADS, FOREARMS),
    };

    /** Exercises aimed at the muscle come first, then ones that also work it. */
    static List<Exercise> forMuscle(int muscle) {
        List<Exercise> list = new ArrayList<>();
        for (Exercise e : EXERCISES) if (e.main == muscle) list.add(e);
        for (Exercise e : EXERCISES) for (int m : e.also) if (m == muscle) list.add(e);
        return list;
    }

    static Exercise named(String name) {
        for (Exercise e : EXERCISES) if (e.name.equals(name)) return e;
        throw new IllegalArgumentException(name);
    }

    static final String[] ROUTINE_NAMES = {"Full body (beginner)", "No equipment, at home",
            "Push day: chest, shoulders, triceps", "Pull day: back, biceps", "Leg day", "Core"};
    private static final String[][] ROUTINES = {
        {"Squat", "Push-up", "One-arm dumbbell row", "Glute bridge", "Overhead press", "Plank"},
        {"Squat", "Push-up", "Lunge", "Glute bridge", "Bench dip", "Bird dog", "Side plank"},
        {"Bench press", "Overhead press", "Incline dumbbell press", "Lateral raise", "Triceps pushdown"},
        {"Lat pulldown", "One-arm dumbbell row", "Face pull", "Dumbbell curl", "Hammer curl"},
        {"Squat", "Romanian deadlift", "Leg press", "Leg curl", "Standing calf raise"},
        {"Plank", "Crunch", "Side plank", "Russian twist", "Bird dog"},
    };

    static List<Exercise> routine(int index) {
        List<Exercise> list = new ArrayList<>();
        for (String name : ROUTINES[index]) list.add(named(name));
        return list;
    }

    // ---------- diagram ----------

    static final float WIDTH = 220, HEIGHT = 250;

    /** An oval. muscle is -1 for the plain body outline. */
    static final class Shape {
        final int muscle;
        final float x, y, rx, ry;
        Shape(int muscle, float x, float y, float rx, float ry) {
            this.muscle = muscle; this.x = x; this.y = y; this.rx = rx; this.ry = ry;
        }
        boolean contains(float px, float py) {
            float dx = (px - x) / rx, dy = (py - y) / ry;
            return dx * dx + dy * dy <= 1;
        }
    }

    static final List<Shape> SHAPES = new ArrayList<>();

    /** dx is the distance from the figure's middle; anything off-centre is mirrored. */
    private static void oval(float centre, int muscle, float dx, float y, float rx, float ry) {
        SHAPES.add(new Shape(muscle, centre - dx, y, rx, ry));
        if (dx != 0) SHAPES.add(new Shape(muscle, centre + dx, y, rx, ry));
    }

    static {
        for (float c : Arrays.asList(55f, 165f)) {
            oval(c, -1, 0, 18, 11, 13);
            oval(c, -1, 0, 34, 7, 8);
            oval(c, -1, 0, 75, 24, 42);
            oval(c, -1, 0, 112, 22, 16);
            oval(c, -1, 31, 70, 8, 25);
            oval(c, -1, 38, 110, 6, 24);
            oval(c, -1, 41, 138, 4, 7);
            oval(c, -1, 12, 148, 11, 40);
            oval(c, -1, 13, 204, 8, 32);
            oval(c, -1, 14, 238, 7, 5);
        }
        float front = 55, back = 165;
        oval(front, TRAPS, 10, 40, 8, 4);
        oval(front, SHOULDERS, 27, 51, 9, 10);
        oval(front, CHEST, 11, 58, 11, 10);
        oval(front, BICEPS, 32, 74, 6, 14);
        oval(front, FOREARMS, 38, 108, 5, 19);
        for (int y = 78; y <= 106; y += 14) oval(front, ABS, 5, y, 4.5f, 6.5f);
        oval(front, OBLIQUES, 16, 90, 5, 18);
        oval(front, QUADS, 12, 148, 9, 31);
        oval(front, CALVES, 13, 202, 6, 22);

        oval(back, TRAPS, 0, 52, 15, 15);
        oval(back, SHOULDERS, 27, 51, 9, 10);
        oval(back, BACK, 13, 76, 10, 17);
        oval(back, TRICEPS, 32, 74, 6, 15);
        oval(back, FOREARMS, 38, 108, 5, 19);
        oval(back, LOWER, 0, 98, 11, 10);
        oval(back, GLUTES, 10, 117, 10, 11);
        oval(back, HAMS, 12, 155, 9, 26);
        oval(back, CALVES, 13, 202, 7, 23);
    }
}
