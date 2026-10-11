package com.loadlift.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.loadlift.data.db.DatabaseProvider
import com.loadlift.data.db.DbWriteQueue
import com.loadlift.data.db.ReminderEntity
import com.loadlift.databinding.FragmentReminderDetailBinding
import com.loadlift.notify.ReminderAlarmScheduler
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Reminder detail: facts + Snooze/Done. Escalation = smart layer. */
class ReminderDetailFragment : Fragment() {

    private var _binding: FragmentReminderDetailBinding? = null
    private val binding get() = _binding!!

    private var reminderId: Long = -1L
    private var reminder: ReminderEntity? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        reminderId = arguments?.getLong(ARG_ID, -1L) ?: -1L
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentReminderDetailBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.backButton.setOnClickListener { parentFragmentManager.popBackStack() }
        binding.snoozeButton.setOnClickListener { reminder?.let { snooze(it) } }
        binding.doneButton.setOnClickListener { reminder?.let { done(it) } }
        viewLifecycleOwner.lifecycleScope.launch {
            val found = withContext(DbWriteQueue.dispatcher) {
                DatabaseProvider.get(requireContext()).reminderDao()
                    .due(Long.MAX_VALUE).firstOrNull { it.id == reminderId }
            }
            reminder = found
            found?.let { render(it) } ?: parentFragmentManager.popBackStack()
        }
    }

    private fun render(r: ReminderEntity) {
        binding.detailTitle.text = r.title
        val fmt = SimpleDateFormat("EEEE, MMM d · h:mm a", Locale.getDefault())
        binding.detailWhen.text = fmt.format(Date(r.triggerAt))
        binding.detailAudit.text =
            if (r.auditTrail.isBlank()) "No activity yet." else "History: ${r.auditTrail}"
    }

    private fun snooze(r: ReminderEntity) {
        viewLifecycleOwner.lifecycleScope.launch {
            val newAt = System.currentTimeMillis() + 3_600_000L
            val fmt = SimpleDateFormat("MMM d HH:mm", Locale.getDefault())
            withContext(DbWriteQueue.dispatcher) {
                DatabaseProvider.get(requireContext()).reminderDao().upsert(
                    r.copy(
                        triggerAt = newAt, state = "SNOOZED", snoozeCount = r.snoozeCount + 1,
                        auditTrail = r.auditTrail + "snoozed→${fmt.format(Date(newAt))};"
                    )
                )
            }
            ReminderAlarmScheduler.cancel(requireContext(), r.id)
            ReminderAlarmScheduler.schedule(requireContext(), r.id, newAt)
            parentFragmentManager.popBackStack()
        }
    }

    private fun done(r: ReminderEntity) {
        viewLifecycleOwner.lifecycleScope.launch {
            val fmt = SimpleDateFormat("MMM d HH:mm", Locale.getDefault())
            withContext(DbWriteQueue.dispatcher) {
                DatabaseProvider.get(requireContext()).reminderDao()
                    .transition(r.id, "DONE", "done@${fmt.format(Date(System.currentTimeMillis()))};")
            }
            ReminderAlarmScheduler.cancel(requireContext(), r.id)
            parentFragmentManager.popBackStack()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        private const val ARG_ID = "reminder_id"
        fun newInstance(id: Long) = ReminderDetailFragment().apply {
            arguments = Bundle().apply { putLong(ARG_ID, id) }
        }
    }
}
