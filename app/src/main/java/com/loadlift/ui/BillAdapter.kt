package com.loadlift.ui

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.loadlift.data.db.BillEntity
import com.loadlift.databinding.ItemBillBinding

class BillAdapter(
    private var bills: List<BillEntity>,
    private val onPaid: (BillEntity) -> Unit
) : RecyclerView.Adapter<BillAdapter.BillViewHolder>() {

    inner class BillViewHolder(val binding: ItemBillBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): BillViewHolder {
        val binding = ItemBillBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return BillViewHolder(binding)
    }

    override fun onBindViewHolder(holder: BillViewHolder, position: Int) {
        val bill = bills[position]
        holder.binding.billName.text = bill.name
        holder.binding.billAmount.text = MoneyFormat.format(bill.amountMinor, bill.currencyCode)
        holder.binding.billDue.text = "Due on day ${bill.dueDay} of the month"
        holder.binding.billPaidButton.setOnClickListener { onPaid(bill) }
    }

    override fun getItemCount(): Int = bills.size

    fun update(newBills: List<BillEntity>) {
        bills = newBills
        notifyDataSetChanged()
    }
}
