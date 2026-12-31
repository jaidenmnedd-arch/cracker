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

    List<Food> search(String query, int limit) {
        List<Food> list = new ArrayList<>();
        String q = Text.norm(query);
        if (q.isEmpty()) return list;
        StringBuilder where = new StringBuilder("1");
        List<String> args = new ArrayList<>();
        for (String word : q.split(" ")) {
            where.append(" AND search LIKE ?");
            args.add("%" + word + "%");
        }
        args.add(q + "%");
        try (Cursor c = db.rawQuery("SELECT id,name,brand,kcal,protein,carbs,fat FROM food WHERE " + where
                + " ORDER BY (search LIKE ?) DESC, length(name), name LIMIT " + limit,
                args.toArray(new String[0]))) {
            while (c.moveToNext()) {
                Food f = new Food();
                f.id = c.getLong(0);
                f.name = c.getString(1);
                f.brand = c.getString(2);
                f.kcal = c.getDouble(3);
                f.protein = c.getDouble(4);
                f.carbs = c.getDouble(5);
                f.fat = c.getDouble(6);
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
