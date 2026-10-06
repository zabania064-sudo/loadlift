package com.loadlift.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.DialogFragment
import androidx.lifecycle.lifecycleScope
import com.loadlift.data.db.BillEntity
import com.loadlift.data.db.DatabaseProvider
import com.loadlift.data.db.DbWriteQueue
import com.loadlift.databinding.DialogAddBillBinding
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Manual bill entry. Auto-detection from notifications lands with the smart layer. */
class AddBillDialog : DialogFragment() {

    private var _binding: DialogAddBillBinding? = null
    private val binding get() = _binding!!

    var onSaved: (() -> Unit)? = null

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = DialogAddBillBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.cancelButton.setOnClickListener { dismiss() }
        binding.saveButton.setOnClickListener { save() }
    }

    override fun onStart() {
        super.onStart()
        // Dialog windows default to wrap-content width — force full width.
        dialog?.window?.setLayout(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
    }

    private fun save() {
        val name = binding.inputName.text.toString().trim()
        val amountMinor = MoneyFormat.parseToMinor(binding.inputAmount.text.toString())
        val dueDay = binding.inputDueDay.text.toString().trim().toIntOrNull()

        val error = when {
            name.isEmpty() -> "Give the bill a name."
            amountMinor == null -> "Enter a valid amount, e.g. 2450.50."
            dueDay == null || dueDay !in 1..31 -> "Due day must be 1–31."
            else -> null
        }
        if (error != null) {
            binding.inputError.text = error
            binding.inputError.visibility = View.VISIBLE
            return
        }

        lifecycleScope.launch {
            withContext(DbWriteQueue.dispatcher) {
                DatabaseProvider.get(requireContext()).billDao().upsert(
                    BillEntity(
                        name = name,
                        amountMinor = amountMinor!!,
                        currencyCode = "PHP",
                        dueDay = dueDay!!,
                        sourcePackage = "manual",
                        detectedAt = System.currentTimeMillis()
                    )
                )
            }
            onSaved?.invoke()
            dismiss()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
