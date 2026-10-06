package com.loadlift.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.DialogFragment
import androidx.lifecycle.lifecycleScope
import com.loadlift.data.db.DatabaseProvider
import com.loadlift.data.db.DbWriteQueue
import com.loadlift.data.db.MealEntity
import com.loadlift.databinding.DialogAddMealBinding
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Manual meal entry. Price-table estimates land with the backend data. */
class AddMealDialog : DialogFragment() {

    private var _binding: DialogAddMealBinding? = null
    private val binding get() = _binding!!

    var dayOfWeek: Int = 1 // 1 = Monday
    var dayName: String = "Monday"
    var onSaved: (() -> Unit)? = null

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = DialogAddMealBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.mealDayLabel.text = dayName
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
        val name = binding.inputMealName.text.toString().trim()
        val notes = binding.inputMealNotes.text.toString().trim()
        val costInput = binding.inputMealCost.text.toString().trim()
        val costMinor = if (costInput.isEmpty()) null else MoneyFormat.parseToMinor(costInput)

        val error = when {
            name.isEmpty() -> "Give the meal a name."
            costInput.isNotEmpty() && costMinor == null -> "Enter a valid cost, e.g. 150.00."
            else -> null
        }
        if (error != null) {
            binding.inputError.text = error
            binding.inputError.visibility = View.VISIBLE
            return
        }

        lifecycleScope.launch {
            withContext(DbWriteQueue.dispatcher) {
                DatabaseProvider.get(requireContext()).mealDao().insert(
                    MealEntity(dayOfWeek = dayOfWeek, name = name, notes = notes, estimatedCostMinor = costMinor)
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
