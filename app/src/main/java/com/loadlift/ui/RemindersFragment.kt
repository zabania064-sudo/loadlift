package com.loadlift.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.loadlift.R
import com.loadlift.data.db.DatabaseProvider
import com.loadlift.data.db.DbWriteQueue
import com.loadlift.data.db.ReminderEntity
import com.loadlift.databinding.FragmentRemindersBinding
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Reminders list. Tap → detail (Snooze/Done). Escalation = smart layer. */
class RemindersFragment : Fragment() {
    private var _binding: FragmentRemindersBinding? = null
    private val binding get() = _binding!!

    private lateinit var adapter: ReminderAdapter

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentRemindersBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        com.loadlift.DrawerToggle.bind(this)
        binding.appbar.appbarTitle.text = "Reminders"
        binding.appbar.appbarAction.apply {
            visibility = View.VISIBLE
            setImageResource(R.drawable.ic_add)
            setOnClickListener { openAddDialog() }
        }
        adapter = ReminderAdapter(emptyList(), onTap = { openDetail(it) })
        binding.remindersList.layoutManager = LinearLayoutManager(requireContext())
        binding.remindersList.adapter = adapter
    }

    private fun openAddDialog() {
        AddReminderDialog().apply { onSaved = { load() } }
            .show(parentFragmentManager, "add_reminder")
    }

    override fun onResume() {
        super.onResume()
        load()
    }

    private fun load() {
        viewLifecycleOwner.lifecycleScope.launch {
            val reminders = withContext(DbWriteQueue.dispatcher) {
                DatabaseProvider.get(requireContext()).reminderDao()
                    .due(Long.MAX_VALUE)
                    .sortedBy { it.triggerAt }
            }
            adapter.update(reminders)
            binding.remindersEmpty.visibility = if (reminders.isEmpty()) View.VISIBLE else View.GONE
        }
    }

    private fun openDetail(r: ReminderEntity) {
        parentFragmentManager.beginTransaction()
            .replace(R.id.navHost, ReminderDetailFragment.newInstance(r.id))
            .addToBackStack("reminder_detail")
            .commit()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
