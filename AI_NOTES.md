# Notes for AI assistants working on this project

**Keep this file up to date with every change (project info, what changed, sensible next steps),
and tell the next AI to do the same.**

## Project
Personal Android calorie tracker. Owner wants: no ads, no subscription, public food data, daily
reminder, persistent calorie notification, per-food measurements, saved meals counted by number,
fast food data. Plain Java; the only library is play-services-code-scanner.

## Layout
- `app/src/main/java/com/fuel/tracker/`: MainActivity (all screens), FoodDb (read-only food list),
  LogDb (user data, schema version 2), Notifier and AlarmReceiver (notifications), Text (parsing, search normalising).
- `OpenFoodFacts.java`: barcode lookup. Scanning uses Google Play services code scanner.
- Search order: recently picked (`recent` table, keyed by name+brand), own foods, USDA, restaurants.
- `Body.java`: goal calculator (Mifflin-St Jeor). Keep its safety limits: adults only, at most about
  1 lb a week, floors of 1200/1500 calories, no deficit when underweight.
- `Workouts.java` (exercises, routines, diagram shapes) and `BodyView.java` (draws and hit-tests it).
- `tools/build_food_db.py`: FNDDS JSON + MenuStat CSV to `assets/foods.db` (generated, not committed).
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

## Reasonable next steps
1. Fix whatever the phone test turns up (scanner, upgrade from version 1.0).
2. Export/backup of the log. Editing saved meals. Logging to a past day.
