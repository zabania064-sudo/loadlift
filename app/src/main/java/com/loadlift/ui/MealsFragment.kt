package com.loadlift.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import com.loadlift.databinding.FragmentPlaceholderBinding

/** Meal planner lands in M5. */
class MealsFragment : Fragment() {
    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val binding = FragmentPlaceholderBinding.inflate(inflater, container, false)
        binding.placeholderTitle.text = "Meals"
        binding.placeholderBody.text = "Your weekly meal planner with honest price estimates lives here. (M5)"
        return binding.root
    }
}
