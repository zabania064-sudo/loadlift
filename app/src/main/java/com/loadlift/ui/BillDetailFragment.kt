package com.loadlift.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.loadlift.data.db.BillEntity
import com.loadlift.data.db.DatabaseProvider
import com.loadlift.data.db.DbWriteQueue
import com.loadlift.databinding.FragmentBillDetailBinding
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Bill detail (mockup s-billdetail): facts + actions. Auto-detected bills show their confidence. */
class BillDetailFragment : Fragment() {

    private var _binding: FragmentBillDetailBinding? = null
    private val binding get() = _binding!!

    private var billId: Long = -1L
    private var bill: BillEntity? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        billId = arguments?.getLong(ARG_ID, -1L) ?: -1L
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentBillDetailBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.backButton.setOnClickListener { parentFragmentManager.popBackStack() }
        binding.markPaidButton.setOnClickListener {
            bill?.let { b ->
                viewLifecycleOwner.lifecycleScope.launch {
                    withContext(DbWriteQueue.dispatcher) {
                        DatabaseProvider.get(requireContext()).billDao().markPaid(b.id)
                    }
                    parentFragmentManager.popBackStack()
                }
            }
        }
        binding.deleteButton.setOnClickListener {
            bill?.let { b ->
                viewLifecycleOwner.lifecycleScope.launch {
                    withContext(DbWriteQueue.dispatcher) {
                        DatabaseProvider.get(requireContext()).billDao().delete(b.id)
                    }
                    parentFragmentManager.popBackStack()
                }
            }
        }
        viewLifecycleOwner.lifecycleScope.launch {
            val found = withContext(DbWriteQueue.dispatcher) {
                DatabaseProvider.get(requireContext()).billDao().all()
                    .firstOrNull { it.id == billId }
            }
            bill = found
            found?.let { render(it) } ?: parentFragmentManager.popBackStack()
        }
    }

    private fun render(b: BillEntity) {
        binding.detailName.text = b.name
        binding.detailSource.text =
            if (b.sourcePackage == "manual") "Added by you" else "Spotted in a notification"
        binding.detailAmount.text = MoneyFormat.format(b.amountMinor, b.currencyCode)
        binding.detailDueDay.text = "Day ${b.dueDay} of the month"
        binding.markPaidButton.visibility = if (b.isPaid) View.GONE else View.VISIBLE
        // Honest confidence note for auto-detected bills.
        if (b.isAutoDetected) {
            binding.detailConfidence.visibility = View.VISIBLE
            binding.detailConfidence.text = when (b.confidence) {
                "HIGH" -> "Read from a notification on your phone: name, amount and due date all matched."
                else -> "Read from a notification on your phone. Double-check the amount and date — tap to edit."
            }
        } else {
            binding.detailConfidence.visibility = View.GONE
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        private const val ARG_ID = "bill_id"
        fun newInstance(id: Long) = BillDetailFragment().apply {
            arguments = Bundle().apply { putLong(ARG_ID, id) }
        }
    }
}
