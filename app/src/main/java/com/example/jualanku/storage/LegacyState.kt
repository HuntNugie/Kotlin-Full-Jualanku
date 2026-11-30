package com.example.jualanku.storage

internal data class LegacyUser(
    val id: Long, val name: String, val email: String,
    val passwordHash: String, val passwordSalt: String, val createdAt: Long, val updatedAt: Long,
)

internal data class LegacyProfile(
    val id: Long, val userId: Long, val businessName: String, val businessType: String,
    val profilePhotoPath: String?, val createdAt: Long, val updatedAt: Long,
)

internal data class LegacyCategory(
    val id: Long, val userId: Long, val name: String, val description: String,
    val createdAt: Long, val updatedAt: Long,
)

internal data class LegacyProduct(
    val id: Long, val userId: Long, val categoryId: Long, val productCode: String, val name: String,
    val purchasePrice: Long, val sellingPrice: Long, val stock: Long, val unit: String,
    val description: String, val isArchived: Boolean, val createdAt: Long, val updatedAt: Long,
)

internal data class LegacyMovement(
    val id: Long, val userId: Long, val productId: Long, val productName: String, val unit: String,
    val type: LegacyMovementType, val quantity: Long, val stockBefore: Long, val stockAfter: Long,
    val reason: String, val notes: String, val movementAt: Long, val createdAt: Long, val requestId: String?,
)

internal data class LegacyCounters(
    var userId: Long = 0,
    var profileId: Long = 0,
    var categoryId: Long = 0,
    var productId: Long = 0,
    var movementId: Long = 0,
    val productCodeByUser: MutableMap<Long, Long> = mutableMapOf(),
)

internal data class LegacyState(
    val schemaVersion: Int = 1,
    val users: MutableList<LegacyUser> = mutableListOf(),
    val businessProfiles: MutableList<LegacyProfile> = mutableListOf(),
    val categories: MutableList<LegacyCategory> = mutableListOf(),
    val products: MutableList<LegacyProduct> = mutableListOf(),
    val stockMovements: MutableList<LegacyMovement> = mutableListOf(),
    val counters: LegacyCounters = LegacyCounters(),
)

internal enum class LegacyMovementType { IN, OUT }
