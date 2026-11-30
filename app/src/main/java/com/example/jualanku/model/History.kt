package com.example.jualanku.model

data class History(
    val id: Long,
    val userId: Long,
    val productCode: String,
    val productName: String,
    val category: String,
    val purchasePrice: Long,
    val sellingPrice: Long,
    val stock: Long,
    val unit: String,
    val description: String,
    val createdAt: Long,
)
