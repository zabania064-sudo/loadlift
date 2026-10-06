package com.loadlift.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.app.NotificationManagerCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.loadlift.R
import com.loadlift.data.db.DatabaseProvider
import com.loadlift.data.db.DbWriteQueue
import com.loadlift.databinding.FragmentHomeBinding
import com.loadlift.databinding.ItemSummaryRowBinding
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar

/** Home: "Good morning" + at-a-glance rows. Digest engine = smart layer. */
class HomeFragment : Fragment() {
    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onResume() {
        super.onResume()
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        binding.greeting.text = when (hour) {
            in 0..4 -> "Up late?"
            in 5..11 -> "Good morning"
            in 12..17 -> "Good afternoon"
            else -> "Good evening"
        }
        loadSummary()
    }

    private fun loadSummary() {
        lifecycleScope.launch {
            val ctx = requireContext()
            val listenerOn = NotificationManagerCompat.getEnabledListenerPackages(ctx).contains(ctx.packageName)
            val (bills, reminders, meals) = withContext(DbWriteQueue.dispatcher) {
                val db = DatabaseProvider.get(ctx)
                Triple(
                    db.billDao().all(),
                    db.reminderDao().due(Long.MAX_VALUE),
                    db.mealDao().all()
                )
            }
            val unpaid = bills.filter { !it.isPaid }
            val today = Calendar.getInstance().get(Calendar.DAY_OF_MONTH)
            val daysInMonth = Calendar.getInstance().getActualMaximum(Calendar.DAY_OF_MONTH)
            val dueSoon = unpaid.count {
                (it.dueDay - today + daysInMonth) % daysInMonth <= 7
            }
            binding.homeLede.text =
                if (listenerOn) "Your bill watcher is listening. Here's the rundown."
                else "Turn on notification access in More → Settings so bills get watched."

            val rows = binding.summaryRows
            rows.removeAllViews()
            val inflater = LayoutInflater.from(ctx)
            addRow(inflater, rows, R.drawable.ic_nav_bills, "Bills",
                "${unpaid.size} unpaid · $dueSoon due soon", R.id.nav_bills)
            addRow(inflater, rows, R.drawable.ic_nav_reminders, "Reminders",
                "${reminders.size} upcoming", R.id.nav_reminders)
            addRow(inflater, rows, R.drawable.ic_nav_meals, "Meals",
                "${meals.size} planned this week", R.id.nav_meals)
        }
    }

    private fun addRow(
        inflater: LayoutInflater, parent: ViewGroup,
        icon: Int, title: String, sub: String, tabId: Int
    ) {
        val row = ItemSummaryRowBinding.inflate(inflater, parent, false)
        row.rowIcon.setImageResource(icon)
        row.rowTitle.text = title
        row.rowSub.text = sub
        row.rowContent.setOnClickListener {
            (activity as? com.loadlift.MainActivity)?.selectTab(tabId)
        }
        parent.addView(row.root)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
