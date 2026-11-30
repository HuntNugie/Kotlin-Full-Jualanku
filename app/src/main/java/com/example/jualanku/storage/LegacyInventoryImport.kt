package com.example.jualanku.storage

import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import com.example.jualanku.model.AppState
import com.example.jualanku.model.BusinessProfile
import com.example.jualanku.model.CategoryRecord
import com.example.jualanku.model.Counters
import com.example.jualanku.model.InventoryException
import com.example.jualanku.model.MovementType
import com.example.jualanku.model.ProductRecord
import com.example.jualanku.model.StockMovement
import com.example.jualanku.model.User
import java.io.File

/** Upgrade-only reader. The existing database is opened read-only and left on disk. */
internal object LegacyInventoryImport {
    fun read(file: File): AppState? {
        if (!file.exists()) return null
        try {
            return SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY).use { db ->
                if (db.version !in 1..2) throw InventoryException("Versi data lama tidak didukung untuk migrasi.")
                importState(db)
            }
        } catch (error: InventoryException) {
            throw error
        } catch (error: RuntimeException) {
            throw InventoryException("Migrasi data lama gagal dibaca. Data lama tetap dipertahankan.", error)
        }
    }

    private fun importState(db: SQLiteDatabase): AppState {
        val users = db.rows("SELECT * FROM users ORDER BY id") {
            User(number("id"), text("name"), text("email"), bytes("password_hash").toHexString(),
                bytes("password_salt").toHexString(), number("created_at"), number("updated_at"))
        }
        val userById = users.associateBy { it.id }
        val profiles = db.rows("SELECT * FROM business_profiles ORDER BY id") {
            val userId = number("user_id")
            val owner = userById[userId] ?: throw InventoryException("Profil lama tidak memiliki akun.")
            BusinessProfile(number("id"), userId, text("business_name"), text("business_type"),
                optionalText("photo_file"), owner.createdAt, owner.updatedAt)
        }
        val categories = db.rows("SELECT * FROM categories ORDER BY id") {
            CategoryRecord(number("id"), number("user_id"), text("name"), text("description"),
                number("created_at"), number("updated_at"))
        }
        val products = db.rows("SELECT * FROM products ORDER BY id") {
            ProductRecord(number("id"), number("user_id"), number("category_id"), text("product_code"), text("name"),
                number("purchase_price"), number("selling_price"), number("stock"), text("unit"), text("description"),
                number("is_archived") != 0L, number("created_at"), number("updated_at"))
        }
        val productById = products.associateBy { it.id }
        val movements = db.rows("SELECT * FROM stock_movements ORDER BY id") {
            val productId = number("product_id")
            val product = productById[productId] ?: throw InventoryException("Riwayat lama tidak memiliki barang.")
            StockMovement(number("id"), product.userId, productId, text("product_name"), text("unit"),
                MovementType.valueOf(text("type")), number("quantity"), number("stock_before"), number("stock_after"),
                text("reason"), text("notes"), number("movement_at"), number("created_at"), optionalText("request_id"))
        }
        val counters = Counters(
            users.maxOfOrNull { it.id } ?: 0, profiles.maxOfOrNull { it.id } ?: 0,
            categories.maxOfOrNull { it.id } ?: 0, products.maxOfOrNull { it.id } ?: 0,
            movements.maxOfOrNull { it.id } ?: 0,
        )
        if (db.version == 2) {
            db.rows("SELECT user_id, last_number FROM product_code_sequences") {
                counters.productCodeByUser[number("user_id")] = number("last_number")
            }
        }
        products.forEach { product ->
            val number = productCodeNumber(product.productCode) ?: return@forEach
            counters.productCodeByUser.merge(product.userId, number, ::maxOf)
        }

        return AppState(
            users = users, businessProfiles = profiles, categories = categories, products = products,
            stockMovements = movements, counters = counters,
        )
    }

    private fun <T> SQLiteDatabase.rows(sql: String, row: Cursor.() -> T): MutableList<T> =
        rawQuery(sql, null).use { cursor ->
            MutableList(cursor.count) {
                check(cursor.moveToNext())
                cursor.row()
            }
        }

    private fun Cursor.number(column: String): Long = getLong(getColumnIndexOrThrow(column))
    private fun Cursor.text(column: String): String = getString(getColumnIndexOrThrow(column))
    private fun Cursor.bytes(column: String): ByteArray = getBlob(getColumnIndexOrThrow(column))
    private fun Cursor.optionalText(column: String): String? = getColumnIndex(column).takeIf { it >= 0 }?.let(::getString)
}
