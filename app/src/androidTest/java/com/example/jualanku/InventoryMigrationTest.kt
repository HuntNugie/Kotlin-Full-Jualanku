package com.example.jualanku

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.jualanku.storage.LocalStorageManager
import com.example.jualanku.storage.LegacyInventoryImport
import java.util.UUID
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class InventoryMigrationTest {
    @Test
    fun upgradeKeepsInventoryAndReservesNumbersFromArchivedProducts() = verifyUpgrade(1)

    @Test
    fun upgradeKeepsPhotoAndReservedNumbersFromVersionTwo() = verifyUpgrade(2)

    private fun verifyUpgrade(version: Int) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "migration-${UUID.randomUUID()}.db"
        try {
            context.openOrCreateDatabase(name, Context.MODE_PRIVATE, null).use { legacy ->
                legacy.execSQL("CREATE TABLE users (id INTEGER PRIMARY KEY, name TEXT, email TEXT, password_hash BLOB, password_salt BLOB, created_at INTEGER, updated_at INTEGER)")
                legacy.execSQL("CREATE TABLE business_profiles (id INTEGER PRIMARY KEY, user_id INTEGER, business_name TEXT, business_type TEXT)")
                legacy.execSQL("CREATE TABLE categories (id INTEGER PRIMARY KEY, user_id INTEGER, name TEXT, description TEXT, created_at INTEGER, updated_at INTEGER)")
                legacy.execSQL("""
                    CREATE TABLE products (
                        id INTEGER PRIMARY KEY, user_id INTEGER, category_id INTEGER, name TEXT,
                        product_code TEXT, code_key TEXT, purchase_price INTEGER, selling_price INTEGER,
                        stock INTEGER, unit TEXT, description TEXT, is_archived INTEGER DEFAULT 0,
                        created_at INTEGER, updated_at INTEGER, UNIQUE(user_id, code_key))
                """.trimIndent())
                legacy.execSQL("""
                    CREATE TABLE stock_movements (
                        id INTEGER PRIMARY KEY, product_id INTEGER REFERENCES products(id), product_name TEXT,
                        unit TEXT, type TEXT, quantity INTEGER, stock_before INTEGER, stock_after INTEGER,
                        reason TEXT, notes TEXT, movement_at INTEGER, created_at INTEGER)
                """.trimIndent())
                legacy.execSQL("INSERT INTO users VALUES (1, 'Pemilik', 'pemilik@example.com', zeroblob(32), zeroblob(16), 1, 2), (2, 'Pemilik lain', 'lain@example.com', zeroblob(32), zeroblob(16), 1, 2)")
                legacy.execSQL("INSERT INTO business_profiles VALUES (1, 1, 'Toko lama', 'Sembako'), (2, 2, 'Toko lain', '')")
                legacy.execSQL("INSERT INTO categories VALUES (1, 1, 'Bahan pokok', '', 1, 1), (2, 2, 'Bahan pokok', '', 1, 1)")
                legacy.execSQL("""
                    INSERT INTO products VALUES
                    (1, 1, 1, 'Beras', 'BRG0004', 'brg0004', 10000, 12000, 12500, 'kg', '', 0, 1, 1),
                    (2, 1, 1, 'Beras lama', 'BRG-0020', 'brg-0020', 9000, 11000, 1000, 'kg', '', 1, 1, 1),
                    (3, 2, 2, 'Kopi', 'BRG-0007', 'brg-0007', 10000, 12000, 1000, 'pcs', '', 0, 1, 1)
                """.trimIndent())
                legacy.execSQL("INSERT INTO stock_movements VALUES (1, 2, 'Beras lama', 'kg', 'IN', 1000, 0, 1000, 'Stok awal', '', 1, 1)")
                if (version == 2) {
                    legacy.execSQL("ALTER TABLE business_profiles ADD COLUMN photo_file TEXT")
                    legacy.execSQL("UPDATE business_profiles SET photo_file = 'old-photo.jpg' WHERE user_id = 1")
                    legacy.execSQL("ALTER TABLE stock_movements ADD COLUMN request_id TEXT")
                    legacy.execSQL("UPDATE stock_movements SET request_id = 'previous-request'")
                    legacy.execSQL("CREATE TABLE product_code_sequences (user_id INTEGER PRIMARY KEY, last_number INTEGER)")
                    legacy.execSQL("INSERT INTO product_code_sequences VALUES (1, 27)")
                }
                legacy.version = version
            }

            val preferences = context.getSharedPreferences(name, Context.MODE_PRIVATE)
            val legacyFile = context.getDatabasePath(name)
            var backup = ""
            val updated = LocalStorageManager(preferences,
                importLegacy = { LegacyInventoryImport.read(legacyFile) },
                backupLegacy = { backup = it },
            )
            run {
                assertEquals("Toko lama", updated.profile(1)?.businessName)
                assertTrue(backup.contains("Beras lama"))
                if (version == 2) assertTrue(backup.contains("old-photo.jpg"))
                assertEquals("BRG0004", updated.product(1, 1)?.code)
                assertEquals(12_500L, updated.product(1, 1)?.stock)
                assertTrue(updated.histories(1).isEmpty())
                val next = if (version == 1) "BRG-0021" else "BRG-0028"
                assertEquals(next, updated.nextProductCode(1))
                assertEquals("BRG-0008", updated.nextProductCode(2))
                val id = updated.saveProduct(1, null, "Tepung", "Sembako", 10_000, 12_000, 0, "kg", "")
                assertEquals(next, updated.product(1, id)?.code)
                assertEquals(if (version == 1) "BRG-0022" else "BRG-0029",
                    LocalStorageManager(preferences).nextProductCode(1))
                assertEquals(version, android.database.sqlite.SQLiteDatabase.openDatabase(
                    legacyFile.path, null, android.database.sqlite.SQLiteDatabase.OPEN_READONLY,
                ).use { it.version })
            }
        } finally {
            context.deleteDatabase(name)
            context.deleteSharedPreferences(name)
        }
    }
}
