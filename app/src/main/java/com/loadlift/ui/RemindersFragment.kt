package com.loadlift.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.loadlift.data.db.DatabaseProvider
import com.loadlift.data.db.DbWriteQueue
import com.loadlift.data.db.ReminderEntity
import com.loadlift.databinding.FragmentRemindersBinding
import com.loadlift.notify.ReminderAlarmScheduler
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * M3: reminders list — add, snooze (+1h), done. Basic alarms only.
 * The can't-ignore escalation ladder lands with the smart layer.
 */
class RemindersFragment : Fragment() {
    private var _binding: FragmentRemindersBinding? = null
    private val binding get() = _binding!!

    private lateinit var adapter: ReminderAdapter

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentRemindersBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        adapter = ReminderAdapter(emptyList(), onSnooze = { snooze(it) }, onDone = { done(it) })
        binding.remindersList.layoutManager = LinearLayoutManager(requireContext())
        binding.remindersList.adapter = adapter
        binding.addReminderFab.setOnClickListener {
            AddReminderDialog().apply { onSaved = { load() } }
                .show(parentFragmentManager, "add_reminder")
        }
    }

    override fun onResume() {
        super.onResume()
        load()
    }

    private fun load() {
        lifecycleScope.launch {
            val reminders = withContext(DbWriteQueue.dispatcher) {
                DatabaseProvider.get(requireContext()).reminderDao()
                    .due(Long.MAX_VALUE)
                    .sortedBy { it.triggerAt }
            }
            adapter.update(reminders)
            binding.remindersEmpty.visibility = if (reminders.isEmpty()) View.VISIBLE else View.GONE
        }
    }

    private fun snooze(r: ReminderEntity) {
        lifecycleScope.launch {
            val newAt = System.currentTimeMillis() + 3_600_000L
            withContext(DbWriteQueue.dispatcher) {
                DatabaseProvider.get(requireContext()).reminderDao().upsert(
                    r.copy(
                        triggerAt = newAt,
                        state = "SNOOZED",
                        snoozeCount = r.snoozeCount + 1,
                        auditTrail = r.auditTrail + "snoozed→${fmt(newAt)};"
                    )
                )
            }
            ReminderAlarmScheduler.cancel(requireContext(), r.id)
            ReminderAlarmScheduler.schedule(requireContext(), r.id, newAt)
            load()
        }
    }

    private fun done(r: ReminderEntity) {
        lifecycleScope.launch {
            withContext(DbWriteQueue.dispatcher) {
                DatabaseProvider.get(requireContext()).reminderDao()
                    .transition(r.id, "DONE", "done@${fmt(System.currentTimeMillis())};")
            }
            ReminderAlarmScheduler.cancel(requireContext(), r.id)
            load()
        }
    }

    private fun fmt(t: Long): String =
        SimpleDateFormat("MMM d HH:mm", Locale.getDefault()).format(Date(t))

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
