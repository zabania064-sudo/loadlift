package com.loadlift.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import com.loadlift.databinding.FragmentPlaceholderBinding

/** Bills list + calendar view land in M2. */
class BillsFragment : Fragment() {
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val binding = FragmentPlaceholderBinding.inflate(inflater, container, false)
        binding.placeholderTitle.text = "Bills"
        binding.placeholderBody.text = "Detected bills will appear here, with a calendar view of what's due when. (M2)"
        return binding.root
    }
}
