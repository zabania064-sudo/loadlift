package com.loadlift.meals

/**
 * Ingredient price estimates. Base prices are USD per kg (or per piece where
 * noted); each region applies a cost-of-living multiplier. These are
 * planning estimates, honestly labeled in the UI — not market data.
 */
object PriceTable {

    data class IngredientPrice(
        val baseUsd: Double,   // per kg, or per piece if perPiece
        val perPiece: Boolean = false
    )

    /** ~20 staple ingredients, global-average USD base. */
    val INGREDIENTS = mapOf(
        "rice" to IngredientPrice(1.50),
        "chicken" to IngredientPrice(4.00),
        "pork" to IngredientPrice(4.50),
        "beef" to IngredientPrice(8.00),
        "fish" to IngredientPrice(5.00),
        "eggs" to IngredientPrice(0.15, perPiece = true),
        "onion" to IngredientPrice(1.20),
        "garlic" to IngredientPrice(3.00),
        "tomato" to IngredientPrice(2.00),
        "potato" to IngredientPrice(1.20),
        "cabbage" to IngredientPrice(1.00),
        "carrots" to IngredientPrice(1.40),
        "cooking oil" to IngredientPrice(2.50),
        "soy sauce" to IngredientPrice(3.00),
        "salt" to IngredientPrice(0.80),
        "sugar" to IngredientPrice(1.20),
        "vinegar" to IngredientPrice(2.00),
        "coconut milk" to IngredientPrice(2.80),
        "noodles" to IngredientPrice(2.20),
        "beans" to IngredientPrice(2.40),
        "chili" to IngredientPrice(4.00),
        "bread" to IngredientPrice(0.30, perPiece = true),
        "butter" to IngredientPrice(8.00),
        "milk" to IngredientPrice(1.40),
        "cheese" to IngredientPrice(9.00),
        "flour" to IngredientPrice(1.10),
        "tortilla" to IngredientPrice(0.25, perPiece = true),
    )

    /** Regional cost multipliers (1.0 = global average). */
    val REGION_MULT = mapOf(
        MealRegions.SEA to 0.75, MealRegions.EA to 1.30, MealRegions.SA to 0.60,
        MealRegions.NA to 1.60, MealRegions.EU to 1.50, MealRegions.UK to 1.55,
        MealRegions.ME to 1.20, MealRegions.WA to 0.65, MealRegions.EAF to 0.70,
        MealRegions.LAT to 0.85, MealRegions.OC to 1.50
    )

    /**
     * Estimates the cost of [ingredients] in minor units of [currency].
     * [usdToCurrency] converts USD→target (e.g. 58.0 for PHP). Quantities are
     * grams (or pieces for per-piece ingredients).
     */
    fun estimateMinor(
        ingredients: List<SeededMeals.Ingredient>,
        region: String,
        currency: String,
        usdToCurrency: Double
    ): Long {
        val mult = REGION_MULT[region] ?: 1.0
        var usd = 0.0
        ingredients.forEach { ing ->
            val price = INGREDIENTS[ing.name.lowercase()] ?: return@forEach
            usd += if (price.perPiece) price.baseUsd * mult * ing.qty
            else price.baseUsd * mult * (ing.qty / 1000.0)
        }
        val inCurrency = usd * usdToCurrency
        val zeroDecimal = currency in setOf("JPY", "KRW", "VND")
        return if (zeroDecimal) inCurrency.toLong()
        else (inCurrency * 100).toLong()
    }

    /** Rough USD→currency rates for estimate display. Updated occasionally. */
    val USD_RATES = mapOf(
        "PHP" to 58.0, "USD" to 1.0, "EUR" to 0.92, "GBP" to 0.79,
        "INR" to 84.0, "JPY" to 150.0, "KRW" to 1380.0, "SGD" to 1.34,
        "MYR" to 4.5, "THB" to 34.0, "IDR" to 15800.0, "VND" to 25400.0,
        "AUD" to 1.52, "CAD" to 1.40, "AED" to 3.67, "SAR" to 3.75,
        "BRL" to 5.7, "MXN" to 20.0, "ZAR" to 18.0, "NGN" to 1550.0,
        "KES" to 129.0, "CNY" to 7.2, "HKD" to 7.8, "TWD" to 32.0,
        "NZD" to 1.65, "CHF" to 0.89, "SEK" to 10.5, "NOK" to 10.8,
        "DKK" to 6.9, "ARS" to 980.0, "CLP" to 940.0, "COP" to 4400.0,
        "PEN" to 3.8, "EGP" to 49.0, "ILS" to 3.7, "TRY" to 34.0,
        "PLN" to 4.0,
    )

    fun usdRate(currency: String): Double = USD_RATES[currency] ?: 1.0
}
