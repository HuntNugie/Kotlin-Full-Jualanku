package com.example.jualanku

import android.content.SharedPreferences
import com.example.jualanku.model.AppState
import com.example.jualanku.model.BusinessProfile
import com.example.jualanku.model.Counters
import com.example.jualanku.model.InventoryException
import com.example.jualanku.model.MovementType
import com.example.jualanku.model.ProductInput
import com.example.jualanku.model.User
import com.example.jualanku.storage.AppStateJson
import com.example.jualanku.storage.LocalStorageManager
import com.example.jualanku.utils.PasswordHelper
import java.lang.reflect.Proxy
import java.util.concurrent.Executors
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalStorageManagerTest {
    @Test
    fun cachedLoginVerifiesPasswordAndReadsUpdatedSnapshots() = runBlocking {
        val password = "password used by the test"
        val salt = ByteArray(16)
        val state = accounts()
        state.users[0] = state.users[0].copy(passwordHash = PasswordHelper.hash(password, salt).toHexString())
        val file = SnapshotFile(AppStateJson.encode(state))
        val repository = LocalStorageManager(file.preferences)
        val stages = mutableListOf<String>()
        assertEquals(1L, repository.login("PEMILIK1@example.com", password) { stage, _ -> stages.add(stage) })
        assertEquals(listOf("lookup", "verify"), stages)
        assertTrue(runCatching { repository.login("pemilik1@example.com", "wrong") }.exceptionOrNull() is InventoryException)

        stages.clear()
        assertTrue(runCatching {
            repository.login("unknown@example.com", password) { stage, _ -> stages.add(stage) }
        }.exceptionOrNull() is InventoryException)
        assertEquals(listOf("lookup"), stages)

        state.businessProfiles[0] = state.businessProfiles[0].copy(businessName = "Nama baru")
        file.json = AppStateJson.encode(state)
        assertEquals("Nama baru", repository.profile(1)?.business)
    }

    @Test
    fun stockHistoryAndCountersSurviveReopeningAndDeleting() {
        val file = SnapshotFile(AppStateJson.encode(accounts()))
        val repository = LocalStorageManager(file.preferences)
        repository.saveCategory(1, null, "Bahan", "")
        val category = repository.categories(1).single().id
        val input = ProductInput("Beras", category, 10_000, 12_000, "kg", "")
        assertThrows(InventoryException::class.java) { repository.saveProduct(2, null, input) }
        val product = repository.saveProduct(1, null, input, 10_000)
        repository.moveStock(1, product, MovementType.IN, 12_000, "", "", 1)
        repository.moveStock(1, product, MovementType.IN, 5_000, "", "", 2)
        repeat(2) { repository.moveStock(1, product, MovementType.OUT, 7_000, "Terjual", "", 3, "same") }
        assertThrows(InventoryException::class.java) {
            repository.moveStock(1, product, MovementType.OUT, 20_001, "Terjual", "", 4)
        }
        val reopened = LocalStorageManager(file.preferences)
        assertEquals(20_000L, reopened.product(1, product)?.stock)
        assertEquals(20_000L, reopened.products(1).single().stock)
        assertEquals(200_000L, reopened.dashboard(1)?.value?.longValueExact())
        assertEquals(4, reopened.movements(1).size)
        assertTrue(reopened.movements(2).isEmpty())
        assertNull(reopened.product(2, product))

        val temporary = reopened.saveProduct(1, null, input)
        assertFalse(reopened.deleteProduct(1, temporary))
        assertTrue(reopened.deleteProduct(1, product))
        assertEquals("BRG-0003", reopened.nextProductCode(1))
        assertEquals("BRG-0001", reopened.nextProductCode(2))
        assertEquals(0, reopened.dashboard(1)?.productCount)
        assertEquals(4, reopened.movements(1).size)
    }

    @Test
    fun malformedSnapshotIsNeverReplacedOrImportedOver() {
        val invalid = listOf(
            "{broken", "{}", "{\"schemaVersion\":1}", AppStateJson.encode(accounts()).replace("\"schemaVersion\":1", "\"schemaVersion\":2"),
        )
        for (json in invalid) {
            val file = SnapshotFile(json)
            val repository = LocalStorageManager(file.preferences) { error("Digunakan hanya ketika snapshot belum ada") }
            assertThrows(InventoryException::class.java) { repository.saveCategory(1, null, "Produk", "") }
            assertEquals(json, file.json)
            assertEquals(0, file.commits)
        }
    }

    @Test
    fun failedCommitRestoresPreviousSnapshotBeforeNextOperation() {
        val file = SnapshotFile(AppStateJson.encode(accounts()))
        val repository = LocalStorageManager(file.preferences)
        repository.saveCategory(1, null, "Kategori", "")
        val category = repository.categories(1).single().id
        val product = repository.saveProduct(1, null, ProductInput("Beras", category, 100, 120, "kg", ""), 10_000)
        val prior = file.json
        file.failNext = true
        assertThrows(InventoryException::class.java) {
            repository.moveStock(1, product, MovementType.IN, 5_000, "", "", 1)
        }
        assertEquals(prior, file.json)
        assertEquals(10_000L, repository.product(1, product)?.stock)
        assertEquals(1, repository.movements(1).size)
        repository.moveStock(1, product, MovementType.IN, 5_000, "", "", 1)
        assertEquals(15_000L, repository.product(1, product)?.stock)
        assertEquals(2, repository.movements(1).size)
    }

    @Test
    fun successfulImportIsVerifiedAndCommittedOnlyOnce() {
        val file = SnapshotFile(null)
        val source = SnapshotFile(AppStateJson.encode(accounts()))
        val legacy = LocalStorageManager(source.preferences)
        legacy.saveCategory(1, null, "Bahan", "")
        val category = legacy.categories(1).single().id
        val product = legacy.saveProduct(1, null, ProductInput("Beras", category, 10_000, 12_000, "kg", ""), 12_500)
        legacy.deleteProduct(1, product)
        val state = AppStateJson.decode(checkNotNull(source.json))
        state.counters.productCodeByUser[1] = 31
        state.businessProfiles[0] = state.businessProfiles[0].copy(profilePhotoPath = "foto-lama.jpg")
        var imports = 0
        val repository = LocalStorageManager(file.preferences) { imports++; state }
        assertEquals("Usaha 1", repository.profile(1)?.business)
        assertEquals("foto-lama.jpg", repository.profile(1)?.photoFile)
        assertEquals("Usaha 2", repository.profile(2)?.business)
        assertEquals("BRG-0032", repository.nextProductCode(1))
        assertEquals(12_500L, repository.movements(1).single().after)
        assertEquals(state, AppStateJson.decode(checkNotNull(file.json)))
        assertEquals(1, imports)
        assertEquals(1, file.commits)
    }

    @Test
    fun concurrentStockWritesDoNotOverwriteEachOther() {
        val file = SnapshotFile(AppStateJson.encode(accounts()))
        val repository = LocalStorageManager(file.preferences)
        repository.saveCategory(1, null, "Kategori", "")
        val category = repository.categories(1).single().id
        val product = repository.saveProduct(1, null, ProductInput("Beras", category, 100, 120, "kg", ""))
        val pool = Executors.newFixedThreadPool(4)
        try {
            val writes = (1L..12).map { n ->
                pool.submit { repository.moveStock(1, product, MovementType.IN, 500, "", "", n) }
            }
            writes.forEach { it.get() }
        } finally {
            pool.shutdownNow()
        }
        assertEquals(6_000L, repository.product(1, product)?.stock)
        assertEquals(12, repository.movements(1).size)
    }

    private fun accounts(): AppState = AppState(
        users = (1L..2).map {
            User(it, "Pemilik $it", "pemilik$it@example.com", "0".repeat(64), "0".repeat(32), 1, 1)
        }.toMutableList(),
        businessProfiles = (1L..2).map { BusinessProfile(it, it, "Usaha $it", "", null, 1, 1) }.toMutableList(),
        counters = Counters(userId = 2, profileId = 2),
    )

    // Mimics a disk failure after SharedPreferences has already changed its in-memory map.
    private class SnapshotFile(var json: String?) {
        var failNext = false
        var commits = 0
            private set

        val preferences = proxy(SharedPreferences::class.java) { method, _ ->
            when (method) {
                "getString" -> json
                "edit" -> editor()
                else -> error("Unexpected preference call: $method")
            }
        }

        private fun editor(): SharedPreferences.Editor {
            var next = json
            lateinit var editor: SharedPreferences.Editor
            editor = proxy(SharedPreferences.Editor::class.java) { method, parameters ->
                when (method) {
                    "putString" -> {
                        next = parameters[1] as String
                        editor
                    }
                    "remove" -> {
                        next = null
                        editor
                    }
                    "commit" -> {
                        json = next
                        commits++
                        (!failNext).also { failNext = false }
                    }
                    else -> error("Unexpected editor call: $method")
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
