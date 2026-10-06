package com.loadlift.ui

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.loadlift.data.db.ReminderEntity
import com.loadlift.databinding.ItemReminderBinding
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ReminderAdapter(
    private var reminders: List<ReminderEntity>,
    private val onSnooze: (ReminderEntity) -> Unit,
    private val onDone: (ReminderEntity) -> Unit
) : RecyclerView.Adapter<ReminderAdapter.ReminderViewHolder>() {

    inner class ReminderViewHolder(val binding: ItemReminderBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ReminderViewHolder {
        val binding = ItemReminderBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return ReminderViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ReminderViewHolder, position: Int) {
        val r = reminders[position]
        holder.binding.reminderTitle.text = r.title
        val fmt = SimpleDateFormat("EEE, MMM d · h:mm a", Locale.getDefault())
        val state = if (r.state == "SNOOZED") " (snoozed ×${r.snoozeCount})" else ""
        holder.binding.reminderWhen.text = fmt.format(Date(r.triggerAt)) + state
        holder.binding.reminderSnoozeButton.setOnClickListener { onSnooze(r) }
        holder.binding.reminderDoneButton.setOnClickListener { onDone(r) }
    }

    override fun getItemCount(): Int = reminders.size

    fun update(new: List<ReminderEntity>) {
        reminders = new
        notifyDataSetChanged()
    }
}
