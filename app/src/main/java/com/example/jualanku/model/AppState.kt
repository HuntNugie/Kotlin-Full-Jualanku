package com.example.jualanku.model

internal data class Counters(
    var userId: Long = 0,
    var productId: Long = 0,
    var historyId: Long = 0,
    val productCodeByUser: MutableMap<Long, Long> = mutableMapOf(),
)

internal data class AppState(
    val schemaVersion: Int = 2,
    val users: MutableList<User> = mutableListOf(),
    val products: MutableList<Product> = mutableListOf(),
    val histories: MutableList<History> = mutableListOf(),
    val counters: Counters = Counters(),
)
