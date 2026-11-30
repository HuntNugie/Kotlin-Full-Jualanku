package com.example.jualanku

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.jualanku.storage.LocalStorageManager
import com.example.jualanku.model.InventoryException
import com.example.jualanku.model.MovementType
import com.example.jualanku.model.ProductCodeChanged
import com.example.jualanku.model.ProductInput
import com.example.jualanku.model.ProductOrder
import com.example.jualanku.storage.SessionManager
import com.example.jualanku.utils.ProfilePhotos
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class InventoryFlowTest {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val fixture = "inventory-test-${UUID.randomUUID()}"
    private val dataPreferences by lazy { context.getSharedPreferences("$fixture-data", Context.MODE_PRIVATE) }
    private val sessionContext = object : ContextWrapper(context) {
        override fun getSharedPreferences(name: String, mode: Int): SharedPreferences =
            context.getSharedPreferences(fixture, mode)
    }
    private lateinit var db: LocalStorageManager

    @Before
    fun openDatabase() {
        db = LocalStorageManager(dataPreferences)
    }

    @After
    fun closeDatabase() {
        context.deleteSharedPreferences("$fixture-data")
        context.deleteSharedPreferences(fixture)
    }

    @Test
    fun localAccountsAreIsolatedAndStockHistorySurvivesArchive() = runBlocking {
        val suffix = UUID.randomUUID().toString()
        val firstEmail = "first-$suffix@example.com"
        val secondEmail = "second-$suffix@example.com"
        val password = "inventaris123"
        assertAuthFails {
            db.register("Nugie", "Usaha", "email-salah", password, password)
        }
        assertAuthFails {
            db.register("Nugie", "Usaha", firstEmail, "pendek", "pendek")
        }
        assertAuthFails {
            db.register("Nugie", "Usaha", firstEmail, password, "inventaris456")
        }
        val first = db.register("Nugie", "Toko Sejahtera", "  ${firstEmail.uppercase()}  ", password, password)
        val second = db.register("Akun kedua", "Toko kedua", secondEmail, password, password)
        assertAuthFails {
            db.register("Nama lain", "Usaha", firstEmail, password, password)
        }
        assertEquals(first, db.login(firstEmail, password))
        assertAuthFails { db.login(firstEmail, "sandi-salah") }
        assertAuthFails { db.login("unknown-$suffix@example.com", password) }

        val session = SessionManager(sessionContext)
        try {
            session.login(first)
            assertTrue(SessionManager(sessionContext).isLoggedIn())
            assertEquals(first, SessionManager(sessionContext).getUserId())

            db.saveCategory(first, null, "Sembako", "Makanan pokok")
            db.saveCategory(second, null, "Sembako", "")
            val category = db.categories(first).single().id
            val otherCategory = db.categories(second).single().id
            assertThrows(InventoryException::class.java) { db.saveCategory(second, category, "Pindah", "") }

            val input = ProductInput("Beras", category, 10_000, 12_000, "kg", "Beras premium")
            assertThrows(InventoryException::class.java) { db.saveProduct(second, null, input) }
            val product = db.saveProduct(first, null, input, 10_000)
            assertEquals("BRG-0001", db.product(first, product)?.code)
            assertEquals("BRG-0002", assertThrows(ProductCodeChanged::class.java) {
                db.saveProduct(first, null, input, expectedCode = "BRG-0001")
            }.code)
            val temporary = db.saveProduct(first, null, input.copy(name = "Sementara"))
            assertEquals("BRG-0002", db.product(first, temporary)?.code)
            assertThrows(InventoryException::class.java) { db.deleteProduct(second, temporary) }
            assertFalse(db.deleteProduct(first, temporary))
            assertNull(db.product(first, temporary))
            assertEquals("BRG-0003", db.nextProductCode(first))
            assertThrows(InventoryException::class.java) { db.saveProduct(first, null, input.copy(unit = "12")) }
            assertThrows(InventoryException::class.java) { db.deleteCategory(first, category) }
            assertNull(db.product(second, product))
            val otherProduct = db.saveProduct(second, null, input.copy(categoryId = otherCategory))
            assertEquals(otherProduct, db.products(second, "brg-0001", otherCategory, ProductOrder.STOCK).single().id)
            assertEquals(product, db.products(first, "bErAs", category, ProductOrder.PRICE).single().id)

            val now = System.currentTimeMillis()
            db.moveStock(first, product, MovementType.IN, 12_000, "", "", now + 1)
            assertEquals(22_000L, db.products(first).single().stock)
            db.moveStock(first, product, MovementType.IN, 5_000, "", "", now + 2)
            assertEquals(27_000L, db.product(first, product)?.stock)
            val requestId = UUID.randomUUID().toString()
            repeat(2) {
                db.moveStock(first, product, MovementType.OUT, 7_000, "Terjual", "Pesanan", now + 3, requestId)
            }
            assertEquals(20_000L, db.product(first, product)?.stock)
            val outgoing = db.movements(first, MovementType.OUT, now, now + 4).single()
            assertEquals(27_000L, outgoing.before)
            assertEquals(20_000L, outgoing.after)
            assertEquals(200_000L, db.dashboard(first)?.value?.longValueExact())
            assertNull(db.movement(second, outgoing.id))
            assertThrows(InventoryException::class.java) {
                db.moveStock(second, product, MovementType.OUT, 1_000, "Terjual", "", now)
            }
            for (invalid in listOf(0L, -1L, 20_001L)) {
                assertThrows(InventoryException::class.java) {
                    db.moveStock(first, product, MovementType.OUT, invalid, "Terjual", "", now)
                }
            }

            assertEquals(20_000L, db.product(first, product)?.stock)
            assertEquals(4, db.movements(first).size)
            assertThrows(InventoryException::class.java) { db.saveProduct(first, product, input.copy(unit = "pcs")) }
            db.saveProduct(first, product, input.copy(name = "Beras Premium"))
            assertEquals("Beras", db.movement(first, outgoing.id)?.name)

            db = LocalStorageManager(dataPreferences)
            assertEquals(20_000L, db.products(first).single().stock)
            assertEquals(20_000L, db.product(first, product)?.stock)
            assertEquals(200_000L, db.dashboard(first)?.value?.longValueExact())
            assertEquals("BRG-0001", db.product(first, product)?.code)
            assertTrue(db.deleteProduct(first, product))
            assertEquals("BRG-0003", db.nextProductCode(first))
            assertTrue(db.products(first).isEmpty())
            assertEquals(0, db.dashboard(first)?.productCount)
            assertEquals(4, db.movements(first).size)
            assertThrows(InventoryException::class.java) {
                db.moveStock(first, product, MovementType.IN, 1_000, "", "", now)
            }

            assertThrows(InventoryException::class.java) {
                db.saveProfile(first, "Nugie", "Toko Baru", "Sembako", secondEmail)
            }
            db.saveProfile(first, "Nugie", "Toko Baru", "Sembako", firstEmail)
            assertEquals("Toko Baru", db.dashboard(first)?.profile?.business)
            assertEquals("Toko kedua", db.profile(second)?.business)
            db = LocalStorageManager(dataPreferences)
            assertEquals("BRG-0003", db.nextProductCode(first))
            assertEquals(20_000L, db.movement(first, outgoing.id)?.after)
            val replacement = db.saveProduct(first, null, input.copy(name = "Barang baru"))
            assertEquals("BRG-0003", db.product(first, replacement)?.code)
        } finally {
            session.logout()
        }
        assertFalse(SessionManager(sessionContext).isLoggedIn())
        assertEquals(4, db.movements(first).size)
    }
    @Test
    fun profilePhotoPersistsAndCanBeReplacedOrRemoved() = runBlocking {
        val photos = ProfilePhotos(context)
        val image = Uri.parse("android.resource://${context.packageName}/${R.drawable.primary_logo}")
        val email = "photo-$fixture@example.com"
        val password = "inventaris123"
        var firstFile: String? = null
        var secondFile: String? = null
        try {
            val registration = LocalStorageManager.validateRegistration("Pemilik", "Usaha", email, password, password)
            val user = db.register(registration) { save ->
                photos.saveSelection(image) { file ->
                    firstFile = file
                    save(file)
                }
            }
            db = LocalStorageManager(dataPreferences)
            assertEquals(firstFile, db.profile(user)?.photoFile)
            assertTrue(photos.load(firstFile) != null)
            photos.saveSelection(image) { file ->
                secondFile = file
                photos.delete(db.saveProfile(user, "Pemilik", "Usaha", "", email, true, file))
            }
            assertEquals(secondFile, db.profile(user)?.photoFile)
            assertNull(photos.load(firstFile))
            assertTrue(photos.load(secondFile) != null)
            photos.delete(db.saveProfile(user, "Pemilik", "Usaha", "", email, true, null))
            assertNull(db.profile(user)?.photoFile)
            assertNull(photos.load(secondFile))
        } finally {
            photos.delete(firstFile)
            photos.delete(secondFile)
        }
    }
    private suspend fun assertAuthFails(action: suspend () -> Unit) {
        assertTrue(runCatching { action() }.exceptionOrNull() is InventoryException)
    }
}
