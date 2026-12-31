"""Name-brand packaged foods: USDA FoodData Central Branded Foods (public domain) and additions.csv."""
import csv
import io
import re
import zipfile

csv.field_size_limit(10_000_000)  # some ingredient lists are very long

# Label shown in the app -> pattern tried on the brand name, sub-brand and owner.
BRANDS = {label: re.compile(r"\b(" + pattern + r")\b") for label, pattern in {
    "Snickers": "snickers", "M&M's": "m ms", "Twix": "twix", "Milky Way": "milky way", "Skittles": "skittles",
    "Hershey's": "hersheys", "Reese's": "reeses", "Kit Kat": "kit kat|kitkat",
    "Pringles": "pringles", "Better Made": "better made", "Lay's": "lays", "Doritos": "doritos",
    "Cheetos": "cheetos", "Ruffles": "ruffles", "Fritos": "fritos", "Takis": "takis",
    "Cheez-It": "cheez it", "Goldfish": "goldfish", "Ritz": "ritz", "Oreo": "oreo",
    "Chips Ahoy!": "chips ahoy", "Pop-Tarts": "pop tarts", "Little Debbie": "little debbie",
    "Hostess": "hostess", "Nature Valley": "nature valley", "Quaker": "quaker", "Kellogg's": "kelloggs",
    "General Mills": "general mills", "Faygo": "faygo", "Coca-Cola": "coca cola", "Pepsi": "pepsi",
    "Mountain Dew": "mountain dew|mtn dew", "Dr Pepper": "dr pepper", "Sprite": "sprite",
    "Vernors": "vernors", "Gatorade": "gatorade", "Powerade": "powerade", "Monster": "monster energy",
    "Red Bull": "red bull", "Celsius": "celsius", "Arizona": "arizona", "Hot Pockets": "hot pockets",
    "Totino's": "totinos", "DiGiorno": "digiorno", "Maruchan": "maruchan", "Kraft": "kraft",
    "Chef Boyardee": "chef boyardee", "Jif": "jif", "Ben & Jerry's": "ben jerrys",
    "Chobani": "chobani", "Yoplait": "yoplait",
}.items()}

# USDA nutrient ids, in the order of NUTRIENTS in build_food_db.py. Later ids are fallbacks.
IDS = [["1079"], ["2000", "1063"], ["1258"], ["1253"], ["1093"], ["1092"], ["1087"], ["1089"], ["1090"],
       ["1095"], ["1106"], ["1162"], ["1114"], ["1109"], ["1185"], ["1175"], ["1178"], ["1177", "1190"]]
ENERGY, PROTEIN, FAT, CARBS = "1008", "1003", "1004", "1005"
UNITS = {"g": "g", "grm": "g", "ml": "ml", "mlt": "ml"}
PER_BRAND = 250  # keeps the app small


def plain(s):
    return re.sub(r"[^a-z0-9]+", " ", s.lower().replace("'", "").replace("\u2019", "")).strip()


def member(archive, name):
    """Rows of one CSV inside the zip, wherever it sits."""
    path = next(p for p in archive.namelist() if p.split("/")[-1] == name)
    return csv.DictReader(io.TextIOWrapper(archive.open(path), encoding="utf-8", errors="replace", newline=""))


def brand_of(row):
    text = plain(" ".join(row.get(k) or "" for k in ("brand_name", "subbrand_name", "brand_owner")))
    return next((label for label, pattern in BRANDS.items() if pattern.search(text)), None)


def number(s):
    try:
        v = float(s)
    except (TypeError, ValueError):
        return None
    return v if v >= 0 else None


def branded_foods(path):
    """Yields (name, brand, values per serving, serving label, size, unit)."""
    with zipfile.ZipFile(path) as archive:
        wanted = {}
        for row in member(archive, "branded_food.csv"):
            if row.get("discontinued_date") or row.get("market_country") not in ("", None, "United States"):
                continue
            unit = UNITS.get((row.get("serving_size_unit") or "").lower())
            size, brand = number(row.get("serving_size")), brand_of(row)
            if brand and unit and size:
                label = (row.get("household_serving_fulltext") or "").strip().lower()
                label = f"serving ({label + ', ' if label else ''}{size:g} {unit})"
                wanted[row["fdc_id"]] = (brand, label, size, unit)

        newest = {}  # the same product is listed once for every label update
        for row in member(archive, "food.csv"):
            food_id = row["fdc_id"]
            if food_id in wanted and row.get("description"):
                brand, _, size, _ = wanted[food_id]
                key = (brand, plain(row["description"]), round(size))
                if key not in newest or int(food_id) > int(newest[key][0]):
                    newest[key] = (food_id, row["description"])

        count, keep = {}, {}
        for (brand, _, _), (food_id, description) in sorted(newest.items(), key=lambda kv: -int(kv[1][0])):
            count[brand] = count.get(brand, 0) + 1
            if count[brand] <= PER_BRAND:
                name = " ".join(w.capitalize() for w in description.split()) if description.isupper() else description
                keep[food_id] = name

        wanted_ids = {ENERGY, PROTEIN, FAT, CARBS, *(i for group in IDS for i in group)}
        amounts = {}
        for row in member(archive, "food_nutrient.csv"):
            if row["fdc_id"] in keep and row["nutrient_id"] in wanted_ids:
                value = number(row.get("amount"))
                if value is not None:
                    amounts.setdefault(row["fdc_id"], {})[row["nutrient_id"]] = value

    for food_id, name in keep.items():
        brand, label, size, unit = wanted[food_id]
        per100 = amounts.get(food_id, {})
        if ENERGY not in per100:
            continue
        yield name, brand, {k: v * size / 100 for k, v in per100.items()}, label, size, unit


def serving_portions(label, size, unit):
    out = [(label, 1.0), ("gram" if unit == "g" else "mL", 1 / size)]
    out.append(("ounce (weight)", 28.3495 / size) if unit == "g" else ("fl oz", 29.5735 / size))
    return out
