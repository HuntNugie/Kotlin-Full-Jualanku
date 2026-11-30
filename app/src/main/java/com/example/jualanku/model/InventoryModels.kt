package com.example.jualanku.model

data class Dashboard(
    val user: User,
    val productCount: Int,
    val recent: List<History>,
)

class InventoryException(message: String, cause: Throwable? = null) : RuntimeException(message, cause)
internal class ProductCodeChanged(val code: String) : RuntimeException()
