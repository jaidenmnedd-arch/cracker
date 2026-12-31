import json, os, sqlite3, tempfile, unittest, zipfile
from build_food_db import NUTRIENTS, build, chain_name

FNDDS = {"SurveyFoods": [
    {"description": "Milk, whole",
     "foodNutrients": [{"nutrient": {"number": "208"}, "amount": 60}, {"nutrient": {"number": "307"}, "amount": 40}],
     "foodPortions": [{"portionDescription": "1 cup", "gramWeight": 244},
                      {"portionDescription": "1 fl oz", "gramWeight": 30.5},
                      {"portionDescription": "Quantity not specified", "gramWeight": 244}]},
    {"description": "Rice, white, cooked", "foodNutrients": [{"nutrient": {"number": "208"}, "amount": 129}],
     "foodPortions": [{"portionDescription": "1 cup", "gramWeight": 158}]},
]}
# Header lines copied from the real files.
PROTEIN = ("chain,item,meal,calories,protein_g,protein_g_per_100_kcal,carbs_g,fat_g,sodium_mg,sugars_g,"
           "caffeine_mg,note,source,source_url,date_read\n"
           "McDonald's,Big Mac,lunch,580,25,4.3,45,34,1060,9,,,x,http://x,2026-10-20\n")
COACH = ("chain,item,calories,protein_g,carbs_g,fat_g,fiber_g,sodium_mg,coach_score,tags,source,verified\n"
         "Chipotle Mexican Grill,Chicken,180,32,0,7,0,310,87,x,official,yes\n"
         "Chipotle Mexican Grill,Guess,100,1,1,1,1,1,1,x,estimate,no\n")
NUTRISCAN = ("# A title line above the columns, CC BY 4.0\n"
             "chain,country,category,item,kcal,grams,source,retrieved\n"
             "mcdonalds,US,Burgers,Big Mac,999,,mcdonalds.com,2026-10-21\n"
             "applebees,US,Appetizers,Mozzarella Sticks,860,,applebees.com,2026-10-21\n"
             'applebees,US,Kids,"Unclosed quote,300,,applebees.com,2026-10-21\n'
             "applebees,US,Small,Fries,200,,applebees.com,2026-10-21\n"
             "applebees,US,Large,Fries,500,,applebees.com,2026-10-21\n"
             "applebees,GB,Appetizers,Not American,1,,x,2026-10-21\n")


class BuildTest(unittest.TestCase):
    def test_build(self):
        with tempfile.TemporaryDirectory() as d:
            def write(name, text):
                path = os.path.join(d, name)
                with open(path, "w") as f:
                    f.write(text)
                return path

            out = os.path.join(d, "new/o.db")
            counts = build(write("f.json", json.dumps(FNDDS)), out,
                           protein=write("p.csv", PROTEIN), coach=write("c.csv", COACH),
                           nutriscan=write("n.csv", NUTRISCAN))
            self.assertEqual(counts, {"usda": 2, "recent": 5})
            db = sqlite3.connect(out)

            def units(name):
                return dict(db.execute("SELECT label,factor FROM portion JOIN food ON id=food_id WHERE name=?", (name,)))

            def food(name):
                kcal, protein, brand, text = db.execute(
                    "SELECT kcal,protein,brand,nutrients FROM food WHERE name=?", (name,)).fetchone()
                values = dict(zip(NUTRIENTS, text.split(","))) if text else {}
                return kcal, protein, brand, values

            milk, rice = units("Milk, whole"), units("Rice, white, cooked")
            self.assertIn("mL", milk)
            self.assertNotIn("Quantity not specified", milk)
            self.assertNotIn("mL", rice)
            self.assertAlmostEqual(rice["1 cup"] * 129, 203.82)
            self.assertEqual(food("Milk, whole")[3]["sodium"], "40")
            self.assertEqual(food("Milk, whole")[3]["iron"], "")  # unknown, not zero
            self.assertEqual(food("Rice, white, cooked")[3], {})
            # The newer McDonald's number wins and the 2018 one is dropped.
            self.assertEqual(food("Big Mac")[:3], (580, 25, "McDonald's (2026 menu)"))
            self.assertEqual(food("Big Mac")[3]["sodium"], "1060")
            self.assertEqual(food("Chicken")[2], "Chipotle (2026 menu)")
            self.assertEqual(food("Mozzarella Sticks")[:3], (860, None, "Applebee's (2026 menu)"))
            # Sizes that share a name are both kept, and the line after a bad quote still counts.
            self.assertEqual((food("Fries (Small)")[0], food("Fries (Large)")[0]), (200, 500))
            db.close()

    def test_brands(self):
        files = {
            "branded_food.csv": "fdc_id,brand_owner,brand_name,subbrand_name,serving_size,serving_size_unit,"
                                "household_serving_fulltext,market_country,discontinued_date\n"
                                "1,Mars,SNICKERS,,50,g,1 bar,United States,\n"
                                "2,Mars,SNICKERS,,50,g,1 bar,United States,\n"
                                "3,Nobody,Plain,,50,g,,United States,\n"
                                "4,Faygo Beverages,,,355,MLT,1 can,United States,2025-01-01\n",
            "food.csv": "fdc_id,description\n1,SNICKERS BAR\n2,SNICKERS BAR\n3,CRACKERS\n4,COLA\n",
            "food_nutrient.csv": "fdc_id,nutrient_id,amount\n1,1008,400\n2,1008,500\n2,1093,240\n3,1008,1\n",
        }
        with tempfile.TemporaryDirectory() as d:
            z = os.path.join(d, "b.zip")
            with zipfile.ZipFile(z, "w") as archive:
                for name, text in files.items():
                    archive.writestr("top/" + name, text)
            f, out = (os.path.join(d, n) for n in ("f.json", "o.db"))
            with open(f, "w") as handle:
                json.dump(FNDDS, handle)
            extra = os.path.join(os.path.dirname(os.path.abspath(__file__)), "additions.csv")
            counts = build(f, out, branded_zip=z, additions=extra)
            self.assertEqual((counts["branded"], counts["additions"]), (1, 19))
            db = sqlite3.connect(out)
            # Only the newer label, with per-100 g numbers turned into per-serving ones.
            row = db.execute("SELECT kcal,protein,nutrients FROM food WHERE name='Snickers Bar'").fetchone()
            self.assertEqual(row[:2], (250, None))
            self.assertEqual(row[2].split(",")[NUTRIENTS.index("sodium")], "120")
            self.assertEqual(db.execute("SELECT kcal FROM food WHERE brand='Faygo' AND name='Cola'").fetchone(), (140,))
            db.close()

    def test_chain_names(self):
        for raw, want in (("applebees", "Applebee's"), ("Dunkin' Donuts", "Dunkin'"), ("dunkin", "Dunkin'"),
                          ("the-cheesecake-factory", "The Cheesecake Factory"),
                          ("Popeyes Louisiana Kitchen", "Popeyes"), ("Waba Grill", "Waba Grill"), ("Panera", "Panera Bread"),
                          ("tropicalsmoothie", "Tropical Smoothie Cafe")):
            self.assertEqual(chain_name(raw), want)


if __name__ == "__main__":
    unittest.main()
