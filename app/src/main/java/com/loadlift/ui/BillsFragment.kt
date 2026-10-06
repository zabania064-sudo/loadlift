package com.loadlift.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import com.loadlift.data.db.BillEntity
import com.loadlift.data.db.DatabaseProvider
import com.loadlift.data.db.DbWriteQueue
import com.loadlift.databinding.FragmentBillsBinding
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * M2: bills list + calendar, manual entry only.
 * Auto-detection from notification tokens lands with the smart layer.
 */
class BillsFragment : Fragment() {
    private var _binding: FragmentBillsBinding? = null
    private val binding get() = _binding!!

    private lateinit var listAdapter: BillAdapter
    private lateinit var calendarAdapter: CalendarAdapter
    private var showingCalendar = false

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentBillsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        listAdapter = BillAdapter(emptyList(), onPaid = { markPaid(it) })
        binding.billsList.layoutManager = LinearLayoutManager(requireContext())
        binding.billsList.adapter = listAdapter

        calendarAdapter = CalendarAdapter()
        binding.billsCalendar.layoutManager = GridLayoutManager(requireContext(), 7)
        binding.billsCalendar.adapter = calendarAdapter

        binding.toggleViewButton.setOnClickListener {
            showingCalendar = !showingCalendar
            binding.toggleViewButton.text = if (showingCalendar) "List" else "Calendar"
            binding.billsList.visibility = if (showingCalendar) View.GONE else View.VISIBLE
            binding.billsCalendar.visibility = if (showingCalendar) View.VISIBLE else View.GONE
            binding.billsMonthLabel.visibility = if (showingCalendar) View.VISIBLE else View.GONE
            binding.billsMonthLabel.text =
                SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(Date())
        }

        binding.addBillFab.setOnClickListener {
            AddBillDialog().apply { onSaved = { loadBills() } }
                .show(parentFragmentManager, "add_bill")
        }
    }

    override fun onResume() {
        super.onResume()
        loadBills()
    }

    private fun loadBills() {
        lifecycleScope.launch {
            val bills = withContext(DbWriteQueue.dispatcher) {
                DatabaseProvider.get(requireContext()).billDao().unpaid()
            }
            listAdapter.update(bills)
            calendarAdapter.setMonth(bills.map { it.dueDay }.toSet())
            binding.billsEmpty.visibility = if (bills.isEmpty() && !showingCalendar) View.VISIBLE else View.GONE
        }
    }

    private fun markPaid(bill: BillEntity) {
        lifecycleScope.launch {
            withContext(DbWriteQueue.dispatcher) {
                DatabaseProvider.get(requireContext()).billDao().markPaid(bill.id)
            }
            loadBills()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
