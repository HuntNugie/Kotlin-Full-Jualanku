package com.example.jualanku.model

internal data class User(
    val id: Long, val name: String, val email: String,
    val passwordHash: String, val passwordSalt: String, val createdAt: Long, val updatedAt: Long,
)

internal data class BusinessProfile(
    val id: Long, val userId: Long, val businessName: String, val businessType: String,
    val profilePhotoPath: String?, val createdAt: Long, val updatedAt: Long,
)

internal data class CategoryRecord(
    val id: Long, val userId: Long, val name: String, val description: String,
    val createdAt: Long, val updatedAt: Long,
)

internal data class ProductRecord(
    val id: Long, val userId: Long, val categoryId: Long, val productCode: String, val name: String,
    val purchasePrice: Long, val sellingPrice: Long, val stock: Long, val unit: String,
    val description: String, val isArchived: Boolean, val createdAt: Long, val updatedAt: Long,
)

internal data class StockMovement(
    val id: Long, val userId: Long, val productId: Long, val productName: String, val unit: String,
    val type: MovementType, val quantity: Long, val stockBefore: Long, val stockAfter: Long,
    val reason: String, val notes: String, val movementAt: Long, val createdAt: Long, val requestId: String?,
)

internal data class Counters(
    var userId: Long = 0,
    var profileId: Long = 0,
    var categoryId: Long = 0,
    var productId: Long = 0,
    var movementId: Long = 0,
    val productCodeByUser: MutableMap<Long, Long> = mutableMapOf(),
)

internal data class AppState(
    val schemaVersion: Int = 1,
    val users: MutableList<User> = mutableListOf(),
    val businessProfiles: MutableList<BusinessProfile> = mutableListOf(),
    val categories: MutableList<CategoryRecord> = mutableListOf(),
    val products: MutableList<ProductRecord> = mutableListOf(),
    val stockMovements: MutableList<StockMovement> = mutableListOf(),
    val counters: Counters = Counters(),
)
