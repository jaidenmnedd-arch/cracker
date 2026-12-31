# Notes for AI assistants working on this project

**Keep this file up to date with every change (project info, what changed, sensible next steps),
and tell the next AI to do the same.**

## Project
Personal Android calorie tracker. Owner wants: no ads, no subscription, public food data, daily
reminder, persistent calorie notification, per-food measurements, saved meals counted by number,
fast food data. Plain Java; the only library is play-services-code-scanner.

## Layout
- `app/src/main/java/com/fuel/tracker/`: MainActivity (all screens), FoodDb (read-only food list),
  LogDb (user data, schema version 3), Notifier and AlarmReceiver (notifications), Text (parsing, search normalising).
- `OpenFoodFacts.java`: barcode lookup. Scanning uses Google Play services code scanner.
- Search order: recently picked (`recent` table, keyed by name+brand), own foods, USDA, restaurants.
- `Body.java`: goal calculator (Mifflin-St Jeor). Keep its safety limits: adults only, at most about
  1 lb a week, floors of 1200/1500 calories, no deficit when underweight.
- `Workouts.java` (exercises, routines, diagram shapes) and `BodyView.java` (draws and hit-tests it).
- `Nutrients.java`: fiber, sodium, vitamins, minerals. NaN means unknown and must never be shown or
  summed as zero. Its order must match `NUTRIENTS` in the converter.
- Daily protein/carb/fat targets are in `Body.macros`.
- `tools/build_food_db.py`: FNDDS JSON, three current restaurant CSVs (dailyappslab, then Coach Score
  "official" rows, then NutriScan calories-only)
  to `assets/foods.db` (generated, not committed). CC BY 4.0 credit must stay in Settings and README.
  `tools/test_build.py` tests it. `norm()` there must match `Text.norm()`.
- `.github/workflows/build.yml`: downloads data, builds, publishes the APK as a Release.

## Status
- First version. The data converter passed its test on small made-up samples.
- Java was only type-checked against hand-written Android stand-ins. **It now builds on GitHub Actions, but there has been no
  run on a phone yet.** The real data downloads and converts in the build.
- Change tables only by adding migrations in `LogDb.onUpgrade`, or the user's log is at risk.

## Changes
- 2026-12-30: initial version.
- 2026-12-30: first upload to GitHub (jaidenmnedd-arch/cracker, branch main). Owner tests on an Android
  phone and also uses a Chromebook. Next: confirm the Actions build passes.

- 2026-12-30: first Actions build failed because the empty assets folder was not in git;
  the converter now creates it. Data downloads succeeded.

- 2026-12-30: build 2 succeeded and published calories.apk as a Release. Still not tested on a phone.
- 2026-12-30: at the owner's request, plain foods now rank above restaurant items, picked foods
  show first, and barcode scanning was added. Not yet tested on a phone.
- 2026-12-30: added the calorie goal calculator at the owner's request.
- 2026-12-30: added the Fitness section at the owner's request. Possible follow-ups: logging
  workouts, more exercises, filtering by equipment.

- 2026-12-30: owner asked for restaurant data from the last two years, micronutrients and daily
  targets. Added as above, plus a "Build muscle" plan. Compile-checked against stubs only. The new
  CSV downloads have NOT run yet (the AI's sandbox could not reach those sites); column names were
  taken from a preview of each file, so check the first Actions build and its item counts.
- Owner wants to approve any push (limited GitHub usage). Food/drink additions wait in their
  "Food and drink additions" document until they say so.

- 2026-12-30: brand-name foods (separate commit, needs the owner's explicit OK to push):
  `tools/branded.py` filters USDA Branded (432 MB download, October 2026) to a brand list, and
  `tools/additions.csv` holds the items the owner named. Some alcohol values are rough and labelled so.
  Never tested on the real USDA file; its column names are from memory of the format.

- 2026-12-31: owner approved pushing everything and asked to remove the old restaurant entries, so
  MenuStat (2017-2018) is no longer downloaded or used. Do not bring old menu data back.

- 2026-12-31: build 6 stopped on the restaurant count check (2,837 items, expected over 4,000; USDA
  and Branded were fine). Cause unknown; the converter now keeps same-named sizes, reads one record
  per line and logs counts per source.
- Found with that log: the NutriScan file has a line above its column names, so it had added nothing.
  Build 7 is missing most chains. Fixed by searching for the header line; minimum is now 4,000.

- 2026-12-31: build 8 succeeded and was checked: 6,543 current restaurant items, 9,453 branded, 19
  additions, no 2017/2018 entries. Build 9 adds the merged "Panera"/"Tropicalsmoothie" chain names
  (6,449 restaurant items, 60 chains) and is the current release.

## Reasonable next steps
1. Owner tests build 9 on the phone, including that upgrading keeps the log.
2. Better data for chains that are calories-only (e.g. Taco Bell, Wendy's, Chick-fil-A: no macros or
   sodium) and thin ones (McDonald's has 62 items).
3. Fix whatever the phone test turns up.
4. Export/backup of the log. Editing saved meals. Logging to a past day.
