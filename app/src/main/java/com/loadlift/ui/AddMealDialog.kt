package com.loadlift.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.ArrayAdapter
import androidx.lifecycle.lifecycleScope
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.loadlift.R
import com.loadlift.data.db.DatabaseProvider
import com.loadlift.data.db.DbWriteQueue
import com.loadlift.data.db.MealEntity
import com.loadlift.databinding.DialogAddMealBinding
import com.loadlift.meals.MealRegions
import com.loadlift.meals.PriceTable
import com.loadlift.meals.SeededMeals
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Meal entry with region-aware suggestions. Pick a suggestion → name, steps,
 * and a price estimate auto-fill (all editable). "Custom meal" keeps the
 * manual form. Estimates are labeled by region — planning aids, not prices.
 */
class AddMealDialog : BottomSheetDialogFragment() {

    override fun getTheme(): Int = R.style.LL_SheetDialog

    private var _binding: DialogAddMealBinding? = null
    private val binding get() = _binding!!

    var dayOfWeek: Int = 1 // 1 = Monday
    var dayName: String = "Monday"
    var onSaved: (() -> Unit)? = null

    private var suggestions: List<SeededMeals.Meal> = emptyList()
    private var region: String = MealRegions.SEA
    private var currency: String = "PHP"

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = DialogAddMealBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val ctx = requireContext()
        binding.mealDayLabel.text = dayName
        binding.closeButton.setOnClickListener { dismiss() }
        binding.saveButton.setOnClickListener { save() }

        val country = Prefs.country(ctx)
        region = MealRegions.forCountry(country.iso)
        currency = country.currency
        suggestions = SeededMeals.forCountry(country.iso)

        val labels = listOf("Custom meal") + suggestions.map { it.name }
        binding.mealSuggestion.adapter = ArrayAdapter(
            ctx, android.R.layout.simple_spinner_dropdown_item, labels
        )
        binding.mealSuggestion.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(p: AdapterView<*>?, v: View?, pos: Int, id: Long) {
                if (pos == 0) applyCustom() else applySuggestion(suggestions[pos - 1])
            }
            override fun onNothingSelected(p: AdapterView<*>?) {}
        }
    }

    private fun applyCustom() {
        binding.mealIngredients.visibility = View.GONE
        binding.costBasis.visibility = View.GONE
    }

    private fun applySuggestion(meal: SeededMeals.Meal) {
        binding.inputMealName.setText(meal.name)
        binding.inputMealNotes.setText(meal.steps.joinToString("\n"))
        val ingLines = meal.ingredients.joinToString("\n") { "• ${it.name}: ${fmtQty(it.qty)} ${it.unit}" }
        binding.mealIngredients.text = ingLines
        binding.mealIngredients.visibility = View.VISIBLE
        // Auto-estimate from the region price table; user can override.
        val minor = PriceTable.estimateMinor(
            meal.ingredients, region, currency, PriceTable.usdRate(currency)
        )
        val zeroDecimal = currency in setOf("JPY", "KRW", "VND")
        val majorStr = if (zeroDecimal) minor.toString()
        else "%.2f".format(minor / 100.0)
        binding.inputMealCost.setText(majorStr)
        binding.costBasis.text =
            "≈ estimate from ${MealRegions.nameOf(region)} prices — edit freely."
        binding.costBasis.visibility = View.VISIBLE
    }

    private fun fmtQty(q: Double): String =
        if (q == q.toLong().toDouble()) q.toLong().toString() else q.toString()

    private fun save() {
        val name = binding.inputMealName.text.toString().trim()
        val notes = binding.inputMealNotes.text.toString().trim()
        val costInput = binding.inputMealCost.text.toString().trim()
        val costMinor = if (costInput.isEmpty()) null
        else MoneyFormat.parseToMinor(costInput, currency)

        val error = when {
            name.isEmpty() -> "Give the meal a name."
            costInput.isNotEmpty() && costMinor == null -> "Enter a valid cost, e.g. 150.00."
            else -> null
        }
        if (error != null) {
            binding.inputError.text = error
            binding.inputError.visibility = View.VISIBLE
            return
        }

        viewLifecycleOwner.lifecycleScope.launch {
            withContext(DbWriteQueue.dispatcher) {
                DatabaseProvider.get(requireContext()).mealDao().insert(
                    MealEntity(dayOfWeek = dayOfWeek, name = name, notes = notes, estimatedCostMinor = costMinor)
                )
            }
            onSaved?.invoke()
            dismiss()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
