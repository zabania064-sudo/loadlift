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
import com.loadlift.databinding.SectionDayMealsBinding
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * Meals (prototype): weekly total, grocery Plus button, weekend toggle, day cards.
 * Manual entries only — price-table estimates land with the smart layer.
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
        com.loadlift.DrawerToggle.bind(this)
        binding.appbar.appbarTitle.text = "Meals"
        binding.appbar.appbarAction.apply {
            visibility = View.VISIBLE
            setImageResource(R.drawable.ic_nav_more)
            setOnClickListener {
                (activity as? com.loadlift.MainActivity)?.openDrawer()
            }
        }
        binding.groceryButton.setOnClickListener { openPaywall() }
        val showWeekend = Prefs.getBoolean(requireContext(), Prefs.KEY_WEEKEND, true)
        binding.weekendSwitch.isChecked = showWeekend
        binding.weekendSwitch.setOnCheckedChangeListener { _, checked ->
            Prefs.setBoolean(requireContext(), Prefs.KEY_WEEKEND, checked)
            load()
        }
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
        viewLifecycleOwner.lifecycleScope.launch {
            val meals = withContext(DbWriteQueue.dispatcher) {
                DatabaseProvider.get(requireContext()).mealDao().all()
            }
            renderWeek(meals)
        }
    }

    private fun renderWeek(meals: List<MealEntity>) {
        val showWeekend = Prefs.getBoolean(requireContext(), Prefs.KEY_WEEKEND, true)

        // Weekly total from entered costs.
        val total = meals.filter {
            showWeekend || it.dayOfWeek in 1..5
        }.mapNotNull { it.estimatedCostMinor }.sum()
        binding.weekTotal.text = if (total > 0) {
            "This week ≈ ${MoneyFormat.format(total, Prefs.country(requireContext()).currency)}"
        } else {
            "This week ≈ —"
        }

        val container = binding.weekContainer
        container.removeAllViews()
        val inflater = LayoutInflater.from(requireContext())
        val monday = mondayOfThisWeek()
        val dateFmt = SimpleDateFormat("MMM d", Locale.getDefault())
        days.forEachIndexed { index, dayName ->
            val dayNum = index + 1 // 1 = Monday
            if (dayNum > 5 && !showWeekend) return@forEachIndexed
            val card = SectionDayMealsBinding.inflate(inflater, container, false)
            card.dayTitle.text = dayName
            val date = (monday.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, index) }
            card.dayDate.text = dateFmt.format(date.time)
            val dayMeals = meals.filter { it.dayOfWeek == dayNum }
            val dayTotal = dayMeals.mapNotNull { it.estimatedCostMinor }.sum()
            if (dayTotal > 0) {
                card.dayCost.visibility = View.VISIBLE
                card.dayCost.text = "≈ ${MoneyFormat.format(dayTotal, Prefs.country(requireContext()).currency)}"
            }
            if (dayMeals.isEmpty()) {
                val empty = TextView(requireContext()).apply {
                    text = "Nothing planned."
                    val tv = android.util.TypedValue()
                    requireContext().theme.resolveAttribute(R.attr.llMuted, tv, true)
                    setTextColor(tv.data)
                    textSize = 13f
                    setPadding(0, 4, 0, 8)
                }
                card.mealsContainer.addView(empty)
            } else {
                dayMeals.forEach { meal ->
                    val row = ItemMealBinding.inflate(inflater, card.mealsContainer, false)
                    row.mealName.text = meal.name
                    row.mealNotes.text = meal.notes
                    row.mealNotes.visibility = if (meal.notes.isBlank()) View.GONE else View.VISIBLE
                    val cost = meal.estimatedCostMinor
                    row.mealCost.text = if (cost != null) "≈ ${MoneyFormat.format(cost, Prefs.country(requireContext()).currency)}" else ""
                    row.mealCost.visibility = if (cost != null) View.VISIBLE else View.GONE
                    row.mealDeleteButton.setOnClickListener { deleteMeal(meal.id) }
                    card.mealsContainer.addView(row.root)
                }
            }
            card.addMealButton.setOnClickListener {
                AddMealDialog().apply {
                    dayOfWeek = dayNum
                    this.dayName = dayName
                    onSaved = { load() }
                }.show(parentFragmentManager, "add_meal")
            }
            container.addView(card.root)
        }
    }

    private fun mondayOfThisWeek(): Calendar {
        return Calendar.getInstance().apply {
            set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
        }
    }

    private fun deleteMeal(id: Long) {
        viewLifecycleOwner.lifecycleScope.launch {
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
