package com.example.jualanku.storage

import com.example.jualanku.model.AppState
import com.example.jualanku.model.InventoryException
import com.google.gson.GsonBuilder
import com.google.gson.JsonParseException
import com.google.gson.JsonParser
import com.google.gson.Strictness

private val numberedProductCode = Regex("brg-?([0-9]+)", RegexOption.IGNORE_CASE)

internal fun productCodeNumber(code: String): Long? =
    numberedProductCode.matchEntire(code)?.groupValues?.get(1)?.toLongOrNull()

internal object AppStateJson {
    private val gson = GsonBuilder().serializeNulls().setStrictness(Strictness.STRICT).create()
    private val hash = Regex("[0-9a-f]{64}")
    private val salt = Regex("[0-9a-f]{32}")

    fun encode(state: AppState): String = gson.toJson(state)

    fun decode(json: String): AppState {
        try {
            val structure = JsonParser.parseString(json)
            val state = gson.fromJson(json, AppState::class.java) ?: throw JsonParseException("Snapshot kosong")
            if (state.schemaVersion != 1 || structure != gson.toJsonTree(state)) {
                throw JsonParseException("Struktur atau versi snapshot tidak sesuai")
            }
            verifyLinks(state)
            return state
        } catch (error: RuntimeException) {
            throw InventoryException("Data lokal tidak dapat dibaca. Data tersimpan tetap dipertahankan.", error)
        }
    }

    private fun verifyLinks(state: AppState) {
        val users = state.users.associateBy { it.id }
        val profiles = state.businessProfiles.associateBy { it.userId }
        val categories = state.categories.associateBy { it.id }
        val products = state.products.associateBy { it.id }
        val movements = state.stockMovements.associateBy { it.id }
        val counters = state.counters
        if (users.size != state.users.size || profiles.size != state.businessProfiles.size ||
            profiles.values.map { it.id }.toSet().size != state.businessProfiles.size ||
            users.values.any { !hash.matches(it.passwordHash) || !salt.matches(it.passwordSalt) } ||
            profiles.keys != users.keys || categories.size != state.categories.size ||
            products.size != state.products.size || movements.size != state.stockMovements.size ||
            counters.userId < (users.keys.maxOrNull() ?: 0) ||
            counters.profileId < (profiles.values.maxOfOrNull { it.id } ?: 0) ||
            counters.categoryId < (categories.keys.maxOrNull() ?: 0) ||
            counters.productId < (products.keys.maxOrNull() ?: 0) ||
            counters.movementId < (movements.keys.maxOrNull() ?: 0) ||
            counters.productCodeByUser.any { (user, number) -> user !in users || number < 0 } ||
            categories.values.any { it.userId !in users } ||
            products.values.any {
                it.userId !in users || categories[it.categoryId]?.userId != it.userId || it.stock < 0 ||
                    (productCodeNumber(it.productCode) ?: 0) > (counters.productCodeByUser[it.userId] ?: 0)
            } ||
            movements.values.any {
                products[it.productId]?.userId != it.userId || it.quantity <= 0 || it.stockBefore < 0 || it.stockAfter < 0
            }
        ) {
            throw JsonParseException("Relasi atau counter snapshot tidak sesuai")
        }
    }
}
