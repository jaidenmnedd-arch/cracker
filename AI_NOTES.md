# Notes for AI assistants working on this project

**Keep this file up to date with every change (project info, what changed, sensible next steps),
and tell the next AI to do the same.**

## Project
Personal Android calorie tracker. Owner wants: no ads, no subscription, public food data, daily
reminder, persistent calorie notification, per-food measurements, saved meals counted by number,
fast food data. Plain Java, framework APIs only, no third-party libraries.

## Layout
- `app/src/main/java/com/fuel/tracker/`: MainActivity (all screens), FoodDb (read-only food list),
  LogDb (user data), Notifier and AlarmReceiver (notifications), Text (parsing, search normalising).
- `tools/build_food_db.py`: FNDDS JSON + MenuStat CSV to `assets/foods.db` (generated, not committed).
  `tools/test_build.py` tests it. `norm()` there must match `Text.norm()`.
- `.github/workflows/build.yml`: downloads data, builds, publishes the APK as a Release.

## Status
- First version. The data converter passed its test on small made-up samples.
- Java was only type-checked against hand-written Android stand-ins. **It now builds on GitHub Actions, but there has been no
  run on a phone yet.** The real data downloads and converts in the build.
- `LogDb.onUpgrade` is empty: add migrations before changing tables, or the user's log is at risk.

## Changes
- 2026-12-30: initial version.
- 2026-12-30: first upload to GitHub (jaidenmnedd-arch/cracker, branch main). Owner tests on an Android
  phone and also uses a Chromebook. Next: confirm the Actions build passes.

- 2026-12-30: first Actions build failed because the empty assets folder was not in git;
  the converter now creates it. Data downloads succeeded.

- 2026-12-30: build 2 succeeded and published calories.apk as a Release. Still not tested on a phone.

## Reasonable next steps
1. Fix anything the first Actions build or phone test turns up.
2. Improve search ranking with the real data.
3. Export/backup of the log. Editing saved meals. Logging to a past day.
4. Barcode lookup via Open Food Facts (ODbL licence, needs attribution and network permission).
