package com.example.jualanku

import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.view.View
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.jualanku.activity.auth.LoginActivity
import java.util.concurrent.FutureTask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LayoutInflationTest {
    @Test
    fun loginAttachesToAnAndroidWindow() {
        ActivityScenario.launch(LoginActivity::class.java).use { scenario ->
            scenario.onActivity { assertNotNull(it.findViewById<View>(R.id.submit)) }
        }
    }

    @Test
    fun allSixteenLayoutsInflateAndMeasureAtPhoneWidths() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = ContextThemeWrapper(instrumentation.targetContext, R.style.Theme_JualanKu)
        val layouts = listOf(
            R.layout.activity_splash, R.layout.activity_login, R.layout.activity_register,
            R.layout.activity_dashboard, R.layout.activity_product, R.layout.activity_product_detail,
            R.layout.activity_product_create, R.layout.activity_product_edit, R.layout.activity_stock_in,
            R.layout.activity_stock_out, R.layout.activity_category, R.layout.activity_category_form,
            R.layout.activity_history, R.layout.activity_history_detail, R.layout.activity_profile,
            R.layout.activity_profile_edit,
        )
        val layoutCheck = FutureTask {
            val inflater = LayoutInflater.from(context)
            val density = context.resources.displayMetrics.density
            for (layout in layouts) {
                for ((widthDp, heightDp) in listOf(392 to 850, 320 to 480)) {
                    val width = (widthDp * density).toInt()
                    val height = (heightDp * density).toInt()
                    val view = inflater.inflate(layout, null)
                    view.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                        View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY))
                    view.layout(0, 0, width, height)
                    assertEquals(width, view.measuredWidth)
                    assertEquals(height, view.measuredHeight)
                }
            }
        }
        instrumentation.runOnMainSync(layoutCheck)
        layoutCheck.get()
    }
}
