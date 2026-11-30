package com.example.jualanku

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.jualanku.model.InventoryException
import com.example.jualanku.storage.LocalStorageManager
import com.example.jualanku.storage.SessionManager
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class InventoryFlowTest {
    @Test
    fun androidPreferencesPreserveSessionAccountsAndInventory() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val fixture = "inventory-test-${UUID.randomUUID()}"
        val preferences = context.getSharedPreferences("$fixture-data", Context.MODE_PRIVATE)
        val sessionContext = object : ContextWrapper(context) {
            override fun getApplicationContext(): Context = this

            override fun getSharedPreferences(name: String, mode: Int): SharedPreferences =
                context.getSharedPreferences("$fixture-session", mode)
        }
        try {
            val storage = LocalStorageManager(preferences)
            val session = SessionManager(sessionContext)
            val password = "inventaris123"
            val input = LocalStorageManager.validateRegistration("Pemilik", "Usaha", "user@example.com", password, password)
            val user = storage.register(input)
            assertTrue(runCatching { storage.register(input) }.exceptionOrNull() is InventoryException)
            assertNull(session.activeUserId())
            session.login(storage.login(input.email, password))
            assertEquals(user, SessionManager(sessionContext).activeUserId())
            val id = storage.saveProduct(user, null, "Beras", "Sembako", 10_000, 12_000, 12_500, "kg", "")
            storage.saveProfile(user, "Nama baru", "Toko baru", "Sembako", "updated@example.com")
            session.logout()
            assertNull(SessionManager(sessionContext).activeUserId())

            val restarted = LocalStorageManager(preferences)
            assertEquals(user, restarted.login("updated@example.com", password))
            assertEquals("Toko baru", restarted.dashboard(user)?.user?.businessName)
            assertEquals(12_500L, restarted.product(user, id)?.stock)
            assertEquals("Sembako", restarted.histories(user).single().category)
            assertTrue(restarted.products(user + 1).isEmpty())
        } finally {
            context.deleteSharedPreferences("$fixture-data")
            context.deleteSharedPreferences("$fixture-session")
        }
    }
}
