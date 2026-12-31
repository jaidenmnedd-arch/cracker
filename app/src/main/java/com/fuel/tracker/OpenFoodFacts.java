package com.fuel.tracker;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/** Looks up a packaged product by barcode at openfoodfacts.org (ODbL data). */
final class OpenFoodFacts {
    /** Open Food Facts names, in the order of Nutrients.NAME. */
    private static final String[] KEYS = {"fiber", "sugars", "saturated-fat", "cholesterol", "sodium",
            "potassium", "calcium", "iron", "magnesium", "zinc", "vitamin-a", "vitamin-c", "vitamin-d",
            "vitamin-e", "vitamin-k", "vitamin-b6", "vitamin-b12", "vitamin-b9"};

    /** Returns null if the product is unknown or has no calorie value. Call off the main thread. */
    static Food lookup(String barcode) throws IOException, JSONException {
        HttpURLConnection http = (HttpURLConnection) new URL("https://world.openfoodfacts.org/api/v2/product/"
                + barcode + ".json?fields=product_name,brands,serving_size,serving_quantity,serving_quantity_unit,nutriments")
                .openConnection();
        http.setRequestProperty("User-Agent", "FreeCalorieTracker/1.1 (Android; personal use)");
        http.setConnectTimeout(10000);
        http.setReadTimeout(10000);
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        try (InputStream in = http.getInputStream()) {
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) body.write(buf, 0, n);
        } catch (FileNotFoundException notFound) {
            return null;
        } finally {
            http.disconnect();
        }
        JSONObject product = new JSONObject(body.toString("UTF-8")).optJSONObject("product");
        if (product == null) return null;
        JSONObject n = product.optJSONObject("nutriments");
        if (n == null) return null;

        Food f = new Food();
        double serving = product.optDouble("serving_quantity", 0);
        boolean hasServing = serving > 0;
        f.size = hasServing ? serving : 100;
        f.unit = "ml".equalsIgnoreCase(product.optString("serving_quantity_unit")) ? "ml" : "g";
        String label = product.optString("serving_size");
        f.serving = hasServing ? "serving (" + (label.isEmpty() ? f.size + " " + f.unit : label) + ")" : "100 " + f.unit;

        double kcal = per100(n, "energy-kcal");
        if (Double.isNaN(kcal)) kcal = per100(n, "energy") / 4.184; // plain "energy" is in kilojoules
        double scale = f.size / 100;
        f.kcal = kcal * scale;
        if (hasServing && !Double.isNaN(n.optDouble("energy-kcal_serving"))) f.kcal = n.optDouble("energy-kcal_serving");
        if (Double.isNaN(f.kcal) || f.kcal < 0) return null;
        f.hasMacros = !Double.isNaN(per100(n, "proteins") + per100(n, "carbohydrates") + per100(n, "fat"));
        if (f.hasMacros) {
            f.protein = per100(n, "proteins") * scale;
            f.carbs = per100(n, "carbohydrates") * scale;
            f.fat = per100(n, "fat") * scale;
        }
        for (int i = 0; i < Nutrients.COUNT; i++) {
            // Open Food Facts gives every "_100g" value in grams, including vitamins and minerals.
            double toUnit = Nutrients.UNIT[i].equals("g") ? 1 : Nutrients.UNIT[i].equals("mg") ? 1e3 : 1e6;
            f.nutrients[i] = per100(n, KEYS[i]) * scale * toUnit;
        }

        String name = product.optString("product_name").trim();
        String brand = product.optString("brands").split(",")[0].trim();
        if (name.isEmpty()) name = "Scanned food " + barcode;
        f.name = brand.isEmpty() ? name : name + " - " + brand;
        return f;
    }

    private static double per100(JSONObject n, String key) { return n.optDouble(key + "_100g"); }

}
