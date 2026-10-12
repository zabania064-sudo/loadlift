package com.loadlift.meals

/**
 * Pre-seeded budget meals per region. Each meal carries its ingredient list
 * (name must match [PriceTable.INGREDIENTS] keys, qty in grams or pieces)
 * and brief steps. The user picks a suggestion → steps + cost auto-fill, all
 * editable. Region comes from the user's country — a Chinese user sees East
 * Asian meals first, not jollof rice.
 */
object SeededMeals {

    data class Ingredient(val name: String, val qty: Double, val unit: String)
    data class Meal(
        val name: String,
        val region: String,
        val ingredients: List<Ingredient>,
        val steps: List<String>
    )

    private fun g(name: String, grams: Double) = Ingredient(name, grams, "g")
    private fun pc(name: String, n: Double) = Ingredient(name, n, "pc")

    val ALL: List<Meal> = listOf(
        // -- Southeast Asia ------------------------------------------------
        Meal("Chicken adobo", MealRegions.SEA,
            listOf(g("chicken", 500.0), g("soy sauce", 60.0), g("vinegar", 60.0),
                g("garlic", 20.0), g("cooking oil", 15.0), g("rice", 300.0)),
            listOf("Marinate chicken in soy sauce, vinegar, and crushed garlic 30 min.",
                "Sear in oil until browned.", "Simmer in the marinade 25 min until tender.",
                "Serve over steamed rice.")),
        Meal("Sinigang na baboy", MealRegions.SEA,
            listOf(g("pork", 400.0), g("tomato", 100.0), g("onion", 80.0),
                g("cabbage", 150.0), g("rice", 300.0)),
            listOf("Boil pork until tender, about 45 min.", "Add tomatoes and onion; simmer 10 min.",
                "Add souring agent and cabbage; cook 5 min more.", "Serve hot with rice.")),
        Meal("Fried rice (sinangag)", MealRegions.SEA,
            listOf(g("rice", 400.0), g("garlic", 25.0), pc("eggs", 2.0), g("cooking oil", 20.0)),
            listOf("Crisp minced garlic in hot oil; set aside.", "Fry day-old rice until toasted.",
                "Push aside, scramble eggs in the pan, mix through.", "Top with garlic bits.")),
        Meal("Pinakbet", MealRegions.SEA,
            listOf(g("pork", 150.0), g("cabbage", 200.0), g("tomato", 100.0),
                g("onion", 60.0), g("cooking oil", 15.0), g("rice", 300.0)),
            listOf("Sauté pork, onion, and tomato in oil.", "Add vegetables, hardest first.",
                "Cover and steam 10 min until tender.", "Serve with rice.")),
        Meal("Chicken tinola", MealRegions.SEA,
            listOf(g("chicken", 400.0), g("garlic", 15.0), g("onion", 80.0),
                g("cabbage", 150.0), g("rice", 300.0)),
            listOf("Sauté garlic, onion, then chicken until lightly browned.",
                "Add water; simmer 30 min.", "Add greens; cook 5 min.", "Serve with rice.")),
        // -- East Asia -----------------------------------------------------
        Meal("Mapo tofu", MealRegions.EA,
            listOf(g("pork", 150.0), g("beans", 400.0), g("garlic", 15.0),
                g("chili", 10.0), g("cooking oil", 20.0), g("rice", 300.0)),
            listOf("Brown minced pork in oil with garlic and chili.",
                "Add tofu cubes and a splash of water.", "Simmer 8 min until sauce thickens.",
                "Serve over rice.")),
        Meal("Egg fried rice", MealRegions.EA,
            listOf(g("rice", 400.0), pc("eggs", 3.0), g("onion", 60.0),
                g("soy sauce", 20.0), g("cooking oil", 20.0)),
            listOf("Scramble eggs in hot oil; set aside.", "Fry rice with onion until grains separate.",
                "Return eggs; season with soy sauce.", "Toss and serve.")),
        Meal("Chicken ramen (simple)", MealRegions.EA,
            listOf(g("noodles", 200.0), g("chicken", 250.0), pc("eggs", 2.0),
                g("soy sauce", 30.0), g("onion", 60.0)),
            listOf("Simmer chicken in water 30 min for broth; shred meat.",
                "Season broth with soy sauce.", "Cook noodles separately.",
                "Assemble with halved soft eggs and chicken.")),
        Meal("Stir-fried cabbage", MealRegions.EA,
            listOf(g("cabbage", 400.0), g("garlic", 15.0), g("chili", 8.0),
                g("cooking oil", 20.0), g("rice", 300.0)),
            listOf("Heat oil until smoking.", "Toss in garlic, chili, then cabbage.",
                "Stir-fry 3 min until wilted but crisp.", "Serve with rice.")),
        Meal("Dumplings (simple)", MealRegions.EA,
            listOf(g("pork", 300.0), g("cabbage", 200.0), g("flour", 250.0),
                g("soy sauce", 20.0), g("garlic", 10.0)),
            listOf("Mix flour and water into a dough; rest 30 min.",
                "Combine minced pork, cabbage, garlic, soy sauce.",
                "Wrap filling in dough circles; pleat shut.", "Steam or pan-fry 10 min.")),
        // -- South Asia ----------------------------------------------------
        Meal("Chicken curry", MealRegions.SA,
            listOf(g("chicken", 500.0), g("onion", 150.0), g("tomato", 150.0),
                g("garlic", 20.0), g("cooking oil", 30.0), g("rice", 300.0)),
            listOf("Brown onion in oil until golden.", "Add garlic, tomato, and spices; cook 5 min.",
                "Add chicken; simmer 25 min until tender.", "Serve with rice.")),
        Meal("Dal tadka", MealRegions.SA,
            listOf(g("beans", 250.0), g("onion", 80.0), g("tomato", 100.0),
                g("garlic", 15.0), g("cooking oil", 20.0), g("rice", 300.0)),
            listOf("Boil lentils until soft, about 25 min.", "Temper garlic and onion in hot oil.",
                "Stir tempering into dal with tomato.", "Serve with rice.")),
        Meal("Egg curry", MealRegions.SA,
            listOf(pc("eggs", 4.0), g("onion", 120.0), g("tomato", 120.0),
                g("cooking oil", 25.0), g("rice", 300.0)),
            listOf("Hard-boil eggs; halve them.", "Make onion-tomato masala in oil.",
                "Add eggs; simmer 10 min.", "Serve with rice.")),
        Meal("Aloo gobi", MealRegions.SA,
            listOf(g("potato", 300.0), g("cabbage", 250.0), g("onion", 80.0),
                g("tomato", 100.0), g("cooking oil", 25.0), g("rice", 250.0)),
            listOf("Sauté onion and tomato into a masala.", "Add potato cubes; cook 10 min.",
                "Add cauliflower; cover and steam 10 min.", "Serve with rice or bread.")),
        // -- North America -------------------------------------------------
        Meal("Spaghetti & meat sauce", MealRegions.NA,
            listOf(g("noodles", 250.0), g("beef", 300.0), g("tomato", 200.0),
                g("onion", 80.0), g("garlic", 10.0)),
            listOf("Brown beef with onion and garlic.", "Add tomatoes; simmer 20 min.",
                "Boil pasta until al dente.", "Toss together and serve.")),
        Meal("Fried chicken & sides", MealRegions.NA,
            listOf(g("chicken", 600.0), g("flour", 100.0), g("cooking oil", 200.0),
                g("potato", 300.0)),
            listOf("Season flour; dredge chicken pieces.", "Fry at medium heat 12–15 min until golden.",
                "Rest on a rack.", "Serve with mashed potato.")),
        Meal("Beef tacos", MealRegions.NA,
            listOf(g("beef", 350.0), pc("tortilla", 6.0), g("tomato", 100.0),
                g("onion", 60.0), g("cheese", 80.0)),
            listOf("Brown seasoned beef; drain.", "Warm tortillas.", "Fill with beef, tomato, onion.",
                "Top with cheese and serve.")),
        Meal("Chicken stir-fry", MealRegions.NA,
            listOf(g("chicken", 400.0), g("carrots", 100.0), g("cabbage", 150.0),
                g("soy sauce", 30.0), g("cooking oil", 20.0), g("rice", 300.0)),
            listOf("Sear chicken strips in hot oil; set aside.", "Stir-fry vegetables 3 min.",
                "Return chicken; splash soy sauce.", "Serve over rice.")),
        // -- Europe --------------------------------------------------------
        Meal("Pasta al pomodoro", MealRegions.EU,
            listOf(g("noodles", 250.0), g("tomato", 300.0), g("garlic", 15.0),
                g("cooking oil", 30.0), g("cheese", 40.0)),
            listOf("Soften garlic in olive oil.", "Add tomatoes; simmer 15 min.",
                "Boil pasta; reserve a cup of water.", "Toss with sauce and cheese.")),
        Meal("Chicken & roast potatoes", MealRegions.EU,
            listOf(g("chicken", 600.0), g("potato", 500.0), g("garlic", 15.0),
                g("cooking oil", 30.0), g("carrots", 150.0)),
            listOf("Season chicken; roast at 200°C 25 min.", "Add oiled potato chunks and carrots.",
                "Roast 30 min more until golden.", "Rest 10 min; serve.")),
        Meal("Omelette & salad", MealRegions.EU,
            listOf(pc("eggs", 3.0), g("tomato", 80.0), g("onion", 40.0),
                g("cheese", 30.0), g("butter", 15.0)),
            listOf("Whisk eggs with a pinch of salt.", "Cook in butter over medium heat.",
                "Add tomato, onion, cheese; fold.", "Slide out and serve.")),
        Meal("Beef stew", MealRegions.EU,
            listOf(g("beef", 400.0), g("potato", 300.0), g("carrots", 150.0),
                g("onion", 100.0), g("flour", 30.0)),
            listOf("Dredge beef in flour; brown well.", "Add onion and water; simmer 1 hour.",
                "Add potato and carrots; cook 30 min.", "Season and serve.")),
        // -- West Africa ---------------------------------------------------
        Meal("Jollof rice", MealRegions.WA,
            listOf(g("rice", 400.0), g("tomato", 200.0), g("onion", 100.0),
                g("chili", 15.0), g("cooking oil", 40.0), g("chicken", 300.0)),
            listOf("Blend tomato, onion, and chili into a sauce.", "Fry sauce in oil 10 min.",
                "Add rice and water; cover and steam 25 min.", "Serve with chicken.")),
        Meal("Egusi soup", MealRegions.WA,
            listOf(g("beans", 200.0), g("beef", 300.0), g("onion", 80.0),
                g("cooking oil", 40.0), g("rice", 250.0)),
            listOf("Boil beef until tender.", "Fry ground egusi in palm oil until crumbly.",
                "Combine with beef and stock; simmer 20 min.", "Serve with rice or fufu.")),
        Meal("Fried plantain & eggs", MealRegions.WA,
            listOf(g("potato", 300.0), pc("eggs", 3.0), g("tomato", 80.0),
                g("onion", 60.0), g("cooking oil", 60.0)),
            listOf("Fry plantain slices until golden; drain.", "Scramble eggs with tomato and onion.",
                "Plate together.", "Serve hot.")),
        // -- Middle East ---------------------------------------------------
        Meal("Chicken shawarma bowls", MealRegions.ME,
            listOf(g("chicken", 500.0), g("rice", 300.0), g("tomato", 100.0),
                g("onion", 60.0), g("garlic", 15.0), g("cooking oil", 20.0)),
            listOf("Marinate chicken in spices, garlic, and oil 30 min.",
                "Sear until charred at edges.", "Slice thin.", "Serve over rice with tomato and onion.")),
        Meal("Lentil soup", MealRegions.ME,
            listOf(g("beans", 250.0), g("onion", 80.0), g("carrots", 100.0),
                g("garlic", 10.0), g("cooking oil", 20.0), pc("bread", 2.0)),
            listOf("Sauté onion, carrot, garlic in oil.", "Add lentils and water; simmer 25 min.",
                "Blend until smooth.", "Serve with bread.")),
        // -- Latin America -------------------------------------------------
        Meal("Chicken quesadillas", MealRegions.LAT,
            listOf(g("chicken", 350.0), pc("tortilla", 4.0), g("cheese", 120.0),
                g("tomato", 80.0), g("onion", 50.0)),
            listOf("Cook seasoned chicken; shred.", "Fill tortillas with chicken and cheese.",
                "Toast in a dry pan until cheese melts.", "Serve with tomato and onion.")),
        Meal("Rice & beans (gallo pinto style)", MealRegions.LAT,
            listOf(g("rice", 300.0), g("beans", 250.0), g("onion", 60.0),
                g("garlic", 10.0), g("cooking oil", 20.0), pc("eggs", 2.0)),
            listOf("Cook beans until tender.", "Fry rice with onion and garlic.",
                "Mix beans through the rice.", "Top with fried eggs.")),
        Meal("Beef empanadas (simple)", MealRegions.LAT,
            listOf(g("beef", 300.0), g("flour", 250.0), g("onion", 80.0),
                pc("eggs", 1.0), g("cooking oil", 40.0)),
            listOf("Make a simple dough; rest 20 min.", "Cook beef with onion; cool.",
                "Fill dough rounds; seal edges.", "Fry until golden.")),
    )

    /** Meals for a region, falling back to global basics when thin. */
    fun forRegion(region: String): List<Meal> {
        val local = ALL.filter { it.region == region }
        return if (local.size >= 4) local
        else (local + ALL.filter { it.region == MealRegions.NA }.take(4)).distinct()
    }

    fun forCountry(iso: String): List<Meal> =
        forRegion(MealRegions.forCountry(iso))
}
