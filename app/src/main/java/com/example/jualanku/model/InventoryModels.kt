package com.example.jualanku.model

import java.math.BigDecimal

data class Profile(val id: Long, val owner: String, val business: String, val type: String, val email: String, val photoFile: String?)
data class Category(val id: Long, val name: String, val description: String, val productCount: Int)
data class ProductInput(
    val name: String, val categoryId: Long,
    val purchasePrice: Long, val sellingPrice: Long, val unit: String, val description: String,
)
data class Product(val id: Long, val fields: ProductInput, val category: String, val stock: Long, val code: String)
enum class MovementType(val label: String, val sign: String) {
    IN("Barang masuk", "+"), OUT("Barang keluar", "−"),
}
data class Movement(
    val id: Long, val name: String, val unit: String, val type: MovementType,
    val quantity: Long, val before: Long, val after: Long,
    val reason: String, val notes: String, val date: Long,
)
data class Dashboard(
    val profile: Profile, val productCount: Int, val categoryCount: Int,
    val value: BigDecimal, val recent: List<Movement>,
)
enum class ProductOrder(val label: String) { NAME("Nama"), PRICE("Harga"), STOCK("Stok") }
open class InventoryException(message: String, cause: Throwable? = null) : RuntimeException(message, cause)
internal class UncertainStorageWrite :
    InventoryException("Status penyimpanan lokal belum pasti. Buka ulang aplikasi sebelum mencoba lagi.")
internal class ProductCodeChanged(val code: String) : RuntimeException()
