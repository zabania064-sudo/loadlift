package com.loadlift.ui

import android.os.Bundle
import android.text.Html
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationManagerCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.loadlift.R
import com.loadlift.billing.EntitlementManager
import com.loadlift.data.db.DatabaseProvider
import com.loadlift.data.db.DbWriteQueue
import com.loadlift.databinding.FragmentHomeBinding
import com.loadlift.databinding.ItemTimelineBinding
import com.loadlift.plus.DigestBuilder
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** Home (mockup s-home): appbar, timeline digest, Bills being watched, Reminders. */
class HomeFragment : Fragment() {
    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        com.loadlift.DrawerToggle.bind(this)
        binding.appbar.appbarTitle.text = "LoadLift"
        binding.appbar.appbarAction.apply {
            visibility = View.VISIBLE
            setImageResource(R.drawable.ic_nav_more)
            setOnClickListener {
                (activity as? com.loadlift.MainActivity)?.openDrawer()
            }
        }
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
        load()
    }

    private fun load() {
        viewLifecycleOwner.lifecycleScope.launch {
            val ctx = requireContext()
            val listenerOn = NotificationManagerCompat.getEnabledListenerPackages(ctx).contains(ctx.packageName)
            val db = withContext(DbWriteQueue.dispatcher) { DatabaseProvider.get(ctx) }
            val bills = withContext(DbWriteQueue.dispatcher) { db.billDao().all() }
            val reminders = withContext(DbWriteQueue.dispatcher) { db.reminderDao().due(Long.MAX_VALUE) }
            val meals = withContext(DbWriteQueue.dispatcher) { db.mealDao().all() }
            val occasions = withContext(DbWriteQueue.dispatcher) {
                try { db.occasionDao().all() } catch (e: Exception) { emptyList() }
            }
            renderDigest(bills, reminders, occasions)
            val unpaid = bills.filter { !it.isPaid }.sortedBy { it.dueDay }
            renderTimeline(unpaid.size, reminders.size, unpaid.firstOrNull()?.name, reminders.firstOrNull())
            renderBillRows(unpaid.take(3))
            renderReminderRows(reminders.take(3))
            binding.billDisclosure.text =
                if (listenerOn) "Bill watcher reads your notifications on this phone. Raw messages are never stored."
                else "Turn on notification access in More → Settings so the bill watcher can work."
        }
    }

    /** Synthesis digest (Plus): one smart daily summary. Free users get a
        locked teaser that routes to the paywall. */
    private fun renderDigest(
        bills: List<com.loadlift.data.db.BillEntity>,
        reminders: List<com.loadlift.data.db.ReminderEntity>,
        occasions: List<com.loadlift.data.db.OccasionEntity>
    ) {
        val ctx = requireContext()
        val card = binding.digestCard
        card.removeAllViews()
        val title = android.widget.TextView(ctx).apply {
            text = "Today's digest"
            textSize = 13f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
        }
        val body = android.widget.TextView(ctx).apply {
            textSize = 14.5f
            setPadding(0, 6, 0, 0)
            setLineSpacing(4f, 1f)
        }
        card.addView(title)
        card.addView(body)
        if (EntitlementManager.isPlus(ctx)) {
            body.text = DigestBuilder.build(
                DigestBuilder.Input(
                    bills = bills,
                    reminders = reminders,
                    occasions = occasions,
                    currency = Prefs.country(ctx).currency
                )
            )
            card.setOnClickListener(null)
        } else {
            body.text = "Your day, summarized in one line — bills, reminders, occasions. Plus only."
            card.setOnClickListener {
                parentFragmentManager.beginTransaction()
                    .replace(R.id.navHost, PaywallFragment())
                    .addToBackStack("paywall")
                    .commit()
            }
        }
    }

    private fun renderTimeline(
        billCount: Int, remCount: Int, nextBill: String?,
        nextRem: com.loadlift.data.db.ReminderEntity?
    ) {
        val tl = binding.timeline
        tl.removeAllViews()
        val inflater = LayoutInflater.from(requireContext())
        val items = mutableListOf(
            "Now" to "<b>Today.</b> $billCount bills on watch, $remCount reminders."
        )
        nextBill?.let { items += "Bills" to "<b>Next bill:</b> $it." }
        nextRem?.let {
            val fmt = SimpleDateFormat("h:mm a", Locale.getDefault())
            items += fmt.format(Date(it.triggerAt)) to "<b>${it.title}</b>"
        }
        items.forEachIndexed { i, (time, body) ->
            addTimeline(inflater, tl, time, body, i == items.lastIndex)
        }
    }

    private fun addTimeline(inflater: LayoutInflater, parent: LinearLayout, time: String, bodyHtml: String, last: Boolean) {
        val row = ItemTimelineBinding.inflate(inflater, parent, false)
        row.timelineTime.text = time
        row.timelineBody.text = Html.fromHtml(bodyHtml, Html.FROM_HTML_MODE_LEGACY)
        row.timelineLine.visibility = if (last) View.GONE else View.VISIBLE
        parent.addView(row.root)
    }

    private fun renderBillRows(bills: List<com.loadlift.data.db.BillEntity>) {
        val container = binding.homeBills
        container.removeAllViews()
        if (bills.isEmpty()) {
            container.addView(homeCard("Nothing on watch", "Add a bill to start tracking it.", null))
        } else {
            bills.forEach { b ->
                container.addView(homeCard(
                    b.name,
                    "Due day ${b.dueDay} · ${MoneyFormat.format(b.amountMinor, b.currencyCode)}",
                    { (activity as? com.loadlift.MainActivity)?.navigateTo(com.loadlift.MainActivity.Dest.BILLS) }
                ))
            }
        }
    }

    private fun renderReminderRows(reminders: List<com.loadlift.data.db.ReminderEntity>) {
        val container = binding.homeReminders
        container.removeAllViews()
        if (reminders.isEmpty()) {
            container.addView(homeCard("Nothing pending.", "Nice.", null))
        } else {
            val fmt = SimpleDateFormat("EEE h:mm a", Locale.getDefault())
            reminders.forEach { r ->
                container.addView(homeCard(
                    r.title,
                    fmt.format(Date(r.triggerAt)),
                    { (activity as? com.loadlift.MainActivity)?.navigateTo(com.loadlift.MainActivity.Dest.REMINDERS) }
                ))
            }
        }
    }

    /** Card-based row (digest stays as-is; these two were flat rows). */
    private fun homeCard(title: String, sub: String, onTap: (() -> Unit)?): View {
        val ctx = requireContext()
        val d = ctx.resources.displayMetrics.density
        val card = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            val p = (14 * d).toInt()
            setPadding(p, p, p, p)
            setBackgroundResource(R.drawable.day_card_bg)
            isClickable = onTap != null
            isFocusable = onTap != null
        }
        val t = TextView(ctx).apply {
            text = title
            textSize = 15f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
        }
        val s = TextView(ctx).apply {
            text = sub
            textSize = 13f
            setPadding(0, (2 * d).toInt(), 0, 0)
        }
        card.addView(t)
        card.addView(s)
        onTap?.let { card.setOnClickListener { it() } }
        val lp = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        )
        lp.setMargins(0, 0, 0, (10 * d).toInt())
        card.layoutParams = lp
        return card
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
