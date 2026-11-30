package com.example.jualanku.storage

import android.content.Context
import com.example.jualanku.model.InventoryException

class SessionManager(context: Context) {
    private val preferences by lazy {
        context.applicationContext.getSharedPreferences("jualanku_session", Context.MODE_PRIVATE)
    }

    fun login(userId: Long) = save(userId)

    fun getUserId(): Long = preferences.getLong("user_id", -1)

    fun activeUserId(): Long? = synchronized(lock) {
        if (preferences.getBoolean("is_logged_in", false)) getUserId().takeIf { it > 0 } else null
    }

    fun isLoggedIn(): Boolean = activeUserId() != null

    fun logout() = save(null)

    private fun save(userId: Long?) = synchronized(lock) {
        val previous = activeUserId()
        if (previous == userId) return@synchronized
        if (!editor(userId).commit()) {
            editor(previous).commit()
            throw InventoryException("Sesi tidak dapat disimpan. Silakan coba lagi.")
        }
    }

    private fun editor(userId: Long?) = preferences.edit().apply {
        if (userId == null) {
            remove("user_id")
            remove("is_logged_in")
        } else {
            putLong("user_id", userId)
            putBoolean("is_logged_in", true)
        }
    }

    private companion object {
        val lock = Any()
    }
}
