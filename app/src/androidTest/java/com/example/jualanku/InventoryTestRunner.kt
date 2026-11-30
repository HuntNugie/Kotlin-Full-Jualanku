package com.example.jualanku

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import android.os.Bundle
import androidx.test.runner.AndroidJUnitRunner
import java.io.File
import java.util.UUID

/** Keeps end-to-end test accounts and sessions apart from an installed user's data. */
class InventoryTestRunner : AndroidJUnitRunner() {
    private lateinit var fixture: InventoryTestApplication

    override fun newApplication(cl: ClassLoader, className: String, context: Context): Application =
        (super.newApplication(cl, InventoryTestApplication::class.java.name, context) as InventoryTestApplication)
            .also { fixture = it }

    override fun finish(resultCode: Int, results: Bundle?) {
        if (this::fixture.isInitialized) fixture.cleanUp()
        super.finish(resultCode, results)
    }
}

class InventoryTestApplication : Application() {
    private val prefix = "v2-test-${UUID.randomUUID()}-"
    private val isolated = setOf("jualanku_data", "jualanku_session")

    override fun getSharedPreferences(name: String, mode: Int): SharedPreferences =
        super.getSharedPreferences(if (name in isolated) prefix + name else name, mode)

    override fun getDatabasePath(name: String): File =
        super.getDatabasePath(if (name == "jualanku.db") prefix + name else name)

    fun cleanUp() {
        isolated.forEach { deleteSharedPreferences(prefix + it) }
    }
}
