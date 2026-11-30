package com.example.jualanku

import android.app.Activity
import android.content.Intent
import android.os.SystemClock
import android.view.View
import android.widget.EditText
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.matcher.RootMatchers.isDialog
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import com.example.jualanku.activity.DashboardActivity
import com.example.jualanku.activity.SplashActivity
import com.example.jualanku.activity.auth.LoginActivity
import com.example.jualanku.activity.auth.RegisterActivity
import com.example.jualanku.activity.history.HistoryActivity
import com.example.jualanku.activity.history.HistoryDetailActivity
import com.example.jualanku.activity.product.ProductActivity
import com.example.jualanku.activity.product.ProductCreateActivity
import com.example.jualanku.activity.product.ProductDetailActivity
import com.example.jualanku.activity.product.ProductEditActivity
import com.example.jualanku.activity.profile.ProfileActivity
import com.example.jualanku.activity.profile.ProfileEditActivity
import java.util.UUID
import java.util.concurrent.FutureTask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class InventoryNavigationTest {
    private val test = InstrumentationRegistry.getInstrumentation()

    @Test
    fun launcherToLogoutCoversAllV2ScreensAndOriginalHistory() {
        val email = "ui-${UUID.randomUUID()}@example.com"
        val password = "inventaris123"
        val context = test.targetContext
        context.startActivity(Intent(context, SplashActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))

        val login = resumed<LoginActivity>()
        main { login.tap(R.id.alternate) }
        val register = resumed<RegisterActivity>()
        main {
            register.fill(R.id.owner, "Pemilik")
            register.fill(R.id.business, "Usaha")
            register.fill(R.id.email, email)
            register.fill(R.id.password, password)
            register.fill(R.id.confirmation, password)
            register.tap(R.id.submit)
            assertTrue(!register.findViewById<View>(R.id.submit).isEnabled)
            register.findViewById<View>(R.id.submit).performClick()
        }

        val freshLogin = resumed<LoginActivity>()
        main {
            assertTrue(freshLogin !== login)
            freshLogin.fill(R.id.email, email)
            freshLogin.fill(R.id.password, password)
            freshLogin.tap(R.id.submit)
        }

        val dashboard = resumed<DashboardActivity>()
        await { dashboard.text(R.id.product_count) == "0" }
        main { dashboard.tap(R.id.create) }
        val create = resumed<ProductCreateActivity>()
        await { create.findViewById<View>(R.id.submit).isEnabled }
        main {
            assertEquals("BRG-0001", create.text(R.id.code))
            create.fill(R.id.name, "Beras")
            create.fill(R.id.category, "Sembako")
            create.fill(R.id.purchase_price, "10000")
            create.fill(R.id.selling_price, "12000")
            create.fill(R.id.stock, "10")
            create.fill(R.id.unit, "kg")
            create.tap(R.id.submit)
            create.findViewById<View>(R.id.submit).performClick()
        }
        resumed<DashboardActivity>()
        await { dashboard.text(R.id.product_count) == "1" }
        main { dashboard.tap(R.id.products) }

        val list = resumed<ProductActivity>()
        await { list.findViewById<RecyclerView>(R.id.items).adapter?.itemCount == 1 }
        openFirstRow(list)
        val detail = resumed<ProductDetailActivity>()
        await { detail.text(R.id.name) == "Beras" }
        main { detail.tap(R.id.edit) }
        val edit = resumed<ProductEditActivity>()
        await { edit.findViewById<View>(R.id.submit).isEnabled }
        main {
            assertEquals("10", edit.text(R.id.stock))
            edit.fill(R.id.stock, "20")
            edit.tap(R.id.submit)
        }
        resumed<ProductDetailActivity>()
        await { detail.text(R.id.stock).startsWith("20") }
        main { detail.tap(R.id.delete) }
        onView(withId(android.R.id.button1)).inRoot(isDialog()).perform(click())

        val emptyList = resumed<ProductActivity>()
        await { emptyList.findViewById<View>(R.id.empty).visibility == View.VISIBLE }
        main { emptyList.tap(R.id.history) }
        val history = resumed<HistoryActivity>()
        await { history.findViewById<RecyclerView>(R.id.items).adapter?.itemCount == 1 }
        openFirstRow(history)
        val original = resumed<HistoryDetailActivity>()
        await { original.text(R.id.name) == "Beras" }
        main {
            assertTrue(original.text(R.id.stock).startsWith("10"))
            assertTrue(original.text(R.id.subtitle).contains("BRG-0001"))
            original.tap(R.id.return_to_history)
        }

        val historyList = resumed<HistoryActivity>()
        main { historyList.tap(R.id.profile) }
        val profile = resumed<ProfileActivity>()
        await { profile.text(R.id.business) == "Usaha" }
        main { profile.tap(R.id.edit) }
        val profileEdit = resumed<ProfileEditActivity>()
        await { profileEdit.findViewById<View>(R.id.submit).isEnabled }
        main {
            profileEdit.fill(R.id.business, "Usaha baru")
            profileEdit.tap(R.id.submit)
        }
        resumed<ProfileActivity>()
        await { profile.text(R.id.business) == "Usaha baru" }
        main { profile.tap(R.id.logout) }
        onView(withId(android.R.id.button1)).inRoot(isDialog()).perform(click())
        assertNotNull(resumed<LoginActivity>())
    }

    private fun openFirstRow(activity: Activity) {
        val list = main { activity.findViewById<RecyclerView>(R.id.items) }
        await { list.findViewHolderForAdapterPosition(0) != null }
        main { assertTrue(list.findViewHolderForAdapterPosition(0)!!.itemView.performClick()) }
    }

    private inline fun <reified T : Activity> resumed(): T {
        var result: T? = null
        await {
            result = ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED)
                .filterIsInstance<T>().firstOrNull()
            result != null
        }
        return checkNotNull(result)
    }

    private fun await(predicate: () -> Boolean) {
        val deadline = SystemClock.uptimeMillis() + 60_000
        while (!main(predicate)) {
            check(SystemClock.uptimeMillis() < deadline) { "Layar belum mencapai keadaan yang diharapkan." }
            SystemClock.sleep(50)
        }
    }

    private fun Activity.tap(id: Int) {
        assertTrue(findViewById<View>(id).performClick())
    }
    private fun Activity.fill(id: Int, text: String) = findViewById<EditText>(id).setText(text)
    private fun Activity.text(id: Int) = findViewById<TextView>(id).text.toString()

    private fun <T> main(action: () -> T): T {
        val result = FutureTask(action)
        test.runOnMainSync(result)
        return result.get()
    }
}
