package com.loadlift.ui

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.loadlift.databinding.ItemCalendarDayBinding
import java.util.Calendar

/** Simple month grid. Dots mark days with unpaid bills due. Manual data only. */
class CalendarAdapter : RecyclerView.Adapter<CalendarAdapter.DayViewHolder>() {

    private var days: List<DayCell> = emptyList()

    data class DayCell(val dayOfMonth: Int, val hasDue: Boolean, val isToday: Boolean)

    inner class DayViewHolder(val binding: ItemCalendarDayBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): DayViewHolder {
        val binding = ItemCalendarDayBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return DayViewHolder(binding)
    }

    override fun onBindViewHolder(holder: DayViewHolder, position: Int) {
        val cell = days[position]
        if (cell.dayOfMonth == 0) {
            holder.binding.dayNumber.text = ""
            holder.binding.dueDot.visibility = View.INVISIBLE
        } else {
            holder.binding.dayNumber.text = cell.dayOfMonth.toString()
            holder.binding.dueDot.visibility = if (cell.hasDue) View.VISIBLE else View.INVISIBLE
            holder.binding.dayNumber.alpha = if (cell.isToday) 1f else 0.75f
        }
    }

    override fun getItemCount(): Int = days.size

    /** Rebuilds the grid for the current month given the set of due days. */
    fun setMonth(dueDays: Set<Int>) {
        val cal = Calendar.getInstance()
        val today = cal.get(Calendar.DAY_OF_MONTH)
        cal.set(Calendar.DAY_OF_MONTH, 1)
        // Monday-first offset
        val offset = (cal.get(Calendar.DAY_OF_WEEK) + 5) % 7
        val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val cells = mutableListOf<DayCell>()
        repeat(offset) { cells.add(DayCell(0, false, false)) }
        for (d in 1..daysInMonth) {
            cells.add(DayCell(d, d in dueDays, d == today))
        }
        days = cells
        notifyDataSetChanged()
    }
}
