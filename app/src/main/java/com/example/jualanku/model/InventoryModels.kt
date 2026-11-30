package com.example.jualanku.model

import java.math.BigDecimal

data class Dashboard(
    val user: User,
    val productCount: Int,
    val value: BigDecimal,
    val recent: List<History>,
)

class InventoryException(message: String, cause: Throwable? = null) : RuntimeException(message, cause)
internal class ProductCodeChanged(val code: String) : RuntimeException()
