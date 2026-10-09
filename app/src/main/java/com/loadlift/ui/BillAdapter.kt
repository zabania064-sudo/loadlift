package com.loadlift.ui

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.loadlift.data.db.BillEntity
import com.loadlift.databinding.ItemBillBinding
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class BillAdapter(
    private var bills: List<BillEntity>,
    private val onTap: (BillEntity) -> Unit
) : RecyclerView.Adapter<BillAdapter.BillViewHolder>() {

    inner class BillViewHolder(val binding: ItemBillBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): BillViewHolder {
        val binding = ItemBillBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return BillViewHolder(binding)
    }

    override fun onBindViewHolder(holder: BillViewHolder, position: Int) {
        val bill = bills[position]
        holder.binding.billName.text = bill.name
        val dueDate = nextDueDate(bill.dueDay)
        val fmt = SimpleDateFormat("MMM d", Locale.getDefault())
        holder.binding.billDue.text =
            "${MoneyFormat.format(bill.amountMinor, bill.currencyCode)} · due ${fmt.format(dueDate.time)}"
        // Due-soon badge: unpaid and due within 7 days.
        val daysUntil = ((dueDate.timeInMillis - System.currentTimeMillis()) / 86_400_000L).toInt()
        holder.binding.billDueBadge.visibility =
            if (!bill.isPaid && daysUntil in 0..7) View.VISIBLE else View.GONE
        holder.binding.rowContent.setOnClickListener { onTap(bill) }
    }

    override fun getItemCount(): Int = bills.size

    fun update(newBills: List<BillEntity>) {
        bills = newBills
        notifyDataSetChanged()
    }

    companion object {
        /** Next calendar date carrying this day-of-month. */
        fun nextDueDate(dueDay: Int): Calendar {
            val now = Calendar.getInstance()
            val due = (now.clone() as Calendar).apply {
                set(Calendar.DAY_OF_MONTH, dueDay.coerceIn(1, getActualMaximum(Calendar.DAY_OF_MONTH)))
                set(Calendar.HOUR_OF_DAY, 23); set(Calendar.MINUTE, 59)
            }
            if (due.before(now)) due.add(Calendar.MONTH, 1)
            return due
        }
    }
}
