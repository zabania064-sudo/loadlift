package com.loadlift.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import com.loadlift.R
import com.loadlift.data.db.BillEntity
import com.loadlift.data.db.DatabaseProvider
import com.loadlift.data.db.DbWriteQueue
import com.loadlift.databinding.FragmentBillsBinding
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Bills: filter chips (All / Due soon / Paid) + list/calendar toggle.
 * Tap a bill → detail. Manual entry only; detection = smart layer.
 */
class BillsFragment : Fragment() {
    private var _binding: FragmentBillsBinding? = null
    private val binding get() = _binding!!

    private lateinit var listAdapter: BillAdapter
    private lateinit var calendarAdapter: CalendarAdapter
    private var showingCalendar = false
    private var filter: Filter = Filter.ALL
    private var allBills: List<BillEntity> = emptyList()

    private enum class Filter { ALL, DUE_SOON, PAID }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentBillsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        com.loadlift.DrawerToggle.bind(this)
        binding.appbar.appbarTitle.text = "Bills"
        binding.appbar.appbarAction.apply {
            visibility = View.VISIBLE
            setImageResource(R.drawable.ic_add)
            setOnClickListener { openAddDialog() }
        }
        binding.billsLede.text = "Bills detected from your notifications."
        binding.billDisclosure2.text =
            "Bill watcher reads your notifications on this phone. Raw messages are never stored."
        listAdapter = BillAdapter(emptyList(), onTap = { openDetail(it) })
        binding.billsList.layoutManager = LinearLayoutManager(requireContext())
        binding.billsList.adapter = listAdapter

        calendarAdapter = CalendarAdapter()
        binding.billsCalendar.layoutManager = GridLayoutManager(requireContext(), 7)
        binding.billsCalendar.adapter = calendarAdapter

        binding.chipAll.setOnClickListener { setFilter(Filter.ALL) }
        binding.chipDueSoon.setOnClickListener { setFilter(Filter.DUE_SOON) }
        binding.chipPaid.setOnClickListener { setFilter(Filter.PAID) }

        styleViewSeg()
        binding.segList.setOnClickListener { setShowingCalendar(false) }
        binding.segCalendar.setOnClickListener { setShowingCalendar(true) }
    }

    /** Prototype List/Calendar segmented: sliding pill on the active view. */
    private fun styleViewSeg() {
        val ctx = requireContext()
        val tv = android.util.TypedValue()
        listOf(binding.segList to !showingCalendar, binding.segCalendar to showingCalendar)
            .forEach { (seg, selected) ->
                if (selected) {
                    seg.setBackgroundResource(R.drawable.seg_pill_on)
                    seg.elevation = android.util.TypedValue.applyDimension(
                        android.util.TypedValue.COMPLEX_UNIT_DIP, 2f,
                        resources.displayMetrics
                    )
                    ctx.theme.resolveAttribute(R.attr.llInk, tv, true)
                } else {
                    seg.setBackgroundResource(R.drawable.seg_pill_off)
                    seg.elevation = 0f
                    ctx.theme.resolveAttribute(R.attr.llMuted, tv, true)
                }
                seg.setTextColor(tv.data)
            }
    }

    private fun setShowingCalendar(calendar: Boolean) {
        showingCalendar = calendar
        styleViewSeg()
        binding.billsList.visibility = if (showingCalendar) View.GONE else View.VISIBLE
        binding.billsCalendar.visibility = if (showingCalendar) View.VISIBLE else View.GONE
        binding.billsMonthLabel.visibility = if (showingCalendar) View.VISIBLE else View.GONE
        binding.billsMonthLabel.text =
            SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(Date())
        applyFilter()
    }

    private fun openAddDialog() {
        AddBillDialog().apply { onSaved = { loadBills() } }
            .show(parentFragmentManager, "add_bill")
    }

    override fun onResume() {
        super.onResume()
        loadBills()
    }

    private fun setFilter(f: Filter) {
        filter = f
        applyFilter()
        // Selected chip reads solid; others dimmed.
        styleChip(binding.chipAll, f == Filter.ALL)
        styleChip(binding.chipDueSoon, f == Filter.DUE_SOON)
        styleChip(binding.chipPaid, f == Filter.PAID)
    }

    /** Prototype .chip: ink fill when on, hairline surface when off. */
    private fun styleChip(button: android.widget.Button, selected: Boolean) {
        val ctx = requireContext()
        val tv = android.util.TypedValue()
        if (selected) {
            button.setBackgroundResource(R.drawable.chip_on)
            ctx.theme.resolveAttribute(R.attr.llBackground, tv, true)
            button.setTextColor(tv.data)
        } else {
            button.setBackgroundResource(R.drawable.chip_off)
            ctx.theme.resolveAttribute(R.attr.llMuted, tv, true)
            button.setTextColor(tv.data)
        }
    }

    private fun loadBills() {
        viewLifecycleOwner.lifecycleScope.launch {
            allBills = withContext(DbWriteQueue.dispatcher) {
                DatabaseProvider.get(requireContext()).billDao().all()
            }
            applyFilter()
        }
    }

    private fun applyFilter() {
        val unpaid = allBills.filter { !it.isPaid }
        val shown = when (filter) {
            Filter.ALL -> unpaid
            Filter.PAID -> allBills.filter { it.isPaid }
            Filter.DUE_SOON -> unpaid.filter { isDueSoon(it.dueDay) }
        }
        listAdapter.update(shown)
        calendarAdapter.setMonth(unpaid.map { it.dueDay }.toSet())
        binding.billsEmpty.visibility =
            if (shown.isEmpty() && !showingCalendar) View.VISIBLE else View.GONE
    }

    /** True if dueDay falls within the next 7 days (wraps month end). */
    private fun isDueSoon(dueDay: Int): Boolean {
        val today = Calendar.getInstance().get(Calendar.DAY_OF_MONTH)
        val daysInMonth = Calendar.getInstance().getActualMaximum(Calendar.DAY_OF_MONTH)
        val diff = (dueDay - today + daysInMonth) % daysInMonth
        return diff <= 7
    }

    private fun openDetail(bill: BillEntity) {
        parentFragmentManager.beginTransaction()
            .replace(R.id.navHost, BillDetailFragment.newInstance(bill.id))
            .addToBackStack("bill_detail")
            .commit()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
