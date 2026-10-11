package com.loadlift

import android.content.Intent
import android.graphics.Typeface
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.GravityCompat
import androidx.drawerlayout.widget.DrawerLayout
import androidx.fragment.app.Fragment
import com.loadlift.billing.EntitlementManager
import com.loadlift.databinding.ActivityMainBinding
import com.loadlift.ui.BillsFragment
import com.loadlift.ui.HomeFragment
import com.loadlift.ui.MealsFragment
import com.loadlift.ui.MoreFragment
import com.loadlift.ui.PaywallFragment
import com.loadlift.ui.RemindersFragment
import com.loadlift.ui.SetupWizardActivity
import com.loadlift.ui.SubscriptionKillerFragment
import com.loadlift.ui.ThemePrefs
import com.loadlift.ui.UnifiedCalendarFragment

/**
 * App shell: flyout (drawer) navigation. Everything lives in one menu —
 * main sections, Plus features, settings. The bottom tab bar is gone.
 */
class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private var currentDest: Dest = Dest.HOME

    enum class Dest { HOME, BILLS, MEALS, REMINDERS, SUBKILLER, UNIFIEDCAL, PLUS, MORE }

    private data class Item(
        val dest: Dest, val icon: Int, val label: String,
        val locked: Boolean = false, val badge: String? = null
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        ThemePrefs.applyTo(this)
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        if (!SetupWizardActivity.isWizardDone(this)) {
            startActivity(Intent(this, SetupWizardActivity::class.java))
        }

        currentDest = savedInstanceState?.getString(KEY_DEST)?.let {
            runCatching { Dest.valueOf(it) }.getOrDefault(Dest.HOME)
        } ?: Dest.HOME
        if (savedInstanceState == null) showDest(Dest.HOME, addToBackStack = false)
        else renderDrawer()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(KEY_DEST, currentDest.name)
    }

    override fun onResume() {
        super.onResume()
        renderDrawer() // entitlement may have changed (e.g. test-mode toggle)
    }

    /** Fragments call this from their appbar menu button. */
    fun openDrawer() {
        renderDrawer()
        binding.drawerLayout.openDrawer(GravityCompat.START)
    }

    fun closeDrawer() {
        binding.drawerLayout.closeDrawer(GravityCompat.START)
    }

    fun navigateTo(dest: Dest) = showDest(dest)

    private fun showDest(dest: Dest, addToBackStack: Boolean = true) {
        currentDest = dest
        closeDrawer()
        // Drop pushed detail screens when switching destinations.
        supportFragmentManager.popBackStack(null, androidx.fragment.app.FragmentManager.POP_BACK_STACK_INCLUSIVE)
        val fragment: Fragment = when (dest) {
            Dest.HOME -> HomeFragment()
            Dest.BILLS -> BillsFragment()
            Dest.MEALS -> MealsFragment()
            Dest.REMINDERS -> RemindersFragment()
            Dest.SUBKILLER -> SubscriptionKillerFragment()
            Dest.UNIFIEDCAL -> UnifiedCalendarFragment()
            Dest.PLUS -> PaywallFragment()
            Dest.MORE -> MoreFragment()
        }
        val tx = supportFragmentManager.beginTransaction().replace(R.id.navHost, fragment)
        if (addToBackStack) tx.addToBackStack(dest.name)
        tx.commit()
        renderDrawer()
    }

    // -- Drawer -----------------------------------------------------------

    private fun renderDrawer() {
        val isPlus = EntitlementManager.isPlus(this)
        binding.flyoutStatus.text = when (EntitlementManager.state(this)) {
            EntitlementManager.State.PLUS_ACTIVE -> "Plus active"
            EntitlementManager.State.PLUS_GRACE -> "Plus · grace period"
            else -> "Free plan"
        }
        val items = binding.flyoutItems
        items.removeAllViews()
        val lockMark = if (isPlus) null else "Locked"
        addSection(items, null, listOf(
            Item(Dest.HOME, R.drawable.ic_nav_home, "Home"),
            Item(Dest.BILLS, R.drawable.ic_nav_bills, "Bills"),
            Item(Dest.MEALS, R.drawable.ic_nav_meals, "Meals"),
            Item(Dest.REMINDERS, R.drawable.ic_nav_reminders, "Reminders"),
        ))
        addSection(items, "Plus", listOf(
            Item(Dest.SUBKILLER, R.drawable.ic_nav_bills, "Subscription check", badge = lockMark),
            Item(Dest.UNIFIEDCAL, R.drawable.ic_nav_reminders, "Unified calendar", badge = lockMark),
            Item(Dest.PLUS, R.drawable.ic_nav_home, "LoadLift Plus",
                badge = if (isPlus) "Active" else "Upgrade"),
        ))
        addSection(items, null, listOf(
            Item(Dest.MORE, R.drawable.ic_nav_dots, "Settings"),
        ))
    }

    private fun addSection(parent: LinearLayout, title: String?, items: List<Item>) {
        if (title != null) {
            val tv = TextView(this).apply {
                text = title.uppercase()
                textSize = 11f
                setTypeface(typeface, Typeface.BOLD)
                val tv2 = TypedValue()
                theme.resolveAttribute(R.attr.llMuted, tv2, true)
                setTextColor(tv2.data)
                setPadding(dp(20), dp(16), dp(20), dp(4))
            }
            parent.addView(tv)
        }
        items.forEach { parent.addView(drawerRow(it)) }
    }

    private fun drawerRow(item: Item): View {
        val tv = TypedValue()
        theme.resolveAttribute(R.attr.llInk, tv, true); val ink = tv.data
        theme.resolveAttribute(R.attr.llMuted, tv, true); val muted = tv.data
        theme.resolveAttribute(R.attr.llPrimarySoft, tv, true); val soft = tv.data
        theme.resolveAttribute(androidx.appcompat.R.attr.colorPrimary, tv, true); val primary = tv.data

        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(20), dp(13), dp(20), dp(13))
            isClickable = true
            isFocusable = true
            if (item.dest == currentDest) setBackgroundColor(soft)
        }
        val icon = ImageView(this).apply {
            setImageResource(item.icon)
            setColorFilter(if (item.dest == currentDest) primary else muted)
            layoutParams = LinearLayout.LayoutParams(dp(24), dp(24))
        }
        val label = TextView(this).apply {
            text = item.label
            textSize = 15.5f
            setTypeface(typeface, if (item.dest == currentDest) Typeface.BOLD else Typeface.NORMAL)
            setTextColor(if (item.dest == currentDest) primary else ink)
            setPadding(dp(14), 0, 0, 0)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        row.addView(icon)
        row.addView(label)
        item.badge?.let { b ->
            row.addView(TextView(this).apply {
                text = b
                textSize = 11.5f
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(if (b == "Active") primary else muted)
            })
        }
        row.setOnClickListener { showDest(item.dest) }
        return row
    }

    private fun dp(v: Int): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), resources.displayMetrics).toInt()

    companion object {
        private const val KEY_DEST = "current_dest"
    }
}

/**
 * One-line wiring for the shared appbar's menu button.
 * Call from a fragment's onViewCreated: DrawerToggle.bind(this).
 */
object DrawerToggle {
    fun bind(fragment: Fragment) {
        val activity = fragment.activity as? MainActivity ?: return
        fragment.view?.findViewById<View>(R.id.appbarMenu)?.setOnClickListener {
            activity.openDrawer()
        }
    }
}
