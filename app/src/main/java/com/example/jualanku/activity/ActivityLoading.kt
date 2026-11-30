package com.example.jualanku.activity

import android.graphics.Color
import android.graphics.drawable.Drawable
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import androidx.annotation.StringRes
import androidx.core.content.ContextCompat
import androidx.core.view.isInvisible
import androidx.core.view.isVisible
import com.example.jualanku.R
import com.example.jualanku.databinding.ViewPageLoadingBinding
import com.google.android.material.button.MaterialButton
import com.google.android.material.progressindicator.CircularProgressIndicatorSpec
import com.google.android.material.progressindicator.IndeterminateDrawable
import kotlin.math.roundToInt

internal class PageLoading(
    private val binding: ViewPageLoadingBinding,
    private val content: View?,
) {
    private var pending = 0
    private var error: Pair<String, () -> Unit>? = null
    private val showLoading = Runnable {
        if (pending > 0) {
            content?.isInvisible = true
            binding.root.isVisible = true
            binding.progress.isVisible = true
            binding.retry.isVisible = false
            binding.message.setText(R.string.loading_page)
        }
    }

    init {
        if (content == null) {
            val params = binding.loadingPanel.layoutParams as FrameLayout.LayoutParams
            params.gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            params.bottomMargin = binding.root.dp(84)
            binding.loadingPanel.layoutParams = params
        }
    }

    fun start() {
        if (pending++ == 0) {
            error = null
            binding.root.isVisible = false
            binding.root.postOnAnimation(showLoading)
        }
    }

    fun failure(message: String, retry: () -> Unit) {
        error = message to retry
    }

    fun finish() {
        pending--
        if (pending != 0) return
        binding.root.removeCallbacks(showLoading)
        val failure = error
        if (failure == null) {
            binding.root.isVisible = false
            content?.isVisible = true
        } else {
            content?.isInvisible = true
            binding.progress.isVisible = false
            binding.message.text = failure.first
            binding.retry.isVisible = true
            binding.retry.setOnClickListener { failure.second() }
            binding.root.isVisible = true
        }
    }
}

internal class ButtonLoading(private val button: View, @param:StringRes private val label: Int) {
    private val textView = button as? TextView
    private val materialButton = button as? MaterialButton
    private val previousText = textView?.text
    private val previousIcon = materialButton?.icon
    private val previousCompounds = textView?.compoundDrawablesRelative
    private val previousSize = materialButton?.iconSize
    private var spinner: IndeterminateDrawable<CircularProgressIndicatorSpec>? = null
    private val showLoading = Runnable {
        val text = textView ?: return@Runnable
        text.setText(label)
        val size = button.dp(16)
        val spec = CircularProgressIndicatorSpec(button.context, null).apply {
            indicatorSize = size
            indicatorInset = 0
            trackThickness = button.dp(2)
            trackColor = Color.TRANSPARENT
            indicatorColors = intArrayOf(ContextCompat.getColor(button.context, R.color.brown))
        }
        val indicator = IndeterminateDrawable.createCircularDrawable(button.context, spec)
        spinner = indicator
        if (materialButton != null) {
            materialButton.iconSize = size
            materialButton.icon = indicator
        } else {
            indicator.setBounds(0, 0, size, size)
            text.setCompoundDrawablesRelative(indicator, null, null, null)
        }
        indicator.start()
    }

    fun start() {
        button.isEnabled = false
        button.postOnAnimation(showLoading)
    }

    fun finish() {
        button.removeCallbacks(showLoading)
        if (spinner != null) {
            spinner?.stop()
            textView?.text = previousText
            if (materialButton != null) {
                materialButton.icon = previousIcon
                materialButton.iconSize = previousSize ?: 0
            } else {
                val drawables = previousCompounds ?: arrayOfNulls<Drawable>(4)
                textView?.setCompoundDrawablesRelative(drawables[0], drawables[1], drawables[2], drawables[3])
            }
        }
        button.isEnabled = true
    }
}

private fun View.dp(value: Int): Int = (value * resources.displayMetrics.density).roundToInt()
