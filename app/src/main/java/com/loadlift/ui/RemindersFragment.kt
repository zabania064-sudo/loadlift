package com.loadlift.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import com.loadlift.databinding.FragmentPlaceholderBinding

/** Smart reminders + escalation land in M3. */
class RemindersFragment : Fragment() {
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val binding = FragmentPlaceholderBinding.inflate(inflater, container, false)
        binding.placeholderTitle.text = "Reminders"
        binding.placeholderBody.text = "Smart reminders with can't-ignore escalation live here. (M3)"
        return binding.root
    }
}
