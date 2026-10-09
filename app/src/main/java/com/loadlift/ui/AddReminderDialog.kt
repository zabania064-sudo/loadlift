package com.loadlift.ui

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import androidx.lifecycle.lifecycleScope
import com.loadlift.data.db.DatabaseProvider
import com.loadlift.data.db.DbWriteQueue
import com.loadlift.data.db.ReminderEntity
import com.loadlift.R
import com.loadlift.databinding.DialogAddReminderBinding
import com.loadlift.notify.ReminderAlarmScheduler
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** Manual reminder entry with basic exact-alarm scheduling. Escalation = smart layer. */
class AddReminderDialog : BottomSheetDialogFragment() {

    override fun getTheme(): Int = R.style.LL_SheetDialog

    private var _binding: DialogAddReminderBinding? = null
    private val binding get() = _binding!!

    var onSaved: (() -> Unit)? = null
    private var triggerAt: Long = 0L

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = DialogAddReminderBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.quick1h.setOnClickListener {
            triggerAt = System.currentTimeMillis() + 3_600_000L
            renderWhen()
        }
        binding.quickTomorrow.setOnClickListener {
            val cal = Calendar.getInstance().apply {
                add(Calendar.DAY_OF_YEAR, 1)
                set(Calendar.HOUR_OF_DAY, 8); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0)
            }
            triggerAt = cal.timeInMillis
            renderWhen()
        }
        binding.pickCustom.setOnClickListener { pickCustom() }
        binding.closeButton.setOnClickListener { dismiss() }
        binding.saveButton.setOnClickListener { save() }
    }

    private fun pickCustom() {
        val cal = Calendar.getInstance()
        DatePickerDialog(requireContext(), { _, y, m, d ->
            TimePickerDialog(requireContext(), { _, hh, mm ->
                cal.set(y, m, d, hh, mm, 0)
                triggerAt = cal.timeInMillis
                renderWhen()
            }, cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE), false).show()
        }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show()
    }

    private fun renderWhen() {
        val fmt = SimpleDateFormat("EEE, MMM d · h:mm a", Locale.getDefault())
        binding.chosenWhen.text = fmt.format(Date(triggerAt))
    }


    private fun save() {
        val title = binding.inputTitle.text.toString().trim()
        val error = when {
            title.isEmpty() -> "What should I remind you about?"
            triggerAt <= System.currentTimeMillis() -> "Pick a time in the future."
            else -> null
        }
        if (error != null) {
            binding.inputError.text = error
            binding.inputError.visibility = View.VISIBLE
            return
        }
        lifecycleScope.launch {
            val id = withContext(DbWriteQueue.dispatcher) {
                DatabaseProvider.get(requireContext()).reminderDao().upsert(
                    ReminderEntity(title = title, triggerAt = triggerAt)
                )
            }
            ReminderAlarmScheduler.schedule(requireContext(), id, triggerAt)
            onSaved?.invoke()
            dismiss()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
