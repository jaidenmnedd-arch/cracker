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
        boolean hasMacros;
        double[] nutrients;
    }

    LogDb(Context c) { super(c, "log.db", null, 3); }

    @Override public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE entry(id INTEGER PRIMARY KEY, day TEXT, text TEXT, kcal REAL, protein REAL, carbs REAL, fat REAL)");
        db.execSQL("CREATE TABLE custom(id INTEGER PRIMARY KEY, name TEXT, search TEXT, kcal REAL, protein REAL, carbs REAL, fat REAL)");
        onUpgrade(db, 1, 3);
    }

    /** Only ever add to the tables here, so nobody's saved data is lost. */
    @Override public void onUpgrade(SQLiteDatabase db, int from, int to) {
        if (from < 2) {
            db.execSQL("ALTER TABLE custom ADD COLUMN barcode TEXT");
            db.execSQL("ALTER TABLE custom ADD COLUMN size REAL DEFAULT 0");
            db.execSQL("ALTER TABLE custom ADD COLUMN unit TEXT DEFAULT ''");
            db.execSQL("ALTER TABLE custom ADD COLUMN serving TEXT DEFAULT ''");
            db.execSQL("CREATE TABLE recent(name TEXT, brand TEXT, search TEXT, used INTEGER, PRIMARY KEY(name, brand))");
        }
        if (from < 3) {
            db.execSQL("ALTER TABLE entry ADD COLUMN nutrients TEXT");
            db.execSQL("ALTER TABLE custom ADD COLUMN nutrients TEXT");
        }
    }

    static final String MINE = "My foods and meals";

    /** Records that a food was picked, so search can show it first next time. */
    void used(Food f) {
        ContentValues v = new ContentValues();
        v.put("name", f.name);
        v.put("brand", f.brand);
        v.put("search", Text.norm(f.custom ? f.name : f.name + " " + f.brand));
        v.put("used", System.currentTimeMillis());
        getWritableDatabase().replace("recent", null, v);
    }

    /** Matching {name, brand} pairs, newest first. An empty query matches everything. */
    List<String[]> recent(String query, int limit) {
        StringBuilder where = new StringBuilder("1");
        List<String> args = new ArrayList<>();
        for (String word : Text.norm(query).split(" ")) {
            where.append(" AND search LIKE ?");
            args.add("%" + word + "%");
        }
        List<String[]> list = new ArrayList<>();
        try (Cursor c = getReadableDatabase().rawQuery("SELECT name,brand FROM recent WHERE " + where
                + " ORDER BY used DESC LIMIT " + limit, args.toArray(new String[0]))) {
            while (c.moveToNext()) list.add(new String[]{c.getString(0), c.getString(1)});
        }
        return list;
    }

    static String today() { return LocalDate.now().toString(); }

    /** Unknown macros are stored as NULL. */
    private static ContentValues values(Food f) {
        ContentValues v = new ContentValues();
        v.put("kcal", f.kcal);
        v.put("protein", f.hasMacros ? (Double) f.protein : null);
        v.put("carbs", f.hasMacros ? (Double) f.carbs : null);
        v.put("fat", f.hasMacros ? (Double) f.fat : null);
        v.put("nutrients", Nutrients.encode(f.nutrients));
        return v;
    }

    /** amount holds the totals for what was eaten. */
    void add(String text, Food amount) {
        ContentValues v = values(amount);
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
                "SELECT id,text,kcal,protein,carbs,fat,nutrients FROM entry WHERE day=? ORDER BY id", new String[]{day})) {
            while (c.moveToNext()) {
                Entry e = new Entry();
                e.id = c.getLong(0);
                e.text = c.getString(1);
                e.kcal = c.getDouble(2);
                e.protein = c.getDouble(3);
                e.carbs = c.getDouble(4);
                e.fat = c.getDouble(5);
                e.hasMacros = !c.isNull(3);
                e.nutrients = Nutrients.decode(c.getString(6));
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

    /** Saves the food and returns it ready to be logged. */
    Food addCustom(Food f, String barcode) {
        ContentValues v = values(f);
        v.put("name", f.name);
        v.put("search", Text.norm(f.name));
        v.put("barcode", barcode);
        v.put("size", f.size);
        v.put("unit", f.unit);
        v.put("serving", f.serving);
        f.id = getWritableDatabase().insertOrThrow("custom", null, v);
        f.custom = true;
        f.brand = MINE;
        return f;
    }

    void deleteCustom(long id) {
        getWritableDatabase().delete("custom", "id=?", new String[]{String.valueOf(id)});
    }

    /** An empty query lists everything saved. */
    List<Food> searchCustom(String query) {
        StringBuilder where = new StringBuilder("1");
        List<String> args = new ArrayList<>();
        for (String word : Text.norm(query).split(" ")) {
            where.append(" AND search LIKE ?");
            args.add("%" + word + "%");
        }
        return readCustom(where + " ORDER BY name", args.toArray(new String[0]));
    }

    Food byBarcode(String barcode) {
        List<Food> list = readCustom("barcode=? ORDER BY id DESC LIMIT 1", new String[]{barcode});
        return list.isEmpty() ? null : list.get(0);
    }

    Food customNamed(String name) {
        List<Food> list = readCustom("name=? ORDER BY id DESC LIMIT 1", new String[]{name});
        return list.isEmpty() ? null : list.get(0);
    }

    private List<Food> readCustom(String where, String[] args) {
        List<Food> list = new ArrayList<>();
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT id,name,kcal,protein,carbs,fat,size,unit,serving,nutrients FROM custom WHERE " + where, args)) {
            while (c.moveToNext()) {
                Food f = new Food();
                f.custom = true;
                f.id = c.getLong(0);
                f.name = c.getString(1);
                f.brand = MINE;
                f.kcal = c.getDouble(2);
                f.protein = c.getDouble(3);
                f.carbs = c.getDouble(4);
                f.fat = c.getDouble(5);
                f.size = c.getDouble(6);
                f.unit = c.getString(7);
                f.serving = c.getString(8);
                f.hasMacros = !c.isNull(3);
                f.nutrients = Nutrients.decode(c.getString(9));
                list.add(f);
            }
        }
        return list;
    }
}
