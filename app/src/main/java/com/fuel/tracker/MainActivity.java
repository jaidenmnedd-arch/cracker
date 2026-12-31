package com.fuel.tracker;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.TimePickerDialog;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import com.google.mlkit.vision.barcode.common.Barcode;
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions;
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning;

import org.json.JSONException;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class MainActivity extends Activity {
    private FoodDb foods;
    private LogDb log;
    private String screen = "home";
    private Runnable fitnessBack; // where Back goes from a fitness screen

    // The meal being built; mealName is null when not building one.
    private String mealName;
    private final List<String> mealLines = new ArrayList<>();
    private Food mealTotal;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        log = new LogDb(this);
        try {
            foods = new FoodDb(this);
        } catch (IOException e) {
            toast("Could not load the food list: " + e.getMessage());
        }
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
        }
        Notifier.schedule(this);
    }

    @Override protected void onResume() {
        super.onResume();
        Notifier.update(this);
        if (screen.equals("home")) home();
    }

    @Override public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
        Notifier.update(this);
    }

    @Override public void onBackPressed() {
        if (screen.equals("fitness")) fitnessBack.run();
        else if ((screen.equals("search") || screen.equals("custom")) && mealName != null) meal();
        else if (!screen.equals("home")) {
            mealName = null;
            home();
        } else super.onBackPressed();
    }

    // ---------- small view helpers ----------

    private LinearLayout page(String id, String title) {
        screen = id;
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (16 * getResources().getDisplayMetrics().density);
        root.setPadding(pad, pad, pad, pad);
        text(root, title, 24);
        setContentView(root);
        return root;
    }

    private TextView text(LinearLayout parent, String s, int size) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setPadding(0, 8, 0, 8);
        parent.addView(t);
        return t;
    }

    private Button button(LinearLayout parent, String label, View.OnClickListener action) {
        Button b = new Button(this);
        b.setText(label);
        b.setOnClickListener(action);
        parent.addView(b);
        return b;
    }

    private EditText input(LinearLayout parent, String hint, boolean number) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setSingleLine(true);
        e.setInputType(number ? InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL
                : InputType.TYPE_CLASS_TEXT);
        parent.addView(e);
        return e;
    }

    private <T> ListView list(LinearLayout parent, List<T> items) {
        ListView v = new ListView(this);
        v.setAdapter(new ArrayAdapter<T>(this, android.R.layout.simple_list_item_1, items));
        parent.addView(v, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        return v;
    }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }

    // ---------- screens ----------

    private void home() {
        final List<LogDb.Entry> entries = log.entries(LogDb.today());
        double kcal = 0, protein = 0, carbs = 0, fat = 0;
        int noMacros = 0;
        List<String> rows = new ArrayList<>();
        for (LogDb.Entry e : entries) {
            kcal += e.kcal;
            protein += e.protein;
            carbs += e.carbs;
            fat += e.fat;
            if (!e.hasMacros) noMacros++;
            rows.add(e.text + "\n" + Math.round(e.kcal) + " cal");
        }
        LinearLayout root = page("home", Notifier.summary(this, kcal));
        android.content.SharedPreferences saved = Notifier.prefs(this);
        int goal = saved.getInt("goal", 0);
        if (goal > 0) {
            double pounds = Text.amount(saved.getString("pounds", ""));
            int[] aim = Body.macros(goal, Math.max(0, pounds), saved.getInt("plan", 0));
            text(root, String.format(Locale.US, "Protein %.0f of %d g\nCarbs %.0f of %d g\nFat %.0f of %d g",
                    protein, aim[0], carbs, aim[1], fat, aim[2]), 16);
        } else {
            text(root, String.format(Locale.US, "Protein %.0f g   Carbs %.0f g   Fat %.0f g", protein, carbs, fat), 15);
            text(root, "Set a goal with the calculator to see how much of each to aim for.", 13);
        }
        if (noMacros > 0) {
            text(root, noMacros + " of today's foods only list calories, so protein, carbs and fat are low.", 13);
        }
        text(root, nutrientLine(entries, Nutrients.SODIUM), 16);
        button(root, "Sodium, vitamins and minerals", v -> nutrients());
        button(root, "Add food", v -> search());
        button(root, "Scan barcode", v -> scan());
        button(root, "Build a meal", v -> newMeal());
        button(root, "Create my own food", v -> customFood(null));
        button(root, "Fitness", v -> fitness());
        button(root, "History", v -> history());
        button(root, "Calorie goal calculator", v -> calculator());
        button(root, "Settings", v -> settings());
        list(root, rows).setOnItemClickListener((parent, view, pos, id) ->
                new AlertDialog.Builder(this).setMessage("Remove \"" + entries.get(pos).text + "\"?")
                        .setPositiveButton("Remove", (d, w) -> {
                            log.delete(entries.get(pos).id);
                            Notifier.update(this);
                            home();
                        })
                        .setNegativeButton("Keep", null).show());
    }

    private static String nutrientLine(List<LogDb.Entry> entries, int which) {
        double total = 0;
        int known = 0;
        for (LogDb.Entry e : entries) {
            if (!Double.isNaN(e.nutrients[which])) {
                total += e.nutrients[which];
                known++;
            }
        }
        return Nutrients.line(which, total, known, entries.size());
    }

    private void nutrients() {
        LinearLayout root = page("nutrients", "Today's nutrients");
        List<LogDb.Entry> entries = log.entries(LogDb.today());
        List<String> rows = new ArrayList<>();
        rows.add("These are general adult Daily Values from the FDA. Your needs may differ, so ask a "
                + "doctor if you have a health condition. Missing data is not the same as zero.");
        for (int i = 0; i < Nutrients.COUNT; i++) rows.add(nutrientLine(entries, i));
        list(root, rows);
    }

    private void search() {
        LinearLayout root = page("search", mealName == null ? "Add food" : "Add to " + mealName);
        EditText box = input(root, "Search, e.g. rice cooked, or mcdonalds fries", false);
        button(root, "Scan barcode", v -> scan());
        final List<Food> results = new ArrayList<>();
        final ListView view = list(root, results);
        final ArrayAdapter<?> adapter = (ArrayAdapter<?>) view.getAdapter();
        final Runnable refresh = () -> {
            String q = box.getText().toString();
            results.clear();
            // Foods picked before go first, then your own, then the built-in list.
            List<Food> all = new ArrayList<>();
            for (String[] r : log.recent(q, 20)) {
                Food f = r[1].equals(LogDb.MINE) ? log.customNamed(r[0])
                        : foods == null ? null : foods.find(r[0], r[1]);
                if (f != null) all.add(f);
            }
            all.addAll(log.searchCustom(q));
            if (foods != null && q.trim().length() >= 2) all.addAll(foods.search(q, 200));
            Set<String> seen = new HashSet<>();
            for (Food f : all) if (seen.add(f.key())) results.add(f);
            adapter.notifyDataSetChanged();
        };
        box.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(Editable s) { refresh.run(); }
        });
        view.setOnItemClickListener((parent, v, pos, id) -> amount(results.get(pos)));
        view.setOnItemLongClickListener((parent, v, pos, id) -> {
            Food f = results.get(pos);
            if (!f.custom) return false;
            new AlertDialog.Builder(this).setMessage("Delete saved item \"" + f.name + "\"?")
                    .setPositiveButton("Delete", (d, w) -> {
                        log.deleteCustom(f.id);
                        refresh.run();
                    })
                    .setNegativeButton("Keep", null).show();
            return true;
        });
        refresh.run();
    }

    private void amount(Food food) {
        List<Portion> portions = new ArrayList<>();
        if (food.custom && food.size > 0) {
            boolean liquid = food.unit.equals("ml");
            portions.add(new Portion(food.serving, 1));
            portions.add(new Portion(liquid ? "mL" : "gram", 1 / food.size));
            portions.add(new Portion(liquid ? "fl oz" : "ounce (weight)", (liquid ? 29.5735 : 28.3495) / food.size));
        } else if (food.custom) portions.add(new Portion("serving / meal", 1));
        else portions.addAll(foods.portions(food.id));

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(40, 20, 40, 0);
        EditText qty = input(box, "How many? (2, 1.5, 1/2)", false);
        qty.setText("1");
        qty.setSelectAllOnFocus(true);
        Spinner unit = new Spinner(this);
        unit.setAdapter(new ArrayAdapter<Portion>(this, android.R.layout.simple_spinner_dropdown_item, portions));
        box.addView(unit);
        TextView preview = text(box, "", 18);
        final Runnable show = () -> {
            double n = Text.amount(qty.getText().toString());
            Portion p = (Portion) unit.getSelectedItem();
            preview.setText(n < 0 || p == null ? "Enter an amount" : describe(food, p.factor * n));
        };
        qty.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(Editable s) { show.run(); }
        });
        unit.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(android.widget.AdapterView<?> a, View v, int pos, long id) { show.run(); }
            @Override public void onNothingSelected(android.widget.AdapterView<?> a) { }
        });

        new AlertDialog.Builder(this).setTitle(food.name).setView(box)
                .setPositiveButton("Add", (d, w) -> {
                    double n = Text.amount(qty.getText().toString());
                    Portion p = (Portion) unit.getSelectedItem();
                    if (n < 0 || p == null) {
                        toast("Nothing added: that amount wasn't a number");
                        return;
                    }
                    double m = p.factor * n;
                    log.used(food);
                    String line = food.name + " (" + qty.getText().toString().trim() + " x " + p.label + ")";
                    Food eaten = new Food();
                    eaten.kcal = food.kcal * m;
                    eaten.protein = food.protein * m;
                    eaten.carbs = food.carbs * m;
                    eaten.fat = food.fat * m;
                    eaten.hasMacros = food.hasMacros;
                    eaten.nutrients = Nutrients.scale(food.nutrients, m);
                    if (mealName == null) {
                        log.add(line, eaten);
                        Notifier.update(this);
                        home();
                    } else {
                        addToMeal(eaten);
                        mealLines.add(line);
                        meal();
                    }
                })
                .setNegativeButton("Cancel", null).show();
    }

    private static String describe(Food food, double m) {
        String out = Math.round(food.kcal * m) + " cal";
        if (food.hasMacros) {
            out += String.format(Locale.US, "\nProtein %.0f g, carbs %.0f g, fat %.0f g",
                    food.protein * m, food.carbs * m, food.fat * m);
        } else out += "\nProtein, carbs and fat not listed";
        double sodium = food.nutrients[Nutrients.SODIUM] * m;
        return out + "\nSodium " + (Double.isNaN(sodium) ? "not listed" : Nutrients.number(sodium) + " mg");
    }

    /** A meal's value is unknown if any ingredient's is, so it is never understated. */
    private void addToMeal(Food f) {
        if (mealLines.isEmpty()) {
            mealTotal = f;
            return;
        }
        mealTotal.kcal += f.kcal;
        mealTotal.protein += f.protein;
        mealTotal.carbs += f.carbs;
        mealTotal.fat += f.fat;
        mealTotal.hasMacros &= f.hasMacros;
        for (int i = 0; i < Nutrients.COUNT; i++) mealTotal.nutrients[i] += f.nutrients[i];
    }

    private void newMeal() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        EditText name = input(box, "Meal name, e.g. my breakfast", false);
        new AlertDialog.Builder(this).setTitle("Build a meal").setView(box)
                .setPositiveButton("Next", (d, w) -> {
                    String n = name.getText().toString().trim();
                    if (n.isEmpty()) return;
                    mealName = n;
                    mealLines.clear();
                    mealTotal = new Food();
                    meal();
                })
                .setNegativeButton("Cancel", null).show();
    }

    private void meal() {
        LinearLayout root = page("meal", mealName);
        text(root, Math.round(mealTotal.kcal) + " cal in one meal", 18);
        button(root, "Add ingredient", v -> search());
        button(root, "Save meal", v -> {
            if (mealLines.isEmpty()) {
                toast("Add at least one ingredient first");
                return;
            }
            mealTotal.name = mealName;
            log.addCustom(mealTotal, null);
            toast("Saved. Find it under Add food, then enter how many you ate.");
            mealName = null;
            home();
        });
        list(root, new ArrayList<>(mealLines));
    }

    private void scan() {
        GmsBarcodeScannerOptions options = new GmsBarcodeScannerOptions.Builder()
                .setBarcodeFormats(Barcode.FORMAT_EAN_13, Barcode.FORMAT_EAN_8,
                        Barcode.FORMAT_UPC_A, Barcode.FORMAT_UPC_E)
                .enableAutoZoom()
                .build();
        GmsBarcodeScanning.getClient(this, options).startScan()
                .addOnSuccessListener(code -> scanned(code.getRawValue()))
                .addOnFailureListener(e -> toast("Scanner unavailable. Check your internet and try again "
                        + "in a minute: " + e.getMessage()));
    }

    private void scanned(String code) {
        if (code == null || !code.matches("[0-9]+")) return;
        Food saved = log.byBarcode(code);
        if (saved != null) {
            amount(saved);
            return;
        }
        toast("Looking up " + code + "...");
        String from = screen;
        new Thread(() -> {
            Food found = null;
            boolean failed = false;
            try {
                found = OpenFoodFacts.lookup(code);
            } catch (IOException | JSONException e) {
                failed = true;
            }
            final Food food = found;
            final boolean error = failed;
            runOnUiThread(() -> {
                // Do nothing if the user has moved on while we were waiting.
                if (isFinishing() || !screen.equals(from)) return;
                if (error) toast("Could not reach Open Food Facts. Check your internet and scan again.");
                else if (food == null) {
                    toast("No nutrition info for this one. Copy it from the label and it will be remembered.");
                    customFood(code);
                } else amount(log.addCustom(food, code));
            });
        }).start();
    }

    /** barcode is null unless this follows a scan that found nothing. */
    private void customFood(String barcode) {
        LinearLayout root = page("custom", "Create my own food");
        text(root, "Enter the values for one serving, as printed on the label.", 15);
        EditText name = input(root, "Name", false);
        EditText kcal = input(root, "Calories", true);
        EditText protein = input(root, "Protein g (optional)", true);
        EditText carbs = input(root, "Carbs g (optional)", true);
        EditText fat = input(root, "Fat g (optional)", true);
        EditText sodium = input(root, "Sodium mg (optional)", true);
        EditText fiber = input(root, "Fiber g (optional)", true);
        EditText sugar = input(root, "Sugars g (optional)", true);
        EditText satfat = input(root, "Saturated fat g (optional)", true);
        button(root, "Save", v -> {
            Food f = new Food();
            f.name = name.getText().toString().trim();
            f.kcal = Text.amount(kcal.getText().toString());
            if (f.name.isEmpty() || f.kcal < 0) {
                toast("A name and calories are needed");
                return;
            }
            f.protein = optional(protein);
            f.carbs = optional(carbs);
            f.fat = optional(fat);
            f.hasMacros = !blank(protein) || !blank(carbs) || !blank(fat);
            EditText[] extra = {fiber, sugar, satfat, null, sodium}; // in Nutrients order
            for (int i = 0; i < extra.length; i++) {
                if (extra[i] != null && !blank(extra[i])) f.nutrients[i] = optional(extra[i]);
            }
            log.addCustom(f, barcode);
            if (mealName == null) home();
            else meal();
            if (barcode != null) amount(f);
        });
    }

    private static boolean blank(EditText e) {
        return e.getText().toString().trim().isEmpty();
    }

    private double optional(EditText e) {
        return Math.max(0, Text.amount(e.getText().toString()));
    }

    private void calculator() {
        LinearLayout form = page("calculator", "Calorie goal calculator");
        android.widget.ScrollView scroll = new android.widget.ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(root);
        form.addView(scroll);

        android.content.SharedPreferences saved = Notifier.prefs(this);
        text(root, "An estimate for adults, not medical advice. Your details stay on this phone.", 15);
        EditText age = input(root, "Age (years)", true);
        EditText feet = input(root, "Height: feet", true);
        EditText inches = input(root, "Height: inches", true);
        EditText pounds = input(root, "Weight (pounds)", true);
        age.setText(saved.getString("age", ""));
        feet.setText(saved.getString("feet", ""));
        inches.setText(saved.getString("inches", ""));
        pounds.setText(saved.getString("pounds", ""));
        text(root, "Sex (the formula differs)", 15);
        Spinner sex = spinner(root, new String[]{"Female", "Male"}, saved.getInt("sex", 0));
        text(root, "How active are you?", 15);
        Spinner activity = spinner(root, Body.ACTIVITY, saved.getInt("activity", 0));
        text(root, "What do you want to do?", 15);
        Spinner plan = spinner(root, Body.PLAN, saved.getInt("plan", 0));
        TextView result = new TextView(this);

        button(root, "Calculate and set as my goal", v -> {
            int years = (int) Text.amount(age.getText().toString());
            double height = 12 * optional(feet) + optional(inches);
            double weight = Text.amount(pounds.getText().toString());
            if (years > 0 && years < 18) {
                result.setText("This calculator is for adults. Ask a doctor about a goal that fits you.");
                return;
            }
            if (years < 18 || years > 100 || height < 48 || height > 90 || weight < 60 || weight > 700) {
                result.setText("Check your age, height and weight.");
                return;
            }
            boolean male = sex.getSelectedItemPosition() == 1;
            int level = activity.getSelectedItemPosition(), choice = plan.getSelectedItemPosition();
            int keep = Body.maintenance(male, years, weight, height, level);
            int goal = Body.goal(male, years, weight, height, level, choice);
            String note = "";
            if (Body.deficit(choice) > 0 && Body.bmi(weight, height) < 18.5) {
                note = "\n\nYour weight is in the underweight range, so no deficit was set. Please talk to a doctor.";
            } else if (Body.deficit(choice) > 0 && keep - goal < Body.deficit(choice)) {
                note = "\n\nThe cut was made smaller so your goal does not go too low.";
            }
            int[] aim = Body.macros(goal, weight, choice);
            result.setText("You burn about " + keep + " calories a day.\nYour goal: " + goal
                    + (goal > keep ? "\nExtra: " + (goal - keep) : "\nDeficit: " + (keep - goal)) + " a day"
                    + "\nEach day aim for about " + aim[0] + " g protein, " + aim[1] + " g carbs and "
                    + aim[2] + " g fat." + note);
            saved.edit().putString("age", age.getText().toString()).putString("feet", feet.getText().toString())
                    .putString("inches", inches.getText().toString()).putString("pounds", pounds.getText().toString())
                    .putInt("sex", male ? 1 : 0).putInt("activity", level).putInt("plan", choice)
                    .putInt("goal", goal).apply();
            Notifier.update(this);
        });
        result.setTextSize(18);
        root.addView(result);
    }

    private Spinner spinner(LinearLayout parent, String[] choices, int selected) {
        Spinner s = new Spinner(this);
        s.setAdapter(new ArrayAdapter<String>(this, android.R.layout.simple_spinner_dropdown_item, choices));
        s.setSelection(selected);
        parent.addView(s);
        return s;
    }

    private void fitness() {
        LinearLayout root = page("fitness", "Fitness");
        fitnessBack = this::home;
        button(root, "Body building", v -> bodyBuilding());
        button(root, "Common workouts", v -> routines());
        text(root, "Warm up first, start light, and stop if something hurts sharply.", 15);
    }

    private void bodyBuilding() {
        LinearLayout root = page("fitness", "Body building");
        fitnessBack = this::fitness;
        text(root, "Tap a muscle", 16);
        root.addView(new BodyView(this, this::muscle, -1),
                new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        button(root, "Pick from a list instead", v -> new AlertDialog.Builder(this)
                .setItems(Workouts.MUSCLES, (d, which) -> muscle(which)).show());
    }

    private void muscle(int muscle) {
        LinearLayout root = page("fitness", Workouts.MUSCLES[muscle]);
        fitnessBack = this::bodyBuilding;
        List<String> rows = new ArrayList<>();
        final List<Workouts.Exercise> exercises = Workouts.forMuscle(muscle);
        for (Workouts.Exercise e : exercises) {
            rows.add(e.name + "\n" + (e.main == muscle ? "Main target" : "Also works it") + " - " + e.sets);
        }
        list(root, rows).setOnItemClickListener((parent, view, pos, id) -> exercise(exercises.get(pos)));
    }

    private void routines() {
        LinearLayout root = page("fitness", "Common workouts");
        fitnessBack = this::fitness;
        list(root, new ArrayList<>(java.util.Arrays.asList(Workouts.ROUTINE_NAMES)))
                .setOnItemClickListener((parent, view, pos, id) -> routine(pos));
    }

    private void routine(int index) {
        LinearLayout root = page("fitness", Workouts.ROUTINE_NAMES[index]);
        fitnessBack = this::routines;
        final List<Workouts.Exercise> exercises = Workouts.routine(index);
        List<String> rows = new ArrayList<>();
        for (Workouts.Exercise e : exercises) rows.add(e.name + "\n" + e.sets);
        list(root, rows).setOnItemClickListener((parent, view, pos, id) -> exercise(exercises.get(pos)));
    }

    private void exercise(Workouts.Exercise e) {
        StringBuilder also = new StringBuilder();
        for (int m : e.also) also.append(also.length() == 0 ? "" : ", ").append(Workouts.MUSCLES[m]);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(40, 10, 40, 0);
        float density = getResources().getDisplayMetrics().density;
        box.addView(new BodyView(this, null, e.main, e.also), new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, (int) (230 * density)));
        text(box, e.sets + "\n\n" + e.how + "\n\nMain (red): " + Workouts.MUSCLES[e.main]
                + (also.length() == 0 ? "" : "\nAlso (orange): " + also), 15);
        android.widget.ScrollView scroll = new android.widget.ScrollView(this);
        scroll.addView(box);
        new AlertDialog.Builder(this).setTitle(e.name).setView(scroll).setPositiveButton("Close", null).show();
    }

    private void history() {
        LinearLayout root = page("history", "History");
        list(root, log.history());
    }

    private void settings() {
        LinearLayout root = page("settings", "Settings");
        EditText goal = input(root, "Daily calorie goal (leave empty for none)", true);
        int current = Notifier.prefs(this).getInt("goal", 0);
        if (current > 0) goal.setText(String.valueOf(current));
        CheckBox persistent = new CheckBox(this);
        persistent.setText("Always show today's calories in notifications");
        persistent.setChecked(Notifier.prefs(this).getBoolean("persistent", true));
        root.addView(persistent);
        CheckBox reminder = new CheckBox(this);
        reminder.setText("Daily reminder");
        reminder.setChecked(Notifier.prefs(this).getBoolean("reminder", true));
        root.addView(reminder);
        button(root, "Choose reminder time", v -> new TimePickerDialog(this, (picker, hour, minute) -> {
            Notifier.prefs(this).edit().putInt("hour", hour).putInt("minute", minute).apply();
            Notifier.schedule(this);
            toast(String.format(Locale.US, "Reminder set for %02d:%02d", hour, minute));
        }, Notifier.prefs(this).getInt("hour", 19), Notifier.prefs(this).getInt("minute", 0), false).show());
        button(root, "Save", v -> {
            double g = Text.amount(goal.getText().toString());
            Notifier.prefs(this).edit().putInt("goal", g < 0 ? 0 : (int) g)
                    .putBoolean("persistent", persistent.isChecked())
                    .putBoolean("reminder", reminder.isChecked()).apply();
            Notifier.schedule(this);
            Notifier.update(this);
            home();
        });
        text(root, "Food data: USDA FoodData Central (FNDDS and Branded Foods, public domain). Restaurant menus: NutriScan "
                + "(nutriscan.app/research/fast-food-calories-by-country), Calo Coach Score "
                + "(caloaiapp.com/coach-score-index) and dailyappslab (github.com/dailyappslab/fast-food-protein-us), "
                + "all CC BY 4.0. Older restaurant numbers: NYC Health Department MenuStat. Scanned products: "
                + "Open Food Facts (openfoodfacts.org, ODbL).", 13);
    }
}
