# Free Calorie Tracker (Android, no ads, no subscription)

## Get it on your phone
1. Make a free account at github.com, then create a new **private** repository.
2. Unzip this project on a computer and upload everything inside the folder to the repository
   (GitHub Desktop is the easiest way, because it keeps the hidden `.github` folder).
3. Open the **Actions** tab and wait for "Build app" to show a green check.
   If it did not start, choose "Build app" then "Run workflow".
4. On your phone, sign in to GitHub in the browser, open the repository's **Releases**,
   and download `calories.apk`.
5. Open the file. Android will ask you to allow installs from your browser. Allow it, then install.
6. Open the app and allow notifications.

If the build shows a red X, copy the error text from the failed step and send it to your AI helper.

## Using it
- **Add food**: search, pick the food, type how many, pick the measurement.
- **Scan barcode**: looks the product up in Open Food Facts (needs internet the first time). If it
  is missing, type in the label once and the app remembers that barcode.
- Foods you have picked before appear at the top of search.
- **Calorie goal calculator**: enter age, height, weight, sex and activity to set a daily goal.
  It is an estimate for adults, and real needs vary.
- **Fitness**: common workouts, and a muscle diagram you can tap for exercises.
- **Build a meal**: name it, add ingredients, save. Later just enter how many of that meal you had.
- **Create my own food**: copy the numbers from a package label.
- Long-press one of your saved foods or meals to delete it. Tap a logged item to remove it.

## Good to know
- Restaurant numbers come from a historical dataset, so newer menu items are missing and some
  recipes have changed. Use the restaurant's own nutrition page and "Create my own food" for those.
- Scanned data is entered by volunteers, so compare it with the label.
- Reminders can arrive a few minutes late. If they stop, set the app's battery use to Unrestricted.
- Your log stays on the phone. Uninstalling the app deletes it.
- `personal.keystore` signs the app so updates install over the old one. Keep the repository private.
