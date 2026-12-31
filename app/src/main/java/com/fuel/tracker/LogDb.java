package com.fuel.tracker;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** The user's own data: what was eaten, plus custom foods and saved meals. */
final class LogDb extends SQLiteOpenHelper {
    static final class Entry {
        long id;
        String text;
        double kcal, protein, carbs, fat;
    }

    LogDb(Context c) { super(c, "log.db", null, 1); }

    @Override public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE entry(id INTEGER PRIMARY KEY, day TEXT, text TEXT, kcal REAL, protein REAL, carbs REAL, fat REAL)");
        db.execSQL("CREATE TABLE custom(id INTEGER PRIMARY KEY, name TEXT, search TEXT, kcal REAL, protein REAL, carbs REAL, fat REAL)");
    }

    @Override public void onUpgrade(SQLiteDatabase db, int from, int to) { }

    static String today() { return LocalDate.now().toString(); }

    private static ContentValues values(double kcal, double protein, double carbs, double fat) {
        ContentValues v = new ContentValues();
        v.put("kcal", kcal);
        v.put("protein", protein);
        v.put("carbs", carbs);
        v.put("fat", fat);
        return v;
    }

    void add(String text, double kcal, double protein, double carbs, double fat) {
        ContentValues v = values(kcal, protein, carbs, fat);
        v.put("day", today());
        v.put("text", text);
        getWritableDatabase().insertOrThrow("entry", null, v);
    }

    void delete(long id) {
        getWritableDatabase().delete("entry", "id=?", new String[]{String.valueOf(id)});
    }

    List<Entry> entries(String day) {
        List<Entry> list = new ArrayList<>();
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT id,text,kcal,protein,carbs,fat FROM entry WHERE day=? ORDER BY id", new String[]{day})) {
            while (c.moveToNext()) {
                Entry e = new Entry();
                e.id = c.getLong(0);
                e.text = c.getString(1);
                e.kcal = c.getDouble(2);
                e.protein = c.getDouble(3);
                e.carbs = c.getDouble(4);
                e.fat = c.getDouble(5);
                list.add(e);
            }
        }
        return list;
    }

    double total(String day) {
        double sum = 0;
        for (Entry e : entries(day)) sum += e.kcal;
        return sum;
    }

    List<String> history() {
        List<String> list = new ArrayList<>();
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT day, SUM(kcal) FROM entry GROUP BY day ORDER BY day DESC LIMIT 90", null)) {
            while (c.moveToNext()) list.add(c.getString(0) + ":   " + Math.round(c.getDouble(1)) + " cal");
        }
        return list;
    }

    void addCustom(String name, double kcal, double protein, double carbs, double fat) {
        ContentValues v = values(kcal, protein, carbs, fat);
        v.put("name", name);
        v.put("search", Text.norm(name));
        getWritableDatabase().insertOrThrow("custom", null, v);
    }

    void deleteCustom(long id) {
        getWritableDatabase().delete("custom", "id=?", new String[]{String.valueOf(id)});
    }

    /** An empty query lists everything saved. */
    List<Food> searchCustom(String query) {
        List<Food> list = new ArrayList<>();
        StringBuilder where = new StringBuilder("1");
        List<String> args = new ArrayList<>();
        for (String word : Text.norm(query).split(" ")) {
            where.append(" AND search LIKE ?");
            args.add("%" + word + "%");
        }
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT id,name,kcal,protein,carbs,fat FROM custom WHERE " + where + " ORDER BY name",
                args.toArray(new String[0]))) {
            while (c.moveToNext()) {
                Food f = new Food();
                f.custom = true;
                f.id = c.getLong(0);
                f.name = c.getString(1);
                f.brand = "My foods and meals";
                f.kcal = c.getDouble(2);
                f.protein = c.getDouble(3);
                f.carbs = c.getDouble(4);
                f.fat = c.getDouble(5);
                list.add(f);
            }
        }
        return list;
    }
}
