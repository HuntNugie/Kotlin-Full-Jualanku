package com.example.jualanku.activity

import android.app.DatePickerDialog
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.Toast
import androidx.annotation.ColorRes
import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.viewbinding.ViewBinding
import androidx.core.widget.NestedScrollView
import androidx.lifecycle.lifecycleScope
import com.example.jualanku.R
import com.example.jualanku.activity.auth.LoginActivity
import com.example.jualanku.activity.history.HistoryActivity
import com.example.jualanku.activity.product.ProductActivity
import com.example.jualanku.activity.profile.ProfileActivity
import com.example.jualanku.storage.LocalStorageManager
import com.example.jualanku.model.InventoryException
import com.example.jualanku.databinding.ViewNavigationBinding
import com.example.jualanku.databinding.ViewPageLoadingBinding
import com.example.jualanku.storage.SessionManager
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.util.Calendar
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

abstract class InventoryActivity : AppCompatActivity() {
    protected val storage by lazy { LocalStorageManager.get(this) }
    protected val session by lazy { SessionManager(this) }
    private lateinit var pageLoading: PageLoading
    private val activeButtons = mutableSetOf<View>()

    protected fun show(binding: ViewBinding) {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val root = binding.root
        val padding = intArrayOf(root.paddingLeft, root.paddingTop, root.paddingRight, root.paddingBottom)
        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val safe = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            val keyboard = insets.getInsets(WindowInsetsCompat.Type.ime())
            view.setPadding(padding[0] + safe.left, padding[1] + safe.top,
                padding[2] + safe.right, padding[3] + maxOf(safe.bottom, keyboard.bottom))
            insets
        }
        val container = FrameLayout(this)
        container.addView(root, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        val loading = ViewPageLoadingBinding.inflate(layoutInflater, container, true)
        pageLoading = PageLoading(loading, (root as? ViewGroup)?.getChildAt(0) as? NestedScrollView)
        setContentView(container)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = true
            isAppearanceLightNavigationBars = true
        }
    }

    protected fun <T> work(
        button: View? = null,
        task: suspend () -> T,
        @StringRes loadingText: Int = R.string.loading_save,
        showPageLoading: Boolean = button == null,
        done: (T) -> Unit,
    ): Job {
        if (button != null && (!button.isEnabled || button in activeButtons)) return Job().apply { complete() }
        return lifecycleScope.launch {
            val feedback = button?.let {
                activeButtons.add(it)
                ButtonLoading(it, loadingText)
            }
            feedback?.start()
            if (showPageLoading) pageLoading.start()
            try {
                val result = withContext(Dispatchers.IO) { task() }
                if (!isFinishing) done(result)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                if (!isFinishing) {
                    val message = (error as? InventoryException)?.message ?: getString(R.string.loading_unexpected_error)
                    if (showPageLoading) {
                        pageLoading.failure(message) { work(button, task, loadingText, showPageLoading, done) }
                    } else {
                        notifyUser(message)
                    }
                }
            } finally {
                if (button != null) activeButtons.remove(button)
                feedback?.finish()
                if (showPageLoading) pageLoading.finish()
            }
        }
    }

    protected fun enableWhenIdle(button: View) {
        if (button !in activeButtons) button.isEnabled = true
    }

    protected fun notifyUser(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }

    protected fun open(screen: Class<out InventoryActivity>, id: Long? = null, key: String = RECORD_ID) {
        startActivity(Intent(this, screen).apply { if (id != null) putExtra(key, id) })
    }

    protected fun replaceTask(screen: Class<out InventoryActivity>, configure: Intent.() -> Unit = {}) {
        startActivity(Intent(this, screen).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK).apply(configure))
        finish()
    }

    protected fun recordId(key: String = RECORD_ID): Long? =
        intent.getLongExtra(key, -1).takeIf { it > 0 }

    protected fun missing(message: String) {
        notifyUser(message)
        finish()
    }

    protected fun choose(title: String, options: List<String>, selected: Int = -1, chosen: (Int) -> Unit) {
        MaterialAlertDialogBuilder(this)
            .setTitle(title)
            .setSingleChoiceItems(options.toTypedArray(), selected) { dialog, index ->
                dialog.dismiss()
                chosen(index)
            }
            .setNegativeButton(R.string.batal, null)
            .show()
    }

    protected fun confirm(title: String, message: String, action: String, confirmed: () -> Unit) {
        MaterialAlertDialogBuilder(this)
            .setTitle(title)
            .setMessage(message)
            .setNegativeButton(R.string.batal, null)
            .setPositiveButton(action) { _, _ -> confirmed() }
            .show()
    }

    protected fun pickDate(timestamp: Long, selected: (Long) -> Unit) {
        val date = Calendar.getInstance().apply { timeInMillis = timestamp }
        DatePickerDialog(this, { _, year, month, day ->
            date.set(year, month, day)
            selected(date.timeInMillis)
        }, date.get(Calendar.YEAR), date.get(Calendar.MONTH), date.get(Calendar.DAY_OF_MONTH)).show()
    }

    protected fun chipSelection(button: MaterialButton, selected: Boolean) {
        button.isSelected = selected
        button.backgroundTintList = ColorStateList.valueOf(color(if (selected) R.color.brown else R.color.soft))
        button.setTextColor(color(if (selected) R.color.surface else R.color.brown))
    }

    private fun color(@ColorRes color: Int): Int = ContextCompat.getColor(this, color)

    protected fun navigation(binding: ViewNavigationBinding, selected: Tab) {
        val entries = listOf(binding.home, binding.products, binding.history, binding.profile)
        entries.zip(Tab.entries).forEach { (view, tab) ->
            view.isSelected = tab == selected
            view.setOnClickListener {
                if (tab != selected) {
                    startActivity(Intent(this, tab.screen).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP))
                    if (selected != Tab.HOME) finish()
                }
            }
        }
        val (icon, label) = when (selected) {
            Tab.HOME -> {
                binding.homeIcon.setImageResource(R.drawable.nav_home_selected)
                binding.homeIcon to binding.homeLabel
            }
            Tab.PRODUCTS -> {
                binding.productsIcon.setImageResource(R.drawable.nav_products_selected)
                binding.productsIcon to binding.productsLabel
            }
            Tab.HISTORY -> binding.historyIcon to binding.historyLabel
            Tab.PROFILE -> {
                binding.profileIcon.setImageResource(R.drawable.nav_profile_selected)
                binding.profileIcon to binding.profileLabel
            }
        }
        if (selected == Tab.HISTORY) icon.imageTintList = ColorStateList.valueOf(color(R.color.brown))
        label.setTextColor(color(R.color.brown))
        label.setTypeface(label.typeface, Typeface.BOLD)
    }

    protected enum class Tab(val screen: Class<out InventoryActivity>) {
        HOME(DashboardActivity::class.java),
        PRODUCTS(ProductActivity::class.java),
        HISTORY(HistoryActivity::class.java),
        PROFILE(ProfileActivity::class.java),
    }

    companion object {
        const val RECORD_ID = "record_id"
        const val CATEGORY_ID = "category_id"
    }
}

abstract class PrivateActivity : InventoryActivity() {
    private var resumeJob: Job? = null
    protected var userId: Long = -1
        private set

    final override fun onResume() {
        super.onResume()
        resumeJob = work(task = {
            val id = session.activeUserId()
            if (id != null && !storage.hasAccount(id)) {
                session.logout()
                null
            } else {
                id
            }
        }) { active ->
            if (active == null) {
                replaceTask(LoginActivity::class.java)
            } else {
                userId = active
                refresh()
            }
        }
    }

    override fun onPause() {
        resumeJob?.cancel()
        super.onPause()
    }

    protected abstract fun refresh()
}
