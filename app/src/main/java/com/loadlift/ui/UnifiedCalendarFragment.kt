package com.loadlift.ui

import android.app.AlertDialog
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.NumberPicker
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.loadlift.data.db.BillEntity
import com.loadlift.data.db.DatabaseProvider
import com.loadlift.data.db.DbWriteQueue
import com.loadlift.data.db.OccasionEntity
import com.loadlift.data.db.ReminderEntity
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Unified calendar (Plus): bills, reminders, and occasions in one month view.
 * Dots: orange = bill due, blue = reminder, green = occasion. Tap a day for
 * details; "+" adds an occasion (birthday, school event, anniversary).
 * Entry is Plus-gated via [PlusGate].
 */
class UnifiedCalendarFragment : Fragment() {

    private val monthCal: Calendar = Calendar.getInstance()
    private var selectedDay: Int = Calendar.getInstance().get(Calendar.DAY_OF_MONTH)
    private lateinit var grid: RecyclerView
    private lateinit var monthLabel: TextView
    private lateinit var dayDetail: LinearLayout
    private var adapter = UnifiedDayAdapter { onDayTap(it) }

    private var bills: List<BillEntity> = emptyList()
    private var reminders: List<ReminderEntity> = emptyList()
    private var occasions: List<OccasionEntity> = emptyList()

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        if (!PlusGate.require(this)) return View(requireContext())
        return buildView()
    }

    private fun buildView(): View {
        val ctx = requireContext()
        val d = ctx.resources.displayMetrics.density
        val pad = (20 * d).toInt()

        val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
        }
        val back = Button(ctx).apply {
            text = "‹ Menu"
            setOnClickListener { (activity as? com.loadlift.MainActivity)?.openDrawer() }
        }
        val title = TextView(ctx).apply {
            text = "Unified calendar"
            textSize = 24f
            setTypeface(typeface, Typeface.BOLD)
        }
        val navRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val prev = Button(ctx).apply { text = "‹"; setOnClickListener { shiftMonth(-1) } }
        monthLabel = TextView(ctx).apply {
            textSize = 17f
            setTypeface(typeface, Typeface.BOLD)
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val nextB = Button(ctx).apply { text = "›"; setOnClickListener { shiftMonth(1) } }
        val addBtn = Button(ctx).apply {
            text = "+ Occasion"
            setOnClickListener { showAddOccasion() }
        }
        navRow.addView(prev); navRow.addView(monthLabel); navRow.addView(nextB); navRow.addView(addBtn)

        // Weekday header
        val header = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
        listOf("M", "T", "W", "T", "F", "S", "S").forEach { wd ->
            header.addView(TextView(ctx).apply {
                text = wd; gravity = Gravity.CENTER; textSize = 12f
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            })
        }
        grid = RecyclerView(ctx).apply {
            layoutManager = GridLayoutManager(ctx, 7)
            adapter = this@UnifiedCalendarFragment.adapter
        }
        dayDetail = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }

        val lede = TextView(ctx).apply {
            text = "Bills, reminders, and occasions — one view."
            textSize = 14f
            setPadding(0, (4 * d).toInt(), 0, (12 * d).toInt())
        }
        root.addView(back); root.addView(title); root.addView(lede)
        root.addView(navRow); root.addView(header); root.addView(grid); root.addView(dayDetail)
        val scroll = ScrollView(ctx).apply { addView(root) }

        viewLifecycleOwner.lifecycleScope.launch { loadData() }
        return scroll
    }

    private suspend fun loadData() {
        val ctx = requireContext()
        withContext(DbWriteQueue.dispatcher) {
            val db = DatabaseProvider.get(ctx)
            bills = db.billDao().unpaid()
            reminders = db.reminderDao().upcoming()
            occasions = db.occasionDao().all()
        }
        renderMonth()
    }

    private fun shiftMonth(delta: Int) {
        monthCal.add(Calendar.MONTH, delta)
        renderMonth()
    }

    private fun renderMonth() {
        val ctx = requireContext()
        monthLabel.text = SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(monthCal.time)
        val year = monthCal.get(Calendar.YEAR)
        val month = monthCal.get(Calendar.MONTH)

        val billDays = bills.map { it.dueDay }.toSet()
        val remDays = reminders.filter {
            val c = Calendar.getInstance().apply { timeInMillis = it.triggerAt }
            c.get(Calendar.YEAR) == year && c.get(Calendar.MONTH) == month
        }.map { Calendar.getInstance().apply { timeInMillis = it.triggerAt }.get(Calendar.DAY_OF_MONTH) }.toSet()
        val occDays = occasions.filter {
            it.month == month + 1
        }.map { it.day }.toSet()

        adapter.setMonth(monthCal, billDays, remDays, occDays)
        renderDayDetail()
    }

    private fun onDayTap(day: Int) {
        if (day == 0) return
        selectedDay = day
        adapter.selectedDay = day
        renderDayDetail()
    }

    private fun renderDayDetail() {
        val ctx = requireContext()
        val d = ctx.resources.displayMetrics.density
        dayDetail.removeAllViews()
        val year = monthCal.get(Calendar.YEAR)
        val month = monthCal.get(Calendar.MONTH)

        val items = mutableListOf<String>()
        bills.filter { it.dueDay == selectedDay }.forEach {
            items.add("Bill due: ${it.name} — ${MoneyFormat.format(it.amountMinor, it.currencyCode)}")
        }
        reminders.forEach {
            val c = Calendar.getInstance().apply { timeInMillis = it.triggerAt }
            if (c.get(Calendar.YEAR) == year && c.get(Calendar.MONTH) == month &&
                c.get(Calendar.DAY_OF_MONTH) == selectedDay
            ) {
                val t = SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(it.triggerAt))
                items.add("Reminder: ${it.title} ($t)")
            }
        }
        occasions.filter { it.month == month + 1 && it.day == selectedDay }.forEach {
            items.add("${it.type.lowercase().replaceFirstChar(Char::titlecase)}: ${it.name}")
        }
        val header = TextView(ctx).apply {
            text = "$selectedDay ${SimpleDateFormat("MMMM", Locale.getDefault()).format(monthCal.time)}"
            textSize = 16f
            setTypeface(typeface, Typeface.BOLD)
            setPadding(0, (16 * d).toInt(), 0, (8 * d).toInt())
        }
        dayDetail.addView(header)
        if (items.isEmpty()) {
            dayDetail.addView(TextView(ctx).apply { text = "Nothing scheduled."; textSize = 14f })
        } else {
            items.forEach { dayDetail.addView(TextView(ctx).apply { text = "• $it"; textSize = 14f }) }
        }
    }

    private fun showAddOccasion() {
        val ctx = requireContext()
        val d = ctx.resources.displayMetrics.density
        val form = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding((20 * d).toInt(), (8 * d).toInt(), (20 * d).toInt(), 0)
        }
        val nameInput = EditText(ctx).apply { hint = "Name (e.g. Mom's birthday)" }
        val typeSpinner = Spinner(ctx).apply {
            adapter = ArrayAdapter(ctx, android.R.layout.simple_spinner_dropdown_item,
                listOf("BIRTHDAY", "EVENT", "ANNIVERSARY"))
        }
        val monthPick = NumberPicker(ctx).apply { minValue = 1; maxValue = 12; value = monthCal.get(Calendar.MONTH) + 1 }
        val dayPick = NumberPicker(ctx).apply { minValue = 1; maxValue = 31; value = selectedDay }
        form.addView(nameInput); form.addView(typeSpinner); form.addView(monthPick); form.addView(dayPick)
        AlertDialog.Builder(ctx)
            .setTitle("Add occasion")
            .setView(form)
            .setPositiveButton("Save") { dlg, _ ->
                val name = nameInput.text.toString().trim()
                if (name.isBlank()) {
                    Toast.makeText(ctx, "Give it a name.", Toast.LENGTH_SHORT).show()
                } else {
                    viewLifecycleOwner.lifecycleScope.launch {
                        withContext(DbWriteQueue.dispatcher) {
                            DatabaseProvider.get(ctx).occasionDao().upsert(
                                OccasionEntity(
                                    name = name,
                                    month = monthPick.value,
                                    day = dayPick.value,
                                    type = typeSpinner.selectedItem as String
                                )
                            )
                        }
                        loadData()
                    }
                }
                dlg.dismiss()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    /** Month grid cell with up to three colored dots. */
    private class UnifiedDayAdapter(val onTap: (Int) -> Unit) :
        RecyclerView.Adapter<UnifiedDayAdapter.VH>() {

        data class Cell(val day: Int, val bill: Boolean, val rem: Boolean, val occ: Boolean, val today: Boolean)
        private var cells: List<Cell> = emptyList()
        var selectedDay: Int = -1
            set(v) { field = v; notifyDataSetChanged() }

        class VH(val tv: TextView) : RecyclerView.ViewHolder(tv)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val tv = TextView(parent.context).apply {
                gravity = Gravity.CENTER
                textSize = 15f
                val s = (44 * resources.displayMetrics.density).toInt()
                layoutParams = RecyclerView.LayoutParams(
                    RecyclerView.LayoutParams.MATCH_PARENT, s
                )
                isClickable = true
                isFocusable = true
            }
            return VH(tv)
        }

        override fun onBindViewHolder(h: VH, pos: Int) {
            val c = cells[pos]
            h.tv.text = if (c.day == 0) "" else buildString {
                append(c.day)
                if (c.bill || c.rem || c.occ) {
                    append("\n")
                    if (c.bill) append("●")
                    if (c.rem) append("●")
                    if (c.occ) append("●")
                }
            }
            h.tv.setTypeface(h.tv.typeface, if (c.today) Typeface.BOLD else Typeface.NORMAL)
            h.tv.alpha = if (c.day == selectedDay) 1f else 0.8f
            h.tv.setOnClickListener { onTap(c.day) }
        }

        override fun getItemCount(): Int = cells.size

        fun setMonth(cal: Calendar, billDays: Set<Int>, remDays: Set<Int>, occDays: Set<Int>) {
            val today = Calendar.getInstance()
            val isThisMonth = cal.get(Calendar.YEAR) == today.get(Calendar.YEAR) &&
                    cal.get(Calendar.MONTH) == today.get(Calendar.MONTH)
            val first = (cal.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, 1) }
            val offset = (first.get(Calendar.DAY_OF_WEEK) + 5) % 7
            val max = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
            val list = mutableListOf<Cell>()
            repeat(offset) { list.add(Cell(0, false, false, false, false)) }
            for (dd in 1..max) {
                list.add(Cell(dd, dd in billDays, dd in remDays, dd in occDays,
                    isThisMonth && dd == today.get(Calendar.DAY_OF_MONTH)))
            }
            cells = list
            notifyDataSetChanged()
        }
    }
}
