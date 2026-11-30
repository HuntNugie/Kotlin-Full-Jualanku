package com.example.jualanku

import android.content.SharedPreferences
import com.example.jualanku.model.AppState
import com.example.jualanku.model.Counters
import com.example.jualanku.model.InventoryException
import com.example.jualanku.model.ProductCodeChanged
import com.example.jualanku.model.User
import com.example.jualanku.storage.AppStateJson
import com.example.jualanku.storage.LegacyCategory
import com.example.jualanku.storage.LegacyCounters
import com.example.jualanku.storage.LegacyMovement
import com.example.jualanku.storage.LegacyMovementType
import com.example.jualanku.storage.LegacyProduct
import com.example.jualanku.storage.LegacyProfile
import com.example.jualanku.storage.LegacyState
import com.example.jualanku.storage.LegacyUser
import com.example.jualanku.storage.LocalStorageManager
import com.example.jualanku.storage.RegistrationInput
import java.lang.reflect.Proxy
import java.util.concurrent.Executors
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalStorageManagerTest {
    @Test
    fun accountPersistsAndAuthenticationRejectsIncorrectOrDuplicateCredentials() = runBlocking {
        val file = SnapshotFile(null)
        val storage = LocalStorageManager(file.preferences)
        val registration = RegistrationInput("Pemilik", "Toko", "pemilik@example.com", "test passphrase")
        val user = storage.register(registration)
        val reopened = LocalStorageManager(file.preferences)
        assertEquals(user, reopened.login(registration.email, registration.password))
        assertTrue(runCatching { reopened.login(registration.email, "salah") }.exceptionOrNull() is InventoryException)
        assertTrue(runCatching { reopened.login("lain@example.com", registration.password) }.exceptionOrNull() is InventoryException)
        assertTrue(runCatching { reopened.register(registration) }.exceptionOrNull() is InventoryException)
        assertEquals("Toko", reopened.profile(user)?.businessName)
        assertTrue(!file.json.orEmpty().contains(registration.password))
    }

    @Test
    fun productEditsAndDeletionPreserveOriginalHistoryAndMonotonicCodes() {
        val file = SnapshotFile(AppStateJson.encode(accounts()))
        val storage = LocalStorageManager(file.preferences)
        val id = add(storage, stock = 12_500)
        val original = storage.histories(1).single()
        assertEquals("BRG-0001", original.productCode)
        assertEquals("Beras", original.productName)
        assertEquals("Sembako", original.category)
        assertEquals(10_000L, original.purchasePrice)
        assertEquals(12_000L, original.sellingPrice)
        assertEquals(12_500L, original.stock)
        assertEquals("kg", original.unit)
        assertEquals("Deskripsi awal", original.description)

        storage.saveProduct(1, id, "Beras Premium", "Makanan", 20_000, 25_000, 20_000, "pcs", "")
        val reopened = LocalStorageManager(file.preferences)
        assertEquals("BRG-0001", reopened.product(1, id)?.code)
        assertEquals("Makanan", reopened.products(1).single().category)
        assertEquals(20_000L, reopened.product(1, id)?.stock)
        assertEquals(400_000L, reopened.dashboard(1)?.value?.longValueExact())
        assertEquals(1, reopened.dashboard(1)?.productCount)
        assertEquals(original, reopened.history(1, original.id))
        assertEquals(listOf(original), reopened.histories(1))
        assertNull(reopened.product(2, id))
        assertNull(reopened.history(2, original.id))
        assertThrows(InventoryException::class.java) { reopened.deleteProduct(2, id) }
        reopened.deleteProduct(1, id)
        assertTrue(reopened.products(1).isEmpty())
        assertEquals(0, reopened.dashboard(1)?.productCount)
        assertEquals(0L, reopened.dashboard(1)?.value?.longValueExact())
        assertEquals(original, reopened.history(1, original.id))
        assertEquals("BRG-0002", reopened.nextProductCode(1))
        assertEquals("BRG-0001", reopened.nextProductCode(2))
        assertThrows(ProductCodeChanged::class.java) { add(reopened, expectedCode = "BRG-0001") }
        val second = add(reopened, expectedCode = "BRG-0002")
        add(reopened)
        assertTrue(second > id)
        assertEquals(listOf("BRG-0003", "BRG-0002"), reopened.dashboard(1)?.recent?.map { it.productCode })
    }

    @Test
    fun validationAndFailedCommitKeepProductHistoryAndCounterInOneSnapshot() {
        val file = SnapshotFile(AppStateJson.encode(accounts()))
        val storage = LocalStorageManager(file.preferences)
        assertThrows(InventoryException::class.java) { add(storage, stock = -1) }
        assertThrows(InventoryException::class.java) { add(storage, purchase = -1) }
        assertThrows(InventoryException::class.java) { add(storage, category = " ") }
        assertThrows(InventoryException::class.java) { add(storage, unit = "12") }
        val before = file.json
        file.failNext = true
        assertThrows(InventoryException::class.java) { add(storage) }
        assertEquals(before, file.json)
        assertTrue(storage.products(1).isEmpty())
        assertTrue(storage.histories(1).isEmpty())
        assertEquals("BRG-0001", storage.nextProductCode(1))
        add(storage)
        assertEquals(1, storage.histories(1).size)
    }

    @Test
    fun migratesOnlyAfterVerifyingTheOldSnapshotBackup() {
        val old = legacy()
        val original = AppStateJson.encodeLegacy(old)
        val file = SnapshotFile(original)
        val backups = mutableListOf<String>()
        val storage = LocalStorageManager(file.preferences, backupLegacy = { source ->
            assertEquals(original, file.json)
            backups.add(source)
        })
        assertEquals("Usaha lama", storage.profile(1)?.businessName)
        assertEquals("Sembako", storage.products(1).single().category)
        assertEquals(12_500L, storage.products(1).single().stock)
        assertEquals("BRG0004", storage.products(1).single().code)
        assertEquals("BRG-0032", storage.nextProductCode(1))
        assertTrue(storage.histories(1).isEmpty())
        assertEquals(listOf(original), backups)
        assertEquals(old.users[0].passwordHash, storage.profile(1)?.passwordHash)
        assertEquals(old.users[0].passwordSalt, storage.profile(1)?.passwordSalt)
        assertEquals(2, AppStateJson.version(checkNotNull(file.json)))
        assertEquals(storage.products(1), LocalStorageManager(file.preferences).products(1))

        val brokenBackup = SnapshotFile(original)
        val blocked = LocalStorageManager(brokenBackup.preferences, backupLegacy = { throw InventoryException("Gagal") })
        assertThrows(InventoryException::class.java) { blocked.initialize() }
        assertEquals(original, brokenBackup.json)
        assertEquals(0, brokenBackup.commits)
    }

    @Test
    fun corruptedSnapshotIsNeverReplaced() {
        for (invalid in listOf("{broken", "{}", AppStateJson.encode(accounts()).replace("\"schemaVersion\":2", "\"schemaVersion\":3"))) {
            val file = SnapshotFile(invalid)
            val storage = LocalStorageManager(file.preferences)
            assertThrows(InventoryException::class.java) { add(storage) }
            assertEquals(invalid, file.json)
            assertEquals(0, file.commits)
        }
    }

    @Test
    fun concurrentCreationCommitsUniqueProductsAndExactlyOneHistoryPerProduct() {
        val file = SnapshotFile(AppStateJson.encode(accounts()))
        val pool = Executors.newFixedThreadPool(4)
        try {
            val writes = (1..12).map { pool.submit { add(LocalStorageManager(file.preferences)) } }
            writes.forEach { it.get() }
        } finally {
            pool.shutdownNow()
        }
        val storage = LocalStorageManager(file.preferences)
        assertEquals(12, storage.products(1).map { it.code }.toSet().size)
        assertEquals(12, storage.histories(1).size)
        assertEquals("BRG-0013", storage.nextProductCode(1))
    }

    private fun add(storage: LocalStorageManager, stock: Long = 0, purchase: Long = 10_000,
        category: String = "Sembako", unit: String = "kg", expectedCode: String? = null,
    ) = storage.saveProduct(1, null, "Beras", category, purchase, 12_000, stock, unit, "Deskripsi awal", expectedCode)

    private fun accounts() = AppState(
        users = (1L..2).map { User(it, "Pemilik $it", "Usaha $it", "", "pemilik$it@example.com",
            "0".repeat(64), "0".repeat(32), 1) }.toMutableList(),
        counters = Counters(userId = 2),
    )

    private fun legacy() = LegacyState(
        users = mutableListOf(LegacyUser(1, "Pemilik", "pemilik@example.com", "a".repeat(64), "b".repeat(32), 1, 2)),
        businessProfiles = mutableListOf(LegacyProfile(1, 1, "Usaha lama", "Toko", "foto.jpg", 1, 2)),
        categories = mutableListOf(LegacyCategory(1, 1, "Sembako", "", 1, 2)),
        products = mutableListOf(
            LegacyProduct(1, 1, 1, "BRG0004", "Beras", 11_000, 12_000, 12_500, "kg", "Saat ini", false, 1, 2),
            LegacyProduct(2, 1, 1, "BRG-0020", "Lama", 1, 2, 0, "pcs", "", true, 1, 2),
        ),
        stockMovements = mutableListOf(LegacyMovement(1, 1, 1, "Beras lama", "kg",
            LegacyMovementType.IN, 1_000, 0, 1_000, "", "", 1, 1, null)),
        counters = LegacyCounters(1, 1, 1, 2, 1, mutableMapOf(1L to 31L)),
    )

    private class SnapshotFile(var json: String?) {
        var failNext = false
        var commits = 0
            private set

        val preferences = proxy(SharedPreferences::class.java) { method, _ ->
            when (method) {
                "getString" -> json
                "edit" -> editor()
                else -> error("Panggilan preferensi tak terduga: $method")
            }
        }

        private fun editor(): SharedPreferences.Editor {
            var next = json
            lateinit var editor: SharedPreferences.Editor
            editor = proxy(SharedPreferences.Editor::class.java) { method, parameters ->
                when (method) {
                    "putString" -> { next = parameters[1] as String; editor }
                    "remove" -> { next = null; editor }
                    "commit" -> {
                        json = next
                        commits++
                        (!failNext).also { failNext = false }
                    }
                    else -> error("Panggilan editor tak terduga: $method")
                }
            }
            return editor
        }

        private fun <T : Any> proxy(type: Class<T>, invoke: (String, Array<out Any?>) -> Any?): T =
            checkNotNull(type.cast(Proxy.newProxyInstance(type.classLoader, arrayOf(type)) { _, method, args ->
                invoke(method.name, args ?: emptyArray())
            }))
    }
}
