package com.fuel.tracker;

import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;

/** The read-only food list shipped inside the app. */
final class FoodDb {
    private final SQLiteDatabase db;

    FoodDb(Context c) throws IOException {
        File out = c.getDatabasePath("foods.db");
        SharedPreferences p = c.getSharedPreferences("settings", Context.MODE_PRIVATE);
        long stamp = new File(c.getPackageCodePath()).lastModified();
        if (!out.exists() || p.getLong("foodStamp", 0) != stamp) {
            out.getParentFile().mkdirs();
            try (InputStream in = c.getAssets().open("foods.db");
                 OutputStream os = new FileOutputStream(out)) {
                byte[] buf = new byte[65536];
                int n;
                while ((n = in.read(buf)) > 0) os.write(buf, 0, n);
            }
            p.edit().putLong("foodStamp", stamp).apply();
        }
        db = SQLiteDatabase.openDatabase(out.getPath(), null, SQLiteDatabase.OPEN_READONLY);
    }

    private static final String SELECT = "SELECT id,name,brand,kcal,protein,carbs,fat,nutrients FROM food WHERE ";

    /** Plain ingredients (no brand) come before restaurant items; closest names first. */
    List<Food> search(String query, int limit) {
        String q = Text.norm(query);
        if (q.isEmpty()) return new ArrayList<>();
        StringBuilder where = new StringBuilder("1");
        List<String> args = new ArrayList<>();
        for (String word : q.split(" ")) {
            where.append(" AND search LIKE ?");
            args.add("%" + word + "%");
        }
        // How USDA names the everyday version of a food: "Bread, white", "Milk, whole", "Rice, cooked, NFS".
        List<String> everyday = new ArrayList<>();
        for (String ending : new String[]{"", " nfs", " cooked nfs", " white", " whole", " raw", " whole raw",
                " white cooked no added fat", " cooked"}) {
            everyday.add(q + ending);
        }
        args.addAll(everyday);
        args.add(q + ", %");
        args.add(q + "s, %");
        args.add(q + " %");
        args.add("% " + q + " %");
        return read(SELECT + where + " ORDER BY brand<>'', CASE WHEN search IN (?,?,?,?,?,?,?,?,?) THEN 0"
                + " WHEN name LIKE ? OR name LIKE ? THEN 1 WHEN search LIKE ? THEN 2"
                + " WHEN ' '||search||' ' LIKE ? THEN 3 ELSE 4 END, length(name), name LIMIT " + limit,
                args.toArray(new String[0]));
    }

    /** Looks a food up by name, because ids change when the food list is rebuilt. */
    Food find(String name, String brand) {
        List<Food> list = read(SELECT + "name=? AND brand=? LIMIT 1", new String[]{name, brand});
        return list.isEmpty() ? null : list.get(0);
    }

    private List<Food> read(String sql, String[] args) {
        List<Food> list = new ArrayList<>();
        try (Cursor c = db.rawQuery(sql, args)) {
            while (c.moveToNext()) {
                Food f = new Food();
                f.id = c.getLong(0);
                f.name = c.getString(1);
                f.brand = c.getString(2);
                f.kcal = c.getDouble(3);
                f.protein = c.getDouble(4);
                f.carbs = c.getDouble(5);
                f.fat = c.getDouble(6);
                f.hasMacros = !c.isNull(4) && !c.isNull(5) && !c.isNull(6);
                f.nutrients = Nutrients.decode(c.getString(7));
                list.add(f);
            }
        }
        return list;
    }

    List<Portion> portions(long foodId) {
        List<Portion> list = new ArrayList<>();
        try (Cursor c = db.rawQuery("SELECT label,factor FROM portion WHERE food_id=? ORDER BY sort",
                new String[]{String.valueOf(foodId)})) {
            while (c.moveToNext()) list.add(new Portion(c.getString(0), c.getDouble(1)));
        }
        return list;
    }
}
