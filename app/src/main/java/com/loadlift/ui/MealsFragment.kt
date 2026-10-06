package com.loadlift.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.loadlift.R
import com.loadlift.data.db.DatabaseProvider
import com.loadlift.data.db.DbWriteQueue
import com.loadlift.data.db.MealEntity
import com.loadlift.databinding.FragmentMealsBinding
import com.loadlift.databinding.ItemMealBinding
import com.loadlift.databinding.ItemSummaryRowBinding
import com.loadlift.databinding.SectionDayMealsBinding
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * M5: weekly meal planner, manual entries only.
 * Price-table estimates + auto-suggestions land with the smart layer.
 */
class MealsFragment : Fragment() {
    private var _binding: FragmentMealsBinding? = null
    private val binding get() = _binding!!

    private val days = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentMealsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.appbar.appbarTitle.text = "Meals"
        binding.appbar.appbarAction.apply {
            visibility = View.VISIBLE
            setImageResource(R.drawable.ic_nav_more)
            setOnClickListener {
                (activity as? com.loadlift.MainActivity)?.selectTab(com.loadlift.R.id.nav_more)
            }
        }
        val fam = Prefs.getInt(requireContext(), Prefs.KEY_FAMILY, 4)
        binding.mealsLede.text = "Cooking for $fam."
        renderGroceryLocked()
    }

    private fun renderGroceryLocked() {
        val inflater = LayoutInflater.from(requireContext())
        binding.groceryLocked.removeAllViews()
        val row = ItemSummaryRowBinding.inflate(inflater, binding.groceryLocked, false)
        row.rowIcon.setImageResource(com.loadlift.R.drawable.ic_nav_meals)
        row.rowTitle.text = "Grocery list"
        row.rowSub.text = "Plus · auto-built from your week"
        row.rowContent.setOnClickListener { openPaywall() }
        binding.groceryLocked.addView(row.root)
    }

    private fun openPaywall() {
        parentFragmentManager.beginTransaction()
            .replace(com.loadlift.R.id.navHost, PaywallFragment())
            .addToBackStack("paywall")
            .commit()
    }

    override fun onResume() {
        super.onResume()
        load()
    }

    private fun load() {
        lifecycleScope.launch {
            val meals = withContext(DbWriteQueue.dispatcher) {
                DatabaseProvider.get(requireContext()).mealDao().all()
            }
            renderWeek(meals)
        }
    }

    private fun renderWeek(meals: List<MealEntity>) {
        val container = binding.weekContainer
        container.removeAllViews()
        val inflater = LayoutInflater.from(requireContext())
        days.forEachIndexed { index, dayName ->
            val dayNum = index + 1 // 1 = Monday
            val section = SectionDayMealsBinding.inflate(inflater, container, false)
            section.dayTitle.text = dayName
            val dayMeals = meals.filter { it.dayOfWeek == dayNum }
            if (dayMeals.isEmpty()) {
                val empty = TextView(requireContext()).apply {
                    text = "Nothing planned."
                    val tv = android.util.TypedValue()
                    requireContext().theme.resolveAttribute(
                        resources.getIdentifier("llMuted", "attr", requireContext().packageName),
                        tv, true
                    )
                    setTextColor(tv.data)
                    textSize = 13f
                    setPadding(0, 4, 0, 8)
                }
                section.mealsContainer.addView(empty)
            } else {
                dayMeals.forEach { meal ->
                    val row = ItemMealBinding.inflate(inflater, section.mealsContainer, false)
                    row.mealName.text = meal.name
                    row.mealNotes.text = meal.notes
                    row.mealNotes.visibility = if (meal.notes.isBlank()) View.GONE else View.VISIBLE
                    val cost = meal.estimatedCostMinor
                    row.mealCost.text = if (cost != null) "≈ ${MoneyFormat.format(cost, "PHP")}" else ""
                    row.mealCost.visibility = if (cost != null) View.VISIBLE else View.GONE
                    row.mealDeleteButton.setOnClickListener { deleteMeal(meal.id) }
                    section.mealsContainer.addView(row.root)
                }
            }
            section.addMealButton.setOnClickListener {
                AddMealDialog().apply {
                    dayOfWeek = dayNum
                    this.dayName = dayName
                    onSaved = { load() }
                }.show(parentFragmentManager, "add_meal")
            }
            container.addView(section.root)
        }
    }

    private fun deleteMeal(id: Long) {
        lifecycleScope.launch {
            withContext(DbWriteQueue.dispatcher) {
                DatabaseProvider.get(requireContext()).mealDao().delete(id)
            }
            load()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
