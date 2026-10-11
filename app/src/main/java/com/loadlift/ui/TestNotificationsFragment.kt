package com.loadlift.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import com.loadlift.databinding.FragmentTestNotificationsBinding
import com.loadlift.notify.TestNotificationSender

/**
 * Debug-only: fire test notifications through the real system pipeline to
 * stress-test BERT classification + bill auto-detection. Each button posts
 * a real notification; watch the Bills tab for what gets detected.
 */
class TestNotificationsFragment : Fragment() {

    private var _binding: FragmentTestNotificationsBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentTestNotificationsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.backButton.setOnClickListener { parentFragmentManager.popBackStack() }
        val ctx = requireContext()
        TestNotificationSender.SCENARIOS.forEach { scenario ->
            val row = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(0, 0, 0, 24)
            }
            val label = TextView(ctx).apply {
                text = scenario.label
                textSize = 14f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
            }
            val preview = TextView(ctx).apply {
                text = "\"${scenario.text}\""
                textSize = 12.5f
                setPadding(0, 4, 0, 8)
            }
            val button = Button(ctx).apply {
                text = "Fire notification"
                setOnClickListener {
                    TestNotificationSender.send(ctx, scenario)
                    Toast.makeText(ctx, "Posted — check the notification shade, then Bills.", Toast.LENGTH_SHORT).show()
                }
            }
            row.addView(label)
            row.addView(preview)
            row.addView(button)
            binding.scenarioList.addView(row)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
