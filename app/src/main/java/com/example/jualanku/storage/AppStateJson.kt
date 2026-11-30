package com.example.jualanku.storage

import com.example.jualanku.model.AppState
import com.example.jualanku.model.Counters
import com.example.jualanku.model.InventoryException
import com.example.jualanku.model.Product
import com.example.jualanku.model.User
import com.google.gson.GsonBuilder
import com.google.gson.JsonElement
import com.google.gson.Strictness

private val numberedCode = Regex("brg-?([0-9]+)", RegexOption.IGNORE_CASE)

internal fun productCodeNumber(code: String): Long? =
    numberedCode.matchEntire(code)?.groupValues?.get(1)?.toLongOrNull()

internal object AppStateJson {
    private val gson = GsonBuilder().serializeNulls().setStrictness(Strictness.STRICT).create()
    private val hash = Regex("[0-9a-f]{64}")
    private val salt = Regex("[0-9a-f]{32}")

    fun encode(state: AppState): String = gson.toJson(state)
    fun encodeLegacy(state: LegacyState): String = gson.toJson(state)

    fun version(json: String): Int = checked {
        gson.fromJson(json, JsonElement::class.java).asJsonObject.get("schemaVersion").asInt
    }

    fun decode(json: String): AppState = checked {
        val state = parse(json, AppState::class.java)
        val users = state.users.map { it.id }.toSet()
        val counters = state.counters
        require(state.schemaVersion == 2)
        require(users.size == state.users.size)
        require(state.users.map { it.email }.toSet().size == users.size)
        require(state.users.all { it.id > 0 && hash.matches(it.passwordHash) && salt.matches(it.passwordSalt) })
        require(state.products.map { it.id }.toSet().size == state.products.size)
        require(state.products.map { it.userId to it.code.lowercase(java.util.Locale.ROOT) }.toSet().size == state.products.size)
        require(state.histories.map { it.id }.toSet().size == state.histories.size)
        require(counters.userId >= (users.maxOrNull() ?: 0))
        require(counters.productId >= (state.products.maxOfOrNull { it.id } ?: 0))
        require(counters.historyId >= (state.histories.maxOfOrNull { it.id } ?: 0))
        require(counters.productCodeByUser.all { (user, number) -> user in users && number >= 0 })
        require(state.products.all {
            it.id > 0 && it.userId in users && it.stock >= 0 && it.purchasePrice >= 0 && it.sellingPrice >= 0 &&
                (productCodeNumber(it.code) ?: 0) <= (counters.productCodeByUser[it.userId] ?: 0)
        })
        require(state.histories.all {
            it.id > 0 && it.userId in users && it.stock >= 0 && it.purchasePrice >= 0 && it.sellingPrice >= 0 &&
                (productCodeNumber(it.productCode) ?: 0) <= (counters.productCodeByUser[it.userId] ?: 0)
        })
        state
    }

    fun migrateV1(json: String): AppState = checked {
        val old = parse(json, LegacyState::class.java)
        require(old.schemaVersion == 1)
        val profiles = old.businessProfiles.associateBy { it.userId }
        require(profiles.size == old.businessProfiles.size && profiles.keys == old.users.map { it.id }.toSet())
        val categories = old.categories.associateBy { it.id }
        require(categories.size == old.categories.size)
        val users = old.users.map { user ->
            val profile = profiles.getValue(user.id)
            User(user.id, user.name, profile.businessName, profile.businessType, user.email,
                user.passwordHash, user.passwordSalt, user.createdAt)
        }.toMutableList()
        val codes = old.counters.productCodeByUser.toMutableMap()
        old.products.forEach { product ->
            val number = productCodeNumber(product.productCode)
            if (number != null) codes[product.userId] = maxOf(codes[product.userId] ?: 0, number)
        }
        val products = old.products.filterNot { it.isArchived }.map { oldProduct ->
            val category = categories.getValue(oldProduct.categoryId)
            require(category.userId == oldProduct.userId)
            Product(oldProduct.id, oldProduct.userId, oldProduct.productCode, oldProduct.name, category.name,
                oldProduct.purchasePrice, oldProduct.sellingPrice, oldProduct.stock, oldProduct.unit,
                oldProduct.description, oldProduct.createdAt, oldProduct.updatedAt)
        }.toMutableList()
        // V1 movements never captured all original product fields. Keep them in the V1 backup.
        AppState(users = users, products = products, counters = Counters(
            userId = maxOf(old.counters.userId, users.maxOfOrNull { it.id } ?: 0),
            productId = maxOf(old.counters.productId, old.products.maxOfOrNull { it.id } ?: 0),
            productCodeByUser = codes,
        ))
    }

    private fun <T> parse(json: String, type: Class<T>): T {
        val tree = gson.fromJson(json, JsonElement::class.java)
        val state = requireNotNull(gson.fromJson(json, type))
        require(tree == gson.toJsonTree(state))
        return state
    }

    private inline fun <T> checked(action: () -> T): T = try {
        action()
    } catch (error: RuntimeException) {
        throw InventoryException("Data lokal tidak dapat dibaca. Data tersimpan tetap dipertahankan.", error)
    }
}
