package com.example.jualanku.model

data class Product(
    val id: Long,
    val userId: Long,
    val code: String,
    val name: String,
    val category: String,
    val purchasePrice: Long,
    val sellingPrice: Long,
    val stock: Long,
    val unit: String,
    val description: String,
    val createdAt: Long,
    val updatedAt: Long,
)
