package com.loadlift

import android.content.Intent
import android.os.Bundle
import android.util.TypedValue
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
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
 * M1 app shell: prototype #tabbar (custom icon+label tabs, no M3 indicator)
 * across the five v1 sections. First launch routes through the setup wizard.
 */
class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private var currentTabId = R.id.nav_home

    private data class Tab(
        val root: LinearLayout, val icon: ImageView,
        val label: TextView, val itemId: Int
    )

    private lateinit var tabs: List<Tab>

    override fun onCreate(savedInstanceState: Bundle?) {
        ThemePrefs.applyTo(this)
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        if (!SetupWizardActivity.isWizardDone(this)) {
            startActivity(Intent(this, SetupWizardActivity::class.java))
        }

        tabs = listOf(
            Tab(binding.tabHome, binding.tabHomeIcon, binding.tabHomeLabel, R.id.nav_home),
            Tab(binding.tabBills, binding.tabBillsIcon, binding.tabBillsLabel, R.id.nav_bills),
            Tab(binding.tabMeals, binding.tabMealsIcon, binding.tabMealsLabel, R.id.nav_meals),
            Tab(binding.tabReminders, binding.tabRemindersIcon, binding.tabRemindersLabel, R.id.nav_reminders),
            Tab(binding.tabMore, binding.tabMoreIcon, binding.tabMoreLabel, R.id.nav_more),
        )
        tabs.forEach { tab -> tab.root.setOnClickListener { selectTab(tab.itemId) } }

        currentTabId = savedInstanceState?.getInt(KEY_TAB, R.id.nav_home) ?: R.id.nav_home
        setActiveTab(currentTabId)
        if (savedInstanceState == null) {
            showTab(HomeFragment())
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(KEY_TAB, currentTabId)
    }

    /** Switch tabs programmatically (used by Home summary rows). */
    fun selectTab(tabId: Int) {
        currentTabId = tabId
        setActiveTab(tabId)
        showTab(
            when (tabId) {
                R.id.nav_bills -> BillsFragment()
                R.id.nav_meals -> MealsFragment()
                R.id.nav_reminders -> RemindersFragment()
                R.id.nav_more -> MoreFragment()
                else -> HomeFragment()
            }
        )
    }

    /** Prototype .tab.on: active tab tinted primary, the rest faint. */
    private fun setActiveTab(tabId: Int) {
        val tv = TypedValue()
        theme.resolveAttribute(androidx.appcompat.R.attr.colorPrimary, tv, true)
        val active = tv.data
        theme.resolveAttribute(R.attr.llFaint, tv, true)
        val inactive = tv.data
        tabs.forEach { tab ->
            val on = tab.itemId == tabId
            tab.icon.setColorFilter(if (on) active else inactive)
            tab.label.setTextColor(if (on) active else inactive)
        }
    }

    private fun showTab(fragment: Fragment) {
        // Drop any pushed detail screens when switching tabs.
        supportFragmentManager.popBackStack(null, androidx.fragment.app.FragmentManager.POP_BACK_STACK_INCLUSIVE)
        supportFragmentManager.beginTransaction()
            .replace(R.id.navHost, fragment)
            .commit()
    }

    companion object {
        private const val KEY_TAB = "current_tab"
    }
}
