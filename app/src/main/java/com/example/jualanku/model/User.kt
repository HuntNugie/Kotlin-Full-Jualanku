package com.example.jualanku.model

data class User(
    val id: Long,
    val name: String,
    val businessName: String,
    val businessType: String,
    val email: String,
    val passwordHash: String,
    val passwordSalt: String,
    val createdAt: Long,
)
