package com.loadlift

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import com.loadlift.databinding.ActivityMainBinding
import com.loadlift.ui.BillsFragment
import com.loadlift.ui.HomeFragment
import com.loadlift.ui.MealsFragment
import com.loadlift.ui.MoreFragment
import com.loadlift.ui.RemindersFragment
import com.loadlift.ui.SetupWizardActivity
import com.loadlift.ui.ThemePrefs

/**
 * M1 app shell: bottom navigation across the five v1 sections.
 * First launch routes through the setup wizard (skippable).
 */
class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        ThemePrefs.applyTo(this)
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        if (!SetupWizardActivity.isWizardDone(this)) {
            startActivity(Intent(this, SetupWizardActivity::class.java))
        }

        binding.bottomNav.setOnItemSelectedListener { item ->
            showTab(
                when (item.itemId) {
                    R.id.nav_bills -> BillsFragment()
                    R.id.nav_reminders -> RemindersFragment()
                    R.id.nav_meals -> MealsFragment()
                    R.id.nav_more -> MoreFragment()
                    else -> HomeFragment()
                }
            )
            true
        }
        if (savedInstanceState == null) {
            binding.bottomNav.selectedItemId = R.id.nav_home
        }
    }

    /** Switch tabs programmatically (used by Home summary rows). */
    fun selectTab(tabId: Int) {
        binding.bottomNav.selectedItemId = tabId
    }

    private fun showTab(fragment: Fragment) {
        // Drop any pushed detail screens when switching tabs.
        supportFragmentManager.popBackStack(null, androidx.fragment.app.FragmentManager.POP_BACK_STACK_INCLUSIVE)
        supportFragmentManager.beginTransaction()
            .replace(R.id.navHost, fragment)
            .commit()
    }
}
