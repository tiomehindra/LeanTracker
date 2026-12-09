package com.leantrack.app.data

/**
 * Starter food list. Values are approximate typical figures (rounded, in the range of common
 * nutrition databases) and are ALL flagged as estimates. Real products, brands and cooking
 * methods vary; edit or add custom foods for accuracy.
 */
object SeedFoods {
    private fun f(n: String, s: String, k: Double, p: Double, c: Double, fa: Double, fi: Double) =
        FoodItem(name = n, serving = s, kcal = k, protein = p, carbs = c, fat = fa, fiber = fi, estimated = true)

    val list = listOf(
        f("White rice (cooked)", "100 g", 130.0, 2.7, 28.0, 0.3, 0.4),
        f("Brown rice (cooked)", "100 g", 112.0, 2.3, 23.5, 0.8, 1.8),
        f("Egg (boiled)", "1 large", 78.0, 6.3, 0.6, 5.3, 0.0),
        f("Chicken breast (cooked, skinless)", "100 g", 165.0, 31.0, 0.0, 3.6, 0.0),
        f("Chicken thigh (cooked, skinless)", "100 g", 209.0, 26.0, 0.0, 10.9, 0.0),
        f("Fish, white (cooked)", "100 g", 128.0, 26.0, 0.0, 2.7, 0.0),
        f("Tempeh (plain)", "100 g", 192.0, 20.0, 7.6, 10.8, 0.0),
        f("Tofu / tahu putih", "100 g", 76.0, 8.0, 1.9, 4.8, 0.3),
        f("Banana", "1 medium", 105.0, 1.3, 27.0, 0.4, 3.1),
        f("Oatmeal (dry rolled oats)", "40 g", 152.0, 5.3, 27.0, 2.7, 4.1),
        f("Mixed vegetables (cooked)", "100 g", 65.0, 3.3, 13.0, 0.3, 4.0),
        f("Bread, whole wheat", "1 slice", 69.0, 3.6, 11.6, 0.9, 1.9),
        f("Milk, full cream", "250 ml", 150.0, 8.0, 12.0, 8.0, 0.0)
    )
}
