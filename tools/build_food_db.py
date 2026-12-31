#!/usr/bin/env python3
"""Turns the public datasets into app/src/main/assets/foods.db.

usage: build_food_db.py FNDDS.json MENUSTAT.csv OUT.db [--nutriscan CSV] [--coach CSV] [--protein CSV]
                        [--branded ZIP] [--additions CSV]
"""
import argparse
import csv
import json
import os
import re
import sqlite3
import sys

import branded

FL_OZ_G = 29.5735  # millilitres in one US fluid ounce

# Extra nutrients, stored as comma-separated text in this order. Must match Nutrients.java.
NUTRIENTS = ["fiber", "sugar", "satfat", "cholesterol", "sodium", "potassium", "calcium", "iron",
             "magnesium", "zinc", "vita", "vitc", "vitd", "vite", "vitk", "b6", "b12", "folate"]
FNDDS_NUMBERS = dict(zip(NUTRIENTS, ["291", "269", "606", "601", "307", "306", "301", "303",
                                     "304", "309", "320", "401", "328", "323", "430", "415", "418", "417"]))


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


def encode(values):
    """A blank means "not known", which the app must never treat as zero."""
    parts = ["" if values.get(k) is None else f"{round(values[k], 3):g}" for k in NUTRIENTS]
    return ",".join(parts) if any(parts) else None


def add(db, name, brand, kcal, protein, carbs, fat, portions, nutrients=None):
    cur = db.execute(
        "INSERT INTO food(name,brand,search,kcal,protein,carbs,fat,nutrients) VALUES(?,?,?,?,?,?,?,?)",
        (name, brand, norm(name + " " + brand), kcal, protein, carbs, fat, encode(nutrients or {})))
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
            values.get("204"), usda_portions(food),
            {k: values.get(n) for k, n in FNDDS_NUMBERS.items()})
        count += 1
    return count


def rows(path):
    """CSV rows with header names reduced to lowercase letters and digits."""
    with open(path, encoding="utf-8-sig", newline="", errors="replace") as f:
        for raw in csv.DictReader(f):
            yield {re.sub(r"[^a-z0-9]", "", k.lower()): (v or "").strip() for k, v in raw.items() if k}


def chain_key(name):
    key = norm(name).replace(" ", "")
    return key[3:] if key.startswith("the") else key


# Names as the chains write them. The datasets spell them in different ways.
CHAINS = ["Applebee's", "Arby's", "Baskin-Robbins", "Bojangles", "Buffalo Wild Wings", "Burger King",
          "Carl's Jr.", "CAVA", "The Cheesecake Factory", "Chick-fil-A", "Chili's", "Chipotle", "Cinnabon",
          "Culver's", "Dairy Queen", "Del Taco", "Denny's", "Domino's", "Dunkin'", "Dutch Bros",
          "El Pollo Loco", "Firehouse Subs", "Five Guys", "Hardee's", "IHOP", "In-N-Out", "Jack in the Box",
          "Jersey Mike's", "Jimmy John's", "Jollibee", "KFC", "Krispy Kreme", "Little Caesars", "McDonald's",
          "Olive Garden", "Panda Express", "Panera Bread", "Papa John's", "Pizza Hut", "Popeyes", "Qdoba",
          "Raising Cane's", "Shake Shack", "Smoothie King", "Sonic", "Starbucks", "Subway", "Sweetgreen",
          "Taco Bell", "Texas Roadhouse", "Tropical Smoothie Cafe", "Wendy's", "Whataburger", "White Castle",
          "Wingstop", "Zaxby's"]


def chain_name(raw):
    key = chain_key(raw)
    for name in CHAINS:
        known = chain_key(name)
        if key == known or (len(known) >= 4 and key.startswith(known)):
            return name
    # Unknown slug such as "waba-grill": make it readable.
    return raw if raw != raw.lower() else raw.replace("-", " ").replace("_", " ").title()


def year_of(row):
    m = re.match(r"(20\d\d)", row.get("dateread") or row.get("retrieved") or "")
    return int(m.group(1)) if m else 2026


def recent_items(protein=None, coach=None, nutriscan=None):
    """Current-menu items, best source first: (chain, item, values)."""
    if protein:  # read from the chains' own pages; macros and sodium
        for r in rows(protein):
            yield chain_name(r.get("chain", "")), r.get("item", ""), {
                "kcal": number(r.get("calories", "")), "protein": number(r.get("proteing", "")),
                "carbs": number(r.get("carbsg", "")), "fat": number(r.get("fatg", "")),
                "sodium": number(r.get("sodiummg", "")), "sugar": number(r.get("sugarsg", "")),
                "year": year_of(r)}
    if coach:  # macros, fiber and sodium; only the rows marked as published by the chain
        for r in rows(coach):
            if r.get("source", "").lower() != "official":
                continue
            yield chain_name(r.get("chain", "")), r.get("item", ""), {
                "kcal": number(r.get("calories", "")), "protein": number(r.get("proteing", "")),
                "carbs": number(r.get("carbsg", "")), "fat": number(r.get("fatg", "")),
                "sodium": number(r.get("sodiummg", "")), "fiber": number(r.get("fiberg", "")),
                "year": 2026}
    if nutriscan:  # the widest menus, but calories only
        for r in rows(nutriscan):
            if r.get("country", "").upper() != "US":
                continue
            yield chain_name(r.get("chain", "")), r.get("item", ""), {
                "kcal": number(r.get("kcal", "")), "grams": number(r.get("grams", "")), "year": year_of(r)}


def load_recent(db, **paths):
    seen, chains = set(), set()
    for chain, item, v in recent_items(**paths):
        key = (chain_key(chain), norm(item))
        if not chain or not item or v["kcal"] is None or key in seen:
            continue
        seen.add(key)
        chains.add(key[0])
        portions = [("item / serving", 1.0)]
        if v.get("grams"):
            portions.append(("gram", 1 / v["grams"]))
        add(db, item, f"{chain} ({v['year']} menu)", v["kcal"], v.get("protein"), v.get("carbs"),
            v.get("fat"), portions, v)
    return len(seen), chains


def load_menustat(db, path, covered=frozenset()):
    """Historical menus, used only for chains that have no current data at all."""
    latest = {}
    for row in rows(path):
        name, chain = row.get("itemname", ""), row.get("restaurant", "")
        if not name or not chain or number(row.get("calories", "")) is None:
            continue
        if chain_key(chain_name(chain)) in covered:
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
        brand = row["restaurant"] + (f" (old {int(year)} numbers)" if year else " (old numbers)")
        add(db, row["itemname"], brand, number(row["calories"]), number(row.get("protein", "")),
            number(row.get("carbohydrates", "")), number(row.get("totalfat", "")), portions,
            {"satfat": number(row.get("saturatedfat", "")), "sodium": number(row.get("sodium", "")),
             "cholesterol": number(row.get("cholesterol", "")),
             "fiber": number(row.get("dietaryfiber", "")), "sugar": number(row.get("sugar", ""))})
    return len(latest)


def load_branded(db, path):
    count = 0
    for name, brand, values, label, size, unit in branded.branded_foods(path):
        add(db, name, brand, values[branded.ENERGY], values.get(branded.PROTEIN), values.get(branded.CARBS),
            values.get(branded.FAT), branded.serving_portions(label, size, unit),
            {key: next((values[i] for i in ids if i in values), None) for key, ids in zip(NUTRIENTS, branded.IDS)})
        count += 1
    return count


def load_additions(db, path):
    """Foods the app's owner asked for. Blank cells mean "not known"."""
    count = 0
    for r in rows(path):
        label = f"serving ({r['serving']})"
        add(db, r["name"], r["brand"], number(r["kcal"]), number(r["protein"]), number(r["carbs"]),
            number(r["fat"]), branded.serving_portions(label, number(r["size"]), r["unit"]),
            {"sugar": number(r["sugar"]), "sodium": number(r["sodium"])})
        count += 1
    return count


def build(fndds, menustat, out, protein=None, coach=None, nutriscan=None, branded_zip=None, additions=None):
    os.makedirs(os.path.dirname(out) or ".", exist_ok=True)  # git does not keep empty folders
    db = sqlite3.connect(out)
    db.executescript("""
        DROP TABLE IF EXISTS food; DROP TABLE IF EXISTS portion;
        CREATE TABLE food(id INTEGER PRIMARY KEY, name TEXT, brand TEXT, search TEXT,
                          kcal REAL, protein REAL, carbs REAL, fat REAL, nutrients TEXT);
        CREATE TABLE portion(food_id INTEGER, label TEXT, factor REAL, sort INTEGER);
    """)
    counts = {"usda": load_usda(db, fndds)}
    counts["recent"], covered = load_recent(db, protein=protein, coach=coach, nutriscan=nutriscan)
    counts["old"] = load_menustat(db, menustat, covered)
    if branded_zip:
        counts["branded"] = load_branded(db, branded_zip)
    if additions:
        counts["additions"] = load_additions(db, additions)
    db.execute("CREATE INDEX portion_food ON portion(food_id)")
    db.commit()
    db.close()
    return counts


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    for name in ("fndds", "menustat", "out"):
        parser.add_argument(name)
    for name in ("--nutriscan", "--coach", "--protein"):
        parser.add_argument(name)
    parser.add_argument("--branded", dest="branded_zip")
    parser.add_argument("--additions")
    counts = build(**vars(parser.parse_args()))
    print(counts)
    # Fail the build rather than ship an app with a missing or half-read food list.
    if counts["usda"] < 4000 or counts["recent"] < 4000 or counts["old"] < 1000 or counts.get("branded", 1000) < 1000:
        sys.exit("Too few foods: a download or file format has changed")
