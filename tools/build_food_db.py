#!/usr/bin/env python3
"""Turns the public datasets into app/src/main/assets/foods.db.

usage: build_food_db.py FNDDS.json MENUSTAT.csv OUT.db
"""
import csv
import json
import os
import re
import sqlite3
import sys

FL_OZ_G = 29.5735  # millilitres in one US fluid ounce


def norm(s):
    """Must match Text.norm in the app."""
    s = s.lower().replace("'", "").replace("\u2019", "")
    return re.sub(r"[^a-z0-9]+", " ", s).strip()


def number(s):
    try:
        v = float(str(s).replace(",", "").strip())
    except ValueError:
        return None
    return v if 0 <= v < 1e6 else None


def add(db, name, brand, kcal, protein, carbs, fat, portions):
    cur = db.execute(
        "INSERT INTO food(name,brand,search,kcal,protein,carbs,fat) VALUES(?,?,?,?,?,?,?)",
        (name, brand, norm(name + " " + brand), kcal, protein or 0, carbs or 0, fat or 0))
    db.executemany("INSERT INTO portion VALUES(?,?,?,?)",
                   [(cur.lastrowid, label, factor, i) for i, (label, factor) in enumerate(portions)])


def usda_portions(food):
    """(label, factor) pairs, where factor is relative to 100 g."""
    out, seen, per_fl_oz = [], set(), None
    for p in food.get("foodPortions", []):
        label = (p.get("portionDescription") or "").strip()
        grams = p.get("gramWeight") or 0
        if not label or grams <= 0 or "not specified" in label.lower() or label in seen:
            continue
        seen.add(label)
        out.append((label, grams / 100))
        m = re.match(r"^1 (fl oz|cup)\b(?!.*(ice|dry|whipped))", label.lower())
        if m and (per_fl_oz is None or m.group(1) == "fl oz"):
            per_fl_oz = grams if m.group(1) == "fl oz" else grams / 8
    # Only drinks and other pourable foods carry an "fl oz" measure in FNDDS.
    if per_fl_oz and any("fl oz" in label.lower() for label in seen):
        for label, fl_oz in (("mL", 1 / FL_OZ_G), ("fl oz", 1), ("cup (8 fl oz)", 8)):
            if not any(label == s or "1 " + label == s for s in seen):
                out.append((label, per_fl_oz * fl_oz / 100))
    out += [("gram", 0.01), ("ounce (weight)", 0.283495), ("pound", 4.53592)]
    return out


def load_usda(db, path):
    with open(path, encoding="utf-8") as f:
        foods = json.load(f)["SurveyFoods"]
    count = 0
    for food in foods:
        values = {}
        for n in food.get("foodNutrients", []):
            values[str(n.get("nutrient", {}).get("number"))] = n.get("amount")
        if values.get("208") is None:  # 208 = energy in kcal
            continue
        add(db, food["description"], "", values["208"], values.get("203"), values.get("205"),
            values.get("204"), usda_portions(food))
        count += 1
    return count


def load_menustat(db, path):
    latest = {}
    with open(path, encoding="utf-8-sig", newline="", errors="replace") as f:
        for raw in csv.DictReader(f):
            row = {re.sub(r"[^a-z0-9]", "", k.lower()): (v or "").strip() for k, v in raw.items() if k}
            name, chain = row.get("itemname", ""), row.get("restaurant", "")
            if not name or not chain or number(row.get("calories", "")) is None:
                continue
            key = (norm(chain), norm(name), norm(row.get("servingsizetext", "")))
            year = number(row.get("year", "")) or 0
            if key not in latest or year > latest[key][0]:
                latest[key] = (year, row)
    for year, row in latest.values():
        hint = row.get("servingsizehousehold") or row.get("servingsizetext") or ""
        label = "item / serving" + (f" ({hint})" if hint and len(hint) < 40 else "")
        portions = [(label, 1.0)]
        size = number(row.get("servingsize", ""))
        if size and row.get("servingsizeunit", "").lower() in ("g", "grams"):
            portions.append(("gram", 1 / size))
        brand = row["restaurant"] + (f" ({int(year)} menu)" if year else "")
        add(db, row["itemname"], brand, number(row["calories"]), number(row.get("protein", "")),
            number(row.get("carbohydrates", "")), number(row.get("totalfat", "")), portions)
    return len(latest)


def build(fndds, menustat, out):
    os.makedirs(os.path.dirname(out) or ".", exist_ok=True)  # git does not keep empty folders
    db = sqlite3.connect(out)
    db.executescript("""
        DROP TABLE IF EXISTS food; DROP TABLE IF EXISTS portion;
        CREATE TABLE food(id INTEGER PRIMARY KEY, name TEXT, brand TEXT, search TEXT,
                          kcal REAL, protein REAL, carbs REAL, fat REAL);
        CREATE TABLE portion(food_id INTEGER, label TEXT, factor REAL, sort INTEGER);
    """)
    usda, restaurant = load_usda(db, fndds), load_menustat(db, menustat)
    db.execute("CREATE INDEX portion_food ON portion(food_id)")
    db.commit()
    db.close()
    return usda, restaurant


if __name__ == "__main__":
    usda, restaurant = build(*sys.argv[1:4])
    print(f"{usda} USDA foods, {restaurant} restaurant items")
    # Fail the build rather than ship an app with a missing or half-read food list.
    if usda < 4000 or restaurant < 5000:
        sys.exit("Too few foods: a download or file format has changed")
