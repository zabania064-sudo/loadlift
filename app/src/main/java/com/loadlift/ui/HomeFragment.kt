package com.loadlift.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.app.NotificationManagerCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.loadlift.data.db.DatabaseProvider
import com.loadlift.databinding.FragmentHomeBinding
import kotlinx.coroutines.launch

/** Home = "Needs attention" digest. Full digest engine lands in M4. */
class HomeFragment : Fragment() {
    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onResume() {
        super.onResume()
        val ctx = requireContext()
        val listenerOn = NotificationManagerCompat.getEnabledListenerPackages(ctx).contains(ctx.packageName)
        binding.listenerState.text =
            if (listenerOn) "Bill watcher: listening ✓" else "Bill watcher: off — enable it in More → Settings"
        lifecycleScope.launch {
            val count = runCatching {
                DatabaseProvider.get(ctx).tokenDao().recent(1000).size
            }.getOrElse { 0 }
            binding.tokenCount.text = "$count notifications processed"
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
