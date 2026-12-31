import json, os, sqlite3, tempfile, unittest
from build_food_db import build

FNDDS = {"SurveyFoods": [
    {"description": "Milk, whole", "foodNutrients": [{"nutrient": {"number": "208"}, "amount": 60}],
     "foodPortions": [{"portionDescription": "1 cup", "gramWeight": 244},
                      {"portionDescription": "1 fl oz", "gramWeight": 30.5},
                      {"portionDescription": "Quantity not specified", "gramWeight": 244}]},
    {"description": "Rice, white, cooked", "foodNutrients": [{"nutrient": {"number": "208"}, "amount": 129}],
     "foodPortions": [{"portionDescription": "1 cup", "gramWeight": 158}]},
]}
CSV = ("Year,restaurant,Item_Name,Serving_Size,Serving_Size_Unit,Calories,Protein\n"
       "2018,McDonald's,Big Mac,,,540,25\n"
       "2021,McDonald's,Big Mac,200,g,550,25\n")


class BuildTest(unittest.TestCase):
    def test_build(self):
        with tempfile.TemporaryDirectory() as d:
            a, b, out = (os.path.join(d, n) for n in ("f.json", "m.csv", "new/o.db"))
            with open(a, "w") as f:
                json.dump(FNDDS, f)
            with open(b, "w") as f:
                f.write(CSV)
            self.assertEqual(build(a, b, out), (2, 1))
            db = sqlite3.connect(out)

            def units(name):
                return dict(db.execute("SELECT label,factor FROM portion JOIN food ON id=food_id WHERE name=?", (name,)))

            milk, rice = units("Milk, whole"), units("Rice, white, cooked")
            self.assertIn("mL", milk)
            self.assertNotIn("Quantity not specified", milk)
            self.assertNotIn("mL", rice)
            self.assertAlmostEqual(rice["1 cup"] * 129, 203.82)
            self.assertEqual(db.execute("SELECT kcal,search FROM food WHERE name='Big Mac'").fetchone(),
                             (550, "big mac mcdonalds 2021 menu"))
            db.close()


if __name__ == "__main__":
    unittest.main()
