package com.loadlift.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import androidx.lifecycle.lifecycleScope
import com.loadlift.data.db.BillEntity
import com.loadlift.data.db.DatabaseProvider
import com.loadlift.data.db.DbWriteQueue
import com.loadlift.R
import com.loadlift.databinding.DialogAddBillBinding
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Manual bill entry. Auto-detection from notifications lands with the smart layer. */
class AddBillDialog : BottomSheetDialogFragment() {

    override fun getTheme(): Int = R.style.LL_SheetDialog

    private var _binding: DialogAddBillBinding? = null
    private val binding get() = _binding!!

    var onSaved: (() -> Unit)? = null

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = DialogAddBillBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.closeButton.setOnClickListener { dismiss() }
        binding.saveButton.setOnClickListener { save() }
    }

}
