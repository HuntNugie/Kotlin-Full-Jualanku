package com.example.jualanku.storage

import android.content.Context
import android.content.SharedPreferences
import android.util.Patterns
import com.example.jualanku.model.AppState
import com.example.jualanku.model.BusinessProfile
import com.example.jualanku.model.Category
import com.example.jualanku.model.CategoryRecord
import com.example.jualanku.model.Dashboard
import com.example.jualanku.model.InventoryException
import com.example.jualanku.model.Movement
import com.example.jualanku.model.MovementType
import com.example.jualanku.model.Product
import com.example.jualanku.model.ProductCodeChanged
import com.example.jualanku.model.ProductInput
import com.example.jualanku.model.ProductOrder
import com.example.jualanku.model.ProductRecord
import com.example.jualanku.model.Profile
import com.example.jualanku.model.StockMovement
import com.example.jualanku.model.UncertainStorageWrite
import com.example.jualanku.model.User
import com.example.jualanku.utils.PasswordHelper
import com.example.jualanku.utils.hasUnitName
import java.math.BigDecimal
import java.util.Locale
import java.util.PriorityQueue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class LocalStorageManager internal constructor(
    private val preferences: SharedPreferences,
    private val importLegacy: () -> AppState? = { null },
) {
    private var writeRecoveryFailed = false
    private var cached: Pair<String?, AppState>? = null

    fun initialize() = read { Unit }
    fun hasAccount(user: Long): Boolean = read { users.any { it.id == user } }

    suspend fun register(
        owner: String, business: String, email: String, password: String, confirmation: String,
        photoFile: String? = null,
    ): Long = register(validateRegistration(owner, business, email, password, confirmation)) { save ->
        save(photoFile)
    }

    internal suspend fun register(
        input: RegistrationInput, savePhoto: ((String?) -> Long) -> Long,
    ): Long {
        withContext(Dispatchers.IO) { read { checkEmailAvailable(input.email) } }
        val (salt, hash) = withContext(Dispatchers.Default) {
            val salt = PasswordHelper.newSalt()
            salt.toHexString() to PasswordHelper.hash(input.password, salt).toHexString()
        }
        return withContext(Dispatchers.IO) {
            savePhoto { photoFile ->
                change {
                    checkEmailAvailable(input.email)
                    val now = System.currentTimeMillis()
                    val id = nextId(counters.userId)
                    counters.userId = id
                    counters.profileId = nextId(counters.profileId)
                    users.add(User(id, input.owner, input.email, hash, salt, now, now))
                    businessProfiles.add(BusinessProfile(counters.profileId, id, input.business, "", photoFile, now, now))
                    id
                }
            }
        }
    }

    suspend fun login(email: String, password: String, timing: (String, Long) -> Unit = { _, _ -> }): Long {
        val cleanEmail = required(email, "Email").lowercase(Locale.ROOT)
        checkInput(password.isNotEmpty(), "Isi kata sandi.")
        val readStart = System.nanoTime()
        val user = withContext(Dispatchers.IO) { read { users.firstOrNull { it.email == cleanEmail } } }
        timing("lookup", System.nanoTime() - readStart)
        if (user != null) {
            val verifyStart = System.nanoTime()
            val matches = withContext(Dispatchers.Default) {
                PasswordHelper.matches(password, user.passwordSalt.hexToByteArray(), user.passwordHash.hexToByteArray())
            }
            timing("verify", System.nanoTime() - verifyStart)
            if (matches) return user.id
        }
        throw InventoryException("Email atau kata sandi salah.")
    }

    fun profile(user: Long): Profile? = read { profileFor(user) }

    fun saveProfile(
        user: Long, owner: String, business: String, type: String, email: String,
        replacePhoto: Boolean = false, photoFile: String? = null,
    ): String? {
        val cleanOwner = required(owner, "Nama pemilik")
        val cleanBusiness = required(business, "Nama usaha")
        val cleanEmail = validEmail(email)
        return change {
            val userIndex = users.indexOfFirst { it.id == user }
            val profileIndex = businessProfiles.indexOfFirst { it.userId == user }
            checkInput(userIndex >= 0 && profileIndex >= 0, "Profil tidak ditemukan.")
            checkEmailAvailable(cleanEmail, user)
            val now = System.currentTimeMillis()
            val previous = businessProfiles[profileIndex]
            users[userIndex] = users[userIndex].copy(name = cleanOwner, email = cleanEmail, updatedAt = now)
            businessProfiles[profileIndex] = previous.copy(
                businessName = cleanBusiness, businessType = type.trim(), updatedAt = now,
                profilePhotoPath = if (replacePhoto) photoFile else previous.profilePhotoPath,
            )
            previous.profilePhotoPath.takeIf { replacePhoto && it != photoFile }
        }
    }

    fun categories(user: Long): List<Category> = read {
        val counts = products.filter { it.userId == user && !it.isArchived }.groupingBy { it.categoryId }.eachCount()
        categories.filter { it.userId == user }
            .sortedWith(compareBy({ it.name.lowercase(Locale.ROOT) }, { it.id }))
            .map { Category(it.id, it.name, it.description, counts[it.id] ?: 0) }
    }

    fun saveCategory(user: Long, id: Long?, name: String, description: String) {
        val cleanName = required(name, "Nama kategori")
        change {
            requireUser(user)
            checkInput(categories.none { it.userId == user && it.id != id && it.name.equals(cleanName, ignoreCase = true) },
                "Nama kategori sudah digunakan.")
            val now = System.currentTimeMillis()
            if (id == null) {
                counters.categoryId = nextId(counters.categoryId)
                categories.add(CategoryRecord(counters.categoryId, user, cleanName, description.trim(), now, now))
            } else {
                val index = categories.indexOfFirst { it.id == id && it.userId == user }
                checkInput(index >= 0, "Kategori tidak ditemukan.")
                categories[index] = categories[index].copy(name = cleanName, description = description.trim(), updatedAt = now)
            }
        }
    }

    fun deleteCategory(user: Long, id: Long) {
        change {
            checkInput(products.none { it.userId == user && it.categoryId == id },
                "Kategori masih digunakan. Pindahkan barang ke kategori lain terlebih dahulu.")
            checkInput(categories.removeAll { it.id == id && it.userId == user }, "Kategori tidak ditemukan.")
        }
    }

    fun products(
        user: Long, query: String = "", category: Long? = null, order: ProductOrder = ProductOrder.NAME,
    ): List<Product> = read {
        val categoryNames = categories.filter { it.userId == user }.associate { it.id to it.name }
        val search = query.trim()
        val items = products.asSequence()
            .filter { it.userId == user && !it.isArchived && (category == null || it.categoryId == category) }
            .filter { it.name.contains(search, ignoreCase = true) || it.productCode.contains(search, ignoreCase = true) }
            .map { it.toProduct(categoryNames.getValue(it.categoryId)) }.toList()
        when (order) {
            ProductOrder.NAME -> items.sortedBy { it.fields.name.lowercase(Locale.ROOT) }
            ProductOrder.PRICE -> items.sortedBy { it.fields.sellingPrice }
            ProductOrder.STOCK -> items.sortedBy { it.stock }
        }
    }

    fun product(user: Long, id: Long): Product? = read {
        products.firstOrNull { it.id == id && it.userId == user && !it.isArchived }?.let { record ->
            record.toProduct(categories.first { it.id == record.categoryId && it.userId == user }.name)
        }
    }

    fun saveProduct(
        user: Long, id: Long?, input: ProductInput, initialStock: Long = 0, expectedCode: String? = null,
    ): Long {
        val name = required(input.name, "Nama barang")
        val unit = required(input.unit, "Satuan")
        checkInput(input.purchasePrice >= 0 && input.sellingPrice >= 0, "Harga tidak boleh negatif.")
        checkInput(initialStock >= 0, "Stok awal tidak boleh negatif.")
        return change {
            checkInput(categories.any { it.id == input.categoryId && it.userId == user }, "Pilih kategori yang tersedia.")
            val now = System.currentTimeMillis()
            if (id != null) {
                val index = activeProductIndex(user, id)
                val previous = products[index]
                validateUnit(unit, previous.unit)
                checkInput(previous.unit == unit || stockMovements.none { it.userId == user && it.productId == id },
                    "Satuan tidak dapat diubah karena barang sudah memiliki riwayat stok.")
                products[index] = previous.copy(
                    categoryId = input.categoryId, name = name, purchasePrice = input.purchasePrice,
                    sellingPrice = input.sellingPrice, unit = unit, description = input.description.trim(), updatedAt = now,
                )
                id
            } else {
                validateUnit(unit)
                val number = nextId(counters.productCodeByUser[user] ?: 0)
                val code = formatProductCode(number)
                if (expectedCode != null && expectedCode != code) throw ProductCodeChanged(code)
                checkInput(products.none { it.userId == user && it.productCode.equals(code, ignoreCase = true) },
                    "Kode barang sudah digunakan.")
                counters.productCodeByUser[user] = number
                val productId = nextId(counters.productId)
                counters.productId = productId
                val product = ProductRecord(
                    productId, user, input.categoryId, code, name, input.purchasePrice, input.sellingPrice,
                    initialStock, unit, input.description.trim(), false, now, now,
                )
                products.add(product)
                if (initialStock > 0) {
                    addMovement(product, MovementType.IN, initialStock, 0, initialStock, "Stok awal", "", now, now)
                }
                productId
            }
        }
    }

    fun nextProductCode(user: Long): String = read {
        requireUser(user)
        formatProductCode(nextId(counters.productCodeByUser[user] ?: 0))
    }

    /** Returns true when history requires retaining the archived product. */
    fun deleteProduct(user: Long, id: Long): Boolean = change {
        val index = activeProductIndex(user, id)
        val hasHistory = stockMovements.any { it.userId == user && it.productId == id }
        if (hasHistory) {
            products[index] = products[index].copy(isArchived = true, updatedAt = System.currentTimeMillis())
        } else {
            products.removeAt(index)
        }
        hasHistory
    }

    fun moveStock(
        user: Long, id: Long, type: MovementType, qty: Long, reason: String, notes: String,
        date: Long, requestId: String? = null,
    ) {
        checkInput(qty > 0, "Jumlah harus lebih besar dari nol.")
        checkInput(type != MovementType.OUT || reason in OUT_REASONS, "Pilih alasan barang keluar.")
        change {
            val index = activeProductIndex(user, id)
            if (requestId != null && stockMovements.any {
                    it.userId == user && it.productId == id && it.requestId == requestId
                }
            ) return@change
            val product = products[index]
            val after = stockAfter(product.stock, qty, type)
            val now = System.currentTimeMillis()
            products[index] = product.copy(stock = after, updatedAt = now)
            addMovement(product, type, qty, product.stock, after, reason, notes.trim(), date, now, requestId)
        }
    }

    fun movements(
        user: Long, type: MovementType? = null, from: Long? = null, until: Long? = null, limit: Int? = null,
    ): List<Movement> = read { movementList(user, type, from, until, limit) }

    fun movement(user: Long, id: Long): Movement? = read {
        stockMovements.firstOrNull { it.userId == user && it.id == id }?.toMovement()
    }

    fun dashboard(user: Long): Dashboard? = read {
        val profile = profileFor(user) ?: return@read null
        val active = products.filter { it.userId == user && !it.isArchived }
        val value = active.fold(BigDecimal.ZERO) { total, product ->
            total.add(BigDecimal.valueOf(product.purchasePrice).multiply(BigDecimal.valueOf(product.stock, 3)))
        }
        Dashboard(profile, active.size, categories.count { it.userId == user }, value, movementList(user, limit = 2))
    }

    private fun AppState.profileFor(id: Long): Profile? {
        val user = users.firstOrNull { it.id == id } ?: return null
        val profile = businessProfiles.firstOrNull { it.userId == id } ?: return null
        return Profile(id, user.name, profile.businessName, profile.businessType, user.email, profile.profilePhotoPath)
    }

    private fun AppState.movementList(
        user: Long, type: MovementType? = null, from: Long? = null, until: Long? = null, limit: Int? = null,
    ): List<Movement> {
        val matching = stockMovements.asSequence()
            .filter { it.userId == user && (type == null || it.type == type) }
            .filter { (from == null || it.movementAt >= from) && (until == null || it.movementAt < until) }
        if (limit == null) return matching.sortedWith(movementOrder.reversed()).map { it.toMovement() }.toList()
        if (limit <= 0) return emptyList()

        val latest = PriorityQueue(movementOrder)
        for (move in matching) {
            if (latest.size < limit) {
                latest.add(move)
            } else if (movementOrder.compare(move, latest.element()) > 0) {
                latest.remove()
                latest.add(move)
            }
        }
        return latest.sortedWith(movementOrder.reversed()).map { it.toMovement() }
    }

    private fun ProductRecord.toProduct(category: String) = Product(
        id, ProductInput(name, categoryId, purchasePrice, sellingPrice, unit, description), category, stock, productCode,
    )

    private fun StockMovement.toMovement() =
        Movement(id, productName, unit, type, quantity, stockBefore, stockAfter, reason, notes, movementAt)

    private fun AppState.addMovement(
        product: ProductRecord, type: MovementType, quantity: Long, before: Long, after: Long,
        reason: String, notes: String, date: Long, now: Long, requestId: String? = null,
    ) {
        counters.movementId = nextId(counters.movementId)
        stockMovements.add(StockMovement(
            counters.movementId, product.userId, product.id, product.name, product.unit, type,
            quantity, before, after, reason, notes, date, now, requestId,
        ))
    }

    private fun AppState.requireUser(id: Long) {
        checkInput(users.any { it.id == id }, "Akun tidak ditemukan.")
    }

    private fun AppState.checkEmailAvailable(email: String, exceptId: Long? = null) {
        checkInput(users.none { it.id != exceptId && it.email == email }, "Email sudah terdaftar.")
    }

    private fun AppState.activeProductIndex(user: Long, id: Long): Int {
        val index = products.indexOfFirst { it.id == id && it.userId == user && !it.isArchived }
        checkInput(index >= 0, "Barang tidak ditemukan.")
        return index
    }

    private fun validateUnit(unit: String, oldUnit: String? = null) {
        checkInput(unit == oldUnit || hasUnitName(unit), "Isi nama satuan, misalnya pcs atau kg.")
    }

    private fun formatProductCode(number: Long): String = "BRG-${number.toString().padStart(4, '0')}"

    private fun nextId(previous: Long): Long {
        checkInput(previous < Long.MAX_VALUE, "Nomor penyimpanan sudah mencapai batas.")
        return previous + 1
    }

    private fun <T> read(action: AppState.() -> T): T = synchronized(lock) {
        snapshot().second.action()
    }

    private fun <T> change(action: AppState.() -> T): T = synchronized(lock) {
        val (previous, original) = snapshot()
        // Drafts own their mutable collections. Failed writes leave the cached snapshot intact.
        val draft = original.copy(
            users = original.users.toMutableList(), businessProfiles = original.businessProfiles.toMutableList(),
            categories = original.categories.toMutableList(), products = original.products.toMutableList(),
            stockMovements = original.stockMovements.toMutableList(),
            counters = original.counters.copy(productCodeByUser = original.counters.productCodeByUser.toMutableMap()),
        )
        val result = draft.action()
        if (draft != original) {
            val updated = AppStateJson.encode(draft)
            persist(previous, updated)
            cached = updated to draft
        }
        result
    }

    private fun snapshot(): Pair<String?, AppState> {
        checkInput(!writeRecoveryFailed, "Penyimpanan lokal tidak dapat dipulihkan. Buka ulang aplikasi.")
        val json = try {
            preferences.getString(STATE_KEY, null)
        } catch (error: ClassCastException) {
            throw InventoryException("Data lokal tidak dapat dibaca. Data tersimpan tetap dipertahankan.", error)
        }
        cached?.let { if (it.first == json) return it }
        if (json != null) return (json to AppStateJson.decode(json)).also { cached = it }

        val legacy = importLegacy() ?: return (null to AppState()).also { cached = it }
        val migrated = AppStateJson.encode(legacy)
        checkInput(AppStateJson.decode(migrated) == legacy, "Verifikasi migrasi data lama gagal.")
        persist(null, migrated)
        return (migrated to legacy).also { cached = it }
    }

    private fun persist(previous: String?, updated: String) {
        if (preferences.edit().putString(STATE_KEY, updated).commit()) return

        // SharedPreferences updates its in-memory map even when the disk commit fails.
        val restore = preferences.edit()
        if (previous == null) restore.remove(STATE_KEY) else restore.putString(STATE_KEY, previous)
        writeRecoveryFailed = !restore.commit()
        if (writeRecoveryFailed) throw UncertainStorageWrite()
        throw InventoryException("Gagal menyimpan data lokal. Perubahan belum disimpan.")
    }

    companion object {
        internal const val DATA_FILE = "jualanku_data"
        internal const val STATE_KEY = "app_state_json"
        private val lock = Any()
        private val movementOrder = compareBy<StockMovement>({ it.movementAt }, { it.id })
        @Volatile private var instance: LocalStorageManager? = null
        val OUT_REASONS = listOf("Terjual", "Rusak", "Hilang", "Lainnya")

        fun get(context: Context): LocalStorageManager = instance ?: synchronized(lock) {
            val app = context.applicationContext
            instance ?: LocalStorageManager(app.getSharedPreferences(DATA_FILE, Context.MODE_PRIVATE)) {
                LegacyInventoryImport.read(app.getDatabasePath("jualanku.db"))
            }.also { instance = it }
        }

        fun stockAfter(before: Long, quantity: Long, type: MovementType): Long {
            checkInput(quantity > 0, "Jumlah harus lebih besar dari nol.")
            if (type == MovementType.OUT) {
                checkInput(quantity <= before, "Jumlah keluar melebihi stok saat ini.")
                return before - quantity
            }
            checkInput(quantity <= Long.MAX_VALUE - before, "Jumlah melebihi batas stok.")
            return before + quantity
        }

        internal fun validateRegistration(
            owner: String, business: String, email: String, password: String, confirmation: String,
        ): RegistrationInput {
            val cleanOwner = required(owner, "Nama lengkap")
            val cleanBusiness = required(business, "Nama usaha")
            val cleanEmail = validEmail(email)
            checkInput(password.length >= 8 && password.isNotBlank(), "Kata sandi minimal 8 karakter.")
            checkInput(password == confirmation, "Konfirmasi kata sandi tidak sama.")
            return RegistrationInput(cleanOwner, cleanBusiness, cleanEmail, password)
        }

        private fun validEmail(email: String): String {
            val normalized = email.trim().lowercase(Locale.ROOT)
            checkInput(Patterns.EMAIL_ADDRESS.matcher(normalized).matches(), "Format email tidak valid.")
            return normalized
        }

        private fun required(value: String, label: String): String =
            value.trim().also { checkInput(it.isNotEmpty(), "$label wajib diisi.") }

        private fun checkInput(condition: Boolean, error: String) {
            if (!condition) throw InventoryException(error)
        }
    }
}

internal class RegistrationInput(val owner: String, val business: String, val email: String, val password: String)
