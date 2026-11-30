package com.example.jualanku

import android.widget.TextView
import android.view.View
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.jualanku.activity.ButtonLoading
import com.example.jualanku.activity.PageLoading
import com.example.jualanku.activity.auth.LoginActivity
import com.example.jualanku.databinding.ViewPageLoadingBinding
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ActivityLoadingTest {
    @Test
    fun disablingAndRestoringButtonKeepsOriginalLabel() {
        ActivityScenario.launch(LoginActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val submit = activity.findViewById<TextView>(R.id.submit)
                val label = submit.text
                val loading = ButtonLoading(submit, R.string.loading_login)
                loading.start()
                assertFalse(submit.isEnabled)
                loading.finish()
                assertTrue(submit.isEnabled)
                assertEquals(label, submit.text)
            }
        }
    }

    @Test
    fun pageErrorExposesRetryAndSuccessClearsPanel() {
        ActivityScenario.launch(LoginActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val view = ViewPageLoadingBinding.inflate(activity.layoutInflater)
                val loading = PageLoading(view, null)
                loading.start()
                loading.failure("Penyimpanan gagal") { loading.start() }
                loading.finish()
                assertEquals(View.VISIBLE, view.root.visibility)
                assertTrue(view.retry.isEnabled)
                assertEquals("Penyimpanan gagal", view.message.text.toString())
                assertTrue(view.retry.performClick())
                loading.finish()
                assertEquals(View.GONE, view.root.visibility)
            }
        }
    }
}
