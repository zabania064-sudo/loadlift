package com.loadlift.ui

import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.loadlift.data.db.DatabaseProvider
import com.loadlift.data.db.DbWriteQueue
import com.loadlift.data.db.ReminderEntity
import com.loadlift.notify.ReminderAlarmScheduler
import com.loadlift.plus.DetectedSubscription
import com.loadlift.plus.SubscriptionDetector
import com.loadlift.plus.SubscriptionStore
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar

/**
 * Subscription killer (Plus). Finds recurring charges in bill history,
 * shows the yearly cost of each, and tracks real savings from cancellations.
 * Entry is Plus-gated via [PlusGate].
 */
class SubscriptionKillerFragment : Fragment() {

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        if (!PlusGate.require(this)) {
            // Gate routes to paywall; show an empty view meanwhile.
            return View(requireContext())
        }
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
            text = "Subscription check"
            textSize = 24f
            setTypeface(typeface, Typeface.BOLD)
            setPadding(0, (8 * d).toInt(), 0, 0)
        }
        val lede = TextView(ctx).apply {
            text = "Recurring charges hiding in your bills. Cancel one and the yearly savings are real money back."
            textSize = 14f
            setPadding(0, (8 * d).toInt(), 0, (16 * d).toInt())
        }
        val savingsView = TextView(ctx).apply {
            textSize = 16f
            setTypeface(typeface, Typeface.BOLD)
        }
        val list = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }

        root.addView(back)
        root.addView(title)
        root.addView(lede)
        root.addView(savingsView)
        root.addView(list)

        val scroll = ScrollView(ctx).apply { addView(root) }

        viewLifecycleOwner.lifecycleScope.launch {
            val bills = withContext(DbWriteQueue.dispatcher) {
                DatabaseProvider.get(ctx).billDao().all()
            }
            val detected = SubscriptionDetector.detect(bills)
            val savings = SubscriptionStore.savingsByCurrency(ctx, detected)
            savingsView.text = if (savings.isEmpty()) {
                "Nothing cancelled yet — your savings will show here."
            } else {
                val parts = savings.map { (c, minor) ->
                    "${MoneyFormat.format(minor, c)}/yr"
                }
                "You've saved ${parts.joinToString(" + ")} by cancelling."
            }
            val active = detected.filter { !SubscriptionStore.isCancelled(ctx, it) }
            val cancelled = detected.filter { SubscriptionStore.isCancelled(ctx, it) }

            if (active.isEmpty() && cancelled.isEmpty()) {
                list.addView(TextView(ctx).apply {
                    text = "No recurring charges found yet. They appear once the same biller shows up twice in your bills."
                    textSize = 14f
                    setPadding(0, (16 * d).toInt(), 0, 0)
                })
                return@launch
            }
            active.forEach { list.addView(subCard(it, false) { refresh() }) }
            if (cancelled.isNotEmpty()) {
                list.addView(TextView(ctx).apply {
                    text = "Cancelled"
                    textSize = 16f
                    setTypeface(typeface, Typeface.BOLD)
                    setPadding(0, (24 * d).toInt(), 0, (8 * d).toInt())
                })
                cancelled.forEach { list.addView(subCard(it, true) { refresh() }) }
            }
        }
        return scroll
    }

    private fun refresh() {
        parentFragmentManager.beginTransaction()
            .detach(this).attach(this).commit()
    }

    private fun subCard(
        sub: DetectedSubscription, cancelled: Boolean, onChange: () -> Unit
    ): View {
        val ctx = requireContext()
        val d = ctx.resources.displayMetrics.density
        val card = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            val p = (16 * d).toInt()
            setPadding(p, p, p, p)
            setBackgroundResource(android.R.drawable.dialog_holo_light_frame)
        }
        val name = TextView(ctx).apply {
            text = sub.merchant
            textSize = 17f
            setTypeface(typeface, Typeface.BOLD)
        }
        val detail = TextView(ctx).apply {
            text = "${MoneyFormat.format(sub.monthlyMinor, sub.currency)}/mo · " +
                    "${MoneyFormat.format(sub.yearlyMinor, sub.currency)}/yr · " +
                    "${sub.occurrences} charges seen"
            textSize = 13f
            setPadding(0, (4 * d).toInt(), 0, (12 * d).toInt())
        }
        card.addView(name)
        card.addView(detail)

        val row = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END
        }
        if (!cancelled) {
            val remind = Button(ctx).apply {
                text = "Remind me"
                setOnClickListener { remindToCancel(sub); onChange() }
            }
            val cancel = Button(ctx).apply {
                text = "Mark cancelled"
                setOnClickListener {
                    SubscriptionStore.markCancelled(ctx, sub)
                    Toast.makeText(ctx, "Cancelled — savings updated.", Toast.LENGTH_SHORT).show()
                    onChange()
                }
            }
            row.addView(remind)
            row.addView(cancel)
        } else {
            val undo = Button(ctx).apply {
                text = "Still paying"
                setOnClickListener {
                    SubscriptionStore.uncancel(ctx, sub.key)
                    onChange()
                }
            }
            row.addView(undo)
        }
        card.addView(row)
        val lp = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        )
        lp.setMargins(0, 0, 0, (12 * d).toInt())
        card.layoutParams = lp
        return card
    }

    private fun remindToCancel(sub: DetectedSubscription) {
        val ctx = requireContext()
        val cal = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, 1)
            set(Calendar.HOUR_OF_DAY, 9)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
        }
        viewLifecycleOwner.lifecycleScope.launch {
            val id = withContext(DbWriteQueue.dispatcher) {
                DatabaseProvider.get(ctx).reminderDao().upsert(
                    ReminderEntity(title = "Cancel ${sub.merchant} subscription", triggerAt = cal.timeInMillis)
                )
            }
            ReminderAlarmScheduler.schedule(ctx, id, cal.timeInMillis)
            Toast.makeText(ctx, "Reminder set for tomorrow 9am.", Toast.LENGTH_SHORT).show()
        }
    }
}
